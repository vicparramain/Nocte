package com.nocte.tv.music

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.dream.ReposoOver
import com.nocte.tv.ui.look.Board
import kotlinx.coroutines.delay

/**
 * The shared Nocte's music and the TV's sleep (Edition: MUSIC without TV_SETTINGS). Google TV puts the TV to sleep a while
 * after the last key (Settings.Secure sleep_timeout), music or not, and the music with it; NocteOS holds that sleep off
 * while music plays ([MusicAwake]), a write only the computer's grant lets. An ordinary app may keep its own window's
 * screen on, which Android honours before its screensaver and its sleep alike: while Música holds ([MusicAwake.held]:
 * playing, and its minute's grace after a pause or a stop) Nocte's window keeps the screen on ([keep]), so while Nocte
 * is in front the TV neither dims into its screensaver nor sleeps. In the screensaver's place, at the TV's own time
 * without a key (Settings.System screen_off_timeout, which any app reads), Nocte shows Inicio en reposo itself, the song
 * under its clock ([Layer]), until a key; never over a video, a game or the wizard.
 *
 * What it cannot do: with another app in front, or Google TV's home, the TV's own times rule, as with any app's music;
 * and Android's question after hours without a key (attentive_timeout) still comes, as it does in NocteOS.
 */
object MusicRest {
    /** The screensaver's time where the TV says none it can read: Google TV's own, ten minutes. */
    const val DEFAULT_AFTER_MS = 10 * 60_000L
    /** Shorter than this, still this: a key's press and Inicio en reposo never meet. */
    const val LEAST_AFTER_MS = 30_000L
    /** Longer than this is never: Android's own "never" is Integer.MAX_VALUE ms. */
    const val NEVER_PAST_MS = 24 * 60 * 60_000L

    /** Inicio en reposo over Nocte now, for the music. */
    var shown by mutableStateOf(false)
        private set

    /** The press of the key that closes it: a release alone (a key held as it came) does nothing. */
    private var armed = false

    /** What [keep] last did to the window: null before its first word. */
    private var keeping: Boolean? = null

    /** Nocte's window keeps the screen on while the music holds ([MusicAwake.held]), and lets it go after. */
    fun keep(window: Window, held: Boolean) {
        if (held) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val was = keeping
        keeping = held
        if (was == null && !held || was == held) return
        Out.i(if (held) "rest: music plays, Nocte keeps the screen on" else "rest: the music is quiet, the TV's own times again")
    }

    /**
     * A key while Inicio en reposo shows: taken (true), its press arming and its release closing it, so it never reaches the
     * screen under it. The volume and the media keys go on through, as the TV's own screensaver lets them.
     */
    fun key(event: KeyEvent): Boolean {
        if (!shown || passes(event.keyCode)) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> armed = true
            KeyEvent.ACTION_UP -> if (armed) close("a key")
        }
        return true
    }

    private fun close(by: String) {
        armed = false
        if (!shown) return
        shown = false
        Out.i("rest: Inicio en reposo closed by $by")
    }

    /**
     * Inicio en reposo for the music, in MainActivity's layers over everything; [busy] while a video, a game or the wizard
     * is in front, when it never comes (and goes, if it showed).
     */
    @Composable
    fun Layer(busy: Boolean) {
        if (Edition.TV_SETTINGS) return
        val context = LocalContext.current
        val held = MusicAwake.held
        LaunchedEffect(held, busy) {
            if (!held || busy) {
                close(if (busy) "a video" else "the music's end")
                return@LaunchedEffect
            }
            val after = after(read(context))
            if (after == null) {
                Out.i("rest: the TV's screensaver never comes, nor Inicio en reposo")
                return@LaunchedEffect
            }
            while (true) {
                val idle = SystemClock.uptimeMillis() - Quiet.lastKeyAt
                if (!shown && due(idle, after, MusicHub.playing)) {
                    armed = false
                    shown = true
                    Out.i("rest: Inicio en reposo over Nocte, for the music")
                }
                delay(if (shown) 5_000L else (after - idle).coerceIn(1_000L, 30_000L))
            }
        }
        AnimatedVisibility(shown, enter = fadeIn(tween(FADE_IN_MS)), exit = fadeOut(tween(FADE_OUT_MS))) {
            Board { ReposoOver() }
        }
    }

    /** The TV's screensaver time as Android keeps it (Settings.System screen_off_timeout, ms); null where unread. */
    private fun read(context: Context): Long? =
        runCatching { Settings.System.getLong(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT) }.getOrNull()

    /**
     * When Inicio en reposo comes after the last key, by the TV's own screensaver time [setting] (ms, null where it could
     * not be read): that time, at least [LEAST_AFTER_MS]; null for never (zero or less, or past [NEVER_PAST_MS]).
     */
    fun after(setting: Long?): Long? = when {
        setting == null -> DEFAULT_AFTER_MS
        setting <= 0 || setting > NEVER_PAST_MS -> null
        else -> setting.coerceAtLeast(LEAST_AFTER_MS)
    }

    /** Whether Inicio en reposo is due: [idle] ms since the last key reached [after], and the music plays ([playing]). */
    fun due(idle: Long, after: Long, playing: Boolean): Boolean = playing && idle >= after

    /** The keys Inicio en reposo lets through without closing: the volume, and the music's own. */
    fun passes(code: Int): Boolean = code in PASSING

    private val PASSING = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_STOP, KeyEvent.KEYCODE_HEADSETHOOK)

    private const val FADE_IN_MS = 900
    private const val FADE_OUT_MS = 240
}
