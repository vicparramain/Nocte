package com.nocte.tv.ui.look

import androidx.compose.ui.graphics.compositeOver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.decode.DataSource
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.transform.Transformation
import com.nocte.tv.Tuning
import kotlin.math.ceil
import kotlin.math.roundToInt

/*
 * Música's pieces (Brisa's boards 20 and 25): a page's cover and its light on the ground, what plays with its bar and its
 * times, a song's lyrics, a list's row and the music bar. Every page of Música, Sonando ahora, the pódcasts and the radio
 * stand on them, so the cover is in one place whatever page opens and what plays looks one way everywhere.
 */

/**
 * Where a page of Música with a cover stands (an album's, a list's, a podcast's, what plays), in board pixels: board 25's
 * cover at the gutter, its top the window's of a title's page ([ArtWindow.Y]), and what goes beside it (the lyrics, the
 * songs, the notes, the stations) from [BESIDE_X] to the page's right margin and its foot.
 */
object MusicGrid {
    const val COVER = 420
    const val COVER_RADIUS = 20
    const val TOP = ArtWindow.Y
    const val GAP = Space.S64
    const val BESIDE_X = PageGrid.GUTTER + COVER + GAP
    /** Under the cover: the name's gap; the bar's under the words; the times' under the bar; the buttons' under them; from the bars to the name. */
    const val NAME_GAP = Space.S24
    const val BAR_GAP = Space.S20
    const val LINE_GAP = 6
    const val TIMES_GAP = Space.S8
    const val BUTTONS_GAP = 18
    const val BARS_GAP = 14
    /** How far in a row's words start (a row's own padding): a list's heading stands level with them. */
    const val ROW_IN = VideoGrid.PANEL_INSET
}

/**
 * The cover's light on the ground (board 25: a radial light 700 by 500 of the cover's colour at 16 %, its middle over the
 * cover, a little up and right of it): [tone] the cover's own colour ([Frost.toneOf]), its hue taken to a light that
 * shows on either ground ([artAccent]). It comes in as the cover's colour is read and crosses to the next song's; under
 * Tinte de la imagen alone, as every page's ([ArtSpill], whose disc and faint tint it is).
 */
@Composable
fun CoverSpill(tone: Color?) {
    val colour = animateColorAsState(tone?.let(::artAccent) ?: Color.Transparent, tween(Motion.ART_MS, easing = Motion.Decelerate),
        label = "cover light")
    ArtSpill({ colour.value.takeIf { it.alpha > 0f } }, SPILL_X, SPILL_Y, SPILL_W, SPILL_H, shown = { SPILL_SHARE * colour.value.alpha })
}

/** [ArtSpill]'s box for a disc of 700 by 500 whose middle stands 14 right and 36 up of the cover's, and its .22 taken to .16. */
private const val SPILL_W = 897
private const val SPILL_H = 476
private const val SPILL_X = PageGrid.GUTTER + MusicGrid.COVER / 2 + 14 - SPILL_W / 2
private const val SPILL_Y = MusicGrid.TOP + MusicGrid.COVER / 2 - 36 - 295
private const val SPILL_SHARE = .16f / .22f

/**
 * A cover standing still (a page's, a row's, the music bar's): its picture whole in the cards' finish, [w] by [h] with
 * corners of [radius], its small shadow under it and its rim over it. [content] fills it, over a card's own surface: what
 * shows while its picture comes, and round a station's logo.
 */
@Composable
fun CoverFrame(w: Int, modifier: Modifier = Modifier, h: Int = w, radius: Int = MusicGrid.COVER_RADIUS,
               content: @Composable BoxScope.() -> Unit) {
    val look = LocalLook.current
    Box(modifier.size(w.dp, h.dp).drawBehind { cardRest(radius.dp.toPx()) }) {
        Box(Modifier.matchParentSize().picture(radius.dp).drawBehind { drawRect(look.surface) }, content = content)
        Spacer(Modifier.matchParentSize().drawBehind { cardRim(radius.dp.toPx()) })
    }
}

/**
 * A picture fading in where its place already stands (its card's surface, [CoverFrame]'s): one fade ([Motion.fade]), its
 * [request] without Coil's own crossfade, which ran with it and drew the picture's first half twice as slowly; one that
 * Coil's memory already holds shows at once. [fades] false: whole as it comes, under a fade of its caller's
 * [onShown] tells that it is there, [onError] that it does not come.
 */
@Composable
fun FadingPicture(request: ImageRequest, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop, fades: Boolean = true,
                  onShown: () -> Unit = {}, onError: () -> Unit = {}) {
    val shown = remember(request) { mutableFloatStateOf(0f) }
    var fading by remember(request) { mutableStateOf(false) }
    AsyncImage(model = request, contentDescription = null, contentScale = scale,
        modifier = modifier.graphicsLayer {
            alpha = shown.floatValue
            compositingStrategy = pageFade
        },
        onSuccess = { state ->
            if (!fades || state.result.dataSource == DataSource.MEMORY_CACHE) shown.floatValue = 1f else fading = true
            onShown()
        },
        onError = { onError() })
    if (fading) LaunchedEffect(request) {
        animate(shown.floatValue, 1f, animationSpec = Motion.fade()) { value, _ -> shown.floatValue = value }
    }
}

/**
 * A game's picture (board 20), whole and sharp in a frame of [w] by [h]: a game's screen is of its console's own shape, so what
 * is left of the frame takes the game's own colour ([nightOf]), never black nor white bars. The picture and its ground are
 * one bitmap, made where Coil decodes it ([GameFrame]) and kept in its memory, so a row of games draws one picture a card.
 */
@Composable
fun GamePicture(url: String, w: Int, h: Int, modifier: Modifier = Modifier, fades: Boolean = true, onShown: () -> Unit = {},
                onError: () -> Unit = {}) {
    if (!Tuning.on("pictures")) return
    val context = LocalPlatformContext.current
    val scale = LocalDensity.current.density
    val request = remember(url, w, h, scale) {
        val wide = (w * scale).roundToInt()
        val high = (h * scale).roundToInt()
        ImageRequest.Builder(context).data(url).size(wide, high).scale(Scale.FIT).precision(Precision.INEXACT).allowHardware(false).crossfade(false)
            .transformations(LaidPicture(wide, high, "game", ::gameLaid)).build()
    }
    FadingPicture(request, modifier, ContentScale.FillBounds, fades, onShown, onError)
}

/**
 * What a game shows wherever it does (its card, the window, a saved moment's row): its picture ([GamePicture]), or, where it
 * has none or it does not come, the cover Nocte draws, its tone by [seed] and its [sign].
 */
@Composable
fun GameArt(url: String?, seed: String, w: Int, h: Int, modifier: Modifier = Modifier, sign: ImageVector = Icons.game,
            fades: Boolean = true, onShown: () -> Unit = {}) {
    var failed by remember(url) { mutableStateOf(false) }
    if (url != null && !failed) {
        GamePicture(url, w, h, modifier, fades, onShown, onError = { failed = true })
        return
    }
    NightCover(seed, modifier, sign)
    val told by rememberUpdatedState(onShown)
    LaunchedEffect(seed) { told() }
}

/** A game's picture whole in the frame's middle, as large as fits, on its own colour's light. */
private fun gameLaid(input: Bitmap, wide: Int, high: Int): Laid {
    val fit = minOf(wide / input.width.toFloat(), high / input.height.toFloat())
    val w = input.width * fit
    val h = input.height * fit
    val x = (wide - w) / 2f
    val y = (high - h) / 2f
    val (light, dark) = nightOf(Frost.toneOf(input) ?: NightTone.PIZARRA.light)
    return Laid(light, dark, Rect(0, 0, input.width, input.height), RectF(x, y, x + w, y + h))
}

/** How a picture stands in a frame of another shape: the ground's [light] into its [dark], what is [cut] of the picture and its [place]. */
class Laid(val light: Color, val dark: Color, val cut: Rect, val place: RectF)

/**
 * A picture laid on a ground of its own in a frame of [wide] by [high] pixels (a game's screen, a station's logo), as Coil
 * decodes it and kept in its memory so: one bitmap to draw. [lay] says how, or null to leave the picture as it comes; [kind]
 * names it among the frames.
 */
class LaidPicture(private val wide: Int, private val high: Int, private val kind: String,
                  private val lay: (Bitmap, Int, Int) -> Laid?) : Transformation() {
    override val cacheKey = "nocte.laid.$kind.$wide.$high"

    override suspend fun transform(input: Bitmap, size: coil3.size.Size): Bitmap {
        val laid = lay(input, wide, high) ?: return input
        val framed = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(framed)
        NightArt.ground(canvas, laid.light, laid.dark, wide.toFloat(), high.toFloat())
        // A small screen (a console's 160 by 144) grows by whole pixels first, so they stay sharp squares
        val by = ceil(laid.place.width() / laid.cut.width() - .01f).toInt()
        val picture = if (by > 1) Bitmap.createScaledBitmap(input, input.width * by, input.height * by, false) else input
        val cut = Rect(laid.cut.left * by, laid.cut.top * by, laid.cut.right * by, laid.cut.bottom * by).takeIf { by > 1 } ?: laid.cut
        canvas.drawBitmap(picture, cut, laid.place, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        if (picture !== input) picture.recycle()
        return framed
    }

    override fun equals(other: Any?): Boolean = other is LaidPicture && other.cacheKey == cacheKey

    override fun hashCode(): Int = cacheKey.hashCode()
}

/** The night behind what fills the screen (a podcast's video, a game): what shows round a picture of another shape. */
fun Modifier.screenNight(): Modifier = background(Look.Player.night)

/**
 * A card's [line] as long as it is whole in [w]: a part of it (after a [SEPARATOR]) that does not fit is left out, never cut
 * («Artista» for «Artista · 1,2 M usuarios mensuales»).
 */
@Composable
fun wholeLine(line: String, w: Int): String {
    val parts = line.split(SEPARATOR)
    if (parts.size < 2) return line
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(line, w, density) {
        fitWays(measurer, LineWays(parts.indices.reversed().map { parts.take(it + 1) }), Type.cardLine, with(density) { w.dp.roundToPx() })
            .layoutInput.text.text
    }
}

/** A row's cover and the music bar's (board 25): 68, its corners 12. */
const val COVER_SMALL = 68
const val COVER_SMALL_RADIUS = 12

/**
 * What plays (board 12's «lo que suena», board 25's beside the song): its three bars, [height] the tallest's, in the accent, grey while paused;
 * on a picture in [color], white. They move while it plays ([moving]), as [PlayingBars] does, whose bars these are, laid
 * at the board's width with nothing round them.
 */
@Composable
fun SoundingBars(moving: Boolean, modifier: Modifier = Modifier, height: Int = SOUNDING_H, color: Color? = null) {
    val unit = height / BARS_TALLEST
    val wide = 3 * (height / 5) + 2 * (height / 6)
    val across = wide / (BARS_W * unit)
    Box(modifier.size(wide.dp, height.dp)) {
        PlayingBars((BARS_BOX * unit).dp, color ?: if (moving) FocusLight.color else Brisa.look.meta, moving, Modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = across
                translationX = -BARS_LEFT * unit * across * density
                translationY = -BARS_TOP * unit * density
            })
    }
}

/** The bars' height beside a name (board 25), and [PlayingBars]' own box: its side, its bars' left, top, width and tallest. */
const val SOUNDING_H = 26
private const val BARS_BOX = 24f
private const val BARS_LEFT = 3.5f
private const val BARS_TOP = 4f
private const val BARS_W = 17f
private const val BARS_TALLEST = 16f

/**
 * The mark of what plays on its own cover (board 20's «álbum · sonando»): white bars on the kit's dark glass, 46 square, at
 * the foot's right; [raised] where the cover has a bar along its foot (an episode begun), clear over it.
 */
@Composable
fun BoxScope.SoundingBadge(moving: Boolean, raised: Boolean = false) {
    Box(Modifier
        .align(Alignment.BottomEnd)
        .padding(end = BADGE_IN.dp, bottom = (if (raised) BADGE_OVER_BAR else BADGE_IN).dp)
        .size(BADGE.dp)
        .drawBehind { rimmed(TAG_ART_FILL, COVER_SMALL_RADIUS.dp.toPx()) }, contentAlignment = Alignment.Center) {
        SoundingBars(moving, height = BADGE_BARS, color = Color.White)
    }
}

private const val BADGE = 46
private const val BADGE_IN = 14
private const val BADGE_OVER_BAR = 34
private const val BADGE_BARS = 22

/**
 * The name of what plays under its cover (board 25: 26/680), its bars before it: on one line that ends on a word, or on
 * [lines] of them (an episode's), its bars level with the first.
 */
@Composable
fun SoundingName(name: String, moving: Boolean, modifier: Modifier = Modifier, lines: Int = 1) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MusicGrid.BARS_GAP.dp)) {
        SoundingBars(moving)
        if (lines == 1) WordLine(name, SOUNDING_NAME, Modifier.weight(1f)) { Ink.full }
        else BasicText(name, Modifier.weight(1f), style = SOUNDING_NAME, maxLines = lines, overflow = TextOverflow.Ellipsis)
    }
}

private val SOUNDING_NAME: TextStyle get() = inter(26, 680, Ink.full, line = 28)

/**
 * What plays' bar as it draws itself over its place, [SONG_BAR] high (board 25): the accent over its track to [value]; with
 * the focus ([p]) its knob comes, the kit's own ([barKnob], board 13's): white, in the accent's ring.
 */
fun DrawScope.songBar(value: Float, p: Float) {
    // The track lies on the ground itself, where Día's own tone cannot be told from it: there it is a little deeper, flat
    pillBar(value, if (Brisa.look.light) lerp(Ink.track.compositeOver(Brisa.look.ground), Brisa.look.trackLine, .35f) else Ink.track,
        FocusLight.color)
    if (p <= .01f) return
    barKnob(Offset(size.width * value.coerceIn(0f, 1f), size.height / 2f), SONG_KNOB.dp.toPx() / 2f * p, p, KNOB_SHADE * p)
}

/** The song's bar's height, the music bar's own; the knob's side and its shadow. */
const val SONG_BAR = 6
private const val SONG_KNOB = 26
private const val KNOB_SHADE = .35f

/** The times under what plays' bar, one at each end: a note's words, their figures as wide as each other. */
@Composable
fun SongTimes(at: String, length: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText(at, style = SONG_TIME, maxLines = 1)
        BasicText(length, style = SONG_TIME, maxLines = 1)
    }
}

private val SONG_TIME: TextStyle get() = Type.note.copy(fontFeatureSettings = "tnum")

/**
 * A name in a line of words that opens its page (the artist and the album under what plays): plain words of the line at
 * rest, as board 25 draws them; focused, lit from within as a row is ([cinemaSurface]), as the line stands close under
 * another, its words full. The kit's [TextLink] is for a link with room round it (a title's page).
 */
@Composable
fun LineLink(words: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: TextStyle = Type.cardLine) {
    val p = rememberFocusGlide()
    BasicText(words, modifier
        .pressed(onClick, null) { p.focus(it) }
        .drawBehind {
            inset(-LINE_LINK_X.dp.toPx(), -LINE_LINK_Y.dp.toPx()) { cinemaSurface(TAG_RADIUS.dp.toPx(), p.value) }
        }, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, color = { lerp(Ink.mid, Ink.full, p.value) })
}

/** How far a focused [LineLink]'s frame reaches past its words. */
const val LINE_LINK_X = 8
private const val LINE_LINK_Y = 3

/** How far the line that sounds grows past its place on each side, in dp: more, the more lines its words take; its neighbours make it that room. */
class LyricRoom {
    var grown by mutableFloatStateOf(0f)
}

/** Where a line of the lyrics stands in its song (board 25); [PLAIN] in lyrics that say no times, there to be read. */
enum class Lyric { SUNG, NOW, COMING, PLAIN }

/**
 * A line of a song's lyrics, straight on the ground, in the middle of its column (the household, 31 December 2026: «me gustaría
 * centrado, más aire y más evidente la letra que está cantando en ese momento»; board 25 had them at the left, 36 and 46): the
 * one that sounds 54 in the first tone, the only one that is; those to come 34 and quieter, those sung quieter still. Its words
 * are laid out once at the large size and in one weight, and its place in the list is always a resting line's: the turn is only
 * drawn (it grows about its middle, those before and after it making its room), so nothing is measured again as the song goes
 * on and the list glides evenly (30 December 2026: «se mueven dando saltitos al pasar de una línea a la otra»; the lines
 * changed height and weight under a glide reckoned on the old ones). All of it on one curve, the list's too ([Motion.turn]);
 * with Menos animaciones its tone alone fades.
 */
@Composable
fun LyricLine(text: String, place: Lyric, room: LyricRoom, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val tone = animateColorAsState(when (place) {
        Lyric.SUNG -> look.quiet.copy(alpha = LYRIC_PAST)
        Lyric.NOW -> look.text
        Lyric.COMING -> look.meta.copy(alpha = LYRIC_NEXT)
        Lyric.PLAIN -> look.body
    }, Motion.fade(Motion.TURN_MS), label = "lyric tone")
    val grown = animateFloatAsState(if (place == Lyric.NOW) 1f else LYRIC_SMALL, Motion.turn(), label = "lyric size")
    val apart = animateFloatAsState(when (place) {
        Lyric.SUNG -> -(room.grown + LYRIC_AIR)
        Lyric.COMING -> room.grown + LYRIC_AIR
        else -> 0f
    }, Motion.turn(), label = "lyric room")
    BasicText(text, modifier.layout { measurable, constraints ->
        val line = measurable.measure(constraints)
        val height = (line.height * LYRIC_SMALL).roundToInt()
        if (place == Lyric.NOW) room.grown = ((line.height - height) / 2f).toDp().value
        layout(line.width, height) {
            line.placeWithLayer(0, (height - line.height) / 2) {
                scaleX = grown.value
                scaleY = grown.value
                translationY = apart.value.dp.toPx()
                transformOrigin = TransformOrigin.Center
            }
        }
    }, style = LYRIC_STYLE, maxLines = LYRIC_LINES, overflow = TextOverflow.Ellipsis, color = { tone.value })
}

/** The lyrics' sizes, the gap between two lines, a line's words at most, and how quiet those sung and those to come are. */
private const val LYRIC_NOW = 54f
private const val LYRIC_REST = 34f
private const val LYRIC_SMALL = LYRIC_REST / LYRIC_NOW
const val LYRIC_GAP = 32
private const val LYRIC_LINES = 3
private const val LYRIC_PAST = .55f
private const val LYRIC_NEXT = .8f
/** Round the line that sounds, past what it grows ([LyricRoom]). */
private const val LYRIC_AIR = 12f
/** Where the middle of the line that sounds stands under the lyrics' top, always the same: the middle of the screen. */
const val LYRIC_AT = 300
private val LYRIC_STYLE: TextStyle get() = inter(54, 780, Ink.full, line = 66, tracking = -.022f).copy(textAlign = TextAlign.Center)

/**
 * A list's row on a page of Música (a song, what comes next, an episode, a station), the kit's row (board 13) straight on
 * the ground, its [leading] (a number, a small cover) and its [trailing] (a length, the bars of what plays). [current], the
 * one that plays: in the accent's fine frame. OK [onClick], held [onLongClick].
 */
@Composable
fun MusicRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, line: CharSequence? = null, current: Boolean = false,
             onLongClick: (() -> Unit)? = null, leading: (@Composable () -> Unit)? = null,
             trailing: (@Composable RowScope.(() -> Float) -> Unit)? = null) =
    VideoPanelRow(title, onClick, modifier, line, current = current, onLongClick = onLongClick, leading = leading, trailing = trailing)

/** A row's figures (a track's number, a length), as wide as each other, a value's words ([RowValue]) lit with its focus [p]. */
@Composable
fun RowFigures(text: String, p: () -> Float, modifier: Modifier = Modifier) {
    BasicText(text, modifier, style = Type.rowNote.copy(fontFeatureSettings = "tnum"), maxLines = 1,
        color = { lerp(Ink.mid, Ink.high, p()) })
}

/**
 * A sheet of things to pick from over a page (a game's Partidas), a still moment: the page dimmed evenly, and in the screen's
 * middle Brisa's floating surface (board 22: corners 28, solid, in its deep shadow), [SHEET_W] wide and [h] high, whose rows
 * run to its edges. It settles over the page as a dialog does ([Settles]).
 */
@Composable
fun MomentsSheet(h: Int, settling: Settling, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        StillMoment {
            Box(Modifier.size(SHEET_W.dp, h.dp).floats(settling, PANEL_RADIUS.dp)) {
                Box(Modifier.matchParentSize().clip(RoundedCornerShape(PANEL_RADIUS.dp)), content = content)
            }
        }
    }
}

/** A sheet's width: the page's own, gutter to gutter. */
const val SHEET_W = PageGrid.W - 2 * PageGrid.GUTTER
