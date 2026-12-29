package com.nocte.tv.ui.look

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocte.tv.R

/**
 * The text's roles, one size, weight and tone each on every screen (look.md, rule 2), so the same kind of words never
 * change size or grey from one screen to the next (a title's facts and plot read the same on Inicio and on its page).
 * The tones are Look's four, the same in every theme: text, body, meta and quiet; never an alpha of its own.
 */
object Type {
    /**
     * A title's name where its logo would be (the spotlight, a title's page), as large as a logo stands: 84 for a short
     * name down to 64 for a long one, 56 or 44 over the open shelves ([compact]); one line compact, two at rest.
     */
    fun hero(name: String, compact: Boolean = false): TextStyle {
        val size = when {
            compact -> if (name.length > 24) 44 else 56
            name.length > 30 -> 64
            name.length > 22 -> 72
            else -> 84
        }
        return inter(size, 800, Look.Dark.text, line = (size * .98f).toInt(), tracking = -.035f)
    }

    /** A place's name over its page: Películas, Mi lista, Juegos, Todas las apps, la Guía. */
    val placeTitle = inter(48, 700, Look.Dark.text, line = 56, tracking = -0.015f)
    /**
     * The scaffold's head ([PageHead]): a page's title, a place's name over the kit's text shade ([Cinema.shadow]); the
     * line under it, white 60 %; its eyebrow over it, its kind (sentence case, white 60 %).
     */
    val pageTitle = placeTitle.copy(shadow = Cinema.shadow)
    val pageLine = inter(24, 500, Ink.mid, line = 32)
    val eyebrow = inter(21, 600, EYEBROW_INK, line = 28)
    /** A sheet's or a dialog's title. */
    val sheetTitle = inter(34, 700, Look.Dark.text, line = 42)
    /** A title's facts: 2023 · Drama · 1 h 36 min (the spotlight, a page): the premium sketch's 25, white at 86 %. */
    val facts = inter(25, 500, Color(0xDBFFFFFF), line = 34)
    /** A plot, a description: the premium sketch's 26 on lines of 38, white at 80 %. */
    val plot = inter(26, 400, Color(0xCCFFFFFF), line = 38)
    /** What is there to be read at length (Leer más). */
    val reading = inter(26, 400, Look.Dark.body, line = 38)
    /** A row's note after its name: Películas y series · 3 de 10. */
    val rowNote = inter(24, 500, Look.Dark.body)
    /** A card's name, and its line under it (a year, a rating, a date). */
    val cardName = inter(22, 600, Look.Dark.text, line = 28)
    val cardLine = inter(21, 500, Look.Dark.meta, line = 26)
    /** A secondary line: a note under a setting, a part's small print. */
    val note = inter(20, 500, Look.Dark.meta, line = 28)
    /** A choice's words ([SelectChip]), and a button's. */
    val chip = inter(22, 600, Look.Dark.body)
    /** The keys a screen takes ([KeyHint]). */
    val hint = inter(20, 500, Look.Dark.body, line = 26)
    /** A tag's words among a title's facts ([Tag]), on artwork, and a count's ([Counter], its figures tabular). */
    val tag = inter(20, LABEL_WEIGHT, TAG_INK)
    val tagOnArt = inter(20, 600, Color.White)
    val count = inter(20, 600, Ink.mid, tabular = true)
    /** The sentence where there is nothing ([EmptyState]): its title, and its line. */
    val emptyTitle = inter(30, 700, Look.Dark.text, line = EMPTY_TITLE_LINE)
    val emptyLine = inter(24, 500, Look.Dark.body, line = 34)
    /** An app's name on its banner where it has no picture of its own (Inicio's Aplicaciones), and Todas on its tile. */
    val appName = inter(24, 700, Look.Dark.text, line = 28)
    val allApps = inter(27, 750, Look.Dark.text, tracking = -.02f)
    /** The rail's words beside its icons (the sketch's .lab: 24, semibold, a little tight). */
    val railWord = inter(24, 600, Color.White, tracking = -.01f)
    /** The corner's time (42, bold, figures tabular) and weather (22, semibold, white 80 %), over [Cinema.cornerShadow]. */
    val cornerTime = inter(42, 700, Color.White, tracking = -.02f, tabular = true).copy(shadow = Cinema.cornerShadow)
    val cornerWeather = inter(22, 600, Ink.high).copy(shadow = Cinema.cornerShadow)
    /**
     * A made cover's name ([MadeCoverArt]) at the [size] its card gives it: a page's title's weight and tightness, white;
     * and its line over it, an eyebrow (a label's weight, sentence case, white at 60 %).
     */
    fun coverName(size: Int) = inter(size, 700, Color.White, line = (size * 1.08f).toInt(), tracking = -.015f)
    fun coverLine(size: Int) = inter(size, LABEL_WEIGHT, EYEBROW_INK, tracking = -.005f)
    /** Someone's initials on the night's disc where there is no photo of them (PersonPhoto), at a third of the face. */
    fun initials(size: Int) = inter(size, 600, Ink.high, tracking = .01f)
    /**
     * A code or an address to type on another screen (Quick Connect's digits, Trakt's code, the phone's page and its code),
     * read across the room: heavy, its figures all as wide, a little apart.
     */
    fun code(size: Int) = inter(size, 700, Look.Dark.text, tabular = true, tracking = .04f)
    /** A place's figures (Top 10's), white at 800 on a line of their own height, pressed together by [tracking]. */
    fun figures(size: Int, tracking: Float) = inter(size, 800, Ink.full, line = size, tracking = tracking)
}

/** A row's heading's height on every screen (Inicio's shelves'). */
const val ROW_HEADING_H = 52

/**
 * A rating in a line of facts, «★ 7,2»: the star a piece of the line, white (the light rule's, never the theme's light),
 * the same on the spotlight and on a title's page. [appendRating] writes it into the line, whose inline content is
 * [RatingStar].
 */
fun AnnotatedString.Builder.appendRating(rating: String) {
    appendInlineContent(RATING_STAR, STAR.toString())
    append(" $rating")
}

/** The star [appendRating] leaves room for, at a line of facts' size. */
val RatingStar: Map<String, InlineTextContent> = mapOf(RATING_STAR to
    InlineTextContent(Placeholder(24.sp, 24.sp, PlaceholderVerticalAlign.Center)) { Icon(Icons.star, Cinema.text, 22.dp) })

private const val RATING_STAR = "rating-star"

/** A rating's star in a line's words («2022 · ★ 7,8»): [WordLine] draws the kit's own in its place. */
private const val STAR = '\u2605'

/** The star's side against its line's size: [RatingStar]'s, 22 in a line of 24. */
private const val STAR_SCALE = 22f / 24f

/**
 * The kit's one separator between a line's parts, written as words with the line («2023 · Drama · 1 h 36 min»), never a
 * drawn dot (the household, 29 December 2026): a line of facts ([MetaLine]) and Sonando's names write it too, and what
 * the sources put between theirs («•», « | ») becomes it (music/Separators.kt).
 */
const val SEPARATOR = " · "

/** A row's name (the sketches' .rowname: 26/650, a breath tighter). */
private val ROW_NAME = inter(26, 650, Look.Dark.text, tracking = -.01f)

/**
 * A row's heading, the same on every screen (Inicio's shelves, a title's page, someone's, Mi lista, Buscar, Música,
 * Juegos): the AI's spark before an AI row's name ([spark]), its name in sentence case at 26/650 (the sketches'
 * .rowname), then its [note] and, while the row holds the focus, where the focus stands in it ([at], [of]: "3 de 12").
 * It starts where it is placed.
 */
@Composable
fun RowHeading(title: String, modifier: Modifier = Modifier, note: String? = null, at: Int? = null, of: Int = 0,
               spark: Boolean = false) = RowHeading(title, modifier, note, { at }, of, spark)

/**
 * [RowHeading] with where the focus stands read where its note composes ([at], [RowNote]): a press along the row composes
 * that note alone, not the heading nor the shelf round it ([Shelf]).
 */
@Composable
fun RowHeading(title: String, modifier: Modifier = Modifier, note: String? = null, at: () -> Int?, of: Int = 0,
               spark: Boolean = false) {
    Row(modifier.height(ROW_HEADING_H.dp), verticalAlignment = Alignment.CenterVertically) {
        if (spark) {
            Icon(Icons.spark, Look.Dark.body, 26.dp)
            Spacer(Modifier.width(12.dp))
        }
        BasicText(title, Modifier.alignByBaseline(), style = ROW_NAME, maxLines = 1, overflow = TextOverflow.Ellipsis)
        RowNote(note, at, of)
    }
}

/** A row heading's [note] after its name, and where the focus stands in it ([at] of [of]): the one part a press composes. */
@Composable
private fun RowScope.RowNote(note: String?, at: () -> Int?, of: Int) {
    val where = at()?.takeIf { of > 1 }?.let { stringResource(R.string.shelf_position, it + 1, of) }
    val extra = listOfNotNull(note?.takeIf { it.isNotEmpty() }, where).joinToString("  ·  ")
    if (extra.isNotEmpty()) {
        BasicText(extra, Modifier.alignByBaseline().padding(start = 20.dp), style = Type.rowNote, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Where a screen has nothing to show (empty, Jellyfin silent, a part that failed): a sentence on glass, never a blank nor
 * bare words (look.md, rule 11). [title] says what is so, [line] what to do or what comes; [icon] before them. Inside a
 * panel that is glass already ([onGlass] false: a page's list, Sonando's lyrics), the same words on the panel's own glass:
 * a second glass inside it read as a box in a box.
 */
@Composable
fun EmptyState(title: String, modifier: Modifier = Modifier, line: String? = null, icon: ImageVector? = null,
               onGlass: Boolean = true) {
    Row(modifier
        .widthIn(max = 1100.dp)
        .then(if (onGlass) Modifier.glass(PANEL_RADIUS.dp)
                .padding(horizontal = 40.dp, vertical = if (line != null) EMPTY_LINED.dp else EMPTY_ALONE.dp)
              else Modifier.padding(horizontal = 18.dp, vertical = 8.dp)), verticalAlignment = Alignment.Top) {
        if (icon != null) {
            Icon(icon, Look.Dark.body, 32.dp, Modifier.padding(top = 3.dp))
            Spacer(Modifier.width(24.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText(title, style = Type.emptyTitle)
            if (line != null) BasicText(line, style = Type.emptyLine)
        }
    }
}

/** [EmptyState]'s glass above and below its words: its title alone, and its title with a line under it. */
private const val EMPTY_ALONE = 28
private const val EMPTY_LINED = 34
/** [EmptyState]'s title's line ([Type.emptyTitle]). */
private const val EMPTY_TITLE_LINE = 38
/** [EmptyState]'s height with its title alone, on its one line: what a page puts under it starts past this ([PageEmpty]). */
const val EMPTY_H = 2 * EMPTY_ALONE + EMPTY_TITLE_LINE

/**
 * A card's words under it ([PosterCard]'s, Persona's and Música's cards): its [name] and its [line], one line each,
 * readable at rest and lit with the focus ([lit], 0 to 1).
 */
@Composable
fun CardWords(name: String, line: String?, lit: Float, modifier: Modifier = Modifier) =
    CardWords(name, line, { lit }, modifier)

/**
 * [CardWords] lit as they draw ([lit] read there): the focus's glide in and out redraws the words and composes nothing.
 * Música's cards read the glide where they composed, and so composed again at every frame of it (December 2026).
 */
@Composable
fun CardWords(name: String, line: String?, lit: () -> Float, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        WordLine(name, Type.cardName, Modifier.fillMaxWidth()) { lerp(Look.Dark.body, Look.Dark.text, lit()) }
        if (line != null) WordLine(line, Type.cardLine, Modifier.fillMaxWidth()) { lerp(Look.Dark.meta, Look.Dark.text, lit()) }
    }
}

/**
 * One line of words that ends on a word: where they do not fit, the whole words that do and an ellipsis, never a word
 * cut («Crónicas de Altamar…», not «Crónicas de Altamar: El e…»), nor a lone «de» or «el» before it (look.md 6). Laid
 * out and drawn with no composition of its own; [color] read where it draws, so a focus's glide redraws it alone. A
 * rating's star in it («2022 · ★ 7,8») is the kit's icon, as on a line of facts ([RatingStar]), never the font's glyph.
 */
@Composable
fun WordLine(text: String, style: TextStyle, modifier: Modifier = Modifier, color: () -> Color) {
    val measurer = rememberTextMeasurer()
    val laid = remember { arrayOfNulls<TextLayoutResult>(1) }
    val star = if (STAR in text) rememberVectorPainter(Icons.star) else null
    Layout(modifier
        .semantics { this.text = AnnotatedString(text) }
        .drawBehind {
            val line = laid[0] ?: return@drawBehind
            val ink = color()
            drawText(line, color = ink, shadow = line.layoutInput.style.shadow)
            if (star != null) drawStars(line, star, ink)
        }) { _, constraints ->
        val result = fitWords(measurer, text, style, if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE)
        laid[0] = result
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else result.size.width
        layout(width.coerceAtLeast(constraints.minWidth), result.size.height.coerceAtLeast(constraints.minHeight)) {}
    }
}

/** [text] laid out on one line [width] wide, ending on a word where it does not fit ([WordLine]). */
internal fun fitWords(measurer: TextMeasurer, text: String, style: TextStyle, width: Int): TextLayoutResult {
    val bound = Constraints(maxWidth = width.coerceAtLeast(0))
    fun measure(words: String, ellipsis: Boolean) = measurer.measure(starless(words), style,
        if (ellipsis) TextOverflow.Ellipsis else TextOverflow.Clip, softWrap = false, maxLines = 1, constraints = bound)
    val whole = measure(text, false)
    if (!whole.hasVisualOverflow) return whole
    var end = text.length
    while (true) {
        val cut = text.lastIndexOf(' ', end - 1)
        if (cut <= 0) break
        end = cut
        val kept = text.substring(0, cut).trimEnd(*TRAILING)
        // Never a lone «de», «el» or «y» before the ellipsis
        if (kept.substringAfterLast(' ').lowercase() in SLIGHT) continue
        val fitted = measure("$kept…", false)
        if (!fitted.hasVisualOverflow) return fitted
    }
    // One word longer than the line: cut as any text is
    return measure(text, true)
}

/** [words] with a rating's star unpainted, its room kept: [drawStars] draws the kit's there. */
private fun starless(words: String): AnnotatedString = buildAnnotatedString {
    append(words)
    var at = words.indexOf(STAR)
    while (at >= 0) {
        // No shadow of the glyph either: an opaque shadow takes the unpainted glyph's alpha
        addStyle(SpanStyle(color = Color.Transparent, shadow = Shadow(Color.Black)), at, at + 1)
        at = words.indexOf(STAR, at + 1)
    }
}

/** The kit's star where [line]'s words have a rating's (left unpainted by [starless]), at their size and [ink]. */
private fun DrawScope.drawStars(line: TextLayoutResult, star: Painter, ink: Color) {
    val words = line.layoutInput.text
    val em = line.layoutInput.style.fontSize
    if (!em.isSp) return
    val side = em.toPx() * STAR_SCALE
    var at = words.indexOf(STAR)
    while (at >= 0) {
        val box = line.getBoundingBox(at)
        // A star the ellipsis took is not drawn
        if (box.width > 0f && box.right <= line.size.width) {
            translate(box.center.x - side / 2f, box.center.y - side / 2f) {
                with(star) { draw(Size(side, side), colorFilter = ColorFilter.tint(ink)) }
            }
        }
        at = words.indexOf(STAR, at + 1)
    }
}

private val TRAILING = charArrayOf(' ', ',', ':', ';', '·', '-', '–', '—', '(', '/')
/** The small words a line never ends on before its ellipsis, Spanish and English. */
private val SLIGHT = setOf("de", "del", "la", "las", "el", "los", "lo", "y", "e", "o", "u", "a", "al", "en", "un",
    "una", "con", "por", "para", "sin", "su", "sus", "the", "of", "and", "an", "to", "in", "on", "for", "with")

/**
 * A choice among a few (a season, a filter, a group of channels, Música's tabs, a grid's order), a tab: one height and
 * one manner everywhere, a rounded rectangle of glass. The one chosen ([on]) a quiet border ([chosenFrame]), never the
 * light, which is the focus's alone (its lit frame and lift).
 */
@Composable
fun SelectChip(label: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
               opens: Boolean = false, bare: Boolean = false, onFocused: (Boolean) -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    SelectChipFace(label, on, { p.value }, modifier.pressed(onClick, null) { focused = it; onFocused(it) }, icon, opens, bare)
}

/** [SelectChip] at a still focus [p] (the kit's board). */
@Composable
internal fun SelectChipFace(label: String, on: Boolean, p: Float, modifier: Modifier = Modifier, icon: ImageVector? = null,
                            opens: Boolean = false, bare: Boolean = false) =
    SelectChipFace(label, on, { p }, modifier, icon, opens, bare)

/**
 * A choice's face: [icon] before its words where it has one (Ordenar's), and where it opens a list rather than choosing
 * ([opens]: Ordenar, Género), a chevron after them saying so. [bare]: on a row's glass already (Ajustes' [ChoiceLine]), no
 * glass of its own, the chosen one's quiet frame and a row's focus ([cinemaSurface]) alone.
 */
@Composable
private fun SelectChipFace(label: String, on: Boolean, p: () -> Float, modifier: Modifier, icon: ImageVector?, opens: Boolean,
                           bare: Boolean = false) {
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .height(SELECT_H.dp)
        .then(if (bare) Modifier else Modifier.glass(GLASS_RADIUS.dp, morph = p))
        .drawBehind {
            val focus = p()
            val r = morphed(GLASS_RADIUS, focus)
            // The chosen one a quiet border, never a lighter pill beside the focus's lit one (the household, 28 December 2026)
            if (on) chosenFrame(r, 1f - focus)
            // The focus every glass piece takes, a row's where it stands on one
            if (bare) cinemaSurface(r, focus) else cinemaGlass(r, focus)
        }
        .padding(start = if (icon != null) 20.dp else 26.dp, end = if (opens) 18.dp else 26.dp),
        verticalAlignment = Alignment.CenterVertically) {
        // The icons in the words' tone, with the focus as they draw
        val ink = { if (on) Look.Dark.text else lerp(Look.Dark.body, Look.Dark.text, p()) }
        if (icon != null) {
            Icon(icon, ink, 24.dp)
            Spacer(Modifier.width(10.dp))
        }
        BasicText(label, style = Type.chip, maxLines = 1,
            color = { if (on) Look.Dark.text else lerp(Look.Dark.body, Look.Dark.text, p()) })
        if (opens) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.chevronDown, ink, 24.dp)
        }
    }
}

/** A [SelectChip]'s height (the sketches' season tabs, 56). */
const val SELECT_H = 56

/** A large panel's corners (Ajustes' rail, a sentence on glass, the dialogs). */
const val PANEL_RADIUS = 18

/**
 * The keys a screen takes ("OK Abrir · ← Volver"): one rounded rectangle of glass everywhere (a tint over the video),
 * [icon] before the words. [lines] lets a panel's longer hint wrap.
 */
@Composable
fun KeyHint(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, lines: Int = 1) {
    Row(modifier
        .heightIn(min = HINT_H.dp)
        .glass(GLASS_RADIUS.dp)
        .padding(start = if (icon != null) 20.dp else 24.dp, end = 24.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) Icon(icon, Look.Dark.body, 22.dp)
        HintWords(text, maxLines = lines)
    }
}

/**
 * A key hint's words («OK Abrir · ← Volver»), the remote's arrows in them (← → ↑ ↓, and ‹ › for Left and Right) drawn as
 * the kit's arrow icons in the words' white, never as type: one icon set (look.md 7). [KeyHint]'s, and any caption
 * that tells the keys.
 */
@Composable
fun HintWords(text: String, modifier: Modifier = Modifier, style: TextStyle = Type.hint, maxLines: Int = 1) {
    val words = remember(text) {
        buildAnnotatedString {
            for (c in text) {
                val key = KEY_ARROWS[c]
                if (key != null) appendInlineContent(key.first, c.toString()) else append(c)
            }
        }
    }
    val ink = style.color
    val side = style.fontSize
    val arrows = remember(text, ink, side) {
        text.mapNotNull { KEY_ARROWS[it] }.distinct().associate { (id, icon) ->
            id to InlineTextContent(Placeholder(side, side, PlaceholderVerticalAlign.TextCenter)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, ink, (side.value * KEY_ARROW).dp) }
            }
        }
    }
    BasicText(words, modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, inlineContent = arrows)
}

/** The remote's arrows a hint may name, each its icon's id and icon; and an arrow's share of the words' size. */
private val KEY_ARROWS = mapOf(
    '\u2190' to ("key-left" to Icons.arrowLeft), '\u2039' to ("key-left" to Icons.arrowLeft),
    '\u2192' to ("key-right" to Icons.arrowRight), '\u203a' to ("key-right" to Icons.arrowRight),
    '\u2191' to ("key-up" to Icons.arrowUp), '\u2193' to ("key-down" to Icons.arrowDown),
)
private const val KEY_ARROW = .9f

/** A [KeyHint]'s height, the clock's capsule's. */
const val HINT_H = 52

/** How far a begun title is, under its facts: the same bar on the spotlight and on its page, white over its track. */
@Composable
fun BegunBar(progress: Float, modifier: Modifier = Modifier) {
    Box(modifier.width(BEGUN_W.dp).height(6.dp).drawBehind { pillBar(progress, Ink.track, Ink.full) })
}

private const val BEGUN_W = 260

/**
 * A list fading into its panel at an end where more of it lies past, as Vesper Home's scroll views do (their 32 dp fading
 * edges): a row or a word the edge cuts reads as more to come, never as something broken. [edge]: how far the fade
 * reaches, easing in (its square), so the sliver the edge cuts is all but gone; [across]: a row's left and right ends.
 * The layer is drawn again only as the list moves or a row takes the focus, and its fades are thin bands: nothing costs
 * anything per frame, over video too. The player's panels, Música's, Ajustes' rail, the ficha's seasons.
 */
fun Modifier.fadingEdges(state: ScrollableState, edge: Dp = EDGE_FADE.dp, across: Boolean = false): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = edge.toPx().coerceAtMost((if (across) size.width else size.height) / 4)
        val band = if (across) Size(fade, size.height) else Size(size.width, fade)
        if (state.canScrollBackward) {
            val brush = if (across) Brush.horizontalGradient(*EDGE_EASE, startX = 0f, endX = fade)
            else Brush.verticalGradient(*EDGE_EASE, startY = 0f, endY = fade)
            drawRect(brush, size = band, blendMode = BlendMode.DstIn)
        }
        if (state.canScrollForward) {
            val brush = if (across) Brush.horizontalGradient(*EDGE_EASE, startX = size.width, endX = size.width - fade)
            else Brush.verticalGradient(*EDGE_EASE, startY = size.height, endY = size.height - fade)
            drawRect(brush, topLeft = if (across) Offset(size.width - fade, 0f) else Offset(0f, size.height - fade), size = band,
                blendMode = BlendMode.DstIn)
        }
    }

/**
 * A row's window reaching [side] past each of its ends and [over] and [under] past its top and its foot, while the row is
 * laid out where it stood: a focused piece's zoom and ring and the edge's bump ([bumps]) show there, never cut by the
 * row's clip or by its fade's layer ([fadingEdges], which goes after it). Inside, the row keeps its pieces where they
 * were with as much more padding (the pills' rows, the ficha's seasons).
 */
fun Modifier.reachPast(side: Dp, over: Dp, under: Dp = over): Modifier = this.layout { measurable, constraints ->
    val x = side.roundToPx()
    val top = over.roundToPx()
    val foot = under.roundToPx()
    val wide = Constraints(
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * x else Constraints.Infinity,
        maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight + top + foot else Constraints.Infinity)
    val placeable = measurable.measure(wide)
    layout((placeable.width - 2 * x).coerceAtLeast(0), (placeable.height - top - foot).coerceAtLeast(0)) {
        placeable.place(-x, -top)
    }
}

/** What a focused chip or pill needs past it: the edge's bump (6 dp) and its zoom (4 % of its width, half to a side). */
const val BUMP_ROOM = 10

/** How far a list fades into its edge ([fadingEdges]). */
const val EDGE_FADE = 36
/** The fade from the edge in, its square: the sliver the edge cuts all but gone, what follows coming into view smoothly. */
private val EDGE_EASE = arrayOf(0f to Color.Transparent, .25f to Color.Black.copy(alpha = .0625f), .5f to Color.Black.copy(alpha = .25f),
    .75f to Color.Black.copy(alpha = .5625f), 1f to Color.Black)
