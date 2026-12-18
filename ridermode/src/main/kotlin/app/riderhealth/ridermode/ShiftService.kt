package app.riderhealth.ridermode

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Keeps the app running during a shift, with the permanent "Rider Safety is on" notice (spec section 2).
 * The work itself is done by [ShiftManager]; this only stops Android from closing the app.
 */
class ShiftService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Rider Safety", NotificationManager.IMPORTANCE_LOW))
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        val pi = launch?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Rider Safety is on")
            .setOngoing(true)
            .apply { pi?.let { setContentIntent(it) } }
            .build()
        val withLocation = intent?.getBooleanExtra(EXTRA_LOCATION, false) == true
        runCatching {
            if (Build.VERSION.SDK_INT >= 29 && withLocation) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(ID, n)
        }.onFailure { stopSelf() }
        return START_STICKY
    }

    companion object {
        private const val CHANNEL = "rider_safety"
        private const val ID = 4300
        private const val EXTRA_LOCATION = "location"

        fun start(context: Context, withLocation: Boolean) {
            // Android only allows a location service once location is allowed.
            if (!withLocation) return
            runCatching { ContextCompat.startForegroundService(context, Intent(context, ShiftService::class.java).putExtra(EXTRA_LOCATION, true)) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, ShiftService::class.java)) }
        }
    }
}
