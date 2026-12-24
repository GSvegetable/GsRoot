package com.gongshui.timerrootassistant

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
 * Keeps the app in the foreground while a root flow is running.
 *
 * The kernel chain can wait up to four minutes for the root child to write
 * its marker.  With the screen off the system is free to freeze a cached
 * process and to cut the timer that drives that wait.  A foreground service
 * is the platform's answer: the process stays foreground importance for the
 * whole run and the notification tells the user why.
 */
class GsRunService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "Root 流程运行中"
        val text = intent?.getStringExtra(EXTRA_TEXT)?.takeIf { it.isNotBlank() }
            ?: "执行利用链期间保持唤醒；结束或失败后自动停止。"
        val manager = getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Root 流程", NotificationManager.IMPORTANCE_LOW).apply {
                description = "执行利用链时保持进程不被系统冻结。"
                setShowBadge(false)
            }
        )
        val pending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pairing)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        // The run is owned by the window: if the system kills the service the
        // window will close with it, and a restarted service would have nobody
        // to report to.
        return START_NOT_STICKY
    }

    companion object {
        const val CHANNEL_ID = "gsroot_run"
        const val NOTIFICATION_ID = 19_002
        const val EXTRA_TITLE = "gsroot.run.title"
        const val EXTRA_TEXT = "gsroot.run.text"

        /**
         * Starts (or re-notifies) the foreground service.
         *
         * A background process may be refused by the system when it asks for a
         * foreground service; the flow must not fail because of the notice, so
         * the refusal is swallowed here.
         */
        fun start(context: Context, title: String, text: String) {
            val intent = Intent(context, GsRunService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, GsRunService::class.java)) }
        }
    }
}
