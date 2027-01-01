package com.nocte.tv.ui.look

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import com.nocte.tv.Tuning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * A story (Brisa's board 27, and make.py's resumen(), which draws its Top 5 on the whole screen): a page at a time on a night
 * of its own, the same in Noche and Día ([StoryGround]), so its words are white and its keys the night's whatever the variant.
 * Along its top how far it has come ([StoryPills]); at its left the eyebrow and one idea, the great figure and its title and
 * line under it; at its right what it is about, posters, a window, a week ([StoryPage]); at its foot the keys ([StoryKeys]).
 * Every piece brings the gap over it that the board gives it, so a page is its pieces one after the other.
 */

/** A story's measures (resumen()'s). */
object StoryGrid {
    const val SIDE = 128
    /** From the page's top: the pills, the words' first line, and the pictures at its right. */
    const val PILLS_TOP = 56
    const val TOP = 150
    const val PICTURES_TOP = 250
    /** What stands under a page's headline across its whole width (its posters, its figures), and between two of them. */
    const val ROW_TOP = 356
    const val ROW_GAP = 32
    /** The pictures' room, three posters wide; a window in it at the screen's own shape; the words' column beside them. */
    val PICTURES_W = 3 * CardShape.POSTER.w + 2 * ROW_GAP
    val PICTURES_H = CardShape.POSTER.h
    val WINDOW_H = PICTURES_W * 9 / 16
    val WORDS_W = PageGrid.W - 2 * SIDE - PICTURES_W - Space.S48
    const val FOOT = 56
}

/** A story's inks, on its own night: its eyebrow's, its words', a line's, its keys' and a bar's track. */
object StoryInk {
    /** The look of what stands on a story's ground, the night's whatever the variant. */
    val night: Look get() = NIGHT
    val eyebrow = Color(0xFFC9B8FF)
    val words = Color.White
    val line = Color(0xBFFFFFFF)
    val keys = Color(0xCCFFFFFF)
    val track = Color(0x4DFFFFFF)
}

/** The night's look, for a story's pieces that take one (its keys' caps, its pictures' shadows): Noche's, whatever the variant. */
private val NIGHT = Look(Variant.NOCHE)

/**
 * A story's ground (board 27's radial-gradient): a violet light at the top right falling away into a deep violet night. The
 * light is made once a story, off the main thread, a quarter of the screen and dithered (live it would cost the Streamer's GPU
 * dearly, and bare it would band), and fades in over the flat night.
 */
@Composable
fun StoryGround(modifier: Modifier = Modifier) {
    val light by produceState<ImageBitmap?>(null) { value = withContext(Dispatchers.Default) { StoryNight.paint() } }
    val shown by animateFloatAsState(if (light != null) 1f else 0f, Motion.fade(), label = "story night")
    Spacer(modifier.fillMaxSize().drawBehind {
        drawRect(StoryNight.ground)
        light?.let {
            drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = shown,
                filterQuality = FilterQuality.Low)
        }
    })
}

/** [StoryGround]'s picture: an ellipse of light 1300 by 900 from (78 %, 22 %), gone at 70 % of its way (CSS's own mix, in sRGB). */
private object StoryNight {
    val ground = Color(0xFF160E24)
    private val light = intArrayOf(0x4A, 0x2E, 0x6E)
    private val night = intArrayOf(0x16, 0x0E, 0x24)
    private const val W = PageGrid.W / 4
    private const val H = 270
    private const val STEP = 4f
    private const val X = .78f * PageGrid.W
    private const val Y = .22f * 1080
    private const val RX = 1300f
    private const val RY = 900f
    private const val END = .7f

    fun paint(): ImageBitmap {
        val pixels = IntArray(W * H)
        for (j in 0 until H) for (i in 0 until W) {
            val dx = ((i + .5f) * STEP - X) / RX
            val dy = ((j + .5f) * STEP - Y) / RY
            val t = (sqrt(dx * dx + dy * dy) / END).coerceAtMost(1f)
            val grain = GRAIN[(j and 3) * 4 + (i and 3)]
            var colour = 0xFF
            for (c in 0 until 3) {
                val level = light[c] + (night[c] - light[c]) * t
                colour = colour shl 8 or (level + grain).toInt().coerceIn(0, 255)
            }
            pixels[j * W + i] = colour
        }
        val bitmap = Bitmap.createBitmap(pixels, W, H, Bitmap.Config.ARGB_8888)
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }

    /** A breath of dither, 0 to 1 (Bayer's 4 by 4): each level rounds up as often as it is near to. */
    private val GRAIN = floatArrayOf(0f, 8f, 2f, 10f, 12f, 4f, 14f, 6f, 3f, 11f, 1f, 9f, 15f, 7f, 13f, 5f).map { (it + .5f) / 16f }
}

/**
 * How far a story has come: a pill a page along the top ([count]), those behind whole in white, the one on show filling as
 * its time runs ([fill], 0 to 1, read as it draws), the rest their track.
 */
@Composable
fun StoryPills(count: Int, modifier: Modifier = Modifier, fill: (Int) -> Float) {
    Spacer(modifier
        .padding(start = StoryGrid.SIDE.dp, top = StoryGrid.PILLS_TOP.dp, end = StoryGrid.SIDE.dp)
        .fillMaxWidth()
        .height(PILL_H.dp)
        // Its own layer: a fill redraws it every frame, and nothing else
        .graphicsLayer()
        .drawBehind {
            val gap = PILL_GAP.dp.toPx()
            val width = (size.width - gap * (count - 1)) / count
            for (index in 0 until count) {
                pillBar(fill(index), StoryInk.track, StoryInk.words, topLeft = Offset(index * (width + gap), 0f),
                    size = Size(width, size.height))
            }
        })
}

private const val PILL_H = 6
private const val PILL_GAP = 10

/**
 * A story's page: its [eyebrow] and its [words] from the left, and either what it is about at the right ([pictures], the words
 * keeping to their column beside them) or a row of its own under the words' headline ([under], the page's whole width).
 */
@Composable
fun StoryPage(eyebrow: String, modifier: Modifier = Modifier, pictures: (@Composable ColumnScope.() -> Unit)? = null,
              under: (@Composable ColumnScope.() -> Unit)? = null, words: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier
            .padding(start = StoryGrid.SIDE.dp, top = StoryGrid.TOP.dp, end = StoryGrid.SIDE.dp)
            .then(if (pictures != null) Modifier.width(StoryGrid.WORDS_W.dp) else Modifier)) {
            BasicText(eyebrow.uppercase(Locale.ROOT), Modifier.lineBox(EYEBROW), style = EYEBROW, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            words()
        }
        if (under != null) {
            Column(Modifier.padding(start = StoryGrid.SIDE.dp, top = StoryGrid.ROW_TOP.dp, end = StoryGrid.SIDE.dp), content = under)
        }
        if (pictures != null) {
            Column(Modifier.align(Alignment.TopEnd).padding(top = StoryGrid.PICTURES_TOP.dp, end = StoryGrid.SIDE.dp),
                horizontalAlignment = Alignment.End, content = pictures)
        }
    }
}

private val EYEBROW = inter(20, 780, StoryInk.eyebrow, line = 24, tracking = .15f)
private val HEADLINE = inter(64, 800, StoryInk.words, line = 63, tracking = -.036f)
private val TITLE = inter(44, 780, StoryInk.words, line = 55, tracking = -.02f)
private val LINE = inter(24, 460, StoryInk.line, line = 36)
private val CAPTION = inter(20, 620, StoryInk.line, line = 26)

/** A page's headline (resumen()'s: 64/800), on two lines at most. */
@Composable
fun StoryHeadline(text: String, modifier: Modifier = Modifier) = BasicText(text, modifier.padding(top = HEADLINE_GAP.dp).lineBox(HEADLINE),
    style = HEADLINE, maxLines = 2, overflow = TextOverflow.Ellipsis)

private const val HEADLINE_GAP = 18

/**
 * The title a page is about, in its headline's place: its official [logo] whole, as it is made (white on a night), else its
 * [name]. The logo's room is kept while it comes, so nothing under it moves.
 */
@Composable
fun StoryName(name: String, logo: Any?, modifier: Modifier = Modifier) {
    val model = logo?.takeIf { Tuning.on("pictures") }
    if (model != null) {
        val context = LocalPlatformContext.current
        val request = remember(model) { logoRequest(context, model) }
        val painter = rememberAsyncImagePainter(request)
        val state by painter.state.collectAsState()
        if (state !is AsyncImagePainter.State.Error) {
            val whole = painter.intrinsicSize
            Box(modifier.padding(top = HEADLINE_GAP.dp).size(LOGO_W.dp, LOGO_H.dp), Alignment.BottomStart) {
                if (state is AsyncImagePainter.State.Success && whole.isSpecified && whole.width > 0f && whole.height > 0f) {
                    val fit = with(LocalDensity.current) {
                        val scale = minOf(LOGO_W.dp.toPx() / whole.width, LOGO_H.dp.toPx() / whole.height)
                        Modifier.size((whole.width * scale).toDp(), (whole.height * scale).toDp())
                    }
                    Image(painter, contentDescription = name, contentScale = ContentScale.Fit, modifier = fit)
                }
            }
            return
        }
    }
    StoryHeadline(name, modifier)
}

/** A logo's room: as wide as the words' column lets it read well, and as high as a headline of two lines. */
private const val LOGO_W = 520
private const val LOGO_H = 126

/**
 * A page's great figure (board 27: 220/800, its digits pressed together): [value], counting up from nothing as its page
 * settles in, in the room its last figure takes, so nothing beside it moves; whole at once with Menos animaciones. [text]
 * writes it («38 %»).
 */
@Composable
fun StoryFigure(value: Int, modifier: Modifier = Modifier, text: (Int) -> String = { "$it" }) =
    Counting(value, remember { StoryFigures.style(StoryFigures.SIZE) }, modifier.padding(top = FIGURE_GAP.dp), text)

/** [value] in [style], counting up from nothing as it comes, and on from where it stood as it changes. */
@Composable
internal fun Counting(value: Int, style: TextStyle, modifier: Modifier = Modifier, text: (Int) -> String = { "$it" }) {
    val less = Motion.less
    val count = remember { Animatable(if (less) value.toFloat() else 0f) }
    LaunchedEffect(value, less) {
        if (less) count.snapTo(value.toFloat())
        else count.animateTo(value.toFloat(), tween(StoryFigures.COUNT_MS, easing = Motion.Decelerate))
    }
    val now by remember { derivedStateOf { count.value.roundToInt() } }
    Box(modifier) {
        BasicText(text(value), Modifier.lineBox(style).graphicsLayer { alpha = 0f }, style = style, maxLines = 1, softWrap = false)
        BasicText(text(now), Modifier.lineBox(style), style = style, maxLines = 1, softWrap = false)
    }
}

private const val FIGURE_GAP = 24

/** A story's figures: their size alone on a page, and side by side by how many digits they are in all ([side]). */
internal object StoryFigures {
    const val SIZE = 220
    const val COUNT_MS = 900

    fun style(size: Int): TextStyle = inter(size, 800, StoryInk.words, line = size * 9 / 10, tracking = -.05f, tabular = true)

    /** The size [digits] in all fit side by side at, over their names, within the page's width. */
    fun side(digits: Int): Int = when {
        digits <= 10 -> SIZE
        digits <= 13 -> 176
        else -> 140
    }
}

/** Several figures side by side (the story's last page), each over its name: as large as they fit ([StoryFigures.side]). */
@Composable
fun StoryFigureRow(figures: List<Pair<Int, String>>, modifier: Modifier = Modifier) {
    val size = StoryFigures.side(figures.sumOf { "${it.first}".length })
    Row(modifier, Arrangement.spacedBy(FIGURES_APART.dp)) {
        for ((value, name) in figures) Column {
            Counting(value, remember(size) { StoryFigures.style(size) })
            StoryTitle(name)
        }
    }
}

private const val FIGURES_APART = 72

/** What a page's figure counts, under it («horas viendo cosas»: 44/780), on two lines at most. */
@Composable
fun StoryTitle(text: String, modifier: Modifier = Modifier) = BasicText(text, modifier.padding(top = TITLE_GAP.dp).lineBox(TITLE),
    style = TITLE, maxLines = 2, overflow = TextOverflow.Ellipsis)

private const val TITLE_GAP = 10

/** A line under a page's title (24/460, quieter), on two at most. */
@Composable
fun StoryLine(text: String, modifier: Modifier = Modifier) = BasicText(text, modifier.padding(top = LINE_GAP.dp), style = LINE,
    maxLines = 2, overflow = TextOverflow.Ellipsis)

/** A [StoryLine] with what it is before it: Gemini's line with its spark, the longest streak with its flame. */
@Composable
fun StoryNote(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = LINE_GAP.dp), Arrangement.spacedBy(Space.S12.dp)) {
        Box(Modifier.height(NOTE_LINE.dp), Alignment.Center) { Icon(icon, StoryInk.eyebrow, 26.dp) }
        BasicText(text, style = LINE, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private const val LINE_GAP = 18
private const val NOTE_LINE = 36

/** What the pictures at a page's right are («Lo que más viste»), under them. */
@Composable
fun StoryCaption(text: String, modifier: Modifier = Modifier) = BasicText(text, modifier.padding(top = CAPTION_GAP.dp), style = CAPTION,
    maxLines = 1, overflow = TextOverflow.Ellipsis)

private const val CAPTION_GAP = 25

/** A poster in a story, as large as every poster and still, as nothing here takes the focus; [art] fills it. */
@Composable
fun StoryPoster(modifier: Modifier = Modifier, art: @Composable BoxScope.() -> Unit) =
    StoryPicture(CardShape.POSTER.w, CardShape.POSTER.h, CardShape.POSTER.radius, Lift.E1, modifier, art)

/** The window of a page about one title: its artwork framed ([ArtWindow]'s corners and depth), in the pictures' room. */
@Composable
fun StoryWindow(modifier: Modifier = Modifier, art: @Composable BoxScope.() -> Unit) =
    StoryPicture(StoryGrid.PICTURES_W, StoryGrid.WINDOW_H, ArtWindow.RADIUS, Lift.E3, modifier, art)

/** A picture on a story's night: its [lift]'s shadow in the night's tone, the night's surface while it comes, its rim over it. */
@Composable
private fun StoryPicture(w: Int, h: Int, corner: Int, lift: Lift, modifier: Modifier, art: @Composable BoxScope.() -> Unit) {
    Box(modifier
        .size(w.dp, h.dp)
        .drawBehind {
            val r = corner.dp.toPx()
            lift.draw(this, Rect(Offset.Zero, size), r, 1f, NIGHT)
            drawRoundRect(StoryInk.track, cornerRadius = CornerRadius(r), alpha = EMPTY)
        }
        .corners(corner.dp)) {
        art()
        Spacer(Modifier.matchParentSize().drawBehind { cardRim(corner.dp.toPx()) })
    }
}

/** How much of the track's white a picture still to come shows. */
private const val EMPTY = .3f

/**
 * A week in bars, Monday first ([days], each its minutes; [names] under them): the day watched most ([most]) in white, the
 * rest quiet, each as tall as its share of it, rising one after the other as the page settles in.
 */
@Composable
fun StoryWeek(days: List<Int>, names: List<String>, most: Int, modifier: Modifier = Modifier) {
    val top = (days.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(modifier.width(StoryGrid.PICTURES_W.dp), Arrangement.spacedBy(Space.S24.dp)) {
        days.forEachIndexed { index, minutes ->
            val lit = index == most
            val rise = rememberRise(index * RISE_STEP_MS)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.fillMaxWidth().height((StoryGrid.PICTURES_H - DAY_NAME - Space.S16).dp).drawBehind {
                    // A day without a minute still shows where it is: a sliver of its bar
                    val tall = maxOf(Space.S8.dp.toPx(), size.height * minutes / top) * rise.value
                    val r = minOf(CardShape.POSTER.radius.dp.toPx(), tall / 2)
                    drawRoundRect(if (lit) StoryInk.words else StoryInk.track, topLeft = Offset(0f, size.height - tall),
                        size = Size(size.width, tall), cornerRadius = CornerRadius(r))
                })
                BasicText(names[index], Modifier.padding(top = Space.S16.dp), style = if (lit) DAY_LIT else CAPTION, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private const val DAY_NAME = 26
private val DAY_LIT = CAPTION.copy(color = StoryInk.words)

/**
 * What the hours were of ([shares]: a name and its share of a hundred, the greatest first), a line each over its bar: the first
 * in white, the rest quieter; the bars and the shares grow together as the page settles in ([text] writes a share).
 */
@Composable
fun StoryShares(shares: List<Pair<String, Int>>, modifier: Modifier = Modifier, text: (Int) -> String) {
    Column(modifier.width(StoryGrid.PICTURES_W.dp), Arrangement.spacedBy(Space.S40.dp)) {
        shares.forEachIndexed { index, (name, share) ->
            val rise = rememberRise(index * RISE_STEP_MS)
            val now by remember(share) { derivedStateOf { (share * rise.value).roundToInt() } }
            val style = if (index == 0) SHARE else SHARE_QUIET
            Column {
                Row(Modifier.fillMaxWidth()) {
                    BasicText(name, Modifier.weight(1f).lineBox(style), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(text(now), Modifier.lineBox(style), style = style, maxLines = 1)
                }
                Spacer(Modifier.padding(top = Space.S16.dp).fillMaxWidth().height(PILL_H.dp).drawBehind {
                    pillBar(share / 100f * rise.value, StoryInk.track, if (index == 0) StoryInk.words else StoryInk.line)
                })
            }
        }
    }
}

private val SHARE = inter(36, 770, StoryInk.words, line = 40, tracking = -.018f, tabular = true)
private val SHARE_QUIET = SHARE.copy(color = StoryInk.line)

/** How far a part of a page has risen as it settles in, from [after] ms: 0 to 1; whole with Menos animaciones. */
@Composable
private fun rememberRise(after: Int): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val less = Motion.less
    val rise = remember { Animatable(if (less) 1f else 0f) }
    LaunchedEffect(less) {
        if (less) rise.snapTo(1f) else rise.animateTo(1f, tween(RISE_MS, delayMillis = after, easing = Motion.Decelerate))
    }
    return rise
}

private const val RISE_MS = 600
private const val RISE_STEP_MS = 50

/** The keys a story takes now, at its foot, in the night's caps; what they do changes in a fade. */
@Composable
fun BoxScope.StoryKeys(text: String) {
    Crossfade(text, Modifier.align(Alignment.BottomStart).padding(start = StoryGrid.SIDE.dp, bottom = StoryGrid.FOOT.dp), Motion.fade(),
        label = "story keys") { KeyCaps(it, look = NIGHT, words = StoryInk.keys) }
}

/** The sign of a story that waits ([text], «En pausa»), under its pills' end, as much as [shown] says (read as it draws). */
@Composable
fun BoxScope.StoryPaused(text: String, shown: () -> Float) {
    Row(Modifier
        .align(Alignment.TopEnd)
        .padding(top = StoryGrid.TOP.dp, end = StoryGrid.SIDE.dp)
        .graphicsLayer {
            alpha = shown()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }, Arrangement.spacedBy(Space.S12.dp), Alignment.CenterVertically) {
        Icon(Icons.pause, StoryInk.line, 24.dp)
        BasicText(text, style = CAPTION.copy(textAlign = TextAlign.End), maxLines = 1)
    }
}

/** A story still being read: the kit's wait, white, in the screen's middle. */
@Composable
fun StoryWait(loading: Boolean) =
    LoadingMark(loading, Modifier.fillMaxSize(), night = true)
