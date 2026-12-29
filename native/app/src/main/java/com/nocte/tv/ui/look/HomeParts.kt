package com.nocte.tv.ui.look

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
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
    const val BAR_TOP = 68
    const val BAR_H = 56
    const val BAR_GAP = 16
    /** Under the dock's line, the column's foot (22 + (EDGE - 48) / 2 dp). */
    const val FOOT = 60
    /**
     * The spotlight at rest and compact over the open shelves (HomeActivity.updateHeroCompact), and the gap under it: a
     * shelf's from the next (look.md, rule 14).
     */
    const val HERO_H = 360
    const val HERO_COMPACT_H = 224
    const val HERO_GAP = 36
    const val HERO_COMPACT_GAP = PageGrid.SHELF_GAP
    /** The spotlight's logo at most (heroLogo: 440 dp wide, 86 dp high for the trend, 92 for a card, 50 compact). */
    const val LOGO_W = 880
    const val LOGO_H = 172
    const val LOGO_COMPACT_H = 100
    /** The spotlight's words at most (heroTitle, heroLine: 560 dp). */
    const val TEXT_W = 1120
    /** The dock's tiles (38 dp art in a 3 dp frame), their gap, the pill's padding and corners (buildCinemaDock). */
    const val TILE = 88
    const val TILE_GAP = 8
    const val DOCK_PAD_X = 22
    const val DOCK_PAD_Y = 14
    const val DOCK_R = 40
    const val DOCK_PILL_H = TILE + 2 * DOCK_PAD_Y
    /** The line under the dock: 8 dp under it, one line of 21 px (Vesper Home's 9.5 sp read small from the sofa: look.md, rule 2). */
    const val CAPTION_TOP = 16
    const val CAPTION_H = 32
    /** The dock's foot, and where the spotlight ends over it at rest. */
    const val DOCK_BOTTOM = 1080 - FOOT - CAPTION_H - CAPTION_TOP
    const val DOCK_TOP = DOCK_BOTTOM - DOCK_PILL_H
    /**
     * Nocte's Inicio at rest (the household's sketches, 28 December 2026): Tus apps' heading's top, and the hero's button's
     * foot over it, the carousel's dots under the button.
     */
    const val APPS_TOP = 724
    const val HERO_BOTTOM = 600
    const val DOTS_GAP = 40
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
    /** The services' tiles' glass, at rest and focused (HomeActivity: SVC_FILL, SVC_FILL_FOCUS). */
    val serviceFill = Color(0x12FFFFFF)
    val serviceFillFocus = Color(0x24FFFFFF)
}

/**
 * The top bar's glass, its corners [radius] (the kit's, never a capsule's): the kit's one glass ([Modifier.glass]);
 * [shown] its share as the focus comes (the focus glass takes its place).
 */
fun Modifier.topGlass(radius: Dp, shown: () -> Float = { 1f }): Modifier = glass(radius, shown = shown)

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

/** The top bar's words: the kit's type in white at [size], over the kit's text shade ([Cinema.shadow]), legible over any artwork. */
fun barWords(size: Int, tracking: Float = 0f, tabular: Boolean = false, weight: Int = 600, color: Color = Cinema.text): TextStyle =
    inter(size, weight, color, tracking = tracking, tabular = tabular).copy(shadow = Cinema.shadow)

/** The top bar's glyphs' shadow: the glyph again in black, [GLYPH_SHADOW_ALPHA] of it, 2 px under it. */
private val GLYPH_SHADOW = ColorFilter.tint(Color.Black)
private const val GLYPH_SHADOW_ALPHA = .45f

/**
 * A glyph of the top bar, white over its own soft shadow as the bar's words are ([barWords]): clear glass over a light
 * sky leaves a bare white glyph faint.
 */
@Composable
fun BarGlyph(icon: ImageVector, size: Dp, color: Color = Cinema.text, modifier: Modifier = Modifier) {
    val painter = rememberVectorPainter(icon)
    val tint = remember(color) { ColorFilter.tint(color) }
    Spacer(modifier.size(size).drawBehind {
        translate(top = 2.dp.toPx()) { with(painter) { draw(this@drawBehind.size, GLYPH_SHADOW_ALPHA, GLYPH_SHADOW) } }
        with(painter) { draw(this@drawBehind.size, colorFilter = tint) }
    })
}

/**
 * A button of the top bar (HomeActivity.glassIconButton), the kit's rounded square as the top's capsules ([Capsule]): its
 * glyph on clear glass; focused, the focus glass in its place and 6 % larger, its focus read only where it is drawn.
 * [modifier] takes its keys and focus properties.
 */
@Composable
fun TopButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    TopButtonFace(icon, { p.value }, modifier.semantics { contentDescription = label }.pressed(onClick, null) { focused = it; onFocused(it) })
}

/** [TopButtonFace] at a still focus [p] (the kit's shots). */
@Composable
internal fun TopButtonFace(icon: ImageVector, p: Float, modifier: Modifier = Modifier) = TopButtonFace(icon, { p }, modifier)

@Composable
internal fun TopButtonFace(icon: ImageVector, p: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier
        .size(Home.BAR_H.dp)
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .topGlass(GLASS_RADIUS.dp) { 1f - p() }
        .drawBehind { cinemaGlass(GLASS_RADIUS.dp.toPx(), p()) },
        contentAlignment = Alignment.Center) {
        BarGlyph(icon, 26.dp)
    }
}

/** A place of Nocte's on a dock tile (the All apps tile's way: its glyph on glass). */
@Composable
fun BoxScope.PlaceTileArt(icon: ImageVector) {
    Box(Modifier.matchParentSize().background(Color(0x1DFFFFFF)), contentAlignment = Alignment.Center) {
        Icon(icon, Cinema.text, 36.dp)
    }
}

/**
 * A tile of the services' shelf (HomeActivity.fillServices), here any shelf of tiles: its picture, else clear glass with
 * its name; the name over the picture's foot whether focused or not, as a tile says nothing else; with the focus a lighter
 * glass, the ring and 6 % larger. [art] fills the tile, under its scrim.
 */
@Composable
fun ServiceTile(name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {},
                art: (@Composable BoxScope.() -> Unit)? = null) {
    var focused by remember { mutableStateOf(false) }
    val p by cinemaFocus(focused)
    Box(modifier
        .pressed(onClick, null) { focused = it; onFocused(it) }
        .size((Cinema.TILE_W + 2 * Cinema.PAD).dp, (Cinema.TILE_H + 2 * Cinema.PAD).dp)
        .graphicsLayer { focusRise(p, Grow.CARD) }
        .drawWithContent { drawContent(); cinemaRing(28.dp.toPx(), p) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(Cinema.TILE_W.dp, Cinema.TILE_H.dp).clip(RoundedCornerShape(22.dp))
            .drawBehind {
                val r = 22.dp.toPx()
                drawRoundRect(lerp(Home.serviceFill, Home.serviceFillFocus, p), cornerRadius = CornerRadius(r))
                innerRing(Cinema.hairline, r, 2.dp.toPx())
            }) {
            if (art != null) {
                art()
                Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(76.dp)
                    .background(Brush.verticalGradient(listOf(Color(0x0006080E), Color(0xD906080E)))))
                Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
                    BasicText(name, style = inter(23, 800, Cinema.text).copy(shadow = Cinema.shadow), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    if (line != null) {
                        BasicText(line, style = inter(20, 500, Cinema.text.copy(alpha = .84f)).copy(shadow = Cinema.shadow),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                BasicText(name, Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
                    style = inter(24, 800, Cinema.text).copy(textAlign = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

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

/**
 * The fade between the artwork and Inicio, in the ground: the premium sketch's three. From the left, .88 at the edge, .62 at
 * 30 % of the width, .12 at 58 %, gone at 70 %; from the foot, whole, .92 at 24 % of the height, .35 at 46 %, gone at 62 %;
 * from the top, .55, gone at 18 %, for the bar. Laid one over another as CSS lays them, dithered, baked at half the
 * screen once a theme, stretched.
 */
fun homeShade(look: Look): ImageBitmap = HomeBaked.of("shade-${look.theme}") {
    val w = 960
    val h = 540
    val rgb = look.ground.toArgb() and 0x00FFFFFF
    val left = FloatArray(w) { x -> ramp(x / (w - 1f), SHADE_LEFT) }
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val fy = y / (h - 1f)
        val vertical = 1f - (1f - ramp(1f - fy, SHADE_FOOT)) * (1f - ramp(fy, SHADE_TOP))
        for (x in 0 until w) {
            val a = 1f - (1f - left[x]) * (1f - vertical)
            pixels[y * w + x] = (byteOf(a, x, y) shl 24) or rgb
        }
    }
    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, w, 0, 0, w, h) }
}

/** The premium sketch's shade's stops: where (a fraction from its side) and how dark. */
private val SHADE_LEFT = floatArrayOf(0f, .88f, .30f, .62f, .58f, .12f, .70f, 0f)
private val SHADE_FOOT = floatArrayOf(0f, 1f, .24f, .92f, .46f, .35f, .62f, 0f)
private val SHADE_TOP = floatArrayOf(0f, .55f, .18f, 0f)

/** A CSS gradient's value at [t] between its [stops] (where, value, where, value...), straight between them. */
private fun ramp(t: Float, stops: FloatArray): Float {
    if (t <= stops[0]) return stops[1]
    var i = 0
    while (i + 2 < stops.size) {
        val a = stops[i]
        val b = stops[i + 2]
        if (t <= b) return stops[i + 1] + (stops[i + 3] - stops[i + 1]) * ((t - a) / (b - a))
        i += 2
    }
    return stops[stops.size - 1]
}

/** [homeShade]'s picture with its left's fade [left] (at a fraction of the width); its top's touch and its foot's Inicio's. */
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
 * The shelves' scrim, over the artwork wherever rows lie over it (Inicio's open shelves, Directo, Mi lista, the grids,
 * Música, Juegos, the guide): the whole picture dimmed, from .48 at the top to .82 at the foot, so the spotlight's plot,
 * the chips and the rows read over any picture and the artwork stays a quiet ground. Vesper Home's (clear over the top
 * half, .58 at the foot) left the plot's end and the rows over a bright picture hard to read on the TV (the household,
 * 13 December 2026: «el arte detrás de los estantes y detrás de la sinopsis dificulta la lectura»; Directo «muy difícil
 * de leer»). One column, stretched across.
 */
fun shelvesScrim(): ImageBitmap = HomeBaked.of("shelves") { scrim(floatArrayOf(.48f, .52f, .58f, .68f, .76f, .82f)) }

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
 * [homeShade] with [shelvesScrim] laid over it, baked as one picture for the open shelves at rest: two full-screen layers
 * made one, which the TV's GPU blends a frame for every frame the shelves move (13 December 2026: the two cost Inicio's
 * walks most of their late frames). Composited as the screen lays the two, at the shade's size, both stretched alike.
 */
fun homeShadeOpen(look: Look): ImageBitmap = HomeBaked.of("shade-open-${look.theme}") {
    withScrim(homeShade(look).asAndroidBitmap(), shelvesScrim().asAndroidBitmap())
}

/**
 * A page's shade (a title's and a person's, the whole screen since 13 December 2026): Inicio's shade with its left deeper
 * and wider, nearly whole to 48 % of the width and gone by 98 %, so the page's words (lines of 1120 from the gutter) read
 * over a bright sky too, and the artwork's right stays lit; under it Vesper Home's own scrim ([pageScrim]). One picture,
 * as Inicio's.
 */
fun pageShade(look: Look): ImageBitmap = HomeBaked.of("shade-page-${look.theme}") {
    withScrim(shade(look) { fx -> .88f * (1f - ease(.48f, .98f, fx)) }, pageScrim())
}

/**
 * Over a page's top margin once the page has moved down (DetailsPageFrame): the theme's ground, nearly whole at the
 * screen's top and gone at the words' top, so what the page moved up fades out at the screen's edge rather than cut
 * there. One column, stretched across.
 */
fun pageTop(look: Look): ImageBitmap = HomeBaked.of("page-top-${look.theme}") {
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
 * Todas las apps' veil (AllAppsActivity's: 72 % to 87 % of a blue-black, darker towards the foot) over the frosted home, so
 * its cards read as glass over it; one column, stretched across.
 */
fun allAppsVeil(): ImageBitmap = HomeBaked.of("apps-veil") {
    val h = 540
    val alphas = floatArrayOf(0xB8 / 255f, 0xCC / 255f, 0xDF / 255f)
    val reds = intArrayOf(0x08, 0x09, 0x07)
    val greens = intArrayOf(0x0A, 0x0B, 0x09)
    val blues = intArrayOf(0x10, 0x12, 0x0F)
    val pixels = IntArray(h) { y ->
        val at = y / (h - 1f) * 2f
        val i = at.toInt().coerceAtMost(1)
        val f = at - i
        fun mix(values: IntArray) = (values[i] + (values[i + 1] - values[i]) * f).roundToInt()
        (byteOf(alphas[i] + (alphas[i + 1] - alphas[i]) * f, 0, y) shl 24) or (mix(reds) shl 16) or (mix(greens) shl 8) or mix(blues)
    }
    Bitmap.createBitmap(1, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, 1, 0, 0, 1, h) }
}

/**
 * The accent's glow over Todas las apps (AllAppsActivity's, bottom left to top right): 14 % of [accent] in the foot's left
 * corner, gone by the screen's middle. Baked small, stretched.
 */
fun allAppsGlow(accent: Color): ImageBitmap = HomeBaked.of("apps-glow-${accent.toArgb()}") {
    val w = 192
    val h = 108
    val rgb = accent.toArgb() and 0xFFFFFF
    val length = (w * w + h * h).toFloat()
    val pixels = IntArray(w * h) { index ->
        val x = index % w
        val y = index / w
        val t = (x * w + (h - 1 - y) * h) / length
        (byteOf(.14f * (1f - 2f * t).coerceAtLeast(0f), x, y) shl 24) or rgb
    }
    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, w, 0, 0, w, h) }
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
