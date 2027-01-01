package com.nocte.tv.ui.look

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * Nocte's Ajustes (the household's sketches, 28 December 2026, the board «ajustes»): a page over the artwork, not a
 * sheet. At its left a glass panel of the sections in their groups ([RailRow]), the one on show in its quiet chosen frame;
 * at its right the section's name and its line ([PaneHeader]), then its options as glass rows ([SettingRow]: a name, a
 * value and a chevron), their choices in the row itself ([ChoiceLine]); at its foot what the focused row is for and the
 * keys it takes ([KeysFoot]). The focus is the kit's frame of light, the theme's light nowhere else. Board pixels: a dp is
 * a pixel of the 1920x1080 board.
 */
object SettingsSheet {
    /**
     * Ajustes, one sheet (stage 1's board «ajustes»): 1664x952 at 128, 64, its corners [SHEET_RADIUS], on the panel's
     * surface lifted [Lift.E3]; its left [RAIL] a column of the sections, a hairline at its right; the section at [PANE_LEFT].
     */
    const val SHEET_X = 128
    const val SHEET_Y = 64
    const val SHEET_W = 1664
    const val SHEET_H = 952
    const val SHEET_RADIUS = 28
    /** The sections' column, 520 wide; its words from 28 in and 30 down, 464 wide. */
    const val RAIL = 520
    const val RAIL_X = SHEET_X + 28
    const val RAIL_Y = SHEET_Y + 30
    const val RAIL_W = 464
    const val RAIL_PAD_X = 0
    /** The section: its words 576 into the sheet, 44 down, 1040 wide. */
    const val PANE_LEFT = SHEET_X + 576
    const val PANE_TOP = SHEET_Y + 44
    const val PANE = 1040
    /** The pane's foot (the focused row's help and keys), and what it keeps clear under it. */
    const val HELP = 64
    const val FOOT = 1080 - SHEET_Y - SHEET_H + 22
    /** Room round the pane's list for a focused piece's growth and its frame's light; the rows keep to the pane's width. */
    const val LIST_X = 24
    const val LIST_TOP = 22
    const val LIST_BOTTOM = 56
    /** The gap between rows, and a grid's: the kit's, twice a piece's growth and the room between ([Gaps.PIECES]). */
    const val ROW_GAP = Gaps.PIECES
    /** A row's value at its right is cut short beyond this (its free text: an account's name, a city). */
    const val VALUE_MAX = 560

}

/** Ajustes' one sheet, drawn in its box: the panel's surface lifted [Lift.E3], a hairline at its sections' right ([sections]: a page
 * of it with none, Aspecto de los subtítulos, has no line). */
fun DrawScope.settingsSheet(sections: Boolean = true) {
    surface(Brisa.look.panel, SettingsSheet.SHEET_RADIUS.dp.toPx(), Lift.E3)
    if (sections) drawRect(Brisa.look.edge, Offset(SettingsSheet.RAIL.dp.toPx() - 1.dp.toPx(), 0f), Size(1.dp.toPx(), size.height))
}

/** A row's height, and a section's in the rail. */
const val ROW_H = 76
private const val RAIL_ROW_H = 64
private const val RAIL_ROW_RADIUS = 12

/**
 * The bar at the pane's foot: what the focused section or row is for, the keys it takes, and a confirmation shown a
 * moment in place of the help. Rows tell it with [helps]; [say] confirms.
 */
@Stable
class SettingsBar {
    var help by mutableStateOf<String?>(null)
        private set
    var hint by mutableStateOf("")
        private set
    /** The section's own help: a row with none of its own shows it. */
    var sectionHelp by mutableStateOf<String?>(null)
        private set
    /** The confirmation on show. */
    var said by mutableStateOf<Said?>(null)
        internal set
    private var serial by mutableIntStateOf(0)

    /** The focused piece's help and keys. */
    fun point(help: String?, hint: String) {
        this.help = help
        this.hint = hint
    }

    /** A section's row focused in the rail: its help, kept for its rows that have none of their own. */
    fun section(help: String?, hint: String) {
        sectionHelp = help
        point(help, hint)
    }

    /** A confirmation in the bar, 2.5 s; what could not be done ([failed]), 4 s and without its tick. */
    fun say(text: String, failed: Boolean = false) {
        said = Said(text, failed, ++serial)
    }

    class Said(val text: String, val failed: Boolean, val serial: Int)
}

val LocalSettingsBar = staticCompositionLocalOf { SettingsBar() }

/** A piece of a settings pane tells the bar its [help] and [hint] while it has the focus, and as they change under it. */
fun Modifier.helps(help: String?, hint: String): Modifier = composed {
    val bar = LocalSettingsBar.current
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused, help, hint) { if (focused) bar.point(help, hint) }
    onFocusChanged {
        focused = it.isFocused
        if (it.isFocused) bar.point(help, hint)
    }
}

/** OK on a piece of the page; [onFocus] hears the focus come and go (as the kit's own pieces take it); it bumps at an edge. */
@Composable
private fun Modifier.pressed(onClick: () -> Unit, onFocus: (Boolean) -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return bumps().onFocusChanged { onFocus(it.isFocused) }.clickable(source, null, onClick = onClick)
}

/** The sections' panel's head: the page's name, a page's title ([Type.placeTitle]), over the first group. */
@Composable
fun RailBrand(title: String, modifier: Modifier = Modifier) {
    BasicText(title, modifier.padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 4.dp), style = Type.sheetName,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** A group's name over its sections: the kit's eyebrow in the third tone, in capitals (the board: 26 over it, 8 under). */
@Suppress("UNUSED_PARAMETER")
@Composable
fun RailEyebrow(text: String, own: Boolean, first: Boolean, modifier: Modifier = Modifier) {
    BasicText(text.uppercase(), modifier.padding(start = 24.dp, top = 26.dp, bottom = 8.dp), style = Type.eyebrow, maxLines = 1,
        overflow = TextOverflow.Ellipsis)
}

/**
 * A section in the rail: its icon and name, and a count or value at its right. The section on show keeps its fine frame wherever
 * the focus is ([entry]); focused, lit from within, and no growth: the rows stand close, as the menu's do.
 */
@Composable
fun RailRow(label: String, icon: ImageVector, badge: String?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
            onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    RailRowFace(label, icon, badge, selected, { p.value }, modifier.pressed(onClick) { p.focus(it); onFocused(it) })
}

/** A category's face in Ajustes' rail, its focus [p] read only where it is drawn: a walk down the rail composes no row. */
@Composable
internal fun RailRowFace(label: String, icon: ImageVector, badge: String?, selected: Boolean, p: () -> Float,
                         modifier: Modifier = Modifier) {
    val look = Brisa.look
    val ink = { if (p() > .5f) Brisa.accent else look.body }
    Row(modifier
        .fillMaxWidth()
        .height(RAIL_ROW_H.dp)
        .drawBehind {
            val focus = p()
            val r = RAIL_ROW_RADIUS.dp.toPx()
            if (selected) entry(r, focus) else cinemaSurface(r, focus)
        }
        .padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, ink, 28.dp)
        BasicText(label, Modifier.weight(1f).padding(start = 20.dp), style = if (selected) Type.sheetRowHere else Type.sheetRow,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!badge.isNullOrEmpty()) {
            BasicText(badge, Modifier.padding(start = 12.dp).widthIn(max = 170.dp), style = Type.note, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The rail's foot: a dot, white when [on], and where Nocte stands. */
@Composable
fun RailStatus(text: String, on: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(8.dp).drawBehind { drawCircle(if (on) Ink.full else Ink.track) })
        BasicText(text, Modifier.padding(start = 12.dp), style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The pane's header: the section's name and, under it, a line of what it holds. Back closes; there is no ✕ to reach. */
@Composable
fun PaneHeader(title: String, sub: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        BasicText(title, style = Type.sheetTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!sub.isNullOrEmpty()) {
            BasicText(sub, Modifier.padding(top = 8.dp), style = Type.sheetNote, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The room a focused piece's halo takes past the pane's sides. */
private const val HALO_ROOM = 56

/**
 * The pane's list: what a section holds, in a column that scrolls under the focus, the focused row kept clear of its
 * ends; its padding keeps a focused piece's growth and its frame's light inside it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PaneList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides
        rememberListPivot(SettingsSheet.LIST_TOP.dp, SettingsSheet.LIST_BOTTOM.dp, scroll = scroll)) {
        Column(modifier
            .fillMaxSize()
            // Its fade's layer reaches past the pane, so a focused piece's halo is never cut at its sides
            .reachPast(HALO_ROOM.dp, 0.dp)
            .fadingEdges(scroll)
            .verticalScroll(scroll)
            .padding(start = (SettingsSheet.LIST_X + HALO_ROOM).dp, top = SettingsSheet.LIST_TOP.dp, end = (SettingsSheet.LIST_X + HALO_ROOM).dp,
                bottom = SettingsSheet.LIST_BOTTOM.dp),
            verticalArrangement = Arrangement.spacedBy(SettingsSheet.ROW_GAP.dp), content = content)
    }
}

/**
 * A heading in the pane (the sketches' «Tema», «Opciones»): its name, sentence case, and a value at its right; 34 over it
 * from the rows above (the rows' gap making 50), a little under it. [first] the pane's first, with no room over it. [grid]
 * is no longer told apart.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun PaneSection(title: String, value: String? = null, first: Boolean = false, grid: Boolean = false, modifier: Modifier = Modifier) {
    SectionHeading(title, value, modifier.padding(start = 4.dp, end = 4.dp, top = if (first) 0.dp else 34.dp, bottom = 6.dp))
}

/** A row's value that OK does not change: quiet, lit with the row, cut short when long. */
@Composable
fun RowValue(text: String, p: () -> Float, modifier: Modifier = Modifier) {
    BasicText(text, modifier.padding(start = 28.dp).widthIn(max = SettingsSheet.VALUE_MAX.dp), style = VALUE_WORDS,
        color = { lerp(Ink.mid, Ink.full, p()) }, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** A row's value's words (the sketches' quiet 24 px). */
internal val VALUE_WORDS get() = Type.rowNote

/** The chevron at a row's right: it opens another page, or steps its value on. */
@Composable
fun RowChevron(p: () -> Float, modifier: Modifier = Modifier) {
    Icon(Icons.chevron, { lerp(Ink.low, Ink.full, p()) }, 26.dp, modifier.padding(start = 10.dp))
}

/** A square button beside a row, a row's own height (Inicio's Mover), set into the sheet as the row is; focused, the row's light. */
@Composable
fun RowButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    val glide = rememberFocusGlide()
    val p by glide
    Box(modifier
        .semantics { contentDescription = label }
        .pressed(onClick) { glide.focus(it); onFocused(it) }
        .graphicsLayer { focusRise(p, Grow.PIECE) }
        .size(ROW_H.dp)
        .drawBehind {
            val r = INSET_RADIUS.dp.toPx()
            insetFinish(r)
            cinemaSurface(r, p)
        }, contentAlignment = Alignment.Center) {
        Icon(icon, { lerp(Ink.mid, Ink.full, p) }, 26.dp)
    }
}

/** A card in a pane (Almacenamiento, Copia en el móvil, Acerca de): set into the sheet ([insetCard]), its content inside. */
@Composable
fun SettingCard(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier
        .insetCard()
        .padding(horizontal = 28.dp, vertical = 24.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

/** A card's text: its title, and its lines under it. */
@Composable
fun CardText(title: String, lines: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        BasicText(title, style = ROW_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!lines.isNullOrEmpty()) {
            BasicText(lines, Modifier.padding(top = 6.dp), style = Type.note)
        }
    }
}

/**
 * A row whose choices sit in it (Reposo's times, the subtitles' look): its name at the left ([value] after it, what it
 * is now where that is none of its choices), then its choices as words ([ChoiceWord]) at its right, on the one glass.
 * Its choices take the focus, one at a time; the focus coming in from a row above or below lands on [entry], the kept
 * one's, wherever the key came from, so the rows round it need no link to it.
 */
@Composable
fun ChoiceLine(label: String, modifier: Modifier = Modifier, value: String? = null, entry: FocusRequester? = null,
               choices: @Composable RowScope.() -> Unit) {
    Row(modifier
        .insetCard()
        .height(ROW_H.dp)
        .padding(start = 28.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(label, Modifier.weight(1f, fill = false), style = ROW_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // What it is now where that is none of its choices (the TV's own time)
            if (!value.isNullOrEmpty()) BasicText(value, Modifier.padding(start = 16.dp), style = VALUE_WORDS, maxLines = 1,
                color = { Ink.mid })
        }
        Row(Modifier.then(if (entry == null) Modifier else Modifier
                .focusProperties { onEnter = { runCatching { entry.requestFocus() } } }
                .focusGroup()),
            horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp), verticalAlignment = Alignment.CenterVertically,
            content = choices)
    }
}

/** A row's name: a section's words in the rail ([Type.railWord]), so the panel and the pane read alike. */
internal val ROW_WORDS get() = Type.listWord

/**
 * One of a [ChoiceLine]'s choices: the kit's [SelectChip] bare on the row's surface, the one [kept] in its quiet chosen
 * frame and the accent's tick ([chosenFrame]); focused, the accent's ring, a piece's growth.
 */
@Composable
fun ChoiceWord(label: String, kept: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) =
    SelectChip(label, kept, onClick, modifier, bare = true, onFocused = onFocused)

/**
 * A page's foot, the wizard's and Ajustes' alike (boards 14, 26 and «ajustes»): its [keys] at the left, each a cap
 * ([KeyCaps]), and at the right what the focused piece is for ([SettingsBar.help]: a variant, an accent, a section; a row says
 * it under its own name), or the page's own line ([standing]) where it has nothing to say; a confirmation
 * ([SettingsBar.say]) stands there a moment with the accent's tick (none on what failed). The words fade from one to the next.
 */
@Composable
fun KeysFoot(keys: String, modifier: Modifier = Modifier, standing: String? = null) {
    val bar = LocalSettingsBar.current
    val said = bar.said
    LaunchedEffect(said) {
        if (said == null) return@LaunchedEffect
        delay(if (said.failed) SAID_FAILED_MS else SAID_MS)
        if (bar.said === said) bar.said = null
    }
    val words = said?.text ?: (bar.help ?: standing).orEmpty()
    val style = Type.note.copy(textAlign = TextAlign.End)
    Row(modifier.fillMaxWidth().height(SettingsSheet.HELP.dp), verticalAlignment = Alignment.CenterVertically) {
        KeyCaps(keys)
        Crossfade(words to said, Modifier.weight(1f).padding(start = Space.S48.dp), Motion.fade(), label = "foot") { (text, told) ->
            Row(Modifier.fillMaxSize(), Arrangement.End, Alignment.CenterVertically) {
                if (told != null && !told.failed) Icon(Icons.tick, { Brisa.accent }, 24.dp, Modifier.padding(end = Space.S12.dp))
                BasicText(text, style = style, color = { if (told != null) Brisa.look.text else Brisa.look.meta }, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** How long a confirmation stands in the foot, and what could not be done. */
private const val SAID_MS = 2_500L
private const val SAID_FAILED_MS = 4_000L
