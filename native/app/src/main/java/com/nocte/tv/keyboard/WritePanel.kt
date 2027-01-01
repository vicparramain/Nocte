package com.nocte.tv.keyboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.Suggestion
import com.nocte.tv.ui.look.FieldVoice
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyCaps
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.SearchPad
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoPanel
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoPanelWords
import com.nocte.tv.ui.look.WritePad
import com.nocte.tv.ui.look.panelShade
import com.nocte.tv.ui.look.rememberSettling
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.collectLatest

/** What the keyboard shows, read where it is drawn. */
@Stable
class Writing {
    /** Whose field it is, by its name on the TV. */
    var app by mutableStateOf("")
    var field by mutableStateOf(KeyField())
    /** The field's words, up to its caret. */
    var text by mutableStateOf("")
    var titles by mutableStateOf<List<String>>(emptyList())
    /** The focus is among them: none changes under it. */
    var choosing = false
    /** The letters in capitals: a password's own key, or where the app asks for them (a name's first letter). */
    var upper by mutableStateOf(false)
    var open by mutableStateOf(false)
    /** The field it opened for: another one, and the focus starts again at its first key. */
    var turn by mutableIntStateOf(0)
}

/** What the keys do in the app's field (NocteKeyboard); nothing beyond it in the shots. */
interface WriteKeys {
    fun type(text: String)
    fun erase()
    fun clear()
    /** One of the household's titles, in place of what was written. */
    fun take(title: String)
    fun capitals()
    fun voice()
    fun done()
}

/**
 * Nocte's own keyboard over another app (docs/brisa: teclado; the household, 30 December 2026): Panel rápido's piece at the
 * right, with whose field it is, its words, Buscar's own keys in their order, and under them the household's titles that begin
 * so, to take whole. It settles over the app as every panel does ([com.nocte.tv.ui.look.Settles]). The app stays in sight at its left. A password has none of it: dots, no voice, no titles.
 */
@Composable
internal fun WritePanel(now: Writing, voice: FieldVoice, keys: WriteKeys) {
    // It goes at once with Android's window: only its coming is seen
    if (!now.open) return
    val settling = rememberSettling()
    var inside by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().onFocusChanged { inside = it.hasFocus }.panelShade { settling.shown }) {
        VideoPanel(Modifier.align(Alignment.CenterEnd), width = PANEL_W, settling = settling, dims = false) {
            key(now.turn) { Written(now, voice, keys) { inside } }
        }
    }
}

@Composable
private fun ColumnScope.Written(now: Writing, voice: FieldVoice, keys: WriteKeys, inside: () -> Boolean) {
    val places = remember { HashMap<String, FocusRequester>() }
    fun place(name: String) = places.getOrPut(name) { FocusRequester() }
    // Asked until it is there: a field opened right after another asked before Android's window could hold the focus, no key had it
    // and OK wrote nothing (seen on the TV, 31 December 2026)
    LaunchedEffect(Unit) {
        snapshotFlow(inside).collectLatest { there ->
            while (!there) {
                runCatching { place(FIRST).requestFocus() }
                awaitFrame()
            }
        }
    }
    val field = now.field
    var erasing by remember { mutableStateOf(false) }
    VideoPanelTitle(stringResource(R.string.write_title), note = stringResource(R.string.write_in, now.app))
    Spacer(Modifier.padding(top = Space.S20.dp))
    WritePad(now.text, stringResource(R.string.write_hint), if (field.secret) Icons.eye else if (field.finish == Finish.SEARCH) Icons.search else Icons.edit,
        voice, keys::type, keys::erase, keys::clear, keys::voice, keys::done, stringResource(when (field.finish) {
            Finish.SEARCH -> R.string.write_search
            Finish.NEXT -> R.string.write_next
            Finish.DONE -> R.string.write_done
        }), when (field.finish) {
            Finish.SEARCH -> Icons.search
            // A long word: alone in its key
            Finish.NEXT -> null
            Finish.DONE -> Icons.tick
        }, Modifier.padding(start = VideoGrid.PANEL_WORDS.dp),
        secret = field.secret, upper = now.upper, onUpper = keys::capitals, numbers = field.numbers) {
            Modifier.focusRequester(place(it)).then(if (it == ERASE) Modifier.onFocusChanged { on -> erasing = on.isFocused } else Modifier)
        }
    if (field.secret) {
        RowHeading(stringResource(R.string.write_password), Modifier.padding(start = VideoGrid.PANEL_WORDS.dp, top = Space.S28.dp))
        VideoPanelWords(stringResource(R.string.write_password_note), Modifier.padding(horizontal = VideoGrid.PANEL_PAD.dp), Type.note)
    } else if (now.titles.isNotEmpty()) {
        Column(Modifier.padding(start = VideoGrid.PANEL_WORDS.dp, top = Space.S28.dp, end = VideoGrid.PANEL_WORDS.dp)) {
            RowHeading(stringResource(R.string.search_suggestions))
            Column(Modifier.onFocusChanged { now.choosing = it.hasFocus }, Arrangement.spacedBy(SearchPad.KEY_GAP.dp)) {
                now.titles.forEach { title ->
                    key(title) {
                        Suggestion(title, Icons.film, Modifier, inset = true) {
                            // Its row goes with it: the focus waits on what comes next
                            runCatching { place(DONE).requestFocus() }
                            keys.take(title)
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.weight(1f))
    KeyCaps(stringResource(if (erasing) R.string.write_keys_erase else if (field.finish == Finish.SEARCH || field.secret) R.string.write_keys
        else R.string.write_keys_capital), Modifier.padding(start = VideoGrid.PANEL_WORDS.dp, bottom = Space.S28.dp))
}

/** The panel: Buscar's keys, with a panel's own room at their sides. */
private const val PANEL_W = SearchPad.WIDTH + 2 * VideoGrid.PANEL_WORDS
/** Where the focus starts, and where it waits once a title is taken. */
private const val FIRST = "key:0.0"
private const val DONE = "fn:done"
private const val ERASE = "fn:erase"
