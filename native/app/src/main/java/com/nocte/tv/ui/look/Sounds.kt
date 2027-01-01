package com.nocte.tv.ui.look

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.R
import java.util.concurrent.Executors

/**
 * The interface's sounds (the household, 31 December 2026), after the brand's eclipse: a deep, soft touch with a glimmer of light as the
 * focus reaches another piece; at OK the halo opens; at Back it closes on the touch; where nothing lies further, the touch alone, lower.
 * Four in all, on every screen, made by native/tools/sounds.py.
 * - A sound answers a key, never a change that came by itself: a page that opens with its focus on a piece says nothing more than its OK.
 * - Never over what plays: a film, a channel, a game, music, another app's.
 * - A held key ticks quieter, and at most once each [SoundGate.HELD_MS].
 * - The TV's volume is theirs. Ajustes › Inicio's switch, as the TV's own system sounds until somebody touches it.
 * The kit's pieces ask for them where they already meet the focus and the edges ([EdgeBump]) and the windows' keys come by [key]: a
 * screen plays none of its own.
 */
object Sounds {
    private const val FILE = "sounds"
    private const val ON = "on"
    /** How many ring at once: a held key's steps, whose tails die away one over another and are never cut. */
    private const val TAILS = 6
    /** What Android takes Nocte's own sounds for: never music, so none keeps the next one quiet. */
    internal val INTERFACE: AudioAttributes by lazy {
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    }

    private enum class Cue(val file: Int) {
        MOVE(R.raw.sound_move), PRESS(R.raw.sound_press), BACK(R.raw.sound_back), EDGE(R.raw.sound_edge)
    }

    var on by mutableStateOf(false)
        private set

    private val gate = SoundGate()
    /** The last piece the focus reached with a sound: the same one again is no move. */
    private var last: Any? = null
    private var app: Context? = null

    /** What speaks to Android's sound: never the interface's thread. The pool and what it loaded are its own. */
    private val out by lazy { Executors.newSingleThreadExecutor { Thread(it, "nocte-sounds") } }
    private var pool: SoundPool? = null
    private val loaded = IntArray(Cue.entries.size)

    fun load(context: Context) {
        app = context.applicationContext
        val kept = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        on = if (kept.contains(ON)) kept.getBoolean(ON, false)
        else Settings.System.getInt(context.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 0) != 0
        if (on) out.execute { ready() }
    }

    fun set(context: Context, on: Boolean) {
        this.on = on
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(ON, on).apply()
        out.execute {
            if (on) ready() else {
                pool?.release()
                pool = null
            }
        }
    }

    /** A key on its way to the screens. [goes]: whether Back has anywhere to go. */
    fun key(event: KeyEvent, goes: () -> Boolean = { true }) {
        if (!on || event.action != KeyEvent.ACTION_DOWN) return
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN ->
                gate.arrow(SystemClock.uptimeMillis(), event.repeatCount)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                gate.other()
                if (event.repeatCount == 0) play(Cue.PRESS, 1f)
            }
            KeyEvent.KEYCODE_BACK -> {
                gate.other()
                if (event.repeatCount == 0 && goes()) play(Cue.BACK, 1f)
            }
        }
    }

    /** The focus on [piece]. */
    internal fun moved(piece: Any) {
        if (!on || piece === last) return
        val volume = gate.moved(SystemClock.uptimeMillis())
        if (volume <= 0f) return
        last = piece
        play(Cue.MOVE, volume)
    }

    /** The focus against an edge. */
    internal fun edge() {
        if (on && gate.edge(SystemClock.uptimeMillis())) play(Cue.EDGE, 1f)
    }

    private fun play(cue: Cue, volume: Float) {
        if (Quiet.playing) return
        out.execute {
            val context = app ?: return@execute
            if (context.getSystemService(AudioManager::class.java)?.isMusicActive == true) return@execute
            ready()?.play(loaded[cue.ordinal], volume, volume, 1, 0, 1f)
        }
    }

    /** The four, loaded: [out]'s thread alone. */
    private fun ready(): SoundPool? {
        pool?.let { return it }
        val context = app ?: return null
        return runCatching {
            SoundPool.Builder().setMaxStreams(TAILS)
                .setAudioAttributes(INTERFACE)
                .build().also { made -> Cue.entries.forEach { loaded[it.ordinal] = made.load(context, it.file, 1) } }
        }.onFailure { Out.w("sounds: none (${it.javaClass.simpleName})") }.getOrNull().also { pool = it }
    }
}

/** Which key a move or an edge answers, and how loud: the keys' times alone (pure, for the tests). One sound for each key. */
internal class SoundGate {
    private var arrowAt = NONE
    private var held = false
    private var movedAt = NONE

    fun arrow(at: Long, repeat: Int) {
        arrowAt = at
        held = repeat > 0
    }

    /** Another key: what moves now is its doing. */
    fun other() {
        arrowAt = NONE
    }

    /** The focus reached another piece: how loud its touch is, 0 for none. */
    fun moved(at: Long): Float {
        if (!answers(at)) return 0f
        if (held && movedAt != NONE && at - movedAt < HELD_MS) return 0f
        arrowAt = NONE
        movedAt = at
        return if (held) HELD else 1f
    }

    /** The key found nothing further: its knock, once, never for a held one. */
    fun edge(at: Long): Boolean {
        if (held || !answers(at)) return false
        arrowAt = NONE
        return true
    }

    private fun answers(at: Long) = arrowAt != NONE && at - arrowAt <= ANSWER_MS

    companion object {
        private const val NONE = -1L
        /** How long after its key a move still is that key's: a list that brings its piece in first takes its time. */
        const val ANSWER_MS = 400L
        const val HELD_MS = 110L
        const val HELD = .5f
    }
}
