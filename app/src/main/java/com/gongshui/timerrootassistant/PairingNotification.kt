package com.gongshui.timerrootassistant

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

/**
 * The pairing offer that does not need this app in front.
 *
 * The system holds its pairing dialog on top of everything, so the code can
 * only be typed from somewhere else.  A notification is that somewhere else: it
 * opens a small window over the system page, the way a chat client offers the
 * code while the system dialog is still up.
 */
object PairingNotification {

    private const val CHANNEL_ID = "gsroot_pairing"
    private const val NOTIFICATION_ID = 19_001

    /** Posts the notification, unless the user has not allowed notifications. */
    fun post(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "无线配对", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "系统页面显示配对码时，从通知直接填写。"
            }
        )
        val intent = Intent(context, PairingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pairing)
            .setContentTitle("无线配对")
            .setContentText("在系统窗口里点「使用配对码配对设备」，然后点这里填写端口和配对码。")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        // The system may refuse the notification even when the permission
        // is there; the pairing window is offered anyway.
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }
}