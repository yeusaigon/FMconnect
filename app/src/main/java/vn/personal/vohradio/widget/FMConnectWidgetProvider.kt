package vn.personal.vohradio.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import vn.personal.vohradio.R
import vn.personal.vohradio.data.InternationalCatalog
import vn.personal.vohradio.data.PodcastRepository
import vn.personal.vohradio.data.StationRepository
import vn.personal.vohradio.service.ArtworkGenerator
import vn.personal.vohradio.service.RadioPlaybackService
import vn.personal.vohradio.ui.MainActivity

/**
 * Spotify-style dynamic color-tinted 4x1 Home Screen Widget for FM Connect.
 * Always updates artwork, tinted card gradient, source badge, and controls across ALL 4 sources:
 * VN Radio, International 24/7, Vietnamese Podcasts, and Local Offline Music (real album art!).
 */
class FMConnectWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds, liveState = null)
    }

    data class WidgetState(
        val mediaId: String?,
        val title: String,
        val subtitle: String,
        val isPlaying: Boolean,
        val isLocal: Boolean,
        val accentHex: String = "#0A84FF",
        val artUri: String? = null,
        val badgeLabel: String = "FM LIVE",
        val compactTitle: String? = null,
        val compactSub: String? = null
    )

    companion object {
        private const val PREFS_WIDGET = "fm_connect_widget_state"
        private const val KEY_TITLE = "w_title"
        private const val KEY_SUB = "w_sub"
        private const val KEY_MEDIA_ID = "w_media_id"
        private const val KEY_IS_LOCAL = "w_is_local"
        private const val KEY_IS_PLAYING = "w_is_playing"
        private const val KEY_ACCENT = "w_accent"
        private const val KEY_ART_URI = "w_art_uri"
        private const val KEY_BADGE = "w_badge"
        private const val KEY_COMPACT_TITLE = "w_compact_title"
        private const val KEY_COMPACT_SUB = "w_compact_sub"

        fun saveAndBroadcast(context: Context, state: WidgetState) {
            context.getSharedPreferences(PREFS_WIDGET, Context.MODE_PRIVATE).edit()
                .putString(KEY_MEDIA_ID, state.mediaId)
                .putString(KEY_TITLE, state.title)
                .putString(KEY_SUB, state.subtitle)
                .putBoolean(KEY_IS_LOCAL, state.isLocal)
                .putBoolean(KEY_IS_PLAYING, state.isPlaying)
                .putString(KEY_ACCENT, state.accentHex)
                .putString(KEY_ART_URI, state.artUri)
                .putString(KEY_BADGE, state.badgeLabel)
                .putString(KEY_COMPACT_TITLE, state.compactTitle)
                .putString(KEY_COMPACT_SUB, state.compactSub)
                .apply()

            val mgr = AppWidgetManager.getInstance(context)
            val fullIds = mgr.getAppWidgetIds(ComponentName(context, FMConnectWidgetProvider::class.java))
            if (fullIds.isNotEmpty()) updateWidgets(context, mgr, fullIds, state)
            val compactIds = mgr.getAppWidgetIds(ComponentName(context, FMConnectCompactWidgetProvider::class.java))
            if (compactIds.isNotEmpty()) FMConnectCompactWidgetProvider.updateCompactWidgets(context, mgr, compactIds, state)
        }

        internal fun resolveState(context: Context, liveState: WidgetState?): WidgetState {
            if (liveState != null) return liveState
            val prefs = context.getSharedPreferences(PREFS_WIDGET, Context.MODE_PRIVATE)
            val savedId = prefs.getString(KEY_MEDIA_ID, null)
            val isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false)
            val isLocal = prefs.getBoolean(KEY_IS_LOCAL, false)
            val savedAccent = prefs.getString(KEY_ACCENT, null)
            val savedArtUri = prefs.getString(KEY_ART_URI, null)
            val savedBadge = prefs.getString(KEY_BADGE, null)
            val savedCompactTitle = prefs.getString(KEY_COMPACT_TITLE, null)
            val savedCompactSub = prefs.getString(KEY_COMPACT_SUB, null)

            if (isLocal && !savedId.isNullOrBlank()) {
                val title = prefs.getString(KEY_TITLE, "Nhạc Offline") ?: "Nhạc Offline"
                val sub = prefs.getString(KEY_SUB, if (isPlaying) "♪ Đang phát" else "Nhạc máy · Chạm để mở")
                    ?: "Nhạc máy"
                return WidgetState(
                    mediaId = savedId,
                    title = title,
                    subtitle = sub,
                    isPlaying = isPlaying,
                    isLocal = true,
                    accentHex = savedAccent ?: "#8B5CF6",
                    artUri = savedArtUri,
                    badgeLabel = savedBadge ?: "MUSIC OFFLINE",
                    compactTitle = savedCompactTitle ?: title.take(12),
                    compactSub = savedCompactSub ?: if (isPlaying) "● Đang phát" else "Offline"
                )
            }

            if (PodcastRepository.isPodcastId(savedId)) {
                val podRepo = PodcastRepository(context)
                val ch = podRepo.channels.firstOrNull { savedId != null && savedId.startsWith("pod_${it.id}_") }
                val title = prefs.getString(KEY_TITLE, ch?.title ?: "Podcast") ?: "Podcast"
                val sub = prefs.getString(KEY_SUB, ch?.title ?: "Podcast Tiếng Việt") ?: "Podcast"
                return WidgetState(
                    mediaId = savedId,
                    title = title,
                    subtitle = sub,
                    isPlaying = isPlaying,
                    isLocal = false,
                    accentHex = savedAccent ?: ch?.color ?: "#7C3AED",
                    artUri = null,
                    badgeLabel = savedBadge ?: "PODCAST",
                    compactTitle = savedCompactTitle ?: podcastMonogram(ch?.id),
                    compactSub = savedCompactSub ?: if (isPlaying) "● Podcast" else "Podcast"
                )
            }

            if (InternationalCatalog.isInternationalId(savedId)) {
                val st = InternationalCatalog.stations.firstOrNull { it.id == savedId }
                if (st != null) {
                    val sub = prefs.getString(
                        KEY_SUB,
                        if (isPlaying) "● Đang phát · 24/7" else st.subtitle
                    ) ?: st.subtitle
                    return WidgetState(
                        mediaId = st.id,
                        title = prefs.getString(KEY_TITLE, st.title) ?: st.title,
                        subtitle = sub,
                        isPlaying = isPlaying,
                        isLocal = false,
                        accentHex = savedAccent ?: st.color,
                        artUri = null,
                        badgeLabel = savedBadge ?: "RADIO 24/7",
                        compactTitle = savedCompactTitle ?: intlShortName(st.id),
                        compactSub = savedCompactSub ?: if (isPlaying) "● 24/7" else "24/7"
                    )
                }
            }

            val repo = StationRepository(context)
            val stations = repo.loadConfig().stations
            val resolvedId = repo.getLastStationId()?.takeIf { id -> stations.any { it.id == id } }
                ?: repo.resolveStartupStationId(stations)
                ?: stations.firstOrNull()?.id
            val station = stations.firstOrNull { it.id == resolvedId }
            val title = station?.title ?: "FM Connect"
            val unit = when (station?.id) {
                "am610khz" -> "AM"
                "vovgthcm" -> "HCM"
                else -> "MHz"
            }
            val sub = when {
                isPlaying -> "● Đang phát · Chạm để mở"
                station != null -> "Chạm ▶ để nghe ${station.freq}"
                else -> "Chạm để mở FM Connect"
            }
            return WidgetState(
                mediaId = station?.id,
                title = title,
                subtitle = sub,
                isPlaying = isPlaying,
                isLocal = false,
                accentHex = station?.color ?: "#0A84FF",
                artUri = null,
                badgeLabel = when (station?.id) {
                    "am610khz" -> "AM LIVE"
                    "vovgthcm" -> "GIAO THÔNG"
                    else -> "FM LIVE"
                },
                compactTitle = station?.freq ?: "FM",
                compactSub = if (isPlaying) "● $unit" else unit
            )
        }

        internal fun podcastMonogram(channelId: String?): String = when (channelId) {
            "vnexpress" -> "VNE"
            "tuoitre" -> "TT"
            "triky" -> "TK"
            "diemtin" -> "ĐT"
            "hopden" -> "HĐ"
            "ntc" -> "NTC"
            else -> "POD"
        }

        internal fun intlShortName(stationId: String?): String = when (stationId) {
            "intl_bbc" -> "BBC"
            "intl_swissjazz" -> "Jazz"
            "intl_groovesalad" -> "Groove"
            "intl_paradise" -> "RP"
            "intl_rpmellow" -> "Mellow"
            "intl_fip" -> "FIP"
            else -> "24/7"
        }

        /**
         * Renders a Spotify-inspired dark gradient rounded card tinted with the active station/song color.
         * Compact size keeps Binder RemoteViews payload well under 1 MB.
         */
        internal fun renderTintedCardBitmap(
            width: Int,
            height: Int,
            radiusPx: Float,
            accentHex: String,
            isPlaying: Boolean
        ): Bitmap {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val accent = try { Color.parseColor(accentHex) } catch (_: Exception) { Color.parseColor("#0A84FF") }

            val tintStrength = if (isPlaying) 0.62f else 0.42f
            val leftColor = blendColor(Color.parseColor("#111319"), accent, tintStrength)
            val midColor = blendColor(Color.parseColor("#0E1016"), accent, tintStrength * 0.42f)
            val rightColor = Color.parseColor("#0C0E14")

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(leftColor, midColor, rightColor),
                    floatArrayOf(0f, 0.56f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radiusPx, radiusPx, bgPaint)

            // Soft radial glow behind the left artwork thumbnail (Spotify signature depth)
            val glowAlpha = if (isPlaying) 128 else 78
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    height * 0.55f, height * 0.50f, width * 0.48f,
                    Color.argb(glowAlpha, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radiusPx, radiusPx, glowPaint)

            // Crisp translucent inner border matching modern One UI / iOS glass widgets
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = if (isPlaying) {
                    Color.argb(95, Color.red(blendColor(accent, Color.WHITE, 0.35f)),
                        Color.green(blendColor(accent, Color.WHITE, 0.35f)),
                        Color.blue(blendColor(accent, Color.WHITE, 0.35f)))
                } else {
                    Color.argb(42, 255, 255, 255)
                }
            }
            val strokeRect = RectF(1f, 1f, width - 1f, height - 1f)
            canvas.drawRoundRect(strokeRect, radiusPx, radiusPx, strokePaint)
            return bmp
        }

        private fun blendColor(base: Int, tint: Int, ratio: Float): Int {
            val r = ratio.coerceIn(0f, 1f)
            val inv = 1f - r
            return Color.rgb(
                (Color.red(base) * inv + Color.red(tint) * r).toInt(),
                (Color.green(base) * inv + Color.green(tint) * r).toInt(),
                (Color.blue(base) * inv + Color.blue(tint) * r).toInt()
            )
        }

        private fun decodeSafeUriBitmap(context: Context, uriStr: String?, reqSize: Int): Bitmap? {
            if (uriStr.isNullOrBlank()) return null
            return try {
                val uri = Uri.parse(uriStr)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
                var sample = 1
                while ((opts.outWidth / sample) > reqSize * 2 && (opts.outHeight / sample) > reqSize * 2) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                }
            } catch (_: Exception) {
                null
            }
        }

        private fun renderMonogramBitmap(sizePx: Int, monogram: String, gradStart: String, gradEnd: String, iconRes: Int = 0, context: Context? = null): Bitmap {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
                    Color.parseColor(gradStart), Color.parseColor(gradEnd),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), bg)

            // Subtle glossy top-left sheen
            val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    sizePx * 0.25f, sizePx * 0.20f, sizePx * 0.72f,
                    Color.argb(58, 255, 255, 255), Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), sheen)

            if (iconRes != 0 && context != null) {
                val drawable = ContextCompat.getDrawable(context, iconRes)?.mutate()
                if (drawable != null) {
                    drawable.setTint(Color.WHITE)
                    val pad = (sizePx * 0.24f).toInt()
                    drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                    drawable.draw(canvas)
                    return bmp
                }
            }

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = sizePx * (if (monogram.length >= 3) 0.29f else 0.36f)
            }
            val fm = textPaint.fontMetrics
            val baseline = sizePx * 0.5f - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(monogram, sizePx * 0.5f, baseline, textPaint)
            return bmp
        }

        internal fun renderArtBitmap(context: Context, state: WidgetState, sizePx: Int): Bitmap {
            val repo = StationRepository(context)
            val wpTheme = repo.getWallpaperTheme()

            val raw: Bitmap = when {
                // 1. Local Offline Music -> prefer real embedded album cover!
                state.isLocal -> {
                    decodeSafeUriBitmap(context, state.artUri, sizePx)
                        ?: run {
                            val bytes = ArtworkGenerator.getMusicArtworkBytes(wpTheme)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }
                }
                // 2. Vietnamese Podcast -> crisp monogram gradient matching Home screen!
                PodcastRepository.isPodcastId(state.mediaId) -> {
                    val podRepo = PodcastRepository(context)
                    val ch = podRepo.channels.firstOrNull { state.mediaId != null && state.mediaId.startsWith("pod_${it.id}_") }
                    val (g0, g1) = when (ch?.id) {
                        "vnexpress" -> "#BE123C" to "#881337"
                        "tuoitre" -> "#0284C7" to "#0C4A6E"
                        "triky" -> "#7C3AED" to "#4C1D95"
                        "diemtin" -> "#E11D48" to "#881337"
                        "hopden" -> "#475569" to "#1E293B"
                        "ntc" -> "#B45309" to "#451A03"
                        else -> state.accentHex to "#0F172A"
                    }
                    renderMonogramBitmap(sizePx, podcastMonogram(ch?.id), g0, g1)
                }
                // 3. International 24/7 -> crisp monogram / vector music icon matching Home screen!
                InternationalCatalog.isInternationalId(state.mediaId) -> {
                    when (state.mediaId) {
                        "intl_bbc" -> renderMonogramBitmap(sizePx, "BBC", "#DC2626", "#7F1D1D")
                        "intl_swissjazz" -> renderMonogramBitmap(sizePx, "", "#D97706", "#78350F", R.drawable.ic_tab_music, context)
                        "intl_groovesalad" -> renderMonogramBitmap(sizePx, "SFM", "#0D9488", "#115E59")
                        "intl_paradise" -> renderMonogramBitmap(sizePx, "RP", "#059669", "#064E3B")
                        "intl_rpmellow" -> renderMonogramBitmap(sizePx, "RPM", "#4F46E5", "#312E81")
                        "intl_fip" -> renderMonogramBitmap(sizePx, "FIP", "#DB2777", "#701A75")
                        else -> renderMonogramBitmap(sizePx, "24/7", state.accentHex, "#0F172A")
                    }
                }
                // 4. VN Radio -> high-contrast frequency cover matching app!
                else -> {
                    val stations = repo.loadConfig().stations
                    val station = stations.firstOrNull { it.id == state.mediaId } ?: stations.firstOrNull()
                    if (station != null) {
                        val customBmp = repo.loadCustomWallpaperBitmap()
                        val bytes = ArtworkGenerator.getStationArtworkBytes(station, wpTheme, customBmp)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else null
                }
            } ?: BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
                ?: Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)

            // Center-crop square scale so non-square song covers never look stretched
            val square = centerCropSquare(raw, sizePx)
            val out = createRoundedBitmap(square, sizePx * 0.22f)
            if (square !== raw && square !== out) square.recycle()
            if (raw !== out) raw.recycle()
            return out
        }

        private fun centerCropSquare(src: Bitmap, sizePx: Int): Bitmap {
            if (src.width == sizePx && src.height == sizePx) return src
            val minSide = minOf(src.width, src.height)
            val sx = (src.width - minSide) / 2
            val sy = (src.height - minSide) / 2
            val dst = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(dst)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(src, Rect(sx, sy, sx + minSide, sy + minSide), Rect(0, 0, sizePx, sizePx), paint)
            return dst
        }

        private fun createRoundedBitmap(src: Bitmap, radiusPx: Float): Bitmap {
            val output = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, src.width, src.height)
            canvas.drawRoundRect(RectF(rect), radiusPx, radiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(src, rect, rect, paint)
            return output
        }

        internal fun servicePendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, RadioPlaybackService::class.java).apply { this.action = action }
            return PendingIntent.getForegroundService(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        internal fun openAppPendingIntent(context: Context, openAction: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = openAction
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            liveState: WidgetState?
        ) {
            val state = resolveState(context, liveState)
            val artBmp = renderArtBitmap(context, state, sizePx = 144)
            val bgBmp = renderTintedCardBitmap(
                width = 512,
                height = 148,
                radiusPx = 38f,
                accentHex = state.accentHex,
                isPlaying = state.isPlaying
            )
            val activeAccent = try {
                blendColor(Color.parseColor(state.accentHex), Color.WHITE, 0.55f)
            } catch (_: Exception) {
                Color.parseColor("#7DD3FC")
            }

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_fm_connect)
                views.setImageViewBitmap(R.id.ivWidgetBg, bgBmp)
                views.setTextViewText(R.id.tvWidgetBadge, state.badgeLabel)
                views.setTextColor(R.id.tvWidgetBadge, if (state.isPlaying) activeAccent else Color.parseColor("#B8FFFFFF"))
                views.setTextViewText(R.id.tvWidgetTitle, state.title)
                views.setTextViewText(R.id.tvWidgetSub, state.subtitle)
                views.setTextColor(R.id.tvWidgetSub, if (state.isPlaying) activeAccent else Color.parseColor("#D1D5DB"))
                views.setImageViewBitmap(R.id.ivWidgetArt, artBmp)
                views.setImageViewResource(
                    R.id.btnWidgetPlay,
                    if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                )

                val openAction = if (state.isPlaying) MainActivity.ACTION_OPEN_PLAYER else MainActivity.ACTION_OPEN_APP
                views.setOnClickPendingIntent(R.id.widgetOpenArea, openAppPendingIntent(context, openAction, 101))
                views.setOnClickPendingIntent(
                    R.id.btnWidgetPrev,
                    servicePendingIntent(context, RadioPlaybackService.ACTION_WIDGET_PREV, 102)
                )
                views.setOnClickPendingIntent(
                    R.id.btnWidgetPlay,
                    servicePendingIntent(context, RadioPlaybackService.ACTION_WIDGET_TOGGLE_PLAY, 103)
                )
                views.setOnClickPendingIntent(
                    R.id.btnWidgetNext,
                    servicePendingIntent(context, RadioPlaybackService.ACTION_WIDGET_NEXT, 104)
                )
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
