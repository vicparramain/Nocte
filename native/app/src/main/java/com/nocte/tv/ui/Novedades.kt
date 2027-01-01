package com.nocte.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nocte.tv.R
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.WarmLight
import com.nocte.tv.ui.look.edgeBumps
import com.nocte.tv.update.Notes
import com.nocte.tv.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Inicio first, a moment before the notice: it comes over a screen already whole. */
private const val SETTLE_MS = 1_500L

/**
 * Nocte's notices of its updates (update/Updater.kt), over Inicio once it is whole ([free]: nothing playing, no page, no
 * wizard over it), in a window of their own that takes the keys while they show, as the reminders' do: Novedades, once
 * after an update, with what changed; and the shared Nocte's, once a version, when the version downloaded waits for the
 * household's OK (Android asks).
 */
@Composable
internal fun NovedadesHost(free: Boolean) {
    val context = LocalContext.current
    val version by Updater.novedades.collectAsState()
    val asking by Updater.asking.collectAsState()
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(free) {
        settled = false
        if (!free) return@LaunchedEffect
        delay(SETTLE_MS)
        settled = true
    }
    if (!free || !settled) return
    val news = version
    val waiting = asking
    when {
        news != null -> key("news", news) {
            var notes by remember { mutableStateOf<String?>(null) }
            var read by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                notes = withContext(Dispatchers.IO) { Updater.notes(context, news) }
                read = true
            }
            if (read) Notice(onDismiss = { Updater.novedadesSeen(context) }) {
                NovedadesDialog(news, notes, onClose = { Updater.novedadesSeen(context) })
            }
        }
        waiting != null -> key("ready", waiting) {
            Notice(onDismiss = { Updater.askingSeen(context, waiting) }) {
                ReadyDialog(waiting, onInstall = { Updater.installNow(context) }, onClose = { Updater.askingSeen(context, waiting) })
            }
        }
    }
}

/** A notice's window: its own root, which takes the keys and bumps at its ends. */
@Composable
private fun Notice(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Popup(properties = PopupProperties(focusable = true, dismissOnBackPress = false, dismissOnClickOutside = false,
        clippingEnabled = false), onDismissRequest = onDismiss) {
        Board {
            Box(Modifier.edgeBumps()) {
                content()
                WarmLight(free = true)
            }
        }
    }
}

/**
 * Novedades: a version's notes as the household reads them ([Notes.lines]), whole, in the kit's dialog (Inicio's once after
 * an update, Ajustes' again), Entendido to close; without notes, the version it is.
 */
@Composable
internal fun NovedadesDialog(version: String, notes: String?, onClose: () -> Unit) {
    val lines = remember(notes) { notes?.let { Notes.lines(it) }.orEmpty() }
    NoticeDialog(stringResource(R.string.novedades_title, version), lines.ifEmpty { listOf(stringResource(R.string.novedades_none, version)) },
        onClose)
}

/** A notice that only tells: the kit's dialog, its [lines] (a blank one a little room) and one button, Entendido. */
@Composable
private fun NoticeDialog(title: String, lines: List<String>, onClose: () -> Unit) {
    val button = remember { FocusRequester() }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { button.requestFocus() }
    }
    GlassDialog(title, emptyList(), focusAt = 0, onPick = {}, onClose = onClose, closing = closing, body = {
        Column {
            for (line in lines) {
                if (line.isEmpty()) Spacer(Modifier.height(Space.S12.dp))
                else BasicText(line, Modifier.padding(bottom = Space.S4.dp), style = Type.emptyLine)
            }
            ActionPill(stringResource(R.string.novedades_ok), Icons.tick, { closing = true },
                Modifier.padding(top = Space.S28.dp).focusRequester(button), primary = true)
        }
    })
}

/**
 * The shared Nocte's notice on Inicio, once a version: the version downloaded waits for the household, as Android asks
 * before it installs it (Instalar ahora, then Android's own question), or «Instalar apps desconocidas» is not allowed yet
 * (Ajustes › Actualizaciones says how).
 */
@Composable
internal fun ReadyDialog(version: String, onInstall: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val may = remember { Updater.mayInstall(context) }
    val title = stringResource(R.string.novedades_ready_title, version)
    if (!may) {
        NoticeDialog(title, listOf(stringResource(R.string.novedades_ready_permission)), onClose)
        return
    }
    val picked = remember { booleanArrayOf(false) }
    GlassDialog(title, listOf(DialogChoice(stringResource(R.string.updates_install_now), icon = Icons.update),
        DialogChoice(stringResource(R.string.novedades_ready_later), icon = Icons.clock)), focusAt = 0,
        onPick = { index -> picked[0] = index == 0 },
        onClose = {
            onClose()
            if (picked[0]) onInstall()
        },
        sub = stringResource(R.string.novedades_ready_asking))
}
