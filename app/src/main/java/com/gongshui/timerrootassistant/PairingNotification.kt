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
import androidx.core.app.RemoteInput

/**
 * The pairing offer that does not need this app in front.
 *
 * The system holds its pairing dialog on top of everything, so the code can
 * only be typed from somewhere else.  The notification is that somewhere else:
 * it carries an input of its own, so the code is typed straight into the
 * notification and sent from there, the way Shizuku asks for it.  Tapping the
 * notification still opens the small window, for the case where the port has
 * to be read by hand as well.
 */
object PairingNotification {

    const val CHANNEL_ID = "gsroot_pairing"
    const val ACTION_REPLY = "com.gongshui.timerrootassistant.action.PAIRING_REPLY"
    const val EXTRA_PORT = "pairing_port"

    /** The key the typed code arrives under. */
    const val EXTRA_CODE = "pairing_code"

    private const val NOTIFICATION_ID = 19_001

    /**
     * Posts the notification.
     *
     * [port] is the pairing port the device advertises.  Without it the
     * notification waits for the port and asks for the code afterwards.
     */
    fun post(context: Context, port: Int? = null) {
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
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pairing)
            .setContentTitle("无线配对")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
        if (port != null && port in 1..65535) {
            builder.setContentText("在系统窗口里点「使用配对码配对设备」，把 6 位配对码填在下面的输入框里。")
            builder.addAction(replyAction(context, port))
        } else {
            builder.setContentText("正在寻找本机的配对端口… 也可以把「端口 配对码」一起填进下面的输入框。")
            builder.addAction(replyAction(context, null))
        }
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }

    /** Removes the notification once the pairing is through. */
    fun dismiss(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /**
     * The reply action: an input of its own, so the code is typed into the
     * notification and sent from there.
     *
     * With a known port only the code is asked for.  Without one the input
     * takes the port and the code together, because the pairing dialog shows
     * both and the port is the part a phone cannot read on its own.
     */
    private fun replyAction(context: Context, port: Int?): NotificationCompat.Action {
        val known = port != null && port in 1..65535
        val remoteInput = RemoteInput.Builder(EXTRA_CODE)
            .setLabel(if (known) "配对码" else "端口 配对码")
            .build()
        val reply = Intent(context, PairingInputReceiver::class.java)
            .setAction(ACTION_REPLY)
        if (known) reply.putExtra(EXTRA_PORT, port)
        val pending = PendingIntent.getBroadcast(
            context,
            1,
            reply,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Action.Builder(
            R.drawable.ic_stat_pairing,
            if (known) "输入配对码" else "输入端口和配对码",
            pending,
        )
            .addRemoteInput(remoteInput)
            .build()
    }
}
