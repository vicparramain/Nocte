package com.nocte.tv.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/*
 * The desktop's pieces (docs/brisa/escritorio.py, the household's sketches approved on 30 December 2026): the landscape over
 * the whole screen, a plate of «Sigue donde estabas», the dock, and what is one Down below it. The big clock is the
 * screen at rest's ([RestClock], [ClockCut.DESK]); the widgets are WidgetParts.kt's.
 */

/** Where the desktop's pieces stand, in board pixels. */
object DeskGrid {
    /** The clock's box, its figures' tops 50 under it (the board's 178). */
    const val CLOCK_TOP = 128
    /** The widgets, three columns at the clock's right, their right edge the status corner's (WidgetParts.kt's cells). */
    const val WIDGETS_LEFT = 852
    const val WIDGETS_TOP = 158
    /** Under the clock's line, the words of an Inicio that has nothing to go on with: as wide as the clock's column. */
    const val WORDS_TOP = 432
    const val WORDS_W = 684
    const val HEADING_TOP = 583
    const val PLATES_TOP = 632
    /** The dock's foot over the screen's, and the line's under it. */
    const val DOCK_FOOT = 70
    const val HINT_FOOT = 18
}

/**
 * The desktop's landscape, the size of the screen: one opaque picture, its shade worked into it (native/tools/landscapes.py),
 * and nothing drawn over it but the pieces. None yet: the ground under it shows. [next] comes in over it, [veil] of it, for the
 * moment one turns into the other (Landscape.kt).
 */
@Composable
fun DeskWall(picture: () -> ImageBitmap?, next: () -> ImageBitmap?, veil: () -> Float, modifier: Modifier = Modifier) =
    Spacer(modifier.fillMaxSize().drawBehind {
        val whole = IntSize(size.width.toInt(), size.height.toInt())
        picture()?.let { drawImage(it, dstSize = whole, filterQuality = FilterQuality.Low) }
        next()?.let { drawImage(it, dstSize = whole, alpha = veil(), filterQuality = FilterQuality.Low) }
    })

/**
 * A plate of «Sigue donde estabas»: Seguir viendo's ([ContinueCard]) in the desktop's size, saying first what it is: its
 * kind's [icon] and word ([kind]), its [name] in one line, and where it was left ([line], in
 * the longest way that fits). [art] fills its picture, a
 * landscape one or, for a record's cover, a square one ([square]), with how far along at its foot. Buscar's results that are
 * no title nor person are the same plate, a square one of [artW] (an app's icon, a setting's glyph: [PlateGlyph]); a mini app's,
 * two across, are [w] wide.
 */
@Composable
fun ResumePlate(icon: ImageVector, kind: String, name: String, line: LineWays?, onClick: () -> Unit, modifier: Modifier = Modifier,
                progress: Float = 0f, square: Boolean = false, onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {},
                artW: Int = if (square) ResumeGrid.COVER_W else ResumeGrid.STILL_W, w: Int = ResumeGrid.W, art: @Composable BoxScope.() -> Unit) {
    val p = rememberFocusGlide()
    Box(modifier.onTopWhileFocused(p).pressed(onClick, onLongClick) {
        p.focus(it)
        onFocused(it)
    }
        .size((w + 2 * Cinema.PAD).dp, (ResumeGrid.H + 2 * Cinema.PAD).dp)
        .graphicsLayer { focusRise(p.value, Grow.CARD) }
        .drawWithContent {
            drawContent()
            cinemaRing((CARD_RADIUS + Cinema.PAD).dp.toPx(), p.value)
        }, contentAlignment = Alignment.Center) {
        Row(Modifier.size(w.dp, ResumeGrid.H.dp).glass(CARD_RADIUS.dp).padding(start = Space.S12.dp, end = Space.S16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(artW.dp, ResumeGrid.ART_H.dp).picture(PLATE_ART_RADIUS.dp)) {
                art()
                Spacer(Modifier.matchParentSize().drawBehind { if (progress > 0f) cardBar(progress, side = PLATE_BAR_SIDE, foot = PLATE_BAR_FOOT) })
            }
            Column(Modifier.padding(start = PLATE_GAP.dp)) {
                Row(Modifier, Arrangement.spacedBy(Space.S8.dp), Alignment.CenterVertically) {
                    Icon(icon, { Brisa.look.meta }, PLATE_ICON.dp)
                    BasicText(kind, style = Type.plateKind, maxLines = 1)
                }
                BasicText(name, Modifier.padding(top = 2.dp), style = Type.cardName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (line != null) WordLine(line, Type.plateLine) { lerp(Brisa.look.meta, Brisa.look.body, p.value) }
            }
        }
    }
}

/** A plate's size, its pictures' (a still's, a cover's), and two plates' gap, frame to frame. */
object ResumeGrid {
    const val W = 399
    const val H = 120
    const val ART_H = 96
    const val STILL_W = 172
    const val COVER_W = 104
    const val GAP = 22
    /** Buscar's squares: a cover, an app's icon, a setting's glyph (the board buscar-todo). */
    const val SQUARE_W = 96
}

/** A plate's square where there is no picture: what stands for it (an app's icon or its initial, [app] opening out of it) on the quiet ground of a track. */
@Composable
fun BoxScope.PlateSquare(app: String? = null, content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.matchParentSize().opensFrom(app, PLATE_ART_RADIUS.dp).drawBehind { drawRect(Brisa.look.track) }, contentAlignment = Alignment.Center,
        content = content)

/** A setting's glyph in the accent, in its plate's square. */
@Composable
fun BoxScope.PlateGlyph(icon: ImageVector) = PlateSquare { Icon(icon, { Brisa.accent }, PLATE_GLYPH.dp) }

private const val PLATE_GLYPH = 44

internal const val PLATE_ART_RADIUS = 10
private const val PLATE_GAP = 18
private const val PLATE_ICON = 18
private const val PLATE_BAR_SIDE = 10
private const val PLATE_BAR_FOOT = 9

/**
 * The dock's panel ([DockCell]s and [DockGap]s in it): the panel's surface in its third depth, as wide as what it holds. [scale],
 * how large all of it is drawn, so it never fills the screen's width ([dockScale]).
 */
@Composable
fun DeskDock(modifier: Modifier = Modifier, scale: Float = 1f, content: @Composable RowScope.() -> Unit) =
    CompositionLocalProvider(LocalDockScale provides scale) {
        Row(modifier.drawBehind { surface(Brisa.look.panel, (DOCK_RADIUS * scale).dp.toPx(), Lift.E3) }
            .padding(horizontal = (Space.S20 * scale).dp, vertical = (DOCK_IN * scale).dp),
            Arrangement.spacedBy((DOCK_GAP * scale).dp), Alignment.CenterVertically, content)
    }

/**
 * How large a dock of [cells] with [gaps] between its groups is drawn: whole until it would be wider than [DOCK_MOST_W], then all of
 * it smaller at once, its cells, their icons and corners, what parts them and the panel round them; its names stay as they are.
 */
fun dockScale(cells: Int, gaps: Int): Float {
    val pieces = cells + gaps
    val whole = 2 * Space.S20 + cells * DOCK_CELL + gaps * (2 * DOCK_LINE_SIDE + DOCK_LINE_W) + (pieces - 1).coerceAtLeast(0) * DOCK_GAP
    return minOf(1f, DOCK_MOST_W / whole.toFloat())
}

/** How large the dock round this is drawn. */
private val LocalDockScale = staticCompositionLocalOf { 1f }

/**
 * A place of the dock: a square with its [icon]; focused, it lifts as a card, its icon in the accent, and says its [name]
 * over it. An app's icon fills it ([art]), and [app] opens out of it. [lifted]: it is being carried along
 * the dock (Mover, [carried]).
 */
@Composable
fun DockCell(name: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
             onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {},
             lifted: Boolean = false, app: String? = null, art: (@Composable BoxScope.() -> Unit)? = null) {
    val p = rememberFocusGlide()
    val scale = LocalDockScale.current
    val radius = (DOCK_CELL_RADIUS * scale).dp
    Box(modifier.semantics { contentDescription = name }.carried(lifted, glides = true).onTopWhileFocused(p).pressed(onClick, onLongClick) {
        p.focus(it)
        onFocused(it)
    }.size((DOCK_CELL * scale).dp)) {
        DockName(name) { p.value }
        Box(Modifier.matchParentSize()
            .graphicsLayer { focusRise(p.value, Grow.CARD, side = CARD_ZOOM * DOCK_CELL * scale / 2) }
            .opensFrom(app, radius)
            .drawWithContent {
                val r = radius.toPx()
                surface(lerp(Brisa.look.surface, Brisa.look.raised, p.value), r, Lift.E1)
                focusGlow(FocusLight.color, p.value, radius = r)
                drawContent()
                if (art != null) cardRim(r)
                focusEdge(p.value, r, gap = CARD_RING_GAP.dp.toPx())
            }, contentAlignment = Alignment.Center) {
            if (art != null) Box(Modifier.matchParentSize().corners(radius), contentAlignment = Alignment.Center, content = art)
            else if (icon != null) Icon(icon, { capsuleInk(p.value) }, (DOCK_ICON * scale).dp)
        }
    }
}

/** A cell [by] cells on from where the dock's row has it: carried along it, or making room. */
@Composable
fun Modifier.cellsOn(by: Int): Modifier = if (by == 0) this else offset(x = (by * (DOCK_CELL + DOCK_GAP) * LocalDockScale.current).dp)

/** An app without an icon of its own: its initial, as large as a place's icon. */
@Composable
fun DockLetter(name: String) {
    val scale = LocalDockScale.current
    BasicText(name.take(1).uppercase(), style = if (scale == 1f) Type.dockLetter else Type.dockLetter.let { it.copy(fontSize = it.fontSize * scale) }, maxLines = 1)
}

/** The focused place's name over it, coming and going with its focus ([p]); as wide as it needs, centred. */
@Composable
private fun DockName(name: String, p: () -> Float) {
    Box(Modifier
        .layout { measurable, constraints ->
            val placed = measurable.measure(Constraints())
            layout(constraints.maxWidth, 0) { placed.place((constraints.maxWidth - placed.width) / 2, -DOCK_NAME_OVER.dp.roundToPx()) }
        }
        .graphicsLayer {
            alpha = p()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        .height(DOCK_NAME_H.dp)
        .drawBehind { surface(Brisa.look.surface, Space.S12.dp.toPx(), Lift.E1) }
        .padding(horizontal = DOCK_NAME_IN.dp), contentAlignment = Alignment.Center) {
        BasicText(name, style = Type.dockName, maxLines = 1, softWrap = false)
    }
}

/** What parts the dock's groups: a short line. */
@Composable
fun DockGap() {
    val scale = LocalDockScale.current
    Spacer(Modifier.padding(horizontal = (DOCK_LINE_SIDE * scale).dp).size((DOCK_LINE_W * scale).dp, (DOCK_LINE_H * scale).dp).drawBehind {
        drawRoundRect(Brisa.look.track, cornerRadius = CornerRadius(size.width / 2))
    })
}

/** A place of the dock, a square, as large as it gets ([dockScale]); and the widest the dock is. */
const val DOCK_CELL = 86
const val DOCK_MOST_W = 1480
internal const val DOCK_CELL_RADIUS = 20
private const val DOCK_ICON = 40
internal const val DOCK_RADIUS = 32
private const val DOCK_IN = 17
private const val DOCK_GAP = 14
private const val DOCK_LINE_H = 52
private const val DOCK_LINE_W = 2
private const val DOCK_LINE_SIDE = 5
private const val DOCK_NAME_H = 46
private const val DOCK_NAME_IN = 18
private const val DOCK_NAME_OVER = 72

/** What one Down brings, said at the screen's foot with its arrow; or, without it ([arrow]), the keys of what is on hand. */
@Composable
fun DownHint(words: String, modifier: Modifier = Modifier, arrow: Boolean = true) =
    Row(modifier, Arrangement.spacedBy(HINT_GAP.dp), Alignment.CenterVertically) {
        BasicText(words, style = Type.downHint, maxLines = 1)
        if (arrow) Icon(Icons.chevronDown, { Brisa.look.body }, HINT_ICON.dp)
    }

private const val HINT_GAP = 10
private const val HINT_ICON = 20

/** The desktop's parts, each a picture of its own ([keptAs]) as they leave ([DeskPass]). */
enum class DeskPiece(internal val room: Int = PIECE_ROOM) {
    PLATES, WIDGETS, CLOCK, DOCK(DOCK_ROOM), HINT(HINT_ROOM)
}

/** Round a piece's picture, what its shadow and its focus's light reach; the dock's floats higher and says its places' names over it. */
private const val PIECE_ROOM = 96
private const val DOCK_ROOM = 132
private const val HINT_ROOM = 8

/**
 * The desktop and its rows, one place and one short move of whoever looks at it (the household, 31 December 2026: «un mejor efecto
 * discreto y elegante de pasar del dock a tu contenido»): the way every page comes ([Arrival]). As the rows come ([gone] from 0 to 1) all
 * the desktop's pieces go together a touch away from the room ([Motion.NEAR]) as they fade, none on a way of its own; its landscape,
 * which never moves, dissolves evenly; and the rows, their words and the spotlight's picture come from as much nearer and land, one
 * picture, as the last of the desktop's go: the screen is never empty between them. Back is the same move the other way. Menos
 * animaciones keeps the fades alone. Everything is read where it is drawn: no frame of it composes.
 */
object DeskPass {
    /** Where in the move the desktop's pieces have gone. */
    private const val TURN = .7f
    /** Where the rows start to come. */
    private const val COMES = .15f

    /** How much of a piece is left. */
    private fun piece(gone: Float) = 1f - (gone / TURN).coerceIn(0f, 1f)

    /** How much of the rows has come. */
    private fun row(gone: Float) = ((gone - COMES) / (1f - COMES)).coerceIn(0f, 1f)

    /** How near the room the rows still are: 1 in their place. */
    private fun near(gone: Float) = 1f + Motion.zoom(Motion.NEAR) * (1f - gone)

    /** All the desktop's pieces, going away from the room as one. */
    fun Modifier.recedes(gone: () -> Float): Modifier = graphicsLayer {
        val size = 1f - Motion.zoom(Motion.NEAR) * gone()
        scaleX = size
        scaleY = size
    }

    /** A piece of the desktop, as a picture that fades ([keptAs]). */
    fun Modifier.leaves(gone: () -> Float, part: DeskPiece): Modifier = keptAs(part.room.dp) { alpha = piece(gone()) }

    /** The landscape. */
    fun Modifier.dissolves(gone: () -> Float): Modifier = graphicsLayer {
        compositingStrategy = pageFade
        alpha = 1f - gone()
    }

    /** The spotlight's picture, under the landscape until it lets it show, landing with the rows. */
    fun Modifier.waits(gone: () -> Float): Modifier = this
        .drawWithContent { if (gone() > 0f) drawContent() }
        .graphicsLayer {
            scaleX = near(gone())
            scaleY = scaleX
        }

    /** The rows, or the spotlight's words. */
    fun Modifier.rises(gone: () -> Float): Modifier = this
        .drawWithContent { if (row(gone()) > 0f) drawContent() }
        .graphicsLayer {
            // One picture while it comes, drawn once: at rest, none
            compositingStrategy = if (gone() < 1f) CompositingStrategy.Offscreen else pageFade
            alpha = row(gone())
            scaleX = near(gone())
            scaleY = scaleX
        }
}

/** Between the desktop (0) and its rows (1), as [open] says, read where it is drawn ([DeskPass]). */
@Composable
fun rememberDeskPass(open: Boolean): () -> Float {
    val gone = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) {
        val end = if (open) 1f else 0f
        if (gone.value != end) Moves.quietly { Moves.steady(gone, end, Motion.SCENE_MS, Motion.Glide) }
    }
    return remember { { gone.value } }
}
