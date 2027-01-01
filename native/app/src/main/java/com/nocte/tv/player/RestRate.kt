package com.nocte.tv.player

import android.view.Window
import com.nocte.tv.Older

/**
 * The display's rate while no film nor channel plays, asked for by Nocte's own window.
 *
 * Android keeps, app by app, the rate its surfaces last asked for (dumpsys display's mFrameRateOverrides), and on the
 * Streamer it outlives the film, its surface, Nocte's own process and an update of it: Nocte's screens stayed «at 23.976»
 * for hours after a film on a display at 60. Android then lends the app fewer buffers, and every screen moved at 40 frames
 * a second in place of 60 (30 December 2026; 50 after a channel, which cost less). A window that says its own rate takes
 * that place, whatever was left behind.
 */
internal class RestRate(private val window: Window) {
    private var rest = 0f

    /** [playing], the player has the display's rate to itself; else the window asks for the screens' own. */
    fun set(playing: Boolean) {
        if (!playing) rest = of(Older.display(window.context)?.mode?.refreshRate ?: 0f, rest)
        val wanted = if (playing) 0f else rest
        val attributes = window.attributes
        if (attributes.preferredRefreshRate == wanted) return
        attributes.preferredRefreshRate = wanted
        window.attributes = attributes
    }

    companion object {
        /** The least a display's rate may be to be the screens' own: under it, a film's, not yet let go. */
        private const val LEAST = 49f
        private const val USUAL = 60f

        /** The screens' rate with the display at [now] and [before] theirs the last time (0, none yet). */
        fun of(now: Float, before: Float): Float = when {
            before > 0f -> before
            now >= LEAST -> now
            else -> USUAL
        }
    }
}
