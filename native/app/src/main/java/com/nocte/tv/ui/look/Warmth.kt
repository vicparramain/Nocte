package com.nocte.tv.ui.look

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import com.nocte.tv.Edition
import com.nocte.tv.Tuning
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** When Noche cálida begins: never, as night falls ([Evening]'s nightfall), or at an [hour]. */
enum class WarmFrom(val hour: Int?) { NEVER(null), DUSK(null), TEN(22), ELEVEN(23), TWELVE(0) }

/**
 * Noche cálida (docs/brisa: noche-calida): at night the whole interface goes warmer and a little dimmer, by minutes nobody
 * notices ([RAMP] of them), and back at sunrise. [level] is how far it has come, 0 to 1, from the clock alone; [WarmLight]
 * lays it over a window. Where it reaches, the artwork's own evening tone gives way ([eveningTone]): nothing is warmed twice.
 */
object Warmth {
    private const val PREFS = "evening"
    private const val FROM = "warm_from"
    /** It comes, and goes, over this many minutes. */
    const val RAMP = 30
    /** The clock is read this often: a step no eye sees. */
    internal const val EVERY_MS = 15_000L
    /** White, once it has come whole: #FFB46B multiplied in at 42 %, then 16 % darker. */
    private val WHOLE = Color(red = .84f, green = .736f, blue = .635f)

    /** The household's own from ten; the shared Nocte's TV changes its light only once asked to. */
    private val DEFAULT get() = if (Edition.OS) WarmFrom.TEN else WarmFrom.NEVER

    var from by mutableStateOf(WarmFrom.NEVER)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    private var loaded = false
    private var standing = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        from = prefs(context).getString(FROM, null)?.let { kept -> WarmFrom.entries.firstOrNull { it.name == kept } } ?: DEFAULT
    }

    fun set(context: Context, value: WarmFrom) {
        prefs(context).edit().putString(FROM, value.name).apply()
        loaded = true
        from = value
        turn()
    }

    /** The level by the clock now. */
    internal fun turn() {
        if (!standing) level = levelAt(from, LocalDateTime.now(), WeatherKeeper.sky)
    }

    /** How far it has come at [now], beginning at [from], until the sun ([sky]'s, else the month's) is up. Pure, tested. */
    fun levelAt(from: WarmFrom, now: LocalDateTime, sky: Sky?): Float {
        val (rise, dusk) = Evening.night(now, sky)
        val start = if (from == WarmFrom.DUSK) dusk else (from.hour ?: return 0f) * 60
        val day = 24 * 60
        val length = (rise - start).mod(day)
        val since = (now.hour * 60 + now.minute - start).mod(day) + now.second / 60f
        return when {
            since < length -> (since / RAMP).coerceAtMost(1f)
            since < length + RAMP -> 1f - (since - length) / RAMP
            else -> 0f
        }
    }

    /** What white becomes at [level]. */
    fun light(level: Float): Color = lerp(Color.White, WHOLE, level.coerceIn(0f, 1f))

    /** The shots' level, whatever the clock says; null, none. */
    internal fun standIn(it: Float?) {
        standing = true
        level = it ?: 0f
    }
}

/**
 * Noche cálida over a window, the last thing it draws; [free] while no video, game or photo is on it. One flat colour that
 * multiplies what is there: the GPU's own blending, with no buffer, texture or shader of its own, over the part of the screen
 * a frame redraws alone; nothing at all by day. (A layer's ColorMatrix would have the whole screen drawn aside and laid down
 * again in every frame, what look.md 13 measured at 30 frames a second.) What the window leaves clear stays as it is, so a
 * video or another app under it is never touched. The bench's "warm" off takes it out, to measure it.
 */
@Composable
fun WarmLight(free: Boolean) {
    val context = LocalContext.current
    remember {
        Warmth.load(context)
        Warmth.turn()
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Warmth.EVERY_MS)
            Warmth.turn()
        }
    }
    val goal = if (free) Warmth.level else 0f
    val level = animateFloatAsState(goal, tween(if (free) COMES_MS else GOES_MS), label = "warmth")
    if (goal == 0f && level.value == 0f || !Tuning.on("warm")) return
    Spacer(Modifier.fillMaxSize().drawBehind {
        val now = level.value
        if (now > .002f) drawRect(Warmth.light(now), blendMode = BlendMode.Modulate)
    })
}

/** Back from a video, or the setting changed: a moment, never a jump; gone at once as a video opens. */
private const val COMES_MS = 1_400
private const val GOES_MS = 260
