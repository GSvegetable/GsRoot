package com.gongshui.timerrootassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput

/**
 * The pairing code that was typed into the notification.
 *
 * It goes to the activity that owns the pairing session.  The values are
 * kept as well, so a code that was sent while the app was in the background
 * is not lost.
 */
class PairingInputReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val code = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(PairingNotification.EXTRA_CODE)
            ?.toString()
            ?.trim()
            .orEmpty()
        val port = intent.getIntExtra(PairingNotification.EXTRA_PORT, -1)
        if (code.isEmpty() || port !in 1..65535) return
        context.getSharedPreferences(PENDING, Context.MODE_PRIVATE).edit()
            .putInt(PairingNotification.EXTRA_PORT, port)
            .putString(PairingNotification.EXTRA_CODE, code)
            .apply()
        context.sendBroadcast(
            Intent(PairingActivity.ACTION_PAIR)
                .setPackage(context.packageName)
                .putExtra(PairingActivity.EXTRA_PORT, port.toString())
                .putExtra(PairingActivity.EXTRA_CODE, code),
        )
    }

    companion object {
        /** Where a code that arrived while the app was away is kept. */
        const val PENDING = "gsroot_pairing_pending"
    }
}
