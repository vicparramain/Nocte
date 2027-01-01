package com.nocte.tv.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Vesper Home's details card and the pieces of its sheets that the kit (Cinema.kt) has not (github.com/KC900/vesper-home:
 * Copyright (c) 2026 Horizon Home Kit contributors and Vesper Home contributors, MIT licence,
 * assets/licenses/VesperHome-MIT.txt). Its sizes are its dp on a 960-wide screen, twice them here on the Board's 1920; they
 * come from its DetailsSheet: the card, its ground, art, veil and rim, the back pill, the cast's faces, More Like This's
 * small posters, and the wide tiles a title's page adds under them (its episodes, its saga) in the same pieces' manner.
 */

/** The card in the middle of the screen that a title's page and a person's are (DetailsSheet's card), on the Board. */
object DetailsCard {
    /** 82 % of the screen's width and 438 dp high, in the middle. */
    const val W = 1574
    const val H = 876
    const val RADIUS = 44
    /** Its pages' padding (its title page's 28, 22, 28, 20 dp). */
    const val PAD_X = 56
    const val PAD_TOP = 44
    const val PAD_BOTTOM = 40
    const val INNER_W = W - 2 * PAD_X
    val shape = RoundedCornerShape(RADIUS.dp)
}

/**
 * A title's page and a person's, the whole screen (the household, 13 December 2026: the card in the middle «se come
 * espacio útil»): their words at the gutter over the artwork and Inicio's shade, their rows from edge to edge, the first
 * card at the gutter as every page's (look.md, rule 4). Below the head's top nothing of the top bar: a page has none.
 */
object DetailsPage {
    const val W = PageGrid.W
    const val H = PageGrid.H
    /** The gutter: every page's ([PageGrid.GUTTER]). */
    const val PAD_X = PageGrid.GUTTER
    /** Where a page's words start, and what it keeps clear at its foot ([PageGrid.TOP], [PageGrid.BOTTOM]). */
    const val PAD_TOP = PageGrid.TOP
    const val PAD_BOTTOM = PageGrid.BOTTOM
    const val INNER_W = W - 2 * PAD_X
    /** How far the page moves before its ground is as deep as it goes ([DetailsPageFrame]). */
    const val DEEP_AT = 540
    /** The theme's ground over the artwork at the deepest, past Inicio's shade: rows read over any picture. */
    const val DEEP = .62f
}

/** A page's two baked layers in its theme: its shade ([pageShade]) and the band over its top margin ([pageTop]). */
class PageShade(val shade: ImageBitmap, val top: ImageBitmap)

/** The pages' shades as baked, a theme's once. */
private object PageShades {
    private val made = HashMap<String, PageShade>()

    @Synchronized
    fun ready(look: Look): PageShade? = made[look.key]

    @Synchronized
    fun forget() = made.clear()

    fun make(look: Look): PageShade = PageShade(pageShade(look), pageTop(look)).also { synchronized(this) { made[look.key] = it } }
}

/**
 * A cold start's pages, for the PC's shots (shots.py --cold): no theme's shade baked yet, as when Nocte has just started,
 * so a page's first frames come before its shade, as on the TV.
 */
internal fun forgetPageShades() {
    PageShades.forget()
    forgetPageBakes()
}

/**
 * A page's shade in [look] ([DetailsPageFrame]): in the page's first frame once a theme's has been baked, else baked off
 * the main thread and null until then. A page draws nothing while it is null (its host's fade has barely begun), so its
 * artwork never shows a frame without its shade, brightening the screen as the shade lands a frame later.
 */
@Composable
fun rememberPageShade(look: Look): PageShade? {
    val made by produceState(PageShades.ready(look), look) {
        value = PageShades.ready(look) ?: withContext(Dispatchers.Default) { PageShades.make(look) }
    }
    return made
}

/**
 * A title's page or a person's over the screen, the artwork under it the caller's: a page's [shade] ([pageShade], Inicio's
 * with its left deeper for the words, one baked layer: [rememberPageShade]), then the theme's ground deeper as the page
 * moves down to what lies under its first view ([moved], its column's move in pixels), so its rows read over any picture;
 * [content] over them, and over the top margin, once the page has moved, the ground fading out what went up ([pageTop]).
 * The page's host fades it all in as one (MainActivity's PageHost): the shade with the artwork, the screen dimming as OK
 * opens the page. The words wait until the page is [ready] (what it shows has come): ready as it opens, they come in the
 * host's one fade; ready later, they fade in where they stand ([Motion.fade]), never rising nor fading twice.
 */
@Composable
fun DetailsPageFrame(shade: PageShade?, moved: () -> Int, modifier: Modifier = Modifier, ready: Boolean = true,
                     content: @Composable BoxScope.() -> Unit) {
    val look = LocalLook.current
    val opened = remember { Animatable(if (ready) 1f else 0f) }
    LaunchedEffect(ready) { if (ready) opened.animateTo(1f, Motion.fade()) }
    // Each fade on its pieces' own draws, never a full-screen buffer while it runs: the ground and the top's shade are one
    // draw each; the words fade as the page's host does (PageHost: the bench's "pagefade" off brings the buffer back)
    Box(modifier.fillMaxSize()) {
        shade?.let { ScreenLayer(it.shade) }
        Spacer(Modifier.fillMaxSize().graphicsLayer {
            alpha = DetailsPage.DEEP * (moved() / DetailsPage.DEEP_AT.dp.toPx()).coerceIn(0f, 1f)
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }.background(look.ground))
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = opened.value
            compositingStrategy = pageFade
        }) { content() }
        shade?.let {
            Image(it.top, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier
                .fillMaxWidth()
                .height(DetailsPage.PAD_TOP.dp)
                .graphicsLayer {
                    alpha = (moved() / DetailsPage.PAD_TOP.dp.toPx()).coerceIn(0f, 1f)
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                })
        }
    }
}

/**
 * A part of a page that may come after the page has shown (a pill once the page's marks are known, Ver tráiler, the
 * director's pill, a row once Jellyfin answers): come with the page's words ([shown] false as it is first composed), it
 * shows in their one fade; come after them, it fades in where it stands ([Appear]), never moving what is already there.
 */
@Composable
fun PagePart(shown: Boolean, content: @Composable () -> Unit) {
    val late = remember { shown }
    if (late) Appear(content = content) else content()
}

/**
 * The page's column to [to] (look.md, rule 4: it moves only as the focus goes to a part the screen cuts), as Inicio's
 * shelves glide from row to row: one decelerating move ([Motion.glide]) from wherever it is, so a key pressed again takes
 * the move on at its speed rather than from rest; at once with Menos animaciones.
 */
suspend fun ScrollState.glideTo(to: Int) {
    if (value != to) animateScrollTo(to, Motion.glide())
}

/**
 * What lies under a details card's first view shows at the card's foot when this much of it would (its heading and the
 * top of its pictures); less would be a sliver, a heading over pictures cut through, hidden there while the focus is above.
 */
const val PEEK_LEAST = 120

/**
 * What a card's foot needs free under what its first view shows, for the caption that says what lies under it ("↓ …",
 * Vesper Home's dock caption, 8 over the card's edge): with less, the caption would read as one more line of the row.
 */
const val CAPTION_ROOM = 64

/** How much of what lies [gap] under a card page's head [head] high shows at the card's foot ([card]) in its first view. */
fun peekUnder(head: Int, gap: Int, card: Int): Int = card - head - gap

/**
 * A details card's page in its column, which only the page moves ([scroll]): its [head], the card's first view (the words,
 * and the rows that follow them at the section's gap, never pushed down to the card's foot), then [under] what lies under
 * it, [gap] after the head, drawn at [underAlpha] (a sliver of it at the card's foot hides: [PEEK_LEAST]), then the card's
 * height more, room to move the column up by. [to] is where the focus puts the column: a held key keeps to its pace there ([heldWaits]).
 */
@Composable
fun CardPage(scroll: ScrollState, to: () -> Int, gap: Dp, underAlpha: () -> Float, head: @Composable () -> Unit, under: @Composable () -> Unit) {
    Layout({
        Box { head() }
        Box { under() }
    }, Modifier.fillMaxSize().heldWaits { (to() - scroll.value).toFloat() }.verticalScroll(scroll, enabled = false)) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val top = measurables[0].measure(loose)
        val below = measurables[1].measure(loose)
        val at = top.height + if (below.height > 0) gap.roundToPx() else 0
        layout(constraints.maxWidth, at + below.height + DetailsPage.H.dp.roundToPx()) {
            top.place(0, 0)
            below.placeWithLayer(0, at) { alpha = underAlpha() }
        }
    }
}


/** OK on a piece, and its long press when it has one; [onFocus] hears the focus come and go (the kit's own); it bumps at an edge. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.press(onClick: () -> Unit, onLongClick: (() -> Unit)?, onFocus: (Boolean) -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return bumps().onFocusChanged { onFocus(it.isFocused) }.then(
        if (onLongClick == null) Modifier.clickable(source, null, onClick = onClick)
        else Modifier.combinedClickable(source, null, onLongClick = onLongClick, onClick = onClick),
    )
}

/**
 * What a focused pill does, under it while it has the focus (the dock's caption, there under each pill): Seguir con's
 * episode, Ponme al día's promise. It takes no room, neither under the pills nor beside its own (the pills after it stay
 * where they are); it starts under the pill's own edge and runs right, cut short past [NOTE_W], never out of the card.
 */
@Composable
fun BoxScope.PillNote(text: String, p: () -> Float) {
    BasicText(text, Modifier
        .align(Alignment.TopStart)
        .layout { measurable, _ ->
            val note = measurable.measure(Constraints(maxWidth = NOTE_W.dp.roundToPx()))
            layout(0, 0) { note.placeRelative(0, 84.dp.roundToPx()) }
        }
        .graphicsLayer {
            alpha = p()
            compositingStrategy = pageFade
        },
        style = NOTE_STYLE, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** What a focused pill says under it ([PillNote]): the text's tone, over the artwork's shadow. */
private val NOTE_STYLE get() = inter(20, 650, Ink.high)

/** A pill's note at its longest: half the card's inside, so a note from its middle pill still ends inside it. */
private const val NOTE_W = DetailsCard.INNER_W / 2

/**
 * An [ActionPill] whose [note] shows under it while it has the focus (Ponme al día: how far it tells); [on] a mark given
 * (Mi lista, Vista, a rating), [onFocused] its focus coming and going.
 */
@Composable
fun NotedActionPill(label: String, icon: ImageVector?, note: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
                    primary: Boolean = false, on: Boolean = false, onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    Box(modifier) {
        ActionPill(label, icon, onClick, primary = primary, on = on, onFocused = { p.focus(it); onFocused(it) })
        if (note != null) PillNote(note) { p.value }
    }
}

/**
 * Under a face in a row: the gap over its name, the name's line, the part's line, what the words' first and last lines
 * keep of the font's own top and foot ([whole]), and how much wider than the face they may run.
 */
private const val CAST_WORDS_GAP = 20
/** How much lower the words stand under a focused face (the board's 20 to 30). */
private const val CAST_LIT_DROP = 22
private const val CAST_NAME_H = 28
private const val CAST_PART_H = 26
private const val CAST_WORDS_WHOLE = 6
private const val CAST_WORDS_OVER = 24

/** Someone in a row from their face's top to their part's foot: the face, two lines of name and one of part. */
val CAST_FACE_H = CardShape.PERSON.h + CAST_WORDS_GAP + 2 * CAST_NAME_H + CAST_PART_H + CAST_WORDS_WHOLE

/**
 * Words under a face or a tile, cut short ("…"), keep their letters whole: Compose clips cut words to their box, and the
 * kit's lines are shorter than the face's own, so the tails of g, p, q and y went. Their first and last lines keep the
 * font's own top and foot.
 */
private fun TextStyle.whole() = copy(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both))

/**
 * Someone of Top Cast (DetailsSheet.castAvatar) at the size of someone in a row ([CardShape.PERSON], Buscar's people
 * too): their face in its circle, 6 % larger with the ring round it as it takes the focus ([LiftCard]); their name under
 * it (in the accent while focused, in two lines rather than cut) and their part. Their [photo], asked for at [photoSize]
 * and framed on the face, fills the circle; without one, their monogram ([PersonPhoto] both, as everywhere someone
 * shows). The household, 13 December 2026, found Vesper Home's 80 small, then this sheet's 96 too. [card] goes on the
 * face, which takes the focus (a row's RowFocus.card).
 */
@Composable
fun CastFace(name: String, part: String?, photo: String?, photoSize: Int, onClick: () -> Unit,
             modifier: Modifier = Modifier, card: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    val glide = rememberFocusGlide()
    val p by glide
    val shape = CardShape.PERSON
    Column(modifier
        // Over its neighbours while it has the focus, its zoom and ring with it
        .onTopWhileFocused(glide)
        .onFocusChanged {
            if (it.hasFocus != glide.focused) {
                glide.focus(it.hasFocus)
                onFocused(it.hasFocus)
            }
        }
        .width(shape.w.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LiftCard(shape, onClick = onClick, modifier = card, art = { art -> PersonPhoto(photo, name, photoSize, photoSize, art) })
        Spacer(Modifier.height(CAST_WORDS_GAP.dp))
        // Brisa's person (board 20): the name in the first tone, the part in the third, the second with the focus; both a
        // little lower as the face grows, over its shadow. Lit as they draw: a press along the cast composes no face again
        BasicText(name, Modifier.requiredWidth((shape.w + CAST_WORDS_OVER).dp).zIndex(2f)
            .graphicsLayer { translationY = CAST_LIT_DROP.dp.toPx() * p },
            style = Type.cardName.copy(textAlign = TextAlign.Center).whole(), maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = { Ink.full })
        if (part != null) {
            BasicText(part, Modifier.requiredWidth((shape.w + CAST_WORDS_OVER).dp).zIndex(2f)
                .graphicsLayer { translationY = CAST_LIT_DROP.dp.toPx() * p },
                style = Type.cardLine.copy(textAlign = TextAlign.Center).whole(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = { lerp(Ink.mid, Ink.high, p) })
        }
    }
}
