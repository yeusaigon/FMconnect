package vn.personal.vohradio.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import vn.personal.vohradio.data.RadioStation
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

object ArtworkGenerator {
    private val cache = ConcurrentHashMap<String, ByteArray>()

    fun clearCache() {
        cache.clear()
    }

    /** Auto-shrinks text size until measured width fits cleanly inside maxWidthPx. */
    private fun fitTextSize(
        paint: Paint,
        text: String,
        startSizePx: Float,
        maxWidthPx: Float,
        minSizePx: Float
    ): Float {
        var cur = startSizePx
        paint.textSize = cur
        while (cur > minSizePx && paint.measureText(text) > maxWidthPx) {
            cur -= 3f
            paint.textSize = cur
        }
        return cur
    }

    fun getStationArtworkBytes(
        station: RadioStation,
        wallpaperTheme: String = "midnight",
        customBg: Bitmap? = null
    ): ByteArray {
        val customStamp = if (wallpaperTheme == "custom" && customBg != null) customBg.generationId else 0
        val cacheKey = "${station.id}_${station.color}_${wallpaperTheme}_$customStamp"
        return cache.getOrPut(cacheKey) { renderSapphireTunerPng(station, wallpaperTheme, customBg) }
    }

    fun getMusicArtworkBytes(wallpaperTheme: String = "midnight"): ByteArray {
        val cacheKey = "local_music_cover_$wallpaperTheme"
        return cache.getOrPut(cacheKey) { renderMusicDiscPng(wallpaperTheme) }
    }

    private fun renderMusicDiscPng(wallpaperTheme: String): ByteArray {
        val size = 800
        val s = size / 512f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val (topHex, botHex) = when (wallpaperTheme) {
            "crimson" -> "#3A1424" to "#0B070C"
            "titanium" -> "#2D3340" to "#111318"
            "oled" -> "#1A1530" to "#050608"
            else -> "#1C1842" to "#080B14"
        }
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), Color.parseColor(topHex), Color.parseColor(botHex), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), basePaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(size * 0.5f, size * 0.45f, size * 0.62f, Color.parseColor("#8B5CF6"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            alpha = 135
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), glowPaint)

        // Minimalist vinyl groove rings
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * s
            color = Color.argb(55, 255, 255, 255)
        }
        canvas.drawCircle(size * 0.5f, size * 0.48f, 168f * s, ringPaint)
        canvas.drawCircle(size * 0.5f, size * 0.48f, 128f * s, ringPaint)
        canvas.drawCircle(size * 0.5f, size * 0.48f, 84f * s, ringPaint)

        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 110f * s
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("♪", size * 0.5f, size * 0.53f, notePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 226, 232, 240)
            textSize = 30f * s
            letterSpacing = 0.14f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("MUSIC OFFLINE", size * 0.5f, size * 0.87f, labelPaint)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#A855F7") }
        canvas.drawRect(0f, size - 16f * s, size.toFloat(), size.toFloat(), barPaint)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun renderSapphireTunerPng(
        station: RadioStation,
        wallpaperTheme: String,
        customBg: Bitmap?
    ): ByteArray {
        val size = 800
        val s = size / 512f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accent = try {
            Color.parseColor(station.color)
        } catch (_: Exception) {
            Color.parseColor("#0A84FF")
        }

        // Background wallpaper layer (syncs custom photo/theme right into Android Auto!)
        if (wallpaperTheme == "custom" && customBg != null) {
            val scale = maxOf(size.toFloat() / customBg.width, size.toFloat() / customBg.height)
            val srcW = (size / scale).toInt()
            val srcH = (size / scale).toInt()
            val sx = ((customBg.width - srcW) / 2).coerceAtLeast(0)
            val sy = ((customBg.height - srcH) / 2).coerceAtLeast(0)
            canvas.drawBitmap(customBg, Rect(sx, sy, sx + srcW, sy + srcH), Rect(0, 0, size, size), null)
            // Smoked sapphire scrim so typography stays crisp on any photo
            canvas.drawColor(Color.argb(165, 8, 10, 15))
        } else {
            val (topHex, botHex) = when (wallpaperTheme) {
                "oled" -> "#0E1014" to "#050608"
                "titanium" -> "#2A2F3A" to "#111318"
                "crimson" -> "#2B1018" to "#090609"
                else -> "#101E38" to "#080B12" // midnight
            }
            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    Color.parseColor(topHex), Color.parseColor(botHex),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), basePaint)
        }

        // Refined radial tint glow from upper right tuner dial
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.80f, size * 0.18f, size * 0.90f,
                accent, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            alpha = 165
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), glowPaint)

        // Automotive precision dotted tuner dial arcs
        val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f * s
            color = Color.WHITE
            alpha = 72
            pathEffect = DashPathEffect(floatArrayOf(8f * s, 18f * s), 0f)
        }
        canvas.drawCircle(size * 0.86f, size * 0.14f, 145f * s, dialPaint)
        canvas.drawCircle(size * 0.86f, size * 0.14f, 225f * s, dialPaint)

        // Top specular hairline highlight
        val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 255, 255, 255)
            strokeWidth = 3f * s
        }
        canvas.drawLine(0f, 1.5f * s, size.toFloat(), 1.5f * s, specPaint)

        // Minimalist glass capsule badge (no VOH/VOV clutter, never clips inside compact grids)
        val brandText = when {
            station.id.startsWith("intl_") -> "24/7"
            station.id.contains("vov") -> "GT"
            station.id == "am610khz" -> "AM"
            else -> "FM"
        }
        val pillWidth = (if (brandText.length >= 4) 130f else 98f) * s
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) }
        canvas.drawRoundRect(RectF(44f * s, 46f * s, 44f * s + pillWidth, 94f * s), 24f * s, 24f * s, pillPaint)
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * s
            color = Color.argb(46, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(44f * s, 46f * s, 44f * s + pillWidth, 94f * s), 24f * s, 24f * s, pillStroke)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F5F7")
            textSize = 24f * s
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(brandText, 44f * s + pillWidth / 2f, 78f * s, brandPaint)

        val freqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            letterSpacing = -0.03f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val startFreqSize = (when {
            station.freq.length >= 6 -> 112f
            station.freq.length >= 5 -> 132f
            station.freq.length >= 4 -> 166f
            else -> 192f
        }) * s
        fitTextSize(freqPaint, station.freq, startFreqSize, size - 96f * s, 56f * s)
        canvas.drawText(station.freq, 38f * s, size * 0.67f, freqPaint)

        val unitText = when {
            station.id.startsWith("intl_") -> station.unit
            station.id == "am610khz" -> "AM"
            station.id == "vovgthcm" -> "HCM"
            else -> "MHz"
        }
        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 226, 232, 240)
            textSize = 44f * s
            letterSpacing = 0.06f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(unitText, 44f * s, size * 0.80f, unitPaint)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRect(0f, size - 16f * s, size.toFloat(), size.toFloat(), barPaint)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    fun getPodcastArtworkBytes(
        channelId: String,
        badge: String,
        subTag: String,
        colorHex: String,
        wallpaperTheme: String = "midnight"
    ): ByteArray {
        val cacheKey = "pod_art_${channelId}_${colorHex}_$wallpaperTheme"
        return cache.getOrPut(cacheKey) {
            val size = 800
            val s = size / 512f
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val accent = try { Color.parseColor(colorHex) } catch (_: Exception) { Color.parseColor("#7C3AED") }

            val (topHex, botHex) = when (wallpaperTheme) {
                "oled" -> "#111019" to "#050608"
                "titanium" -> "#2A2E38" to "#111318"
                "crimson" -> "#2A121C" to "#090609"
                else -> "#141A33" to "#070911"
            }
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), Color.parseColor(topHex), Color.parseColor(botHex), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(size * 0.78f, size * 0.22f, size * 0.85f, accent, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                alpha = 155
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), glow)

            val pillW = 114f * s
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) }
            canvas.drawRoundRect(RectF(44f * s, 46f * s, 44f * s + pillW, 94f * s), 24f * s, 24f * s, pillPaint)
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F5F5F7")
                textSize = 24f * s
                letterSpacing = 0.08f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("RSS", 44f * s + pillW / 2f, 78f * s, brandPaint)

            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                letterSpacing = -0.02f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val startBadgeSize = (when {
                badge.length >= 7 -> 96f
                badge.length >= 4 -> 132f
                badge.length >= 3 -> 168f
                else -> 192f
            }) * s
            fitTextSize(badgePaint, badge, startBadgeSize, size - 96f * s, 52f * s)
            canvas.drawText(badge, 38f * s, size * 0.67f, badgePaint)

            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 226, 232, 240)
                textSize = 40f * s
                letterSpacing = 0.06f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(subTag, 44f * s, size * 0.80f, subPaint)

            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            canvas.drawRect(0f, size - 16f * s, size.toFloat(), size.toFloat(), barPaint)

            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }
}
