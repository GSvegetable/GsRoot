package com.gongshui.timerrootassistant.root

import android.content.Context
import android.os.PowerManager
import com.gongshui.timerrootassistant.GsRunService

/**
 * Holds the device awake and the app in the foreground for one root flow.
 *
 * Both halves matter.  The wake lock keeps the CPU running with the screen
 * off, and the foreground service keeps the process out of the freezer.  A
 * run that loses either one looks like a chain failure to the user — the
 * session is torn down while the root child is still working.
 *
 * [begin] and [end] bracket a run; [update] only moves the notification text
 * as the flow advances.  Every call is safe from any thread and every failure
 * is swallowed: a refused wake lock must never stop a root flow.
 */
class GsRunGuard(context: Context) {

    private val app = context.applicationContext
    private val power = app.getSystemService(PowerManager::class.java)
    private val lock = Any()
    private var wakeLock: PowerManager.WakeLock? = null

    /** Takes the wake lock and starts the foreground service. */
    fun begin(title: String, text: String) {
        synchronized(lock) {
            if (wakeLock == null) {
                wakeLock = runCatching {
                    power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)?.apply {
                        setReferenceCounted(false)
                        acquire(WAKE_LOCK_TIMEOUT_MS)
                    }
                }.getOrNull()
            }
        }
        GsRunService.start(app, title, text)
    }

    /** Moves the notification to the current stage of the run. */
    fun update(title: String, text: String) {
        val held = synchronized(lock) { wakeLock != null }
        if (held) GsRunService.start(app, title, text)
    }

    /** Releases the wake lock and stops the foreground service. */
    fun end() {
        val held = synchronized(lock) {
            val current = wakeLock
            wakeLock = null
            current
        }
        runCatching { held?.takeIf { it.isHeld }?.release() }
        GsRunService.stop(app)
    }

    companion object {
        private const val WAKE_LOCK_TAG = "GsRoot:run"
        // Longer than the longest wait of any chain (240 s), short enough that
        // a process killed mid-run does not keep the device awake for hours.
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L
    }
}
