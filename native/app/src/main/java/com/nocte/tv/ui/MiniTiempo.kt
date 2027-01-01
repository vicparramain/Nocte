package com.nocte.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.dream.skyWords
import com.nocte.tv.ui.look.CapsuleButton
import com.nocte.tv.ui.look.ClockCut
import com.nocte.tv.ui.look.DeskGrid
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.MiniCard
import com.nocte.tv.ui.look.MiniGrid
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.OverPicture
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.RestClock
import com.nocte.tv.ui.look.RestGrid
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.SkyDayCard
import com.nocte.tv.ui.look.SkyFact
import com.nocte.tv.ui.look.SkyGrid
import com.nocte.tv.ui.look.SkyHours
import com.nocte.tv.ui.look.SkyPicture
import com.nocte.tv.ui.look.SkyPoint
import com.nocte.tv.ui.look.SkyScene
import com.nocte.tv.ui.look.SkyWall
import com.nocte.tv.ui.look.skyScene
import com.nocte.tv.ui.look.StateAction
import com.nocte.tv.ui.look.SunTimes
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.WidgetGrid
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.SkyHour
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.android.awaitFrame

/**
 * El tiempo's mini app (the household, 31 December 2026: «una pantalla del tiempo preciosa e interactiva»): in its card, over
 * the sky as it is at the hour one looks at, its clouds, its light and its rain ([SkyWall]); that hour large at the left, with what it feels like, and its rain, its
 * wind, its humidity and the sun's strength under it; at the right its day hour by hour, along which the arrows go, hour after hour through
 * the week; and the seven days across the foot. The city at the top left, OK changes it (Ajustes' own). It is shown here alone: never in a
 * log. [at]: a still clock (the shots).
 */
@Composable
internal fun MiniTiempo(feed: MiniFeed, onBack: () -> Unit, at: LocalDateTime? = null) {
    val context = LocalContext.current
    val covered = LocalCovered.current
    val zone = ZoneId.systemDefault()
    // Asked for again as it opens where the last forecast has no week, or is old
    LaunchedEffect(Unit) { if (at == null) WeatherKeeper.fresh(context) }
    minuteNow()
    val wall = System.currentTimeMillis() / 1000
    val now = at?.atZone(zone)?.toEpochSecond() ?: wall
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, wall)
    val hours = sky?.hours.orEmpty()
    val city = WeatherKeeper.city?.name
    val onCity = {
        AjustesOpening.onCity()
        feed.acts.place(Place.SETTINGS)
    }
    /** The hour looked at, among all of the week's; -1 until the arrows move: the one now. */
    var picked by remember { mutableIntStateOf(-1) }
    val current = hours.indexOfLast { it.at <= now }.coerceAtLeast(0)
    val looked = (if (picked < 0) current else picked).coerceIn(0, (hours.size - 1).coerceAtLeast(0))
    val hour = hours.getOrNull(looked)

    val curve = remember { FocusRequester() }
    val days = remember { RowFocus() }
    val town = remember { FocusRequester() }
    val root = remember { FocusRequester() }
    var inside by remember { mutableStateOf(false) }
    var onRoot by remember { mutableStateOf(false) }
    val away = focusAway()
    val there = hour != null
    LaunchedEffect(covered, away, there) {
        if (covered || away || inside && !onRoot) return@LaunchedEffect
        repeat(3) {
            awaitFrame()
            if (runCatching { (if (there) curve else town).requestFocus() }.getOrDefault(false)) return@LaunchedEffect
        }
        runCatching { root.requestFocus() }
    }

    val scene = if (sky == null || hour == null) null else skyOf(sky, hour, if (picked < 0) maxOf(now, hour.at) else hour.at, if (picked < 0) sky.code else hour.code)
    MiniCard(!covered, Modifier
        .onFocusChanged {
            onRoot = it.isFocused
            inside = it.hasFocus
        }
        .onPreviewKeyEvent { event ->
            if (event.key != Key.Back || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            onBack()
            true
        }
        .focusRequester(root)
        .focusable(), ground = scene?.let { { SkyWall(it, still = covered, soft = at != null) } }) {
        if (sky == null || hour == null) {
            PageHead(stringResource(R.string.widget_weather), Modifier.offset(MiniGrid.STAGE_LEFT.dp, MiniGrid.HEAD_TOP.dp), placed = false)
            NothingState(Icons.cloudSun, stringResource(R.string.widget_weather_none), Modifier.offset(MiniGrid.STAGE_LEFT.dp, MiniGrid.TOP.dp),
                line = stringResource(if (city == null) R.string.mini_sky_no_city else R.string.mini_sky_wait),
                action = StateAction(stringResource(R.string.mini_sky_city), Icons.pin, onCity), button = Modifier.focusRequester(town))
            return@MiniCard
        }
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val day = sky.days.lastOrNull { it.at <= hour.at } ?: sky.days.first()
        val dayIndex = sky.days.indexOf(day)

        CapsuleButton(Icons.pin, city ?: stringResource(R.string.mini_sky_city), onCity, Modifier
            .offset(MiniGrid.STAGE_LEFT.dp, MiniGrid.HEAD_TOP.dp)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> runCatching { curve.requestFocus() }.getOrDefault(false)
                    Key.DirectionRight -> bump(FocusDirection.Right)
                    Key.DirectionLeft -> bump(FocusDirection.Left)
                    Key.DirectionUp -> bump(FocusDirection.Up)
                    else -> false
                }
            }
            .focusRequester(town))

        // The hour one looks at, where the desktop's clock is
        val temperature = if (picked < 0) sky.temperature else hour.temperature
        val code = if (picked < 0) sky.code else hour.code
        val feels = hour.feels?.let { stringResource(R.string.mini_sky_feels, Weather.degrees(it)) }
        val said = if (picked < 0) stringResource(R.string.mini_sky_now) else skyDayName(day, today, short = true) + SEPARATOR + clockOf(hour.at)
        OverPicture { RestClock(Weather.degrees(temperature), said, hourIcon(sky, code, sky.dayAt(hour)), listOfNotNull(stringResource(skyWords(Weather.kindOf(code))), feels).joinToString(SEPARATOR),
            Modifier.offset(MiniGrid.STAGE_LEFT.dp, DeskGrid.CLOCK_TOP.dp), size = RestGrid.TIME_OVER, cut = ClockCut.DESK) }

        Row(Modifier.offset(MiniGrid.STAGE_LEFT.dp, SkyGrid.FACTS_TOP.dp), Arrangement.spacedBy(WidgetGrid.GAP.dp)) {
            SkyFact(Icons.rain, stringResource(R.string.mini_sky_rain), hour.rain, unit = PERCENT)
            SkyFact(Icons.wind, stringResource(R.string.mini_sky_wind), hour.wind, unit = stringResource(R.string.mini_sky_kmh))
            SkyFact(Icons.drop, stringResource(R.string.mini_sky_humidity), hour.humidity, unit = PERCENT)
            SkyFact(Icons.sun, stringResource(R.string.mini_sky_uv), day.uv)
        }

        SkyCurve(sky, hours, looked, stringResource(R.string.mini_sky_hours, skyDayName(day, today)), zone, onMove = { step ->
            val to = looked + step
            if (to in hours.indices) picked = to
            to in hours.indices
        }, onUp = { runCatching { town.requestFocus() }.getOrDefault(false) }, onDown = {
            days.moved(dayIndex)
            days.restore()
        }, Modifier.offset(MiniGrid.LEFT.dp, MiniGrid.TABS_TOP.dp).focusRequester(curve))

        Row(Modifier.offset(MiniGrid.STAGE_LEFT.dp, SkyGrid.DAYS_TOP.dp).onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionUp) return@onPreviewKeyEvent false
            runCatching { curve.requestFocus() }.getOrDefault(false)
        }, Arrangement.spacedBy(WidgetGrid.GAP.dp)) {
            sky.days.forEachIndexed { index, each ->
                val (from, to) = spanOf(each, sky.days)
                SkyDayCard(skyDayName(each, today), hourIcon(sky, each.code, day = true), Weather.degrees(each.high), Weather.degrees(each.low),
                    each.rain?.takeIf { it > 0 }?.let { "$it %" }, from, to, on = index == dayIndex, onClick = { runCatching { curve.requestFocus() } },
                    modifier = days.card(index, sky.days.size), onFocused = { held ->
                        // Another day, at the same hour of it; today, the hour now
                        if (held && index != dayIndex) picked = if (each === sky.today(now)) -1 else sameHour(hours, sky.of(each), hour.at, zone)
                    })
            }
        }
        Row(Modifier.offset(MiniGrid.STAGE_LEFT.dp, SkyGrid.FOOT_TOP.dp).width((MiniGrid.CARD_W - 2 * MiniGrid.IN).dp), Arrangement.SpaceBetween) {
            BasicText(stringResource(R.string.mini_sky_sun, clockOf(day.sunrise), clockOf(day.sunset)), style = Type.onArtLine, maxLines = 1)
            BasicText(stringResource(R.string.mini_sky_credit), style = Type.onArtLine, maxLines = 1)
        }
    }
}

/** The day of the hour looked at, one thing for the focus: Left and Right go from hour to hour, past midnight into the next day. */
@Composable
private fun SkyCurve(sky: Sky, hours: List<SkyHour>, looked: Int, title: String, zone: ZoneId, onMove: (Int) -> Boolean, onUp: () -> Boolean, onDown: () -> Boolean, modifier: Modifier) {
    val day = sky.days.lastOrNull { it.at <= hours[looked].at } ?: return
    val own = remember(sky, day) { sky.of(day) }
    val points = remember(own) {
        own.mapIndexed { index, hour ->
            val told = index % TOLD_EVERY == 0
            SkyPoint(if (told) Instant.ofEpochSecond(hour.at).atZone(zone).hour.toString() else "", if (told) hourIcon(sky, hour.code, sky.dayAt(hour)) else null,
                Weather.degrees(hour.temperature), hour.temperature.toFloat(), hour.rain ?: 0)
        }
    }
    val place = own.indexOf(hours[looked]).coerceAtLeast(0).toFloat()
    val glide = remember(day) { Animatable(place) }
    LaunchedEffect(glide, place) { if (Motion.less) glide.snapTo(place) else glide.animateTo(place, Motion.follow()) }
    SkyHours(title, stringResource(R.string.mini_sky_keys), points, { glide.value }, modifier.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionLeft -> onMove(-1) || bump(FocusDirection.Left)
            Key.DirectionRight -> onMove(1) || bump(FocusDirection.Right)
            Key.DirectionUp -> onUp()
            Key.DirectionDown -> onDown()
            else -> false
        }
    })
}

private fun bump(way: FocusDirection): Boolean {
    EdgeBump.bump(way)
    return true
}

/** The sky at [moment] of [hour] under the weather's [code], by the sun of its own day; a moment to five minutes, so that it is not painted again each minute. */
private fun skyOf(sky: Sky, hour: SkyHour, moment: Long, code: Int): SkyScene {
    val day = sky.days.lastOrNull { it.at <= hour.at }
    return skyScene(Weather.kindOf(code), moment - moment % SKY_STEP_S, SunTimes(day?.sunrise ?: sky.sunrise, day?.sunset ?: sky.sunset))
}

/** The sky El tiempo opens on, painted before it does (its widget has the focus): there as its card comes. */
internal suspend fun paintSkyAhead(context: android.content.Context) {
    val now = System.currentTimeMillis() / 1000
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, now) ?: return
    val hour = sky.hours.lastOrNull { it.at <= now } ?: sky.hours.firstOrNull() ?: return
    SkyPicture.of(context, skyOf(sky, hour, maxOf(now, hour.at), sky.code))
}

private const val SKY_STEP_S = 300L

/** Where in [all] the hour of [day] is that has the clock [at] has; the last of the day's where it is a shorter one. */
internal fun sameHour(all: List<SkyHour>, day: List<SkyHour>, at: Long, zone: ZoneId): Int {
    fun clock(epoch: Long) = Instant.ofEpochSecond(epoch).atZone(zone).hour
    val hour = day.firstOrNull { clock(it.at) == clock(at) } ?: day.lastOrNull() ?: return -1
    return all.indexOf(hour)
}

private const val PERCENT = "%"
/** Each third hour is told over the curve. */
private const val TOLD_EVERY = 3
