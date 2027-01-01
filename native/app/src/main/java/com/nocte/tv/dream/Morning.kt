package com.nocte.tv.dream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.notices.Notices
import com.nocte.tv.ui.Freshness
import com.nocte.tv.ui.TonightItem
import com.nocte.tv.ui.clockOf
import com.nocte.tv.ui.dayWords
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.MorningLine
import com.nocte.tv.ui.look.MorningWords
import com.nocte.tv.ui.look.RestGrid
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Stones
import com.nocte.tv.ui.skyIcon
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.Spot
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Buenos días (docs/brisa: buenos-dias): the first time the TV comes on in the morning, over the desktop's landscape alone,
 * the greeting, the day and the hour, and up to three lines of what is already known. It goes by itself after [HOLD_MS] or at a
 * key, and the desktop's pieces come back ([DeskRest], [Stones]).
 *
 * [start] says it is due, as Nocte comes in front: the desktop then comes with its pieces away. [DeskRest.Watch] tells it
 * once the desktop is there ([tell]); if something else comes first (a page, a video, a key, [GIVE_UP_MS]) it is not said.
 */
internal object Morning {
    private const val FILE = "morning"
    private const val ON = "on"
    private const val USED = "used"
    private const val GREETED = "greeted"
    private const val HOLD_MS = 8_500L
    private const val GIVE_UP_MS = 40_000L
    /** A press of Home as the TV wakes is not an answer to it. */
    private const val ANSWERS_MS = 1_000L
    private const val IN_MS = 1_100
    private const val OUT_MS = 300

    /** Due, and not told yet: the pieces are off the screen for it. */
    var waiting by mutableStateOf(false)
        private set

    /** On show. */
    var told by mutableStateOf<MorningTold?>(null)
        private set
    private var since = 0L
    /** When the TV's screen last came on, where this process heard it (epoch seconds). */
    @Volatile private var screenOn: Long? = null
    private var listening = false

    /** One more as the switch turns. */
    private var version by mutableIntStateOf(0)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun now() = System.currentTimeMillis() / 1000

    fun on(context: Context): Boolean = version.let { prefs(context).getBoolean(ON, true) }

    fun set(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(ON, value).apply()
        version++
    }

    private fun listen(context: Context) {
        if (listening) return
        listening = true
        context.applicationContext.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                screenOn = now()
            }
        }, IntentFilter(Intent.ACTION_SCREEN_ON))
    }

    /** Nocte comes in front, [free] where nothing but the desktop is to show. */
    fun start(context: Context, free: Boolean) {
        listen(context)
        if (!free || waiting || told != null || Stones.away || !on(context)) return
        val prefs = prefs(context)
        val used = prefs.getLong(USED, 0L).takeIf { it > 0 }
        if (!MorningRules.due(now(), used, prefs.getLong(GREETED, -1L), screenOn, ZoneId.systemDefault())) return
        Out.i("morning: due")
        waiting = true
        Stones.leave()
    }

    /** Nocte leaves the front. */
    fun left(context: Context) {
        prefs(context).edit().putLong(USED, now()).apply()
        giveUp()
    }

    /** Something else came before it could be said. */
    fun giveUp() {
        if (!waiting) return
        waiting = false
        Stones.rest()
    }

    /** Whether a call for the desktop answers it: not one that came with the TV waking. */
    val answers: Boolean get() = told == null || SystemClock.uptimeMillis() - since >= ANSWERS_MS

    /** Says it, until [called] or its time: the desktop is there, its pieces off the screen. */
    suspend fun tell(context: Context, tonight: List<TonightItem>, called: () -> Boolean) {
        val zone = ZoneId.systemDefault()
        val now = now()
        val spot = WeatherKeeper.spot
        val sky = MorningRules.sky(Weather.shown(WeatherKeeper.sky, spot, now), WeatherKeeper.sky?.takeIf { it.spot == spot }, now, zone)
        val today = tonight.map { item ->
            when (item) {
                is TonightItem.Episode -> MorningItem.Today(item.series.name, item.coming.opensSeason)
                is TonightItem.Marked -> MorningItem.Marked(item.programme.title, item.programme.start)
                is TonightItem.Added -> MorningItem.Added(item.title.name)
            }
        }
        val fresh = Freshness.heardOf
        val items = MorningRules.items(fresh, today, now, MorningRules.LINES - if (sky == null) 0 else 1)
        since = SystemClock.uptimeMillis()
        waiting = false
        told = MorningTold(LocalDateTime.now(), sky, items)
        prefs(context).edit().putLong(GREETED, LocalDateTime.now().toLocalDate().toEpochDay()).apply()
        // The corner does not say it again
        val names = items.mapTo(HashSet()) { it.name }
        Notices.said(fresh.filter { it.name in names }.map { it.id } + tonight.filterIsInstance<TonightItem.Episode>().filter { it.series.name in names }.map { it.series.id })
        Out.i("morning: told, ${items.size + if (sky == null) 0 else 1} lines")
        try {
            withTimeoutOrNull(HOLD_MS) { snapshotFlow(called).first { it } }
        } finally {
            told = null
        }
    }

    /** Over the landscape, drawn by [DeskRest.Sky]. */
    @Composable
    fun Layer() {
        if (waiting) LaunchedEffect(Unit) {
            delay(GIVE_UP_MS)
            giveUp()
        }
        val now = told
        val shows = animateFloatAsState(if (now != null) 1f else 0f, tween(if (now != null) IN_MS else OUT_MS), label = "morning")
        var last by remember { mutableStateOf(now) }
        if (now != null) last = now
        if (now == null && shows.value == 0f) return
        val shown = last ?: return
        MorningWords(stringResource(R.string.morning), dayWords(shown.at) + SEPARATOR + "%d:%02d".format(shown.at.hour, shown.at.minute),
            listOfNotNull(shown.sky?.let { skyLine(it, shown.at) }) + shown.items.map { itemLine(it) }, { shows.value },
            Modifier.padding(start = Cinema.EDGE.dp, top = RestGrid.MORNING_TOP.dp))
    }

    @Composable
    private fun skyLine(sky: MorningSky, at: LocalDateTime): MorningLine {
        // The glyph by day: the greeting is the day's, whatever the sun is at
        val noon = at.withHour(12).atZone(ZoneId.systemDefault()).toEpochSecond()
        val icon = skyIcon(Sky(sky.degrees, sky.code, noon - 3_600, noon + 3_600, noon, Spot(0.0, 0.0)), noon)
        val degrees = Weather.degrees(sky.degrees)
        val word = stringResource(sky.word.words)
        return MorningLine(icon, when (sky.reach) {
            SkyReach.NOW -> stringResource(R.string.morning_sky, degrees, word)
            SkyReach.MORNING -> stringResource(R.string.morning_sky_morning, degrees, word)
            SkyReach.DAY -> stringResource(R.string.morning_sky_day, degrees, word)
        }, sky.then?.let { (next, hour) -> stringResource(R.string.morning_sky_then, stringResource(next.words), hour) })
    }

    private val SkyWord.words: Int get() = when (this) {
        SkyWord.FAIR -> R.string.sky_word_fair
        SkyWord.CLOUDS -> R.string.sky_word_clouds
        SkyWord.FOG -> R.string.sky_word_fog
        SkyWord.RAIN -> R.string.sky_word_rain
        SkyWord.SNOW -> R.string.sky_word_snow
        SkyWord.STORM -> R.string.sky_word_storm
    }

    @Composable
    private fun itemLine(item: MorningItem): MorningLine = when (item) {
        is MorningItem.Arrived -> MorningLine(Icons.tv, item.name, stringResource(if (item.season) R.string.morning_season else R.string.morning_episode))
        is MorningItem.Today -> MorningLine(Icons.tv, item.name, stringResource(if (item.season) R.string.morning_season_today else R.string.morning_episode_today))
        is MorningItem.Marked -> MorningLine(Icons.live, item.name, stringResource(R.string.morning_at, clockOf(item.start)))
        is MorningItem.Added -> MorningLine(Icons.star, item.name, stringResource(R.string.morning_added))
    }

    /** The shots' greeting, on show until told otherwise. */
    internal fun standIn(it: MorningTold?) {
        waiting = false
        told = it
        if (it != null) Stones.leave() else Stones.rest()
    }
}
