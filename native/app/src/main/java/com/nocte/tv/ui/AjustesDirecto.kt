package com.nocte.tv.ui

import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.SmallNote
import com.nocte.tv.ui.look.ActionPill
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.live.GuideSize
import com.nocte.tv.live.IptvLists
import com.nocte.tv.live.ListFailure
import com.nocte.tv.live.ListState
import com.nocte.tv.live.LiveArrangement
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.M3u
import com.nocte.tv.ui.look.GlassField
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.StillMoment
import com.nocte.tv.ui.look.rememberSettling
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext

/** What Ajustes › Directo's lists ask, over the whole sheet: a list to add, one list's actions, its new name, its removal. */
internal sealed interface ListAsk {
    data object Add : ListAsk
    /** One of the household's lists, by its id. */
    sealed interface OfList : ListAsk {
        val id: String
    }
    data class Open(override val id: String) : OfList
    data class Rename(override val id: String) : OfList
    data class Remove(override val id: String) : OfList
}

/**
 * Ajustes › Directo: how many channels the guide shows at once (5, 8 or 12, as TiviMate's; the guide's own pill changes
 * it too); Editar canales, the household's order, the numbers that follow it, hidden channels and their own groups
 * ([onEdit], over Ajustes); and Listas IPTV (roadmap.md, step 3: the IPTV reader), the household's M3U lists, each with
 * how it stands (its channels, being read, or why it could not be: no answer, plain http outside the home, no list), OK
 * opening what it takes (Actualizar ahora, Renombrar, Quitar: [ListDialog]), then Añadir lista. With none yet, the kit's
 * empty state says how to add one, from here or from the phone's page. Nocte ships no list and suggests none; an address
 * is never shown here, nor in a log. [lists] goes on the first list's row, else Añadir lista's: where the focus goes once
 * a list is removed.
 */
@Composable
internal fun LivePanel(first: FocusRequester, lists: FocusRequester, onEdit: () -> Unit,
                       onAsk: (ListAsk, FocusRequester) -> Unit) {
    val context = LocalContext.current
    remember { GuideSize.load(context.applicationContext) }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { LiveArrangement.load(context.applicationContext) } }
    LaunchedEffect(Unit) { LiveKeeper.load(context.applicationContext) }
    val arrangement = LiveArrangement.current
    val sizes = GuideSize.SIZES.map { it to stringResource(R.string.live_guide_rows, it) }
    val kept = IptvLists.lists
    val states = LiveKeeper.lists
    val reading = LiveKeeper.reading
    val add = remember { FocusRequester() }
    PaneList {
        PaneSection(stringResource(R.string.settings_live_guide_group), first = true)
        ChoiceSetting(stringResource(R.string.settings_live_guide), sizes, GuideSize.current,
            stringResource(R.string.settings_live_guide_note), Modifier.focusRequester(first)) { GuideSize.save(context, it) }
        PaneSection(stringResource(R.string.settings_live_channels_group))
        val hidden = arrangement.hidden.size
        ValueSetting(stringResource(R.string.live_edit),
            if (hidden > 0) stringResource(R.string.settings_live_hidden, hidden) else null,
            stringResource(R.string.settings_live_edit_note), chevron = true, onClick = onEdit)
        PaneSection(stringResource(R.string.settings_live_lists),
            kept.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.live_lists_count, it, it) })
        if (kept.isEmpty()) {
            NothingState(Icons.live, stringResource(R.string.live_lists_none), Modifier.padding(vertical = Space.S16.dp),
                stringResource(R.string.live_lists_none_line))
        }
        kept.forEachIndexed { index, list ->
            key(list.id) {
                val row = remember { FocusRequester() }
                ValueSetting(list.name, listValue(states[list.id], list.id in reading), stringResource(R.string.live_list_row_help),
                    (if (index == 0) Modifier.focusRequester(lists) else Modifier).focusRequester(row), chevron = true) {
                    onAsk(ListAsk.Open(list.id), row)
                }
            }
        }
        ValueSetting(stringResource(R.string.live_list_add), null, stringResource(R.string.live_list_add_help),
            (if (kept.isEmpty()) Modifier.focusRequester(lists) else Modifier).focusRequester(add), chevron = true) {
            onAsk(ListAsk.Add, add)
        }
    }
}

/** How a list stands, at its row's right: being read, never read, why it failed, else its channels. */
@Composable
private fun listValue(state: ListState?, reading: Boolean): String = when {
    reading -> stringResource(R.string.live_list_reading)
    state == null || (state.at == 0L && state.why == null) -> stringResource(R.string.live_list_waiting)
    state.failing -> stringResource(failureWords(state.why))
    else -> pluralStringResource(R.plurals.live_list_channels, state.channels, state.channels)
}

private fun failureWords(why: ListFailure?): Int = when (why) {
    ListFailure.NOT_A_LIST -> R.string.live_list_not_list
    else -> R.string.live_list_unreachable
}

/** What a list holds, under its name in its dialog: its channels, those left out, the guide's, whether it was cut short. */
@Composable
private fun listFacts(state: ListState?): String? {
    if (state == null || state.at == 0L) return null
    return listOfNotNull(
        pluralStringResource(R.plurals.live_list_channels, state.channels, state.channels),
        state.skipped.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.live_list_skipped, it, it) },
        state.guided.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.live_list_guided, it, it) },
        if (state.cut) stringResource(R.string.live_list_cut, M3u.MOST) else null,
        if (state.failing) stringResource(failureWords(state.why)) else null,
    ).joinToString(" · ")
}

/**
 * The dialogs of Ajustes › Directo's lists, each as Nocte's ([GlassDialog]): a list's actions (Actualizar ahora,
 * Renombrar, Quitar la lista), Quitar's question (Cancelar first: its channels leave Directo), Renombrar's field and
 * Añadir lista's form ([ListForm]). [onAsk] goes on to the next; [onClose] back to the row, or to the lists' first
 * ([onClose]'s toFirst) once the list is gone. The lists' file is a few lines: written at once, as the choice is made.
 */
@Composable
internal fun ListDialog(ask: ListAsk, onAsk: (ListAsk) -> Unit, onClose: (toFirst: Boolean) -> Unit) {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    if (ask !is ListAsk.OfList) {
        AddListDialog(onClose = { onClose(false) })
        return
    }
    val list = IptvLists.find(ask.id)
    if (list == null) {
        // Removed (here, or from the phone's page meanwhile): its row goes with this frame, then the focus to the pane's
        // first, a frame to place it
        LaunchedEffect(Unit) {
            repeat(2) { awaitFrame() }
            onClose(true)
        }
        return
    }
    when (ask) {
        is ListAsk.Open -> {
            val picked = remember { intArrayOf(-1) }
            GlassDialog(list.name,
                listOf(DialogChoice(stringResource(R.string.live_list_refresh), icon = Icons.update),
                    DialogChoice(stringResource(R.string.live_list_rename), icon = Icons.keyboard),
                    DialogChoice(stringResource(R.string.live_list_remove), danger = true, icon = Icons.trash)),
                focusAt = 0, onPick = { picked[0] = it }, eyebrow = listFacts(LiveKeeper.lists[list.id]),
                onClose = {
                    when (picked[0]) {
                        0 -> {
                            LiveKeeper.refresh(context, list.id)
                            bar.say(context.getString(R.string.live_list_refreshing))
                            onClose(false)
                        }
                        1 -> onAsk(ListAsk.Rename(list.id))
                        2 -> onAsk(ListAsk.Remove(list.id))
                        else -> onClose(false)
                    }
                })
        }
        is ListAsk.Remove -> {
            val removed = remember { booleanArrayOf(false) }
            // Cancelar first (look.md 8): its channels leave Directo and the guide
            GlassDialog(list.name,
                listOf(DialogChoice(stringResource(R.string.live_list_cancel), icon = Icons.close),
                    DialogChoice(stringResource(R.string.live_list_remove_yes), danger = true, icon = Icons.trash)),
                focusAt = 0, sub = stringResource(R.string.live_list_remove_question),
                onPick = { index -> removed[0] = index == 1 },
                onClose = {
                    if (removed[0]) {
                        // The dialog goes with its list, above
                        IptvLists.remove(context, list.id)
                        LiveKeeper.removed(context, list.id)
                        bar.say(context.getString(R.string.live_list_removed))
                    } else onClose(false)
                })
        }
        is ListAsk.Rename -> {
            var name by remember { mutableStateOf(list.name) }
            ListForm(stringResource(R.string.live_list_rename_title), sub = null,
                fields = listOf(FormField(name, { name = it }, stringResource(R.string.live_list_name_hint), name = true)),
                action = DialogChoice(stringResource(R.string.live_list_save), icon = Icons.save), note = null, status = null,
                onAct = { leave ->
                    if (IptvLists.rename(context, list.id, name)) bar.say(context.getString(R.string.live_list_renamed))
                    leave()
                }, onClose = { onClose(false) })
        }
    }
}

/**
 * Añadir lista: its name (else «Lista 2»), its address and the guide's (else the one its header names), typed with the
 * TV's keyboard; Añadir keeps it ([IptvLists.add]) and the keeper reads it at once ([LiveKeeper.added]), the bar saying
 * so; an address that is no list's, a list kept already or too many say why under the fields, and it stays open.
 */
@Composable
private fun AddListDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var guide by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    ListForm(stringResource(R.string.live_list_add_title), sub = stringResource(R.string.live_list_add_sub),
        // The address first, focused: the one the list needs
        fields = listOf(
            FormField(address, { address = it }, stringResource(R.string.live_list_address_hint), icon = Icons.list),
            FormField(name, { name = it }, stringResource(R.string.live_list_name_hint), name = true, icon = Icons.edit),
            FormField(guide, { guide = it }, stringResource(R.string.live_list_guide_hint), icon = Icons.guide)),
        action = DialogChoice(stringResource(R.string.live_list_add), icon = Icons.plus), note = stringResource(R.string.live_list_add_note),
        status = status,
        onAct = { leave ->
            val fallback = context.getString(R.string.live_list_default_name, IptvLists.lists.size + 1)
            status = when (val added = IptvLists.add(context, name, address, guide, fallback)) {
                is IptvLists.Added.Done -> {
                    LiveKeeper.added(context, added.list.id)
                    bar.say(context.getString(R.string.live_list_added))
                    leave()
                    ""
                }
                IptvLists.Added.Address -> context.getString(R.string.live_list_bad_address)
                IptvLists.Added.Guide -> context.getString(R.string.live_list_bad_guide)
                IptvLists.Added.Twice -> context.getString(R.string.live_list_twice)
                IptvLists.Added.Full -> context.getString(R.string.live_list_full, IptvLists.MOST)
            }
        }, onClose = onClose)
}

/** One field of [ListForm]: what it holds, its hint, and whether it takes a [name] (words) rather than an address. */
private class FormField(val value: String, val onValue: (String) -> Unit, val hint: String, val name: Boolean = false,
                        val icon: ImageVector? = null) {
    val longest get() = if (name) IptvLists.LONGEST_NAME else IptvLists.LONGEST_ADDRESS
}

/**
 * A form as a dialog (CityDialog's way: its card high on the screen, so the TV's keyboard leaves the fields in sight): its
 * fields, the kit's ([GlassField]), one under another, the keyboard's next key going down them; its action under them
 * ([onAct], given how to leave), what went wrong under them ([status], null where nothing can) and a line of help
 * ([note]). Back closes the keyboard first, then the dialog.
 */
@Composable
private fun ListForm(title: String, sub: String?, fields: List<FormField>, action: DialogChoice, note: String?, status: String?,
                     onAct: (leave: () -> Unit) -> Unit, onClose: () -> Unit) {
    val show = rememberSettling()
    val focus = LocalFocusManager.current
    val firstField = remember { FocusRequester() }
    // The field with the focus, if one has it: the next one's focus may come before the last one's leaving
    var inField by remember { mutableStateOf(-1) }
    fun leave() {
        if (!show.leaving) show.leave(onClose)
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { firstField.requestFocus() }
    }
    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent show.leaving
            when {
                show.leaving -> true
                event.key == Key.Back -> {
                    leave()
                    true
                }
                // Left and Right move along what is typed in a field; elsewhere they would leave the dialog
                (event.key == Key.DirectionLeft || event.key == Key.DirectionRight) && inField < 0 -> true
                else -> false
            }
        }
        .focusGroup()) {
        StillMoment { Column(Modifier
            .align(Alignment.TopCenter)
            .offset(y = PageGrid.TOP.dp)
            .dialogCard(show, wide = true)) {
            DialogHead(title, sub = sub)
            Column(verticalArrangement = Arrangement.spacedBy(FIELD_GAP.dp)) {
                fields.forEachIndexed { index, field ->
                    val last = index == fields.lastIndex
                    GlassField(field.value, field.onValue, field.hint, longest = field.longest,
                        icon = field.icon,
                        keyboard = KeyboardOptions(
                            capitalization = if (field.name) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = if (field.name) KeyboardType.Text else KeyboardType.Uri,
                            imeAction = if (last) ImeAction.Done else ImeAction.Next),
                        actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }, onDone = { if (!show.leaving) onAct(::leave) }),
                        field = (if (index == 0) Modifier.focusRequester(firstField) else Modifier).focusProperties {
                            if (index == 0) up = FocusRequester.Cancel
                            left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                        },
                        onFocused = { focused -> if (focused) inField = index else if (inField == index) inField = -1 })
                }
            }
            // What went wrong, its line kept while the form shows so the form never moves; none where nothing can
            status?.let { SmallNote(it, Modifier.padding(top = Space.S16.dp, bottom = Space.S16.dp), lines = 1) }
                ?: Spacer(Modifier.height(Space.S28.dp))
            // Board 14: the action, primary with its icon, and Cancelar beside it
            Row(horizontalArrangement = Arrangement.spacedBy(Space.S16.dp)) {
                ActionPill(action.label, action.icon, { if (!show.leaving) onAct(::leave) }, primary = true,
                    modifier = Modifier.focusProperties { down = FocusRequester.Cancel })
                ActionPill(stringResource(R.string.dialog_cancel), Icons.close, { leave() },
                    modifier = Modifier.focusProperties { down = FocusRequester.Cancel })
            }
            note?.let { SmallNote(it, Modifier.padding(top = Space.S16.dp), lines = 3) }
        } }
    }
}

/** A field of a list's form: a dialog's row's height and the city's field's words (AjustesTiempo's CityField). */
private const val FIELD_GAP = Space.S16
