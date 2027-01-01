package com.nocte.tv.ui.look

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * Vesper Home's Inicio pieces that the kit (Cinema.kt) has not (github.com/KC900/vesper-home: Copyright (c) 2026 Horizon
 * Home Kit contributors and Vesper Home contributors, MIT licence, assets/licenses/VesperHome-MIT.txt): its Glass.Panel
 * as the top bar and the dock draw it, its Shade's fade, the shelves' scrim, the top bar's round buttons and moon chip,
 * the dock's places, the services' tiles and the spotlight's dots, from its HomeActivity, Glass and Shade, written again
 * here for Compose. Its sizes are its dp on a 960-wide screen; ours are twice them on the Board's 1920.
 */

/** Inicio's measures as Vesper Home's (HomeActivity, its side margin of 64 dp: [Cinema.EDGE]), in board pixels. */
object Home {
    /** The top bar: its top (26 + (EDGE - 48) / 2 dp) and height; its parts 8 dp apart. */
    const val BAR_H = 56
    /**
     * The spotlight at rest and compact over the open shelves (HomeActivity.updateHeroCompact), and the gap under it: a
     * shelf's from the next (look.md, rule 14).
     */
    const val HERO_COMPACT_H = 224
    const val HERO_COMPACT_GAP = PageGrid.SHELF_GAP
    /** The spotlight's logo at most (heroLogo: 440 dp wide, 86 dp high for the trend, 92 for a card, 50 compact). */
    const val LOGO_W = 880
    const val LOGO_H = 172
    /** The spotlight's words at most (heroTitle, heroLine: 560 dp). */
    const val TEXT_W = 1120

    /** The compact spotlight over the open shelves (Inicio's shelves start under it: three fit, as Vesper Home's). */
    const val HERO_COMPACT_TOP = 244
    /**
     * A shelf: its heading's line (the kit's [RowHeading], every row's, 52 high), the room over and under its cards
     * (HomeActivity.row: 6 and 8 dp), the gap after it.
     */
    const val HEADING_H = ROW_HEADING_H
    const val ROW_TOP = 12
    const val ROW_BOTTOM = 16
    const val SHELF_TAIL = 12
}

/** OK on a piece, its long press where it has one; [onFocus] hears the focus come and go; at an edge, it bumps ([bumps]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.pressed(onClick: () -> Unit, onLongClick: (() -> Unit)?, onFocus: (Boolean) -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return bumps().onFocusChanged { onFocus(it.isFocused) }.then(
        if (onLongClick == null) Modifier.clickable(source, null, onClick = onClick)
        else Modifier.combinedClickable(source, null, onLongClick = onLongClick, onClick = onClick),
    )
}

/**
 * A glyph of the top bar, in [color] (the words' tone) on its solid panel: Brisa's panels need no shadow under it.
 */
@Composable
fun BarGlyph(icon: ImageVector, size: Dp, color: Color = Cinema.text, modifier: Modifier = Modifier) {
    val painter = rememberVectorPainter(icon)
    val tint = remember(color) { ColorFilter.tint(color) }
    Spacer(modifier.size(size).drawBehind {
        with(painter) { draw(this@drawBehind.size, colorFilter = tint) }
    })
}

/** [TopButtonFace] at a still focus [p] (the kit's shots). */
@Composable
internal fun TopButtonFace(icon: ImageVector, p: Float, modifier: Modifier = Modifier) = TopButtonFace(icon, { p }, modifier)

@Composable
internal fun TopButtonFace(icon: ImageVector, p: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier
        .size(Home.BAR_H.dp)
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .glass(GLASS_RADIUS.dp)
        .drawBehind { cinemaGlass(GLASS_RADIUS.dp.toPx(), p()) },
        contentAlignment = Alignment.Center) {
        BarGlyph(icon, 26.dp)
    }
}

/**
 * A tile of Inicio's shelves of places (Bibliotecas, Explorar por género): the cards' landscape picture
 * ([Cinema.TILE_W]), its [name] on it at its foot, white in both variants as it lies on a picture (Brisa's still's label:
 * 24/760 over the picture's shade, [Type.onArt]), and its [line] under the name; a tile with no picture is a made cover
 * in the night's tones ([MadeCoverArt]), never a blank tile. The card's rest and rim, and its focus ([cinemaRing]: 6 %
 * larger, the accent's ring, lifted in its halo). [art] fills the tile.
 */
@Composable
fun ServiceTile(name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {},
                art: (@Composable BoxScope.() -> Unit)? = null) {
    val glide = rememberFocusGlide()
    val side = CARD_ZOOM * Cinema.TILE_W / 2f
    Box(modifier
        .pressed(onClick, null) { glide.focus(it); onFocused(it) }
        .onTopWhileFocused(glide)
        .size((Cinema.TILE_W + 2 * Cinema.PAD).dp, (Cinema.TILE_H + 2 * Cinema.PAD).dp)
        .graphicsLayer { focusRise(glide.value, Grow.CARD, side) }
        .drawWithContent {
            val pad = Cinema.PAD.dp.toPx()
            val r = CARD_RADIUS.dp.toPx()
            cardRest(r, glide.value, pad)
            drawContent()
            cinemaRing(r + pad, glide.value)
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(Cinema.TILE_W.dp, Cinema.TILE_H.dp).picture(CARD_RADIUS.dp)) {
            if (art != null) art() else MadeCoverArt(remember(name) { MadeCover(null, null, name) }, Modifier.matchParentSize())
            Spacer(Modifier.matchParentSize().drawBehind {
                drawRect(TILE_SHADE)
                cardRim(CARD_RADIUS.dp.toPx())
            })
            Column(Modifier.align(Alignment.BottomStart).padding(start = Space.S20.dp, end = Space.S20.dp, bottom = TILE_WORDS_FOOT.dp)) {
                BasicText(name, style = Type.onArt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (line != null) BasicText(line, style = Type.onArtLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A tile's shade under its words (Brisa's .shade: clear to 46 % of its height, black .62 at its foot), and their room. */
private val TILE_SHADE = Brush.verticalGradient(0f to Color.Transparent, .46f to Color.Transparent, 1f to Color(0x9E000000))
private const val TILE_WORDS_FOOT = 18

// ----- baked layers -------------------------------------------------------------------------------------------------

/** The baked layers by key, made once each (a theme's fade, the shelves' scrim). */
private object HomeBaked {
    private val made = HashMap<String, ImageBitmap>()

    @Synchronized
    fun of(key: String, make: () -> Bitmap): ImageBitmap = made.getOrPut(key) { make().also { it.prepareToDraw() }.asImageBitmap() }

    @Synchronized
    fun forget(vararg prefixes: String) {
        made.keys.removeAll { key -> prefixes.any { key.startsWith(it) } }
    }
}

/** The page's shade and top band forgotten, baked again when next asked ([forgetPageShades]: a cold start's shots). */
internal fun forgetPageBakes() = HomeBaked.forget("shade-page-", "page-top-")

/** 0 below [a], 1 above [b], an S-curve between (Shade.ease). */
private fun ease(a: Float, b: Float, x: Float): Float {
    val t = (x - a) / (b - a)
    return when {
        t <= 0f -> 0f
        t >= 1f -> 1f
        else -> t * t * (3f - 2f * t)
    }
}

/** A 4x4 ordered dither of one 8-bit step, so a long faint fade shows no bands (Shade.DITHER). */
private val DITHER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5).map { (it + .5f) / 16f - .5f }

private fun byteOf(alpha: Float, x: Int, y: Int): Int = (alpha * 255f + DITHER[(y and 3) * 4 + (x and 3)]).roundToInt().coerceIn(0, 255)

/** A page's shade over its artwork, in the ground: its left's fade [left] (at a fraction of the width), a touch at its top and its foot, dithered. */
private fun shade(look: Look, left: (Float) -> Float): Bitmap {
    val w = 960
    val h = 540
    val rgb = look.ground.toArgb() and 0x00FFFFFF
    val edge = FloatArray(w) { x -> left(x / (w - 1f)) }
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val fy = y / (h - 1f)
        val top = .32f * (1f - ease(0f, .16f, fy))
        val bottom = .94f * ease(.5f, .97f, fy)
        val vertical = maxOf(top, bottom)
        for (x in 0 until w) {
            val a = edge[x] + vertical - edge[x] * vertical
            pixels[y * w + x] = (byteOf(a, x, y) shl 24) or rgb
        }
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, w, 0, 0, w, h) }
}

/**
 * Vesper Home's own scrim (HomeActivity's shelvesScrim): clear over the top half, then darkening under the words to .58 at
 * the foot. A title's or a person's page keeps it under its own deeper left ([pageShade]): its words lie at the left.
 */
private fun pageScrim(): Bitmap = scrim(floatArrayOf(0f, 0f, 0f, .36f, .5f, .58f))

/** A scrim of one column, [stops] evenly from the top to the foot, in a blue-black. */
private fun scrim(stops: FloatArray): Bitmap {
    val h = 540
    val pixels = IntArray(h) { y ->
        val at = y / (h - 1f) * (stops.size - 1)
        val i = at.toInt().coerceAtMost(stops.size - 2)
        val a = stops[i] + (stops[i + 1] - stops[i]) * (at - i)
        (byteOf(a, 0, y) shl 24) or 0x06080C
    }
    return Bitmap.createBitmap(1, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, 1, 0, 0, 1, h) }
}

/**
 * A page's shade (a title's and a person's, the whole screen since 13 December 2026): Inicio's shade with its left deeper
 * and wider, nearly whole to 48 % of the width and gone by 98 %, so the page's words (lines of 1120 from the gutter) read
 * over a bright sky too, and the artwork's right stays lit; under it Vesper Home's own scrim ([pageScrim]). One picture,
 * as Inicio's.
 */
fun pageShade(look: Look): ImageBitmap = HomeBaked.of("shade-page-${look.key}") {
    withScrim(shade(look) { fx -> .88f * (1f - ease(.48f, .98f, fx)) }, pageScrim())
}

/**
 * Over a page's top margin once the page has moved down (DetailsPageFrame): the theme's ground, nearly whole at the
 * screen's top and gone at the words' top, so what the page moved up fades out at the screen's edge rather than cut
 * there. One column, stretched across.
 */
fun pageTop(look: Look): ImageBitmap = HomeBaked.of("page-top-${look.key}") {
    val h = DetailsPage.PAD_TOP
    val rgb = look.ground.toArgb() and 0x00FFFFFF
    val pixels = IntArray(h) { y -> (byteOf(.96f * (1f - ease(0f, 1f, y / (h - 1f))), 0, y) shl 24) or rgb }
    Bitmap.createBitmap(1, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, 1, 0, 0, 1, h) }
}

/** [shade] with [scrim] (one column) laid over it, composited as the screen lays the two, at the shade's size. */
private fun withScrim(shade: Bitmap, scrim: Bitmap): Bitmap {
    val w = shade.width
    val h = shade.height
    val under = IntArray(w * h)
    shade.getPixels(under, 0, w, 0, 0, w, h)
    val over = IntArray(scrim.height)
    scrim.getPixels(over, 0, 1, 0, 0, 1, scrim.height)
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val c = over[(y * scrim.height / h).coerceAtMost(scrim.height - 1)]
        val ac = (c ushr 24) / 255f
        for (x in 0 until w) {
            val s = under[y * w + x]
            val asl = (s ushr 24) / 255f * (1f - ac)
            val a = ac + asl
            if (a <= 0f) continue
            fun channel(shift: Int) = ((((c shr shift) and 255) * ac + ((s shr shift) and 255) * asl) / a).roundToInt().coerceIn(0, 255)
            pixels[y * w + x] = ((a * 255f).roundToInt().coerceIn(0, 255) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, w, 0, 0, w, h) }
}

/**
 * A baked layer over the whole screen, [alpha] of it: the alpha on the picture's own draw (one picture, so the same), never
 * a full-screen buffer of its own while it fades (Inicio's scrim as the shelves open).
 */
@Composable
fun ScreenLayer(picture: ImageBitmap, alpha: () -> Float = { 1f }) {
    Image(picture, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()
        .graphicsLayer {
            this.alpha = alpha()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        })
}
