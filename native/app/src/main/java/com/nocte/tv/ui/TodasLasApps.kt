package com.nocte.tv.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.apps.AllApp
import com.nocte.tv.apps.AllAppsPrefs
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.apps.AppGroup
import com.nocte.tv.apps.AppRow
import com.nocte.tv.apps.AppRowState
import com.nocte.tv.apps.AppRowStore
import com.nocte.tv.ui.look.AppCard
import com.nocte.tv.ui.look.AppCards
import com.nocte.tv.ui.look.AppCell
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.Carries
import com.nocte.tv.ui.look.KeyCaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.system.AppCare
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.ROW_HEADING_H
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.SELECT_H
import com.nocte.tv.ui.look.STATES_TOP
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.StateAction
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberKeepRoom
import com.nocte.tv.ui.look.rememberListPivot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The sections in their order, each with its name. */
private val GROUPS = listOf(
    AppGroup.WATCH to R.string.all_apps_watch, AppGroup.PLAY to R.string.all_apps_play, AppGroup.LISTEN to R.string.all_apps_listen,
    AppGroup.TOOLS to R.string.all_apps_tools, AppGroup.OTHER to R.string.all_apps_other,
)

/**
 * Todas las apps, opened by Inicio's Apps tile: every app on the TV in its section. Its own changes are kept here: the apps on
 * Inicio and their order ([AppRowStore], what Ajustes › Aplicaciones arranges too), an app's section and the hidden ones
 * ([AllAppsPrefs]). Back goes back to Inicio.
 */
@Composable
fun TodasLasAppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<AllApp>?>(null) {
        value = withContext(Dispatchers.IO) {
            AppCatalog.all(context, AppCards.BANNER_W, AppCards.BANNER_H, AppCards.ICON)
        }
    }
    val dock = remember(AppRowStore.version) { AppRowStore.current(context).order }
    TodasLasApps(apps, dock,
        onOpen = { app -> AppCatalog.openOut(context, app.packageName) },
        onPin = { app, pinned ->
            AppRowStore.change(context) { state ->
                if (pinned) AppRow.add(state, app.packageName, setOf(app.packageName)) else AppRow.remove(state, app.packageName)
            }
        },
        onMoved = { app, index -> AppRowStore.change(context) { AppRow.move(it, app.packageName, index) } },
        onGroup = { app, group -> AllAppsPrefs.setGroup(context, app.packageName, group) },
        onHidden = { app, hide -> AllAppsPrefs.setHidden(context, app.packageName, hide) },
        onInfo = { app ->
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        },
        care = if (AppCare.may(context)) AppsCare(removable = { AppCare.removable(context, it.packageName) },
            close = { AppCare.close(context, it.packageName) }, uninstall = { AppCare.uninstall(context, it.packageName) }) else null,
        onBack = onBack)
}

/** What NocteOS does for an app without Android's page of it (system/AppCare.kt), each true once done. */
internal class AppsCare(val removable: (AllApp) -> Boolean, val close: suspend (AllApp) -> Boolean, val uninstall: suspend (AllApp) -> Boolean)

/**
 * Todas las apps as drawn from [apps] (null while they are read) and the apps on Inicio ([dock], in their order), on the
 * plain ground: its name with what the keys do beside it; then, passing under them, Aplicaciones en Inicio, a row of the
 * kit's cells in the dock's order, OK on one carrying it along with Left and Right and OK leaving it ([onMoved] then); and
 * each section's cards (board 19), five a row, the apps on Inicio marked with the kit's house, the hidden ones last, at 40 %.
 * OK opens an app ([onOpen]); OK held offers Poner en Inicio or Quitar de Inicio ([onPin]), Mover a another section
 * ([onGroup]), Ocultar or Mostrar de nuevo ([onHidden]) and Información de la app ([onInfo]); in NocteOS Cerrar del todo and,
 * for one the household put there, Desinstalar, asked once more ([care]). Every change shows at once; the focus stays on its app.
 */
@Composable
internal fun TodasLasApps(apps: List<AllApp>?, dock: List<String>, onOpen: (AllApp) -> Unit, onPin: (AllApp, Boolean) -> Unit,
                          onMoved: (AllApp, Int) -> Unit, onGroup: (AllApp, AppGroup) -> Unit, onHidden: (AllApp, Boolean) -> Unit,
                          onInfo: (AllApp) -> Unit, onBack: () -> Unit, care: AppsCare? = null) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    // What the screen shows: the apps and the dock as they were read, with the household's changes over them at once
    var shown by remember(apps) { mutableStateOf(apps) }
    var order by remember(dock) { mutableStateOf(dock) }
    var moving by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val root = remember { FocusRequester() }
    val requesters = remember { HashMap<String, FocusRequester>() }
    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }
    /** Where the focus goes back to after a change or a menu: an app's card, or its cell in Inicio's row. */
    var refocus by remember { mutableStateOf<String?>(null) }
    /** Where a menu's pick sends the focus instead of its own card (Ocultar: the card beside it). */
    var next by remember { mutableStateOf<String?>(null) }
    /** The app whose card has the focus (none on Inicio's cells), for Back. */
    var focusedApp by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val all = shown.orEmpty()
    val byName = remember(all) { all.associateBy { it.packageName } }
    val docked = order.mapNotNull { byName[it] }.filter { !it.hidden }
    val sections = GROUPS.mapNotNull { (group, name) ->
        all.filter { !it.hidden && it.group == group }.takeIf { it.isNotEmpty() }?.let { Triple(group, name, it) }
    }
    val hidden = all.filter { it.hidden }
    // Each app's row among the list's items (Inicio's row, then each section's heading and rows)
    val itemOf = HashMap<String, Int>().apply {
        var index = if (docked.isNotEmpty()) 1 else 0
        sections.forEach { (_, _, inGroup) ->
            index++
            inGroup.chunked(AppCards.ACROSS).forEach { row -> row.forEach { put(it.packageName, index) }; index++ }
        }
        if (hidden.isNotEmpty()) {
            index++
            hidden.chunked(AppCards.ACROSS).forEach { row -> row.forEach { put(it.packageName, index) }; index++ }
        }
    }

    fun stopMoving() {
        val name = moving ?: return
        moving = null
        byName[name]?.let { app -> onMoved(app, order.indexOf(name)) }
    }

    /** The focus on the next app of its section, else the one before, as [item] leaves its place. */
    fun beside(item: AllApp): String? {
        val near = (if (item.hidden) hidden else sections.firstOrNull { it.first == item.group }?.third.orEmpty())
        val at = near.indexOfFirst { it.packageName == item.packageName }
        return (near.getOrNull(at + 1) ?: near.getOrNull(at - 1))?.packageName
    }

    /** Desinstalar, asked once more: Back goes back to the app's menu ([from]). */
    fun askUninstall(item: AllApp, care: AppsCare, from: () -> Unit) {
        next = null
        menus.show(CardMenu(item.label.uppercase(), context.getString(R.string.app_uninstall_ask), listOf(
            MenuItem(Choice.REMOVE_APP, context.getString(R.string.app_uninstall)) {
                scope.launch {
                    val to = beside(item)
                    if (care.uninstall(item)) {
                        order = order - item.packageName
                        shown = shown?.filter { it.packageName != item.packageName }
                        refocus = to
                        menus.say(context.getString(R.string.app_uninstalled, item.label), Icons.trash)
                    } else menus.say(context.getString(R.string.app_not_done, item.label))
                }
            }), focusBack = { refocus = item.packageName }, back = from, note = context.getString(R.string.app_uninstall_note)))
    }

    fun menu(item: AllApp) {
        val inDock = item.packageName in order
        val groupName = GROUPS.firstOrNull { it.first == item.group }?.second ?: R.string.all_apps_other
        val lines = buildList {
            if (!item.hidden) {
                if (!inDock) add(MenuItem(Choice.OPEN_APP, context.getString(R.string.all_apps_pin), icon = Icons.pin) {
                    order = AppRow.add(AppRowState(order = order), item.packageName, setOf(item.packageName)).order
                    onPin(item, true)
                })
                else add(MenuItem(Choice.REMOVE_APP, context.getString(R.string.apps_remove), icon = Icons.close) {
                    order = order - item.packageName
                    onPin(item, false)
                })
                GROUPS.filter { it.first != item.group && it.first != AppGroup.OTHER }.forEach { (group, name) ->
                    add(MenuItem(Choice.MOVE_APP, context.getString(R.string.all_apps_move_to, context.getString(name))) {
                        shown = shown?.map { if (it.packageName == item.packageName) it.copy(group = group) else it }
                        onGroup(item, group)
                    })
                }
            }
            add(MenuItem(Choice.SORT_APPS, context.getString(if (item.hidden) R.string.all_apps_show else R.string.all_apps_hide),
                icon = if (item.hidden) Icons.eye else Icons.hidden) {
                // Hidden, the focus stays where it was
                next = beside(item)
                if (!item.hidden) order = order - item.packageName
                shown = shown?.map { if (it.packageName == item.packageName) it.copy(hidden = !item.hidden) else it }
                onHidden(item, !item.hidden)
            })
            add(MenuItem(Choice.OPEN_APP, context.getString(R.string.all_apps_info), icon = Icons.info) { onInfo(item) })
            if (care != null) {
                add(MenuItem(Choice.OPEN_APP, context.getString(R.string.app_close), icon = Icons.power) {
                    scope.launch {
                        val done = care.close(item)
                        menus.say(context.getString(if (done) R.string.app_closed else R.string.app_not_done, item.label), Icons.power)
                    }
                })
                if (care.removable(item)) add(MenuItem(Choice.REMOVE_APP, context.getString(R.string.app_uninstall)) {
                    menus.follow { askUninstall(item, care) { menu(item) } }
                })
            }
        }
        val eyebrow = context.getString(R.string.all_apps_menu_sub, context.getString(if (item.hidden) R.string.all_apps_hidden else groupName))
        next = null
        menus.show(CardMenu(eyebrow.uppercase(), item.label, lines, focusBack = {
            refocus = next ?: item.packageName
        }))
    }

    // The focus on the page as it opens, on the first card once the apps come (its row may take a frame or two to be
    // laid out); after a change or a menu, back on its app wherever it went. With no app at all, on the state's button
    LaunchedEffect(all.isNotEmpty(), shown != null) {
        if (all.isEmpty()) {
            runCatching { root.requestFocus() }
            if (shown == null) return@LaunchedEffect
        }
        if (refocus != null) return@LaunchedEffect
        val first = (sections.firstOrNull()?.third?.firstOrNull() ?: hidden.firstOrNull())?.packageName ?: NONE
        repeat(10) {
            if (runCatching { requester(first).requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            withFrameNanos { }
        }
    }
    LaunchedEffect(refocus, shown, order) {
        val name = refocus ?: return@LaunchedEffect
        refocus = null
        val at = itemOf[name]
        if (at != null && listState.layoutInfo.visibleItemsInfo.none { it.index == at }) {
            listState.scrollToItem(at)
            withFrameNanos { }
        }
        if (!runCatching { requester(name).requestFocus() }.getOrDefault(false)) {
            val first = sections.firstOrNull()?.third?.firstOrNull()
            if (first == null || !runCatching { requester(first.packageName).requestFocus() }.getOrDefault(false)) {
                runCatching { root.requestFocus() }
            }
        }
    }

    /** The first app of the first section (or of the hidden ones): where Back's first step takes the focus. */
    val firstApp = (sections.firstOrNull()?.third?.firstOrNull() ?: hidden.firstOrNull())?.packageName
    /** Back's first step: the page back at its top, the focus on its first app; false with no apps. */
    fun toFirst(): Boolean {
        val name = firstApp ?: return false
        scope.launch {
            listState.glideTo(0)
            if (!runCatching { requester(name).requestFocus() }.getOrDefault(false)) {
                withFrameNanos { }
                runCatching { requester(name).requestFocus() }
            }
        }
        return true
    }

    // The kit's scaffold on the plain ground (Brisa: a grid, a list, a search or a guide shows no artwork behind it)
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || event.key != Key.Back) return@onPreviewKeyEvent false
            // A cell carried along is left where it is; else Back as on every page of rows: to the first app, the page
            // back at its top, and from there out
            if (moving != null) stopMoving()
            else backOnRows(atStart = firstApp == null || focusedApp == firstApp, toStart = { toFirst() }, out = onBack)
            true
        }
        .focusRequester(root)
        .focusable(), canvas = { BrisaGround() }, shade = false) {
        PageHead(stringResource(R.string.all_apps_title)) {
            // What OK does on a card, while the focus is on one: Inicio's row says its own
            if (focusedApp != null) KeyCaps(stringResource(R.string.all_apps_hint), Modifier.align(Alignment.CenterVertically).padding(start = Space.S28.dp))
        }
        // While the apps are read: the page's wait. No app on the TV to show: the kit's state
        PageLoading(shown == null)
        if (shown != null && all.isEmpty()) {
            NothingState(Icons.grid, stringResource(R.string.all_apps_none), Modifier.offset(GUTTER.dp, STATES_TOP.dp),
                action = StateAction(stringResource(R.string.full_text_back), Icons.arrowLeft, onBack),
                button = Modifier.focusRequester(requester(NONE)).nudge(first = true, last = true))
        }

        // The list under the page's head: a row or a heading going up fades and ends right under the head's words
        val heading = remember(density) { with(density) { Passing(HEAD_ROOM.dp.toPx(), 0f, HEADING_FADE.dp.toPx()) } }
        val cards = remember(density) { with(density) { Passing(HEAD_ROOM.dp.toPx(), 0f, ROW_FADE.dp.toPx()) } }
        // A focused row settles with the row before it whole over it, and that one's heading, the page resting at its top where
        // the first rows are and at its foot where the last are
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(ROOM_OVER.dp, ROOM_UNDER.dp, list = listState)) {
            LazyColumn(state = listState, modifier = Modifier.offset(y = LIST_TOP.dp).size(PageGrid.W.dp, (PageGrid.H - LIST_TOP).dp),
                contentPadding = PaddingValues(top = HEAD_ROOM.dp, bottom = FOOT.dp)) {
                if (docked.isNotEmpty()) item(key = "dock") {
                    DockOrder(docked, moving, hint = focusedApp == null, Modifier.passing(cards), requester = ::requester,
                        // Inicio's row is the page's first: a cell that takes the focus shows the page from its top
                        onFocused = {
                            focusedApp = null
                            scope.launch {
                                if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) listState.glideTo(0)
                            }
                        },
                        onClick = { app ->
                            if (moving == app.packageName) stopMoving() else moving = app.packageName
                        },
                        onStep = { app, by ->
                            val at = order.indexOf(app.packageName)
                            val to = at + by
                            // Along the apps on Inicio, never past the Play Store's place while it closes the row
                            if (at >= 0 && to in order.indices && order[to] in byName) {
                                order = order.toMutableList().apply { removeAt(at); add(to, app.packageName) }
                            }
                        })
                }
                // Each section under its heading, every row's (RowHeading); the hidden ones' last
                val groups = sections.map { (group, name, inGroup) -> Triple(group.name, name, inGroup) } +
                    listOfNotNull(hidden.takeIf { it.isNotEmpty() }?.let { Triple("hidden", R.string.all_apps_hidden, it) })
                groups.forEachIndexed { index, (key, name, inGroup) ->
                    item(key = "head-$key") {
                        RowHeading(stringResource(name), Modifier
                            .passing(heading)
                            .padding(start = GUTTER.dp, end = GUTTER.dp, top = if (index > 0 || docked.isNotEmpty()) SECTION_GAP.dp else 0.dp,
                                bottom = HEADING_GAP.dp))
                    }
                    val rows = inGroup.chunked(AppCards.ACROSS)
                    rows.forEachIndexed { rowIndex, row ->
                        item(key = "row-$key-$rowIndex") {
                            CardRow(row, order, Modifier.passing(cards).padding(bottom = if (rowIndex < rows.lastIndex) AppCards.GAP.dp else 0.dp),
                                requester = ::requester, onOpen = onOpen, onMenu = { menu(it) }, onFocused = {
                                    focusedApp = it.packageName
                                    AppCatalog.near(context, it.packageName)
                                })
                        }
                    }
                }
            }
        }
    }
}

/** The state's button's key among the page's requesters, where the TV has no app to show. */
private const val NONE = "none"

/**
 * Where the list's window starts, right under the head's words, and its first line in it: the page's content's
 * ([PageGrid.CONTENT_TOP]); under its last row, what every page keeps clear and a focused card's light.
 */
private const val LIST_TOP = PageGrid.TOP + PageGrid.TITLE_H + Space.S8
private const val HEAD_ROOM = PageGrid.CONTENT_TOP + Space.S24 - LIST_TOP
private const val FOOT = PageGrid.BOTTOM + Space.S16
/** Between a heading and what it names, the dock's on Inicio; between a section's cards and the next one's heading. */
private const val HEADING_GAP = Space.S12
private const val SECTION_GAP = PageGrid.SHELF_GAP
/** Over a focused row in the list: the last section's row whole with its heading; under it, the next row's start. */
private const val ROOM_OVER = HEAD_ROOM + ROW_HEADING_H + HEADING_GAP + AppCards.H + SECTION_GAP + ROW_HEADING_H + HEADING_GAP
private const val ROOM_UNDER = 84
/** How far a row, or a heading (its words cut sooner), goes past the first line while it fades away. */
/** The dock's keys level with its heading's capitals. */
private const val DOCK_HINT_UP = 9
private const val ROW_FADE = 90
private const val HEADING_FADE = 32

/**
 * Aplicaciones en Inicio: its heading, what the keys do at its end, and under it a cell for each app in the dock's order
 * ([AppCell]: its icon and its name), from edge to edge as every row; the one carried along ([moving]) lifted, with its arrows.
 */
@Composable
private fun DockOrder(apps: List<AllApp>, moving: String?, hint: Boolean, modifier: Modifier, requester: (String) -> FocusRequester,
                      onFocused: () -> Unit, onClick: (AllApp) -> Unit, onStep: (AllApp, Int) -> Unit) {
    val rowState = rememberLazyListState()
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.padding(horizontal = GUTTER.dp)) {
            RowHeading(stringResource(R.string.all_apps_dock))
            if (hint) KeyCaps(stringResource(if (moving != null) R.string.all_apps_dock_moving else R.string.all_apps_dock_hint),
                Modifier.align(Alignment.TopEnd).offset(y = -DOCK_HINT_UP.dp))
        }
        // The cells keep a little room round the focused one as they slide along (the list's KeepRoom, its own)
        CompositionLocalProvider(LocalBringIntoViewSpec provides
            rememberKeepRoom((GUTTER + Space.S24).dp, (GUTTER + SELECT_H).dp, list = rowState)) {
            LightRow(state = rowState, modifier = Modifier.padding(top = HEADING_GAP.dp),
                contentPadding = PaddingValues(start = GUTTER.dp, end = GUTTER.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.S12.dp)) {
                itemsIndexed(apps, key = { _, app -> "chip-" + app.packageName }) { index, app ->
                    AppCell(app.label, app.icon ?: app.banner, Color(app.colour), lifted = moving == app.packageName,
                        onClick = { onClick(app) },
                        modifier = Modifier
                            .animateItem(fadeInSpec = null, placementSpec = Carries.place(), fadeOutSpec = null)
                            .focusRequester(requester("chip-" + app.packageName))
                            .nudge(first = index == 0, last = index == apps.lastIndex)
                            .onPreviewKeyEvent { event ->
                                if (moving != app.packageName || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionLeft -> { onStep(app, -1); true }
                                    Key.DirectionRight -> { onStep(app, 1); true }
                                    Key.DirectionUp, Key.DirectionDown -> true
                                    else -> false
                                }
                            },
                        onFocused = { if (it) onFocused() })
                }
            }
        }
        // The cell carried along keeps the focus as the cells change places, the row gliding with it
        LaunchedEffect(moving, apps) {
            val name = moving ?: return@LaunchedEffect
            val at = apps.indexOfFirst { it.packageName == name }
            if (at >= 0) {
                runCatching { rowState.glideTo(maxOf(0, at - 3)) }
                runCatching { requester("chip-$name").requestFocus() }
            }
        }
    }
}

/** A row of a section's cards: Left and Right keep to it (a nudge at its ends), never jumping to another section. */
@Composable
private fun CardRow(row: List<AllApp>, dock: List<String>, modifier: Modifier, requester: (String) -> FocusRequester,
                    onOpen: (AllApp) -> Unit, onMenu: (AllApp) -> Unit, onFocused: (AllApp) -> Unit) {
    Row(modifier.padding(horizontal = GUTTER.dp), horizontalArrangement = Arrangement.spacedBy(AppCards.GAP.dp)) {
        row.forEachIndexed { index, app ->
            AppCard(app.label, app.banner, app.icon, Color(app.colour), onClick = { onOpen(app) },
                modifier = Modifier
                    .focusRequester(requester(app.packageName))
                    .nudge(first = index == 0, last = index == row.lastIndex),
                app = app.packageName, onHome = app.packageName in dock && !app.hidden, quiet = app.hidden,
                onLongClick = { onMenu(app) }, onFocused = { if (it) onFocused(app) })
        }
    }
}
