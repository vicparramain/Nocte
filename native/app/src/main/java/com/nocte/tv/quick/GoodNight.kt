package com.nocte.tv.quick

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.keys.KeyService
import com.nocte.tv.ui.NocteTheme
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.GoodNightFace
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.RestNight
import kotlinx.coroutines.delay

/**
 * Buenas noches (docs/brisa: buenas-noches), NocteOS's alone (Edition.HOME): the Temporizador's last [LAST_MS] before it turns
 * the TV off. The night comes over whatever is on, the brand's mark closes as an eclipse, and the seconds count; any key keeps
 * the TV on (OK, as it says), but the volume's.
 *
 * It is a window of the key service's, over every app, not a page: what plays under it, Nocte's or another app's, is not paused
 * nor told anything, and goes on until the TV is off. Only where the service is there to turn the TV off; without it, nothing
 * goes off and nothing is said. It goes with the TV's screen, so the morning does not find it.
 */
object GoodNight {
    const val LAST_MS = 20_000L
    /** Still there this long after its hour, Android did not turn the TV off: it goes. */
    private const val LATE_MS = 6_000L
    private const val OUT_MS = 260L

    /** Whether the TV can be put to sleep, so that this may be said. */
    val may: Boolean get() = Edition.HOME && KeyService.current != null

    var shown by mutableStateOf(false)
        private set
    private var leaving by mutableStateOf(false)
    private var window: Window? = null
    private val handler = Handler(Looper.getMainLooper())
    private val late = Runnable { drop() }
    /** The key that kept the TV on, until it comes up. */
    private var held = 0

    /** The last seconds, until [at] (SystemClock.elapsedRealtime). */
    fun open(at: Long) {
        val service = KeyService.current ?: return
        if (!may || window != null || at <= SystemClock.elapsedRealtime()) return
        leaving = false
        window = runCatching { Window(service, at) }.onFailure { Out.w("sleep: no window for the last seconds (${it.javaClass.simpleName})") }.getOrNull() ?: return
        shown = true
        handler.postDelayed(late, at - SystemClock.elapsedRealtime() + LATE_MS)
        Out.i("sleep: Buenas noches")
    }

    /** Someone is there: the TV stays on, and what plays goes on. */
    fun keep(context: Context) {
        if (!shown || leaving) return
        QuickHooks.playback()?.takeIf { it.sleep != null || it.sleeping }?.keepWatching()
        TvSleep.clear(context)
        Out.i("sleep: kept on")
        leave()
    }

    /** The hour was taken off elsewhere. */
    fun leave() {
        if (!shown || leaving) return
        leaving = true
        handler.removeCallbacks(late)
        handler.postDelayed(late, OUT_MS)
    }

    private fun drop() {
        handler.removeCallbacks(late)
        window?.close()
        window = null
        shown = false
        leaving = false
        held = 0
    }

    /** A key while it shows, the remote's or a phone's: taken, its release with it, but the volume's. */
    fun key(context: Context, event: KeyEvent): Boolean {
        if (!shown || event.keyCode in PASSES) return false
        if (event.action == KeyEvent.ACTION_DOWN && held == 0) {
            held = event.keyCode
            keep(context)
        }
        return true
    }

    private val PASSES = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_SLEEP)

    /** The key service's window, with the lifecycle Compose asks of one. */
    private class Window(private val service: KeyService, at: Long) : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        private val manager = service.getSystemService(WindowManager::class.java)
        private val off = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = drop()
        }
        private val root = object : FrameLayout(service) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean = key(service, event) || super.dispatchKeyEvent(event)
        }

        init {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
            root.setViewTreeLifecycleOwner(this)
            root.setViewTreeSavedStateRegistryOwner(this)
            root.isFocusableInTouchMode = true
            root.addView(ComposeView(service).apply { setContent { Night(at) } })
            manager.addView(root, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT))
            root.requestFocus()
            service.registerReceiver(off, IntentFilter(Intent.ACTION_SCREEN_OFF))
        }

        fun close() {
            runCatching { service.unregisterReceiver(off) }
            registry.currentState = Lifecycle.State.DESTROYED
            runCatching { manager.removeViewImmediate(root) }
        }
    }

    @Composable
    private fun Night(at: Long) {
        val context = LocalContext.current
        val look = remember { Looks.load(context) }
        val come = remember { Animatable(0f) }
        LaunchedEffect(Unit) { come.animateTo(1f, tween(COMES_MS)) }
        val there by animateFloatAsState(if (leaving) 0f else 1f, Motion.fade(OUT_MS.toInt()), label = "night")
        NocteTheme {
            CompositionLocalProvider(LocalLook provides look) {
                Board {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = come.value * there }) { RestNight { GoodNightSeconds(at) } }
                }
            }
        }
    }

    /** How long the night takes to come over what is on. */
    private const val COMES_MS = 1_400
}

/** The seconds to [at] (SystemClock.elapsedRealtime), the mark closing with them. */
@Composable
private fun GoodNightSeconds(at: Long) {
    val closing = remember { Animatable(0f) }
    var left by remember { mutableIntStateOf(secondsTo(at, SystemClock.elapsedRealtime())) }
    LaunchedEffect(at) {
        val ms = (at - SystemClock.elapsedRealtime()).coerceAtLeast(0L).toInt()
        closing.animateTo(1f, tween((ms - CLOSED_MS).coerceAtLeast(1), easing = LinearEasing))
    }
    LaunchedEffect(at) {
        while (true) {
            val now = SystemClock.elapsedRealtime()
            left = secondsTo(at, now)
            if (now >= at) break
            delay(((at - now - 1) % 1_000) + 1)
        }
    }
    GoodNightFace(stringResource(R.string.good_night), stringResource(R.string.good_night_in, left), stringResource(R.string.sleep_warning_key)) { closing.value }
}

/** The whole seconds left, the one under way counted: 20 at the start, never none. Pure, tested. */
internal fun secondsTo(at: Long, now: Long): Int = ((at - now + 999) / 1_000).toInt().coerceAtLeast(1)

/** Closed whole this long before the TV goes off. */
private const val CLOSED_MS = 700
