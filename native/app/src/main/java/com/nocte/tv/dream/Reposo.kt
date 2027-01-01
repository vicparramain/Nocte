package com.nocte.tv.dream

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.music.MusicHub
import com.nocte.tv.ui.HeroBackdrop
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Evening
import com.nocte.tv.ui.look.Landscape
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.FadeSwap
import com.nocte.tv.ui.look.RestClock
import com.nocte.tv.ui.look.RestCredit
import com.nocte.tv.ui.look.RestGrid
import com.nocte.tv.ui.look.RestNight
import com.nocte.tv.ui.look.RestPicture
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Stones
import com.nocte.tv.ui.look.eveningTone
import com.nocte.tv.ui.skyIcon
import com.nocte.tv.weather.SkyKind
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The picks' pace: the next one every minute, its artwork crossfading over 2.5 s. */
private const val ART_MS = 60_000L
private const val ART_FADE_MS = 2_500

/** Into the dim, as the screen is left, the words with it. */
private const val IN_MS = 1_000

/**
 * The slow wander: each minute, as the time changes, the scene's pieces move to the next of [DRIFT_PLACES] places round a
 * small ellipse ([DRIFT_X] by [DRIFT_Y] board pixels), the move taking [DRIFT_MS], so nothing stays lit in one place.
 */
private const val DRIFT_PLACES = 8
private const val DRIFT_X = 26f
private const val DRIFT_Y = 14f
private const val DRIFT_MS = 2_000

/**
 * Nocte's screensaver, in the scene Ajustes › Reposo › Escena chose ([RestingScene]): the desktop at rest ([RestingDesk],
 * the default) or Galería.
 *
 * Galería (the household's dim of 13 December 2026, back in Brisa's language on the 30th: «vuelve a él pero con la
 * estética de brisa»; the framed Ventana it had given way to for a day is gone): one of Inicio's picks over the whole screen,
 * dimming as the screen is left, the large clock at the foot's left with the day, the weather and the song that plays, and
 * at its right what the picture is. Every minute the next pick fades in and the words wander a little. The picks are
 * Inicio's, kept as it last listed them ([DreamStore]), the first the one Inicio showed last; with none kept (a fresh
 * install, no Jellyfin), the desktop at rest.
 * Nothing here keeps the screen on: the TV sleeps by its own time (Ajustes › Reposo). [at] fixes the hour for the shots.
 */
@Composable
fun Reposo(at: LocalDateTime? = null) {
    val context = LocalContext.current
    Board(look = remember { Looks.load(context) }) { RestingScene(context, at) }
}

/**
 * Whether the screensaver shows inside Nocte ([ReposoPreview]): the corner's clock that every page has (MainActivity's
 * CornerClock) is left out meanwhile, as on the TV's own screensaver, whose scenes tell the time themselves.
 */
internal object RestPreview {
    var shown by mutableStateOf(false)
        private set

    @Composable
    fun Held() {
        DisposableEffect(Unit) {
            shown = true
            onDispose { shown = false }
        }
    }
}

/**
 * The screensaver inside Nocte (Ajustes › Reposo's Ver ahora), over the screen that opens it, as the TV will show it, in
 * the household's theme and under Nocte's own board, without the corner's clock ([RestPreview]). Any key closes it and
 * goes nowhere else: a key's press arms it and its release closes it, so the OK that opened it (a row clicks as OK is
 * released) never closes it at once, and the key that closes it never reaches the row the focus goes back to.
 */
@Composable
fun ReposoPreview(onClose: () -> Unit) {
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    var armed by remember { mutableStateOf(false) }
    RestPreview.Held()
    Box(Modifier
        .fillMaxSize()
        .focusRequester(focus)
        .onPreviewKeyEvent { event ->
            when (event.type) {
                KeyEventType.KeyDown -> armed = true
                KeyEventType.KeyUp -> if (armed) onClose()
            }
            true
        }
        .focusable()) {
        RestingScene(context, null)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/**
 * The screensaver inside Nocte for its music in the shared Nocte (music/MusicRest.kt), over whatever shows, in the household's
 * theme: drawn alone, the focus left where it was under it, as the keys that close it are MainActivity's.
 */
@Composable
fun ReposoOver() {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize()) { RestingScene(context, null) }
}

/** The scene chosen (read again as the screensaver opens): the desktop at rest, or Galería. */
@Composable
private fun RestingScene(context: Context, at: LocalDateTime?) {
    remember { DreamScene.load(context) }
    if (DreamScene.scene == RestScene.DESK) return RestingDesk(at)
    val kept by produceState<KeptPicks?>(null) {
        value = withContext(Dispatchers.IO) {
            WeatherKeeper.load(context)
            DreamStore.picks(context)
        }
    }
    val picks = kept
    when {
        picks == null -> RestNight {}
        picks.titles.isEmpty() -> RestingDesk(at)
        else -> RestingInicio(context, picks, at)
    }
}

/**
 * The desktop at rest (30 December 2026, in Eclipse's place: «mucho más limpio, coherente y continuista»): its landscape, as
 * the household has it in its own variant, and the hour, small, which wanders. From the desktop, whose pieces have just faded
 * ([DeskRest]), it is there whole, as nothing changed; from anywhere else it fades in.
 */
@Composable
private fun RestingDesk(at: LocalDateTime?) {
    val context = LocalContext.current
    val shows = remember { Animatable(if (at != null || Stones.away) 1f else 0f) }
    LaunchedEffect(Unit) {
        Out.i("dream: the desktop at rest")
        withContext(Dispatchers.IO) { WeatherKeeper.load(context) }
    }
    LaunchedEffect(Unit) { shows.animateTo(1f, tween(IN_MS, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize().graphicsLayer {
        alpha = shows.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }) {
        BrisaGround()
        Landscape(seen = true, calm = false, at = at, open = DeskRest.open) {}
        RestingHour(rememberRestPace(at)) { 1f }
    }
}

/** Galería, with the picks Inicio [kept]. */
@Composable
private fun RestingInicio(context: Context, kept: KeptPicks, at: LocalDateTime?) = RestNight {
    // The night's tone (Tono de noche), read again every minute
    val evening by produceState(remember { eveningNow(context, at) }) {
        while (at == null) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            value = eveningNow(context, null)
        }
    }
    val titles = kept.titles
    var pick by remember(titles) { mutableIntStateOf(0) }
    LaunchedEffect(titles) {
        Out.i("dream: Galería with ${titles.size} picks")
        while (titles.size > 1) {
            delay(ART_MS)
            pick = (pick + 1) % titles.size
        }
    }
    // Into the dim: 0 as it opens, 1 at rest
    val rest = remember { Animatable(if (at != null) 1f else 0f) }
    LaunchedEffect(Unit) { rest.animateTo(1f, tween(IN_MS, easing = FastOutSlowInEasing)) }
    val title = titles[pick]
    val pace = rememberRestPace(at)
    val tone by eveningTone(evening)
    // No page's colour from a picture at rest: the page's under it keeps its own
    CompositionLocalProvider(LocalFrost provides null) {
        RestPicture({ rest.value }) { HeroBackdrop(title.backdrop, title.art, Evening.tone(tone), fadeMs = ART_FADE_MS) }
    }
    Box(Modifier.fillMaxSize().graphicsLayer {
        alpha = rest.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }) {
        RestingClock(pace, Modifier.fillMaxSize())
        // What the picture is, quiet, on the clock's last line
        Box(Modifier.align(Alignment.BottomEnd).padding(end = Cinema.EDGE.dp, bottom = RestGrid.FOOT.dp).offset { pace.offset(this) }) {
            FadeSwap(listOfNotNull(title.name, title.year?.toString()).joinToString(SEPARATOR)) { RestCredit(it) }
        }
    }
}

/** A scene's minutes: the hour it says ([now]) and where its pieces have wandered to. */
internal class RestPace(now: LocalDateTime, from: Offset = Offset.Zero) {
    var now by mutableStateOf(now)
    val drift = Animatable(from, Offset.VectorConverter)

    fun offset(density: Density): IntOffset = with(density) { IntOffset(drift.value.x.dp.roundToPx(), drift.value.y.dp.roundToPx()) }
}

/** The minutes passing: as the time changes the scene wanders to the next of its places; [at] holds the hour, for the shots. */
@Composable
internal fun rememberRestPace(at: LocalDateTime?): RestPace {
    val pace = remember { RestPace(at ?: LocalDateTime.now(), if (at == null) restPlace(System.currentTimeMillis()) else Offset.Zero) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            if (at == null) pace.now = LocalDateTime.now()
            launch { pace.drift.animateTo(restPlace(System.currentTimeMillis()), tween(DRIFT_MS, easing = FastOutSlowInEasing)) }
        }
    }
    return pace
}

/**
 * Where a scene stands at [millis], in board pixels: the minute's own place, the same for whoever draws it, so the desktop
 * at rest hands its hour to Android's screensaver, and takes it back, without a jump.
 */
internal fun restPlace(millis: Long): Offset {
    val turn = 2.0 * Math.PI * (millis / 60_000L % DRIFT_PLACES) / DRIFT_PLACES
    return Offset(DRIFT_X * kotlin.math.sin(turn).toFloat(), -DRIFT_Y * (1f - kotlin.math.cos(turn).toFloat()) / 2f)
}

/**
 * Galería's clock ([RestClock]) at the foot's left: the time, 24-hour, the day, and the sky's glyph, the degrees and what
 * it is like while a recent forecast is kept (one too old goes, and the moon comes at sunset); the song, where one is queued.
 * It wanders a little every minute.
 */
@Composable
internal fun RestingClock(pace: RestPace, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val now = pace.now
    val pattern = stringResource(R.string.reposo_date)
    val day = remember(now.toLocalDate(), pattern, locale) {
        runCatching { now.format(DateTimeFormatter.ofPattern(pattern, locale)) }.getOrDefault("")
            .replaceFirstChar { it.titlecase(locale) }
    }
    val epoch = System.currentTimeMillis() / 1000
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch)
    val weather = sky?.let { Weather.degrees(it.temperature) + SEPARATOR + stringResource(skyWords(Weather.kindOf(it.code))) }
    val song = MusicHub.current
    Box(modifier) {
        RestClock("%02d:%02d".format(now.hour, now.minute), day, sky?.let { skyIcon(it, epoch) }, weather.orEmpty(),
            Modifier.align(Alignment.BottomStart).padding(start = Cinema.EDGE.dp, bottom = RestGrid.FOOT.dp)
                .offset { pace.offset(this) },
            song = song?.let { stringResource(R.string.music_now_mark, it.title) }, playing = MusicHub.playing)
    }
}

/** What the sky is like, in words. */
internal fun skyWords(kind: SkyKind): Int = when (kind) {
    SkyKind.CLEAR -> R.string.sky_clear
    SkyKind.PARTLY_CLOUDY -> R.string.sky_partly_cloudy
    SkyKind.CLOUDY -> R.string.sky_cloudy
    SkyKind.FOG -> R.string.sky_fog
    SkyKind.DRIZZLE -> R.string.sky_drizzle
    SkyKind.RAIN -> R.string.sky_rain
    SkyKind.HEAVY_RAIN -> R.string.sky_heavy_rain
    SkyKind.SNOW -> R.string.sky_snow
    SkyKind.THUNDERSTORM -> R.string.sky_storm
}

/** Whether it is night now for the artwork's tone: [Evening]'s hours, the sky's sunset where it is known (Inicio's rule). */
private fun eveningNow(context: Context, at: LocalDateTime?): Boolean {
    if (!Evening.on(context)) return false
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, System.currentTimeMillis() / 1000)
    return Evening.at(at ?: LocalDateTime.now(), sky)
}
