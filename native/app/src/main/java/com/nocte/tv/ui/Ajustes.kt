package com.nocte.tv.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.BuildConfig
import com.nocte.tv.Edition
import com.nocte.tv.R
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.Tuning
import com.nocte.tv.NocteApp
import com.nocte.tv.update.Updater
import com.nocte.tv.dev.ConfigStore
import com.nocte.tv.games.GamesKeeper
import com.nocte.tv.jellyfin.LibraryPrefs
import com.nocte.tv.jellyfin.Shelf
import com.nocte.tv.live.IptvLists
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.phone.PhoneService
import com.nocte.tv.trakt.TraktShown
import com.nocte.tv.ui.look.Ahead
import com.nocte.tv.ui.look.AheadHost
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.KeysFoot
import com.nocte.tv.ui.look.settingsSheet
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.surface
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.LocalPageOpening
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PaneHeader
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import com.nocte.tv.ui.look.RailBrand
import com.nocte.tv.ui.look.RailEyebrow
import com.nocte.tv.ui.look.RailRow
import com.nocte.tv.ui.look.RailStatus
import com.nocte.tv.ui.look.SettingsBar
import com.nocte.tv.ui.look.SettingsSheet
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.GroundChoice
import com.nocte.tv.ui.look.LookChoices
import com.nocte.tv.ui.look.lookTitle
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.Wordmark
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.cinemaSurface
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.helps
import com.nocte.tv.ui.look.pressed
import com.nocte.tv.ui.look.insetFinish
import com.nocte.tv.ui.look.INSET_RADIUS
import com.nocte.tv.ui.look.rememberListPivot
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.first

/**
 * Ajustes' sections down the rail: each its icon, its name, the line under its name in the pane, whether it is entered,
 * and whether this Nocte has it ([inEdition]: the shared Nocte has neither Reposo nor the soundbar's, Edition).
 */
internal enum class Section(val icon: ImageVector, val label: Int, val sub: Int, val panel: Boolean = true,
                           val inEdition: Boolean = true) {
    PLAYBACK(Icons.play, R.string.section_playback, R.string.settings_sub_playback),
    HOME(Icons.home, R.string.section_home, R.string.settings_sub_home),
    // Fuentes: what Nocte draws from, each switched on or off (Sources; native/docs/roadmap.md, step 3)
    SOURCES(Icons.sliders, R.string.section_sources, R.string.settings_sub_sources),
    // Tu Jellyfin: its libraries, everywhere and in each place of the menu (until 28 December 2026 at Inicio's end)
    JELLYFIN(Icons.film, R.string.section_jellyfin, R.string.settings_sub_jellyfin),
    SERVICES(Icons.layers, R.string.section_services, R.string.settings_sub_services),
    TRAKT(Icons.sync, R.string.section_trakt, R.string.settings_sub_trakt),
    // Directo: the guide's size, Editar canales and the household's own IPTV lists, added here or from the phone's page
    // (AjustesDirecto.kt), the last of Para ver
    LIVE(Icons.live, R.string.section_live, R.string.settings_sub_live),
    APPS(Icons.grid, R.string.section_apps, R.string.settings_sub_apps),
    LOOK(Icons.palette, R.string.section_look, R.string.settings_sub_look),
    // Reposo: the screensaver, and when the TV dims and turns off (AjustesReposo.kt), which write the TV's own settings
    REST(Icons.moon, R.string.section_rest, R.string.settings_sub_rest, inEdition = Edition.TV_SETTINGS),
    SOUND(Icons.soundbar, R.string.section_sound, R.string.settings_sub_sound, inEdition = Edition.SOUNDBAR),
    GAMES(Icons.game, R.string.section_games, R.string.settings_sub_games),
    PHONE(Icons.phone, R.string.section_phone, R.string.settings_sub_phone),
    ANDROID(Icons.gear, R.string.section_android, R.string.settings_sub_android),
    // Tu Jellyfin and the keys, and Volver a configurar: the first-run wizard again (setup/)
    SETUP(Icons.restart, R.string.section_setup, R.string.settings_sub_setup),
    // Nocte's updates through GitHub (AjustesUpdates.kt): this version, the next one, Buscar ahora
    UPDATES(Icons.update, R.string.section_updates, R.string.settings_sub_updates),
    // What Nocte is, and whose data, art and code it holds: entered to read down its cards
    ABOUT(Icons.info, R.string.section_about, R.string.settings_sub_about),
}

/** The sections this Nocte has, in their order. */
private val SECTIONS: List<Section> = Section.entries.filter { it.inEdition }

/**
 * Whether [this] is on the rail now: a source switched off takes its sections with it (Ajustes › Fuentes, [Sources]): Tu
 * Jellyfin and Trakt with Jellyfin, Directo with En directo, Mis servicios with the apps and services, and Aplicaciones
 * too where Nocte is not the TV's home (NocteOS's keeps it: Todas las apps are its home's), Juegos with the games. A
 * state's read: the rail follows a switch at once.
 */
internal fun Section.shown(): Boolean = when (this) {
    Section.JELLYFIN, Section.TRAKT -> Sources.on(Source.JELLYFIN)
    Section.LIVE -> Sources.on(Source.LIVE)
    Section.SERVICES -> Sources.on(Source.SERVICES)
    Section.APPS -> Edition.HOME || Sources.on(Source.SERVICES)
    Section.GAMES -> Sources.on(Source.GAMES)
    else -> true
}

/** The group [section] is in: the section that starts it ([SECTION_GROUPS]). */
internal fun groupOf(section: Section): Section = SECTIONS.take(SECTIONS.indexOf(section) + 1).last { it in SECTION_GROUPS }

/**
 * The sections' groups, as Vesper Home's Ajustes groups its own: each eyebrow over its group's first section, the
 * household's own (Para ver) in the accent. Esta tele starts at Apps.
 */
internal val SECTION_GROUPS = mapOf(Section.PLAYBACK to R.string.settings_group_watch,
    Section.APPS to R.string.settings_group_tv, Section.SETUP to R.string.settings_group_nocte)

/**
 * Where Ajustes opens: where it was left (Vesper Home's settings_page), the device keeping it; on Aplicaciones once, from an
 * app's menu on Inicio's row (Ordenar en Ajustes: spec, Inicio, the apps' row).
 */
internal object AjustesOpening {
    private const val FILE = "ajustes"
    private const val SECTION = "section"
    private var apps = false
    private var libraries: Shelf? = null

    /**
     * The focus rests on a button that opens Ajustes (the top bar's): MainActivity composes it ahead, a piece at a time, so OK
     * opens it at once (look.md 13).
     */
    var near by mutableStateOf(false)

    /**
     * Nocte's, while it shows (MainActivity): opens Ajustes under Panel rápido, which lifts off over it. Asked for as the panel had
     * gone, the desktop stood bare between the two and Ajustes came late (the household, 30 December 2026: «muy feo»). False
     * where something plays: Android's own way then, as over another app.
     */
    var underPanel: (() -> Boolean)? = null

    fun onApps() {
        apps = true
    }

    /** Whether the next opening is to be on Aplicaciones ([onApps]): one composed ahead would open where it was left. */
    val forApps: Boolean get() = apps

    /** Whether this opening is on Aplicaciones: true once after [onApps]. */
    fun takeApps(): Boolean = apps.also { apps = false }

    private var city = false

    /** The next opening on Inicio, on the weather's city: the widget El tiempo's OK. */
    fun onCity() {
        city = true
    }

    /** Whether the next opening is to be on the weather's city ([onCity]). */
    val forCity: Boolean get() = city

    /** Whether this opening is: true once after [onCity]. */
    fun takeCity(): Boolean = city.also { city = false }

    /** The next opening on Actualizaciones: a notice of a new Nocte (ui/StatusCorner.kt). */
    fun onUpdates() {
        updates = true
    }

    /** Whether the next opening is to be on Actualizaciones ([onUpdates]). */
    val forUpdates: Boolean get() = updates

    private var updates = false

    /** Whether this opening is: true once after [onUpdates]. */
    fun takeUpdates(): Boolean = updates.also { updates = false }

    /** The next opening on Tu Jellyfin, in [place]'s libraries: a grid's Bibliotecas pill (Películas, Series...). */
    fun onLibraries(place: Shelf) {
        libraries = place
    }

    /** Whether the next opening is to be on a place's libraries ([onLibraries]). */
    val forLibraries: Boolean get() = libraries != null

    /** The place this opening is on, once after [onLibraries]. */
    fun takeLibraries(): Shelf? = libraries.also { libraries = null }

    private var entry: SettingEntry? = null

    /** The next opening on a setting found in Buscar: its section, and its row where it has one. */
    fun onEntry(found: SettingEntry) {
        entry = found
    }

    /** Whether the next opening is to be on a setting ([onEntry]). */
    val forEntry: Boolean get() = entry != null

    /** The setting this opening is on, once after [onEntry]. */
    fun takeEntry(): SettingEntry? = entry.also { entry = null }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** The section Ajustes was left on, by its name. */
    fun last(context: Context): String? = prefs(context).getString(SECTION, null)

    fun keep(context: Context, section: String) {
        if (last(context) != section) prefs(context).edit().putString(SECTION, section).apply()
    }

    /** As a first visit: the shots open each theme's Ajustes on Reproducción. */
    fun forget(context: Context) {
        prefs(context).edit().remove(SECTION).apply()
    }
}

private fun opening(context: Context, libraries: Shelf?, city: Boolean, found: SettingEntry?): Section = when {
    found != null && found.section.shown() -> found.section
    libraries != null -> Section.JELLYFIN
    city -> Section.HOME
    AjustesOpening.takeApps() -> Section.APPS
    AjustesOpening.takeUpdates() -> Section.UPDATES
    else -> AjustesOpening.last(context)?.let { name -> SECTIONS.firstOrNull { it.name == name && it.shown() } } ?: SECTIONS.first()
}

/**
 * Ajustes as Nocte's page (the household's sketches, 28 December 2026): over the last artwork, a glass panel at its left
 * with the sections in their groups, a count or a value where they have one, the one on show marked down its left side by
 * the light's line, and Nocte's state at its foot; at its right the focused section's name and its line, its rows of
 * glass, and at the page's foot what the focused piece is for, the keys it takes and a confirmation now and then.
 *
 * The pane follows the focus down the rail, composed ahead a piece at a time ([AheadHost]: composed at once, each section
 * stopped the TV for 100 to 450 ms) and shown with its name once whole. Right or OK goes in, to its first row (Pantalla y
 * aspecto: the theme in use), finishing the pane at once if it was still being composed;
 * Left at the pane's edge and Back come back to the section; Back on the rail closes. While the pane has the focus the rail
 * takes none, so Up and Down stop at the pane's ends. Ajustes opens where it was left.
 */
@Composable
fun AjustesScreen(onLook: (Look) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit, onResumen: (String) -> Unit = {}, onPerfil: () -> Unit = {},
                  onSetup: () -> Unit = {}, onEditChannels: () -> Unit = {}) {
    val look = LocalLook.current
    val focusManager = LocalFocusManager.current
    val covered = LocalCovered.current
    val context = LocalContext.current
    /** Opened, or composed ahead while the focus rests on its button (MainActivity), and whether it is whole yet. */
    val pageOpening = LocalPageOpening.current

    /** A grid's Bibliotecas pill opened it: Tu Jellyfin, entered at that place's libraries. */
    val librariesAt = remember { AjustesOpening.takeLibraries() }
    val cityAt = remember { AjustesOpening.takeCity() }
    /** A setting found in Buscar opened it: its section, entered at its row ([SoughtRow]) unless it is the section itself. */
    val foundAt = remember { AjustesOpening.takeEntry() }
    val sought = foundAt?.row?.let { stringResource(it) }?.let { label -> remember(label) { SoughtRow(label) } }
    val ahead = remember { Ahead(opening(context, librariesAt, cityAt, foundAt), composed = false) }
    /** The sheet's rail, the pane's place and the sheet's foot, composed ahead a piece at a time: whole once [Ahead.whole]. */
    val page = remember { Ahead(Unit, composed = false) }
    LaunchedEffect(ahead) { snapshotFlow { ahead.next }.collect { AjustesOpening.keep(context, it.name) } }
    /** A section's rows have the focus: Back, and Left at the pane's edge, go back to its section. */
    var inPanel by remember { mutableStateOf(false) }
    /** Whether the rail's sections take the focus: not while the pane has it. */
    val railOpen = remember { mutableStateOf(true) }
    /** Reproducción's choice dialog, while it is open: it takes the keys. */
    var asking by remember { mutableStateOf<Asking?>(null) }
    /**
     * Ajustes › Trakt's dialog (Conectar Trakt's code, Desconectar's question) and the row it goes back to, while it is
     * open: it takes the keys.
     */
    var traktAsk by remember { mutableStateOf<Pair<TraktAsk, FocusRequester>?>(null) }
    /** Ajustes › Directo's lists' dialogs (ui/AjustesDirecto.kt) and the row they go back to, while one is open: they take the keys. */
    var listAsk by remember { mutableStateOf<Pair<ListAsk, FocusRequester>?>(null) }
    /** Ajustes › Directo's first list (else Añadir lista): where the focus goes once a list is removed. */
    val listsFirst = remember { FocusRequester() }
    /** Volver a configurar's question and the row it goes back to, while it is open: it takes the keys. */
    var setupAsk by remember { mutableStateOf<FocusRequester?>(null) }
    /** Actualizaciones' Novedades de esta versión and the row it goes back to, while it is open: it takes the keys. */
    var notesAsk by remember { mutableStateOf<FocusRequester?>(null) }
    /** Inicio's Ciudad del tiempo dialog (ui/AjustesTiempo.kt) and the row it goes back to, while it is open: it takes the keys. */
    var cityAsk by remember { mutableStateOf<FocusRequester?>(null) }
    /** Reposo's Salvapantallas › Ver ahora: the screensaver over everything and the row it goes back to. */
    var reposoFrom by remember { mutableStateOf<FocusRequester?>(null) }
    /** Each section's first row, where Right goes in. */
    val firsts = remember { SECTIONS.associateWith { FocusRequester() } }
    /** Right on a section whose pane was still being composed: the focus goes in once it shows. */
    var entering by remember { mutableStateOf<Section?>(null) }
    /** Aspecto de los subtítulos, opened from Reproducción's row over the whole sheet. */
    var subtitleLook by remember { mutableStateOf(false) }
    // Each closing reads the look again for its row, and the focus goes back to that row
    var lookVersion by remember { mutableIntStateOf(0) }
    val lookRow = remember { FocusRequester() }
    /** A row of Inicio or an app of Aplicaciones being moved: the panel takes every key until OK or Back. */
    var panelMoving by remember { mutableStateOf(false) }
    val rows = remember { SECTIONS.associateWith { FocusRequester() } }
    val bar = remember { SettingsBar() }
    fun focusBack() {
        railOpen.value = true
        runCatching { rows.getValue(ahead.next).requestFocus() }
    }
    fun enter() {
        val section = ahead.next
        if (!section.panel || !section.ready()) return
        if (ahead.shown == section && ahead.whole) runCatching { firsts.getValue(section).requestFocus() }
        else {
            entering = section
            ahead.hurry = true
        }
    }
    LaunchedEffect(ahead) {
        snapshotFlow { ahead.shown.takeIf { ahead.whole } }.collect { now ->
            if (now == null || entering != now) return@collect
            entering = null
            // A frame to measure and place it, then in
            repeat(2) { awaitFrame() }
            // Buscar's row of it, once; a row that is not there now (Trakt's, with no account) leaves the section's first
            val there = sought != null && now == foundAt.section && !sought.found && sought.focus()
            if (ahead.next == now && !there) runCatching { firsts.getValue(now).requestFocus() }
        }
    }
    // Each section's pane, made once: what changes it reads from state, as the pane is composed ahead (AheadHost)
    val onLookNow by rememberUpdatedState(onLook)
    val onResumenNow by rememberUpdatedState(onResumen)
    val onPerfilNow by rememberUpdatedState(onPerfil)
    val onEditChannelsNow by rememberUpdatedState(onEditChannels)
    val panes = remember {
        SECTIONS.associateWith { section ->
            val first = firsts.getValue(section)
            val pane: @Composable () -> Unit = when (section) {
                Section.PLAYBACK -> { { PlaybackPanel(first, lookRow = lookRow, lookVersion = lookVersion, onLook = { subtitleLook = true }) } }
                Section.HOME -> { {
                    HomePanel(first, onMoving = { panelMoving = it }, onResumen = { onResumenNow(it) }, onPerfil = { onPerfilNow() },
                        onCity = { from -> cityAsk = from }, atCity = cityAt)
                } }
                Section.SOURCES -> { { SourcesPanel(first) } }
                Section.JELLYFIN -> { { JellyfinPanel(first, startAt = librariesAt) } }
                Section.SERVICES -> { { ServicesPanel(first) } }
                Section.LIVE -> { {
                    LivePanel(first, lists = listsFirst, onEdit = { onEditChannelsNow() },
                        onAsk = { ask, from -> listAsk = ask to from })
                } }
                Section.TRAKT -> { { TraktPanel(first, onAsk = { ask, from -> traktAsk = ask to from }) } }
                Section.APPS -> { { AppsPanel(first, onMoving = { panelMoving = it }, onAsk = { asking = it }) } }
                Section.LOOK -> { { AspectPanel({ onLookNow(it) }, first) } }
                // The panes of the sections the shared Nocte lacks are never composed there (R8 leaves them out)
                Section.REST -> { { if (Edition.TV_SETTINGS) RestPanel(first, onReposo = { from -> reposoFrom = from }) } }
                Section.SOUND -> { { if (Edition.SOUNDBAR) SoundPanel(first) } }
                Section.GAMES -> { { GamesPanel(first) } }
                Section.PHONE -> { { PhonePanel(first) } }
                Section.ANDROID -> { { AndroidPanel(first, onAsk = { asking = it }) } }
                Section.SETUP -> { { com.nocte.tv.setup.SetupPanel(first, onAgain = { from -> setupAsk = from }) } }
                Section.UPDATES -> { { UpdatesPanel(first, onNotes = { from -> notesAsk = from }) } }
                Section.ABOUT -> { { AboutPane(first) } }
            }
            if (sought == null || section != foundAt.section) pane
            else ({ CompositionLocalProvider(LocalSoughtRow provides sought) { pane() } })
        }
    }
    // Opened before it was composed whole (OK on its button at once, or another way in): what is left of it at once
    LaunchedEffect(pageOpening) {
        snapshotFlow { pageOpening.warm }.first { !it }
        if (!page.whole) page.hurry = true
        if (!ahead.whole) ahead.hurry = true
    }
    // Whole, it may come in (PageHost): the rail and the first pane, or the rail alone while what the pane shows is still
    // being read (Aplicaciones' banners), its pane then coming once read, as before
    LaunchedEffect(pageOpening) {
        snapshotFlow { page.whole && (ahead.whole || !ahead.next.ready()) }.first { it }
        pageOpening.whole = true
    }
    // Opened, the section's row takes the focus once the rail is placed and the page lets the focus in: two frames on, as
    // one composed ahead is let in by the frame after OK
    LaunchedEffect(pageOpening) {
        snapshotFlow { page.whole && !pageOpening.warm }.first { it }
        repeat(2) { awaitFrame() }
        focusBack()
        // From a grid's Bibliotecas pill, or the widget El tiempo: on in, to that place's libraries or the city
        if (librariesAt != null || cityAt) enter()
        // From Buscar: on in, once what the section shows is read
        if (foundAt != null && !foundAt.whole) {
            snapshotFlow { ahead.next.ready() }.first { it }
            if (ahead.next == foundAt.section) {
                if (ahead.whole && ahead.shown == ahead.next && sought?.focus() == true) return@LaunchedEffect
                enter()
            }
        }
    }
    // What some sections show is read from the device as Ajustes opens (Mis servicios' apps and logos, Aplicaciones'
    // banners, Juegos' cores, Android's pages), so each comes whole as the focus reaches it; the banners go as
    // Ajustes closes
    LaunchedEffect(Unit) { prefetchServices(context) }
    LaunchedEffect(Unit) { prefetchApps(context) }
    LaunchedEffect(Unit) { prefetchGames(context) }
    LaunchedEffect(Unit) { prefetchAndroidPages(context) }
    // Directo's lists and how each stands, kept on the device (read once, often already as Nocte started)
    LaunchedEffect(Unit) { LiveKeeper.load(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { forgetApps() } }
    LaunchedEffect(subtitleLook) {
        if (subtitleLook || lookVersion == 0) return@LaunchedEffect
        awaitFrame()
        runCatching { lookRow.requestFocus() }
    }
    // The sheet's rail, the pane's place and the sheet's foot, made once ([page]): what changes they read from state
    val body = remember<@Composable () -> Unit> {
        {
            Box(Modifier.fillMaxSize()) {
                Rail(ahead, rows, railOpen, subtitleLook, onFocused = { section ->
                    // A move to another section composes it a piece at a time; the focus landing where it was (Ajustes
                    // opening, Back from the pane) leaves what was hurried hurried
                    val moved = ahead.next != section
                    ahead.next = section
                    if (moved && entering != section) {
                        entering = null
                        ahead.hurry = false
                    }
                }, onEnter = ::enter)
                // The pane at the page's right: the section's name, its rows, its foot. Its list keeps room at its sides
                // for a row's lift and glow (SettingsSheet.LIST_X), its words at the pane's edge
                Column(Modifier
                    .offset((SettingsSheet.PANE_LEFT - SettingsSheet.LIST_X).dp, SettingsSheet.PANE_TOP.dp)
                    .size((SettingsSheet.PANE + 2 * SettingsSheet.LIST_X).dp,
                        (1080 - SettingsSheet.PANE_TOP - SettingsSheet.FOOT).dp)) {
                    SectionHeader(ahead, Modifier.padding(horizontal = SettingsSheet.LIST_X.dp))
                    // The pane as one piece (the user, 8 December 2026: «Mis servicios se sigue cargando mal, como
                    // un trozo de pantalla hasta que está el resto»): the focused section's rows come in the same
                    // frame as its name, once what it shows has been read and they are composed whole, and nothing
                    // of it fades in on its own
                    Box(Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onFocusChanged {
                            inPanel = it.hasFocus
                            if (it.hasFocus) railOpen.value = false
                        }
                        .focusGroup()) {
                        AheadHost(ahead, content = { section -> if (Tuning.on("pane")) panes.getValue(section) else NO_PANE },
                            modifier = Modifier.fillMaxSize(), ready = { it.ready() })
                    }
                    KeysFoot(LocalSettingsBar.current.hint, Modifier.padding(horizontal = SettingsSheet.LIST_X.dp))
                }
            }
        }
    }
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) {
            wasCovered = true
            return@LaunchedEffect
        }
        if (!wasCovered) return@LaunchedEffect
        wasCovered = false
        awaitFrame()
        focusBack()
    }

    CompositionLocalProvider(LocalSettingsBar provides bar) {
        // On the kit's scaffold (look.md 14): the last artwork its canvas, the sheet rising into place as every page does,
        // once Ajustes is composed whole
        Page(Modifier
            .drawWithContent { if (!covered) drawContent() }
            // After the focused piece: a choice's row takes Left and Right itself, a grid moves along its line
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || subtitleLook || asking != null || traktAsk != null ||
                    listAsk != null || setupAsk != null || notesAsk != null || cityAsk != null || reposoFrom != null || panelMoving) {
                    return@onKeyEvent false
                }
                when (event.key) {
                    Key.Back -> {
                        if (inPanel) focusBack() else onBack()
                        true
                    }
                    // At the pane's left edge, back to the section; on the sections their row bumps
                    Key.DirectionLeft -> {
                        if (!inPanel) {
                            EdgeBump.bump(FocusDirection.Left)
                        } else if (!focusManager.moveFocus(FocusDirection.Left)) focusBack()
                        true
                    }
                    Key.DirectionRight -> if (inPanel) false else {
                        enter()
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
            // The theme's wallpaper, never the title's artwork (the household, 29 December 2026: «muy difícil de leer»)
            canvas = { BrisaGround() }, shade = false
        ) {
            // A page (Nocte, the household's sketches): it comes in with PageHost, nothing grows. Aspecto de los subtítulos
            // takes its place: Ajustes goes as it comes, and comes back as it goes
            val sheet = animateFloatAsState(if (subtitleLook) 0f else 1f, Motion.fade(), label = "sheet")
            // The subtitles' page stays while Ajustes comes back, read as it starts and ends, not every frame
            val pageStays by remember { derivedStateOf { sheet.value < 1f } }
            Box(Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = sheet.value
                    // Going or coming back, the page is a layer of its own, drawn once and faded whole (look.md 13)
                    if (sheet.value < 1f) compositingStrategy = CompositingStrategy.Offscreen
                }) {
                // The sections' panel's glass, a layer of its own: drawn once as the page opens and then only laid down
                // (look.md 13), so nothing that moves over it draws it again. The bench's "sheetglass" off leaves it out
                if (Tuning.on("sheetglass")) {
                    // The one sheet (stage 1's board «ajustes»): the panel's surface lifted E3, a hairline after its sections
                    // Its layer is the whole screen: of the sheet's own size, it cut the sheet's shadow to a square, which in
                    // Día showed as grey corners
                    Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                        Spacer(Modifier
                            .offset(SettingsSheet.SHEET_X.dp, SettingsSheet.SHEET_Y.dp)
                            .size(SettingsSheet.SHEET_W.dp, SettingsSheet.SHEET_H.dp)
                            .drawBehind { settingsSheet() })
                    }
                }
                // Its rail, the pane's place and its foot composed ahead a piece at a time, as the panes are: composed in
                // the frame Ajustes opened in, with its first pane, they stopped the TV for 97 ms (14 December 2026).
                // Made once: what changes, it reads from state
                AheadHost(page, content = { _ -> body }, modifier = Modifier.matchParentSize())
            }
            if (subtitleLook || pageStays) SubtitleLookPage(shown = { 1f - sheet.value }, open = subtitleLook, onClose = {
                subtitleLook = false
                lookVersion++
            })

            // Over everything; closed, the focus goes back to its row
            asking?.let { open ->
                ChoiceDialog(open, onClose = {
                    asking = null
                    runCatching { open.from.requestFocus() }
                })
            }
            traktAsk?.let { (open, from) ->
                TraktDialog(open, onClose = { toFirst ->
                    traktAsk = null
                    // Back to the row that asked; after Desconectar to the first, the account's row going
                    runCatching { (if (toFirst) firsts.getValue(Section.TRAKT) else from).requestFocus() }
                })
            }
            listAsk?.let { (open, from) ->
                ListDialog(open, onAsk = { next -> listAsk = next to from }, onClose = { toFirst ->
                    listAsk = null
                    // Back to the row that asked; a list removed, to the lists' first, its row gone
                    runCatching { (if (toFirst) listsFirst else from).requestFocus() }
                })
            }
            setupAsk?.let { from ->
                com.nocte.tv.setup.SetupAgainDialog(onAgain = onSetup, onClose = {
                    setupAsk = null
                    runCatching { from.requestFocus() }
                })
            }
            notesAsk?.let { from ->
                NovedadesDialog(BuildConfig.VERSION_NAME, remember { Updater.notes(context) }, onClose = {
                    notesAsk = null
                    runCatching { from.requestFocus() }
                })
            }
            cityAsk?.let { from ->
                CityDialog(onClose = {
                    cityAsk = null
                    runCatching { from.requestFocus() }
                })
            }
            reposoFrom?.let { from ->
                com.nocte.tv.dream.ReposoPreview(onClose = {
                    reposoFrom = null
                    runCatching { from.requestFocus() }
                })
            }
        }
    }
}

/** The pane's name and the line under it: the section it shows, changing in the same frame as its rows. */
@Composable
private fun SectionHeader(ahead: Ahead<Section>, modifier: Modifier = Modifier) {
    val section = ahead.shown
    PaneHeader(stringResource(section.label), stringResource(section.sub), modifier)
}

/** The pane left out (the bench's "pane" off). */
private val NO_PANE: @Composable () -> Unit = {}

/**
 * Whether what a section shows has been read: Mis servicios' apps and logos, Aplicaciones' banners, Juegos' cores, Android's
 * pages this TV answers.
 */
private fun Section.ready(): Boolean = when (this) {
    Section.SERVICES -> servicesReady()
    Section.APPS -> appsReady()
    Section.GAMES -> gamesReady()
    Section.ANDROID -> androidReady()
    else -> true
}

/**
 * The rail, the page's glass panel at its left: the page's name; the sections in their groups, scrolling under the focus; where Nocte stands with Jellyfin at its foot. Up and Down move along it and the pane follows
 * ([onFocused]); OK goes in ([onEnter]). Its rows take the focus only while [railOpen]. A move composes again only the two
 * rows it changes ([RailSection]): the whole rail and sheet composed again at every key were a third of what each cost.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Rail(ahead: Ahead<Section>, rows: Map<Section, FocusRequester>, railOpen: MutableState<Boolean>,
                 subtitleLook: Boolean, onFocused: (Section) -> Unit, onEnter: () -> Unit) {
    val context = LocalContext.current
    val look = LocalLook.current
    val covered = LocalCovered.current
    val enterHint = stringResource(R.string.settings_hint_section)
    val closeHint = stringResource(R.string.settings_hint_close)
    val helps = SECTIONS.associateWith { sectionHelp(it, look) }
    val badges = badges()
    Column(Modifier
        .offset(SettingsSheet.RAIL_X.dp, SettingsSheet.RAIL_Y.dp)
        .size(SettingsSheet.RAIL_W.dp, (SettingsSheet.SHEET_Y + SettingsSheet.SHEET_H - SettingsSheet.RAIL_Y).dp)
        .padding(bottom = Space.S28.dp)) {
        RailBrand(stringResource(R.string.place_settings), Modifier.padding(horizontal = SettingsSheet.RAIL_PAD_X.dp))
        val railScroll = rememberScrollState()
        // The rail comes already standing at the section it opens on: gliding to it as the sheet landed, the whole sheet seemed to
        // jump (the household, 30 December 2026: «la ventana salta raro antes de colocar en su posición final»)
        val opensAt = remember { Snapshot.withoutReadObservation { ahead.next } }
        val opensRow = remember { BringIntoViewRequester() }
        var placed by remember { mutableStateOf(false) }
        val stood = remember { mutableStateOf(false) }
        LaunchedEffect(placed) {
            if (!placed) return@LaunchedEffect
            runCatching { opensRow.bringIntoView() }
            stood.value = true
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(24.dp, scroll = railScroll, still = { !stood.value })) {
            // Its ends fading where more lies past (a group's name the edge cuts reads as more above), as far as the
            // room the focused row keeps from them, so the focused row is never faded
            Column(Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (Tuning.on("railfade")) Modifier.fadingEdges(railScroll, 24.dp) else Modifier)
                .verticalScroll(railScroll)
                .padding(start = SettingsSheet.RAIL_PAD_X.dp, top = Space.S4.dp, end = SettingsSheet.RAIL_PAD_X.dp, bottom = Space.S12.dp)
                .focusGroup()) {
                // The sections on the rail now ([shown]), each group's name over the first of them in it
                val shown = SECTIONS.filter { it.shown() }
                shown.forEachIndexed { index, section ->
                    val group = groupOf(section)
                    if (index == 0 || groupOf(shown[index - 1]) != group) {
                        RailEyebrow(stringResource(SECTION_GROUPS.getValue(group)), own = group == Section.PLAYBACK, first = index == 0)
                    }
                    key(section) {
                        RailSection(section, ahead, badges[section], helps[section], if (section.panel) enterHint else closeHint,
                            rows.getValue(section), railOpen, subtitleLook, onFocused, onEnter,
                            if (section == opensAt) Modifier.bringIntoViewRequester(opensRow).onPlaced { placed = true } else Modifier)
                    }
                }
            }
        }
        // Where Nocte stands: signed in to a Jellyfin, with its libraries as last heard
        val config = remember(covered) { ConfigStore.load(context) }
        val libraries = remember(covered) { LibraryPrefs.known(context).size }
        val status = when {
            // Jellyfin switched off in Fuentes: «Sin Jellyfin», as the wizard's step says
            !Sources.on(Source.JELLYFIN) -> stringResource(R.string.setup_step_jellyfin_off)
            config == null -> stringResource(R.string.settings_status_off)
            libraries > 0 -> pluralStringResource(R.plurals.settings_status_libraries, libraries, libraries)
            else -> stringResource(R.string.settings_status_on)
        }
        RailStatus(status, on = config != null && Sources.on(Source.JELLYFIN), modifier = Modifier.padding(start = SettingsSheet.RAIL_PAD_X.dp, top = Space.S20.dp,
            end = SettingsSheet.RAIL_PAD_X.dp))
    }
}

/**
 * A section's row in the rail. The section on show keeps its mark (its fill and the light's line) wherever the focus is:
 * tied to the pane's focus, Back once dropped it a frame before the focus came, a flash (the household, 13 December 2026:
 * «cuando vuelvo al panel principal hay un efecto flash raro»). Which section that is, it reads itself, so a move
 * composes again the row it leaves and the row it reaches, and nothing else.
 */
@Composable
private fun RailSection(section: Section, ahead: Ahead<Section>, badge: String?, help: String?, hint: String, row: FocusRequester,
                        railOpen: MutableState<Boolean>, subtitleLook: Boolean, onFocused: (Section) -> Unit, onEnter: () -> Unit,
                        modifier: Modifier = Modifier) {
    val bar = LocalSettingsBar.current
    val selected by remember(section, ahead) { derivedStateOf { ahead.next == section } }
    RailRow(stringResource(section.label), section.icon, badge, selected = selected, onClick = onEnter,
        modifier = modifier
            .focusRequester(row)
            .focusProperties {
                canFocus = railOpen.value && !subtitleLook
                if (section == SECTIONS.first()) up = FocusRequester.Cancel
                if (section == SECTIONS.last()) down = FocusRequester.Cancel
            },
        onFocused = { focused ->
            if (focused) {
                onFocused(section)
                bar.section(help, hint)
            }
        })
}

/** What a section is for, in the bar while its row has the focus. */
@Composable
private fun sectionHelp(section: Section, look: Look): String = when (section) {
    Section.PLAYBACK -> stringResource(R.string.settings_playback_note)
    Section.HOME -> stringResource(R.string.section_home_note)
    Section.SOURCES -> stringResource(R.string.section_sources_note)
    Section.JELLYFIN -> stringResource(R.string.section_jellyfin_note)
    Section.SERVICES -> stringResource(R.string.section_services_note)
    Section.LIVE -> stringResource(R.string.section_live_note)
    Section.TRAKT -> stringResource(R.string.section_trakt_note)
    Section.APPS -> stringResource(R.string.section_apps_note)
    Section.LOOK -> stringResource(R.string.section_look_brisa_note, lookTitle(look))
    Section.REST -> stringResource(R.string.section_rest_note)
    Section.SOUND -> stringResource(R.string.section_sound_note)
    Section.GAMES -> stringResource(R.string.section_games_note)
    Section.PHONE -> stringResource(R.string.section_phone_note)
    Section.ANDROID -> stringResource(R.string.section_android_note)
    Section.SETUP -> stringResource(R.string.section_setup_note)
    Section.UPDATES -> stringResource(if (Updater.alone) R.string.section_updates_note else R.string.section_updates_note_asked)
    Section.ABOUT -> stringResource(R.string.settings_sub_about)
}

/**
 * The rail's counts and values (Vesper Home's "3/4", "4"): the services on, Directo's lists, Inicio's
 * apps, Trakt connected, the games, the phones paired, a new version waiting.
 */
@Composable
private fun badges(): Map<Section, String?> {
    val context = LocalContext.current
    val trakt = remember { NocteApp.of(context).trakt }
    val traktVersion = trakt.version
    val connected = remember(traktVersion) { trakt.shown().state == TraktShown.State.CONNECTED }
    val games by GamesKeeper.library.collectAsState()
    val phone by PhoneService.state.collectAsState()
    val update by Updater.view.collectAsState()
    val connectedWord = stringResource(R.string.settings_badge_connected)
    val updateWord = stringResource(R.string.settings_badge_update)
    val sourcesOn = EDITION_SOURCES.count { Sources.on(it) }
    return mapOf(
        Section.SOURCES to "$sourcesOn/${EDITION_SOURCES.size}",
        Section.SERVICES to servicesOn()?.toString(),
        Section.LIVE to IptvLists.lists.size.takeIf { it > 0 }?.toString(),
        Section.TRAKT to connectedWord.takeIf { connected },
        Section.APPS to appsOnHome()?.toString(),
        Section.GAMES to games?.games?.size?.takeIf { it > 0 }?.toString(),
        Section.PHONE to phone.paired.takeIf { it > 0 && PhoneService.on }?.toString(),
        // A version downloaded and checked waits for its install
        Section.UPDATES to updateWord.takeIf { update.waiting },
    )
}

/**
 * Pantalla y aspecto (Brisa, the household's sketch): Variante, its three small screens, and Acento, its chips
 * ([LookChoices]); OK chooses one and the whole of Nocte turns at once, the bar saying so. Under them the desktop's ground
 * ([GroundChoice]), Tinte de la imagen
 * (the ground takes a little of the window's colour, [Looks.follows]) and Ambiente ([AtmosphereChoice]).
 */
@Composable
private fun AspectPanel(onLook: (Look) -> Unit, first: FocusRequester) {
    val look = LocalLook.current
    val context = LocalContext.current
    PaneList {
        LookChoices(look, onLook, stringResource(R.string.settings_hint_theme), first)
        GroundChoice(stringResource(R.string.settings_hint_theme))
        val follows = Looks.follows
        SwitchSetting(stringResource(R.string.look_tint), follows, stringResource(R.string.look_tint_note)) {
            Looks.follow(context, !follows)
        }
        AtmosphereChoice()
        WarmChoice()
    }
}

/**
 * Acerca de: Nocte's lockup as its brand sets it (its mark and «nocte») with its version and what it is, then whose data,
 * channels, art and code it shows, each credit as its source asks for it (TMDB's notice, Trakt's, YouTube's trademark,
 * the licences of what is bundled: assets/licenses). Entered, Down reads down its cards ([CreditCard]); nothing in it is
 * pressed. [first] its first card.
 */
@Composable
private fun AboutPane(first: FocusRequester) {
    PaneList {
        CreditCard(Modifier.focusRequester(first)) {
            Wordmark(44)
            BasicText(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), Modifier.padding(top = Space.S16.dp),
                style = Type.rowNote)
            BasicText(stringResource(R.string.about_lead), Modifier.padding(top = Space.S12.dp), style = Type.note)
        }
        PaneSection(stringResource(R.string.about_group_data))
        CreditCard { CreditLines(R.string.credit_weather, R.string.credit_tmdb, R.string.credit_trakt, R.string.credit_anime) }
        CreditCard { CreditLines(R.string.credit_skips, R.string.credit_music, R.string.credit_games) }
        PaneSection(stringResource(R.string.about_group_live))
        CreditCard { CreditLines(R.string.credit_live, R.string.credit_logos) }
        PaneSection(stringResource(R.string.about_group_licences))
        CreditCard { CreditLines(R.string.credit_look, R.string.credit_code) }
    }
}

/** A card's credits, each whole, a gap between them. */
@Composable
private fun CreditLines(vararg lines: Int) {
    lines.forEachIndexed { index, line ->
        BasicText(stringResource(line), if (index == 0) Modifier else Modifier.padding(top = Space.S12.dp), style = Type.note)
    }
}

/**
 * A card of Acerca de: a row's glass with its words whole, which takes the focus as a row does (its frame of light, its
 * growth) so the pane scrolls under it; OK does nothing, and the bar says only where Left goes.
 */
@Composable
private fun CreditCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val look = LocalLook.current
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    Column(modifier
        .helps(null, stringResource(R.string.settings_hint_info))
        .pressed({}, null) { focused = it }
        .graphicsLayer { focusRise(p.value, Grow.ROW) }
        .fillMaxWidth()
        .drawBehind {
            val r = INSET_RADIUS.dp.toPx()
            insetFinish(r)
            cinemaSurface(r, p.value)
        }
        .padding(horizontal = Space.S28.dp, vertical = Space.S24.dp), content = content)
}
