package com.nocte.tv.ui.look

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.nocte.tv.weather.Sky
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Nocte's Tono de noche (28 December 2026): from nightfall to sunrise the artwork of Inicio and Inicio en reposo goes
 * quieter, as a room's light does at night: a little dimmer, its colours calmer and a touch warmer ([tone]), the change
 * coming in slowly ([FADE_MS]); and the spotlight changes title no faster than every [SPOT_MS]. Nightfall is
 * [AFTER_SUNSET] after the forecast's sunset (the weather beside the clock's), else the month's usual one in Spain
 * ([USUAL]). On unless the household turns it off ([set]).
 */
object Evening {
    private const val PREFS = "evening"
    private const val ON = "on"
    /** Twilight: the night starts this long after sunset, in minutes. */
    private const val AFTER_SUNSET = 25
    /** How long the artwork takes to turn to the night's tone, and back. */
    const val FADE_MS = 6000
    /** The spotlight's slowest pace at night (Ajustes › Inicio says «cada 20 por la noche»). */
    const val SPOT_MS = 20_000L

    /**
     * Without a forecast, each month's usual sunrise and sunset in mainland Spain, local time, in minutes of the day: the
     * middle of the month, its summer time included.
     */
    private val USUAL = arrayOf(
        8 * 60 + 35 to 18 * 60 + 10, 8 * 60 + 10 to 18 * 60 + 45, 7 * 60 + 30 to 19 * 60 + 15,
        8 * 60 + 0 to 20 * 60 + 45, 7 * 60 + 15 to 21 * 60 + 15, 6 * 60 + 45 to 21 * 60 + 45,
        7 * 60 + 0 to 21 * 60 + 40, 7 * 60 + 30 to 21 * 60 + 5, 8 * 60 + 0 to 20 * 60 + 15,
        8 * 60 + 25 to 19 * 60 + 20, 8 * 60 + 5 to 18 * 60 + 0, 8 * 60 + 30 to 17 * 60 + 50,
    )

    @Volatile
    private var on: Boolean? = null

    /** Whether the night's tone and pace are on: on unless the household turned them off. */
    fun on(context: Context): Boolean =
        on ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ON, true).also { on = it }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ON, value).apply()
        on = value
    }

    /** Whether [now] is night: past nightfall or before sunrise, by [sky]'s sun where a forecast is kept, else the month's. */
    fun at(now: LocalDateTime, sky: Sky?): Boolean {
        val minute = now.hour * 60 + now.minute
        val usual = USUAL[now.monthValue - 1]
        val rise = sky?.let { minuteOf(it.sunrise) } ?: usual.first
        val set = sky?.let { minuteOf(it.sunset) } ?: usual.second
        return minute >= set + AFTER_SUNSET || minute < rise
    }

    /** A time of the forecast's (seconds since 1970) as minutes of the local day. */
    private fun minuteOf(seconds: Long): Int {
        val time = Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault())
        return time.hour * 60 + time.minute
    }

    /** The spotlight's pace: [ms] by day, [SPOT_MS] at least at night. */
    fun spotMs(ms: Long, evening: Boolean): Long = if (evening) maxOf(ms, SPOT_MS) else ms

    /**
     * The artwork's tone at [t] (0 by day, 1 at night): its colours 18 % calmer (towards their own grey), then red, green
     * and blue kept at 92, 89 and 82 %; none by day.
     */
    fun tone(t: Float): ColorFilter? {
        if (t <= .002f) return null
        val k = t.coerceAtMost(1f)
        val s = 1f - .18f * k
        val gains = floatArrayOf(1f - .08f * k, 1f - .11f * k, 1f - .18f * k)
        // Rec. 709's weights: the grey each colour calms towards
        val weights = floatArrayOf(.2126f, .7152f, .0722f)
        val m = FloatArray(20)
        for (row in 0 until 3) {
            for (col in 0 until 3) m[row * 5 + col] = gains[row] * (weights[col] * (1f - s) + if (row == col) s else 0f)
        }
        m[18] = 1f
        return ColorFilter.colorMatrix(ColorMatrix(m))
    }
}

/** The night's tone, 0 to 1, coming in over [Evening.FADE_MS] as [evening] turns. */
@Composable
fun eveningTone(evening: Boolean): State<Float> =
    animateFloatAsState(if (evening) 1f else 0f, tween(Evening.FADE_MS, easing = LinearEasing), label = "evening")
