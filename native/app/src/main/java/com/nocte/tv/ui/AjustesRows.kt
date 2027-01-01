package com.nocte.tv.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.look.ChoiceValue
import com.nocte.tv.ui.look.RowChevron
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.SettingRow
import com.nocte.tv.ui.look.SettingsSheet
import com.nocte.tv.ui.look.Toggle
import com.nocte.tv.ui.look.helps

/**
 * A row that is on or off, flipped with OK: the kit's switch at its right ([Toggle]), no chevron (a chevron is for a row
 * that opens more or steps through choices). Until 29 December 2026 the sketches' Sí or No and a chevron.
 */
@Composable
internal fun SwitchSetting(label: String, on: Boolean, help: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    SettingRow(label, onClick, modifier.sought(label).helps(null, stringResource(R.string.settings_hint_switch)), help) { Toggle(on) }
}

/**
 * A row whose value Left and Right change in place, round its [options] (its value between two chevrons with the focus);
 * OK steps on as Right does. Back, not Left, goes back to the sections.
 */
@Composable
internal fun <T> ChoiceSetting(label: String, options: List<Pair<T, String>>, value: T, help: String?, modifier: Modifier = Modifier,
                               onPick: (T) -> Unit) {
    val at = options.indexOfFirst { it.first == value }.coerceAtLeast(0)
    fun step(by: Int) {
        if (options.size > 1) onPick(options[(at + by).mod(options.size)].first)
    }
    SettingRow(label, onClick = { step(1) }, modifier = modifier
        .sought(label)
        .helps(null, stringResource(R.string.settings_hint_choice))
        .onPreviewKeyEvent { event ->
            val by = when (event.key) {
                Key.DirectionLeft -> -1
                Key.DirectionRight -> 1
                else -> return@onPreviewKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) step(by)
            true
        }, line = help) { p -> ChoiceValue(options[at].second, p, Modifier.widthIn(max = SettingsSheet.VALUE_MAX.dp)) }
}

/**
 * A row with a value at its right ([value], none when null or empty), and a chevron when OK opens another page
 * ([chevron]). [onClick] null: OK does nothing here, and the hint says only where Left goes. [hint] another key's word.
 */
@Composable
internal fun ValueSetting(label: String, value: String?, help: String?, modifier: Modifier = Modifier, chevron: Boolean = false,
                          hint: String? = null, danger: Boolean = false, onClick: (() -> Unit)? = null) {
    val keys = hint ?: stringResource(if (onClick != null) R.string.settings_hint_row else R.string.settings_hint_info)
    SettingRow(label, onClick ?: {}, modifier.sought(label).helps(null, keys), help, danger = danger) { p ->
        if (!value.isNullOrEmpty()) RowValue(value, p)
        if (chevron) RowChevron(p)
    }
}

/** A row's help: what it decides, then how it does it ("El idioma que suena al empezar un título. Original es…"). */
internal fun helpOf(vararg parts: String?): String? =
    parts.filterNot { it.isNullOrBlank() }.joinToString(" ") { part -> part!!.trim().let { if (it.last() in ".!?…»") it else "$it." } }
        .ifEmpty { null }

/** The row Ajustes opens on from Buscar, by its [label]: the focus goes to it once ([focus]), where its section has it. */
internal class SoughtRow(val label: String) {
    val at = FocusRequester()
    var found = false
        private set

    fun focus(): Boolean = runCatching { at.requestFocus() }.getOrDefault(false).also { if (it) found = true }
}

/** The row being looked for in the section it is in, else null. */
internal val LocalSoughtRow = staticCompositionLocalOf<SoughtRow?> { null }

/** A row of this [label] takes the focus Buscar sends to it. */
@Composable
private fun Modifier.sought(label: String): Modifier {
    val row = LocalSoughtRow.current ?: return this
    return if (row.label == label) focusRequester(row.at) else this
}
