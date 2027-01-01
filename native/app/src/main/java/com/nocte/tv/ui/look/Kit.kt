package com.nocte.tv.ui.look

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * Brisa's type (native/docs/look.md): Plus Jakarta Sans in the look's four tones ([Look.text], [Look.body], [Look.meta],
 * [Look.quiet]), painted again as the look changes ([paint], from [Brisa.use]): read them as a screen composes, never
 * kept in a value of a screen's own, which would keep the variant it was made in. What lies on artwork or video keeps
 * its white ([tagOnArt], [Look.Dark]).
 */
object Type {
    /**
     * A title's name where its logo would be (the spotlight, a title's page), as large as a logo stands: [base] for a short
     * name (a head's grid: 80 on Inicio, 78 on a page) down to three quarters of it for a long one, 56 or 44 over the open
     * shelves ([compact]); one line compact, two at rest.
     */
    fun hero(name: String, compact: Boolean = false, base: Int = 80): TextStyle {
        val size = when {
            compact -> if (name.length > 24) 44 else 56
            name.length > 30 -> base * 3 / 4
            name.length > 22 -> base * 17 / 20
            else -> base
        }
        return inter(size, 800, Brisa.look.text, line = (size * TITLE_LINE).toInt(), tracking = -.036f)
    }

    /** A place's name over its page: Películas, Mi lista, Juegos, Todas las apps, la Guía (48/780). */
    lateinit var placeTitle: TextStyle; private set
    /** The scaffold's head ([PageHead]): a page's title; the line under it; its eyebrow over it. */
    lateinit var pageTitle: TextStyle; private set
    lateinit var pageLine: TextStyle; private set
    /** An eyebrow: 20/780, tracked +15 %, written in capitals by its caller, in the quiet tone ([titleEyebrow]: a title's). */
    lateinit var eyebrow: TextStyle; private set
    /** The one eyebrow over a title's own words (the spotlight, its page): the accent's. */
    lateinit var titleEyebrow: TextStyle; private set
    /** A sheet's or a dialog's title (36/770), and a section's (30/740). */
    lateinit var sheetTitle: TextStyle; private set
    lateinit var section: TextStyle; private set
    /** A title's facts: 2023 · Drama · 1 h 36 min (26/540). */
    lateinit var facts: TextStyle; private set
    /** A plot, a description: 24/460 on lines of 36. */
    lateinit var plot: TextStyle; private set
    /** What is there to be read at length (Leer más). */
    lateinit var reading: TextStyle; private set
    /** A row's note after its name: Películas y series · 3 de 10. */
    lateinit var rowNote: TextStyle; private set
    /** A row's name: 24/780 in capitals tracked +12 % ([RowHeading] writes it so). */
    lateinit var rowName: TextStyle; private set
    /** A card's name (22/680), and its line under it (21/540: a year, a rating, a date). */
    lateinit var cardName: TextStyle; private set
    lateinit var cardLine: TextStyle; private set
    /** A secondary line: a note under a setting, a part's small print (20/540). */
    lateinit var note: TextStyle; private set
    /** A choice's words ([SelectChip]: 22/620), and a button's (23/700). */
    lateinit var chip: TextStyle; private set
    /** A dialog's title, and what it decides (board 14). */
    lateinit var dialogTitle: TextStyle; private set
    lateinit var dialogLine: TextStyle; private set
    /** A few words said in passing: a notice at the top, a rating, when a title comes. */
    lateinit var notice: TextStyle; private set
    lateinit var button: TextStyle; private set
    /** The keys a screen takes ([KeyHint]). */
    lateinit var hint: TextStyle; private set
    /** A tag's words among a title's facts ([Tag]: 20/760), on artwork ([tagOnArt]), and a count's ([Counter]). */
    lateinit var tag: TextStyle; private set
    val tagOnArt = inter(20, 760, Color.White, tracking = .03f)
    /**
     * Words on a picture, white in both variants as they lie on it (Brisa's still's label: 24/760, a soft shadow 0 1px
     * 12px black .5 over the picture's shade): a tile's name, and its line under it.
     */
    val onArt = inter(24, 760, Color.White, tracking = -.01f).copy(shadow = Shadow(Color(0x80000000), Offset(0f, 1f), 12f))
    val onArtLine = inter(20, 560, Color(0xD9FFFFFF)).copy(shadow = Shadow(Color(0x80000000), Offset(0f, 1f), 12f))
    /** A channel's number on its card's picture (board 19): 22 at 760, white at 75 %, its figures tabular. */
    val cardNumber = inter(22, 760, Color(0xBFFFFFFF), tabular = true)
    lateinit var count: TextStyle; private set
    /** The sentence where there is nothing ([NothingState]): its title, and its line. */
    lateinit var emptyTitle: TextStyle; private set
    lateinit var emptyLine: TextStyle; private set
    lateinit var allApps: TextStyle; private set
    /** A category's words in Ajustes' rail. */
    lateinit var railWord: TextStyle; private set
    /** A list's row's name (board 14's .row). */
    lateinit var listWord: TextStyle; private set
    /** Ajustes' sheet: its name (40/780), a category's words (23/600, the one on show 23/720), a section's note (22/540). */
    lateinit var sheetName: TextStyle; private set
    lateinit var sheetRow: TextStyle; private set
    lateinit var sheetRowHere: TextStyle; private set
    lateinit var sheetNote: TextStyle; private set
    /** A piece's words beside the clock (Brisa's .cp: 23/680). */
    lateinit var capsule: TextStyle; private set
    /** A notice's few words after its name there (23/560, the third tone). */
    lateinit var capsuleQuiet: TextStyle; private set
    /** The corner's time (42/780, figures tabular) and weather (22/560). */
    lateinit var cornerTime: TextStyle; private set
    /** The status corner's time, on its one line beside the weather (34, bold, figures tabular). */
    lateinit var cornerLine: TextStyle; private set
    lateinit var cornerWeather: TextStyle; private set
    /** A count told large over its name (64/800, tabular: [FigureRow]). */
    lateinit var figure: TextStyle; private set
    /** The desktop's (docs/brisa/escritorio.py): a plate's kind (17/640) and its last line (19/540); the dock's focused name (21/700); what one Down brings (21/650). */
    lateinit var plateKind: TextStyle; private set
    lateinit var plateLine: TextStyle; private set
    lateinit var dockName: TextStyle; private set
    lateinit var downHint: TextStyle; private set
    lateinit var dockLetter: TextStyle; private set
    /**
     * The widgets' (WidgetParts.kt): what one is (19/700); a thing of its lines (24/640) and what it is (20/520); a sentence of
     * its own (25/720) and the quieter one after it (20/560); the degrees now (26/760; 44/780 where it is large), an hour to come and its degrees
     * (18/620); over a picture, white: what it is, its name (26/760), its line (20/560).
     */
    lateinit var widgetCaption: TextStyle; private set
    lateinit var widgetName: TextStyle; private set
    lateinit var widgetSub: TextStyle; private set
    lateinit var widgetDegrees: TextStyle; private set
    lateinit var widgetFigure: TextStyle; private set
    lateinit var widgetHour: TextStyle; private set
    lateinit var widgetHourDegrees: TextStyle; private set
    lateinit var widgetWords: TextStyle; private set
    lateinit var widgetLine: TextStyle; private set
    val widgetCaptionOnArt = inter(19, 700, Color.White, line = 24)
    val widgetNameOnArt = inter(26, 760, Color.White, line = 32)
    val widgetLineOnArt = inter(20, 560, Color(0xCCFFFFFF), line = 25)

    init {
        paint(Brisa.look)
    }

    /** Every role in [look]'s tones: [Brisa.use] calls it as the look changes. */
    internal fun paint(look: Look) {
        placeTitle = inter(48, 780, look.text, line = 52, tracking = -.024f)
        pageTitle = placeTitle
        pageLine = inter(24, 500, look.meta, line = 32)
        eyebrow = inter(20, 780, look.meta, line = 24, tracking = .15f)
        titleEyebrow = inter(20, 780, Brisa.accent, line = 24, tracking = .15f)
        sheetTitle = inter(36, 770, look.text, line = 40, tracking = -.018f)
        section = inter(30, 740, look.text, line = 36, tracking = -.01f)
        facts = inter(26, 540, look.body, line = 34)
        plot = inter(24, 460, look.body, line = 36)
        reading = inter(26, 460, look.body, line = 38)
        rowNote = inter(22, 560, look.meta)
        rowName = inter(24, 780, look.text, line = 28, tracking = .12f)
        cardName = inter(22, 680, look.text, line = 28)
        cardLine = inter(21, 540, look.meta, line = 26)
        note = inter(20, 540, look.meta, line = 26)
        notice = inter(22, 600, look.text, line = 30)
        dialogTitle = inter(34, 770, look.text, line = 40, tracking = -.018f)
        dialogLine = inter(24, 500, look.body, line = 34)
        chip = inter(22, 620, look.text)
        button = inter(23, 700, look.text)
        hint = inter(20, 540, look.body, line = 26)
        tag = inter(20, 760, look.text, tracking = .03f)
        count = inter(22, 600, look.meta, tabular = true)
        emptyTitle = inter(30, 740, look.text, line = 38)
        emptyLine = inter(24, 500, look.body, line = 34)
        allApps = inter(27, 750, look.text, tracking = -.02f)
        listWord = inter(24, 640, look.text, line = 30)
        railWord = inter(24, 600, look.text, tracking = -.01f)
        capsule = inter(23, 680, look.text)
        capsuleQuiet = inter(23, 560, look.meta)
        sheetName = inter(40, 780, look.text, line = 44, tracking = -.024f)
        sheetRow = inter(23, 600, look.text)
        sheetRowHere = inter(23, 720, look.text)
        sheetNote = inter(22, 540, look.meta, line = 28)
        cornerTime = inter(42, 780, look.text, tracking = -.02f, tabular = true)
        cornerLine = inter(34, 760, look.text, line = 38, tracking = -.01f, tabular = true)
        cornerWeather = inter(23, 600, look.body)
        figure = inter(64, 800, look.text, line = 64, tracking = -.036f, tabular = true)
        plateKind = inter(17, 640, look.meta, line = 21)
        plateLine = inter(19, 540, look.meta, line = 26)
        dockName = inter(21, 700, look.text, line = 26)
        downHint = inter(21, 650, look.body, line = 26)
        dockLetter = inter(40, 800, look.text)
        widgetCaption = inter(19, 700, look.meta, line = 24)
        widgetName = inter(24, 640, look.text, line = 30)
        widgetSub = inter(20, 520, look.meta, line = 26)
        widgetDegrees = inter(26, 760, look.text, line = 32, tabular = true)
        widgetFigure = inter(44, 780, look.text, line = 48, tabular = true)
        widgetHour = inter(18, 620, look.meta, line = 23, tabular = true)
        widgetHourDegrees = inter(18, 620, look.body, line = 23, tabular = true)
        widgetWords = inter(25, 720, look.text, line = 32)
        widgetLine = inter(20, 560, look.meta, line = 27)
    }

    /**
     * A made cover's name ([MadeCoverArt]) at the [size] its card gives it, white on its tone; and its line over it, an
     * eyebrow (a label's weight, sentence case, white at 60 %).
     */
    fun coverName(size: Int) = inter(size, 800, Color.White, line = (size * 1.08f).toInt(), tracking = -.03f)
    fun coverLine(size: Int) = inter(size, 780, Color(0xB8FFFFFF), tracking = .16f)
    /** Someone's initials on the night's disc where there is no photo of them (PersonPhoto), at a third of the face. */
    fun initials(size: Int) = inter(size, 600, Color(0xCCFFFFFF), tracking = .01f)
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
    InlineTextContent(Placeholder(24.sp, 24.sp, PlaceholderVerticalAlign.Center)) { Icon(Icons.star, Brisa.look.text, 22.dp) })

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

/**
 * A row's heading, the same on every screen (Inicio's shelves, a title's page, someone's, Mi lista, Buscar, Música,
 * Juegos): the AI's spark before an AI row's name ([spark]), its name in capitals, tracked (Brisa's heading: 24/780,
 * +12 %), then its [note] and, while the row holds the focus, where the focus stands in it ([at], [of]: "3 de 12").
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
               spark: Boolean = false) = RowHeading(title, modifier, { note }, at, of, spark)

/** The spark level with the capitals after it. */
private const val SPARK_TOP = 5

/** [RowHeading] whose [note] changes with the focus too (a count said only while the row has none), read with [at]. */
@Composable
fun RowHeading(title: String, modifier: Modifier = Modifier, note: () -> String?, at: () -> Int?, of: Int = 0,
               spark: Boolean = false) {
    Row(modifier.fillMaxWidth().height(ROW_HEADING_H.dp), verticalAlignment = Alignment.CenterVertically) {
        if (spark) {
            Icon(Icons.spark, Brisa.accent, 24.dp, Modifier.align(Alignment.Top).padding(top = SPARK_TOP.dp))
            Spacer(Modifier.width(12.dp))
        }
        BasicText(title.uppercase(java.util.Locale.ROOT), Modifier.alignByBaseline(), style = Type.rowName, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        RowNote(note, at, of)
    }
}

/**
 * Brisa's eyebrow ([Type.eyebrow]): a label over a group or a title, 20/780 in tracked capitals, quiet; over a title's own
 * words ([title]: the spotlight's, the ficha's), the accent's ([Type.titleEyebrow]), read as it draws (Sigue a la imagen).
 * A title's is one line that ends on a word ([WordLine]), whole parts going from its end first, or [lines] of them (a
 * spotlight's reason, a sentence); a label's on [lines] at most.
 */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, title: Boolean = false, lines: Int = 1) {
    val said = text.uppercase(java.util.Locale.ROOT)
    if (title && lines > 1) BasicText(said, modifier, style = Type.titleEyebrow, maxLines = lines, overflow = TextOverflow.Ellipsis,
        color = { Brisa.accent })
    else if (title) {
        // Whole parts go from its end before a word is cut («NUEVA TEMPORADA · LLEGA EL 25 DE FEBRERO»)
        val parts = said.split(SEPARATOR)
        WordLine(LineWays(parts.indices.reversed().map { parts.take(it + 1) }), Type.titleEyebrow, modifier) { Brisa.accent }
    }
    else BasicText(text.uppercase(java.util.Locale.ROOT), modifier, style = Type.eyebrow, maxLines = lines,
        overflow = TextOverflow.Ellipsis)
}

/**
 * A row heading's [note] after its name, and at the row's right end where the focus stands in it ([at] of [of]: «1 de 8»,
 * Brisa's heading's counter, tabular): the one part a press composes.
 */
@Composable
private fun RowScope.RowNote(note: () -> String?, at: () -> Int?, of: Int) {
    note()?.takeIf { it.isNotEmpty() }?.let {
        BasicText(it, Modifier.alignByBaseline().padding(start = ROW_NOTE_GAP.dp), style = Type.rowNote, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.weight(1f))
    at()?.takeIf { of > 1 }?.let {
        BasicText(stringResource(R.string.shelf_position, it + 1, of), Modifier.alignByBaseline().padding(start = ROW_NOTE_GAP.dp),
            style = Type.count, maxLines = 1)
    }
}

/** Between a row heading's name and its note (Brisa's .heading: gap 18). */
private const val ROW_NOTE_GAP = 18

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
 * [look], the tones of a ground of its caller's own; the screen's where none is given.
 */
@Composable
fun CardWords(name: String, line: String?, lit: () -> Float, modifier: Modifier = Modifier, rich: AnnotatedString? = null,
              ways: LineWays? = null, look: Look? = null, centred: Boolean = false) {
    Column(modifier.fillMaxWidth()) {
        @Suppress("NAME_SHADOWING")
        val look = look ?: Brisa.look
        // [centred]: someone's, under their round picture (board 20)
        WordLine(name, Type.cardName, Modifier.fillMaxWidth(), centred) { look.text }
        // [rich]: a line with a part of its own (an episode's «quedan 31 min» in the name's tone), its spans' colours kept;
        // [ways]: one said whole in a shorter way where it must ([LineWays]: a channel's «hasta las 22:10»)
        if (rich != null) BasicText(rich, Modifier.fillMaxWidth(), style = Type.cardLine, maxLines = 1,
            overflow = TextOverflow.Ellipsis, color = { lerp(look.meta, look.body, lit()) })
        else if (ways != null) WordLine(ways, Type.cardLine, Modifier.fillMaxWidth()) { lerp(look.meta, look.body, lit()) }
        else if (line != null) WordLine(line, Type.cardLine, Modifier.fillMaxWidth(), centred) { lerp(look.meta, look.body, lit()) }
    }
}

/**
 * One line of words that ends on a word: where they do not fit, the whole words that do and an ellipsis, never a word
 * cut («Crónicas de Altamar…», not «Crónicas de Altamar: El e…»), nor a lone «de» or «el» before it (look.md 6). Laid
 * out and drawn with no composition of its own; [color] read where it draws, so a focus's glide redraws it alone. A
 * rating's star in it («2022 · ★ 7,8») is the kit's icon, as on a line of facts ([RatingStar]), never the font's glyph.
 */
@Composable
fun WordLine(text: String, style: TextStyle, modifier: Modifier = Modifier, centred: Boolean = false, color: () -> Color) {
    val measurer = rememberTextMeasurer()
    val laid = remember { arrayOfNulls<TextLayoutResult>(1) }
    val star = if (STAR in text) rememberVectorPainter(Icons.star) else null
    Layout(modifier
        .semantics { this.text = AnnotatedString(text) }
        .drawBehind {
            val line = laid[0] ?: return@drawBehind
            val ink = color()
            translate(left = if (centred) ((size.width - line.size.width) / 2f).coerceAtLeast(0f) else 0f) {
                drawText(line, color = ink, shadow = line.layoutInput.style.shadow)
                if (star != null) drawStars(line, star, ink)
            }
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
    var slight: TextLayoutResult? = null
    while (true) {
        val cut = text.lastIndexOf(' ', end - 1)
        if (cut <= 0) break
        end = cut
        val kept = text.substring(0, cut).trimEnd(*TRAILING)
        val small = kept.substringAfterLast(' ').lowercase() in SLIGHT
        if (small && slight != null) continue
        val fitted = measure("$kept…", false)
        if (fitted.hasVisualOverflow) continue
        // No «de», «el» or «y» before the ellipsis, but where one word alone would be left («Mix de…», never «Mix…»)
        if (small) slight = fitted
        else return if (' ' in kept) fitted else slight ?: fitted
    }
    slight?.let { return it }
    // One word longer than the line: cut as any text is
    return measure(text, true)
}

/**
 * A line said in shorter ways, never cut while a shorter way says it whole (Brisa: nothing on a card ends in «…» but a
 * plot): [ways], longest first, each its parts joined by the kit's [SEPARATOR] («60 · Planeta Salvaje · hasta las 22:10»,
 * «Planeta Salvaje · hasta las 22:10», «Planeta Salvaje · 22:10»). Where none fits whole, the last, its part [squeezed]
 * (its index in it) ending on a word in an ellipsis and the others whole («Planeta… · 22:10»).
 */
@Immutable
class LineWays(val ways: List<List<String>>, val squeezed: Int = 0) {
    /** What a reader hears: the longest way. */
    val said: String get() = ways.firstOrNull()?.joinToString(SEPARATOR).orEmpty()
}

/** [WordLine] said in [ways]: the first that fits ([fitWays]), laid out and drawn with no composition of its own. */
@Composable
fun WordLine(ways: LineWays, style: TextStyle, modifier: Modifier = Modifier, color: () -> Color) {
    val measurer = rememberTextMeasurer()
    val laid = remember { arrayOfNulls<TextLayoutResult>(1) }
    Layout(modifier
        .semantics { this.text = AnnotatedString(ways.said) }
        .drawBehind {
            val line = laid[0] ?: return@drawBehind
            drawText(line, color = color(), shadow = line.layoutInput.style.shadow)
        }) { _, constraints ->
        val result = fitWays(measurer, ways, style, if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE)
        laid[0] = result
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else result.size.width
        layout(width.coerceAtLeast(constraints.minWidth), result.size.height.coerceAtLeast(constraints.minHeight)) {}
    }
}

/** [ways] on one line [width] wide: the first way whole that fits, else the last, its squeezed part cut on a word ([LineWays]). */
internal fun fitWays(measurer: TextMeasurer, ways: LineWays, style: TextStyle, width: Int): TextLayoutResult {
    val bound = Constraints(maxWidth = width.coerceAtLeast(0))
    fun line(text: String) = measurer.measure(text, style, TextOverflow.Clip, softWrap = false, maxLines = 1, constraints = bound)
    val last = ways.ways.lastOrNull() ?: return line("")
    for (way in ways.ways) {
        val laid = line(way.joinToString(SEPARATOR))
        if (!laid.hasVisualOverflow) return laid
    }
    val at = ways.squeezed.coerceIn(0, last.lastIndex)
    val before = last.take(at).joinToString("") { it + SEPARATOR }
    val after = last.drop(at + 1).joinToString("") { SEPARATOR + it }
    val room = width - measurer.measure(before + after, style, softWrap = false, maxLines = 1).size.width
    val part = last[at]
    // On a word where one fits (fitWords), else as many of its letters as fit before the ellipsis
    val fitted = fitWords(measurer, part, style, room.coerceAtLeast(0)).layoutInput.text.text
    var squeezed = fitted
    if (line(before + squeezed + after).hasVisualOverflow) {
        var end = part.length
        while (end > 1 && line(before + part.substring(0, end).trimEnd() + "…" + after).hasVisualOverflow) end--
        squeezed = part.substring(0, end).trimEnd() + "…"
    }
    return line(before + squeezed + after)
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
               opens: Boolean = false, bare: Boolean = false, swatch: Brush? = null, tab: Boolean = false,
               onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    SelectChipFace(label, on, { p.value }, modifier.pressed(onClick, null) { p.focus(it); onFocused(it) }, icon, opens, bare,
        swatch, tab)
}

/** [SelectChip] at a still focus [p] (the kit's board). */
@Composable
internal fun SelectChipFace(label: String, on: Boolean, p: Float, modifier: Modifier = Modifier, icon: ImageVector? = null,
                            opens: Boolean = false, bare: Boolean = false, swatch: Brush? = null) =
    SelectChipFace(label, on, { p }, modifier, icon, opens, bare, swatch)

/**
 * A choice's face, Brisa's chip: a piece ([Look.surface], 56 high, corners 12), [icon] before its words where it has one
 * (Ordenar's), or a [swatch] (an accent's colour); where it opens a list rather than choosing ([opens]: Ordenar, Género), a
 * chevron after them saying so. The chosen one ([on]) wears the quiet frame and the accent's tick ([chosenFrame]); focused,
 * a thing's ring. [tab]: one of a page's tabs, its frame alone (board 11, «Pestañas»), so none moves as it changes. [bare]: on a row already (Ajustes' [ChoiceLine]), no piece of its own, a row's focus ([cinemaSurface]).
 */
@Composable
private fun SelectChipFace(label: String, on: Boolean, p: () -> Float, modifier: Modifier, icon: ImageVector?, opens: Boolean,
                           bare: Boolean = false, swatch: Brush? = null, tab: Boolean = false) {
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .height(SELECT_H.dp)
        .then(if (bare) Modifier else Modifier.glass(GLASS_RADIUS.dp))
        .drawBehind {
            val focus = p()
            val r = GLASS_RADIUS.dp.toPx()
            // Focused, the chosen one keeps its fill and its frame inside the ring (board 11, «elegido · foco»)
            if (bare) cinemaSurface(r, focus) else cinemaGlass(r, focus)
            if (on) chosenFrame(r)
        }
        .padding(start = 22.dp, end = 22.dp),
        // In a grid's cell (PillGrid) it fills it, its words in its middle
        horizontalArrangement = if (LocalPillCell.current) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically) {
        val look = Brisa.look
        if (swatch != null) {
            Spacer(Modifier.size(28.dp).drawBehind {
                val r = 8.dp.toPx()
                drawRoundRect(swatch, cornerRadius = CornerRadius(r))
                drawRoundRect(SWATCH_RIM, cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()))
            })
            Spacer(Modifier.width(12.dp))
        } else if (icon != null) {
            Icon(icon, look.text, 24.dp)
            Spacer(Modifier.width(12.dp))
        }
        BasicText(label, style = Type.chip, maxLines = 1)
        if (on && !tab) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.tick, { FocusLight.color }, 22.dp)
        } else if (opens) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.chevronDown, look.text, 24.dp)
        }
    }
}

/** A swatch's fine rim, so a light one still reads on Día's white piece. */
private val SWATCH_RIM = Color(0x33808890)

/** A [SelectChip]'s height (the sketches' season tabs, 56). */
const val SELECT_H = 56

/** A floating surface's corners (a sheet, a panel, a dialog, the window): Brisa's 28. */
const val PANEL_RADIUS = 28

/** How far a begun title is, under its facts: the same bar on the spotlight and on its page, the accent over its track. */
@Composable
fun BegunBar(progress: Float, modifier: Modifier = Modifier) {
    Box(modifier.width(BEGUN_W.dp).height(6.dp).drawBehind { pillBar(progress, Ink.track, FocusLight.color) })
}

private const val BEGUN_W = 260

/**
 * A list fading into its panel at an end where more of it lies past, as Vesper Home's scroll views do (their 32 dp fading
 * edges): a row or a word the edge cuts reads as more to come, never as something broken. [edge]: how far the fade
 * reaches, easing in (its square), so the sliver the edge cuts is all but gone; [across]: a row's left and right ends.
 * The layer is drawn again only as the list moves or a row takes the focus, and its fades are thin bands: nothing costs
 * anything per frame, over video too. A list's layer reaches [LIST_REACH] past its sides, so a row's bump is never cut. The player's panels, Música's, Ajustes' rail, the ficha's seasons.
 */
fun Modifier.fadingEdges(state: ScrollableState, edge: Dp = EDGE_FADE.dp, across: Boolean = false): Modifier = this
    // The layer cuts what leaves it: a list's reaches past its sides, the list itself where it stood
    .then(if (across) Modifier else Modifier.reachPast(LIST_REACH.dp, 0.dp))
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
    .then(if (across) Modifier else Modifier.padding(horizontal = LIST_REACH.dp))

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
    // The least it is asked to be goes on too: without it a pane's few rows, asked to fill it, stood in its middle
    val wide = Constraints(
        minWidth = if (constraints.minWidth > 0 && constraints.hasBoundedWidth) constraints.minWidth + 2 * x else constraints.minWidth,
        minHeight = if (constraints.minHeight > 0 && constraints.hasBoundedHeight) constraints.minHeight + top + foot else constraints.minHeight,
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * x else Constraints.Infinity,
        maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight + top + foot else Constraints.Infinity)
    val placeable = measurable.measure(wide)
    layout((placeable.width - 2 * x).coerceAtLeast(0), (placeable.height - top - foot).coerceAtLeast(0)) {
        placeable.place(-x, -top)
    }
}

/** What a focused chip or pill needs past it: the edge's bump (6 dp) and its zoom (4 % of its width, half to a side). */
const val BUMP_ROOM = 10

/**
 * What a list keeps past its sides ([fadingEdges]): its focused row's bump at an edge, its ring and its halo show whole there
 * (the household, 30 December 2026, of Ajustes: «el efecto rebote, el marco se recorta»).
 */
const val LIST_REACH = 24

/** How far a list fades into its edge ([fadingEdges]). */
const val EDGE_FADE = 36
/** The fade from the edge in, its square: the sliver the edge cuts all but gone, what follows coming into view smoothly. */
private val EDGE_EASE = arrayOf(0f to Color.Transparent, .25f to Color.Black.copy(alpha = .0625f), .5f to Color.Black.copy(alpha = .25f),
    .75f to Color.Black.copy(alpha = .5625f), 1f to Color.Black)
