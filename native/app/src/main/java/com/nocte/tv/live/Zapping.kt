package com.nocte.tv.live

/**
 * A channel's number as it is typed, on the remote's digits or on the phone's pad (Nocte en el móvil): its [digits]
 * and when the last of them came ([at]). Shown in a box over the channel, its channel goes on [PAUSE_MS] after the last
 * digit, at once where no longer number is on the dial (on a dial of 25, a 2 waits for another digit and a 3 does
 * not), or with OK. Pure, tested.
 */
data class Typed(val digits: String, val at: Long) {
    /** The number typed, a 0 before it or not ("07" is the 7). */
    val number: Int get() = digits.toIntOrNull() ?: 0

    /** Whether no other digit can follow on a dial of [size]: no number on it starts with these digits and is longer. */
    fun whole(size: Int): Boolean = digits.length >= MAX_DIGITS || number.toLong() * 10 > size

    /** When its channel goes on, on a dial of [size]: at once when [whole], else [PAUSE_MS] after the last digit. */
    fun due(size: Int): Long = if (whole(size)) at else at + PAUSE_MS

    /** [digit] typed at [now]: this number with it after, once it is whole or its pause has gone, a new one. */
    fun then(digit: Int, now: Long, size: Int): Typed =
        if (whole(size) || now >= due(size)) first(digit, now) else Typed(digits + digit.coerceIn(0, 9), now)

    companion object {
        /** The pause after a digit before its number's channel goes on: as long as a TV's own (a second and a half). */
        const val PAUSE_MS = 1_500L

        /** The longest number typed: a dial of thousands of channels at most. */
        const val MAX_DIGITS = 4

        /** A number begun with [digit] at [now]. */
        fun first(digit: Int, now: Long): Typed = Typed(digit.coerceIn(0, 9).toString(), now)

        /** The remote's digit keys' digit (KEYCODE_0 to KEYCODE_9, and the number pad's), else null. */
        fun digitOf(keyCode: Int): Int? = when (keyCode) {
            in KEY_0..KEY_9 -> keyCode - KEY_0
            in NUMPAD_0..NUMPAD_9 -> keyCode - NUMPAD_0
            else -> null
        }

        // android.view.KeyEvent's codes, here as numbers so the tests need no Android
        private const val KEY_0 = 7
        private const val KEY_9 = 16
        private const val NUMPAD_0 = 144
        private const val NUMPAD_9 = 153
    }
}

/**
 * The channel on and the one before it ([previous]): over the video Left, and the remote's last channel key, put the one
 * before back on, and again the other, as a TV's last channel does. Pure, tested.
 */
data class Recent(val current: String? = null, val previous: String? = null) {
    /** [key] put on: the one on until now becomes the one before. */
    fun tuned(key: String): Recent = if (key == current) this else Recent(key, current)
}

/** The channels last on in this run of Nocte, whichever way they were put on: the list, the channel keys, a number. */
object LastChannel {
    @Volatile
    var recent = Recent()
        private set

    fun tuned(key: String) {
        recent = recent.tuned(key)
    }

    /** The shots' and the tests' start: nothing on before. */
    fun forget() {
        recent = Recent()
    }
}
