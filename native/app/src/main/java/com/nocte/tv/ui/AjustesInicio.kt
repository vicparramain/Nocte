package com.nocte.tv.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.setup.AppsOnly
import com.nocte.tv.apps.TvListings
import com.nocte.tv.daily.AiRows
import com.nocte.tv.jellyfin.InicioRows
import com.nocte.tv.jellyfin.Libraries
import com.nocte.tv.resumen.ResumenKeeper
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Opening
import com.nocte.tv.ui.look.OpeningSound
import com.nocte.tv.ui.look.Sounds
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import com.nocte.tv.ui.look.RowButton
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.carried
import com.nocte.tv.ui.look.helps
import com.nocte.tv.ui.look.innerRing
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.launch

/**
 * Ajustes › Inicio as the device keeps it (Kodyfin's row_<name> switches): the rows
 * hidden and the household's order of the rows (Nocte's own: Kodyfin had none). Inicio reads them as it lists its rows (a hidden row asks for nothing) and loads its rows
 * again when one changes ([version]).
 */
object InicioPrefs {
    /**
     * The rows a switch can hide, in Inicio's first order (the household's, approved on 8 December 2026: Seguir viendo,
     * Recomendado en YouTube (Kodyfin's place for it, under Seguir viendo; asked for on 11 December 2026), Top 10, Mi lista
     * (28 December 2026), Elegidas para ti, Porque viste, the first themed row, Ahora en directo, Recomendado para ti, the new films and
     * series, Seguir escuchando, the second themed row, Explorar por género, De tus géneros, Próximamente, Seguir jugando,
     * the third themed row, Termina la saga, Bibliotecas and a row per library). Seguir viendo always shows.
     */
    val ROWS = listOf(InicioRows.YOUTUBE, InicioRows.TOP10, InicioRows.MY_LIST, AiRows.CHOSEN_KEY, InicioRows.BECAUSE, AiRows.THEMED_KEY, InicioRows.LIVE,
        InicioRows.RECOMMENDED, InicioRows.MOVIES, InicioRows.SERIES, InicioRows.LISTENING, InicioRows.GENRES,
        InicioRows.UNWATCHED, InicioRows.UPCOMING, InicioRows.GAMES, InicioRows.SAGA, Libraries.TILES_KEY, Libraries.ROWS_KEY)

    /** Every switch kept: the rows', and those of what the desktop holds. */
    private val SWITCHES: List<String> get() = listOf(APPS_ROW, InicioRows.LISTENING_ROW) + ROWS

    /** Inicio's rows in their first order (Server.inicio's): what Ajustes lists and moves. */
    val ORDER: List<String> get() = listOf(CONTINUE) + ROWS

    /**
     * Inicio without Jellyfin's rows in their first order (setup/AppsOnly's): Ahora en directo, Seguir viendo,
     * Seguir escuchando, Seguir jugando. Their order is kept apart from Jellyfin's Inicio's, as its rows are others.
     */
    val ORDER_ALONE: List<String> get() = AppsOnly.ROWS

    /** Inicio's order until 8 December 2026, which an order saved then was moved from (the rows placed by hand). */
    private val FORMER = listOf("continue", "top10", "picks", "because", "themed", "movies", "series", "upcoming", "saga")

    const val CONTINUE = InicioRows.CONTINUE

    /**
     * The household's first apps on Inicio's dock, hidden by a switch of their own ("dock_apps" since the desktop; the
     * "apps" kept before it was the row of banners', another thing).
     */
    const val APPS_ROW = "dock_apps"
    /** How many of them the dock shows, as the household chooses; the dock shrinks to hold them (dockScale). */
    val APPS_CHOICES = listOf(4, 6, 8, 10)
    const val APPS = 8

    private const val FILE = "inicio"
    private const val HIDDEN = "hidden"
    private const val ORDERED = "order"
    private const val MOVED = "moved"
    private const val ORDERED_ALONE = "order_alone"
    private const val MOVED_ALONE = "moved_alone"
    private const val BY_HOUR = "by_hour"
    private const val DOCK_APPS = "dock_apps_shown"

    private var loaded = false
    private var hiddenRows by mutableStateOf(emptySet<String>())
    private var orderKeys by mutableStateOf(emptyList<String>())
    private var movedKeys by mutableStateOf(emptySet<String>())
    private var orderAlone by mutableStateOf(emptyList<String>())
    private var movedAlone by mutableStateOf(emptySet<String>())
    private var hourly by mutableStateOf(true)
    private var appsShown by mutableIntStateOf(APPS)
    /** Changes as a row is hidden, shown or moved, so Inicio lists its rows again. */
    var version by mutableIntStateOf(0)
        private set

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun load(context: Context) = synchronized(this) {
        if (loaded) return@synchronized
        val prefs = prefs(context)
        hiddenRows = prefs.getString(HIDDEN, null).orEmpty().split(',').filter { it in SWITCHES }.toSet()
        orderKeys = prefs.getString(ORDERED, null).orEmpty().split(',').filter { it.isNotBlank() }
        // An order saved before the rows placed by hand were kept: those the household moved from Inicio's order of then
        movedKeys = prefs.getString(MOVED, null)?.split(',')?.filter { it.isNotBlank() }?.toSet()
            ?: RowOrder.moved(orderKeys, FORMER)
        orderAlone = prefs.getString(ORDERED_ALONE, null).orEmpty().split(',').filter { it.isNotBlank() }
        movedAlone = prefs.getString(MOVED_ALONE, null).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        hourly = prefs.getBoolean(BY_HOUR, true)
        appsShown = prefs.getInt(DOCK_APPS, APPS).takeIf { it in APPS_CHOICES } ?: APPS
        loaded = true
    }

    /** The rows hidden. */
    fun hidden(context: Context): Set<String> {
        load(context)
        return hiddenRows
    }

    fun setHidden(context: Context, row: String, hidden: Boolean) {
        load(context)
        val rows = if (hidden) hiddenRows + row else hiddenRows - row
        if (rows == hiddenRows) return
        hiddenRows = rows
        prefs(context).edit().putString(HIDDEN, SWITCHES.filter { it in rows }.joinToString(",")).apply()
        version++
    }

    /**
     * Whether Inicio's dock holds the household's first apps and Todas las apps: on until switched off. Off, neither is there (the
     * household, 31 December 2026: «debería eliminar también el icono de apps en el dock»), and Buscar finds them.
     */
    fun appsRow(context: Context): Boolean {
        load(context)
        return APPS_ROW !in hiddenRows
    }

    /** How many apps the dock shows ([APPS_CHOICES]). */
    fun dockApps(context: Context): Int {
        load(context)
        return appsShown
    }

    fun setDockApps(context: Context, many: Int) {
        load(context)
        if (many == appsShown || many !in APPS_CHOICES) return
        appsShown = many
        prefs(context).edit().putInt(DOCK_APPS, many).apply()
        version++
    }

    /**
     * Every row's key in the household's order ([RowOrder.effective]): the rows they placed by hand where they put them,
     * the others in Inicio's own order (a row new since in its place there). [alone]: Inicio without Jellyfin's rows.
     */
    fun order(context: Context, alone: Boolean = false): List<String> {
        load(context)
        return if (alone) RowOrder.effective(orderAlone, movedAlone, ORDER_ALONE) else RowOrder.effective(orderKeys, movedKeys, ORDER)
    }

    /** The rows the household placed by hand (Mover): Inicio según la hora leaves them where they are. */
    fun pinned(context: Context): Set<String> {
        load(context)
        return movedKeys
    }

    /** The order as Mover left it, [moved] placed by hand; [alone], Inicio without Jellyfin's. */
    fun setOrder(context: Context, keys: List<String>, moved: String, alone: Boolean = false) {
        load(context)
        if (keys == order(context, alone)) return
        if (alone) {
            orderAlone = keys
            movedAlone = movedAlone + moved
            prefs(context).edit().putString(ORDERED_ALONE, keys.joinToString(","))
                .putString(MOVED_ALONE, movedAlone.joinToString(",")).apply()
        } else {
            orderKeys = keys
            movedKeys = movedKeys + moved
            prefs(context).edit().putString(ORDERED, keys.joinToString(",")).putString(MOVED, movedKeys.joinToString(",")).apply()
        }
        version++
    }

    /** Whether Inicio's rows follow the time of day (Inicio según la hora, [HourOrder]): on until switched off. */
    fun byHour(context: Context): Boolean {
        load(context)
        return hourly
    }

    fun setByHour(context: Context, on: Boolean) {
        load(context)
        if (on == hourly) return
        hourly = on
        prefs(context).edit().putBoolean(BY_HOUR, on).apply()
        version++
    }

}

/** Whether Ajustes › Inicio lists [row] among Filas: its source is on, and it stands under the desktop ([underDesk]). */
private fun rowListed(row: String): Boolean = underDesk(row) && Sources.rowOn(row)

/** The household's order of Inicio's rows, pure (RowOrderTest). */
object RowOrder {
    /**
     * The order Inicio shows: the rows the household placed by hand ([pinned]) where [saved] has them, and the others in
     * [first]'s order in the places left. So Inicio's own order, when it changes, moves every row but those.
     */
    fun effective(saved: List<String>, pinned: Set<String>, first: List<String>): List<String> {
        val arranged = arrange(saved, first)
        val free = first.filter { it !in pinned }.iterator()
        return arranged.map { if (it in pinned) it else free.next() }
    }

    /**
     * The rows moved by hand in [saved] from [former] (the order it was moved from): the fewest that, taken out, leave the
     * rest in [former]'s order (the rows not in a longest common subsequence of both).
     */
    fun moved(saved: List<String>, former: List<String>): Set<String> {
        val kept = saved.filter { it in former }.distinct()
        if (kept.isEmpty()) return emptySet()
        val at = kept.map { former.indexOf(it) }
        // The longest run of rows still in [former]'s order: its rows were not moved
        val length = IntArray(at.size) { 1 }
        val previous = IntArray(at.size) { -1 }
        for (i in at.indices) for (j in 0 until i) {
            if (at[j] < at[i] && length[j] + 1 > length[i]) {
                length[i] = length[j] + 1
                previous[i] = j
            }
        }
        val still = HashSet<String>()
        var i = length.indices.maxByOrNull { length[it] } ?: return emptySet()
        while (i >= 0) {
            still += kept[i]
            i = previous[i]
        }
        return kept.toSet() - still
    }

    /**
     * The household's order: the [saved] keys Inicio still has, in their order, and each of [first] they
     * lack (a row new since) right after the row it follows in [first], or first of all.
     */
    fun arrange(saved: List<String>, first: List<String>): List<String> {
        val result = saved.filter { it in first }.distinct().toMutableList()
        first.forEachIndexed { index, key ->
            if (key in result) return@forEachIndexed
            val before = first.subList(0, index).lastOrNull { it in result }
            result.add(if (before == null) 0 else result.indexOf(before) + 1, key)
        }
        return result
    }

    /**
     * [item] moved [by] one place among those [listed] (Mover's Up and Down): past the next listed one, the others (of a
     * source off, not shown) keeping their places in [order] round it. [order] as it was at either end.
     */
    fun <T> step(order: List<T>, item: T, by: Int, listed: (T) -> Boolean): List<T> {
        val shown = order.filter(listed)
        val at = shown.indexOf(item)
        val to = (at + by).coerceIn(0, shown.lastIndex)
        if (at < 0 || to == at) return order
        val past = shown[to]
        val without = order - item
        val index = without.indexOf(past) + if (by > 0) 1 else 0
        return without.toMutableList().apply { add(index, item) }
    }

    /**
     * [rows], in Inicio's first order, as [order] puts their keys. A key of several rows of a day
     * ("themed:2") goes by its part before the colon, and only its first row moves with it: the others keep
     * their places among the rows, as Inicio spreads them (the themed rows after Porque viste, Series and
     * Próximamente). A row whose key [order] lacks stays right after the row it follows.
     */
    fun <T> sort(rows: List<T>, order: List<String>, key: (T) -> String): List<T> {
        var last = -1.0
        val placed = HashSet<String>()
        val ranked = rows.map { row ->
            val stem = key(row).substringBefore(':')
            val at = if (placed.add(stem)) order.indexOf(stem) else -1
            last = if (at >= 0) at.toDouble() else last + .001
            row to last
        }
        return ranked.sortedBy { it.second }.map { it.first }
    }
}

/**
 * One of Inicio's rows in Ajustes › Inicio, or one of the menu's places: its switch ([shown]; null for a row always shown,
 * which says so) and its Mover, ringed in the accent while [lifted], and scrolled into view as it is carried past the
 * pane's edge. Its Mover tells the bar where it is ([place]) and the keys ([hint]): Mover's, or the move's while it is
 * lifted, each step saying the new place (with Mover's keys, the bar went back to them at the first step: the shots, 29
 * December 2026). A composable of its own, so the pane composed ahead (AheadHost) can pause between rows, and a move
 * composes again only the rows it changes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeRowSetting(label: String, index: Int, lifted: Boolean, shown: Boolean?, always: String, moveLabel: String,
                           place: String, hint: String, help: String? = null, onSwitch: () -> Unit, onMove: () -> Unit) {
    val look = LocalLook.current
    val into = remember { BringIntoViewRequester() }
    if (lifted) LaunchedEffect(index) { runCatching { into.bringIntoView() } }
    Row(Modifier.fillMaxWidth().bringIntoViewRequester(into).carried(lifted, glides = true), verticalAlignment = Alignment.CenterVertically) {
        val ringed = Modifier
            .weight(1f)
            .drawWithContent {
                drawContent()
                if (lifted) innerRing(Ink.mid, 20.dp.toPx(), 3.dp.toPx())
            }
        if (shown != null) SwitchSetting(label, shown, help, ringed) { onSwitch() }
        else ValueSetting(label, always, help, ringed)
        RowButton(Icons.reorder, moveLabel, onClick = onMove, modifier = Modifier.padding(start = Space.S12.dp).helps(place, hint))
    }
}

/**
 * Ajustes › Inicio as Vesper Home's pane: Tu perfil first ([onPerfil]; not without Jellyfin, whose data it is) and Tu
 * resumen's summaries when there are some (OK opens one: [onResumen]),
 * El tiempo (Ciudad del tiempo: Automático, by the network, or the city typed, whose OK opens its dialog over the page:
 * [onCity], with the row to go back to; the pane's first element where Ajustes opened for it, [atCity]), Escritorio (the switches
 * of what its plates and its dock hold, and Widgets, all of them; Añadir widget, the last widget taken off brought back, and the first ones again), Filas (Inicio's rows in the household's order, each with its switch and Mover beside it), Inicio según la
 * hora, Tus servicios en Seguir viendo and Menos animaciones (the libraries left for Ajustes › Tu Jellyfin on 28 December 2026, JellyfinPanel). What each is for goes to
 * the bar at the pane's foot.
 *
 * Mover lifts its row, ringed in the accent: Up and Down carry it, OK leaves it there and Back puts it back as it was, as
 * Aplicaciones' Mover does; the bar says where it is. The order is kept as it is left and Inicio lists its rows again.
 * While a row moves the screen leaves the keys to the panel ([onMoving]).
 *
 * The rows are those of the Inicio on show (native/docs/roadmap.md, step 3): Jellyfin's, or without Jellyfin its own
 * (Tus canales, and no Inicio según la hora), each of a source that is on (Ajustes › Fuentes). Dock, after them, lists the dock's places of the sources on: each with its switch
 * (shown or hidden on the dock) and its Mover, as the rows'; Buscar and Mi lista stand over the desktop's clock, and Ajustes in Panel
 * rápido.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePanel(first: FocusRequester, onMoving: (Boolean) -> Unit, onResumen: (String) -> Unit = {}, onPerfil: () -> Unit = {},
              onCity: (FocusRequester) -> Unit = {}, atCity: Boolean = false) {
    val context = LocalContext.current
    val look = LocalLook.current
    val bar = LocalSettingsBar.current
    var hidden by remember { mutableStateOf(InicioPrefs.hidden(context)) }
    /**
     * Inicio without Jellyfin on show (Jellyfin off in Fuentes, or the wizard's Ahora no: none connected, which outside the
     * wizard is the same), its own rows and their order.
     */
    val alone = AppsOnly.on || !Sources.on(Source.JELLYFIN)
    var order by remember(alone) { mutableStateOf(InicioPrefs.order(context, alone)) }
    var moving by remember { mutableStateOf<String?>(null) }
    var before by remember { mutableStateOf(emptyList<String>()) }
    /** The dock's places in the household's order (Dock), the one being moved, and the order before it moved. */
    var places by remember { mutableStateOf(Sources.ordered(Sources.placeOrder)) }
    var movingPlace by remember { mutableStateOf<Place?>(null) }
    var placesBefore by remember { mutableStateOf(emptyList<Place>()) }
    /** A row or a place is being moved: every other row waits. */
    fun busy() = moving != null || movingPlace != null
    /** Tu resumen's summaries offered today, first in the panel (Kodyfin's TU RESUMEN group): OK opens one. */
    val summaries = remember { ResumenKeeper.ready(context) }
    /** El tiempo's row comes first with neither Tu perfil nor summaries (no Jellyfin); the rows' list follows it. */
    val firstRow = alone && summaries.isEmpty()
    val cityRow = remember { FocusRequester() }
    val addRow = remember { FocusRequester() }
    val menus = LocalCardMenus.current
    /** The desktop's widgets there may be: those of the sources on. */
    val asks = remember { com.nocte.tv.ai.BuscarAsk.available(context) }
    val sourcesVersion = Sources.version
    val offered = remember(sourcesVersion, asks, alone) { widgetsOffered(alone, asks) }
    // Gone while a row moves (the screen left): the screen takes its keys back
    DisposableEffect(Unit) { onDispose { if (busy()) onMoving(false) } }
    val labels = mapOf(
        InicioPrefs.CONTINUE to stringResource(R.string.row_continue),
        InicioRows.YOUTUBE to stringResource(R.string.row_youtube),
        InicioRows.TOP10 to stringResource(R.string.row_top10),
        InicioRows.MY_LIST to stringResource(R.string.place_my_list),
        AiRows.CHOSEN_KEY to stringResource(R.string.row_chosen),
        InicioRows.BECAUSE to stringResource(R.string.row_because, "…"),
        AiRows.THEMED_KEY to stringResource(R.string.row_themed),
        // Without Jellyfin the channels row is Tus canales, as Inicio calls it there
        InicioRows.LIVE to stringResource(if (alone) R.string.row_live_note else R.string.row_live),
        InicioRows.RECOMMENDED to stringResource(R.string.row_recommended),
        InicioRows.MOVIES to stringResource(R.string.row_new_movies),
        InicioRows.SERIES to stringResource(R.string.row_new_episodes),
        InicioRows.LISTENING to stringResource(R.string.row_listening),
        InicioRows.GENRES to stringResource(R.string.row_genres),
        InicioRows.UNWATCHED to stringResource(R.string.row_unwatched),
        InicioRows.UPCOMING to stringResource(R.string.row_upcoming),
        InicioRows.GAMES to stringResource(R.string.row_games),
        InicioRows.SAGA to stringResource(R.string.row_finish_saga),
        Libraries.TILES_KEY to stringResource(R.string.row_libraries),
        Libraries.ROWS_KEY to stringResource(R.string.row_library_rows),
        InicioPrefs.APPS_ROW to stringResource(R.string.row_your_apps),
    )
    var hourly by remember { mutableStateOf(InicioPrefs.byHour(context)) }
    val scope = rememberCoroutineScope()
    /**
     * Android's TV listings (READ_TV_LISTINGS), which Tus servicios en Seguir viendo and Recomendado en YouTube read: asked
     * with Android's own question as either is turned on; refused, both stay off and the bar says where Android keeps it.
     */
    var listings by remember { mutableStateOf(TvListings.granted(context)) }
    var refused by remember { mutableStateOf(false) }
    var servicesOn by remember { mutableStateOf(TvRows.servicesWanted(context)) }
    val askListings = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        listings = granted
        refused = !granted
        Out.i("ajustes: the TV's listings ${if (granted) "granted" else "refused"}")
        if (granted) scope.launch { TvRows.refresh(context) }
        else bar.say(context.getString(R.string.home_listings_refused, context.getString(R.string.app_name)), failed = true)
    }
    val moverHint = stringResource(R.string.settings_hint_mover)

    /** The rows listed: those of the sources on under the desktop, the others keeping their places in [order] unseen. */
    val listed = order.filter(::rowListed)
    val listedPlaces = places.filter { Sources.placeOn(it) }

    fun placeOf(row: String) = context.getString(R.string.settings_row_place, labels[row] ?: row, listed.indexOf(row) + 1, listed.size)

    fun placeLine(place: Place) = context.getString(R.string.settings_row_place, context.getString(place.label),
        listedPlaces.indexOf(place) + 1, listedPlaces.size)

    fun step(by: Int) {
        val row = moving ?: return
        order = RowOrder.step(order, row, by, ::rowListed)
    }

    fun endMoving(keep: Boolean) {
        val row = moving ?: return
        moving = null
        onMoving(false)
        if (keep) InicioPrefs.setOrder(context, order, moved = row, alone = alone) else order = before
        // Its Mover keeps the focus: the bar says where the row is now
        bar.point(placeOf(row), moverHint)
    }

    fun stepPlace(by: Int) {
        val place = movingPlace ?: return
        places = RowOrder.step(places, place, by) { Sources.placeOn(it) }
    }

    fun endPlace(keep: Boolean) {
        val place = movingPlace ?: return
        movingPlace = null
        onMoving(false)
        if (keep) Sources.setPlaceOrder(context, places) else places = placesBefore
        bar.point(placeLine(place), moverHint)
    }

    // While a row or a place moves, the bar says where it is and the keys a move takes
    val moveHint = stringResource(R.string.settings_hint_move)
    val movingAt = moving?.let { placeOf(it) } ?: movingPlace?.let { placeLine(it) }
    LaunchedEffect(movingAt) { movingAt?.let { bar.point(it, moveHint) } }

    PaneList(Modifier.onPreviewKeyEvent { event ->
        if (!busy() || event.key !in MOVE_KEYS) return@onPreviewKeyEvent false
        val row = moving != null
        if (event.type == KeyEventType.KeyDown) when (event.key) {
            Key.DirectionUp -> if (row) step(-1) else stepPlace(-1)
            Key.DirectionDown -> if (row) step(1) else stepPlace(1)
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (row) endMoving(keep = true) else endPlace(keep = true)
            Key.Back, Key.Escape -> if (row) endMoving(keep = false) else endPlace(keep = false)
        }
        true
    }) {
        if (!firstRow) {
            PaneSection(stringResource(R.string.perfil_group), first = true)
            if (!alone) ValueSetting(stringResource(R.string.perfil_title), stringResource(R.string.perfil_row_value),
                stringResource(R.string.perfil_row_sub), if (atCity) Modifier else Modifier.focusRequester(first), chevron = true) {
                if (!busy()) onPerfil()
            }
            summaries.forEachIndexed { index, summary ->
                val value = stringResource(R.string.resumen_row_value, summary.hours,
                    pluralStringResource(R.plurals.resumen_films_count, summary.films, summary.films),
                    pluralStringResource(R.plurals.resumen_episodes_count, summary.episodes, summary.episodes))
                ValueSetting(ResumenKeeper.title(context, summary), value, null,
                    if (alone && index == 0 && !atCity) Modifier.focusRequester(first) else Modifier) {
                    if (!busy()) onResumen(summary.key)
                }
            }
        }
        // El tiempo junto al reloj: the network's place, or a city typed here (never one from anywhere else)
        PaneSection(stringResource(R.string.weather_group), first = firstRow)
        val city = WeatherKeeper.city
        val cityLabel = city?.let { Weather.cityLabel(it) }
        // A long name cut at the row's right shows whole in the bar
        ValueSetting(stringResource(R.string.weather_city_row), cityLabel ?: stringResource(R.string.weather_city_auto),
            helpOf(cityLabel, stringResource(R.string.weather_city_sub)),
            Modifier.focusRequester(cityRow).then(if (firstRow || atCity) Modifier.focusRequester(first) else Modifier)) {
            if (!busy()) onCity(cityRow)
        }
        // A row hidden by its switch; Recomendado en YouTube shows only with Android's TV listings too
        fun rowShown(row: String) = when {
            row !in InicioPrefs.ROWS -> true
            else -> InicioRows.switchOf(row) !in hidden && (row != InicioRows.YOUTUBE || listings)
        }
        // The desktop: what its row of plates and its dock hold, each switched on or off (their places are its own); Seguir
        // viendo is always there
        val desktop = listOf(InicioRows.LISTENING, InicioRows.GAMES, InicioPrefs.APPS_ROW).filter { Sources.rowOn(it) }
        PaneSection(stringResource(R.string.home_desktop))
        for (row in desktop) key(row) {
            SwitchSetting(labels[row] ?: row, row !in hidden, stringResource(if (row == InicioPrefs.APPS_ROW) R.string.home_dock_apps_note
                else R.string.home_plates_note)) {
                if (busy()) return@SwitchSetting
                InicioPrefs.setHidden(context, row, row !in hidden)
                hidden = InicioPrefs.hidden(context)
            }
            if (row == InicioPrefs.APPS_ROW && row !in hidden) ChoiceSetting(stringResource(R.string.home_dock_apps), InicioPrefs.APPS_CHOICES.map { it to it.toString() },
                InicioPrefs.dockApps(context), stringResource(R.string.home_dock_apps_many_note)) { if (!busy()) InicioPrefs.setDockApps(context, it) }
        }
        // Its widgets, all of them on or off: off, they wait as they were laid out. They are moved and changed where they stand
        // (OK held on one); here one is added, off too (it brings them back), and the last one taken off comes back
        val widgetsOn = remember(WidgetStore.version) { WidgetStore.on(context) }
        SwitchSetting(stringResource(R.string.home_widgets), widgetsOn, stringResource(R.string.home_widgets_switch_note)) {
            if (!busy()) WidgetStore.setOn(context, !widgetsOn)
        }
        val spots = remember(WidgetStore.version, offered) { WidgetStore.laid(context, offered) }
        val left = WidgetLayout.left(spots, offered)
        ValueSetting(stringResource(R.string.widget_add), stringResource(R.string.settings_rows_shown, spots.size, offered.size),
            stringResource(R.string.home_widgets_note), Modifier.focusRequester(addRow), chevron = left.isNotEmpty()) {
            if (busy() || left.isEmpty()) return@ValueSetting
            menus.pick(context, context.getString(R.string.home_desktop), context.getString(R.string.widget_add), left,
                focusBack = { runCatching { addRow.requestFocus() } }, back = null) { kind ->
                WidgetLayout.add(spots, kind)?.let {
                    WidgetStore.keep(context, it, offered)
                    if (!widgetsOn) WidgetStore.setOn(context, true)
                }
            }
        }
        WidgetStore.last(context, spots, offered)?.let { (kind, with) ->
            ValueSetting(stringResource(R.string.home_widgets_back), stringResource(kind.words), stringResource(R.string.home_widgets_back_note)) {
                if (busy()) return@ValueSetting
                WidgetStore.keep(context, with, offered)
                if (!widgetsOn) WidgetStore.setOn(context, true)
                // The row goes with it: the focus stays beside it
                runCatching { addRow.requestFocus() }
            }
        }
        ValueSetting(stringResource(R.string.home_widgets_reset), "", stringResource(R.string.home_widgets_reset_note)) {
            if (busy()) return@ValueSetting
            WidgetStore.reset(context)
            bar.say(context.getString(R.string.home_widgets_reset_done))
        }
        // Buenos días, the first time the TV comes on in the morning (dream/Morning.kt)
        val morning = com.nocte.tv.dream.Morning.on(context)
        SwitchSetting(stringResource(R.string.morning), morning, stringResource(R.string.morning_note)) {
            if (!busy()) com.nocte.tv.dream.Morning.set(context, !morning)
        }
        PaneSection(stringResource(R.string.home_rows), stringResource(R.string.settings_rows_shown, listed.count(::rowShown), listed.size))
        val moveLabel = stringResource(R.string.home_move)
        val always = stringResource(R.string.home_row_always)
        listed.forEachIndexed { index, row ->
            key(row) {
                val allowed = row != InicioRows.YOUTUBE || listings
                val shown = if (row in InicioPrefs.ROWS) rowShown(row) else null
                HomeRowSetting(labels[row] ?: row, index, lifted = moving == row, shown = shown, always = always,
                    moveLabel = moveLabel, place = placeOf(row), hint = if (moving == row) moveHint else moverHint,
                    onSwitch = {
                        if (!busy() && shown != null) {
                            InicioPrefs.setHidden(context, InicioRows.switchOf(row), shown)
                            hidden = InicioPrefs.hidden(context)
                            if (!shown && !allowed) askListings.launch(TvListings.PERMISSION)
                        }
                    },
                    onMove = {
                        if (!busy()) {
                            before = order
                            moving = row
                            onMoving(true)
                        }
                    })
            }
        }
        // Inicio según la hora: the same rows, reordered by the time of day; those moved by hand stay put (Jellyfin's
        // Inicio's: without it the rows are few, and stay as they are)
        if (!alone) {
            SwitchSetting(stringResource(R.string.home_by_hour), hourly, stringResource(R.string.home_by_hour_note)) {
                if (busy()) return@SwitchSetting
                hourly = !hourly
                InicioPrefs.setByHour(context, hourly)
            }
        }
        // Dock: the dock's places of the sources on, each shown or hidden and moved as the rows are
        val hiddenPlaces = Sources.hiddenPlaces
        PaneSection(stringResource(R.string.home_menu),
            stringResource(R.string.settings_rows_shown, listedPlaces.count { it !in hiddenPlaces }, listedPlaces.size))
        val menuNote = stringResource(R.string.home_menu_note)
        listedPlaces.forEachIndexed { index, place ->
            key("place:" + place.name) {
                val shown = place !in hiddenPlaces
                HomeRowSetting(stringResource(place.label), index, lifted = movingPlace == place, shown = shown, always = always,
                    moveLabel = moveLabel, place = placeLine(place), hint = if (movingPlace == place) moveHint else moverHint,
                    help = menuNote,
                    onSwitch = { if (!busy()) Sources.setPlaceHidden(context, place, shown) },
                    onMove = {
                        if (!busy()) {
                            placesBefore = places
                            movingPlace = place
                            onMoving(true)
                        }
                    })
            }
        }
        BasicText(stringResource(R.string.home_menu_home), Modifier.padding(start = Space.S4.dp, top = Space.S8.dp), style = Type.note)
        // Tus servicios en Seguir viendo (Kodyfin's Otros servicios en Seguir viendo, rule 10): what is left half-watched in
        // the apps of Mis servicios, among Jellyfin's cards by the last activity; on unless switched off, once Android lets
        // Nocte read it
        if (Sources.on(Source.SERVICES)) PaneSection(stringResource(R.string.row_continue))
        if (Sources.on(Source.SERVICES)) SwitchSetting(stringResource(R.string.home_services_continue), servicesOn && listings,
            if (refused) stringResource(R.string.home_listings_refused, stringResource(R.string.app_name))
            else stringResource(R.string.home_services_continue_note)) {
            if (busy()) return@SwitchSetting
            val on = !(servicesOn && listings)
            servicesOn = on
            TvRows.setServicesWanted(context, on)
            when {
                !on -> Unit
                listings -> scope.launch { TvRows.refresh(context) }
                else -> askListings.launch(TvListings.PERMISSION)
            }
        }
        // Salvapantallas left for Ajustes › Reposo on 13 December 2026, with when the TV dims and turns off
        // Menos animaciones (Kodyfin's): the moves that only decorate turn into fades, everywhere at once
        PaneSection(stringResource(R.string.home_motion))
        SwitchSetting(stringResource(R.string.home_less_motion), Motion.less, stringResource(R.string.home_less_motion_note)) {
            if (busy()) return@SwitchSetting
            Motion.set(context, !Motion.less)
        }
        // Nocte's opening, which Menos animaciones takes with it, and the sound that goes with it alone
        if (!Motion.less) SwitchSetting(stringResource(R.string.home_opening), Opening.on, stringResource(R.string.home_opening_note)) {
            if (busy()) return@SwitchSetting
            Opening.set(context, !Opening.on)
        }
        if (!Motion.less && Opening.on) SwitchSetting(stringResource(R.string.home_opening_sound), OpeningSound.on,
            stringResource(R.string.home_opening_sound_note)) {
            if (busy()) return@SwitchSetting
            Opening.setSound(context, !OpeningSound.on)
        }
        SwitchSetting(stringResource(R.string.home_sounds), Sounds.on, stringResource(R.string.home_sounds_note)) {
            if (busy()) return@SwitchSetting
            Sounds.set(context, !Sounds.on)
        }
    }
}
