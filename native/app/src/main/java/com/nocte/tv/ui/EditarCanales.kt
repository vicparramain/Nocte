package com.nocte.tv.ui

import com.nocte.tv.ui.look.NothingState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.live.Channel
import com.nocte.tv.live.ChannelArrangement
import com.nocte.tv.live.ChannelOrder
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.LiveArrangement
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.OwnGroup
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.ChannelNumber
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.GlassField
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.ListRow
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PillsRow
import com.nocte.tv.ui.look.RowPicture
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.StillMoment
import com.nocte.tv.ui.look.Toggle
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.carried
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberListPivot
import com.nocte.tv.ui.look.rememberSettling
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Editar canales' places, in board pixels: the page's head with its line, the groups as chips under it, then the
// channels' rows to the hint over the page's foot
/** The chips' line, under the head and its line. */
private val CHIPS_Y = PageGrid.pillsTop(line = true)
/** The rows: from under the chips to over the hint, a focused row kept whole with room over and under it. */
private val ROWS_Y = PageGrid.contentTop(line = true, pills = true)
private const val HINT_Y = PageGrid.H - PageGrid.BOTTOM - com.nocte.tv.ui.look.HINT_H
private val ROWS_H = HINT_Y - Space.S16 - ROWS_Y
private const val ROW_ROOM = Space.S24
/** The states at a row's end: its heart, hidden. */
private const val STATE = Space.S28

/**
 * Editar canales (the household, 29 December 2026, after TiviMate's): every channel in the household's order, by its
 * number. OK on one opens what can be done with it: Mover (Up and Down carry it, OK leaves it there, Back puts it back),
 * Canal favorito, Ocultar (it leaves every list, and the numbers after it close up), and the household's own groups. A
 * group's chip lists the channels with their switch, in the group or not; Nuevo grupo names one. Kept on the device
 * (LiveArrangement), and in the move's export.
 */
@Composable
fun EditarCanalesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf(LiveApps.last ?: LiveApps.NONE) }
    LaunchedEffect(Unit) {
        val app = context.applicationContext
        withContext(Dispatchers.IO) {
            LiveFavourites.load(app)
            LiveArrangement.load(app)
        }
        if (LiveApps.last == null) apps = withContext(Dispatchers.IO) { LiveApps.read(app) }
        LiveKeeper.load(app)
    }
    val offered = remember(LiveKeeper.lineup, apps) { LiveChannels.offered(LiveKeeper.lineup, apps.labels) }
    EditarCanalesContent(offered, LiveArrangement.current, LiveFavourites.current, apps,
        onArrange = { LiveArrangement.save(context, it) },
        onFavourite = { LiveFavourites.toggle(context, it.key) },
        onBack = onBack)
}

/** What a dialog over the page asks: a channel's choices, a group's name, a group's deletion. */
private sealed interface EditAsk {
    data class Choices(val channel: Channel) : EditAsk
    /** A new group (with [channel] in it, where it came from a channel's choices), or [group] named anew. */
    data class Name(val group: OwnGroup? = null, val channel: Channel? = null) : EditAsk
    data class Delete(val group: OwnGroup) : EditAsk
}

/**
 * Editar canales as drawn from what it is given (the shots draw it so): [offered], the channels; [arrangement], the
 * household's; changes go out through [onArrange] and [onFavourite]. [view] opens it on one of their groups.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EditarCanalesContent(offered: List<Channel>, arrangement: ChannelArrangement, favourites: Favourites, apps: LiveApps,
                                  onArrange: (ChannelArrangement) -> Unit, onFavourite: (Channel) -> Unit, onBack: () -> Unit,
                                  view: String? = null) {
    val covered = LocalCovered.current
    val scope = rememberCoroutineScope()
    // The group listed (none: every channel), the channel carried along and the order while it moves, what is asked
    var shownGroup by remember { mutableStateOf(view) }
    var moving by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf<List<Channel>?>(null) }
    var dialog by remember { mutableStateOf<EditAsk?>(null) }
    var deleted by remember { mutableStateOf(false) }
    val group = arrangement.groups.firstOrNull { it.id == shownGroup }
    val all = remember(offered, arrangement) { LiveArrangement.all(offered, arrangement) }
    val listed = working ?: all
    // The numbers as they would be: the hidden ones have none, those after them close up
    val numbers = remember(listed, arrangement.hidden) {
        var next = 0
        listed.associate { it.key to if (it.key in arrangement.hidden) null else ++next }
    }
    val rows = if (group == null) listed else listed.filter { it.key !in arrangement.hidden }
    val listState = rememberLazyListState()
    val requesters = remember { HashMap<String, FocusRequester>() }
    val chips = remember { HashMap<String, FocusRequester>() }
    val root = remember { FocusRequester() }
    // What the list shows as a focus lands, read when it lands (a group just made or deleted)
    val nowGroup by rememberUpdatedState(group)
    val nowRows by rememberUpdatedState(rows)

    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }

    /** The focus on a row ([key], else the first), once it is composed. */
    fun focusRow(key: String?) {
        scope.launch {
            awaitFrame()
            val inGroup = nowGroup != null
            val target = key ?: (if (inGroup) RENAME else nowRows.firstOrNull()?.key) ?: return@launch
            if (runCatching { requester(target).requestFocus() }.getOrDefault(false)) return@launch
            val index = (if (inGroup) 2 else 0) + nowRows.indexOfFirst { it.key == target }.coerceAtLeast(0)
            listState.scrollToItem(maxOf(index - 2, 0))
            awaitFrame()
            runCatching { requester(target).requestFocus() }
        }
    }

    fun show(next: String?) {
        shownGroup = next
        scope.launch {
            listState.scrollToItem(0)
            focusRow(null)
        }
    }

    fun startMoving(channel: Channel) {
        working = all
        moving = channel.key
        focusRow(channel.key)
    }

    fun step(by: Int) {
        val key = moving ?: return
        val now = working ?: return
        val at = now.indexOfFirst { it.key == key }
        val next = ChannelOrder.stepped(now, at, by)
        if (next === now) return
        working = next
        val to = at + by
        // The row carried stays in sight, the list gliding under it
        scope.launch {
            val first = listState.firstVisibleItemIndex
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: first
            if (to <= first) listState.animateScrollToItem(maxOf(to - 1, 0))
            else if (to >= last) listState.animateScrollToItem(maxOf(to - (last - first) + 2, 0))
        }
    }

    fun endMoving(keep: Boolean) {
        val key = moving ?: return
        val order = working
        moving = null
        working = null
        if (keep && order != null) {
            onArrange(arrangement.copy(order = ChannelOrder.reordered(LiveArrangement.keys(offered, arrangement), order.map { it.key })))
        }
        focusRow(key)
    }

    // The first row takes the focus as the page comes
    LaunchedEffect(Unit) {
        awaitFrame()
        focusRow(null)
    }

    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            if (moving != null) {
                if (event.key !in MOVE_KEYS) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) when (event.key) {
                    Key.DirectionUp -> step(-1)
                    Key.DirectionDown -> step(1)
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> endMoving(keep = true)
                    Key.Back, Key.Escape -> endMoving(keep = false)
                }
                return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown || event.key != Key.Back) return@onPreviewKeyEvent false
            // Back: from a group to every channel, and from there out
            if (shownGroup != null) show(null) else onBack()
            true
        }
        .focusRequester(root)
        .focusable(),
        canvas = { BrisaGround() }, shade = false) {
        PageHead(stringResource(R.string.live_edit), line = stringResource(R.string.live_edit_line))

        // The groups as chips: every channel, the household's own, and Nuevo grupo
        PillsRow(bleed = GUTTER.dp, gap = Gaps.PIECES.dp, modifier = Modifier.padding(horizontal = GUTTER.dp).offset(y = CHIPS_Y.dp)) {
            val ids = listOf<String?>(null) + arrangement.groups.map { it.id }
            ids.forEachIndexed { index, id ->
                SelectChip(arrangement.groups.firstOrNull { it.id == id }?.name ?: stringResource(R.string.live_edit_all),
                    on = id == shownGroup, onClick = { if (moving == null) show(id) },
                    modifier = Modifier
                        .focusRequester(chips.getOrPut(id ?: ALL) { FocusRequester() })
                        .nudge(first = index == 0, last = false),
                    icon = if (id == null) Icons.list else Icons.layers)
            }
            SelectChip(stringResource(R.string.live_edit_new_group), on = false, icon = Icons.plus, opens = true,
                onClick = { if (moving == null) dialog = EditAsk.Name() },
                modifier = Modifier.focusRequester(chips.getOrPut(NEW) { FocusRequester() }).nudge(first = false, last = true))
        }

        if (all.isEmpty()) {
            NothingState(Icons.live, stringResource(R.string.live_none), Modifier.offset(GUTTER.dp, ROWS_Y.dp), stringResource(R.string.try_again))
        }

        // The rows: a focused one settles with a row's room over and under it, the list fading at its ends
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(ROW_ROOM.dp, list = listState)) {
            LazyColumn(state = listState, modifier = Modifier
                .offset(y = ROWS_Y.dp)
                .fillMaxWidth()
                .height(ROWS_H.dp)
                .fadingEdges(listState),
                contentPadding = PaddingValues(start = GUTTER.dp, end = GUTTER.dp, top = ROW_ROOM.dp, bottom = ROW_ROOM.dp),
                verticalArrangement = Arrangement.spacedBy(Space.S12.dp)) {
                if (group != null) {
                    // The group's own rows first: its name, and Borrar el grupo
                    item(key = RENAME) {
                        ListRow(stringResource(R.string.live_edit_rename), onClick = { dialog = EditAsk.Name(group) },
                            modifier = Modifier.focusRequester(requester(RENAME)).focusProperties {
                                up = chips[group.id] ?: FocusRequester.Default
                            },
                            line = group.name,
                            leading = { Icon(Icons.edit, { Brisa.look.body }, ICON.dp) })
                    }
                    item(key = DELETE) {
                        ListRow(stringResource(R.string.live_edit_delete), onClick = { dialog = EditAsk.Delete(group) },
                            modifier = Modifier.focusRequester(requester(DELETE)), danger = true,
                            leading = { Icon(Icons.trash, { Brisa.look.danger }, ICON.dp) })
                    }
                }
                items(rows, key = { it.key }) { channel ->
                    val hidden = channel.key in arrangement.hidden
                    val favourite = channel.key in favourites
                    // Its group and where it comes from (a broadcaster's source is its group: said once)
                    val groupWord = stringResource(channel.group.label)
                    val line = listOfNotNull(groupWord, sourceOf(channel, apps).takeIf { it != groupWord },
                        if (hidden) stringResource(R.string.live_edit_hidden) else null).joinToString(" · ")
                    EditRow(channel, numbers[channel.key], line, lifted = moving == channel.key,
                        member = group?.let { channel.key in it }, favourite = favourite, hidden = hidden,
                        modifier = Modifier
                            .focusRequester(requester(channel.key))
                            .then(if (group == null && channel.key == rows.firstOrNull()?.key) {
                                Modifier.focusProperties { up = chips[ALL] ?: FocusRequester.Default }
                            } else Modifier),
                        onFocused = {},
                        onClick = {
                            when {
                                moving != null -> Unit
                                group != null -> onArrange(arrangement.memberToggled(group.id, channel.key))
                                else -> dialog = EditAsk.Choices(channel)
                            }
                        })
                }
            }
        }

        // What the keys do where the focus is
        KeyHint(stringResource(when {
            moving != null -> R.string.live_edit_hint_move
            group != null -> R.string.live_edit_hint_group
            else -> R.string.live_edit_hint
        }), Modifier.offset(GUTTER.dp, HINT_Y.dp))
    }

    when (val now = dialog) {
        is EditAsk.Choices -> ChannelChoices(now.channel, numbers[now.channel.key], arrangement, favourites,
            onMove = { startMoving(now.channel) },
            onFavourite = { onFavourite(now.channel) },
            onArrange = onArrange,
            onNewGroup = { dialog = EditAsk.Name(channel = now.channel) },
            onClose = { if (dialog == now) dialog = null; focusRow(now.channel.key) })
        is EditAsk.Name -> GroupNameDialog(now.group, onDone = { name ->
            if (now.group != null) onArrange(arrangement.renamed(now.group.id, name))
            else {
                val (made, made1) = arrangement.withGroup(name)
                onArrange(now.channel?.let { made.memberToggled(made1.id, it.key) } ?: made)
                if (now.channel == null) shownGroup = made1.id
            }
        }, onClose = {
            if (dialog == now) dialog = null
            focusRow(now.channel?.key ?: if (now.group != null) RENAME else null)
        })
        is EditAsk.Delete -> GlassDialog(stringResource(R.string.live_edit_delete_title, now.group.name),
            listOf(DialogChoice(stringResource(R.string.live_edit_cancel), icon = Icons.close),
                DialogChoice(stringResource(R.string.live_edit_delete), danger = true, icon = Icons.trash)),
            focusAt = 0, sub = stringResource(R.string.live_edit_delete_sub),
            onPick = {
                if (it == 1) {
                    onArrange(arrangement.withoutGroup(now.group.id))
                    deleted = true
                }
            },
            onClose = {
                if (dialog == now) dialog = null
                if (deleted) {
                    deleted = false
                    show(null)
                } else focusRow(DELETE)
            })
        null -> Unit
    }
}

/** The rows' keys besides the channels', and the chips'. */
private const val RENAME = "rename"
private const val DELETE = "delete"
private const val ALL = "all"
private const val NEW = "new"
private const val ICON = 30

/**
 * A channel's row, the kit's ([ListRow]): its number and its plate, its name, its group and source (and Oculto) under it;
 * at its end its heart and the hidden mark where they are so, and a chevron (OK opens its choices); in a group's list,
 * its switch instead. Carried along ([lifted]), it stands off the list ([carried]).
 */
@Composable
private fun EditRow(channel: Channel, number: Int?, line: String, lifted: Boolean, member: Boolean?,
                    favourite: Boolean, hidden: Boolean, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit) {
    ListRow(channel.name, onClick, modifier.carried(lifted), line = line, onFocused = { if (it) onFocused() },
        leading = {
            ChannelNumber(number)
            RowPicture { ChannelOnPlate(channel, VideoGrid.STILL_W, VideoGrid.STILL_H) }
        },
        trailing = { p ->
            if (member != null) Toggle(member)
            else {
                // The icons' tone at the row's focus, read as they draw
                val look = LocalLook.current
                val tone = { lerp(look.body, look.text, p()) }
                if (favourite) Icon(Icons.heartFull, { Brisa.accent }, size = STATE.dp)
                if (hidden) {
                    Spacer(Modifier.width(Space.S16.dp))
                    Icon(Icons.hidden, tone, size = STATE.dp)
                }
                Spacer(Modifier.width(Space.S20.dp))
                Icon(if (lifted) Icons.reorder else Icons.chevron, tone, size = STATE.dp)
            }
        })
}

/**
 * A channel's choices (the kit's dialog): Mover, Canal favorito, Ocultar or Mostrar, each of the household's groups with
 * its tick where the channel is in it, and Nuevo grupo con este canal. Each closes the dialog as it acts.
 */
@Composable
private fun ChannelChoices(channel: Channel, number: Int?, arrangement: ChannelArrangement, favourites: Favourites, onMove: () -> Unit,
                           onFavourite: () -> Unit, onArrange: (ChannelArrangement) -> Unit, onNewGroup: () -> Unit, onClose: () -> Unit) {
    val hidden = channel.key in arrangement.hidden
    val choices = listOf(
        DialogChoice(stringResource(R.string.live_edit_move), icon = Icons.reorder),
        DialogChoice(stringResource(R.string.live_favourite), checked = channel.key in favourites,
            icon = if (channel.key in favourites) Icons.heartFull else Icons.heart),
        DialogChoice(stringResource(if (hidden) R.string.live_edit_show else R.string.live_edit_hide),
            icon = if (hidden) Icons.eye else Icons.hidden),
    ) + arrangement.groups.map { DialogChoice(it.name, checked = channel.key in it, icon = Icons.layers) } +
        DialogChoice(stringResource(R.string.live_edit_new_group_with), icon = Icons.plus)
    var next by remember { mutableStateOf<(() -> Unit)?>(null) }
    GlassDialog(channel.name, choices, focusAt = 0,
        eyebrow = number?.let { stringResource(R.string.live_edit_number, it) } ?: stringResource(R.string.live_edit_hidden),
        onPick = { index ->
            when (index) {
                0 -> next = onMove
                1 -> onFavourite()
                2 -> onArrange(arrangement.hiddenToggled(channel.key))
                choices.lastIndex -> next = onNewGroup
                else -> arrangement.groups.getOrNull(index - 3)?.let { onArrange(arrangement.memberToggled(it.id, channel.key)) }
            }
        },
        onClose = {
            onClose()
            next?.invoke()
        })
}

/**
 * A group's name: the kit's field, which OK brings the TV's keyboard up in, and Guardar; a name of spaces alone is none.
 * New ([group] null) or the group's again.
 */
@Composable
private fun GroupNameDialog(group: OwnGroup?, onDone: (String) -> Unit, onClose: () -> Unit) {
    val show = rememberSettling()
    var typed by remember { mutableStateOf(group?.name.orEmpty()) }
    val field = remember { FocusRequester() }
    var inField by remember { mutableStateOf(false) }

    fun leave() = show.leave(onClose)

    fun save() {
        if (show.leaving) return
        val name = typed.trim()
        if (name.isEmpty()) return
        onDone(name.take(NAME_LONGEST))
        leave()
    }

    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { field.requestFocus() }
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
                (event.key == Key.DirectionLeft || event.key == Key.DirectionRight) && !inField -> true
                else -> false
            }
        }
        .focusGroup()) {
        StillMoment { Column(Modifier
            .align(Alignment.TopCenter)
            .offset(y = PageGrid.TOP.dp)
            .dialogCard(show, wide = true)) {
            DialogHead(stringResource(R.string.live_edit_name_title), sub = stringResource(R.string.live_edit_name_sub))
            GlassField(typed, { typed = it.take(NAME_LONGEST) }, stringResource(R.string.live_edit_name_hint), longest = NAME_LONGEST, icon = Icons.layers,
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { save() }),
                field = Modifier.focusRequester(field).focusProperties {
                    up = FocusRequester.Cancel
                    left = FocusRequester.Cancel
                    right = FocusRequester.Cancel
                },
                onFocused = { inField = it })
            Spacer(Modifier.height(Space.S24.dp))
            ChoiceRow(DialogChoice(stringResource(R.string.live_edit_save), icon = Icons.check),
                modifier = Modifier.focusProperties { down = FocusRequester.Cancel }) { save() }
        } }
    }
}

/** A group's longest name. */
private const val NAME_LONGEST = 40
