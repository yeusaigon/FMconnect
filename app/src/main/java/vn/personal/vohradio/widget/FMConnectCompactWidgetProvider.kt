package vn.personal.vohradio.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews
import vn.personal.vohradio.R
import vn.personal.vohradio.service.RadioPlaybackService
import vn.personal.vohradio.ui.MainActivity

/**
 * Spotify-style dynamic color-tinted 2x1 Compact Home Screen Widget.
 * Correctly reflects ALL 4 sources: VN Radio, International 24/7, Podcasts, and Local Offline Music.
 */
class FMConnectCompactWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateCompactWidgets(context, appWidgetManager, appWidgetIds, liveState = null)
    }

    companion object {
        fun updateCompactWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            liveState: FMConnectWidgetProvider.WidgetState?
        ) {
            val state = FMConnectWidgetProvider.resolveState(context, liveState)
            val freqLabel = state.compactTitle ?: state.title.take(12)
            val subLabel = state.compactSub ?: if (state.isPlaying) "● Đang phát" else "Chạm phát"

            val artBmp = FMConnectWidgetProvider.renderArtBitmap(context, state, sizePx = 112)
            val bgBmp = FMConnectWidgetProvider.renderTintedCardBitmap(
                width = 280,
                height = 140,
                radiusPx = 38f,
                accentHex = state.accentHex,
                isPlaying = state.isPlaying
            )
            val activeAccent = try {
                val base = Color.parseColor(state.accentHex)
                Color.rgb(
                    (Color.red(base) * 0.45f + 255 * 0.55f).toInt(),
                    (Color.green(base) * 0.45f + 255 * 0.55f).toInt(),
                    (Color.blue(base) * 0.45f + 255 * 0.55f).toInt()
                )
            } catch (_: Exception) {
                Color.parseColor("#7DD3FC")
            }

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_fm_compact)
                views.setImageViewBitmap(R.id.ivCompactBg, bgBmp)
                views.setTextViewText(R.id.tvCompactFreq, freqLabel)
                views.setTextViewText(R.id.tvCompactState, subLabel)
                views.setTextColor(R.id.tvCompactState, if (state.isPlaying) activeAccent else Color.parseColor("#D1D5DB"))
                views.setImageViewBitmap(R.id.ivCompactArt, artBmp)
                views.setImageViewResource(
                    R.id.btnCompactPlay,
                    if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                )

                val openAction = if (state.isPlaying) MainActivity.ACTION_OPEN_PLAYER else MainActivity.ACTION_OPEN_APP
                views.setOnClickPendingIntent(
                    R.id.compactOpenArea,
                    FMConnectWidgetProvider.openAppPendingIntent(context, openAction, 201)
                )
                views.setOnClickPendingIntent(
                    R.id.btnCompactPlay,
                    FMConnectWidgetProvider.servicePendingIntent(context, RadioPlaybackService.ACTION_WIDGET_TOGGLE_PLAY, 202)
                )
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
