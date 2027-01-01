package com.nocte.tv.player

import com.nocte.tv.ui.look.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nocte.tv.NocteApp
import com.nocte.tv.R
import com.nocte.tv.sonos.Eq
import com.nocte.tv.ui.label
import com.nocte.tv.ui.look.Toggle
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelSection
import com.nocte.tv.ui.soundbarNote

/**
 * Barra de sonido in Audio y subtítulos, under the audio tracks (Kodyfin's soundbar group): its name with the soundbar's
 * model, then Modo noche and Mejora de diálogos as the speaker has them, each flipped with OK, the switch moving at once and
 * the speaker following (sonos/Soundbar.kt). Shown while a Sonos soundbar is known and answered as the panel opened, decided
 * then, so rows never come or go under the focus; its values are read again as the panel opens. Without one, nothing at all.
 */
@Composable
internal fun SoundbarGroup() {
    val context = LocalContext.current
    val soundbar = remember { NocteApp.of(context).soundbar }
    val state by soundbar.state.collectAsState()
    val shown = remember { soundbar.state.value.let { it.known && it.answers } }
    if (!shown) return
    LaunchedEffect(Unit) { soundbar.refresh() }
    VideoPanelSection(if (state.model.isEmpty()) stringResource(R.string.player_soundbar)
        else stringResource(R.string.player_soundbar_model, state.model))
    for (eq in Eq.entries) {
        VideoPanelRow(stringResource(eq.label()), { soundbar.flip(eq) }, line = soundbarNote(eq, state), lines = 2,
            icon = if (eq == Eq.NIGHT) Icons.moon else Icons.mic) { Toggle(state.value(eq) == true) }
    }
}
