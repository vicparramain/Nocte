package com.nocte.tv.ui.look

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
 * keys it takes ([HelpBar]). The focus is the kit's frame of light, the theme's light nowhere else. Board pixels: a dp is
 * a pixel of the 1920x1080 board.
 */
object SettingsSheet {
    /** A page's one panel, where a page has one (the wizard, Aspecto de los subtítulos): inside the page's margins. */
    const val LEFT = 72
    const val TOP = 72
    const val WIDTH = 1920 - 2 * LEFT
    const val HEIGHT = 1080 - 2 * TOP
    const val RADIUS = PANEL_RADIUS
    /**
     * The sections' panel at the page's margins, 520 wide; inside it, its name where every page's title is
     * ([PageGrid.TOP]), level with the section's at its right, and 22 at its sides.
     */
    const val RAIL = 520
    const val RAIL_PAD_TOP = PageGrid.TOP - TOP
    const val RAIL_PAD_X = 22
    /** The pane: its words from 656 to 72 short of the screen's right edge, from where every page's title is down. */
    const val PANE_LEFT = 656
    const val PANE_TOP = PageGrid.TOP
    const val PANE = 1920 - PANE_LEFT - 72
    /** The pane's foot (the focused row's help and keys), and what it keeps clear under it. */
    const val HELP = 72
    const val FOOT = 30
    /** Room round the pane's list for a focused piece's growth and its frame's light; the rows keep to the pane's width. */
    const val LIST_X = 24
    const val LIST_TOP = 40
    const val LIST_BOTTOM = 56
    const val LIST_W = PANE
    /** The gap between rows, and a grid's: the kit's, twice a piece's growth and the room between ([Gaps.PIECES]). */
    const val ROW_GAP = Gaps.PIECES
    const val GRID_GAP = Gaps.PIECES
    /** A row's value at its right is cut short beyond this (its free text: an account's name, a city). */
    const val VALUE_MAX = 560

    /** The wizard's rail's darker ground, and the lines: across a panel, between two, under a header. */
    val railTint = Color(0x3306080C)
    val railLine = Ink.edge
    val divider = Ink.rule
    val headerLine = Ink.edge
    /** A bar's ground over video, and a confirmation's. */
    val helpGround = Color(0x28000000)
    val sayGround = Color(0xE614141A)
    val sayRim = Color(0x24FFFFFF)
}

/** A row's height, and a section's in the rail. */
const val ROW_H = 76
private const val RAIL_ROW_H = 56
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
    /** The confirmation on show, and the last one, kept while it fades. */
    var said by mutableStateOf<Said?>(null)
        internal set
    var lastSaid by mutableStateOf("")
        private set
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

    /** A confirmation in the bar, 2.5 s ([long]: 4 s). */
    fun say(text: String, long: Boolean = false) {
        lastSaid = text
        said = Said(text, long, ++serial)
    }

    class Said(val text: String, val long: Boolean, val serial: Int)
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

/** The wizard's rail's ground: a darker glass, rounded on its panel's side. */
fun Modifier.railGround(): Modifier = drawBehind {
    val r = SettingsSheet.RADIUS.dp.toPx()
    val path = Path().apply {
        addRoundRect(RoundRect(0f, 0f, size.width, size.height, topLeftCornerRadius = CornerRadius(r),
            bottomLeftCornerRadius = CornerRadius(r)))
    }
    drawPath(path, SettingsSheet.railTint)
}

/** A thin line across a panel. */
@Composable
fun SheetLine(color: Color, modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxWidth().height(1.dp).drawBehind { drawRect(color) })
}

/** The sections' panel's head: the page's name, a page's title ([Type.placeTitle]), over the first group. */
@Composable
fun RailBrand(title: String, modifier: Modifier = Modifier) {
    BasicText(title, modifier.padding(start = 18.dp, end = 18.dp, bottom = 22.dp), style = Type.placeTitle, maxLines = 1,
        overflow = TextOverflow.Ellipsis)
}

/** A group's name over its sections: the kit's quiet label ([Caps]), sentence case. [own] is no longer marked. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun RailEyebrow(text: String, own: Boolean, first: Boolean, modifier: Modifier = Modifier) {
    Caps(text, 20, EYEBROW_INK, modifier.padding(start = 18.dp, top = if (first) 0.dp else 22.dp, bottom = 8.dp))
}

/**
 * A section in the rail: its icon and name, and a count or value at its right. The section on show keeps its quiet chosen
 * frame wherever the focus is ([chosenFrame], never the light); focused, the frame of light, and no growth: the rows stand
 * close, as the menu's do.
 */
@Composable
fun RailRow(label: String, icon: ImageVector, badge: String?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
            onFocused: (Boolean) -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    RailRowFace(label, icon, badge, selected, { p.value }, modifier.pressed(onClick) { focused = it; onFocused(it) })
}

/** A category's face in Ajustes' rail, its focus [p] read only where it is drawn: a walk down the rail composes no row. */
@Composable
internal fun RailRowFace(label: String, icon: ImageVector, badge: String?, selected: Boolean, p: () -> Float,
                         modifier: Modifier = Modifier) {
    val ink = { lerp(Ink.high, Ink.full, if (selected) 1f else p()) }
    Row(modifier
        .fillMaxWidth()
        .height(RAIL_ROW_H.dp)
        .drawBehind {
            val focus = p()
            val r = RAIL_ROW_RADIUS.dp.toPx()
            if (selected) chosenFrame(r, 1f - focus)
            cinemaSurface(r, focus)
        }
        .padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, ink, 28.dp)
        BasicText(label, Modifier.weight(1f).padding(start = 18.dp), style = Type.railWord, color = { ink() }, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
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
        Spacer(Modifier.size(8.dp).drawBehind { drawCircle(if (on) Ink.full else Look.Dark.track) })
        BasicText(text, Modifier.padding(start = 12.dp), style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The pane's header: the section's name and, under it, a line of what it holds. Back closes; there is no ✕ to reach. */
@Composable
fun PaneHeader(title: String, sub: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        BasicText(title, style = Type.placeTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!sub.isNullOrEmpty()) {
            BasicText(sub, Modifier.padding(top = 8.dp), style = Type.pageLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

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
            .verticalScroll(scroll)
            .padding(start = SettingsSheet.LIST_X.dp, top = SettingsSheet.LIST_TOP.dp, end = SettingsSheet.LIST_X.dp,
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
fun RowValue(text: String, p: Float, modifier: Modifier = Modifier) {
    BasicText(text, modifier.padding(start = 28.dp).widthIn(max = SettingsSheet.VALUE_MAX.dp), style = VALUE_WORDS,
        color = { lerp(Ink.mid, Ink.full, p) }, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** A row's value's words (the sketches' quiet 24 px). */
internal val VALUE_WORDS = Type.rowNote

/** The chevron at a row's right: it opens another page, or steps its value on. */
@Composable
fun RowChevron(p: Float, modifier: Modifier = Modifier) {
    Icon(Icons.chevron, lerp(Ink.low, Ink.full, p), 26.dp, modifier.padding(start = 10.dp))
}

/** A row's glass at rest: the page's tint and its grain, a rounded rectangle of [radius]. */
fun DrawScope.rowGlass(look: Look, radius: Float) {
    drawRoundRect(look.glassTint, cornerRadius = CornerRadius(radius))
    grain(radius)
}

/** A square button beside a row, a row's own height (Inicio's Mover): a row's glass; focused, the frame of light. */
@Composable
fun RowButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    val look = LocalLook.current
    var focused by remember { mutableStateOf(false) }
    val p by cinemaFocus(focused)
    Box(modifier
        .semantics { contentDescription = label }
        .pressed(onClick) { focused = it; onFocused(it) }
        .graphicsLayer { focusRise(p, Grow.PIECE) }
        .size(ROW_H.dp)
        .drawBehind {
            val r = GLASS_RADIUS.dp.toPx()
            rowGlass(look, r)
            cinemaSurface(r, p)
        }, contentAlignment = Alignment.Center) {
        Icon(icon, { lerp(Ink.mid, Ink.full, p) }, 26.dp)
    }
}

/** A card in a pane (Almacenamiento, Copia en el móvil, Acerca de): a row's glass, its content inside. */
@Composable
fun SettingCard(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val look = LocalLook.current
    Row(modifier
        .fillMaxWidth()
        .drawBehind { rowGlass(look, GLASS_RADIUS.dp.toPx()) }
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
 * is now where that is none of its choices), then its choices as words ([ChoiceWord]) at its right, on a row's glass.
 * Its choices take the focus, one at a time; the focus coming in from a row above or below lands on [entry], the kept
 * one's, wherever the key came from, so the rows round it need no link to it.
 */
@Composable
fun ChoiceLine(label: String, modifier: Modifier = Modifier, value: String? = null, entry: FocusRequester? = null,
               choices: @Composable RowScope.() -> Unit) {
    val look = LocalLook.current
    Row(modifier
        .fillMaxWidth()
        .height(ROW_H.dp)
        .drawBehind { rowGlass(look, GLASS_RADIUS.dp.toPx()) }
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
internal val ROW_WORDS = Type.railWord

/**
 * One of a [ChoiceLine]'s choices: the kit's [SelectChip] bare on the row's glass, the one [kept] in its quiet chosen
 * frame ([chosenFrame]), as the rail marks the place you are in; focused, the frame of light, a piece's growth.
 */
@Composable
fun ChoiceWord(label: String, kept: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) =
    SelectChip(label, kept, onClick, modifier, bare = true, onFocused = onFocused)

/** [ChoiceWord] at a still focus [p] (the kit's board). */
@Composable
internal fun ChoiceWordFace(label: String, kept: Boolean, p: Float, modifier: Modifier = Modifier) =
    SelectChipFace(label, kept, p, modifier, bare = true)

/**
 * The page's foot: what the focused piece is for, two lines at most, at its left; the keys it takes at its right, quiet;
 * a confirmation ([SettingsBar.say]) on a little glass a moment in the help's place. [whole] is kept for its callers.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun HelpBar(modifier: Modifier = Modifier, whole: Boolean = false) {
    val bar = LocalSettingsBar.current
    val said = bar.said
    val saying by animateFloatAsState(if (said != null) 1f else 0f, Motion.fade(), label = "say")
    LaunchedEffect(said) {
        if (said == null) return@LaunchedEffect
        delay(if (said.long) 4_000 else 2_500)
        if (bar.said === said) bar.said = null
    }
    Row(modifier.fillMaxWidth().height(SettingsSheet.HELP.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            BasicText((bar.help ?: bar.sectionHelp).orEmpty(), Modifier.graphicsLayer { alpha = 1f - saying },
                style = Type.note, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (saying > .01f) {
                BasicText(bar.lastSaid, Modifier
                    .graphicsLayer { alpha = saying }
                    .drawBehind {
                        val r = GLASS_RADIUS.dp.toPx()
                        drawRoundRect(SettingsSheet.sayGround, cornerRadius = CornerRadius(r))
                        grain(r)
                    }
                    .padding(horizontal = 22.dp, vertical = 12.dp), style = Type.note, color = { Ink.full }, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        // The keys it takes, the remote's arrows drawn as the kit's icons (look.md 7)
        if (bar.hint.isNotEmpty()) HintWords(bar.hint, Modifier.padding(start = 40.dp), style = Type.note)
    }
}
