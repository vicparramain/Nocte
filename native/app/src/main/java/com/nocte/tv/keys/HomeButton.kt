package com.nocte.tv.keys

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import com.nocte.tv.Edition
import com.nocte.tv.MainActivity
import com.nocte.tv.Out
import com.nocte.tv.quick.HoldWatch
import com.nocte.tv.update.InstallSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What a press of Home asks, told from the key's times alone (pure, for the tests): let go soon, Nocte; held, the TV's own home. */
internal class HomePress(longPress: () -> Long) {
    enum class Goes { NOCTE, TV, NOWHERE }

    private val hold = HoldWatch(longPress)
    private var down = false
    private var gone = false

    /** Home went down at [at] (uptime ms): when to look whether it is still held, or null for a key's repeat. */
    fun down(at: Long, repeat: Int): Long? {
        if (repeat == 0) {
            down = true
            gone = false
        }
        return hold.down(at, repeat)
    }

    /** The look at [now]: true, once, while the press goes on past the long press: the TV's home, before it is let go. */
    fun due(now: Long): Boolean = hold.due(now).also { if (it) gone = true }

    fun up(at: Long, canceled: Boolean): Goes {
        val held = hold.up(at, canceled)
        val began = down
        down = false
        return when {
            !began || gone || canceled -> Goes.NOWHERE
            held -> Goes.TV
            else -> Goes.NOCTE
        }
    }
}

/**
 * The remote's Home on a friend's TV (Edition.HOME_BUTTON: the shared Nocte's alone): it opens Nocte's desktop over whatever shows,
 * and held it goes to the TV's own home, which so stays one press away. A normal app may do so as an accessibility service that only
 * reads the remote's keys, and only once its person switches it on in the TV's Accesibilidad ([HomeSwitch]): nothing is granted from a
 * computer, and the TV's launcher stays the TV's. It reads nothing of the screen and lets every other key through at once.
 */
class HomeButton : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val press = HomePress { ViewConfiguration.getLongPressTimeout().toLong() }
    private val look = Runnable { if (press.due(SystemClock.uptimeMillis())) tvHome() }

    override fun onServiceConnected() {
        HomeSwitch.connected(this)
        Out.i("home: the button is Nocte's")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        HomeSwitch.gone(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(look)
        HomeSwitch.gone(this)
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> press.down(event.eventTime, event.repeatCount)?.let { at ->
                handler.removeCallbacks(look)
                handler.postAtTime(look, at)
            }
            KeyEvent.ACTION_UP -> {
                handler.removeCallbacks(look)
                when (press.up(event.eventTime, event.isCanceled)) {
                    HomePress.Goes.NOCTE -> nocte()
                    HomePress.Goes.TV -> tvHome()
                    HomePress.Goes.NOWHERE -> Unit
                }
            }
        }
        return true
    }

    /** Nocte's desktop, as the TV's home would open it: whatever was left open over it closes. */
    private fun nocte() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }.onFailure { Out.w("home: Nocte did not open (${it.javaClass.simpleName})") }
    }

    /** Android's own Home, which does not come through here again. */
    private fun tvHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}
}

/** Whether the remote's Home is Nocte's (Ajustes › Ajustes de Android): Android alone switches it on, in its Accesibilidad; Nocte lets go of it by itself. */
object HomeSwitch {
    private var service: HomeButton? = null
    private val connected = MutableStateFlow(false)
    val on: StateFlow<Boolean> get() = connected

    internal fun connected(now: HomeButton) {
        service = now
        connected.value = true
    }

    internal fun gone(was: HomeButton) {
        if (service !== was) return
        service = null
        connected.value = false
    }

    /** The TV's own page that switches it on, or null where it could not: the switch is not offered there. Asks Android: off the main thread. */
    fun page(context: Context): Intent? =
        if (!Edition.HOME_BUTTON || !connected.value && kept(context)) null
        else Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).takeIf {
            context.packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) != null
        }

    /**
     * Whether Android keeps such a service from Nocte: from Android 13 it does so with an app that came as a file, and a TV has no page
     * that lets it (a phone's does): its switch goes back off and says nothing (the emulator, 31 December 2026). Android tells no app
     * whether it is kept; it goes by where Nocte came from, which its own updates carry on (update/SessionInstall.kt).
     */
    private fun kept(context: Context): Boolean = restricted(InstallSource.of(context))

    /** Whether Android keeps it from an app that came from [source] (null where Android does not say, before 13). Pure, tested. */
    internal fun restricted(source: Int?): Boolean =
        source == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE || source == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE

    /** The button back to the TV. */
    fun leave() {
        service?.disableSelf()
        Out.i("home: the button is the TV's again")
    }
}
