/*
 * Foreground service that keeps the process alive while Bluetooth discovery /
 * RFCOMM transport is active for Listen Together.
 */
package iad1tya.kusical.music.listentogether

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import iad1tya.kusical.music.R
import timber.log.Timber

class BluetoothRoomService : Service() {
    companion object {
        const val CHANNEL_ID = "listen_together_bluetooth_channel"
        const val NOTIFICATION_ID = 2417
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.share)
            .setContentTitle(getString(R.string.listen_together))
            .setContentText(getString(R.string.listen_together_bluetooth_discovery))
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, 0)
            }
        } catch (e: Exception) {
            Timber.tag("BluetoothRoomService").e(e, "Failed to start foreground")
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (e2: Exception) {
                Timber.tag("BluetoothRoomService").e(e2, "Fallback startForeground failed")
                stopSelf()
            }
        }
    }

    private fun ensureChannel() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm?.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.listen_together),
                    NotificationManager.IMPORTANCE_LOW
                )
                channel.description = getString(R.string.listen_together_bluetooth_discovery_desc)
                nm?.createNotificationChannel(channel)
            }
        } catch (e: Exception) {
            Timber.tag("BluetoothRoomService").e(e, "Failed to create notification channel")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
