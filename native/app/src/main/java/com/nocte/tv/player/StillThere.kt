package com.nocte.tv.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * ¿Sigues ahí? (Ajustes › Reproducción, on by default; Kodyfin's rule with Netflix's time): whether the next episode's
 * card asks, in place of its countdown, before another episode follows by itself. It asks on the third episode in a row
 * that played with no key (the first, started by hand, counts), or once the next one would start an hour and a half after
 * the last key, whichever comes first: two long episodes, or a key early in the first of three, played on for hours before
 * it asked (the household, December 2026: «El ¿Sigues ahí? no parece funcionar»). Only where an episode would follow
 * by itself: Sin cuenta atrás starts nothing alone, so it never asks. Unanswered, playback stops at the episode's end.
 * Pure, so its rules are tested on the PC.
 */
internal object StillThere {
    /** Episodes that followed by themselves, with no key, before the one whose card asks: the third in a row asks. */
    const val IN_A_ROW = 2

    /** The time with no key at which the card asks, counted to where the next episode would start (Netflix's). */
    const val IDLE_MS = 90 * 60 * 1000L

    /**
     * Whether the card asks: ¿Sigues ahí? [on] and an episode that would follow by itself ([follows]: a countdown set),
     * with [chain] episodes in a row followed by themselves and no key since, or [idleMs] since the last key and the
     * [leftMs] before the next one would start reaching [IDLE_MS].
     */
    fun asks(on: Boolean, follows: Boolean, chain: Int, idleMs: Long, leftMs: Long): Boolean =
        on && follows && (chain >= IN_A_ROW || idleMs + leftMs.coerceAtLeast(0L) >= IDLE_MS)
}

/**
 * ¿Sigues ahí? for the episode on show: decided once, as its card first comes due ([decide]), so what the card says and
 * what the end does agree (with the time in the rule, an end deciding again would stop playback after a card that had
 * not asked); a key after that ([key]) answers it, so a card that comes again counts down, and the next episode plays at
 * the end. A new episode starts again ([reset]).
 */
@Stable
internal class StillQuestion {
    /** What was decided: null until this episode's card first came due. */
    var asks by mutableStateOf<Boolean?>(null)
        private set

    /** A key came since it was decided: someone is there. */
    var answered = false
        private set

    /** The card asks: decided so, and no key since. */
    val asking: Boolean get() = asks == true && !answered

    /** Decided as the card first comes due; once an episode. */
    fun decide(asks: Boolean) {
        if (this.asks != null) return
        this.asks = asks
        answered = false
    }

    /** A key: an asked question has its answer. One before the question counted in its rule already. */
    fun key() {
        if (asks != null) answered = true
    }

    /** At the episode's end: whether playback stops, unanswered; decided now ([decideNow]) where no card came. */
    fun stops(decideNow: () -> Boolean): Boolean {
        if (asks == null) decide(decideNow())
        return asking
    }

    fun reset() {
        asks = null
        answered = false
    }
}
