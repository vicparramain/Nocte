package com.nocte.tv.dream

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.music.MusicHub
import com.nocte.tv.ui.AloneSky
import com.nocte.tv.ui.FadeSwap
import com.nocte.tv.ui.HeroBackdrop
import com.nocte.tv.ui.look.BarGlyph
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Evening
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.look.ScreenLayer
import com.nocte.tv.ui.look.eveningTone
import com.nocte.tv.ui.look.homeShade
import com.nocte.tv.ui.skyIcon
import com.nocte.tv.weather.SkyKind
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import com.nocte.tv.ui.look.PlayingBars
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.Type

/** The picks' pace: the next artwork every minute, crossfading over 2.5 s. */
private const val ART_MS = 60_000L
private const val ART_FADE_MS = 2_500

/** Into the dim, as Inicio's words fade away. */
private const val DIM_IN_MS = 1_000

/**
 * At rest a little of Inicio's shade stays, deepest at its left and its foot where the words lie, and the whole picture
 * dims under the theme's ground: the household asked for a dim («un dim cuando la pantalla lleva tiempo sin tocarse»).
 */
private const val SHADE_KEPT = .40f
private const val DIM = .34f

/** The clock's and the credit's alpha at rest. */
private const val CLOCK_ALPHA = .86f
private const val CREDIT_ALPHA = .64f

/**
 * The clock's slow wander: each minute, as the time changes, it moves to the next of [DRIFT_PLACES] places round a small
 * ellipse ([DRIFT_X] by [DRIFT_Y] board pixels), the move taking [DRIFT_MS], so nothing stays lit in one place on the panel.
 */
private const val DRIFT_PLACES = 8
private const val DRIFT_X = 26f
private const val DRIFT_Y = 14f
private const val DRIFT_MS = 2_000

/** Where the clock rests at Inicio's margin, over the foot, and the credit at the right, on the clock's last line. */
private const val CLOCK_FOOT = 84
private const val CREDIT_FOOT = 92
/** The credit's widest, clear of the clock at the left. */
private const val CREDIT_W = 760

/**
 * The kit's roles over its text shades: the time as large as a title's name stands ([Type.hero]) over a title's shade
 * ([Cinema.titleShadow]); the date, the weather and the song as a plot's line, the credit (its name and year in the
 * sentence's case) as facts, over the words' shade ([Cinema.shadow]).
 */
private fun time(text: String) = Type.hero(text).copy(shadow = Cinema.titleShadow)
private val LINE = Type.plot.copy(shadow = Cinema.shadow)
private val CREDIT = Type.facts.copy(shadow = Cinema.shadow)
/** The song's line, no wider than a plot's (PageGrid.WORDS_END), and the gap after a glyph (the corner's). */
private const val SONG_W = PageGrid.WORDS_END - PageGrid.GUTTER
private const val GLYPH_GAP = PageGrid.LINE_GAP

/**
 * Nocte's screensaver, in the scene Ajustes › Reposo › Escena chose ([RestingScene]): Carátulas, Inicio en reposo (the
 * default), or Eclipse ([EclipseScene], the user's choice of 28 December 2026).
 *
 * Inicio en reposo (the household, 13 December 2026: «sí me gustaría un dim cuando la pantalla lleva tiempo sin
 * tocarse»), in Nocte's night (28 December 2026). Inicio's artwork with nothing to act on: as it opens the
 * picture dims ([DIM_IN_MS]: some of Inicio's shade left, the theme's ground over the whole picture, the night's tone kept),
 * and the quiet words come in: at the foot's left, where Inicio's words were, a large clock with the date, the weather and
 * the song that plays, wandering a little every minute so nothing stays lit in one place; at its right what the picture is.
 * Every minute the next of Inicio's picks fades in. The picks are Inicio's, kept as it last listed them ([DreamStore]), the
 * first the one Inicio showed last; before Inicio first listed (a fresh install), Inicio's sky. Nothing here keeps the
 * screen on: the TV sleeps by its own time (Ajustes › Reposo). [at] fixes the hour for the PC shots; on the TV it is now.
 */
@Composable
fun Reposo(at: LocalDateTime? = null) {
    val context = LocalContext.current
    Board(look = remember { Looks.load(context) }) { RestingScene(context, at) }
}

/**
 * Whether the screensaver shows inside Nocte ([ReposoPreview]): the corner's clock that every page has (MainActivity's
 * CornerClock) is left out meanwhile, as on the TV's own screensaver, whose scenes tell the time themselves; Eclipse's
 * stands in that very corner, and the two were drawn one over the other (the household, 29 December 2026).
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

/** The scene chosen (read again as the screensaver opens): Eclipse, with its effects or without, or Inicio en reposo. */
@Composable
private fun RestingScene(context: Context, at: LocalDateTime?) {
    remember { DreamScene.load(context) }
    if (DreamScene.scene == RestScene.ECLIPSE) EclipseScene(at, effects = DreamScene.effects) else RestingInicio(context, at)
}

@Composable
private fun RestingInicio(context: Context, at: LocalDateTime?) {
    // No glass here: the picture's frost is never made, and the screen under the preview keeps its own
    CompositionLocalProvider(LocalFrost provides null) {
        val look = LocalLook.current
        val kept by produceState<KeptPicks?>(null) {
            value = withContext(Dispatchers.IO) {
                WeatherKeeper.load(context)
                DreamStore.picks(context)
            }
        }
        // The night's tone (Tono de noche), read again every minute
        val evening by produceState(remember { eveningNow(context, at) }) {
            while (at == null) {
                delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
                value = eveningNow(context, null)
            }
        }
        val titles = kept?.titles.orEmpty()
        var pick by remember(titles) {
            mutableIntStateOf(titles.indexOfFirst { it.id.toString() == DreamStore.lastPick }.coerceAtLeast(0))
        }
        LaunchedEffect(titles) {
            if (kept != null) Out.i("dream: Inicio en reposo with ${titles.size} picks")
        }
        // The next pick every minute
        LaunchedEffect(titles) {
            if (titles.size < 2) return@LaunchedEffect
            while (true) {
                delay(ART_MS)
                pick = (pick + 1) % titles.size
            }
        }
        // Into the dim: 0 as it opens (Inicio's picture under its shade), 1 at rest
        val rest = remember { Animatable(0f) }
        LaunchedEffect(Unit) { rest.animateTo(1f, tween(DIM_IN_MS, easing = FastOutSlowInEasing)) }
        val title = titles.getOrNull(pick)
        Box(Modifier.fillMaxSize()) {
            if (title != null) {
                val tone by eveningTone(evening)
                HeroBackdrop(title.backdrop, title.art, Evening.tone(tone), fadeMs = ART_FADE_MS)
            } else if (kept != null) {
                AloneSky(shown = true)
            }
            val shade by produceState<ImageBitmap?>(null, look) { value = withContext(Dispatchers.Default) { homeShade(look) } }
            shade?.let { ScreenLayer(it) { 1f - (1f - SHADE_KEPT) * rest.value } }
            // The dim, in the theme's ground: a plain colour, cheap over the whole screen
            Spacer(Modifier.fillMaxSize().drawBehind { drawRect(look.ground, alpha = DIM * rest.value) })
            // Nocte's Ambiente stays on Inicio: the screensaver is still, but for its picture and its clock
            RestingClock(at, alpha = { CLOCK_ALPHA * rest.value },
                Modifier.align(Alignment.BottomStart).padding(start = Cinema.EDGE.dp, bottom = CLOCK_FOOT.dp))
            title?.let {
                Credit(it, alpha = { CREDIT_ALPHA * rest.value },
                    Modifier.align(Alignment.BottomEnd).padding(end = Cinema.EDGE.dp, bottom = CREDIT_FOOT.dp))
            }
        }
    }
}

/** What the picture is: the pick's name and year, quiet, at the foot's right; the next pick's comes with its picture. */
@Composable
private fun Credit(title: Title, alpha: () -> Float, modifier: Modifier) {
    val words = listOfNotNull(title.name, title.year?.toString()).joinToString(" · ")
    Box(modifier.widthIn(max = CREDIT_W.dp).graphicsLayer {
        this.alpha = alpha()
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }) {
        FadeSwap(words) { BasicText(it, style = CREDIT, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/**
 * The clock at the foot's left: the time, 24-hour; the date; the weather while a recent forecast is kept (the sky's glyph,
 * the degrees and what it is like); and the song that plays, where one is queued (the top's capsule says it on every
 * screen). Every minute, as the time changes, it wanders to the next of its places.
 */
@Composable
private fun RestingClock(at: LocalDateTime?, alpha: () -> Float, modifier: Modifier) {
    var now by remember { mutableStateOf(at ?: LocalDateTime.now()) }
    val drift = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    LaunchedEffect(Unit) {
        var place = 0
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            if (at == null) now = LocalDateTime.now()
            place = (place + 1) % DRIFT_PLACES
            val turn = 2.0 * Math.PI * place / DRIFT_PLACES
            val to = Offset(DRIFT_X * kotlin.math.sin(turn).toFloat(), -DRIFT_Y * (1f - kotlin.math.cos(turn).toFloat()) / 2f)
            launch { drift.animateTo(to, tween(DRIFT_MS, easing = FastOutSlowInEasing)) }
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    val datePattern = stringResource(R.string.reposo_date)
    val date = remember(now.toLocalDate(), datePattern, locale) {
        runCatching { now.format(DateTimeFormatter.ofPattern(datePattern, locale)) }.getOrDefault("")
            .replaceFirstChar { it.titlecase(locale) }
    }
    // Read as the minute changes: a forecast too old goes, and the moon comes at sunset
    val epoch = System.currentTimeMillis() / 1000
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch)
    val song = MusicHub.current
    Column(modifier
        .offset { IntOffset(drift.value.x.dp.roundToPx(), drift.value.y.dp.roundToPx()) }
        .graphicsLayer {
            this.alpha = alpha()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }) {
        val clock = "%02d:%02d".format(now.hour, now.minute)
        BasicText(clock, style = time(clock), maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (date.isNotEmpty()) BasicText(date, style = LINE, maxLines = 1)
            if (sky != null) {
                if (date.isNotEmpty()) BasicText(" · ", style = LINE, maxLines = 1)
                BarGlyph(skyIcon(sky, epoch), 30.dp, Ink.high)
                Spacer(Modifier.width(GLYPH_GAP.dp))
                BasicText(Weather.degrees(sky.temperature) + " · " + stringResource(skyWords(Weather.kindOf(sky.code))),
                    style = LINE, maxLines = 1)
            }
        }
        if (song != null) {
            Row(Modifier.padding(top = Gaps.KEYS.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayingBars(24.dp, Look.Dark.text.copy(alpha = .74f), moving = MusicHub.playing, shadow = true)
                Spacer(Modifier.width(GLYPH_GAP.dp))
                BasicText(stringResource(R.string.music_now_mark, song.title), Modifier.widthIn(max = SONG_W.dp), style = LINE,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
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
