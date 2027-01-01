package com.nocte.tv.ui

import androidx.compose.runtime.collectAsState
import com.nocte.tv.ui.look.ArtPiece
import com.nocte.tv.ui.look.rememberDeskPass
import com.nocte.tv.ui.look.pastTheFoot
import com.nocte.tv.ui.look.heldWaits
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.FootNote
import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.Remeasurement
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Text
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.R
import com.nocte.tv.Tuning
import com.nocte.tv.NocteApp
import com.nocte.tv.ai.BuscarAsk
import com.nocte.tv.ai.Plain
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.apps.AppRow
import com.nocte.tv.apps.AppRowStore
import com.nocte.tv.apps.AppTile
import com.nocte.tv.apps.HomeCheck
import com.nocte.tv.apps.TvListings
import com.nocte.tv.daily.AiRows
import com.nocte.tv.daily.ComingDay
import com.nocte.tv.daily.DailyKeeper
import com.nocte.tv.daily.PremieresShown
import com.nocte.tv.daily.Upcoming
import com.nocte.tv.dream.DreamStore
import com.nocte.tv.games.GamesKeeper
import com.nocte.tv.jellyfin.AppCard
import com.nocte.tv.jellyfin.Coming
import com.nocte.tv.jellyfin.ContinueOrder
import com.nocte.tv.jellyfin.ElsewhereMark
import com.nocte.tv.jellyfin.InicioData
import com.nocte.tv.jellyfin.InicioRows
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Libraries
import com.nocte.tv.jellyfin.Library
import com.nocte.tv.jellyfin.LibraryPrefs
import com.nocte.tv.jellyfin.LibraryShelf
import com.nocte.tv.jellyfin.LiveMark
import com.nocte.tv.jellyfin.Row as MediaRowData
import com.nocte.tv.jellyfin.RowShape
import com.nocte.tv.jellyfin.RowTitles
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Shelf
import com.nocte.tv.jellyfin.ShelfMark
import com.nocte.tv.jellyfin.Shelves
import com.nocte.tv.jellyfin.TileMark
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.VideoMark
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.Guide
import com.nocte.tv.live.LiveArrangement
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveHero
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.LiveWatched
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Reminders
import com.nocte.tv.live.Schedule
import com.nocte.tv.music.MusicHub
import com.nocte.tv.marathon.Marathons
import com.nocte.tv.marathon.PlanWords
import com.nocte.tv.services.Elsewhere
import com.nocte.tv.services.PutAside
import com.nocte.tv.services.SavedTitles
import com.nocte.tv.services.Services
import com.nocte.tv.setup.AppsOnly
import com.nocte.tv.tmdb.TmdbRef
import com.nocte.tv.ui.look.Baked
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Evening
import com.nocte.tv.ui.look.Frost
import com.nocte.tv.ui.look.GenreArt
import com.nocte.tv.ui.look.Glides
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.SpotlightWindow
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalInSight
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.MadeCoverArt
import com.nocte.tv.ui.look.DeskPass
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.appear
import com.nocte.tv.ui.look.eveningTone
import com.nocte.tv.ui.look.glass
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.SkyKind
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The side margin of every page, the same on both sides: the screens' gutter (Cinema.EDGE).
 */
internal const val GUTTER = Cinema.EDGE
internal const val HERO_REST_MS = 350L

/** A page's hero rest: [HERO_REST_MS] on the card, then any glide settled ([Glides]), so it never swaps over a moving row. */
internal suspend fun heroRest() {
    delay(HERO_REST_MS)
    Glides.settled()
}
/**
 * How long the focus rests on a card before the spotlight tells it (its words, its backdrop): a walk along a row flashes
 * no picture, and a card looked at is told without a wait one notices.
 */
private const val SPOT_REST_MS = 280L
/** How long the focus rests on a card before the backdrops round it are fetched ahead ([BackdropsAhead]). */
private const val BACKDROPS_AHEAD_AFTER_MS = 250L
/** The series' chips are asked for this long after Inicio, so its own requests go first. */
private const val FRESH_AFTER_MS = 1500L
// The column's items, in board pixels (docs/redesign: Main, InicioSeguir, InicioTop10)
/**
 * From a row's title to its cards: room for the focused card's lift under the title (InicioSeguir 58, InicioTop10
 * 62; CardShape's table). Aplicaciones takes the landscape rows' 58: at the board's 50 its focused tile touched the
 * title (the user, 8 December 2026).
 */
internal fun titleToCards(shape: RowShape) = shape.card().titleToCards

/** A row's cards in Nocte's table of shapes. */
internal fun RowShape.card(): CardShape = when (this) {
    RowShape.LANDSCAPE -> CardShape.LAND
    RowShape.POSTER -> CardShape.POSTER
    RowShape.TILE -> CardShape.TILE
    RowShape.COVER -> CardShape.COVER
}
/** Room above and below a row's cards for the lift and its shadow, inside the row's list. */
internal const val LIFT_ROOM_TOP = 24
internal const val LIFT_ROOM_BOTTOM = 84

private sealed interface Load {
    data object Loading : Load
    /**
     * Inicio's rows; [alone] Inicio without Jellyfin (Jellyfin off in Ajustes › Fuentes, not set up, the wizard's Ahora no:
     * setup/AppsOnly), with En directo's channels as read for its hero ([live]); [away] the apps alone for a Jellyfin that
     * has not answered yet (InicioWait).
     */
    data class Ready(val data: InicioData, val apps: List<AppTile>, val alone: Boolean = false, val away: Boolean = false,
                     val live: LiveNow? = null) : Load
}

/**
 * Inicio without Jellyfin (native/docs/roadmap.md, step 3): its rows (Tus canales, and the desktop's: the services'
 * Seguir viendo, Seguir escuchando and jugando, each of a source that is on: Sources), and En directo's channels, read
 * as it opens (what Directo keeps; its first lineup is made by Inicio itself where there is none). With [away],
 * the apps alone for a Jellyfin that has not answered, its top saying why.
 */
private suspend fun alone(context: android.content.Context, away: Boolean = false): Load.Ready {
    val apps = if (Sources.on(context, Source.SERVICES)) AppCatalog.tvApps(context) else emptyList()
    ContinueHidden.load(context)
    PutAside.refs(context)
    val rows = aloneRows(context, away)
    val live = if (away || !Sources.on(context, Source.LIVE)) null else aloneLive(context)
    Out.i("inicio: without Jellyfin, ${apps.size} apps, ${rows.size} rows" + when {
        away -> ", Jellyfin away"
        live == null -> ", no channels yet"
        else -> ", ${live.offered.size} channels"
    })
    return Load.Ready(InicioData(emptyList(), rows), apps, alone = true, away = away, live = live)
}

/**
 * Inicio without Jellyfin's rows ([AppsOnly.rows]: Tus canales, and what the desktop holds of Seguir viendo, Seguir escuchando and Seguir jugando),
 * those of the sources on and not hidden, in the household's order for it (Ajustes › Inicio); for a Jellyfin [away], in
 * Jellyfin's Inicio's order, the one Ajustes › Inicio shows then.
 */
internal fun aloneRows(context: android.content.Context, away: Boolean = false): List<MediaRowData> {
    val rows = AppsOnly.rows(AppsOnly.Titles(context.getString(R.string.row_live_note), context.getString(R.string.row_continue),
        context.getString(R.string.row_listening), context.getString(R.string.row_games)),
        InicioPrefs.hidden(context), Sources.off)
    return RowOrder.sort(rows, InicioPrefs.order(context, alone = !away)) { it.key }
}

/**
 * En directo's channels in the household's order, those they hid left out (Editar canales), the guide and the TV's apps as
 * kept, for Inicio without Jellyfin; none before a first lineup.
 */
private suspend fun aloneLive(context: android.content.Context): LiveNow? {
    val app = context.applicationContext
    LiveKeeper.load(app)
    LiveFavourites.load(app)
    LiveWatched.load(app)
    LiveArrangement.load(app)
    val tv = LiveApps.last ?: LiveApps.read(app)
    val lineup = LiveKeeper.lineup ?: return null
    return LiveNow(LiveArrangement.dial(LiveChannels.offered(lineup, tv.labels)).channels, LiveKeeper.guide, tv, first = true)
}

/**
 * A row from its title to the next one's (InicioSeguir: 436 to 770; InicioTop10: 396 to 860); a row of tiles as the
 * apps' (Bibliotecas, Explorar por género).
 */
internal fun rowHeight(shape: RowShape) = when (shape) {
    RowShape.LANDSCAPE -> titleToCards(shape) + CardShape.LAND.h + 14 + 24 + 40
    RowShape.POSTER -> titleToCards(shape) + CardShape.POSTER.h + 42
    RowShape.TILE -> titleToCards(shape) + CardShape.TILE.h + 42
    // The name and the line under each cover, as Música's rows
    RowShape.COVER -> titleToCards(shape) + CardShape.COVER.h + 14 + 24 + 24 + 40
}

/**
 * A row with a caption under its cards (Próximamente's) takes a little more (InicioProximamente: 52 to the next title);
 * one still waiting to be filled, none.
 */
internal fun rowHeight(row: MediaRowData) =
    if (row.pending) 0 else rowHeight(row.shape) + if (row.caption != null) CAPTION_ROOM else 0
private const val CAPTION_ROOM = 10
/** Próximamente's row key: its cards carry their day, and its hero says when. */
private const val UPCOMING = "upcoming"

/**
 * Inicio, the TV's home: its rows listed once a start (and again after the player, Ajustes' changes, a plan), the apps
 * alone where Jellyfin is not set up or has not answered; drawn as Vesper Home's ([InicioContent]).
 */
@Composable
internal fun InicioScreen(focusStart: FocusRequester, refresh: Int, home: Int = 0, onPlay: (UUID, Int) -> Unit, onOpen: (Title) -> Unit,
                onPlace: (Place) -> Boolean, onReady: () -> Unit, onGrid: (Shelf) -> Unit = {}, onWatch: (Channel) -> Unit = {},
                onAsk: () -> Unit = {}, onAllApps: () -> Unit = {}, ways: MiniWays = MiniWays()) {
    val context = LocalContext.current
    // ¿Qué vemos? while Gemini can answer (a key: Buscar's own rule), read again each time Inicio shows (Ajustes may set one)
    val inicioCovered = LocalCovered.current
    val askOn = remember(inicioCovered) { BuscarAsk.available(context) }
    val look = LocalLook.current
    val titles = RowTitles(stringResource(R.string.row_continue), stringResource(R.string.row_new_movies),
        stringResource(R.string.row_new_episodes), stringResource(R.string.row_because), stringResource(R.string.row_top10),
        stringResource(R.string.row_top10_note), stringResource(R.string.row_finish_saga), stringResource(R.string.row_upcoming),
        stringResource(R.string.row_upcoming_note), stringResource(R.string.upcoming_caption), stringResource(R.string.row_chosen),
        stringResource(R.string.row_ai_note), recommended = stringResource(R.string.row_recommended),
        unwatched = stringResource(R.string.row_unwatched), genres = stringResource(R.string.row_genres),
        libraries = stringResource(R.string.row_libraries), live = stringResource(R.string.row_live),
        liveNote = stringResource(R.string.row_live_note), listening = stringResource(R.string.row_listening),
        games = stringResource(R.string.row_games), youtube = stringResource(R.string.row_youtube),
        myList = stringResource(R.string.place_my_list))
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // The TV's apps' own rows (Seguir viendo's cards of the household's services, Recomendado en YouTube): read again each
    // time Inicio comes to the front, as an app moves its card on while Nocte is away (TvRows)
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { TvRows.refresh(context) }
    }
    // A refresh (after the player) keeps the rows on show until the new ones come, so nothing moves meanwhile.
    // A failure tries again while Nocte is in front (InicioWait): as Android's home Nocte starts with the TV,
    // often before its network, and Inicio said "Jellyfin did not answer" until something played (the TV asleep,
    // 8 December 2026); the first listing under Nocte's cover, then the apps alone telling why
    // Ajustes › Inicio: a row hidden, shown or moved there lists the rows again, those on show staying meanwhile
    val rowsVersion = InicioPrefs.version
    // Ajustes › Aplicaciones: an app moved, taken off or added lists the row again
    val appsVersion = AppRowStore.version
    // Ajustes › Inicio › Bibliotecas de Jellyfin: a library switched off or on (or its titles read) lists every row again
    val librariesVersion = LibraryPrefs.version
    // Plan de maratón made, moved or cancelled on a series' page: Seguir viendo again, its series first
    val planVersion = Marathons.version
    // The wizard's Ahora no: the apps alone, and the rows of Inicio's own that need no Jellyfin, until a config is saved
    val appsAlone = AppsOnly.on
    // Ajustes › Fuentes: a source switched on or off lists every row again
    val sourcesVersion = Sources.version
    // Nocte's cover over the first listing of its start (EntryCover, Startup), and the network's comings while Inicio
    // waits for Jellyfin (InicioWait)
    val firstCover = remember { com.nocte.tv.Startup.takeCover() }
    val network = remember { NetworkWake(context.applicationContext) }
    // Mi lista's widget come to a desktop whose row Mi lista is hidden: its titles are asked for then alone
    val listAlone = remember(rowsVersion, WidgetStore.version) {
        InicioRows.MY_LIST in InicioPrefs.hidden(context) && WidgetStore.holds(context, WidgetKind.MY_LIST)
    }
    val load by produceState<Load>(Load.Loading, refresh, rowsVersion, appsVersion, librariesVersion, planVersion, appsAlone,
        sourcesVersion, listAlone) {
        // No Jellyfin (off in Ajustes › Fuentes, or not set up): Inicio without Jellyfin, «Ahora en directo» leading it
        val server = NocteApp.of(context).server()
        if (server == null) {
            value = withContext(Dispatchers.IO) { alone(context) }
            return@produceState
        }
        // A config came while Ahora no held (the computer's): Jellyfin's Inicio again, its places with it
        if (appsAlone) AppsOnly.end(context)
        var answered = false
        // The apps alone for a Jellyfin that has not answered, their top telling why (made once a listing)
        var awayLoad: Load.Ready? = null
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (answered) return@repeatOnLifecycle
            // Plan de maratón's line for Inicio's notice, as this listing found it
            var planLine: Marathons.Told? = null
            network.start()
            try {
                // The first listing waits under the cover, its grace counted from Nocte's start; a later one keeps
                // what is on show while it asks
                val grace = if (value == Load.Loading) InicioWait.graceLeft(com.nocte.tv.Startup.sinceStart()) else 0L
                InicioWait.untilHeard(
                    attempt = {
                        withContext(Dispatchers.IO) {
                            val started = System.nanoTime()
                            try {
                                // The day's titles of the household's services for Top 10 and Porque viste (DailyKeeper)
                                val outside = async { runCatching { DailyKeeper.outside(context) }.getOrNull() }
                                // Elegidas para ti, the carousel's reasons and the themed rows: the day's AI pass, with a Gemini key
                                val ai = async { runCatching { DailyKeeper.ai(context) }.getOrNull() }
                                // Plan de maratón: where it stands and its series' card, asked beside the rows only while one runs
                                val plan = async { runCatching { Marathons.stand(context, server, PlanWords(context)) }.getOrNull() }
                                val apps = AppCatalog.tvApps(context)
                                // What the cards' menus took off or put aside, read before the rows first draw
                                ContinueHidden.load(context)
                                PutAside.refs(context)
                                // Recomendado para ti, De tus géneros and Explorar por género: the day's discovery (DailyKeeper)
                                val discovery = async { runCatching { DailyKeeper.discovery(context) }.getOrNull() }
                                // Bibliotecas: the libraries as last heard; asked for only the first time ever
                                val libraries = LibraryPrefs.known(context).ifEmpty { runCatching { server.libraries() }.getOrDefault(emptyList()) }
                                // A row hidden in Ajustes asks for nothing
                                val hidden = InicioPrefs.hidden(context)
                                // Mi lista, after Top 10, and its widget: the page's titles that the household can watch
                                val listThere = WidgetStore.holds(context, WidgetKind.MY_LIST)
                                val myList = if (InicioRows.MY_LIST in hidden && !listThere) null
                                    else async { runCatching { MyListRow.titles(context, server) }.getOrNull() }
                                // Próximamente: its row, and the line of a followed series' hero whichever row its card is in
                                val followed = DailyKeeper.upcoming(context)
                                val made = server.inicio(titles, if ("top10" in hidden) emptyList() else DailyKeeper.top10(context),
                                    DailyKeeper.sagas(context).takeIf { "saga" !in hidden },
                                    followed.takeIf { "upcoming" !in hidden }, outside.await(), hidden, ai.await(),
                                    discovery.await(), libraries,
                                    upcomingTheirs = if ("upcoming" in hidden) emptyList() else DailyKeeper.upcomingTheirs(context, followed),
                                    myList = myList?.await().takeIf { InicioRows.MY_LIST !in hidden })
                                // The plan's series first in Seguir viendo; in the household's order (Ajustes › Inicio's Mover)
                                val standing = plan.await()
                                planLine = standing?.line
                                val led = Marathons.lead(made, standing, titles.resume)
                                val data = led.copy(rows = RowOrder.sort(led.rows, InicioPrefs.order(context)) { it.key },
                                    coming = followed?.series?.toMap().orEmpty(), list = myList?.await().orEmpty())
                                DreamStore.keepInicio(context, data)
                                Out.i("inicio: ${data.picks.size} picks, ${data.rows.size} rows, ${data.rows.sumOf { it.titles.size }} cards, " +
                                    "${apps.size} apps in ${(System.nanoTime() - started) / 1_000_000} ms")
                                Load.Ready(data, apps)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failed: Exception) {
                                Out.failure("inicio: Jellyfin failed", failed)
                                null
                            }
                        }
                    },
                    wakes = network.wakes,
                    graceMs = grace,
                    away = {
                        // The cover, or Ahora no's top, give way to the apps alone telling why; rows on show stay
                        val shown = value
                        if (shown == Load.Loading || shown is Load.Ready && shown.alone && !shown.away) {
                            value = awayLoad ?: withContext(Dispatchers.IO) { alone(context, away = true) }
                                .also { awayLoad = it }
                        }
                    },
                    heard = { ready ->
                        answered = true
                        Marathons.offer(planLine)
                        value = ready
                    })
            } finally {
                network.stop()
            }
        }
    }
    // What is new in the series the household watches, and the films watched in another copy (Seen): heard once Inicio
    // has its rows, and again after playback
    val ready = (load as? Load.Ready)?.alone == false
    LaunchedEffect(refresh, ready) {
        FichaAhead.forget()
        if (!ready) return@LaunchedEffect
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        delay(FRESH_AFTER_MS)
        launch { Seen.refresh(server, force = refresh > 0) }
        Freshness.refresh(server, force = refresh > 0)
    }
    // Inicio's ground, Brisa's (BrisaGround): under a page or the player too (Inicio drawing nothing else then, the ground is
    // what lies under them). The spotlight's picture is a window on it, never the whole screen
    Box(Modifier.fillMaxSize()) {
        // Nothing under the desktop's landscape, which covers it whole (DeskCover)
        BrisaGround(Modifier.drawWithContent { if (!DeskCover.whole()) drawContent() })
        // A first load past the start's (a bench's new start): the loading mark in the screen's middle, under Inicio as it comes
        com.nocte.tv.ui.look.LoadingMark(load == Load.Loading && !firstCover, Modifier.fillMaxSize())
        when (val state = load) {
            Load.Loading -> Unit
            is Load.Ready -> InicioContent(state.data, state.apps, focusStart, onPlay, onOpen, onPlace, onReady,
                onGrid, onWatch, home = home, onAsk = onAsk.takeIf { askOn && !state.alone }, appsOnly = state.alone,
                onAllApps = onAllApps, live = state.live, ways = ways,
                alone = when {
                    !state.away -> Alone.WITHOUT
                    network.online -> Alone.NO_JELLYFIN
                    else -> Alone.NO_NETWORK
                })
        }
        // Nocte's cover over the first listing of its start, Android's splash's twin (EntryCover)
        if (firstCover) EntryCover(waiting = load == Load.Loading, online = network.online,
            jellyfin = remember { NocteApp.of(context).server() != null })
    }
}

/**
 * Inicio: a desktop with its rows one Down below it (the household's sketches, 30 December 2026: docs/brisa/escritorio.py),
 * in both editions. The desktop ([Desktop]) is what it opens on and what HOME shows: its landscape, the clock, what waits
 * today, «Sigue donde estabas» and the dock, whose Todas las apps opens [onAllApps]. Down from the dock opens the rows: the
 * desktop lifts away and the page rises from under it (DeskPass), the spotlight telling the focused card over them; Up from the
 * first row, or Back, brings the desktop back, the focus on the dock where it was. What the desktop holds is no row: Seguir
 * viendo, Seguir escuchando, Seguir jugando and Aplicaciones.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun InicioContent(data: InicioData, apps: List<AppTile>, focusStart: FocusRequester,
                          onPlay: (UUID, Int) -> Unit, onOpen: (Title) -> Unit, onPlace: (Place) -> Boolean,
                          onReady: () -> Unit, onGrid: (Shelf) -> Unit = {}, onWatch: (Channel) -> Unit = {},
                          liveClock: Long? = null, momentAt: LocalDateTime? = null, home: Int = 0,
                          onAsk: (() -> Unit)? = null,
                          appsOnly: Boolean = false, alone: Alone = Alone.WITHOUT,
                          onAllApps: () -> Unit = {}, live: LiveNow? = null, ways: MiniWays = MiniWays()) {
    val look = LocalLook.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // A row a screen away on either side stays composed: going down and back up made each one again as it came (30 December
    // 2026: the interface's thread from 2 to 9 ms a frame on the TV)
    val listState = rememberLazyListState(remember { LazyLayoutCacheWindow(ahead = PageGrid.H.dp, behind = PageGrid.H.dp) })
    /** Each row's focus by its key, kept across reloads (the player's refresh), so a focused card stays focusable. */
    val rowFocus = remember { HashMap<String, RowFocus>() }
    /**
     * The dock's places: those whose source is on (Ajustes › Fuentes) in the household's order; without
     * Jellyfin, those that work so (Sources).
     */
    val places = dockPlaces(appsOnly)
    /**
     * Inicio without Jellyfin (Jellyfin off in Ajustes › Fuentes, or not set up: native/docs/roadmap.md, step 3): the same
     * desktop with the sources there are, and its rows the household's channels; not the one for a Jellyfin away, whose words
     * say why.
     */
    val withoutJellyfin = appsOnly && alone == Alone.WITHOUT
    /** The desktop's focus: its dock, its plates and the widgets over them. */
    val desk = remember { DeskFocus() }
    val menus = LocalCardMenus.current
    val nowPlaying = LocalNowPlaying.current
    /** The household's apps, the dock's first of them: one taken off with its menu goes here at once. */
    var tiles by remember(apps) { mutableStateOf(apps) }
    /**
     * What Inicio filled itself of its rows that wait (near the focus or a few seconds after it shows, never as it loads):
     * each library's tile and row, Ahora en directo's channels, the other parts' items. Kept across reloads.
     */
    val shelves = remember { mutableStateMapOf<UUID, LibraryShelf>() }
    var liveNow by remember { mutableStateOf(live) }
    /** The desktop's own parts have been read (or are taking long): its plates and its widgets come in together. */
    var deskReady by remember { mutableStateOf(false) }
    val shelfItems = remember { mutableStateMapOf<String, List<ShelfItem>>() }
    /** The moment Inicio según la hora orders the rows by: read again only while the focus is on the desktop, never under it. */
    var moment by remember { mutableStateOf(HourOrder.moment(momentAt ?: LocalDateTime.now())) }
    var listening by remember { mutableStateOf(InicioShelves.listening?.active() == true) }
    val byHour = InicioPrefs.byHour(context)
    val pinned = InicioPrefs.pinned(context)
    /**
     * Para esta noche (Kodyfin's idea, 8 December 2026: "una propuesta diaria a la hora de cenar, según lo que lleváis
     * viendo"): from seven in the evening, with Inicio según la hora, the day's proposal leads Elegidas para ti.
     */
    val tonight = data.tonight?.takeIf { byHour && moment == Moment.EVENING }
    val switchedOff = InicioPrefs.hidden(context)
    /** The rows under the desktop as filled ([underDesk]), in the hour's order, and as the cards' menus left them: taken off, marked watched, put aside ([shownRows]). */
    val putAside = PutAside.version
    val takenOff = ContinueHidden.version
    val filledRows by remember(data, switchedOff, putAside, takenOff, moment, listening, byHour, pinned, tonight, withoutJellyfin) {
        derivedStateOf {
            val filled = rowsUnder(data.rows, switchedOff)
                .map { row -> filledRow(row, shelves, liveNow, shelfItems, TvRows.services, TvRows.youtube) }
                .map { row ->
                    if (tonight == null || row.key != AiRows.CHOSEN_KEY) row
                    else row.copy(titles = listOf(tonight) + row.titles.filter { it.id != tonight.id })
                }
            val family = familyLibraries(data.libraries)
            // Without Jellyfin, the household's order alone: Inicio según la hora is Jellyfin's Inicio's (Ajustes › Inicio)
            val ordered = if (!byHour || withoutJellyfin) filled else HourOrder.arrange(filled, { it.key }, pinned, moment, listening) { row ->
                row.key.startsWith("${Libraries.ROWS_KEY}:") && row.key.substringAfter(':') in family
            }
            shownRows(context, ordered)
        }
    }
    /**
     * The rows filled late whose place showed under the open shelves as they came (a library's, Ahora en directo, Seguir
     * escuchando): held back, still waiting, until the focus next moves from row to row, the shelves close or a page covers
     * Inicio; they then fade in where they stand (look.md, rule 9: what comes late never moves what is on screen). Until 13
     * December 2026 they popped in under the focused row and pushed the rows under it down.
     */
    val held = remember { mutableStateMapOf<String, Unit>() }
    /** The rows as they show: [filledRows], those [held] back still waiting (same places, so their indices are the same). */
    val rows by remember(data, switchedOff, putAside, takenOff, moment, listening, byHour, pinned, tonight) {
        derivedStateOf {
            if (held.isEmpty()) filledRows
            else filledRows.map { row -> if (!row.pending && row.key in held) row.copy(pending = true) else row }
        }
    }
    /** The rows now, for the effects that outlive a composition (the focus's, the fills'), and as filled, held ones too. */
    val rowsNow by rememberUpdatedState(rows)
    val filledNow by rememberUpdatedState(filledRows)
    // What is on is read at this time, again every half minute (the shots hold it still)
    val liveTime = liveClock ?: rememberLiveNow()
    val timeNow by rememberUpdatedState(liveTime)
    /** The desktop's widgets: where the household left them, those whose sources are on. */
    val asks = onAsk != null
    val sourcesVersion = Sources.version
    val offered = remember(sourcesVersion, appsOnly, asks) { widgetsOffered(appsOnly, asks) }
    val spots = remember(WidgetStore.version, offered) { WidgetStore.shown(context, offered) }
    val widgetsThere = remember(spots) { spots.mapTo(HashSet<WidgetKind>()) { it.kind } }
    val once = remember(widgetsThere) { Once(widgetsThere) }
    /** The day's premieres, for the widget Próximos estrenos. */
    var premieres by remember { mutableStateOf(PremieresShown()) }
    /** What they show: the same data draws the same, so what changes composes the widgets it changes alone. */
    val widgetData by remember(data, putAside, takenOff, widgetsThere) {
        derivedStateOf {
            val cards = data.rows.asSequence().flatMap { it.titles }
            val channel = widgetChannel(liveNow, LiveFavourites.current, LiveWatched.current.recent(LiveWatched.nowSeconds()), timeNow)
            val list = data.list.filter { keeps(InicioRows.MY_LIST, it, emptyList(), emptySet()) }
            fun last(row: String) = shelfItems[row]?.map { InicioShelves.title(row, it) }?.firstOrNull { keeps(row, it, emptyList(), emptySet()) }
            val tonight = tonightItems(cards, data.coming, Reminders.current, timeNow)
            WidgetData(deskReady, tonight = tonight,
                evening = liveNow?.takeIf { WidgetKind.TONIGHT in widgetsThere }
                    ?.let { evening(theirChannels(it, LiveFavourites.current, timeNow), it.guide, timeNow, tonight) }.orEmpty(),
                list = list.take(LIST_POSTERS), saved = maxOf((MyListRow.saved ?: 0) - (data.list.size - list.size), list.size),
                coming = if (WidgetKind.COMING in widgetsThere) comingLists(cards, data.coming, premieres, LocalDate.now().toEpochDay()) else ComingLists(),
                added = newest(cards, LIST_POSTERS), listening = last(InicioRows.LISTENING), game = last(InicioRows.GAMES),
                channel = channel, on = channel?.let { shown -> liveNow?.let { Schedule.now(it.guide[shown.key], timeNow) } }, live = liveNow)
        }
    }
    /** What the widgets' mini apps read of all this, live, and what they ask of it (MiniApp.kt). */
    val feed = remember { MiniFeed() }
    /** «Sigue donde estabas»: the rows the desktop holds, as filled and as their cards' menus left them, and the last channel. */
    val plates by remember(data, switchedOff, putAside, takenOff, widgetsThere) {
        derivedStateOf {
            val held = shownRows(context, data.rows.filter { it.key in DESK_ROWS && it.key !in switchedOff }
                .map { row -> filledRow(row, shelves, liveNow, shelfItems, TvRows.services, TvRows.youtube) }).associate { it.key to it.titles }
            val off = ContinueHidden.load(context)
            fun last(row: String) = held[row]?.firstOrNull()
                ?.takeIf { title -> ContinueHidden.showsPart(off, row, ((title.special as? ShelfMark)?.playedAt ?: 0) / 1000) }
            deskPlates(held[InicioRows.CONTINUE].orEmpty(), last(InicioRows.LISTENING),
                liveNow?.lastWatched()?.takeIf { ContinueHidden.showsPart(off, InicioRows.LIVE, LiveWatched.current.at(it.key)) }?.let(::channelTitle),
                last(InicioRows.GAMES), widgetsThere)
        }
    }

    /** Where the focus is: 0 the desktop, then the rows' (open). */
    var focusedItem by remember { mutableIntStateOf(0) }
    var focusedTitle by remember { mutableStateOf<Title?>(null) }
    /** The focused card's place in its row. */
    var focusedIndex by remember { mutableIntStateOf(0) }
    var restedTitle by remember { mutableStateOf<Title?>(null) }
    /** The focused card's place in Top 10 (the spotlight's "N.º 2 de la semana"), and the rested one's. */
    var focusedRank by remember { mutableStateOf<Int?>(null) }
    var restedRank by remember { mutableStateOf<Int?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    /** The notice of what came from Mi lista's titles from elsewhere, held longer. */
    var arrival by remember { mutableStateOf<String?>(null) }
    val firstRowItem = 1
    // The focus's state is read through derived states and in effects, never in the page's body: a press along the shelves
    // composes again only what shows it (the cards, then the spotlight once it rests). Read in the body, every press composed
    // the whole page again, every row with it, 20 to 30 ms on the TV, a frame or two lost each time (13 December 2026)
    val top by remember { derivedStateOf { focusedItem < firstRowItem } }
    /** The rows are open while the focus is in them. */
    val open = !top
    /**
     * [open] read where the focus asks for it (the cards' and the desktop's focus properties): opening composes no row again,
     * and the desktop takes no focus from the moment the rows open.
     */
    val openNow = remember { { focusedItem >= firstRowItem } }
    val closedNow = remember { { focusedItem < firstRowItem } }
    /**
     * The shelves' focused row, kept as they close: the rows above it stay gone while the shelves fade out. Faded by the
     * focus alone, they came back over the spotlight as the shelves went (the PC's shots, 13 December 2026).
     */
    var shelfItem by remember { mutableIntStateOf(firstRowItem) }
    /** Under a page or the player, the item the focus goes back to as Inicio shows again; -1 while it shows. */
    var comingBack by remember { mutableIntStateOf(-1) }
    /** One more each time the shelves have closed: every row back at its first card (HomeReset), as Home's press does. */
    var rowsBack by remember { mutableIntStateOf(0) }
    val covered = LocalCovered.current
    val inSight = LocalInSight.current
    /** The shelves' column laid out at once ([LaidOut]), for a key that outruns it. */
    val columnLayout = remember { arrayOfNulls<Remeasurement>(1) }
    // The corner's own clock stays away while the desktop, with its own, shows on top
    DisposableEffect(top, covered) {
        val mine = top && !covered
        if (mine) StatusCorner.desktop = true
        onDispose { if (mine) StatusCorner.desktop = false }
    }
    DisposableEffect(once) {
        StatusCorner.desktopSong = !once.song
        onDispose { StatusCorner.desktopSong = false }
    }
    /** Vesper Home's evening: from half an hour after sunset to sunrise, read again every minute ([Evening]). */
    val evening by produceState(remember { eveningNow(context, momentAt) }, momentAt) {
        while (true) {
            value = eveningNow(context, momentAt)
            if (momentAt != null) break
            delay(MOMENT_EVERY_MS)
        }
    }

    /** A row's focus by its key. */
    fun focusOf(key: String): RowFocus = rowFocus.getOrPut(key) { RowFocus() }

    /** The focus on [item]: the desktop, where it was left, or a row's card; false when that is not there. */
    fun focusBack(item: Int = focusedItem): Boolean =
        if (item < firstRowItem) desk.restore() else rows.getOrNull(item - firstRowItem)?.let { focusOf(it.key).restore() } == true

    /**
     * Counts [jumpTo]'s: a jump stops the column's glide, so the glide starts again for the focused row even where that is the
     * one it was going to (Down, Up and Down within a frame left the focus on a row below the screen's foot).
     */
    var jumps by remember { mutableIntStateOf(0) }
    /** The shelves' column with the row at [index] on its top line, composed and laid out within this call. */
    fun jumpTo(index: Int) {
        if (listState.firstVisibleItemIndex == index && listState.firstVisibleItemScrollOffset == 0) return
        listState.requestScrollToItem(index)
        runCatching { columnLayout[0]?.forceRemeasure() }
        jumps++
    }

    /**
     * Down from the dock: the rows open, the focus on the first one's first title (the
     * rows' rule, RowFocus: a key into a row lands on its first title).
     */
    fun openShelves(): Boolean {
        val first = rows.indexOfFirst { !it.pending }
        if (first < 0) return false
        val row = rows[first]
        // The spotlight tells the card the focus lands on from the move's first frame (its words and its backdrop began to
        // change twice, the frame before the focus came telling another)
        row.titles.firstOrNull()?.let { title ->
            focusedTitle = title
            focusedIndex = 0
            focusedRank = if (row.ranked && title.elsewhere == null) 1 else null
        }
        focusedItem = firstRowItem + first
        shelfItem = focusedItem
        // At once: the cards take the focus from the moment the shelves are open ([openNow]), and a key pressed before the
        // next frame sets off from the row (RowFocus.land)
        jumpTo(first)
        if (focusOf(row.key).home()) return true
        // The row not composed yet (a first open): as it is, unless a press meanwhile took the focus on
        val to = focusedItem
        scope.launch {
            listState.scrollToItem(0)
            repeat(2) {
                awaitFrame()
                if (focusedItem != to || focusOf(row.key).home()) return@launch
            }
        }
        return true
    }

    /**
     * Up from the first row, or Back: the desktop comes back, the focus on its dock where it was; once the rows are out of
     * sight every one is back at its first title, as a key leaving a row sends it there (RowFocus).
     */
    fun closeShelves() {
        focusedItem = 0
        // At once, as the rows open
        val there = desk.toDock()
        scope.launch {
            if (!there) {
                awaitFrame()
                if (focusedItem < firstRowItem) desk.toDock()
            }
            delay(Motion.SCENE_MS.toLong())
            if (focusedItem < firstRowItem) {
                rowFocus.values.forEach { it.moved(0) }
                rowsBack++
                restedTitle = null
                restedRank = null
            }
        }
    }
    // A row a menu emptied goes: the focus that was on the last row comes up to the one before it, or back to the dock
    LaunchedEffect(rows.size) {
        val last = firstRowItem + rows.size - 1
        if (focusedItem > last) {
            if (last < firstRowItem) closeShelves() else {
                focusedItem = last
                shelfItem = last
            }
        }
    }

    /**
     * Before a late row's titles are written ([key]'s, still waiting): where its place shows under the open shelves it is
     * held back ([held]); out of sight (the shelves closed, Inicio covered, its place under the screen's foot) it comes at
     * once, moving nothing on screen.
     */
    fun holdIfShown(key: String) {
        if (comingBack >= 0 || focusedItem < firstRowItem) return
        if (rowsNow.firstOrNull { it.key == key }?.pending != true) return
        val info = listState.layoutInfo
        val place = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        if (place.offset < info.viewportEndOffset - with(density) { BELOW.dp.roundToPx() }) held[key] = Unit
    }

    // The rows held back come as the focus moves from row to row (the shelves closing too), or as a page covers Inicio
    LaunchedEffect(Unit) {
        snapshotFlow { focusedItem to (comingBack >= 0) }.collect { held.clear() }
    }

    /**
     * Down from the row at [rowIndex] onto one held back under it: it comes, and the focus goes to its first title once it
     * is there (until then it has no card to take the focus, which went on past it).
     */
    fun toHeldBelow(rowIndex: Int): Boolean {
        val all = filledNow
        val next = (rowIndex + 1 until all.size).firstOrNull { !all[it].pending } ?: return false
        val key = all[next].key
        if (key !in held) return false
        held.clear()
        // Unless a press meanwhile took the focus on (a held key)
        val from = firstRowItem + rowIndex
        scope.launch {
            awaitFrame()
            awaitFrame()
            if (focusedItem != from) return@launch
            if (!focusOf(key).home()) {
                awaitFrame()
                if (focusedItem == from) focusOf(key).home()
            }
        }
        return true
    }

    /** How far the row at [rowIndex] is from its line, in the board's pixels: a held key's repeats wait on it ([heldWaits]). */
    fun behind(rowIndex: Int): Float {
        val row = rowsNow.getOrNull(rowIndex) ?: return 0f
        val at = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == row.key }?.offset ?: return Float.MAX_VALUE
        return at / density.density + if (row.ranked) SHELVES_TOP - RANKED_TOP else 0
    }

    /**
     * Up ([way] -1) or Down (1) from the row at [rowIndex]: the next row's first card, by the rows' order and never by where
     * they stand: with a key every frame or two the rows are still to be laid out, and a search among them went past one or
     * back to the one before (the household, 30 December 2026: «el salto es especialmente errático»). A row not composed yet
     * comes in this same call.
     */
    fun stepRows(rowIndex: Int, way: Int): Boolean {
        if (way > 0 && toHeldBelow(rowIndex)) return true
        if (way < 0 && rowIndex == rowsNow.indexOfFirst { !it.pending }) {
            closeShelves()
            focusOf(rowsNow[rowIndex].key).backToStart()
            return true
        }
        val all = rowsNow
        var next = rowIndex + way
        while (next in all.indices && all[next].pending) next += way
        if (next !in all.indices) return false
        val to = focusOf(all[next].key)
        val item = firstRowItem + next
        // Keys outran the column by more than a row (the one being left not in sight yet): it jumps to the next first. A row kept
        // ready past the screen's foot took the focus and was let go of a frame later, the focus with it
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == rowIndex }) jumpTo(next)
        if (!to.home() || focusedItem != item) {
            // Not there yet (quick presses): the row being left goes to its line at once, which brings the next one ([BELOW]).
            // Never Compose's own search for it: it tried the row's last card on its way to the first, and the row set off after it
            jumpTo(rowIndex)
            if (!to.home() || focusedItem != item) {
                jumpTo(next)
                to.home()
            }
        }
        if (focusedItem != item) return true
        all.getOrNull(rowIndex)?.let { focusOf(it.key).backToStart() }
        return true
    }

    // The spotlight tells the first card at once as the shelves open, then a card only once the focus rests on it: until 8
    // December 2026 the hero followed every press until the first rest, and a walk along a row rebuilt it at each card
    LaunchedEffect(Unit) {
        snapshotFlow { Triple(focusedTitle, focusedRank, top) }.collectLatest { (title, rank, atTop) ->
            // Back on the desktop it stays as it was until the rows are out of sight ([closeShelves])
            if (atTop) return@collectLatest
            if (restedTitle != null) {
                delay(SPOT_REST_MS)
                // Never over a moving row or column: the words and the backdrop's fade wait for the glide to settle
                Glides.settled()
            }
            restedTitle = title
            restedRank = rank
            // Its page, read before OK asks for it
            if (title != null) FichaAhead.rest(context, title)
        }
    }
    // The backdrops the spotlight may tell next, into the disk cache once the focus rests on a card: the next cards along
    // its row, the one before, and where Up and Down land (BackdropsAhead)
    LaunchedEffect(Unit) {
        snapshotFlow { Triple(focusedItem, focusedIndex, top) }.collectLatest { (item, index, atTop) ->
            if (atTop) return@collectLatest
            delay(BACKDROPS_AHEAD_AFTER_MS)
            val rowsAt = rowsNow
            val rowIndex = item - firstRowItem
            val row = rowsAt.getOrNull(rowIndex) ?: return@collectLatest
            val along = listOf(index + 1, index + 2, index + 3, index - 1).mapNotNull { row.titles.getOrNull(it) }
            val across = listOf(rowIndex + 1, rowIndex - 1).mapNotNull { rowsAt.getOrNull(it) }
                .mapNotNull { near -> near.titles.getOrNull(focusOf(near.key).current) }
            BackdropsAhead.ask(context, (along + across).mapNotNull { it.backdrop })
        }
    }
    // While the desktop shows, the spotlight already tells the first row's first title, so its picture is there as the rows open
    LaunchedEffect(Unit) {
        snapshotFlow { if (top && restedTitle == null) rowsNow.firstOrNull { !it.pending }?.titles?.firstOrNull() else null }
            .collect { first -> if (first != null) focusedTitle = first }
    }
    // Under a page or the player Inicio waits as it was: not drawn, and its focus back where it was
    // as it shows again
    LaunchedEffect(covered) {
        if (covered) {
            if (comingBack < 0) comingBack = focusedItem
            return@LaunchedEffect
        }
        if (comingBack < 0) return@LaunchedEffect
        // Back on Inicio the spotlight tells the card the focus comes back to at once, never the one it last rested on:
        // the rows may have changed under the page (a reload after the player, Inicio según la hora), and the TV showed NCIS
        // Origins' hero over The Last Anniversary (9 December 2026)
        restedTitle = null
        restedRank = null
        awaitFrame()
        // Usually there already, as the focus entered Inicio (the root's onEnter below)
        focusBack(comingBack)
        comingBack = -1
    }
    // Inicio según la hora: the moment is read again while the focus is on the desktop, never while
    // it is in the rows, so no row moves where the household is looking; while music plays, Seguir escuchando rises
    LaunchedEffect(top, covered) {
        while (top && !covered) {
            moment = HourOrder.moment(momentAt ?: LocalDateTime.now())
            listening = InicioShelves.listening?.active() == true
            delay(MOMENT_EVERY_MS)
        }
    }
    // The music and the game of «Sigue donde estabas» as their parts change them (a collection played, a game left), each row's version
    // as its items were last read: read again while Inicio is out of sight (a page, the player or a game over it, another
    // app in front) or as it comes back (a game's layer goes in the frame its version moves), so the one just played is
    // first as Inicio shows again; never while it shows, where a card would move under the focus (music put on from the
    // row's own card waits so). Ahora en directo follows the channels' history by itself (LiveWatched, a state)
    val shelvesRead = remember { HashMap<String, Int>() }
    val shelfVersions = mapOf(InicioRows.LISTENING to (InicioShelves.listening?.version ?: 0),
        InicioRows.GAMES to (InicioShelves.games?.version ?: 0))
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val away = covered || !lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val wasAway = remember { booleanArrayOf(false) }
    LaunchedEffect(away, shelfVersions) {
        val back = wasAway[0] && !away
        wasAway[0] = away
        for (row in InicioShelves.stale(shelvesRead, shelfVersions, away, back)) {
            val provider = InicioShelves.of(row) ?: continue
            val version = shelfVersions.getValue(row)
            try {
                val items = withContext(Dispatchers.IO) { provider.recent(context.applicationContext) }
                holdIfShown(row)
                shelfItems[row] = items
                shelvesRead[row] = version
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                Out.failure("inicio: a row of its own failed", failed)
            }
        }
    }
    // Inicio without Jellyfin: En directo's channels as kept (read as it opened) and again as the lineup, the guide or the
    // household's arrangement change (the channels they hid left out); with no lineup kept (a first start), one made now, as
    // Directo makes it opening, and the guide after it
    /** Without Jellyfin: whether the first lineup, asked for as Inicio opened, has been answered (or could not be had). */
    var lineupAsked by remember { mutableStateOf(false) }
    if (withoutJellyfin && Sources.on(Source.LIVE)) LaunchedEffect(Unit) {
        val app = context.applicationContext
        val tv = withContext(Dispatchers.IO) {
            LiveKeeper.load(app)
            LiveFavourites.load(app)
            LiveWatched.load(app)
            LiveArrangement.load(app)
            LiveApps.last ?: LiveApps.read(app)
        }
        launch {
            LiveKeeper.ensure(app)
            lineupAsked = true
        }
        snapshotFlow { Triple(LiveKeeper.lineup, LiveKeeper.guide, LiveArrangement.current) }.collect { (lineup, guide, arranged) ->
            if (lineup == null) return@collect
            val now = liveNow
            val offered = LiveArrangement.dial(LiveChannels.offered(lineup, tv.labels), arranged).channels
            if (now == null || now.offered != offered || now.guide !== guide) liveNow = LiveNow(offered, guide, tv, first = true)
        }
    }
    // What the desktop shows of its own (the music, the game, the channel left last, the reminders), read as Inicio opens, off
    // the main thread and at once: its plates and its widgets come in together, or without what takes too long
    LaunchedEffect(data) {
        val app = context.applicationContext
        val kept = data.rows.map { it.key }
        val reads = buildList {
            add(launch(Dispatchers.IO) { Reminders.load(app) })
            if (!withoutJellyfin && Sources.on(Source.LIVE)) add(launch {
                val made = withContext(Dispatchers.IO) {
                    LiveKeeper.load(app)
                    LiveFavourites.load(app)
                    LiveWatched.load(app)
                    LiveArrangement.load(app)
                    val tv = LiveApps.last ?: LiveApps.read(app)
                    // The household's channels, the ones they hid left out (Editar canales)
                    LiveNow(LiveArrangement.dial(LiveChannels.offered(LiveKeeper.lineup, tv.labels)).channels, LiveKeeper.guide, tv)
                }
                holdIfShown(InicioRows.LIVE)
                liveNow = made
            })
            for (row in listOf(InicioRows.LISTENING, InicioRows.GAMES)) {
                val provider = InicioShelves.of(row)?.takeIf { row in kept } ?: continue
                add(launch {
                    val version = provider.version
                    try {
                        shelfItems[row] = withContext(Dispatchers.IO) { provider.recent(app) }
                        shelvesRead[row] = version
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failed: Exception) {
                        Out.failure("inicio: a part of the desktop failed", failed)
                    }
                })
            }
        }
        withTimeoutOrNull(DESK_WAIT_MS) { reads.joinAll() }
        deskReady = true
    }
    // Próximos estrenos' day, read while its widget is there, and as the daily pass makes another
    val premieresMade by DailyKeeper.premieresMade.collectAsState()
    LaunchedEffect(data, premieresMade, WidgetKind.COMING in widgetsThere) {
        if (WidgetKind.COMING in widgetsThere) runCatching { withContext(Dispatchers.IO) { DailyKeeper.premieres(context.applicationContext) } }.getOrNull()?.let { premieres = it }
    }
    // A widget put on the desktop whose part's row is hidden in Ajustes: read as it comes
    LaunchedEffect(data, widgetsThere) {
        for ((kind, row) in WIDGET_ROWS) {
            if (kind !in widgetsThere || shelfItems[row] != null || data.rows.any { it.key == row }) continue
            val provider = InicioShelves.of(row) ?: continue
            shelvesRead[row] = provider.version
            runCatching { withContext(Dispatchers.IO) { provider.recent(context.applicationContext) } }.getOrNull()?.let { shelfItems[row] = it }
        }
    }
    // Each library's tile and row, filled one at a time, never as Inicio loads: at once as the focus comes near one, every
    // other a few seconds after Inicio shows, keys or not ([FillTurn]); one light request a library
    val coveredNow by rememberUpdatedState(covered)
    LaunchedEffect(data) {
        val shownAt = SystemClock.uptimeMillis()
        val app = context.applicationContext
        val left = fills(data, shelves.keys).toMutableList()
        val started = SystemClock.uptimeMillis()
        var asked = 0
        while (left.isNotEmpty()) {
            val shown = rowsNow
            val turn = if (coveredNow) null else FillTurn.next(left.map { fill -> shown.indexOfFirst { it.key == fill.anchor } },
                focusRow = focusedItem - firstRowItem, settled = SystemClock.uptimeMillis() - shownAt >= FILL_AFTER_MS)
            if (turn == null) {
                delay(FILL_POLL_MS)
                continue
            }
            val fill = left.removeAt(turn)
            try {
                val made = LibraryFill.standIn?.invoke(fill.library) ?: NocteApp.of(app).server()?.let { server ->
                    asked++
                    withContext(Dispatchers.IO) { server.libraryShelf(fill.library) }
                }
                if (made != null) {
                    // Held back first where its place shows under the open rows (holdIfShown)
                    holdIfShown(fill.anchor)
                    shelves[fill.library.id] = made
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                Out.failure("inicio: a row of its own failed", failed)
            }
            delay(FILL_STEP_MS)
        }
        if (asked > 0) Out.i("inicio: $asked libraries' tiles and rows in ${SystemClock.uptimeMillis() - started} ms")
        // What the household can walk down to, by the rows' kinds and counts (never a title)
        val shown = filledNow
        Out.i("inicio: ${plates.size} plates, ${spots.size} widgets; ${shown.count { !it.pending }} rows on show (${shown.filter { !it.pending }
            .joinToString { it.key.substringBefore(':') }}), ${shown.count { it.pending }} left empty")
    }
    val menuShown = menus.shown != null
    // The focused title stands in only for the frame before the effect above takes it as rested
    // A series the household follows says when its next episode comes, whichever row its card is in (Kodyfin's Próximamente)
    // Derived states, read only by the canvas, the atmosphere and the spotlight's words (InicioCanvas, InicioWords): the
    // focus resting on a card composes those again, never the page
    val subject = remember(data) {
        derivedStateOf {
            (restedTitle ?: focusedTitle)?.let { shown ->
                if (shown.coming != null || shown.kind != Kind.SERIES) shown
                else data.coming[shown.id]?.let { shown.copy(coming = it) } ?: shown
            }
        }
    }
    val subjectRank = remember { derivedStateOf { if (restedTitle != null) restedRank else focusedRank } }

    // The shelves move only here: the focused row's heading to the shelves' top, under the spotlight, the same line for
    // every row whatever its height; again as a row above it changes (a card's menu emptied one), never as one under it
    // fills, whose glide would start over. One glide ([ShelvesGlide], the app's follow) that the next press takes on from
    // where it is, at its speed: until 13 December 2026 each press started a 280 ms ease-in-out from rest, slow to set off,
    // so a held key's rows lagged and crept; until 29 December a decelerating glide started again at each press, at its
    // fastest each time (the household: «a trompicones»)
    val heights = remember(rows) { rows.map { shelfHeight(it) } }
    val heightsNow by rememberUpdatedState(heights)
    /** Where the last glide was going: what is left of it as the next press comes is how far behind the column is. */
    val glidingTo = remember { intArrayOf(0) }
    /** The column's speed as the next press takes its glide on, px a second. */
    val gliding = remember { floatArrayOf(0f) }
    /** The glide to [item]'s row, the rows [above] it this high. */
    suspend fun glideTo(item: Int, above: List<Int>) {
        if (item < firstRowItem) return
        val index = item - firstRowItem
        if (index !in heightsNow.indices) return
        val row = rowsNow.getOrNull(index)
        val lift = if (row?.ranked == true) SHELVES_TOP - RANKED_TOP else 0
        val target = with(density) { above.sumOf { it.dp.roundToPx() } + lift.dp.roundToPx() }
        // Where the column stands, by the row it was last laid out from and never by its number: a row filled above, or gone from
        // there, is counted in the rows before the column is laid out again, and the glide set off a whole row out of place
        val first = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == listState.firstVisibleItemIndex }?.key
        val from = rowsNow.indexOfFirst { it.key == first }.takeIf { it >= 0 } ?: listState.firstVisibleItemIndex
        val now = with(density) { heightsNow.take(from).sumOf { it.dp.roundToPx() } } + listState.firstVisibleItemScrollOffset
        val step = kotlin.math.abs(target - glidingTo[0])
        glidingTo[0] = target
        ShelvesGlide.run(listState, from = now.toFloat(), to = target.toFloat(),
            farPx = step + with(density) { ShelvesGlide.LAG.dp.toPx() }, instant = Motion.less, speed = gliding)
    }
    // Again as the focused item changes, or a row above it does (a card's menu emptied one); never as one under it fills
    LaunchedEffect(Unit) {
        snapshotFlow { Triple(focusedItem, heightsNow.take((focusedItem - firstRowItem).coerceAtLeast(0)), jumps) }
            .collectLatest { (item, above) -> glideTo(item, above) }
    }

    // The card with the focus gone from under it (its row emptied, its card taken off by what was read again): nothing had the
    // focus then, and no key did anything. The focus goes to the row's card there now, else to the next row there is
    LaunchedEffect(Unit) {
        fun lost(): Boolean {
            if (focusedItem < firstRowItem || comingBack >= 0 || coveredNow || menus.shown != null || StatusCorner.holds) return false
            return rowFocus.values.none { it.holds }
        }
        snapshotFlow { lost() to rowsNow }.collectLatest { (gone, _) ->
            if (!gone) return@collectLatest
            repeat(2) { awaitFrame() }
            if (!lost()) return@collectLatest
            val at = focusedItem - firstRowItem
            val all = rowsNow
            val to = (at until all.size).firstOrNull { !all[it].pending } ?: (minOf(at, all.size) - 1 downTo 0).firstOrNull { !all[it].pending }
            Out.i("inicio: the focus's card has gone from row $at; on row $to now")
            if (to == null) return@collectLatest closeShelves()
            if (focusBack(firstRowItem + to)) return@collectLatest
            jumpTo(to)
            focusBack(firstRowItem + to)
        }
    }

    // Come to rest, the focused card is on its row's line and its row on the shelves' (the household, three times on 30 December
    // 2026: rows that lose the focus and move oddly): where it is not, whatever the cause, it is put there and the log says which
    // kind of row it was and by how much, never a title
    LaunchedEffect(Unit) {
        snapshotFlow { Triple(focusedItem, focusedIndex, heightsNow) }.collectLatest { (item, index) ->
            for (wait in RESTS_AFTER_MS) {
                delay(wait)
                val row = rowsNow.getOrNull(item - firstRowItem) ?: return@collectLatest
                if (coveredNow || menus.shown != null || StatusCorner.holds) continue
                Glides.settled()
                val focus = focusOf(row.key)
                val lift = with(density) { (if (row.ranked) SHELVES_TOP - RANKED_TOP else 0).dp.roundToPx() }
                val down = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == row.key }?.let { it.offset + lift }
                val across = focus.off(with(density) { (Cinema.EDGE - Cinema.PAD).dp.toPx() })?.roundToInt()
                if (focus.holds && down != null && kotlin.math.abs(down) <= REST_NEAR && across != null &&
                    (kotlin.math.abs(across) <= REST_NEAR || across > 0 && focus.atEnd)) continue
                RowsAstray.count++
                RowsAstray.last = "row ${item - firstRowItem} ${row.key.substringBefore(':')}: down $down, across $across, in it ${focus.holds}"
                Out.w("inicio: row ${item - firstRowItem} (${row.key.substringBefore(':')}) card $index at rest off its place: down $down, across $across, " +
                    "focus ${if (focus.holds) "in it" else "elsewhere"}")
                if (!focus.holds && !focusBack(item)) continue
                focus.settle()
                glideTo(item, heightsNow.take(item - firstRowItem))
            }
        }
    }

    /** OK on a title of the household's services: its app on the TV, on the title's search where it has one. */
    fun openOutside(mark: ElsewhereMark, name: String) {
        val service = Services.of(mark.service) ?: return
        scope.launch {
            if (!AppCatalog.openService(context, service, name)) Out.i("inicio: ${service.key}'s app did not open")
        }
    }

    /** OK on a channel of Ahora en directo: it plays, or an app's channel opens its app (Directo's rule). */
    fun watchChannel(key: String) {
        val live = liveNow ?: return
        val channel = live.channel(key) ?: return
        if (channel.origin != Origin.APP) return onWatch(channel)
        if (!openApp(context, channel)) {
            notice = context.getString(R.string.live_app_missing, channel.app?.let { live.apps.labels[it] } ?: channel.name)
        }
    }

    /**
     * OK on a card of the TV's apps' own rows (a service's in Seguir viendo, a video of YouTube's): its app on it, by the
     * app's own way back; at the app's home where that cannot be had.
     */
    fun openInApp(packageName: String, intent: String?, what: String) {
        Out.i("inicio: $what opened in its app")
        if (!TvListings.open(context, packageName, intent)) notice = context.getString(R.string.tv_row_app_missing)
    }

    /** OK on an item of another part of Nocte's (Seguir escuchando, Seguir jugando): that part opens it. */
    fun openItem(mark: ShelfMark) {
        val item = shelfItems[mark.row]?.firstOrNull { it.key == mark.key } ?: return
        InicioShelves.of(mark.row)?.open(context, item)
    }

    /**
     * OK held on an item of another part's row, as on a title: its part's menu, the focus back on its card as it closes.
     * An album, a list or a mix of Seguir escuchando: Música's (Escuchar, Añadir a or Quitar de Mi lista); a game of Seguir
     * jugando: Continuar, and Desde el principio where Juegos offers it ([InicioShelf.restarts]); [last] at its end.
     */
    fun itemMenu(mark: ShelfMark, last: MenuItem? = null, back: () -> Unit = { focusBack() }) {
        val item = shelfItems[mark.row]?.firstOrNull { it.key == mark.key } ?: return
        val provider = InicioShelves.of(mark.row) ?: return
        when (mark.row) {
            InicioRows.LISTENING -> scope.launch {
                val recent = withContext(Dispatchers.IO) {
                    com.nocte.tv.music.MusicRecent.kept(context).firstOrNull { it.id == item.key }
                } ?: return@launch
                // Mi lista's music read first, so the menu says Añadir or Quitar rightly
                com.nocte.tv.music.MusicSaved.load(context)
                val album = com.nocte.tv.music.Collection(recent.id, recent.playlistId, recent.title, recent.subtitle,
                    recent.artwork, recent.kind)
                menus.music(context, album, open = { provider.open(context, item) }, focusBack = back, last)
            }
            InicioRows.GAMES -> menus.show(CardMenu(item.subtitle.orEmpty(), item.title, listOfNotNull(
                MenuItem(Choice.GAME_CONTINUE, context.getString(R.string.games_continue)) { provider.open(context, item) },
                MenuItem(Choice.GAME_RESTART, context.getString(R.string.games_from_start)) { provider.restart(context, item) }
                    .takeIf { provider.restarts }, last), focusBack = back))
        }
    }

    /** What the cards' menus do here: a page over Inicio, the player, a service's app. */
    val actions = remember(onOpen, onPlay) {
        CardActions(open = onOpen, play = onPlay, outside = { mark, name -> openOutside(mark, name) })
    }

    /** Quitar de Inicio: off the dock at once, still installed (Añadir app offers it again). */
    fun removeApp(name: String) {
        AppRowStore.change(context, notify = false) { AppRow.remove(it, name) }
        tiles = tiles.filter { it.packageName != name }
        Out.i("inicio: an app taken off the row")
    }

    fun play(title: Title) {
        if (title.kind != Kind.SERIES) return onPlay(title.id, title.resumeSeconds)
        scope.launch {
            val server = NocteApp.of(context).server() ?: return@launch
            val episode = runCatching { withContext(Dispatchers.IO) { server.episodeToPlay(title.id) } }.getOrNull()
            if (episode != null) onPlay(episode.id, episode.resumeSeconds)
        }
    }

    /**
     * OK on [title], a card of the row [row] or a plate: Seguir viendo plays at once, as Netflix's; every other opens its
     * page, a title of the household's services its app, a tile its grid, a channel the channel, an item of another part of
     * Nocte's what that part does with it.
     */
    fun choose(title: Title, row: String) {
        val mark = title.elsewhere
        when (val special = title.special) {
            is TileMark -> onGrid(special.shelf)
            is LiveMark -> watchChannel(special.channel)
            is ShelfMark -> openItem(special)
            // A service's card goes on in its app where it was left; a video opens in YouTube
            is AppCard -> openInApp(special.packageName, special.intent, "a service's card")
            is VideoMark -> openInApp(special.packageName, special.intent, "a video of YouTube's")
            null -> when {
                mark != null -> openOutside(mark, title.name)
                row == InicioRows.CONTINUE -> play(title)
                else -> onOpen(title)
            }
        }
    }

    /** Mover, or Tamaño ([stretching]): [kind] in the hand, carried or stretched by the arrows until OK or Back (DeskWidgets.kt). */
    fun lift(kind: WidgetKind, stretching: Boolean = false) {
        desk.carrying = Carrying(kind, spots, spots, stretching)
    }

    /** The desktop's widgets as the household has just left them, the focus to come back to [kind]. */
    fun arrange(now: List<WidgetSpot>, kind: WidgetKind?) {
        WidgetStore.keep(context, now, offered)
        now.indexOfFirst { it.kind == kind }.takeIf { it >= 0 }?.let(desk.widgets::moved)
        Out.i("inicio: the widgets arranged, ${now.size} on the desktop")
    }

    /** The dock as the household has just left it: its apps and its places, each in their order. */
    fun arrangeDock(now: List<DockItem>) {
        tiles = reordered(tiles, now.mapNotNull { (it as? DockItem.App)?.app })
        val order = tiles.map { it.packageName }
        AppRowStore.change(context, notify = false) { row -> row.copy(order = reordered(row.order, order)) }
        Sources.setPlaceOrder(context, reordered(Sources.ordered(Sources.placeOrder), now.mapNotNull { (it as? DockItem.Go)?.place }))
        Out.i("inicio: the dock arranged")
    }

    /** OK on one of the music widget's controls: Reproducir with nothing sounding puts on what was listened to last. */
    fun pressSong(key: SongKey) {
        when (key) {
            SongKey.STOP -> MusicHub.stop()
            SongKey.PREVIOUS -> MusicHub.previous()
            SongKey.PLAY -> if (songSounds()) MusicHub.toggle() else widgetData.listening?.let { choose(it, "") }
            SongKey.NEXT -> MusicHub.next()
        }
    }

    /** OK held on [title]: its menu (CardMenu), the focus [back] on it as it closes; another part's item, its part's. */
    fun chooseMenu(title: Title, row: String, back: () -> Unit = { focusBack() }) {
        when (val special = title.special) {
            is ShelfMark -> itemMenu(special, back = back)
            // Mi lista's: Quitar de Mi lista, nothing to put aside; the card goes where it stands and the focus to its
            // neighbour (shownRows, RowFocus) as the menu goes
            else -> menus.title(context, title, when (row) {
                InicioPrefs.CONTINUE -> MenuAt.CONTINUE
                InicioRows.MY_LIST -> MenuAt.MY_LIST
                else -> MenuAt.ROW
            }, actions, focusBack = back)
        }
    }
    SideEffect {
        /** All of another part's row, as its cards' menus left it. */
        fun all(row: String) = { shelfItems[row].orEmpty().map { InicioShelves.title(row, it) }.filter { keeps(row, it, emptyList(), emptySet()) } }
        feed.read = { widgetData }
        feed.now = liveTime
        feed.cards = { data.rows.flatMap { it.titles } }
        feed.coming = data.coming
        feed.games = all(InicioRows.GAMES)
        feed.listening = all(InicioRows.LISTENING)
        feed.spots = spots
        feed.acts = MiniActs(open = { choose(it, "") }, menu = ::chooseMenu, place = { onPlace(it) }, guide = ways.guide, voice = ways.voice, ask = ways.ask,
            song = ::pressSong, playing = nowPlaying,
            remind = { channel, programme ->
                val set = Reminders.toggleProgramme(context, channel, programme)
                menus.say(context.getString(if (set) R.string.live_reminder_set else R.string.live_reminder_off, clockOf(programme.start)), Icons.bell)
            })
    }

    /** OK held on a plate of «Sigue donde estabas»: its card's menu, and out of there, whatever it is of. */
    fun plateMenu(title: Title) = when (val special = title.special) {
        is ShelfMark -> itemMenu(special, resumeOff(context, special.row))
        is LiveMark -> menus.show(CardMenu(context.getString(R.string.place_live), title.name, listOf(
            MenuItem(Choice.PLAY, context.getString(R.string.live_watch)) { watchChannel(special.channel) },
            resumeOff(context, InicioRows.LIVE)), focusBack = { focusBack() }))
        else -> chooseMenu(title, InicioRows.CONTINUE)
    }

    // Down from the dock (and Up or Back from the first row): the desktop's pieces and its landscape give way to the spotlight
    // and the rows, one short move (DeskPass)
    val gone = rememberDeskPass(open)
    val behind = with(DeskPass) { Modifier.fillMaxSize().waits(gone) }
    val under = with(DeskPass) { Modifier.fillMaxSize().rises(gone) }
    val pageGone by remember { derivedStateOf { gone() >= 1f } }
    Box(Modifier
        .fillMaxSize()
        .drawWithContent { if (!covered || inSight) drawContent() }
        // As a page goes, its focused element goes with it and Compose gives the focus to the topmost one before Inicio
        // could put it back: Back from a page came to the hero's button (the TV, 8 December 2026). Entering, the focus
        // goes on to where it was instead
        .focusProperties { onEnter = { if (comingBack >= 0) focusBack(comingBack) } }
        .focusGroup()
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when {
                // Back from the rows brings the desktop; on the desktop it is the activity's (NocteOS stays, the shared Nocte
                // leaves)
                event.key == Key.Back && open -> {
                    closeShelves()
                    true
                }
                else -> false
            }
        }
    ) {
        // The spotlight's picture at the top right, dissolving into the ground (ArtBlended). The atmosphere (Ajustes ›
        // Pantalla y aspecto) over the whole screen, picture and ground alike, under every word and row (the household, 30
        // December 2026): out of sight under a card's menu, drawing less while the spotlight changes title
        if (Tuning.on("hero")) Box(behind) {
            SpotlightWindow { InicioCanvas(subject, liveNow, liveTime, evening) }
            InicioAtmosphere(subject, hidden = menuShown || top)
        }
        // The spotlight's words, the focused card's; a title's with its plot (an episode's its own), as before the redo (the
        // household, 13 December 2026)
        if (Tuning.on("heroinfo")) {
            Box(under) { InicioWords(subject, subjectRank, liveNow, liveTime) }
        }

        // The shelves: the rows under the compact spotlight, the focused one at their top and those above it gone
        // Scrolling "by the user" on: with it off Compose also leaves out the column's beyond-bounds layout, and Down could not
        // reach a row not yet on screen; with the shelves' top at 480 px the row after the next never was, so every other press
        // of a quick walk went nowhere until the glide brought it up (the PC's shots, 13 December 2026). Nothing on the TV
        // scrolls a list by touch, and the column still never scrolls to bring a card into view (NoScroll)
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoScroll) {
            LazyColumn(state = listState, userScrollEnabled = true,
                contentPadding = PaddingValues(top = SHELVES_TOP.dp),
                modifier = under.pastTheFoot(BELOW).then(LaidOut { columnLayout[0] = it })) {
                rows.forEachIndexed { rowIndex, row ->
                    val itemIndex = firstRowItem + rowIndex
                    item(key = row.key) {
                        // A row still waiting to be filled (or held back: held) holds its place and takes no room; one that
                        // was waiting here fades in where it stands as it comes (appear), one filled before it shows is there
                        val late = remember { booleanArrayOf(row.pending) }
                        if (row.pending) return@item
                        Faded(shown = shelfItem <= itemIndex, rowLeaving(listState, row.key)) {
                            HomeShelf(row, rowFocus.getOrPut(row.key) { RowFocus() },
                                at = { if (focusedItem == itemIndex) focusedIndex else null },
                                open = openNow, live = liveNow, now = liveTime, home = home + rowsBack,
                                onFocused = { index, title ->
                                    focusedItem = itemIndex
                                    shelfItem = itemIndex
                                    focusedTitle = title
                                    focusedIndex = index
                                    // A service's title in Top 10 has its place, but the spotlight's rank is the library's alone
                                    focusedRank = if (row.ranked && title.elsewhere == null) index + 1 else null
                                },
                                onClick = { title -> choose(title, row.key) },
                                onLongClick = { title -> chooseMenu(title, row.key) },
                                // Up from the first shelf brings the desktop back; Down onto a row held
                                // back under this one brings it (toHeldBelow)
                                modifier = Modifier
                                    .then(if (late[0]) Modifier.appear() else Modifier)
                                    .heldWaits { behind(rowIndex) }
                                    .onPreviewKeyEvent { event ->
                                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when (event.key) {
                                            Key.DirectionUp -> stepRows(rowIndex, -1)
                                            Key.DirectionDown -> stepRows(rowIndex, 1)
                                            else -> false
                                        }
                                    })
                        }
                    }
                }
                item(key = "end") { Spacer(Modifier.height((1080 + BELOW - RANKED_TOP).dp)) }
            }
        }

        // The desktop, over the page: it has the screen until the rows open, and is not drawn once they have it
        // The household's switch takes the apps off the dock, Todas las apps with them, which Buscar finds; without a Buscar, its cell stays
        val withApps = InicioPrefs.appsRow(context)
        val dock = dockItems(places, if (withApps) tiles else emptyList(), (withApps || !searchOn()) && (Sources.on(Source.SERVICES) || Edition.HOME), InicioPrefs.dockApps(context), searchOn())
        Desktop(plates, spots, widgetData, dock, desk, focusStart, liveNow, liveTime, home, why = when {
                !appsOnly -> null
                alone != Alone.WITHOUT -> alone
                !Sources.on(Source.LIVE) -> Alone.LIVE_OFF.takeIf { plates.isEmpty() }
                liveNow == null && (!lineupAsked || LiveKeeper.preparing) -> Alone.LIVE_COMING
                liveNow?.offered.isNullOrEmpty() -> Alone.LIVE_NONE.takeIf { plates.isEmpty() }
                else -> null
            }, below = rows.any { !it.pending }, ready = deskReady, gone = gone, there = closedNow, seen = !away && !pageGone, calm = menuShown || !top, at = momentAt,
            onFocused = { focusedItem = 0 },
            tools = deskTools(widgetsThere, asks), onTool = { tool ->
                when (tool) {
                    DeskTool.MY_LIST -> onPlace(Place.MY_LIST)
                    DeskTool.ASK -> onAsk?.invoke()
                }
            },
            onPlate = { title -> choose(title, InicioRows.CONTINUE) },
            onPlateMenu = ::plateMenu,
            onWidget = { kind -> ways.show(kind, feed) },
            onKey = { key -> pressSong(key) },
            onWidgetMenu = { spot ->
                menus.widget(context, spot, spots, songKeys(spot, widgetData), offered, focusBack = { focusBack(0) }, onMove = { lift(spot.kind) }, onStretch = { lift(spot.kind, stretching = true) },
                    // Its neighbour takes the focus as the menu goes, else the dock (DeskFocus.restore)
                    onRemove = { WidgetStore.remove(context, spots, spot, offered) }, onKeep = { now, kind -> arrange(now, kind) })
            },
            onWidgets = { now -> arrange(now, null) },
            onDock = { item ->
                when (item) {
                    is DockItem.Go -> if (!onPlace(item.place)) notice = context.getString(R.string.coming_soon, context.getString(item.place.label))
                    is DockItem.App -> AppCatalog.openOut(context, item.app.packageName)
                    DockItem.AllApps -> onAllApps()
                    DockItem.Gap -> Unit
                }
            },
            // Mover carries the cell along the dock itself; Ordenar is Todas las apps', whose «Tus apps en Inicio» the dock follows
            onDockMenu = { item ->
                val lift = { desk.cell = CarryingCell(item, dock) }
                when (item) {
                    is DockItem.App -> menus.app(context, item.app, tiles.indexOf(item.app), tiles.size, onRemove = { removeApp(item.app.packageName) },
                        onMove = { if (CarryingCell.moves(item, dock)) lift() }, onSort = onAllApps, focusBack = { focusBack(0) })
                    is DockItem.Go -> if (CarryingCell.moves(item, dock)) menus.place(context, item.place, onOpen = { onPlace(item.place) }, onMove = lift,
                        focusBack = { focusBack(0) })
                    else -> Unit
                }
            },
            onDockKeep = ::arrangeDock,
            onDown = ::openShelves)

        Notice(notice, onGone = { notice = null }, holdMs = if (notice == arrival) ARRIVAL_HOLD_MS else NOTICE_HOLD_MS)
    }

    // What came from Mi lista's titles from elsewhere (the daily look), told once as Inicio shows; before
    // it, once a start, Google TV turned on again by an update (docs/launcher.md)
    LaunchedEffect(covered) {
        if (covered) return@LaunchedEffect
        // What comes today to the series the household follows is the corner's (notices/Notices.kt), unless Esta noche tells it
        if (!appsOnly && (WidgetKind.TONIGHT !in widgetsThere || widgetData.tonight.none { it is TonightItem.Episode }))
            withContext(Dispatchers.IO) { todays(context, data) }
        val told = withContext(Dispatchers.IO) {
            // With the apps alone only Google TV's return: the others tell titles of Jellyfin's
            if (appsOnly) homeBack(context)
            else homeBack(context) ?: arrivals(context) ?: com.nocte.tv.resumen.ResumenKeeper.notice(context)
        }
            ?: return@LaunchedEffect
        delay(ARRIVAL_AFTER_MS)
        // Plan de maratón's line may be on show: this one after it
        snapshotFlow { notice }.first { it == null }
        arrival = told
        notice = told
    }

    // Plan de maratón's line, the day's share once a day or its end in time, as the rows' listing found it: once Inicio
    // shows, after any other notice on show
    val planLine = Marathons.pending
    LaunchedEffect(planLine, covered) {
        val line = planLine ?: return@LaunchedEffect
        if (covered) return@LaunchedEffect
        delay(ARRIVAL_AFTER_MS)
        snapshotFlow { notice }.first { it == null }
        if (!Marathons.told(context, line)) return@LaunchedEffect
        arrival = line.text
        notice = line.text
    }

    // Home pressed: the desktop, the focus on the dock's first piece wherever it was, every row back at its start
    LaunchedEffect(home) {
        if (home == 0) return@LaunchedEffect
        // Every row comes in again on its first card (HomeReset scrolls them there)
        rowFocus.values.forEach { it.moved(0) }
        desk.atStart()
        focusedItem = 0
        // Under a page just closed: nothing to come back to but this
        if (comingBack >= 0) comingBack = 0
        // Straight to it, before the rows move, so no frame shows the focus elsewhere; again once they have
        runCatching { focusStart.requestFocus() }
        listState.scrollToItem(0)
        awaitFrame()
        awaitFrame()
        runCatching { focusStart.requestFocus() }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { focusStart.requestFocus() }
        delay(2500)
        onReady()
        preload(context, data)
    }
}

/** Where the spotlight's words end over the rows. */
private const val SPOT_COMPACT_BOTTOM = Home.HERO_COMPACT_TOP + Home.HERO_COMPACT_H
/** The open shelves' top, under the compact spotlight (three shelves fit, as Vesper Home's): Inicio's own, no page's. */
private const val SHELVES_TOP = SPOT_COMPACT_BOTTOM + Home.HERO_COMPACT_GAP
/**
 * Top 10's: its places stand under its posters, so it glides a little further up, where the focused one's words are whole
 * at the screen's foot, as far from it as the boards leave Seguir viendo's.
 */
private const val RANKED_TOP = SHELVES_TOP - 28
/** How far past the screen's foot the rows are laid out: the next one's whole head and cards, whatever the focused one's height. */
private const val BELOW = 400
/** The rows the desktop holds: its plates are theirs. */
internal val DESK_ROWS = setOf(InicioRows.CONTINUE, InicioRows.LISTENING, InicioRows.GAMES)
/** Whether [row] stands under the desktop: none that it holds, but Seguir escuchando (the household, 31 December 2026: «me gustaría que estuviera en las filas»). */
internal fun underDesk(row: String): Boolean = row !in DESK_ROWS || row == InicioRows.LISTENING
/** [rows], those under the desktop, without the ones switched off there ([InicioRows.switchOf]). */
private fun rowsUnder(rows: List<MediaRowData>, off: Set<String>) = rows.filter { underDesk(it.key) && InicioRows.switchOf(it.key) !in off }
/** The widgets of another part of Nocte's row, and that row. */
private val WIDGET_ROWS = listOf(WidgetKind.MUSIC to InicioRows.LISTENING, WidgetKind.GAME to InicioRows.GAMES)
/** The posters a widget draws at most (its two cells'). */
private const val LIST_POSTERS = 39
/** The rows' first titles whose logo and backdrop are fetched ahead. */
private const val HEROES_AHEAD = 8
/** How long the desktop's plates wait for what the TV keeps of the music, the games and the channels, at most. */
private const val DESK_WAIT_MS = 1_200L

/**
 * The shelves' glide from row to row: the column from where it is to the focused row's place on the app's follow
 * (Motion.follow, as every list and row), as one scroll; a press during it takes it on from where it had got to, at its
 * speed ([run]'s speed), so a held key's column glides evenly and never waits on the glide before it; more than [LAG]
 * behind (a held key outrunning it), the column jumps to [LAG] behind and glides the rest ([run]'s farPx: the press's own
 * rows and [LAG]). With Menos animaciones it is there at once.
 */
internal object ShelvesGlide {
    /**
     * Board pixels: how far behind its last place the column may be as the next press comes, about a poster row; the
     * rest it jumps, so the focused row stays on screen however fast the key repeats. Ten presses a second glide the whole
     * way, the follow trailing a held key by about a row; the remote's twenty a second jump.
     */
    const val LAG = 480

    /** The column from [from] to [to], setting off at [speed] (px a second: the glide the press took on), kept there. */
    suspend fun run(state: LazyListState, from: Float, to: Float, farPx: Float, instant: Boolean, speed: FloatArray) {
        if (from == to || instant) {
            speed[0] = 0f
            if (from != to) state.scroll { scrollBy(to - from) }
            return
        }
        Glides.during { glide(state, from, to, farPx, speed) }
    }

    private suspend fun glide(state: LazyListState, from: Float, to: Float, farPx: Float, speed: FloatArray) {
        state.scroll {
            var at = from
            if (kotlin.math.abs(to - at) > farPx) {
                val jump = to - at - kotlin.math.sign(to - at) * farPx
                scrollBy(jump)
                at += jump
            }
            animate(at, to, initialVelocity = speed[0], animationSpec = Motion.follow()) { value, velocity ->
                scrollBy(value - at)
                at = value
                speed[0] = velocity
            }
            speed[0] = 0f
        }
    }
}

/** Whether Inicio is in its evening now (or at [at], the shots'): Evening's hours, the sky's sunset where it is known. */
private fun eveningNow(context: Context, at: LocalDateTime?): Boolean {
    if (!Evening.on(context)) return false
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, System.currentTimeMillis() / 1000)
    return Evening.at(at ?: LocalDateTime.now(), sky)
}

/** The spotlight's artwork in the evening's tone, fading over 4 s (its own scope: the fade redraws it alone). */
@Composable
private fun EveningBackdrop(url: String?, standIn: String?, evening: Boolean) {
    val tone by eveningTone(evening)
    HeroBackdrop(url, standIn, Evening.tone(tone))
}

/** Inicio's rows of suggestions: a title marked watched here leaves them at once (Kodyfin's rule: never one watched). */
private val SUGGESTED = setOf("top10", AiRows.CHOSEN_KEY, "because", "saga", InicioRows.RECOMMENDED, InicioRows.UNWATCHED)

/**
 * Inicio's rows as the cards' menus left them since they were listed: Seguir viendo without the cards taken off
 * ([ContinueHidden]) or marked watched here, the suggestions without what was marked watched here ([Marked]), no
 * row but Seguir viendo with a title of the services put aside ([PutAside]), and Seguir jugando without a game deleted
 * from Juegos ([GamesKeeper.deleted]); a row left empty goes. A row still waiting to be filled ([MediaRowData.pending])
 * keeps its place, taking no room. Inicio reads it through derivedStateOf, so a menu's pick changes the rows on show
 * at once, and nothing else moves.
 */
internal fun shownRows(context: Context, rows: List<MediaRowData>): List<MediaRowData> {
    val putAside = PutAside.refs(context)
    val hidden = ContinueHidden.load(context)
    return rows.mapNotNull { row ->
        if (row.pending) return@mapNotNull row
        val kept = row.titles.filter { title -> keeps(row.key, title, hidden, putAside) }
        when {
            kept.isEmpty() -> null
            kept.size == row.titles.size -> row
            else -> row.copy(titles = kept)
        }
    }
}

/** Whether row [row] still shows [title] (see [shownRows]). */
internal fun keeps(row: String, title: Title, hidden: List<ContinueHidden.Mark>, putAside: Set<TmdbRef>,
                   deletedGames: Set<String> = GamesKeeper.deleted): Boolean {
    // Seguir jugando forgets a game deleted from Juegos at once
    if (row == InicioRows.GAMES) return (title.special as? ShelfMark)?.key !in deletedGames
    // Seguir viendo's card of an episode goes with its series marked watched too
    if (row == InicioPrefs.CONTINUE) {
        return ContinueHidden.shows(hidden, title) && Marked.played(title.id) != true &&
            title.seriesId?.let { Marked.played(it) } != true
    }
    // Mi lista as this device last set it: a title taken out leaves at once (Mi lista's own rule)
    if (row == InicioRows.MY_LIST) {
        return title.elsewhere?.let { Marked.saved(it.ref) != false } ?: (Marked.favourite(title.id) != false)
    }
    if (title.elsewhere?.ref in putAside) return false
    val suggested = row in SUGGESTED || row.startsWith(AiRows.THEMED_KEY)
    return !suggested || Marked.played(title.id) != true
}

/** Inicio's own rows far from the focus fill once it has shown this long: its own rows and pictures go first. */
private const val FILL_AFTER_MS = 4_000L
private const val FILL_POLL_MS = 200L
/** Between two of them, so that a key in the meantime is heard first. */
private const val FILL_STEP_MS = 250L

/**
 * Which of Inicio's own rows fills next ([InicioContent]'s filling): by their rows' places among the rows on show
 * ([anchors]: -1 for one not among them) and the focused row's ([focusRow]: below 0 at the top or on the dock), the one
 * whose row is nearest ahead of the focus; one within [NEAR_ROWS] at once, the others once Inicio has shown a while
 * ([settled]), keys or not; never one above the focus, which, growing, would push the focused row down: it fills as the
 * focus goes back above it or the shelves close. Null: none now. None waits behind another: until 13 December 2026 they
 * filled in their order, each waiting for its turn, and a row the focus had passed held back every row after it until the
 * focus came back above it (the TV, 13 December: the libraries' rows and the others of Inicio's own never came).
 */
internal object FillTurn {
    const val NEAR_ROWS = 2

    fun next(anchors: List<Int>, focusRow: Int, settled: Boolean): Int? = anchors.indices
        .filter { index ->
            val at = anchors[index]
            val ahead = at < 0 || at > focusRow
            val near = at >= 0 && at - focusRow <= NEAR_ROWS
            ahead && (near || settled)
        }
        .minByOrNull { index -> anchors[index].let { if (it < 0) Int.MAX_VALUE else it } }
}

/** What the shots fill a library's tile and row with: an invented household's (docs/pc-shots.md); never set on the TV. */
internal object LibraryFill {
    @Volatile
    var standIn: ((Library) -> LibraryShelf?)? = null
}
/** How often a row of Inicio came to rest off its place: the PC's walks count it (shots/FocusWalk.kt). */
internal object RowsAstray {
    var count = 0
    var last = ""
}
/** After a move, when the focused row is looked at: at rest, and again a while later. */
private val RESTS_AFTER_MS = listOf(700L, 2_000L)
/** A focused card's own swell moves its box this much. */
private const val REST_NEAR = 16
/** Inicio según la hora reads the moment again every minute while the focus is at the top. */
private const val MOMENT_EVERY_MS = 60_000L

/**
 * What Ahora en directo draws, as En directo keeps it (read as the row fills, never as Inicio loads; without Jellyfin, as
 * Inicio opens, for its hero): the channels offered, the guide and the TV's apps. Its cards are the channels watched last
 * among them, then the household's favourites in Directo's order, then Nocte's own channels made of the library
 * ([liveRowChannels]); with [first] (Inicio without Jellyfin), where the household has none of its own yet, the lineup's
 * first on now (LiveHero.firstChannels).
 */
internal class LiveNow(val offered: List<Channel>, val guide: Guide, val apps: LiveApps, val first: Boolean = false) {
    private val byKey = offered.associateBy { it.key }
    private val numbers = offered.withIndex().associate { it.value.key to it.index + 1 }

    fun channel(key: String): Channel? = byKey[key]

    /** [key]'s number where the channels offered are the household's dial (Inicio's: Dial numbers them by place, from 1). */
    fun number(key: String): Int? = numbers[key]

    /** The channel left last that can still be put on, for «Sigue donde estabas»; none for a household that watched none lately. */
    fun lastWatched(): Channel? = LiveWatched.current.recent(LiveWatched.nowSeconds()).firstNotNullOfOrNull { key ->
        byKey[key]?.takeIf { it.origin != Origin.LIBRARY || guide[it.key].isNotEmpty() }
    }
}

/** A library's tile and row to fill, one request for both, and the row whose nearness to the focus fills them: its own, else Bibliotecas'. */
internal data class RowFill(val library: Library, val anchor: String)

/** Inicio's libraries to fill, in the household's order: those of [have] (filled before a reload) left out. */
internal fun fills(data: InicioData, have: Set<UUID>): List<RowFill> {
    val keys = data.rows.map { it.key }
    return data.libraries.filter { it.id !in have }.map { library ->
        val own = Libraries.rowKey(library.id)
        RowFill(library, if (own in keys) own else Libraries.TILES_KEY)
    }.sortedBy { fill -> keys.indexOf(fill.anchor).let { if (it < 0) Int.MAX_VALUE else it } }
}

/**
 * A row of Inicio with what Inicio filled itself: Bibliotecas' tiles with their library's count, picture and newest
 * ([shelves]); a library's row with its newest; Ahora en directo with the channels watched last (LiveWatched, a state:
 * the row follows as the player notes one), the household's favourite channels and Nocte's own library channels
 * ([live], [liveRowChannels]); Seguir
 * escuchando and jugando with their part's items ([items]). A row still empty stays waiting, taking no room.
 */
internal fun filledRow(row: MediaRowData, shelves: Map<UUID, LibraryShelf>, live: LiveNow?,
                       items: Map<String, List<ShelfItem>>, services: List<Title> = emptyList(),
                       videos: List<Title> = emptyList()): MediaRowData {
    if (row.key == Libraries.TILES_KEY) {
        return row.copy(titles = row.titles.map { tile -> shelves[tile.id]?.let { tileOf(tile, it) } ?: tile })
    }
    // Seguir viendo with the household's services' cards among Jellyfin's, by the last activity (Kodyfin's rule 10)
    if (row.key == InicioRows.CONTINUE) return if (services.isEmpty()) row else row.copy(titles = ContinueOrder.merge(row.titles, services))
    if (!row.pending) return row
    val titles = when {
        row.key.startsWith("${Libraries.ROWS_KEY}:") ->
            runCatching { UUID.fromString(row.key.substringAfter(':')) }.getOrNull()?.let { shelves[it]?.titles }
        row.key == InicioRows.LIVE -> live?.let { now ->
            liveRowChannels(now.offered, LiveFavourites.current, now.guide, LiveWatched.current.recent(LiveWatched.nowSeconds()))
                .ifEmpty { if (now.first) LiveHero.firstChannels(now.offered, now.guide, LiveWatched.nowSeconds()) else emptyList() }
                .map(::channelTitle)
        }
        row.key == InicioRows.YOUTUBE -> videos
        else -> items[row.key]?.map { InicioShelves.title(row.key, it) }
    }
    return if (titles.isNullOrEmpty()) row else row.copy(titles = titles, pending = false)
}

/** A library's tile as its request told it: its newest backdrop, its count of films or series and its newest names. */
private fun tileOf(tile: Title, shelf: LibraryShelf): Title {
    val mark = tile.special as? TileMark ?: return tile
    val series = (mark.shelf as? Shelf.Library)?.series == true
    return tile.copy(art = shelf.art, backdrop = shelf.backdrop, special = mark.copy(
        films = if (series) null else shelf.count, series = if (series) shelf.count else null, latest = shelf.latest))
}

/**
 * Ahora en directo's channels: those the household watched last, the newest first ([watched]: LiveWatched's keys), then
 * its favourites not among them in Directo's order, then Nocte's own channels made of the library (Tu biblioteca) not
 * among either; a library channel watched only while it has its days in the guide, as nothing else of it can be put on.
 */
internal fun liveRowChannels(offered: List<Channel>, favourites: Favourites, guide: Guide,
                             watched: List<String> = emptyList()): List<Channel> {
    val byKey = offered.associateBy { it.key }
    val recent = watched.distinct().mapNotNull { byKey[it] }
        .filter { it.origin != Origin.LIBRARY || guide[it.key].isNotEmpty() }
    val first = recent.mapTo(HashSet()) { it.key }
    return recent + favourites.of(offered).filter { it.key !in first } +
        offered.filter { it.origin == Origin.LIBRARY && it.key !in favourites && it.key !in first && guide[it.key].isNotEmpty() }
}

/** A channel as a card of Ahora en directo: what is on is read as it is drawn. */
internal fun channelTitle(channel: Channel): Title = Title(id = UUID.nameUUIDFromBytes("live:${channel.key}".toByteArray()),
    kind = Kind.OTHER, name = channel.name, special = LiveMark(channel.key, channel.name))

/** The household's anime and children's libraries (their names say so), whose rows rise on weekend mornings. */
internal fun familyLibraries(libraries: List<Library>): Set<String> {
    val anime = Shelves.LIBRARY_WORDS.getValue(Shelf.ANIME)
    return libraries.filter { library -> AiRows.kids(library.name) || Plain.of(library.name).split(' ').any { it in anime } }
        .map { it.id.toString() }.toSet()
}

/**
 * A row's item holding a card and its caption: drawn over its neighbours while its card has the focus,
 * so the lifted card's shadow lies over them, as the card's own zIndex reaches only its caption.
 */
@Composable
internal fun Modifier.liftedItem(): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this.zIndex(if (focused) 1f else 0f).onFocusChanged { focused = it.hasFocus }
}

/**
 * A row's item fades as it slides out past the gutter, gone where it rests before the focused card. The
 * row starts at the screen's edge, so that the lifted card's zoom and shadow may spill left of the gutter,
 * and the card before it showed its last 16 to 28 px between the rail and the focused one (the TV,
 * 8 December 2026; Kodyfin's lists cut it at their own edge). Read from the row's layout as it places its
 * items: right from a row's first frame, on every frame of a glide, and only for what leaves, as at a row's
 * end, where the focus walks on with no scroll, the cards before it keep their places and stay whole.
 */
internal fun Modifier.leavingFade(state: LazyListState, index: Int, gap: Dp): Modifier = graphicsLayer {
    val item = state.layoutInfo.visibleItemsInfo.fastFirstOrNull { it.index == index } ?: return@graphicsLayer
    // The item's right edge from the gutter, its gap added: 0 where it rests before the focused card
    alpha = ((item.offset + item.size + gap.toPx()) / LEAVING_FADE.dp.toPx()).coerceIn(0f, 1f)
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

/** How far before its rest a leaving card starts to fade ([leavingFade]). */
private const val LEAVING_FADE = 64

/**
 * Every card's pictures into Coil's memory cache once Inicio shows, one at a time, the rows' first cards
 * first: a row's first walk otherwise waited for each picture as its card came, and a held key along a
 * row dropped frames twice as often as on a walk with the pictures loaded (the TV, 8 December 2026).
 * The requests are the cards' own (address, size and scale), so a card finds its picture by its key; the
 * picks' backdrops go to the disk cache only (8 MB each decoded).
 */
private suspend fun preload(context: android.content.Context, data: InicioData) {
    val loader = SingletonImageLoader.get(context)
    fun card(url: String, w: Int, h: Int) = ImageRequest.Builder(context).data(url).scale(Scale.FILL).size(w, h).build()
    // The shelves' pictures as their cards ask for them (InicioShelf: ShelfPicture)
    val rows = data.rows.map { row ->
        val kind = shelfKind(row)
        row.titles.mapNotNull { title ->
            when (kind) {
                ShelfKind.CONTINUE -> title.art?.let { card(it, Server.LANDSCAPE_W, Server.LANDSCAPE_H) }
                ShelfKind.TILES -> title.art?.let { card(it, Server.TILE_W, Server.TILE_H) }
                ShelfKind.COVERS -> title.art?.let { card(it, CardShape.COVER.w, CardShape.COVER.h) }
                ShelfKind.POSTERS -> title.art?.let { card(it, Server.POSTER_W, Server.POSTER_H) }
                ShelfKind.TITLES -> shelfArt(row, title)?.let { card(it, Server.LANDSCAPE_W, Server.LANDSCAPE_H) }
            }
        }
    }
    // What the spotlight tells first of each row: where Down lands
    val under = rowsUnder(data.rows, InicioPrefs.hidden(context))
    val heroes = under.mapNotNull { it.titles.firstOrNull() }.distinctBy { it.id }.take(HEROES_AHEAD).flatMap { pick ->
        listOfNotNull(
            pick.logo?.let { spotLogoRequest(context, it) },
            pick.backdrop?.let {
                ImageRequest.Builder(context).data(it).size(1920, 1080).memoryCachePolicy(CachePolicy.DISABLED).build()
            },
        )
    }
    val longest = rows.maxOfOrNull { it.size } ?: 0
    val order = (0 until longest).flatMap { index -> rows.mapNotNull { it.getOrNull(index) } }
    // The first row's first card's backdrop whole, into memory as the hero asks for it ([heroRequest]): Down from the dock
    // tells it as the shelves rise, and from the disk (BackdropsAhead's) it came a few frames into the move, its fade after it
    val first = under.firstOrNull { it.titles.isNotEmpty() }?.titles?.first()?.backdrop?.let { heroRequest(context, it) }
    val started = SystemClock.uptimeMillis()
    val all = listOfNotNull(first) + heroes.take(4) + order + heroes.drop(4)
    for (request in all) {
        loader.execute(request)
        delay(20)
    }
    Out.i("inicio: ${all.size} pictures preloaded in ${SystemClock.uptimeMillis() - started} ms")
    // Each row's first card's backdrop, where a walk down the rows lands, into the disk cache (BackdropsAhead)
    BackdropsAhead.ask(context, data.rows.mapNotNull { row -> row.titles.firstOrNull()?.backdrop })
}

/** The column scrolls only where Inicio moves it ([InicioContent]), never to bring a card into view itself. */
@OptIn(ExperimentalFoundationApi::class)
internal object NoScroll : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/**
 * How much of the row [key] is left as it glides up past the shelves' top, read from the list's layout as it places it: gone
 * in its first [ROW_LEAVES] board pixels, before it lies over the spotlight's words; whole where any row rests.
 */
private fun rowLeaving(state: LazyListState, key: Any): GraphicsLayerScope.() -> Float = {
    val top = state.layoutInfo.visibleItemsInfo.fastFirstOrNull { it.key == key }?.offset ?: 0
    (1f + (top + ROW_RESTS.dp.toPx()) / ROW_LEAVES.dp.toPx()).coerceIn(0f, 1f)
}

/** A ranked row rests this far over the others' place, and a little more. */
private const val ROW_RESTS = SHELVES_TOP - RANKED_TOP + 8
private const val ROW_LEAVES = 130

/** A row that fades away as the focus goes below it (the rows above the focused one), and back: a fade, Motion's; [left] of it as it glides. */
@Composable
internal fun Faded(shown: Boolean, left: GraphicsLayerScope.() -> Float = { 1f }, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, Motion.fade(), label = "row")
    Box(Modifier.graphicsLayer {
        this.alpha = minOf(alpha, left())
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }) { content() }
}

// ----- the spotlight's words ---------------------------------------------------------------------------

/** "5.214 películas", "1.204 películas · 310 series": a tile's titles, one per title; null while unknown. */
@Composable
internal fun tileCount(mark: TileMark): String? {
    fun number(n: Int) = String.format(java.util.Locale.getDefault(), "%,d", n)
    val films = mark.films?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tile_films, it, number(it)) }
    val series = mark.series?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tile_series, it, number(it)) }
    return if (films != null && series != null) stringResource(R.string.tile_both, films, series) else films ?: series
}

/** "Lo último: A, B y C.": as many of a tile's newest names as fit on one line [width] wide in [style], one at least. */
@Composable
internal fun latestLine(names: List<String>, width: Int, style: TextStyle): String? {
    if (names.isEmpty()) return null
    val measurer = rememberTextMeasurer()
    val pattern = stringResource(R.string.tile_latest)
    val and = stringResource(R.string.and_list)
    val widthPx = with(LocalDensity.current) { width.dp.toPx() }
    return remember(names, style, widthPx) {
        fun join(some: List<String>) = if (some.size == 1) some[0] else and.format(some.dropLast(1).joinToString(", "), some.last())
        (names.size downTo 1).map { n -> pattern.format(join(names.take(n))) }
            .firstOrNull { measurer.measure(it, style).size.width <= widthPx } ?: pattern.format(names.first())
    }
}

/**
 * A title's logo on a page's ground: as it is in the dark modes; in Claro, where most logos are white,
 * its shape in the text's near black at .9 (docs/redesign: .claro .hlogo, brightness 0 and opacity .9).
 */

@Composable
internal fun pluralSeasons(count: Int): String =
    LocalContext.current.resources.getQuantityString(R.plurals.seasons, count, count)

// ----- rows -------------------------------------------------------------------------------------------

/**
 * Home pressed ([home], MainActivity's count of them; on Inicio's shelves also the times they closed): a row of Inicio back
 * to its first card, once a press, as Netflix's rows start at their first title; a row composed again later (scrolled out
 * of Inicio and back) stays where it was left since. Until 9 December 2026 only the apps went back, and Seguir viendo
 * began at its second title after Home (the TV).
 */
@Composable
internal fun HomeReset(home: Int, rowState: LazyListState) {
    var homed by rememberSaveable { mutableIntStateOf(home) }
    LaunchedEffect(home) {
        if (home == homed) return@LaunchedEffect
        homed = home
        rowState.scrollToItem(0)
    }
}

/** The months ahead a day is said without its year. */
private const val SAID_WITHOUT_YEAR = 9L

/**
 * What comes of a followed series as its hero says it, over its logo (docs/redesign: InicioProximamente):
 * "Nueva temporada · llega el 16 de enero", "Nuevo episodio · llega mañana", "Estreno · aún sin fecha". With [numbers],
 * the episode's after it, quieter ("· T2 · E7", a season's opener "· T3"): the series page's and Mi lista's, in the
 * plot's first line (Kodyfin's). [service]: a card of the household's services, its logo before the line, as where it is
 * (a film's release: "Estreno · llega el 16 de enero").
 */
@Composable
internal fun ComingLine(coming: Coming, reminded: Boolean, modifier: Modifier = Modifier, numbers: Boolean = false,
                        service: ElsewhereMark? = null) {
    val look = LocalLook.current
    val said = comingLine(coming) + if (reminded) " · " + stringResource(R.string.reminder_episode_line) else ""
    val which = when {
        !numbers || coming.season <= 0 -> null
        coming.opensSeason -> stringResource(R.string.upcoming_chip_season, coming.season)
        else -> stringResource(R.string.season_episode, coming.season, coming.episode)
    }
    Row(modifier.height((if (service != null) COMING_MARKED_H else COMING_H).dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (service != null) Space.S16.dp else Space.S12.dp)) {
        // A service's logo (ServiceLine's); else Avísame asked for in its menu (live/Reminders.kt): the bell, and that
        // Nocte will say it
        if (service != null) ServiceMark(service.logo, service.serviceName)
        else com.nocte.tv.ui.look.Icon(if (reminded) Icons.bell else Icons.calendar, look.text, size = 22.dp)
        Text(buildAnnotatedString {
            append(said)
            which?.let { withStyle(SpanStyle(color = look.quiet, fontWeight = Type.note.fontWeight)) { append(" · $it") } }
        }, style = Type.notice, maxLines = 1)
    }
}

@Composable
internal fun comingLine(coming: Coming): String {
    val kind = stringResource(when {
        // A film's release, or a series' first episode
        coming.season <= 0 || (coming.season == 1 && coming.opensSeason) -> R.string.upcoming_premiere
        coming.opensSeason -> R.string.upcoming_season
        else -> R.string.upcoming_episode
    })
    return comingDayWords(coming.day)?.let { stringResource(R.string.upcoming_line, kind, it) } ?: stringResource(R.string.upcoming_line_undated, kind)
}

/** A day to come within a sentence: «hoy», «el viernes 8», «el 16 de enero», «en 2027»; null for none known. */
@Composable
internal fun comingDayWords(day: Long?): String? {
    val months = stringArrayResource(R.array.months)
    val weekdays = stringArrayResource(R.array.weekdays)
    return when (val spoken = Upcoming.spoken(day, LocalDate.now().toEpochDay())) {
        ComingDay.Today -> stringResource(R.string.upcoming_today)
        ComingDay.Tomorrow -> stringResource(R.string.upcoming_tomorrow)
        is ComingDay.Weekday -> stringResource(R.string.upcoming_weekday, weekdays[spoken.date.dayOfWeek.value - 1], spoken.date.dayOfMonth)
        // The year only where the day alone could be mistaken: «el 25 de febrero» said in December is the next one
        is ComingDay.Date -> if (spoken.withYear && spoken.date.isAfter(LocalDate.now().plusMonths(SAID_WITHOUT_YEAR))) {
            stringResource(R.string.upcoming_date_year, spoken.date.dayOfMonth, months[spoken.date.monthValue - 1], spoken.date.year)
        } else stringResource(R.string.upcoming_date, spoken.date.dayOfMonth, months[spoken.date.monthValue - 1])
        is ComingDay.Year -> stringResource(R.string.upcoming_year, spoken.year)
        ComingDay.Unknown -> null
    }
}

/**
 * A card's picture, at the size it is drawn. One that fails is asked for again, twice, 2 and then 4 s later: a
 * failed request is never retried by itself, so a card left blank by a fresh start's burst of requests (Jellyfin
 * resizing many pictures the first time) stayed blank until it left the screen and came back (the TV, 8 December
 * 2026). The request is the same each time, and so its cache keys. A title's card gives its [cover]: drawn where it has
 * no picture, or its last try failed too, so the card still says what it is (MadeCoverArt).
 */
@Composable
internal fun Picture(url: String?, width: Int, height: Int, modifier: Modifier, cover: MadeCover? = null) {
    if (!Tuning.on("pictures")) return
    if (url == null) {
        cover?.let { MadeCoverArt(it, modifier) }
        return
    }
    val context = LocalPlatformContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(url).size(width, height).scale(Scale.FILL).build() }
    var tries by remember(url) { mutableIntStateOf(0) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url, failed) {
        if (!failed || tries >= PICTURE_RETRIES) return@LaunchedEffect
        delay(PICTURE_RETRY_MS * (tries + 1))
        failed = false
        tries++
    }
    if (failed && tries >= PICTURE_RETRIES && cover != null) {
        MadeCoverArt(cover, modifier)
        return
    }
    // A new try is a new image node, which asks again for what the old one could not get
    key(tries) {
        AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier,
            onError = { failed = true })
    }
}

private const val PICTURE_RETRIES = 2

/** A title's own cover, for a card with no picture: its name, its kind and year, or an episode's season and number. */
@Composable
internal fun coverOf(title: Title): MadeCover =
    coverOf(title.name, title.kind, title.year, title.id.toString(), title.season, title.episode)

/** A landscape card's or a square cover's own: the tone alone, as the card writes the name itself. */
@Composable
internal fun plainCoverOf(title: Title): MadeCover = remember(title.id) { MadeCover(null, null, title.id.toString()) }

/** The same for a title known by its parts (TMDb's, on the household's services): [seed] picks its tone. */
@Composable
internal fun coverOf(name: String, kind: Kind, year: Int?, seed: String, season: Int? = null, episode: Int? = null): MadeCover {
    val word = when (kind) {
        Kind.MOVIE -> stringResource(R.string.genre_film)
        Kind.SERIES -> stringResource(R.string.genre_series)
        Kind.EPISODE -> if (season != null && episode != null) stringResource(R.string.season_episode, season, episode) else null
        Kind.OTHER -> null
    }
    val line = listOfNotNull(word, year?.takeIf { kind != Kind.EPISODE }?.toString()).joinToString(" · ").ifEmpty { null }
    return remember(name, line, seed) { MadeCover(name, line, seed) }
}
private const val PICTURE_RETRY_MS = 2000L

// ----- the clock and notices --------------------------------------------------------------------------

/** The sky's glyph by day or night ([now], seconds since 1970): the clock's capsule's and Galería's. */
internal fun skyIcon(sky: Sky, now: Long): ImageVector = when (Weather.kindOf(sky.code)) {
    SkyKind.CLEAR -> if (sky.day(now)) Icons.sun else Icons.moon
    SkyKind.PARTLY_CLOUDY -> if (sky.day(now)) Icons.cloudSun else Icons.cloudMoon
    SkyKind.CLOUDY -> Icons.cloud
    SkyKind.FOG -> Icons.fog
    SkyKind.DRIZZLE -> Icons.drizzle
    SkyKind.RAIN -> Icons.rain
    SkyKind.HEAVY_RAIN -> Icons.heavyRain
    SkyKind.SNOW -> Icons.snow
    SkyKind.THUNDERSTORM -> Icons.storm
}

internal const val NOTICE_HOLD_MS = 2600L
/** An arrival names a title: time to read it. */
private const val ARRIVAL_HOLD_MS = 6000L

/** Próximamente's line under a card: as tall as a service's logo where it shows one, else as its icon. */
private const val COMING_MARKED_H = 34
private const val COMING_H = 30

/** After Inicio's first frames and its rows. */
private const val ARRIVAL_AFTER_MS = 1200L

/** Whether this start has looked at Google TV's packages yet. */
private val homeChecked = AtomicBoolean(false)

/**
 * Once a start, as Nocte is Android's home: Google TV's launcher or its setup turned on again (an update
 * may), told with the computer's command that puts it right (HomeCheck). Null when all is well.
 */
private fun homeBack(context: android.content.Context): String? {
    // The shared Nocte is never the TV's home (Edition.HOME): Google TV's launcher is its TV's own
    if (!Edition.HOME || !homeChecked.compareAndSet(false, true)) return null
    val problem = HomeCheck.check(context) ?: return null
    Out.i("home: ${problem.name.lowercase()}")
    return context.getString(if (problem == HomeCheck.Problem.SETUP_BACK) R.string.home_setup_back else R.string.home_launcher_back)
}

/**
 * What came to Nocte or the household's services from Mi lista's titles from elsewhere, said once:
 * "«Título» ya está en Netflix", or with others "«Título» y 2 más de tu lista ya se pueden ver". Null
 * with no news.
 */
private fun arrivals(context: android.content.Context): String? {
    val saved = SavedTitles.all(context)
    val where = Elsewhere.read(context)
    val news = saved.filter { where[it.ref]?.news == true }
    if (news.isEmpty()) return null
    Elsewhere.told(context, news.map { it.ref }.toSet(), saved.map { it.ref }.toSet())
    val first = news.first()
    val place = where.getValue(first.ref).where
    Out.i("inicio: ${news.size} of Mi lista's titles from elsewhere arrived")
    return when {
        news.size > 1 -> context.resources.getQuantityString(R.plurals.arrived_many, news.size - 1, first.name, news.size - 1)
        place == Elsewhere.LIBRARY -> context.getString(R.string.arrived_nocte, first.name)
        else -> context.getString(R.string.arrived_service, first.name, Services.of(place)?.name ?: place)
    }
}

/** What of Próximamente comes today, once a day each: the status corner's notices tell it, three at most (notices/Notices.kt). */
private fun todays(context: android.content.Context, data: InicioData) {
    val today = LocalDate.now()
    val due = data.rows.firstOrNull { it.key == UPCOMING }?.titles.orEmpty().filter { it.coming?.day == today.toEpochDay() }
    if (due.isEmpty()) return
    val untold = DailyKeeper.untold(context, due.map { it.id }).toSet()
    val named = due.filter { it.id in untold }.take(com.nocte.tv.notices.NoticeRules.FRESH_MOST)
    if (named.isEmpty()) return
    val now = System.currentTimeMillis() / 1000
    val midnight = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
    named.forEach { title ->
        val coming = title.coming ?: return@forEach
        com.nocte.tv.notices.Notices.offer(context,
            com.nocte.tv.notices.NoticeRules.today(title.id.toString(), title.name, coming.season, coming.opensSeason, now, midnight))
    }
    DailyKeeper.told(context, named.map { it.id })
    Out.i("inicio: ${named.size} followed series come today")
}

/** A line that goes by itself after a moment (what came to Mi lista, a plan's share): the kit's note at the foot ([FootNote]). */
@Composable
internal fun BoxScope.Notice(text: String?, onGone: () -> Unit, holdMs: Long = NOTICE_HOLD_MS) {
    var shown by remember { mutableStateOf<String?>(null) }
    val alpha by animateFloatAsState(if (text != null) 1f else 0f, Motion.fade(), label = "notice")
    LaunchedEffect(text) {
        if (text != null) {
            shown = text
            delay(holdMs)
            onGone()
        }
    }
    val line = shown ?: return
    FootNote(line, Modifier.align(Alignment.BottomCenter).padding(bottom = PageGrid.BOTTOM.dp).graphicsLayer {
        this.alpha = alpha
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }, icon = Icons.bell)
}

// ----- fades ------------------------------------------------------------------------------------------

/**
 * One thing over another: the next fades in over 220 ms while the last fades out over 160, each with
 * its alpha applied to its own draw (ModulateAlpha): AnimatedContent's fades put each in a layer that
 * renders offscreen at an alpha under 1.
 */
@Composable
internal fun <T> FadeSwap(target: T?, content: @Composable (T) -> Unit) {
    var shown by remember { mutableStateOf(target) }
    var leaving by remember { mutableStateOf<T?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == shown) return@LaunchedEffect
        leaving = shown
        shown = target
        fade.snapTo(0f)
        fade.animateTo(1f, Motion.fade())
        leaving = null
    }
    leaving?.let {
        Box(Modifier.graphicsLayer {
            // The old words gone by three quarters of the fade, never two lines of words over each other for long
            alpha = (1f - fade.value * 4f / 3f).coerceAtLeast(0f)
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }) { content(it) }
    }
    shown?.let {
        Box(Modifier.graphicsLayer {
            alpha = fade.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }) { content(it) }
    }
}

/**
 * The hero's picture: loaded whole first, then faded in over the last one, which stays opaque under it
 * until the fade ends (never an empty layer fading in). Each picture is drawn with its alpha applied to
 * its own draw (ModulateAlpha): Compose's Crossfade puts each child in a layer that, at an alpha under
 * 1, renders offscreen, a full-screen buffer for each picture while the fade runs. Walking Inicio with
 * rests long enough for the hero to change (a key every 600 ms, 80 s), the Crossfade missed 93 frames'
 * deadlines (2.3 %) and drew 490 over 50 ms; this fade, with the text's alike, 50 (1.2 %, as a walk with
 * no rests) and 153, in 130 MB where it took 164 (the TV, 8 December 2026).
 *
 * A title with no backdrop of its own, or one that cannot be had, shows [standIn] (its card's picture) blurred and
 * dimmed, baked once ([Baked.wash]); with neither, the last picture fades away over the page's ground. Never the last
 * title's picture: until 9 December 2026 a title without one kept it (No salgas under a Christmas film, the TV).
 * [tone]: Inicio's evening (Evening.tone), over both pictures. [fadeMs]: the next picture's fade (Galería's
 * Art-Frame takes 2.5 s). [start]: the picture on the screen as it starts (a page's: what lay under it), shown whole at
 * once, the first picture fading in over it rather than over the bare ground. [lying] false: a stand-in is whole over its
 * wash whatever its shape (a game's screen).
 */
@Composable
fun HeroBackdrop(url: String?, standIn: String? = null, tone: ColorFilter? = null, fadeMs: Int = Motion.ART_MS,
                 start: ImageBitmap? = null, lying: Boolean = true) {
    val context = LocalPlatformContext.current
    var under by remember { mutableStateOf<HeroLayer?>(null) }
    var over by remember { mutableStateOf(start?.let { HeroLayer(it, wash = false) }) }
    val fade = remember { Animatable(1f) }
    val frost = LocalFrost.current
    LaunchedEffect(url, standIn) {
        val loading = async { heroPicture(context, url, standIn, lying) }
        // The glass's frost, from a small copy of the same picture in Coil's cache
        val frosting = async { if (frost != null && url != null) Frost.of(context, url) else null }
        // A fade the last change left halfway ends while the next picture loads, never cut, the glass's with it
        if (fade.value < 1f) {
            fade.animateTo(1f, tween(((1f - fade.value) * fadeMs).toInt()))
            under = null
        }
        frost?.settle()
        val next = loading.await()
        // Nothing to tell and nothing on show: the page's ground stays
        if (next == null && over == null) return@LaunchedEffect
        // The frost follows the picture: a wash's from its own few soft pixels
        val nextFrost = if (next?.wash == true) Frost.of(next.picture) else frosting.await()
        // The glass takes the new colour as the picture comes, frame for frame: both ride this one fade
        fade.snapTo(0f)
        frost?.follow(nextFrost, next?.takeIf { !it.wash }?.picture, url) { fade.value }
        under = over
        over = next
        fade.animateTo(1f, tween(fadeMs))
        under = null
        frost?.settle()
    }
    // Gone halfway through a fade (another page, the screensaver), it leaves the glass whole on the frost it was showing
    DisposableEffect(frost) { onDispose { frost?.settle() } }
    /**
     * How much of [layer] shows now, by what it is now: the next picture fades in, the last stays whole under it, or under
     * a wash (which lets it through) or nothing fades away itself; one on its way out, nothing. Read where each picture is
     * drawn, so a picture's layer drawn again before the page is composed again (its node still holding the last picture
     * as the next comes) gives that picture the last one's alpha, never the next one's: the PC's shots caught a frame of
     * neither, the hero's ground alone, as a title without a backdrop followed one with (9 December 2026).
     */
    fun alphaOf(layer: HeroLayer): Float = when {
        layer === over -> layer.alpha * fade.value
        layer === under -> layer.alpha * if (over?.wash != false) 1f - fade.value else 1f
        else -> 0f
    }
    Box(Modifier.fillMaxSize()) {
        under?.let { layer ->
            HeroPicture(layer, tone) { alphaOf(layer) }
        }
        over?.let { layer ->
            HeroPicture(layer, tone) { alphaOf(layer) }
        }
        // Its card's own picture, whole over its wash
        over?.whole?.let { card ->
            ArtPiece(card, card.width.toFloat() / card.height) {
                Image(card, contentDescription = null, contentScale = ContentScale.Fit, colorFilter = tone, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * Inicio's canvas for [subject] ([HeroBackdrop], a channel's [LiveBackdrop]): composed again as the subject changes, without
 * the page.
 */
@Composable
private fun InicioCanvas(subject: State<Title?>, liveNow: LiveNow?, liveTime: Long, evening: Boolean) {
    Box(Modifier.fillMaxSize()) {
        val shown = subject.value
        // A channel (Ahora en directo's cards): what is on, else its own plate, large,
        // as Directo's head (LiveWindow)
        val channel = (shown?.special as? LiveMark)?.let { liveNow?.channel(it.channel) }
        if (channel != null) {
            LiveWindow(channel, Schedule.now(liveNow?.guide?.get(channel.key).orEmpty(), liveTime), liveNow?.apps)
        } else {
            // Seguir escuchando's covers whole, as Mi lista's; anything else its picture
            val cover = shown?.takeIf { (it.special as? ShelfMark)?.row == InicioRows.LISTENING && it.backdrop == it.art }
            // A genre its own picture, the tile's ([GenreArt]), never a still of one of its titles
            val genre = genreOf(shown)
            // A game's screen whole, as Juegos' head shows it
            val game = shown?.takeIf { (it.special as? ShelfMark)?.row == InicioRows.GAMES }
            val own = cover == null && genre == null && game == null
            EveningBackdrop(shown?.backdrop.takeIf { own }, shown?.art.takeIf { own }, evening)
            FadeSwap(cover) { Ambient(it.art, Modifier.fillMaxSize()) }
            if (cover != null) CoverPiece(cover.art, cover.name)
            FadeSwap(genre) { GenreArt(it, Modifier.fillMaxSize()) }
            if (game != null) HeroBackdrop(null, standIn = game.art, lying = false)
        }
    }
}

/** The atmosphere over Inicio's canvas, drawing less as [subject] changes title (AtmosphereLayer's stir). */
@Composable
private fun InicioAtmosphere(subject: State<Title?>, hidden: Boolean) {
    com.nocte.tv.ui.look.AtmosphereLayer(hidden = hidden, stir = subject.value?.id)
}

/**
 * The spotlight's words for [subject], the focused card's, over the rows.
 */
@Composable
private fun InicioWords(subject: State<Title?>, rank: State<Int?>, liveNow: LiveNow?, liveTime: Long) {
    InicioSpotlight(subject.value?.let { cardSpot(it, rank.value, liveNow, liveTime) }, compact = true)
}

/** A picture of the hero, and whether it is a title's wash, drawn at [WASH_ALPHA] over the page's ground so it stays quiet, its card's picture [whole] over it. */
private class HeroLayer(val picture: ImageBitmap, val wash: Boolean, val whole: ImageBitmap? = null) {
    val alpha: Float get() = if (wash) WASH_ALPHA else 1f
}

/** How much of a wash shows over the page's ground: a white poster's is a light grey in Oscuro, the ground itself in Claro. */
private const val WASH_ALPHA = .5f

/** A picture this many times as wide as it is high lies, and may fill the window. */
private const val LYING = 1.3f

/** A picture of the hero, as much of it as [alpha] says. */
@Composable
private fun HeroPicture(layer: HeroLayer, tone: ColorFilter?, alpha: () -> Float) {
    Image(layer.picture, contentDescription = null, contentScale = ContentScale.Crop, colorFilter = tone,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            this.alpha = alpha()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        })
}

/** The hero's own request for [url]'s backdrop: a picture fetched ahead into memory is the one it finds. */
private fun heroRequest(context: coil3.PlatformContext, url: String): ImageRequest =
    ImageRequest.Builder(context).data(url).size(1920, 1080).build()

private suspend fun heroPicture(context: coil3.PlatformContext, url: String?, standIn: String?, lying: Boolean): HeroLayer? {
    val loader = SingletonImageLoader.get(context)
    if (url != null) {
        val request = heroRequest(context, url)
        (loader.execute(request) as? SuccessResult)?.image?.toBitmap()?.let { bitmap ->
            bitmap.prepareToDraw()
            return HeroLayer(bitmap.asImageBitmap(), wash = false)
        }
    }
    if (standIn == null) return null
    // Its card's picture stands in: one that lies (a video's still) fills the window as a backdrop would; one that stands (a
    // poster, a cover) is shown whole over its own wash (the household, 30 December 2026: the wash alone «queda horrible»)
    val card = (loader.execute(heroRequest(context, standIn)) as? SuccessResult)?.image?.toBitmap()?.also { it.prepareToDraw() }
        ?.asImageBitmap()
    if (lying && card != null && card.width >= LYING * card.height) return HeroLayer(card, wash = false)
    Baked.washed(standIn)?.let { return HeroLayer(it, wash = true, whole = card) }
    // A few dozen pixels are all a wash needs: the card's own picture, from Coil's disk cache
    val request = ImageRequest.Builder(context).data(standIn).size(Baked.WASH_SIDE, Baked.WASH_SIDE).scale(Scale.FIT)
        .allowHardware(false).build()
    val small = (loader.execute(request) as? SuccessResult)?.image?.toBitmap() ?: return null
    return HeroLayer(withContext(Dispatchers.Default) { Baked.wash(standIn, small) }, wash = true, whole = card)
}
