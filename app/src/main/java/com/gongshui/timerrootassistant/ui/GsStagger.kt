package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** How long one block takes to leave, or to arrive. */
private const val GsStaggerBlockMillis = 140f

/** How much later the next block starts. */
private const val GsStaggerStepMillis = 14f

/** How many blocks may fall behind; the ones after that leave together. */
private const val GsStaggerMaxSteps = 7

/** How far a block travels while it leaves, or while it arrives. */
private val GsStaggerShift = 14.dp

/** One phase of a handover: the page that leaves, or the page that comes. */
internal enum class GsStaggerPhase { Exit, Enter }

/**
 * The clock one phase of a handover runs on.
 *
 * The clock is simply the number of milliseconds the phase has been running.
 * Every block of the page asks the clock for its own window, so the blocks
 * leave one after another and arrive one after another instead of all at
 * once.  The clock is read in the draw phase, so a running phase never
 * recomposes the page.
 */
@Stable
internal class GsStaggerClock(
    /** A clock that starts already finished shows a page that is simply there. */
    started: Boolean = false,
) {
    private var elapsed by mutableFloatStateOf(if (started) PhaseMillis else 0f)

    /** Starts the phase over. */
    fun reset() {
        elapsed = 0f
    }

    /** Ends the phase at once. */
    fun finish() {
        elapsed = PhaseMillis
    }

    /** Runs the phase until every block has come or gone. */
    suspend fun run() {
        var previous = 0L
        withFrameNanos { now -> previous = now }
        while (elapsed < PhaseMillis) {
            withFrameNanos { now ->
                elapsed += (now - previous) / 1_000_000f
                previous = now
            }
        }
        elapsed = PhaseMillis
    }

    /** How far the block that comes [index]th has travelled, from zero to one. */
    fun window(index: Int): Float {
        val delay = minOf(index, GsStaggerMaxSteps) * GsStaggerStepMillis
        return ((elapsed - delay) / GsStaggerBlockMillis).coerceIn(0f, 1f)
    }

    companion object {
        /** How long one phase of a handover takes. */
        const val PhaseMillis = GsStaggerMaxSteps * GsStaggerStepMillis + GsStaggerBlockMillis
    }
}

/**
 * The blocks of one page, in the order they stand in it.
 *
 * The scope hands every block its number, so the blocks of the page follow
 * one another when the page hands over to the next one.
 */
@Stable
internal class GsStaggerScope internal constructor(
    private val clock: GsStaggerClock,
    private val phase: GsStaggerPhase,
) {
    private var counter = 0

    /** Starts the order again for a fresh composition of the page. */
    internal fun restart() {
        counter = 0
    }

    /**
     * One block of the page.
     *
     * A block that leaves travels down and fades out.  A block that arrives
     * comes down from above and fades in.  Each block has its own window on
     * the clock, so they move one after another.
     */
    @Composable
    internal fun block(content: @Composable () -> Unit) {
        val index = counter++
        Box(
            Modifier.graphicsLayer {
                val travel = clock.window(index)
                when (phase) {
                    GsStaggerPhase.Exit -> {
                        alpha = 1f - travel
                        translationY = GsStaggerShift.toPx() * travel
                    }
                    GsStaggerPhase.Enter -> {
                        alpha = travel
                        translationY = -GsStaggerShift.toPx() * (1f - travel)
                    }
                }
            },
        ) {
            content()
        }
    }
}
