package vn.personal.vohradio.service

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import vn.personal.vohradio.data.StationRepository

/**
 * Opt-in Car Bluetooth auto-play / auto-pause receiver.
 * Strictly inert unless user enabled the toggle AND selected a paired car Bluetooth device.
 */
class CarBluetoothReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != BluetoothDevice.ACTION_ACL_CONNECTED &&
            action != BluetoothDevice.ACTION_ACL_DISCONNECTED
        ) {
            return
        }
        val repo = StationRepository(context)
        if (!repo.isBtAutoTriggerEnabled()) return
        val savedAddr = repo.getBtCarDeviceAddress()?.trim().orEmpty()
        if (savedAddr.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        val addr = try { device?.address } catch (_: SecurityException) { null } ?: return
        if (!addr.equals(savedAddr, ignoreCase = true)) return

        val svcIntent = Intent(context, RadioPlaybackService::class.java).apply {
            this.action = if (action == BluetoothDevice.ACTION_ACL_CONNECTED) {
                RadioPlaybackService.ACTION_BT_CAR_CONNECTED
            } else {
                RadioPlaybackService.ACTION_BT_CAR_DISCONNECTED
            }
        }
        try {
            if (action == BluetoothDevice.ACTION_ACL_CONNECTED) {
                ContextCompat.startForegroundService(context, svcIntent)
            } else {
                context.startService(svcIntent)
            }
        } catch (_: Throwable) {
            // Gracefully ignore Android 12+ background start restrictions on strict OEM ROMs
        }
    }
}
