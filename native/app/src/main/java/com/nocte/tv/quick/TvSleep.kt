package com.nocte.tv.quick

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.Out
import com.nocte.tv.keys.KeyService
import com.nocte.tv.music.MusicHub

/**
 * Panel rápido's Temporizador, NocteOS's alone (Edition.HOME: only its key service may put the TV to sleep): the TV goes off at
 * an hour, whatever is on, Nocte's page, music, a game or another app. A video of Nocte's takes the hour for its own Temporizador
 * (player/Playback.kt: its warning a minute before, its fade to black) and gives it back as it ends, so it stands once the
 * player is left. Its last 20 seconds are Buenas noches' ([GoodNight]), over whatever is on. The hour is kept, in case Android starts Nocte again before it; the TV off sooner, it goes.
 */
object TvSleep {
    /** When the TV goes off, and the minutes it was asked in (null, an hour chosen). */
    data class Set(val at: Long, val minutes: Int?)

    private const val FILE = "tv_sleep"
    private const val AT = "at"
    private const val MINUTES = "minutes"
    /** What an hour may lie ahead at most: kept from longer ago, or from a clock put back, it is none. */
    private const val MOST_MS = 13 * 60 * 60_000L

    var set by mutableStateOf<Set?>(null)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var due: Runnable? = null
    /** The last seconds' (GoodNight), before [due]. */
    private var last: Runnable? = null
    private var off: BroadcastReceiver? = null

    /** From the app's start: the hour kept, where it is still to come. */
    fun load(app: Context) {
        val prefs = prefs(app)
        val kept = Set(prefs.getLong(AT, 0L), prefs.getInt(MINUTES, 0).takeIf { it > 0 })
        if (stands(kept.at, System.currentTimeMillis())) arm(app, kept) else if (kept.at != 0L) clear(app)
    }

    /** Whether an hour [at] is still one to wait for at [now]. */
    fun stands(at: Long, now: Long): Boolean = at - now in 1..MOST_MS

    /** The TV off at [at], asked in [minutes] or as an hour. */
    fun arm(context: Context, asked: Set) {
        val app = context.applicationContext
        due?.let(handler::removeCallbacks)
        last?.let(handler::removeCallbacks)
        GoodNight.leave()
        set = asked
        prefs(app).edit().putLong(AT, asked.at).putInt(MINUTES, asked.minutes ?: 0).apply()
        due = Runnable { sleep(app) }.also { handler.postDelayed(it, (asked.at - System.currentTimeMillis()).coerceAtLeast(0L)) }
        last = Runnable { GoodNight.open(SystemClock.elapsedRealtime() + asked.at - System.currentTimeMillis()) }
            .also { handler.postDelayed(it, (asked.at - GoodNight.LAST_MS - System.currentTimeMillis()).coerceAtLeast(0L)) }
        if (off == null) off = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = clear(app)
        }.also { app.registerReceiver(it, IntentFilter(Intent.ACTION_SCREEN_OFF)) }
        Out.i("sleep: the TV goes off in ${(asked.at - System.currentTimeMillis() + 59_999L) / 60_000L} min")
    }

    fun clear(context: Context) {
        val app = context.applicationContext
        due?.let(handler::removeCallbacks)
        due = null
        last?.let(handler::removeCallbacks)
        last = null
        off?.let { runCatching { app.unregisterReceiver(it) } }
        off = null
        val was = set ?: return
        // Taken off before it came: the last seconds go with it. Once it came, they stay until the screen is off
        if (was.at > System.currentTimeMillis()) GoodNight.leave()
        set = null
        prefs(app).edit().clear().apply()
        Out.i("sleep: no hour any more")
    }

    private fun sleep(app: Context) {
        // A video of Nocte's in front fades out and puts the TV to sleep by itself (Playback's Temporizador)
        if (QuickHooks.playback()?.sleep != null) return
        MusicHub.pause()
        clear(app)
        Out.i("sleep: the hour came, ${if (KeyService.sleepTv()) "Android asked" else "no key service"}")
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
