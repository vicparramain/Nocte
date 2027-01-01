package com.nocte.tv.ui.look

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocte.tv.R

/**
 * What a search's field shows of Nocte's own listening (ui/VoiceInput.kt's ear, read through as it changes): whether it
 * listens ([on]), the words heard so far, what it asks until they come ([prompt]; null for Te escucho), the voice's
 * [level] for its bars, and whether they stand [still] (a stand-in's voice, the PC shots').
 */
interface FieldVoice {
    val on: Boolean
    val words: String
    val prompt: String?
    val level: Float
    val still: Boolean
}

/**
 * The search's field and keys, in board pixels: seven keys of [KEY_W] to a row with their gaps ([WIDTH]), the field
 * [FIELD_GAP] over them, and from the field's top to the foot of the keys' last row, [HEIGHT].
 */
object SearchPad {
    const val KEY_W = 68
    const val KEY_H = 64
    const val KEY_GAP = Gaps.KEYS
    const val WIDTH = 7 * KEY_W + 6 * KEY_GAP
    const val FIELD_H = com.nocte.tv.ui.look.FIELD_H
    const val FIELD_GAP = 28
    const val HEIGHT = FIELD_H + FIELD_GAP + 5 * KEY_H + 4 * KEY_GAP
    /** From the keys to the results at their right (Buscar's, Música's search): a focused card's growth clear of them. */
    const val RESULTS_GAP = 72
}

private val LETTERS = listOf("abcdefg", "hijklmn", "ñopqrst", "uvwxyz")
private val DIGITS = listOf("1234567", "890-'.,", "!?&:()/", "¿¡+#%@")
/** What a password or a sign-in may still ask for, and the letters with their accent. */
private val SIGNS = listOf("_*$=\"€;", "<>[]{}|", "\\^~`·ºª", "áéíóúü")
private val SEARCH_PAGES = listOf(LETTERS, DIGITS)
private val WRITE_PAGES = listOf(LETTERS, DIGITS, SIGNS)
/** A key's corners and the field's: the kit's, as the pills' and chips' beside them (the shape rule, 29 December 2026). */
private const val KEY_RADIUS = BUTTON_RADIUS

/**
 * A search's field and its keys, Buscar's and Música's (Vesper Home's search, SearchSheet.java, made for the sofa: the
 * household's keys since Kodyfin, Netflix's). The field, a faint capsule in [GlassField]'s hairline: the magnifier (the
 * mic when the words were [spoken]), the words on one line with their end in view as they outgrow it, the caret in the
 * accent, the [hint] while nothing is typed; while Nocte listens ([voice]), the voice's bars, what it asks, then the
 * words as they come. Nothing in it takes the focus. Under it the keys, Vesper Home's glass chips: four rows of letters
 * (123 their signs), then Voz (Parar while listening), Espacio, Borrar (its sign alone) and Borrar todo, in view as a key
 * (the household, 13 December 2026: the field's × went unseen).
 *
 * Each key is named for [key]'s modifier ("key:row.column" the same on both pages, so the focus stays where it is as they
 * change; "key:switch", "fn:voice", "fn:space", "fn:erase", "fn:clear"): a screen puts its requesters and its keys there.
 */
@Composable
fun SearchPad(query: String, hint: String, voice: FieldVoice, onType: (String) -> Unit, onErase: () -> Unit, onClear: () -> Unit,
              onVoice: () -> Unit, modifier: Modifier = Modifier, spoken: Boolean = false, key: (String) -> Modifier = { Modifier }) {
    Column(modifier.width(SearchPad.WIDTH.dp)) {
        SearchField(query, hint, voice, if (spoken) Icons.mic else Icons.search)
        Spacer(Modifier.height(SearchPad.FIELD_GAP.dp))
        KeyPad(onType, key, SEARCH_PAGES) {
            SearchKey(stringResource(if (voice.on) R.string.voice_stop else R.string.search_voice), WIDE, key("fn:voice"),
                icon = Icons.mic, small = true, onClick = onVoice)
            // One space between words: none before the first, none twice
            SearchKey(stringResource(R.string.search_space), WIDE, key("fn:space"), small = true) {
                if (query.isNotEmpty() && !query.endsWith(" ")) onType(" ")
            }
            SearchKey(stringResource(R.string.search_erase), SearchPad.KEY_W, key("fn:erase"), icon = Icons.erase, small = true,
                words = false, onClick = onErase)
            SearchKey(stringResource(R.string.search_clear), WIDE, key("fn:clear"), small = true, onClick = onClear)
        }
    }
}

/**
 * The TV's keyboard's field and keys (board 32, keyboard/WritePanel.kt): a search's, with every sign a password may ask for on a
 * third page, the letters in capitals with [upper], and Listo ([done], [doneIcon]) where a search has Borrar todo: held, Borrar
 * takes it all ([onClear]). A letter held is its capital. [secret]: the field shows dots alone, and Voz gives its place to the capitals ([onUpper]).
 */
@Composable
fun WritePad(text: String, hint: String, icon: ImageVector, voice: FieldVoice, onType: (String) -> Unit, onErase: () -> Unit,
             onClear: () -> Unit, onVoice: () -> Unit, onDone: () -> Unit, done: String, doneIcon: ImageVector?,
             modifier: Modifier = Modifier, secret: Boolean = false, upper: Boolean = false, onUpper: () -> Unit = {},
             numbers: Boolean = false, key: (String) -> Modifier = { Modifier }) {
    Column(modifier.width(SearchPad.WIDTH.dp)) {
        SearchField(if (secret) DOT.repeat(text.length) else text, hint, voice, icon)
        Spacer(Modifier.height(SearchPad.FIELD_GAP.dp))
        KeyPad(onType, key, WRITE_PAGES, upper, if (numbers) 1 else 0, held = true) {
            if (secret) SearchKey(stringResource(if (upper) R.string.search_letters else R.string.write_capitals), WIDE, key("fn:upper"),
                small = true, onClick = onUpper)
            else SearchKey(stringResource(if (voice.on) R.string.voice_stop else R.string.search_voice), WIDE, key("fn:voice"),
                icon = Icons.mic, small = true, onClick = onVoice)
            SearchKey(stringResource(R.string.search_space), WIDE, key("fn:space"), small = true) { onType(" ") }
            SearchKey(stringResource(R.string.search_erase), SearchPad.KEY_W, key("fn:erase"), icon = Icons.erase, small = true,
                words = false, onLongClick = onClear, onClick = onErase)
            SearchKey(done, WIDE, key("fn:done"), icon = doneIcon, small = true, onClick = onDone)
        }
    }
}

/** What stands for each letter of a password. */
private const val DOT = "\u2022"

/** Two keys and their gap: a word's. */
private const val WIDE = 2 * SearchPad.KEY_W + SearchPad.KEY_GAP

/**
 * The keys: the [pages] of four rows, the last row's last key going on to the next page by its name, over the [foot]'s own.
 * [upper]: the letters in capitals; [held]: a letter held is its capital; [first]: the page it opens on.
 */
@Composable
private fun KeyPad(onType: (String) -> Unit, key: (String) -> Modifier, pages: List<List<String>>, upper: Boolean = false, first: Int = 0,
                   held: Boolean = false, foot: @Composable RowScope.() -> Unit) {
    var page by remember(first) { mutableIntStateOf(first) }
    Column(verticalArrangement = Arrangement.spacedBy(SearchPad.KEY_GAP.dp)) {
        val rows = pages[page]
        rows.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(SearchPad.KEY_GAP.dp)) {
                row.forEachIndexed { column, char ->
                    key(rowIndex, column) {
                        val letter = if (upper) char.uppercase() else char.toString()
                        SearchKey(letter, SearchPad.KEY_W, key("key:$rowIndex.$column"),
                            onLongClick = if (held && char.isLetter()) ({ onType(char.uppercase()) }) else null) { onType(letter) }
                    }
                }
                if (rowIndex == rows.lastIndex) {
                    val next = (page + 1) % pages.size
                    SearchKey(when (next) { 0 -> stringResource(R.string.search_letters); 1 -> "123"; else -> "#+=" }, SearchPad.KEY_W,
                        key("key:switch"), small = true) { page = next }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SearchPad.KEY_GAP.dp), content = foot)
    }
}

/** The field's words, [GlassField]'s; the hint and what Nocte asks a little smaller where their room asks it. */
private val TYPED get() = inter(FIELD_WORDS, 560, Ink.full, line = 32)
private val FIELD_FIT = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = FIELD_WORDS.sp, stepSize = 1.sp)

@Composable
private fun SearchField(query: String, hint: String, voice: FieldVoice, icon: ImageVector) {
    val look = LocalLook.current
    Row(Modifier
        .size(SearchPad.WIDTH.dp, SearchPad.FIELD_H.dp)
        .glass(KEY_RADIUS.dp)
        // Listening, the field is the one at work: the focus's ring (board 14's .field.f)
        .drawBehind { if (voice.on) cinemaGlass(KEY_RADIUS.dp.toPx(), 1f, fill = false) }
        .padding(start = Space.S24.dp, end = Space.S16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (voice.on) VoiceBars(28.dp, Brisa.accent, { voice.level }, still = voice.still)
        else Icon(icon, Ink.mid, 28.dp)
        Spacer(Modifier.width(16.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            when {
                voice.on && voice.words.isEmpty() -> BasicText(voice.prompt ?: stringResource(R.string.voice_listening),
                    style = TYPED.copy(color = Ink.high), maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = FIELD_FIT)
                voice.on -> BasicText(voice.words, style = TYPED, maxLines = 1, overflow = TextOverflow.StartEllipsis)
                query.isEmpty() -> {
                    Caret(look)
                    Spacer(Modifier.width(6.dp))
                    BasicText(hint, style = TYPED.copy(color = Ink.low), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        autoSize = FIELD_FIT)
                }
                else -> {
                    BasicText(query, Modifier.weight(1f, fill = false), style = TYPED, maxLines = 1, overflow = TextOverflow.StartEllipsis)
                    Spacer(Modifier.width(3.dp))
                    Caret(look)
                }
            }
        }
    }
}

@Composable
private fun Caret(look: Look) {
    Spacer(Modifier.size(3.dp, 34.dp).background(Brisa.accent))
}

/** A key's letter, and a word's ([Type.chip]): readable at rest, whole with the focus. */
private val LETTER get() = inter(26, 640, Ink.full)
private val WORD get() = inter(21, 640, Ink.full)

/**
 * A key, the one glass (the status corner's, as every button); with the focus the piece's focus, its ring in the gap to the next, larger by no more than its gap allows, so it never covers the key beside
 * it (the user, 13 December 2026: Espacio, 10 % larger, covered the keys beside it). A letter at 26; [small], a word at 21
 * (Voz, Espacio, Borrar todo, 123), after its [icon] where it has one; without [words], the icon alone (Borrar's sign).
 */
@Composable
private fun SearchKey(label: String, width: Int, modifier: Modifier, icon: ImageVector? = null, small: Boolean = false,
                      words: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val glide = rememberFocusGlide()
    val p by glide
    Row(modifier
        .size(width.dp, SearchPad.KEY_H.dp)
        .semantics { contentDescription = label }
        .pressed(onClick, onLongClick) { glide.focus(it) }
        .graphicsLayer {
            focusRise(p, Grow.KEY)
        }
        .glass(KEY_RADIUS.dp)
        .drawBehind { cinemaGlass(KEY_RADIUS.dp.toPx(), p) },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        // Lit as they draw: a walk over the keys composes none again
        val ink = { Ink.full }
        if (icon != null) {
            Icon(icon, ink, if (words) 26.dp else 30.dp)
            if (words) Spacer(Modifier.width(10.dp))
        }
        if (words) BasicText(label, style = if (small) WORD else LETTER, maxLines = 1, color = { ink() })
    }
}
