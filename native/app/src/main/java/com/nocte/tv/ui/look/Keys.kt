package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * The remote's keys as a screen tells them, one piece for the whole app (Brisa's .hint and .kc; boards 14, 15, 22, 26 and
 * 27): each key a small cap, an arrow its icon in a cap of its own, then what it does. Written as the strings have them
 * («OK Pausar · ← → Pasar · Mantén OK Más opciones · Atrás Salir»). [KeyCaps] alone where a surface already holds them (a
 * note, a dialog, a panel, a sheet, a story), [KeyHint] in a strip of its own at a page's foot.
 */

/** A pair of a key hint: the keys («←», «→»), what they do («Pasar») and what comes before them ([lead]: «Mantén»). */
internal data class KeyPair(val keys: List<String>, val word: String, val lead: String = "")

/** The pairs of a hint: the keys that begin each part, held where it says so, and its word; a part that names no key is its words alone. */
internal fun keyPairs(text: String): List<KeyPair> = text.split(SEPARATOR).filter { it.isNotBlank() }.map { part ->
    val words = part.trim().split(' ')
    // «Mantén Inicio»: the remote's Home key is one only where it is held (Inicio is a place too)
    if (words[0] in HOLD && words.size > 1 && (isKey(words[1]) || words[1] in HOME)) {
        KeyPair(listOf(words[1]), words.drop(2).joinToString(" "), words[0])
    } else {
        val keys = words.takeWhile(::isKey)
        KeyPair(keys, words.drop(keys.size).joinToString(" "))
    }
}

private fun isKey(word: String) = word in KEY_NAMES || word in KEY_ICONS

/** The remote's keys a hint names by their word, Spanish and English; its arrows are [KEY_ICONS]. */
private val KEY_NAMES = setOf("OK", "PS", "Atrás", "Back", "Menú", "Menu", "Flechas", "Arrows")
private val HOME = setOf("Inicio", "Home")
private val HOLD = setOf("Mantén", "Hold")
private val KEY_ICONS = mapOf("\u2190" to Icons.arrowLeft, "\u2192" to Icons.arrowRight, "\u2191" to Icons.arrowUp,
    "\u2193" to Icons.arrowDown)

/**
 * The keys a page takes (Brisa's .hint, flat). [look] whose caps they are (a story's and a video's are the night's in both
 * variants, as their ground is), [words] the tone of their words. Where they do not fit on a line (a narrow panel) the pairs
 * go on under it, each whole. [centred]: a panel's foot, its lines in the middle of it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyCaps(text: String, modifier: Modifier = Modifier, look: Look = LocalLook.current, words: Color = look.body,
            centred: Boolean = false) {
    // Words that name no key are one line as they are written, their dot kept
    val pairs = remember(text) { if (namesKeys(text)) keyPairs(text) else listOf(KeyPair(emptyList(), text)) }
    FlowRow(modifier.heightIn(min = HINT_H.dp),
        Arrangement.spacedBy(PAIRS_GAP.dp, if (centred) Alignment.CenterHorizontally else Alignment.Start),
        Arrangement.spacedBy(LINES_GAP.dp, Alignment.CenterVertically)) {
        for (pair in pairs) Row(Modifier.heightIn(min = CAP_H.dp), Arrangement.spacedBy(KEYS_GAP.dp), Alignment.CenterVertically) {
            if (pair.lead.isNotEmpty()) BasicText(pair.lead, style = Type.hint, color = { words }, maxLines = 1)
            for (name in pair.keys) KeyCap(name, look)
            if (pair.word.isNotEmpty()) BasicText(pair.word, style = Type.hint, color = { words }, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The keys a screen takes in a strip of their own (Brisa's .hint: 52 high, corners 12, a piece's surface), at a page's foot or over a video. */
@Composable
fun KeyHint(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) =
    Row(modifier.glass(GLASS_RADIUS.dp).padding(horizontal = Space.S16.dp),
        Arrangement.spacedBy(KEYS_GAP.dp), Alignment.CenterVertically) {
        if (icon != null) Icon(icon, Brisa.look.body, KIND_ICON.dp)
        KeyCaps(text)
    }

/**
 * What a row or a menu's line says at its right: its words, or the keys it takes as their caps where it names some («← → en
 * la fila»).
 */
@Composable
fun HintText(text: String, modifier: Modifier = Modifier, style: TextStyle = Type.rowNote) {
    if (namesKeys(text)) KeyCaps(text, modifier)
    else BasicText(text, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Whether [text] names a key of the remote's ([keyPairs]). */
internal fun namesKeys(text: String): Boolean = keyPairs(text).any { it.keys.isNotEmpty() }

/** A key hint's height, and its first cap's room. */
const val HINT_H = 52
/** What the hint tells of, before its words (a pause). */
private const val KIND_ICON = 22

/** A key's cap (Brisa's .kc): its name, or its arrow, on the raised fill, a darker line along its foot. */
@Composable
private fun KeyCap(name: String, look: Look) {
    val icon = KEY_ICONS[name]
    val style = remember(look) { inter(19, 780, look.text, tracking = .02f) }
    Box(Modifier
        .defaultMinSize(minWidth = CAP_W.dp)
        .height(CAP_H.dp)
        .drawWithCache {
            val r = CAP_RADIUS.dp.toPx()
            val hair = 1.dp.toPx()
            val foot = edgePath(size, r, Edge.BOTTOM, 2.dp.toPx())
            val inner = Size(size.width - hair, size.height - hair)
            onDrawBehind {
                drawRoundRect(if (look.light) CAP_DAY else look.raised, cornerRadius = CornerRadius(r))
                drawPath(foot, CAP_FOOT)
                drawRoundRect(look.edge, topLeft = Offset(hair / 2, hair / 2), size = inner,
                    cornerRadius = CornerRadius(r - hair / 2), style = Stroke(hair))
            }
        }
        .padding(horizontal = CAP_SIDE.dp), Alignment.Center) {
        if (icon != null) Icon(icon, look.text, CAP_ICON.dp) else BasicText(name, style = style, maxLines = 1)
    }
}

private const val CAP_W = 38
private const val CAP_H = 34
/** Brisa's 9 at a cap's sides, less the pixel Compose leaves round a word's own box. */
private const val CAP_SIDE = 8
private const val CAP_RADIUS = 8
private const val CAP_ICON = 20
private val CAP_DAY = Color(0xFFEDF0F4)
private val CAP_FOOT = Color(0x38000000)
/** Between a key and its word, and between two pairs. */
private const val KEYS_GAP = 12
private const val PAIRS_GAP = 34
/** Between two lines of pairs. */
private const val LINES_GAP = 10
