package com.pitocoofc.tuxterm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * Foreground service that keeps TuxTerm alive in the background. While it
 * runs, the app shows an ongoing notification. When the user opens the visual
 * interface, the service also keeps the local web server (localhost:8080) on.
 */
class TuxService : Service() {

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        running = true
        val action = intent?.action
        if (action == ACTION_STOP) {
            WebUiServer.stop()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        if (action == ACTION_WEB) {
            WebUiServer.start(this, intent?.getStringExtra(EXTRA_DISTRO))
        }
        val notification = buildNotification(this, WebUiServer.isRunning)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        WebUiServer.stop()
        running = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Segundo plano",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantém o terminal e a interface visual ativos em segundo plano"
        }
        nm.createNotificationChannel(channel)
    }

    @Suppress("DEPRECATION")
    private fun buildNotification(ctx: Context, web: Boolean): Notification {
        val open = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            ctx,
            1,
            Intent(ctx, TuxService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (web) {
            "Interface visual em ${WebUiServer.URL}"
        } else {
            "Terminal ativo em segundo plano"
        }
        return Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_term)
            .setContentTitle("TuxTerm")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Parar", stop).build())
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "tuxterm_bg"
        private const val NOTIF_ID = 1001
        const val ACTION_TERMINAL = "com.pitocoofc.tuxterm.action.BACKGROUND"
        const val ACTION_WEB = "com.pitocoofc.tuxterm.action.WEB"
        const val ACTION_STOP = "com.pitocoofc.tuxterm.action.STOP"
        const val EXTRA_DISTRO = "distro"

        @Volatile
        var running = false
            private set

        /** Starts (or refreshes) the service without the web server. */
        fun startBackground(ctx: Context) {
            try {
                ctx.startForegroundService(
                    Intent(ctx, TuxService::class.java).setAction(ACTION_TERMINAL)
                )
            } catch (_: Throwable) {
            }
        }

        /** Starts the service and the local web server for [distroId]. */
        fun startWeb(ctx: Context, distroId: String?) {
            val intent = Intent(ctx, TuxService::class.java).setAction(ACTION_WEB)
            if (distroId != null) intent.putExtra(EXTRA_DISTRO, distroId)
            ctx.startForegroundService(intent)
        }

        /** Stops the service and the web server. */
        fun stop(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, TuxService::class.java))
            } catch (_: Throwable) {
            }
            running = false
        }
    }
}
