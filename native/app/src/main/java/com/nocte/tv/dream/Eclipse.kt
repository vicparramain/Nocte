package com.nocte.tv.dream

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.ui.AloneSky
import com.nocte.tv.ui.TimeCorner
import com.nocte.tv.ui.look.BarGlyph
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.skyIcon
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId

/** The screensaver's scenes (Ajustes › Reposo › Escena): Carátulas, Inicio en reposo (the default), or Eclipse. */
internal enum class RestScene { COVERS, ECLIPSE }

/**
 * The scene the screensaver shows and whether Eclipse's weather effects show, in the app's own settings ("dream_scene";
 * "dream", the old scenes' file, is cleared once by [DreamStore.forgetOldScenes]). Read again as the screensaver or Ajustes
 * › Reposo opens; the screensaver runs in Nocte's process, so a choice reaches it at once.
 */
internal object DreamScene {
    private const val FILE = "dream_scene"
    private const val SCENE = "scene"
    private const val EFFECTS = "effects"

    var scene by mutableStateOf(RestScene.COVERS)
        private set
    var effects by mutableStateOf(true)
        private set

    fun load(context: Context) {
        val prefs = prefs(context)
        scene = RestScene.entries.firstOrNull { it.name.lowercase() == prefs.getString(SCENE, null) } ?: RestScene.COVERS
        effects = prefs.getBoolean(EFFECTS, true)
    }

    fun choose(context: Context, chosen: RestScene) {
        scene = chosen
        prefs(context).edit().putString(SCENE, chosen.name.lowercase()).apply()
    }

    fun showEffects(context: Context, on: Boolean) {
        effects = on
        prefs(context).edit().putBoolean(EFFECTS, on).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/** A shot's moment: the hour, the season (its sunrise and sunset the table's), the weather and the scene's time, in seconds. */
internal class EclipseFixed(val hour: Float, val season: Int, val weather: EclipseWeather, val t: Float)

/** The light baked again this often (the sketch's light moves slowly), and at once as the forecast changes. */
private const val REBAKE_MS = 90_000L
/** 30 frames a second at most: a frame is drawn once this long has passed. */
private const val FRAME_NS = 29_000_000L
/** Eclipse coming in over the night as its first pictures are baked. */
private const val FADE_MS = 1_200
/** The clock's sway with the view's, a tenth of it; with Menos animaciones, a step each minute instead. */
private const val CLOCK_SWAY = .1f
private val CLOCK_STEPS = floatArrayOf(0f, -3f, -6f, -3f)
/** The sky's glyph before its words, as large as the corner's on every page (ui/TopMenu.kt's CornerClock). */
private const val SKY_GLYPH = 26

/**
 * Eclipse, the screensaver's second scene (native/docs/brand/eclipse.html, the user's choice of 28 December 2026): the
 * brand's eclipse over hills, pines and a lake, at the real hour and season and in the real weather. The weather is
 * weather/'s forecast (clear, clouds, rain, snow or fog; clear where none is kept), the sunrise and sunset the forecast's
 * place's, worked out here by NOAA's formula (the season's table where no place is known), the season the month's (half
 * a year on south of the equator). Its pictures are baked as the light changes ([EclipseBake], every [REBAKE_MS]), and
 * each frame, at 30 a second, draws them as the sketch does ([EclipsePainter]); [effects] the weather's particles
 * (Efectos del tiempo); Menos animaciones stills the sway and halves every speed. Nocte's night shows until the first
 * pictures are baked. The clock stands in the corner where every page has it. [fixed] holds a moment still, for the shots.
 */
@Composable
internal fun EclipseScene(at: LocalDateTime?, effects: Boolean, fixed: EclipseFixed? = null) {
    val context = LocalContext.current
    var still by remember { mutableStateOf<EclipseStill?>(null) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { WeatherKeeper.load(context) }
        still = withContext(Dispatchers.Default) { EclipseStill.make() }
        Out.i("dream: Eclipse")
    }
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(fixed) {
        if (fixed != null) return@LaunchedEffect
        while (true) {
            delay(REBAKE_MS)
            turn++
        }
    }
    val sky = WeatherKeeper.sky
    val spot = WeatherKeeper.spot
    val state = remember(fixed, sky, spot, turn) {
        if (fixed != null) {
            EclipseState(fixed.hour, fixed.season, EclipseSky.SEASONS[fixed.season], fixed.weather)
        } else {
            // The place stays here: only its sunrise and sunset leave this function
            val place = spot ?: sky?.spot
            val shown = Weather.shown(sky, spot, System.currentTimeMillis() / 1000)
            EclipseSky.stateAt(at ?: LocalDateTime.now(), place?.latitude, place?.longitude, ZoneId.systemDefault(),
                shown?.let { Weather.kindOf(it.code) })
        }
    }
    var bake by remember { mutableStateOf<EclipseBake?>(null) }
    LaunchedEffect(still, state) {
        val made = still ?: return@LaunchedEffect
        bake = withContext(Dispatchers.Default) { EclipseBake.make(state, made) }
    }
    val painter = remember(still) { still?.let(::EclipsePainter) }
    val time = remember { mutableFloatStateOf(fixed?.t ?: (System.currentTimeMillis() / 1000 % 10_000).toFloat()) }
    val less = Motion.less
    if (fixed == null) LaunchedEffect(less) {
        val from = time.floatValue
        var start = -1L
        var last = 0L
        while (true) withFrameNanos { nanos ->
            if (start < 0) start = nanos
            if (nanos - last >= FRAME_NS) {
                last = nanos
                time.floatValue = from + (nanos - start) / 1e9f * (if (less) .5f else 1f)
            }
        }
    }
    val shown = remember { Animatable(if (fixed != null) 1f else 0f) }
    val ready = bake != null
    LaunchedEffect(ready) { if (ready) shown.animateTo(1f, tween(FADE_MS)) }
    Box(Modifier.fillMaxSize()) {
        if (!ready || shown.value < 1f) AloneSky(shown = true)
        Spacer(Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown.value }
            .drawBehind {
                val made = bake ?: return@drawBehind
                val scene = painter ?: return@drawBehind
                val t = time.floatValue
                drawIntoCanvas { scene.draw(it.nativeCanvas, size.width, size.height, made, t, effects, less, live = fixed == null) }
            })
        EclipseClock(at, time, less)
    }
}

/** Eclipse held at a moment, for the PC's shots: in its own board, as the dream hosts it. */
@Composable
internal fun EclipseShot(at: LocalDateTime, fixed: EclipseFixed, effects: Boolean = true) {
    val context = LocalContext.current
    Board(look = remember { Looks.load(context) }) { EclipseScene(at, effects, fixed) }
}

/**
 * The time and the weather in the corner where every page has them ([TimeCorner], the kit's roles and their shade): under
 * the time, while a recent forecast is kept, one line laid out by measure, the sky's glyph (the moon after sunset), then
 * the sky in words and its degrees, «Lluvia fuerte · −10°» as well as «Despejado · 10°», so the glyph never lands on a
 * word. It sways with the view a little, so nothing stays lit in one place.
 */
@Composable
private fun EclipseClock(at: LocalDateTime?, time: FloatState, less: Boolean) {
    var now by remember { mutableStateOf(at ?: LocalDateTime.now()) }
    LaunchedEffect(at) {
        if (at != null) return@LaunchedEffect
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            now = LocalDateTime.now()
        }
    }
    // Read as the minute changes: a forecast too old goes, and the moon comes at sunset
    val epoch = System.currentTimeMillis() / 1000
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier
            .align(Alignment.TopEnd)
            .padding(top = TimeCorner.TOP.dp, end = TimeCorner.RIGHT.dp)
            .graphicsLayer {
                val sway = if (less) CLOCK_STEPS[now.minute % CLOCK_STEPS.size] else -EclipseSky.drift(time.floatValue) * CLOCK_SWAY
                translationX = sway.dp.toPx()
            }, horizontalAlignment = Alignment.End) {
            BasicText("%02d:%02d".format(now.hour, now.minute), style = Type.cornerTime, maxLines = 1)
            if (sky != null) Row(Modifier.padding(top = Space.S4.dp), verticalAlignment = Alignment.CenterVertically) {
                BarGlyph(skyIcon(sky, epoch), SKY_GLYPH.dp, Ink.high)
                Spacer(Modifier.width(Space.S8.dp))
                BasicText(stringResource(skyWords(Weather.kindOf(sky.code))) + " · " + Weather.degrees(sky.temperature),
                    style = Type.cornerWeather, maxLines = 1)
            }
        }
    }
}
