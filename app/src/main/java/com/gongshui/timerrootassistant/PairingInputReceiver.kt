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
 *
 * The input takes the port and the code together when the port was not
 * known yet: the pairing dialog shows both, and the port is the part that
 * cannot be read from the device on its own.
 */
class PairingInputReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val typed = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(PairingNotification.EXTRA_CODE)
            ?.toString()
            ?.trim()
            .orEmpty()
        if (typed.isEmpty()) return

        val port = intent.getIntExtra(PairingNotification.EXTRA_PORT, -1)
        val code: String
        val portToUse: Int
        if (port in 1..65535) {
            portToUse = port
            code = typed.filter { it.isDigit() }
        } else {
            val parts = typed.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }
            if (parts.size < 2) return
            portToUse = parts[0].toIntOrNull() ?: return
            code = parts[1]
        }
        if (portToUse !in 1..65535) return
        if (!code.matches(Regex("[0-9]{6}"))) return

        context.getSharedPreferences(PENDING, Context.MODE_PRIVATE).edit()
            .putInt(PairingNotification.EXTRA_PORT, portToUse)
            .putString(PairingNotification.EXTRA_CODE, code)
            .apply()
        context.sendBroadcast(
            Intent(PairingActivity.ACTION_PAIR)
                .setPackage(context.packageName)
                .putExtra(PairingActivity.EXTRA_PORT, portToUse.toString())
                .putExtra(PairingActivity.EXTRA_CODE, code),
        )
    }

    companion object {
        /** Where a code that arrived while the app was away is kept. */
        const val PENDING = "gsroot_pairing_pending"
    }
}
