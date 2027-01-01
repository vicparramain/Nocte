package com.nocte.tv.ui

import com.nocte.tv.ui.look.LocalSettingsBar
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.text.Cue
import com.nocte.tv.R
import com.nocte.tv.player.PlaySettings
import com.nocte.tv.player.SubtitleColor
import com.nocte.tv.player.SubtitleEdge
import com.nocte.tv.player.SubtitleLayer
import com.nocte.tv.player.SubtitleLook
import com.nocte.tv.player.SubtitlePlace
import com.nocte.tv.player.SubtitleSize
import com.nocte.tv.ui.look.corners
import com.nocte.tv.ui.look.fadesWhole
import com.nocte.tv.ui.look.subtitleStill
import com.nocte.tv.ui.look.ChoiceLine
import com.nocte.tv.ui.look.ChoiceWord
import com.nocte.tv.ui.look.KeysFoot
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PaneHeader
import com.nocte.tv.ui.look.SettingsSheet
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.helps
import com.nocte.tv.ui.look.settingsSheet
import kotlinx.coroutines.android.awaitFrame

/** The sample's frame on the page, in the board's pixels: the foot of a 1080p picture, at its true size. */
private const val SAMPLE_W = 1584
private const val SAMPLE_H = 340
/** The panel's inside: the sample's margin and the rows'. */
private const val INSET = Space.S40

/** Each row's choices with their words, in the order the page lists them. */
private val SIZES = listOf(SubtitleSize.SMALL to R.string.size_small, SubtitleSize.NORMAL to R.string.size_normal,
    SubtitleSize.LARGE to R.string.size_large, SubtitleSize.HUGE to R.string.size_huge)
private val COLORS = listOf(SubtitleColor.WHITE to R.string.color_white, SubtitleColor.YELLOW to R.string.color_yellow)
private val EDGES = listOf(SubtitleEdge.OUTLINE to R.string.edge_outline, SubtitleEdge.SHADOW to R.string.edge_shadow,
    SubtitleEdge.BAND to R.string.edge_band, SubtitleEdge.THICK to R.string.edge_thick)
private val PLACES = listOf(SubtitlePlace.NORMAL to R.string.place_normal, SubtitlePlace.HIGHER to R.string.place_higher)

/** What Reproducción's row says of the look: "Normal · Blanco · Contorno y sombra", and "Más alta" when it is. */
@Composable
internal fun subtitleLookValue(look: SubtitleLook): String = listOfNotNull(
    stringResource(SIZES.first { it.first == look.size }.second),
    stringResource(COLORS.first { it.first == look.color }.second),
    stringResource(EDGES.first { it.first == look.edge }.second),
    if (look.place == SubtitlePlace.HIGHER) stringResource(R.string.place_higher) else null,
).joinToString(" · ")

/** A row of choices: its name, its options in order with their words, the one kept, and the look with another. */
private class LookRow<T>(val name: Int, val options: List<Pair<T, Int>>, val chosen: T, val changed: (T) -> SubtitleLook)

/**
 * Aspecto de los subtítulos (Ajustes › Reproducción) on Ajustes' own sheet, in its place and of its size
 * ([settingsSheet]): two lines of dialogue over a still frame, drawn by the player's own subtitles' layer at their true size, and four
 * rows whose choices sit in them, Tamaño, Color, Estilo and Posición. The focus along a row shows its choice in the sample
 * at once; OK keeps it, the light's line under it (the device keeps them, [PlaySettings], and the player reads them as
 * each title starts).
 * Up and Down go to the next row's choice kept. Back closes the page. The look kept, in words, under its name. It comes
 * as Ajustes' sheet goes, landing as every page does ([fadesWhole]) as [shown] runs to 1, and goes as the sheet comes back; while it
 * goes ([open] false) its choices take no focus.
 */
@Composable
internal fun SubtitleLookPage(shown: () -> Float, open: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { PlaySettings(context) }
    var kept by remember { mutableStateOf(settings.subtitleLook) }
    // What the focused choice would make of the look, shown in the sample while the focus is on it
    var tried by remember { mutableStateOf<SubtitleLook?>(null) }
    val rows = listOf(
        LookRow(R.string.subtitle_size, SIZES, kept.size) { kept.copy(size = it) },
        LookRow(R.string.subtitle_color, COLORS, kept.color) { kept.copy(color = it) },
        LookRow(R.string.subtitle_edge, EDGES, kept.edge) { kept.copy(edge = it) },
        LookRow(R.string.subtitle_place, PLACES, kept.place) { kept.copy(place = it) },
    )
    val entries = remember { rows.map { FocusRequester() } }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { entries.first().requestFocus() }
    }
    val note = stringResource(R.string.subtitle_look_note)
    val keys = stringResource(R.string.settings_hint_page)
    Box(Modifier
        .fillMaxSize()
        .fadesWhole(shown = shown)
        .onPreviewKeyEvent { event ->
            if (event.key == Key.Back && event.type == KeyEventType.KeyDown) {
                if (open) onClose()
                true
            } else false
        }
        .focusGroup()
    ) {
        Column(Modifier
            .offset(SettingsSheet.SHEET_X.dp, SettingsSheet.SHEET_Y.dp)
            .size(SettingsSheet.SHEET_W.dp, SettingsSheet.SHEET_H.dp)
            .drawBehind { settingsSheet(sections = false) }) {
            PaneHeader(stringResource(R.string.play_subtitle_look), subtitleLookValue(kept),
                Modifier.padding(start = INSET.dp, top = Space.S32.dp, end = INSET.dp))
            Column(Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = INSET.dp, top = Space.S32.dp, end = INSET.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsSheet.ROW_GAP.dp)) {
                SubtitleSample(tried ?: kept)
                rows.forEachIndexed { index, row ->
                    @Suppress("UNCHECKED_CAST")
                    LookChoices(row as LookRow<Any>, entries[index], up = entries.getOrNull(index - 1),
                        down = entries.getOrNull(index + 1), help = note, keys = keys, open = open,
                        onTry = { value -> tried = value?.let { row.changed(it) } },
                        onPick = { value ->
                            kept = row.changed(value)
                            settings.subtitleLook = kept
                            tried = null
                        })
                }
            }
            KeysFoot(LocalSettingsBar.current.hint, Modifier.padding(start = INSET.dp, end = INSET.dp, bottom = Space.S20.dp))
        }
    }
}

/**
 * A row of choices: its name, then its options in the row itself ([ChoiceLine]), the one kept marked by the light's line;
 * focused, a choice lifts and is tried in the sample ([onTry], null as the focus leaves the row). Up and Down go to the
 * next row's kept choice ([up], [down]); Left and Right stop at the row's ends. Its choices take the focus only while the
 * page is [open].
 */
@Composable
private fun LookChoices(row: LookRow<Any>, entry: FocusRequester, up: FocusRequester?, down: FocusRequester?, help: String,
                       keys: String, open: Boolean, onTry: (Any?) -> Unit, onPick: (Any) -> Unit) {
    ChoiceLine(stringResource(row.name), Modifier.onFocusChanged { if (!it.hasFocus) onTry(null) }) {
        row.options.forEachIndexed { index, (value, words) ->
            val kept = value == row.chosen
            ChoiceWord(stringResource(words), kept, onClick = { onPick(value) },
                modifier = Modifier
                    .then(if (kept) Modifier.focusRequester(entry) else Modifier)
                    .focusProperties {
                        canFocus = open
                        this.up = up ?: FocusRequester.Cancel
                        this.down = down ?: FocusRequester.Cancel
                        if (index == 0) left = FocusRequester.Cancel
                        if (index == row.options.lastIndex) right = FocusRequester.Cancel
                    }
                    .helps(help, keys),
                onFocused = { if (it) onTry(value) })
        }
    }
}

/**
 * The sample: two lines of dialogue over a still frame (a bright sky over a dark sea, so both can be judged), drawn by the
 * player's own subtitles' layer ([SubtitleLayer]) at the size it has on a 1080p screen: the frame is the foot of that
 * screen, the layer the whole screen's, its lines where the player puts them.
 */
@Composable
private fun SubtitleSample(shown: SubtitleLook, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val words = stringResource(R.string.subtitle_look_sample)
    val scene = remember(density.density) {
        with(density) { subtitleStill(SAMPLE_W.dp.roundToPx(), SAMPLE_H.dp.roundToPx()) }
    }
    val cues = remember(words) { listOf(Cue.Builder().setText(words).build()) }
    Box(modifier.size(SAMPLE_W.dp, SAMPLE_H.dp).corners(PANEL_RADIUS.dp)) {
        Image(scene, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        AndroidView(factory = { SubtitleLayer(it) },
            modifier = Modifier.wrapContentSize(Alignment.BottomCenter, unbounded = true).requiredSize(PageGrid.W.dp, PageGrid.H.dp),
            update = { layer ->
                layer.setLook(shown)
                layer.setCues(cues)
            })
    }
}
