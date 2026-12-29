package com.nocte.tv.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.sonos.Eq
import com.nocte.tv.ui.label
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Toggle
import com.nocte.tv.ui.soundbarNote

/**
 * Barra de sonido in Audio y subtítulos (docs/redesign: ReproductorAudio, under the audio tracks; Kodyfin's soundbar
 * group): its heading with the soundbar's icon and model, then Modo noche and Mejora de diálogos as the speaker has them,
 * each flipped with OK, the switch moving at once and the speaker following (sonos/Soundbar.kt). Shown while a Sonos
 * soundbar is known and answered as the panel opened, decided then, so rows never come or go under the focus; its values
 * are read again as the panel opens. Without one, nothing at all.
 */
@Composable
internal fun SoundbarGroup() {
    val context = LocalContext.current
    val soundbar = remember { NocteApp.of(context).soundbar }
    val state by soundbar.state.collectAsState()
    val shown = remember { soundbar.state.value.let { it.known && it.answers } }
    if (!shown) return
    LaunchedEffect(Unit) { soundbar.refresh() }
    // As PanelGroup's heading (28 px over it, sentence case in the quiet tone), the soundbar's icon before it
    Row(Modifier.padding(start = VideoSheet.INSET.dp, top = PlayerGrid.BLOCK.dp, bottom = PlayerGrid.TIGHT.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.soundbar, Look.Dark.meta, size = 22.dp)
        Spacer(Modifier.width(ICON_WORDS.dp))
        val head = if (state.model.isEmpty()) stringResource(R.string.player_soundbar)
            else stringResource(R.string.player_soundbar_model, state.model)
        Caps(head, 20, Look.Dark.meta)
    }
    Column(Modifier.fillMaxWidth()) {
        for (eq in Eq.entries) {
            SoundbarRow(stringResource(eq.label()), soundbarNote(eq, state), state.value(eq) == true) { soundbar.flip(eq) }
        }
    }
}

/** A switch's row, as Ajustes' ([PanelListRow]): its name and what it does, and at its right the switch OK flips ([Toggle]). */
@Composable
private fun SoundbarRow(name: String, note: String, on: Boolean, onClick: () -> Unit) {
    PanelListRow(name, onClick, line = note) { Toggle(on) }
}
