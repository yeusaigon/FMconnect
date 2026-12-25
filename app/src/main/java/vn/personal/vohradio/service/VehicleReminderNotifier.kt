package vn.personal.vohradio.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import vn.personal.vohradio.R
import vn.personal.vohradio.data.DriverToolsRepository
import vn.personal.vohradio.data.VehicleCareEvaluator
import vn.personal.vohradio.ui.MainActivity

/**
 * Local system notification helper for Vehicle Expiry Reminders (Đăng kiểm, Bảo hiểm, Thay nhớt).
 * Uses zero background exact-alarm permissions; checks cleanly on app open & car Bluetooth connect,
 * and supports an instant "Test thông báo" button.
 */
object VehicleReminderNotifier {
    const val CHANNEL_ID = "fm_vehicle_reminders"
    private const val NOTIF_ID_DUE = 3201
    private const val NOTIF_ID_TEST = 3202

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Nhắc hạn xe (Đăng kiểm / Bảo hiểm / Nhớt)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Thông báo nhắc trước khi xe đến hạn đăng kiểm, bảo hiểm TNDS hoặc thay nhớt"
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }

    fun checkAndNotifyDue(context: Context, english: Boolean = false): String? {
        val repo = DriverToolsRepository(context)
        val info = repo.loadVehicleCare()
        if (!info.remindersEnabled) return null
        val today = VehicleCareEvaluator.todayKey()
        val due = VehicleCareEvaluator.findDueItems(info, today)
        if (due.isEmpty()) return null
        val summary = VehicleCareEvaluator.buildReminderSummary(info, due, english)
        if (info.lastNotifiedDate != today && hasNotificationPermission(context)) {
            postNotification(
                context = context,
                notifId = NOTIF_ID_DUE,
                title = if (english) "FM Connect · Vehicle Care Reminder" else "FM Connect · Nhắc hạn xe",
                body = summary
            )
            repo.markVehicleNotifiedToday(today)
        }
        return summary
    }

    fun sendTestNotification(context: Context, english: Boolean = false): Boolean {
        if (!hasNotificationPermission(context)) return false
        val repo = DriverToolsRepository(context)
        val info = repo.loadVehicleCare()
        val due = VehicleCareEvaluator.findDueItems(info)
        val body = if (due.isNotEmpty()) {
            VehicleCareEvaluator.buildReminderSummary(info, due, english)
        } else if (english) {
            "Sample alert: Inspection due in 12 days · Insurance due in 9 days. Tap to open FM Connect."
        } else {
            "Thông báo thử: Đăng kiểm còn 12 ngày · Bảo hiểm TNDS còn 9 ngày. Chạm để mở FM Connect."
        }
        postNotification(
            context = context,
            notifId = NOTIF_ID_TEST,
            title = if (english) "FM Connect · Vehicle Reminder (Test)" else "FM Connect · Nhắc hạn xe (Thử nghiệm)",
            body = body
        )
        return true
    }

    private fun postNotification(context: Context, notifId: Int, title: String, body: String) {
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tab_radio)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notifId, notif)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; ignore safely
        }
    }
}
