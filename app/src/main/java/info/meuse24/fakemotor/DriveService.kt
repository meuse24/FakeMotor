package info.meuse24.fakemotor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log

/**
 * Hält den Motorton bei gesperrtem Bildschirm und in Live auch beim App-Wechsel aktiv. Motor und
 * Sensoren gehören weiter dem [EngineViewModel]; der Dienst liefert nur Benachrichtigung und Recht
 * auf Hintergrundbetrieb.
 */
class DriveService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ENGINE) {
            onStopRequest?.invoke()
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            showNotification()
        } catch (e: RuntimeException) {
            // Ohne Freigabe verweigert Android den Start; die Fahrt endet dann beim Verlassen der App.
            Log.e("DriveService", "Hintergrundbetrieb nicht möglich", e)
            stopSelf()
            return START_NOT_STICKY
        }
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FakeMotor:fahrt")
                .apply { acquire(MAX_DRIVE_MILLIS) }
        }
        isRunning = true
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    /** Die App wurde aus der Übersicht gewischt. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        onStopRequest?.invoke()
        stopSelf()
    }

    private fun showNotification() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.motor_notification_title), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, DriveService::class.java).setAction(ACTION_STOP_ENGINE), PendingIntent.FLAG_IMMUTABLE,
        )
        val live = locationWanted
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(if (live) R.string.notification_title else R.string.motor_notification_title))
            .setContentText(getString(if (live) R.string.notification_text else R.string.motor_notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notification), getString(R.string.engine_stop), stop,
                ).build(),
            )
        if (Build.VERSION.SDK_INT >= 31) {
            notification.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val media = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            val location = if (live) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            val bluetooth = if (obdWanted && canConnectObd()) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
            try {
                startForeground(NOTIFICATION, notification.build(), media or location or bluetooth)
            } catch (e: SecurityException) {
                // Aus dem Auto gestartet, ohne dass die App offen ist: Der Ton läuft, GPS erst nach dem Öffnen.
                Log.w("DriveService", "Kein Standort im Hintergrund", e)
                startForeground(NOTIFICATION, notification.build(), media)
            }
        } else {
            startForeground(NOTIFICATION, notification.build())
        }
    }

    companion object {
        var locationWanted = false
        var obdWanted = false

        /** Wahr, sobald die Fahrt auch ohne sichtbare App weiterlaufen darf. */
        @Volatile var isRunning = false
            private set

        /** „Motor stoppen“ in der Benachrichtigung; wird im Haupt-Thread aufgerufen. */
        var onStopRequest: (() -> Unit)? = null

        private const val CHANNEL = "drive"
        private const val NOTIFICATION = 1
        private const val ACTION_STOP_ENGINE = "stop"
        private const val MAX_DRIVE_MILLIS = 12 * 60 * 60 * 1000L

        /** Nur aufrufen, solange die App sichtbar oder mit Android Auto verbunden ist. */
        fun start(context: Context) {
            try {
                context.startService(Intent(context, DriveService::class.java))
            } catch (e: IllegalStateException) {
                Log.w("DriveService", "App ist nicht sichtbar", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DriveService::class.java))
        }
    }
}
