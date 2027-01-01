package com.nocte.tv.dream

import android.content.Context
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.music.MusicAwake
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicRest
import com.nocte.tv.ui.TonightItem
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.RestGrid
import com.nocte.tv.ui.look.RestHour
import com.nocte.tv.ui.look.Settles
import com.nocte.tv.ui.look.StoneSky
import com.nocte.tv.ui.look.Stones
import com.nocte.tv.ui.skyIcon
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The desktop going to rest (the household, 30 December 2026: «usar de salvapantallas la escena del escritorio»). A little
 * before the TV's own screensaver time, with the desktop on show, its pieces lift off towards the room ([Stones]) and leave its
 * landscape and a small hour; Android then starts Nocte's screensaver, which shows the same ([Reposo]), so nothing is seen to
 * change. A key, or the TV coming back on, and they are back. The key that calls them does nothing else.
 *
 * Only where a screensaver of Nocte's is what comes: chosen as the TV's, or the shared Nocte's own for its music
 * ([MusicRest]); with another's, or none, the desktop stays as it is.
 */
internal object DeskRest {
    /** The desktop has no widgets over its sky, so the sun goes all across it: the screensaver's landscape is the same one. */
    var open = false

    /** The desktop is on top, though Panel rápido may be over it. */
    private var top = false
    /** Panel rápido's Reposo asked for it now. */
    private var asked by mutableStateOf(false)

    /** A key asked for the desktop back. */
    private var called by mutableStateOf(false)
    /** That key, until it comes up. */
    private var held = 0

    /** Whether one of Nocte's screensavers is over the desktop. */
    private val over: Boolean get() = NocteDream.current != null || MusicRest.shown

    fun call() {
        if (Morning.answers) called = true
    }

    /** Panel rápido's Reposo: the desktop goes to rest at once; false where it is not what shows, or another scene is chosen. */
    fun ask(context: Context): Boolean {
        DreamScene.load(context)
        if (!top || DreamScene.scene != RestScene.DESK) return false
        asked = true
        return true
    }

    /** A key while the pieces are off the screen: taken (true), its release with it; the volume and the music's go on through. */
    fun key(event: KeyEvent): Boolean {
        if (held != 0 && event.keyCode == held) {
            if (event.action == KeyEvent.ACTION_UP) held = 0
            return true
        }
        // Before Buenos días could be said: whoever is there wants the desktop
        if (Morning.waiting) {
            if (!MusicRest.passes(event.keyCode)) Morning.giveUp()
            return false
        }
        if (Stones.where != Stones.Where.GOING && Stones.where != Stones.Where.GONE || MusicRest.shown || MusicRest.passes(event.keyCode)) return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            held = event.keyCode
            call()
        }
        return true
    }

    /** The desktop's own watch: [there] while it is on top with nothing over it; [tonight], what Buenos días may tell of today. */
    @Composable
    fun Watch(there: Boolean, tonight: List<TonightItem>) {
        val today by rememberUpdatedState(tonight)
        val context = LocalContext.current
        val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        DisposableEffect(there) {
            top = there
            onDispose { top = false }
        }
        val front = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
        LaunchedEffect(there, front) {
            // Behind the screensaver, or the TV asleep: as they were left
            if (!front) return@LaunchedEffect
            if (!there) return@LaunchedEffect if (Morning.waiting) Unit else Stones.rest()
            // Android counts from when it came back too
            var since = 0L
            if (Stones.away) {
                if (over) snapshotFlow { over }.first { !it }
                if (Morning.waiting) {
                    called = false
                    Morning.tell(context, today) { called }
                }
                Stones.come()
                since = SystemClock.uptimeMillis()
            }
            while (true) {
                val after = withContext(Dispatchers.IO) { after(context) }
                val left = if (after == null) LOOK_MS else maxOf(Quiet.lastKeyAt, since) + after - SystemClock.uptimeMillis()
                if (left > 0 && withTimeoutOrNull(left.coerceAtMost(LOOK_MS)) { snapshotFlow { asked }.first { it } } == null) continue
                // Panel rápido goes from over it first
                if (asked) snapshotFlow { Settles.up }.first { !it }
                asked = false
                called = false
                Out.i("rest: the desktop goes to rest")
                val going = launch { Stones.go() }
                var was = false
                snapshotFlow { called to over }.first { (key, now) -> (key || was && !now).also { was = now } }
                going.cancel()
                Out.i("rest: the desktop comes back")
                Stones.come()
                since = SystemClock.uptimeMillis()
            }
        }
    }

    /** How long after the last key the pieces go; null where no screensaver of Nocte's is to come. */
    private fun after(context: Context): Long? {
        DreamScene.load(context)
        if (DreamScene.scene != RestScene.DESK) return null
        val tv = TvRest.read(context)
        val music = !Edition.TV_SETTINGS && MusicAwake.held && MusicHub.playing
        if (!music && !(tv.dreams && tv.ours && !RestTimes.sleepsFirst(tv.dim, tv.off))) return null
        return MusicRest.after(tv.screenOff)?.minus(LEAD_MS)
    }

    /** Over the desktop and its corner: the hour, while its pieces are away. */
    @Composable
    fun BoxScope.Sky() {
        StoneSky()
        Morning.Layer()
        val out = Stones.where == Stones.Where.GONE && !Morning.waiting && Morning.told == null
        val shows = animateFloatAsState(if (out) 1f else 0f, tween(if (out) HOUR_IN_MS else HOUR_OUT_MS), label = "hour")
        if (!Stones.away && shows.value == 0f) return
        RestingHour(rememberRestPace(null), { shows.value })
    }

    /** The hour is whole this long before the screensaver's time. */
    private const val LEAD_MS = 2_600L
    /** How often it looks again at the TV's settings and the last key. */
    private const val LOOK_MS = 30_000L
    private const val HOUR_IN_MS = 700
    private const val HOUR_OUT_MS = 300
}

/** The desktop at rest's hour and the sky beside it, where they have wandered to; no sky without a recent forecast. */
@Composable
internal fun BoxScope.RestingHour(pace: RestPace, shows: () -> Float) {
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, System.currentTimeMillis() / 1000)
    RestHour("%02d:%02d".format(pace.now.hour, pace.now.minute), shows, Modifier.align(Alignment.BottomStart)
        .padding(start = Cinema.EDGE.dp, bottom = RestGrid.HOUR_FOOT.dp).offset { pace.offset(this) },
        sky?.let { skyIcon(it, pace.now.atZone(java.time.ZoneId.systemDefault()).toEpochSecond()) }, sky?.let { Weather.degrees(it.temperature) }.orEmpty())
}
