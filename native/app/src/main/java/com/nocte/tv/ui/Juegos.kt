package com.nocte.tv.ui

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.games.Access
import com.nocte.tv.games.CoreState
import com.nocte.tv.games.Cores
import com.nocte.tv.games.Game
import com.nocte.tv.games.GameDelete
import com.nocte.tv.games.GameStart
import com.nocte.tv.games.GamesKeeper
import com.nocte.tv.games.Launch
import com.nocte.tv.games.Library
import com.nocte.tv.games.Pad
import com.nocte.tv.games.Pads
import com.nocte.tv.games.Play
import com.nocte.tv.games.PlayFailure
import com.nocte.tv.games.PlayProblem
import com.nocte.tv.games.Saves
import com.nocte.tv.games.StartFrom
import com.nocte.tv.games.Storage
import com.nocte.tv.games.Systems
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.ui.look.ActionRow
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Counter
import com.nocte.tv.ui.look.GameArt
import com.nocte.tv.ui.look.KeyCaps
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.MomentsSheet
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.STATES_TOP
import com.nocte.tv.ui.look.Shelf
import com.nocte.tv.ui.look.ShelfCard
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.SpotlightWindow
import com.nocte.tv.ui.look.LocalPageOpening
import com.nocte.tv.ui.look.NightSign
import com.nocte.tv.ui.look.NightTone
import com.nocte.tv.ui.look.Tag
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.WordLine
import com.nocte.tv.ui.look.heldWaits
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberSettling
import com.nocte.tv.ui.look.shelfCardHeight
import com.nocte.tv.ui.look.shelfHeight
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Juegos is Inicio's page (Brisa's stage 1): the focused game in the window and its words beside it (SpotGrid.HERO), its
// buttons under them, and a shelf per console. At rest the first shelf shows under the buttons; Down to it, the shelves
// rise and the head goes smaller over them, as Inicio's open, each focused shelf's heading landing where the first one's
// does, those above it fading as they go up
/** The buttons' line under the words, Inicio's pick's. */
private const val BUTTONS_TOP = 621
private const val REST_GAP = 46
/** The first shelf's heading at rest: under the buttons as a title's page's rows stand under its own. */
private const val REST_TOP = BUTTONS_TOP + BUTTON_H + REST_GAP
/** The shelves open, under the small head: Inicio's place for them. */
private const val OPEN_TOP = Home.HERO_COMPACT_TOP + Home.HERO_COMPACT_H + Home.HERO_COMPACT_GAP
/** Two of the game's buttons (the boards': 18). */
/** A game's picture whole in its card (board 20: [CardShape.GAME]); Partidas' moments ([CardShape.MOMENT]). */
private val GAME = CardShape.GAME
private val MOMENT = CardShape.MOMENT
/** A shelf from its heading to the next one's: the heading, the cards with their names, the shelves' gap. */
private val GAMES_ROW = shelfHeight(GAME) + PageGrid.SHELF_GAP
private const val ROWS_ABOVE = 1
private const val ROWS_BELOW = 2
private const val CONTINUE_MAX = 12
/**
 * A deleted game's cards, and the rows it leaves empty, fade away this long (the app's fade) before Juegos lists again
 * without it; the cards and rows after them then glide into their places (Motion.glide).
 */
private const val FOLD_MS = Motion.FADE_MS
/** A game's pictures as the rows draw them: its card's, its hero's, and where it was left (its newest automatic state's). */
internal data class GamePictures(val card: String? = null, val hero: String? = null, val saved: String? = null)

/** A saved moment as Partidas draws it: the moment, and its picture's address. */
internal data class ShownSlot(val slot: Saves.Slot, val picture: String?)

/**
 * Juegos as drawn: whether Nocte may read the folder, the games, when each was last left ([played], by key) and how
 * many moments each has kept ([slots]), the pictures, the pads connected, and each core's state.
 */
internal class JuegosData(
    val access: Access,
    val library: Library?,
    val played: Map<String, Long> = emptyMap(),
    val slots: Map<String, List<ShownSlot>> = emptyMap(),
    val pictures: Map<String, GamePictures> = emptyMap(),
    val pads: List<Pad> = emptyList(),
    val cores: Map<String, CoreState> = emptyMap(),
)

/** A row of Juegos: Seguir jugando, or a console's games. */
internal class GameRow(val key: String, val label: String, val games: List<Game>, val continuing: Boolean = false)

/** The rows: Seguir jugando (the games left last, newest first), then a row per console in Kodyfin's order. */
internal fun gameRows(continueLabel: String, library: Library?, played: Map<String, Long>): List<GameRow> {
    val games = library?.games.orEmpty()
    val rows = ArrayList<GameRow>()
    val continuing = games.filter { played[it.key] != null }.sortedByDescending { played[it.key] }.take(CONTINUE_MAX)
    if (continuing.isNotEmpty()) rows += GameRow("continue", continueLabel, continuing, true)
    for ((system, list) in games.groupBy { it.system }.entries.sortedBy { Systems.order(it.key) }) {
        val entry = Systems.BY_KEY[system] ?: continue
        val label = if (entry.maker == entry.name) entry.name else "${entry.maker} · ${entry.name}"
        rows += GameRow(system, label, list)
    }
    return rows
}

/**
 * The row that takes the focus when its row is gone ([gone]: a game deleted, the last of its row): the next of the rows
 * drawn [before] that is still there [now], else the nearest one before it; the first row when nothing is known of it.
 */
internal fun rowInPlaceOf(gone: String, before: List<String>, now: List<String>): String? {
    val at = before.indexOf(gone)
    if (at >= 0) {
        before.drop(at + 1).firstOrNull { it in now }?.let { return it }
        before.take(at).lastOrNull { it in now }?.let { return it }
    }
    return now.firstOrNull()
}

/** The rows' keys as last drawn: no state, read only as the rows change, to tell which row took a gone one's place. */
private class DrawnRows(var keys: List<String>)

/**
 * How Juegos deletes a game (GamesKeeper's; the shots' own): what its confirmation says ([ask]), then the deletion itself
 * ([delete]: the game, its saves too, after how many ms), which goes on whatever screen shows meanwhile.
 */
internal class GameDeletion(val ask: suspend (Game) -> GamesKeeper.DeleteAsk,
                            val delete: (Game, Boolean, Long) -> Deferred<GamesKeeper.DeleteOutcome>)

/**
 * Juegos: the household's games played inside Nocte, as a console's library shows them. The game in focus told over its
 * buttons (Continuar or Jugar, Partidas, Desde el principio, Eliminar), where it was left and how to pause; Seguir jugando,
 * then a row per console. It draws what was kept at once, and the folder is read again in the background as it opens
 * (GamesKeeper).
 */
@Composable
fun JuegosScreen(refresh: Int, onPlay: (Launch) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    remember { GamesKeeper.load(context.applicationContext) }
    // A pass as Juegos opens, and as Nocte comes back (from Android's page for All files access, say)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) GamesKeeper.scan() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val library by GamesKeeper.library.collectAsState()
    val access by GamesKeeper.access.collectAsState()
    val pictures by GamesKeeper.pictures.collectAsState()
    val cores by Cores.all.collectAsState()
    // What each game has kept: read off the main thread when the games or their pictures change, and after a game
    val kept by produceState<Triple<Map<String, Long>, Map<String, List<ShownSlot>>, Map<String, GamePictures>>?>(null, library, pictures, refresh) {
        val games = library?.games ?: return@produceState
        value = withContext(Dispatchers.IO) { keptOf(context, games) }
    }
    // The pads beside the clock, read every few seconds while Juegos shows
    val pads by produceState(emptyList<Pad>()) {
        while (true) {
            value = withContext(Dispatchers.Default) { runCatching { Pads.connected(context) }.getOrDefault(emptyList()) }
            delay(5_000)
        }
    }
    var problem by remember { mutableStateOf<Pair<String, PlayProblem>?>(null) }
    var starting by remember { mutableStateOf<String?>(null) }
    val deletion = remember {
        GameDeletion({ game -> GamesKeeper.ask(game) }, { game, saves, after -> GamesKeeper.delete(context, game, saves, after) })
    }
    // The page comes in once it knows which game goes first (PageOpening): the household's last, never another for a moment
    val opening = LocalPageOpening.current
    val known = kept != null || library == null
    LaunchedEffect(known) { if (known) opening.whole = true }
    val data = JuegosData(access, library, kept?.first.orEmpty(), kept?.second.orEmpty(), kept?.third.orEmpty(), pads, cores)
    JuegosContent(data, starting, problem, deletion,
        onStart = { start ->
            if (starting != null) return@JuegosContent
            starting = start.game.key
            problem = null
            scope.launch {
                try {
                    val launch = Play.prepare(context, start)
                    onPlay(launch)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failed: PlayFailure) {
                    problem = start.game.key to failed.problem
                } catch (failed: Exception) {
                    Out.failure("games: not started", failed)
                    problem = start.game.key to PlayProblem.NO_FILE
                } finally {
                    starting = null
                }
            }
        },
        onPermission = { Storage.ask(context) },
        onScan = { GamesKeeper.scan() }, onBack = onBack)
}

/** When each game was last left, how many moments it keeps, and its pictures' addresses (the files Nocte keeps). */
private fun keptOf(context: Context, games: List<Game>): Triple<Map<String, Long>, Map<String, List<ShownSlot>>, Map<String, GamePictures>> {
    val root = GamesKeeper.root()
    val played = HashMap<String, Long>()
    val slots = HashMap<String, List<ShownSlot>>()
    val pictures = HashMap<String, GamePictures>()
    for (game in games) {
        val folder = Saves.folder(root, game.saveKey)
        val left = Saves.lastPlayed(folder)
        if (left != null) played[game.key] = left
        val moments = if (folder.isDirectory) Saves.slots(folder) else emptyList()
        if (moments.isNotEmpty()) slots[game.key] = moments.map { ShownSlot(it, it.picture?.let { file -> fileAddress(file) + "?v=" + it.at }) }
        val (card, hero) = GamesKeeper.picturesOf(context, game.key)
        val saved = left?.let { File(folder, Saves.AUTO + ".png").takeIf { it.isFile } }
        pictures[game.key] = GamePictures(card?.let(::fileAddress), hero?.let(::fileAddress), saved?.let { fileAddress(it) + "?v=$left" })
    }
    return Triple(played, slots, pictures)
}

/** A picture Nocte keeps in a file, as Coil asks for it. */
internal fun fileAddress(file: File) = Uri.fromFile(file).toString()

/** Why Juegos cannot be read yet, and how to give it leave, as this Android asks for it ([Storage]). */
internal val gamesAccessNote: Int get() = if (Storage.ASKED_OVER) R.string.games_no_access_note_asked else R.string.games_no_access_note

/** Where the focus is: the game's buttons, the rows, or the top bar (the round buttons, the music's capsule). */
private enum class GamesZone { BUTTONS, ROWS }

/**
 * The game's buttons, each with its own focus, so the focus stays on one as others come and go (a game never left): the
 * pills first (Continuar or Jugar, Partidas), then the round ones (Desde el principio, Eliminar), as a title's page has them.
 */
private enum class HeroButton { PLAY, SAVES, RESTART, DELETE }

/** The keys that move the focus, which wait while a deleted game's card fades away. */
private val MOVES = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)

/**
 * Juegos as drawn from what it is given (the shots draw it so), Inicio's page: the focused game's picture whole in the
 * window, its words beside it, its buttons under them, the rows under the buttons; on the rows, the head smaller and the
 * rows up under it. Up and Down go by hand between the top bar, the buttons and the rows (Compose's search would skip the
 * rows faded away above the focus);
 * Left and Right at a row's ends keep the focus with the look's nudge. OK held on a game opens its menu. Its Eliminar de
 * la tele, as the buttons' Eliminar, asks first (Cancelar focused); then the game's cards and the rows it leaves empty
 * fade away, Juegos lists again in place, the rows after them move into their places and the focus goes to the game now
 * in its place (Kodyfin's retro study, Deleting a game).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun JuegosContent(data: JuegosData, starting: String?, problem: Pair<String, PlayProblem>?, deletion: GameDeletion,
                           onStart: (GameStart) -> Unit, onPermission: () -> Unit, onScan: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    val scope = rememberCoroutineScope()
    val rows = remember(data.library, data.played, data.access) {
        if (data.access == Access.MISSING) emptyList() else gameRows(context.getString(R.string.games_row_continue), data.library, data.played)
    }
    // Nothing to show and the way out of it, which has the focus: Android's permission, or the folder read again
    val wayOut = remember { FocusRequester() }
    val barred = data.access == Access.MISSING || data.library?.games?.isEmpty() == true
    val rowFocus = remember { HashMap<String, RowFocus>() }
    val rowStates = remember { HashMap<String, LazyListState>() }
    val buttons = remember { HeroButton.entries.associateWith { FocusRequester() } }
    val root = remember { FocusRequester() }
    var zone by remember { mutableStateOf(GamesZone.BUTTONS) }
    var button by remember { mutableStateOf(HeroButton.PLAY) }
    var focusedRowKey by remember { mutableStateOf<String?>(null) }
    var focusedGame by remember { mutableStateOf<Game?>(null) }
    var restedGame by remember { mutableStateOf<Game?>(null) }
    var holding by remember { mutableStateOf(false) }
    var onRoot by remember { mutableStateOf(false) }
    var partidas by remember { mutableStateOf<Game?>(null) }
    /** The game whose deletion was asked for (its menu's Eliminar de la tele, the buttons' Eliminar), and what its confirmation says. */
    var deleteWanted by remember { mutableStateOf<Game?>(null) }
    var deleteAsk by remember { mutableStateOf<GamesKeeper.DeleteAsk?>(null) }
    /** The game being deleted: its cards and the rows it leaves empty fade away before Juegos lists again without it. */
    var leaving by remember { mutableStateOf<String?>(null) }
    // The focused row by its key; once a deletion took it (its last game), the row now in its place
    val rowKeys = remember(rows) { rows.map { it.key } }
    val drawn = remember { DrawnRows(rowKeys) }
    val focusedKey = focusedRowKey.let { wanted ->
        when {
            wanted == null -> rowKeys.firstOrNull()
            wanted in rowKeys -> wanted
            else -> rowInPlaceOf(wanted, drawn.keys, rowKeys)
        }
    }
    SideEffect {
        drawn.keys = rowKeys
        // Only once a row has had the focus: until then the page tells the first row's, whichever comes to be it. Kept from the first
        // rows that came, Seguir jugando arriving over them left Juegos told by the second row, and Back went to its start before
        // it went out (the household, 30 December 2026: «tengo que dar dos veces atrás para salir»)
        if (focusedRowKey != null && focusedRowKey != focusedKey) focusedRowKey = focusedKey
    }
    val focusedRow = rowKeys.indexOf(focusedKey).coerceAtLeast(0)
    val rested = restedGame ?: focusedGame
    // The game the focus rested on; once it is gone (deleted), the one now in its place in its row
    val subject = rows.takeIf { it.isNotEmpty() }?.let { shown ->
        rested?.let { wanted -> data.library?.games?.firstOrNull { it.key == wanted.key } }
            ?: shown.getOrNull(focusedRow)?.let { row ->
                row.games.getOrNull((rowFocus[row.key]?.current ?: 0).coerceIn(0, maxOf(row.games.lastIndex, 0)))
            }
            ?: shown.first().games.firstOrNull()
    }
    val hasSave = subject != null && data.played[subject.key] != null
    val hasSlots = subject != null && !data.slots[subject.key].isNullOrEmpty()
    val shownButtons = listOfNotNull(HeroButton.PLAY, HeroButton.SAVES.takeIf { hasSlots }, HeroButton.RESTART.takeIf { hasSave },
        HeroButton.DELETE)

    fun focusRow(index: Int) {
        val row = rows.getOrNull(index) ?: return
        focusedRowKey = row.key
        if (rowFocus[row.key]?.restore() != true) scope.launch {
            awaitFrame()
            rowFocus[row.key]?.restore()
        }
    }

    fun focusButton(which: HeroButton) {
        runCatching { buttons.getValue(if (which in shownButtons) which else HeroButton.PLAY).requestFocus() }
    }

    fun focusBack() {
        when {
            partidas != null || deleteWanted != null -> Unit
            barred -> runCatching { wayOut.requestFocus() }
            rows.isEmpty() || subject == null -> runCatching { root.requestFocus() }
            zone == GamesZone.BUTTONS -> focusButton(button)
            // Its card fades away: the focus waits on the page until Juegos lists again
            leaving != null -> runCatching { root.requestFocus() }
            else -> focusRow(focusedRow)
        }
    }

    /** Down from the status corner: back to the buttons (the permission's where it is missing). */
    fun fromTop(): Boolean {
        zone = GamesZone.BUTTONS
        focusBack()
        return true
    }

    fun goUp() {
        when {
            zone == GamesZone.ROWS && focusedRow > 0 -> focusRow(focusedRow - 1)
            // Up from the rows lands on the game's first button, never on Eliminar left focused for another game
            zone == GamesZone.ROWS -> focusButton(HeroButton.PLAY)
            else -> CornerWay.reach()
        }
    }

    fun goDown() {
        when (zone) {
            // The rows rest under the buttons from their first: Down goes to it
            GamesZone.BUTTONS -> focusRow(0)
            GamesZone.ROWS -> if (focusedRow < rows.lastIndex) focusRow(focusedRow + 1)
        }
    }

    /** A game's deletion asked for: never while it plays; else its confirmation, once what it frees is read. */
    fun askDelete(game: Game) {
        if (deleteWanted != null || leaving != null) return
        if (starting == game.key || GameKeys.run?.launch?.game?.key == game.key) {
            menus.say(context.getString(R.string.games_delete_playing))
            return
        }
        deleteWanted = game
        scope.launch {
            val ask = try {
                deletion.ask(game)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                Out.failure("games: a deletion not asked", failed)
                null
            }
            if (deleteWanted?.key != game.key) return@launch
            if (ask != null) {
                deleteAsk = ask
            } else {
                deleteWanted = null
                focusBack()
            }
        }
    }

    /** Eliminar confirmed: the game's cards and the rows it empties fade, then it goes (its saves too with [saves]). */
    fun delete(ask: GamesKeeper.DeleteAsk, saves: Boolean) {
        val game = ask.game
        // The focus comes back to the next game's first button, not to its Eliminar
        button = HeroButton.PLAY
        leaving = game.key
        val job = deletion.delete(game, saves, FOLD_MS.toLong())
        scope.launch {
            val outcome = try {
                job.await()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                Out.failure("games: a game not deleted", failed)
                null
            }
            leaving = null
            val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
            menus.say(if (outcome != null && outcome.failed == 0) {
                context.getString(R.string.games_deleted, game.title, GameDelete.sizeText(outcome.freed, locale))
            } else context.getString(R.string.games_delete_failed))
        }
    }

    // The focus is always somewhere here while Juegos is on top: on the page until it has games, then on the first
    // button; back where it was as a game, a page, a menu, a sheet or a confirmation over it closes. While a deleted
    // game's card fades away it waits on the page, then goes to the game now in its place
    val sheetShown = partidas != null
    val menuShown = menus.shown != null
    val asked = deleteWanted != null
    val settled = leaving == null
    // Not while the status corner holds it: it gives it back to the piece it came from
    val away = focusAway()
    LaunchedEffect(holding, onRoot, covered, rows.isEmpty(), subject == null, sheetShown, barred, menuShown, asked, settled,
        away) {
        if (covered || sheetShown || menuShown || asked || away) return@LaunchedEffect
        if (holding && !(onRoot && (barred || settled && rows.isNotEmpty() && subject != null))) return@LaunchedEffect
        awaitFrame()
        focusBack()
    }
    // A button gone (a game with no save) leaves the focus on the first
    LaunchedEffect(shownButtons) {
        if (zone == GamesZone.BUTTONS && button !in shownButtons) {
            button = HeroButton.PLAY
            if (!covered && !sheetShown && !menuShown && !asked) focusButton(HeroButton.PLAY)
        }
    }
    // The spotlight tells the first game at once, then a game only once the focus rests on it (Inicio's rule); the focused
    // game read in a snapshot, never in the page's body, which each press composed again whole
    LaunchedEffect(Unit) {
        snapshotFlow { focusedGame }.collectLatest { game ->
            if (restedGame != null) heroRest()
            restedGame = game
        }
    }
    // Down from the buttons and Up from the first row are one move, Inicio's: the rows rise under the head as it goes
    // smaller about its window's top right and the buttons fade, on one time and curve
    val open = zone == GamesZone.ROWS
    val raised by animateFloatAsState(if (open) 1f else 0f, Motion.glide(if (open) Motion.PAGE_IN_MS else Motion.PAGE_OUT_MS), label = "raised")
    val buttonsShown by animateFloatAsState(if (open) 0f else 1f, Motion.fade(if (open) Motion.PAGE_OUT_MS else Motion.PAGE_IN_MS),
        label = "buttons")
    // The rows move only here: the focused one's heading to the first row's line on the app's follow, a held key taking it
    // on from where it is, at its speed; at rest under the buttons from their first. Menos animaciones: there at once
    val scroll = remember { Animatable(0f) }
    val scrolledRow = if (zone == GamesZone.ROWS) focusedRow else 0
    LaunchedEffect(scrolledRow) {
        val target = scrolledRow * GAMES_ROW.toFloat()
        if (Motion.less) scroll.snapTo(target) else scroll.animateTo(target, Motion.follow())
    }
    /**
     * Back's first step: Juegos as it opened, the first game told with the focus on its Continuar (or Jugar), every row
     * back at its first game (gliding where it is in sight) and the rows at rest under the buttons; false with no games.
     */
    fun toStart(): Boolean {
        val first = rows.firstOrNull()?.games?.firstOrNull() ?: return false
        rows.forEachIndexed { index, row ->
            rowFocus[row.key]?.moved(0)
            val state = rowStates[row.key] ?: return@forEachIndexed
            if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) return@forEachIndexed
            val inSight = index >= scrolledRow - ROWS_ABOVE && index <= scrolledRow + ROWS_BELOW
            scope.launch { if (inSight) state.glideTo(0) else state.scrollToItem(0) }
        }
        focusedRowKey = rows.first().key
        focusedGame = first
        restedGame = first
        zone = GamesZone.BUTTONS
        button = HeroButton.PLAY
        focusButton(HeroButton.PLAY)
        return true
    }

    // The game's picture in the window: a moment of play, else its title screen; its colour is the window's light
    val pictures = subject?.let { data.pictures[it.key] }
    val art = subject?.let { WindowArt(it.key, pictures?.hero ?: pictures?.card) }
    rememberCoverTone(art?.picture, seed = art?.key)
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        // Before the page's own handling of the keys, which goes from row to row
        .heldWaits { scrolledRow * GAMES_ROW - scroll.value }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || sheetShown || deleteAsk != null) return@onPreviewKeyEvent false
            // Back as on every page of rows: from anywhere (a row, a game along it, the top bar) to Juegos as it opened, the
            // first game told with the focus on its first button; from there (or with no games), out
            if (event.key == Key.Back) {
                val first = rows.firstOrNull()?.games?.firstOrNull()
                backOnRows(atStart = first == null || (zone == GamesZone.BUTTONS && button == HeroButton.PLAY &&
                    subject?.key == first.key && !onRoot), toStart = { toStart() }, out = onBack)
                return@onPreviewKeyEvent true
            }
            // The top bar moves its own focus
            // While a deleted game's card fades away the focus stays put
            if (leaving != null && event.key in MOVES) return@onPreviewKeyEvent true
            when (event.key) {
                Key.DirectionUp -> {
                    goUp()
                    true
                }
                Key.DirectionDown -> {
                    if (rows.isNotEmpty()) goDown()
                    true
                }
                // Nothing beside the permission's button, or on an empty page
                Key.DirectionLeft, Key.DirectionRight -> rows.isEmpty() || subject == null
                else -> false
            }
        }
        .onFocusChanged {
            holding = it.hasFocus
            onRoot = it.isFocused
        }
        .focusRequester(root)
        .focusable(),
        canvas = {
            BrisaGround()
            if (art != null) SpotlightWindow {
                // Its screen whole, in its console's own shape, over its own colours; with none, a picture of the night's, as a genre's
                HeroBackdrop(null, standIn = art.picture, lying = false)
                FadeSwap(art.takeIf { it.picture == null }) { NightSign(NightTone.of(it.key), Icons.game, Modifier.fillMaxSize()) }
            }
        }, shade = false) {
        // The head tells the game the focus rests on (its console, its name, where it was left), fading from one to the next
        // as Inicio's; with none to tell (the folder's first reading, no games, no leave to read them), Juegos' own name, as
        // every place has it, and under it the wait, or what is missing and the way out of it
        val spot = subject?.let { gameSpot(it, data, starting, problem) }
        InicioSpotlight(spot, compact = open)
        FadeSwap(subject == null) { alone -> if (alone) PlaceTitle(stringResource(Place.GAMES.label)) }

        when {
            data.access == Access.MISSING -> WayOut(stringResource(R.string.games_no_access_title), stringResource(gamesAccessNote),
                Icons.game, stringResource(R.string.games_open_permission), Icons.gear, onPermission,
                Modifier.offset(PageGrid.GUTTER.dp, STATES_TOP.dp), Modifier.focusRequester(wayOut))
            barred -> WayOut(stringResource(R.string.games_empty_title), stringResource(R.string.games_empty_note), Icons.game,
                stringResource(R.string.games_look_again), Icons.restart, onScan,
                Modifier.offset(PageGrid.GUTTER.dp, STATES_TOP.dp), Modifier.focusRequester(wayOut))
            subject != null -> {
                // Reanudar (or Jugar), Partidas, Desde el principio and Eliminar under the words, going as the rows rise
                fun button(which: HeroButton, icon: ImageVector, words: String, act: () -> Unit) =
                    GroupButton(icon, words, Modifier.focusRequester(buttons.getValue(which)), danger = which == HeroButton.DELETE, key = which, onClick = act)
                ActionRow(button(HeroButton.PLAY, Icons.play, stringResource(if (hasSave) R.string.games_continue else R.string.games_play)) {
                    onStart(GameStart(subject, if (hasSave) StartFrom.Left else StartFrom.Beginning))
                }, listOfNotNull(
                    if (hasSlots) button(HeroButton.SAVES, Icons.save, stringResource(R.string.games_saves)) { partidas = subject } else null,
                    if (hasSave) button(HeroButton.RESTART, Icons.restart, stringResource(R.string.games_from_start)) {
                        onStart(GameStart(subject, StartFrom.Beginning))
                    } else null,
                    button(HeroButton.DELETE, Icons.trash, stringResource(R.string.games_delete)) { askDelete(subject) },
                ), Modifier
                    .offset(PageGrid.GUTTER.dp, BUTTONS_TOP.dp)
                    .graphicsLayer {
                        alpha = buttonsShown
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }, onFocused = { which, on ->
                        if (on) {
                            zone = GamesZone.BUTTONS
                            button = which as HeroButton
                        }
                    }) {
                    // Nocte's loading mark while the game is prepared (its core on its way), past its first 400 ms
                    LoadingMark(starting == subject.key, size = MarkSize.SMALL)
                }
                // The pad and its battery at the line's other end, under the window's right corner
                data.pads.firstOrNull()?.let { pad ->
                    Box(Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = BUTTONS_TOP.dp, end = PageGrid.RIGHT.dp)
                        .height(BUTTON_H.dp)
                        .graphicsLayer {
                            alpha = buttonsShown
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }, contentAlignment = Alignment.Center) {
                        Counter(pad.battery?.let { stringResource(R.string.games_pad_battery, pad.name, it) } ?: pad.name, icon = Icons.game)
                    }
                }
            }
            // The folder's first reading: the page's wait
            else -> PageLoading(true)
        }

        // The shelves, at rest under the buttons, open under the small head: only those round the focus are composed, each in
        // its place. Those a deletion leaves empty fade away, and those after them move into their places as the shelves
        // glide. Each is a keyed group of one loop with no condition round it, so a shelf whose place changed keeps its state
        // and glides there
        Box(Modifier.fillMaxSize()) {
            val folding = leaving?.let { gone -> rows.filter { row -> row.games.all { it.key == gone } }.mapTo(HashSet()) { it.key } }.orEmpty()
            val near = rows.withIndex().filter { (index, _) -> index >= scrolledRow - ROWS_ABOVE && index <= scrolledRow + ROWS_BELOW }
            for ((index, row) in near) {
                key(row.key) {
                    val slot = remember { Animatable(index.toFloat()) }
                    LaunchedEffect(index) {
                        if (slot.targetValue == index.toFloat()) return@LaunchedEffect
                        if (Motion.less) slot.snapTo(index.toFloat()) else slot.animateTo(index.toFloat(), Motion.glide())
                    }
                    Box(Modifier
                        .fillMaxWidth()
                        .offset(y = (OPEN_TOP + index * GAMES_ROW).dp)
                        .graphicsLayer {
                            translationY = ((slot.value - index) * GAMES_ROW - scroll.value + (REST_TOP - OPEN_TOP) * (1f - raised)).dp.toPx()
                        }) {
                        Faded(shown = index >= scrolledRow && row.key !in folding) {
                            GamesRow(row, data, rowFocus.getOrPut(row.key) { RowFocus() },
                                rowStates.getOrPut(row.key) { LazyListState() }, leaving,
                                focused = zone == GamesZone.ROWS && index == focusedRow,
                                onFocused = { _, game ->
                                    zone = GamesZone.ROWS
                                    focusedRowKey = row.key
                                    focusedGame = game
                                },
                                onClick = { game ->
                                    onStart(GameStart(game, if (data.played[game.key] != null) StartFrom.Left else StartFrom.Beginning))
                                },
                                onLongClick = { game ->
                                    menus.game(context, game, saved = data.played[game.key] != null, moments = !data.slots[game.key].isNullOrEmpty(),
                                        onStart = onStart, onSaves = { partidas = game }, onDelete = { askDelete(game) },
                                        focusBack = { focusBack() })
                                })
                        }
                    }
                }
            }
        }

        // Down or Back from the corner come back to the buttons
        val down: () -> Boolean = remember { { fromTop() } }
        DisposableEffect(covered) {
            if (!covered) CornerWay.down = down
            onDispose { if (CornerWay.down === down) CornerWay.down = null }
        }

        partidas?.let { game ->
            PartidasSheet(game, data.slots[game.key].orEmpty(), onPick = { slot ->
                partidas = null
                onStart(GameStart(game, StartFrom.Moment(slot.state)))
            }, onClose = {
                partidas = null
                scope.launch {
                    awaitFrame()
                    focusBack()
                }
            })
        }
        // Eliminar's confirmation (Kodyfin's): the console over the game's name, what it frees; Cancelar first and focused,
        // then Eliminar and, where it has saves, Eliminar también las partidas, in red (look.md 8); once its card's menu has gone
        val ask = deleteAsk
        if (ask != null && !menuShown) key(ask) {
            val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
            val choices = listOfNotNull(DialogChoice(stringResource(R.string.games_delete_cancel), icon = Icons.close),
                DialogChoice(stringResource(R.string.games_delete), danger = true, icon = Icons.trash),
                DialogChoice(stringResource(R.string.games_delete_with_saves), danger = true, icon = Icons.trash).takeIf { ask.saves })
            GlassDialog(ask.game.title, choices, focusAt = 0,
                onPick = { index -> if (index >= 1) delete(ask, saves = ask.saves && index == 2) },
                onClose = {
                    deleteWanted = null
                    deleteAsk = null
                    scope.launch {
                        awaitFrame()
                        focusBack()
                    }
                },
                eyebrow = Systems.BY_KEY[ask.game.system]?.name.orEmpty(),
                sub = stringResource(R.string.games_delete_sub, GameDelete.sizeText(ask.size, locale)),
                note = stringResource(R.string.games_delete_saves_kept).takeIf { ask.saves })
        }
    }
}

/** What the window shows of a game ([key]): its [picture], or none and the cover Nocte draws for it ([GameArt]). */
private data class WindowArt(val key: String, val picture: String?)

/** Why [game] did not start, as its head and Buscar say it. */
internal fun problemWords(context: Context, problem: PlayProblem, game: Game): String {
    val system = Systems.BY_KEY[game.system]?.name.orEmpty()
    return when (problem) {
        PlayProblem.CORE_OFFLINE -> context.getString(R.string.games_core_offline, system)
        PlayProblem.CORE_BROKEN, PlayProblem.NO_CORE -> context.getString(R.string.games_core_broken, system)
        PlayProblem.NO_ACCESS -> context.getString(R.string.games_no_access_title)
        PlayProblem.NO_FILE -> context.getString(R.string.games_no_file, game.title)
        PlayProblem.NOT_OFFERED -> context.getString(R.string.games_not_offered, system)
    }
}

/**
 * The game in the spotlight, as Inicio tells a title: its console (and a free game's mark) over its name, where it was left,
 * then who made it or its versions, and how to pause it; while its console's emulator comes how far it is, or why it could
 * not start, in their place.
 */
@Composable
private fun gameSpot(game: Game, data: JuegosData, starting: String?, problem: Pair<String, PlayProblem>?): SpotText {
    val context = LocalContext.current
    val system = Systems.BY_KEY[game.system]
    val eyebrow = listOfNotNull(system?.name, stringResource(R.string.games_free).takeIf { game.licence.isNotEmpty() })
        .joinToString(" · ")
    val line = when {
        game.author.isNotEmpty() && game.licence.isNotEmpty() -> stringResource(R.string.games_by_licence, game.author, game.licence)
        game.versions.size > 1 -> stringResource(R.string.games_versions, game.versions.joinToString(", ") { it.label })
        else -> null
    }
    val coreState = system?.core?.let { data.cores[it] }
    val now = when {
        problem?.first == game.key -> problemWords(context, problem.second, game)
        coreState is CoreState.Downloading && (starting == game.key || starting == null) -> if (coreState.progress < 0f) {
            stringResource(R.string.games_core_fetching_start, system?.name.orEmpty())
        } else stringResource(R.string.games_core_fetching, system?.name.orEmpty(), (coreState.progress * 100).roundToInt())
        starting == game.key -> stringResource(R.string.games_opening)
        else -> null
    }
    val left = data.played[game.key]
    val where = if (left != null) stringResource(R.string.games_saved_when, spokenWhen(context, left)) else stringResource(R.string.games_not_started)
    return SpotText(game.key, game.title, eyebrow = eyebrow, facts = listOf(where), plot = now ?: line,
        note = if (now == null) stringResource(R.string.games_pause_hint) else null)
}

/** "hoy a las 21:14", "ayer a las 21:14", "el martes a las 21:14", "el 4 de diciembre": when a moment was saved. */
internal fun spokenWhen(context: Context, at: Long, now: Long = System.currentTimeMillis()): String {
    val zone = ZoneId.systemDefault()
    val moment = Instant.ofEpochMilli(at).atZone(zone)
    val days = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay() - moment.toLocalDate().toEpochDay()
    val time = "%02d:%02d".format(moment.hour, moment.minute)
    val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
    return when {
        days <= 0 -> context.getString(R.string.games_today_at, time)
        days == 1L -> context.getString(R.string.games_yesterday_at, time)
        days < 7 -> context.getString(R.string.games_weekday_at, moment.dayOfWeek.getDisplayName(TextStyle.FULL, locale), time)
        else -> context.getString(R.string.games_on_date, moment.dayOfMonth, moment.month.getDisplayName(TextStyle.FULL, locale))
    }
}

/**
 * A shelf of Juegos, the kit's ([Shelf]): its heading (its name, and after it how many games it holds, or, while it has the
 * focus, which of them is focused, "3 de 7"; a shelf of one keeps saying how many), then its games' cards from the
 * gutter, the focused one settling there as Inicio's shelves keep theirs ([RowPivot]), those before it fading as they
 * slide past. The card of the game being deleted ([leaving]) fades away; once it is gone, the cards after it move into
 * their places.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GamesRow(row: GameRow, data: JuegosData, focus: RowFocus, state: LazyListState, leaving: String?, focused: Boolean,
                     onFocused: (Int, Game) -> Unit, onClick: (Game) -> Unit, onLongClick: (Game) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pivot = remember(density) { RowPivot(with(density) { PageGrid.GUTTER.dp.toPx() }) }
    val count = pluralStringResource(R.plurals.games_count, row.games.size, row.games.size)
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        Shelf(row.label, GAME, state = state, row = focus.row(list = state),
            note = count.takeIf { !focused || row.games.size < 2 }, at = { focus.current.takeIf { focused } },
            of = row.games.size) {
            itemsIndexed(row.games, key = { _, game -> game.key }) { index, game ->
                val pictures = data.pictures[game.key]
                // Seguir jugando shows where each was left; a console's shelf the game's own picture
                val picture = if (row.continuing) pictures?.saved ?: pictures?.card else pictures?.card
                val shown by animateFloatAsState(if (game.key == leaving) 0f else 1f, Motion.fade(FOLD_MS), label = "leaving")
                // Seguir jugando's games are of every console: when each was left under its name, its console on its picture
                val left = if (row.continuing) data.played[game.key]?.let { spokenWhen(context, it) } else null
                ShelfCard(GAME, game.title, left, onClick = { onClick(game) }, onLongClick = { onLongClick(game) },
                    onFocused = { if (it) onFocused(index, game) },
                    card = focus.card(index, row.games.size),
                    modifier = Modifier
                        .nudge(first = index == 0, last = index == row.games.lastIndex)
                        .liftedItem()
                        .leavingFade(state, index, GAME.gap.dp)
                        // Those after a deleted game's card glide into their places; with Menos animaciones, there at once
                        .animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = Motion.glide())
                        .graphicsLayer {
                            alpha = shown
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }) {
                    GameArt(picture, game.key, GAME.w, GAME.h, Modifier.matchParentSize())
                    if (row.continuing) Systems.BY_KEY[game.system]?.let { system ->
                        Tag(system.name, Modifier.align(Alignment.TopStart).padding(Space.S12.dp), onArt = true)
                    }
                }
            }
        }
    }
}

/**
 * Partidas: the game's saved moments on a sheet over the dimmed page ([MomentsSheet]), each a picture of that moment whole
 * with when it was saved, the newest first. OK starts the game from it; Back closes.
 */
@Composable
private fun PartidasSheet(game: Game, list: List<ShownSlot>, onPick: (Saves.Slot) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val first = remember { FocusRequester() }
    val sheet = remember { FocusRequester() }
    val pivot = remember(density) { RowPivot(with(density) { SHEET_PAD.dp.toPx() }) }
    val rowState = rememberLazyListState()
    val settling = rememberSettling()
    LaunchedEffect(Unit) {
        awaitFrame()
        // On its first moment; on the sheet itself when none is left, so Back still closes it
        if (list.isEmpty() || runCatching { first.requestFocus() }.isFailure) runCatching { sheet.requestFocus() }
    }
    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            if (settling.leaving) return@onPreviewKeyEvent true
            if (event.key != Key.Back) return@onPreviewKeyEvent event.key == Key.DirectionUp || event.key == Key.DirectionDown
            if (event.type == KeyEventType.KeyDown) settling.leave(onClose)
            true
        }
        .focusRequester(sheet)
        .focusable()) {
        MomentsSheet(SHEET_H, settling) {
            Column(Modifier.padding(start = SHEET_PAD.dp, top = SHEET_PAD.dp, end = SHEET_PAD.dp)) {
                PageEyebrow(stringResource(R.string.games_saves_eyebrow))
                Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
                WordLine(game.title, Type.sheetTitle, Modifier.fillMaxWidth()) { Ink.full }
            }
            CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
                LightRow(state = rowState,
                    modifier = Modifier.fillMaxWidth().offset(y = MOMENTS_TOP.dp),
                    contentPadding = PaddingValues(start = SHEET_PAD.dp, end = SHEET_PAD.dp),
                    horizontalArrangement = Arrangement.spacedBy(MOMENT.gap.dp)) {
                    itemsIndexed(list, key = { _, shown -> shown.slot.state.path }) { index, shown ->
                        MomentTile(shown, context,
                            focus = (if (index == 0) Modifier.focusRequester(first) else Modifier),
                            modifier = Modifier.nudge(first = index == 0, last = index == list.lastIndex).liftedItem(),
                            onClick = { onPick(shown.slot) })
                    }
                }
            }
            KeyCaps(stringResource(R.string.games_saves_note), Modifier.align(Alignment.BottomStart).padding(start = SHEET_PAD.dp, bottom = Space.S32.dp))
        }
    }
}

/** Partidas' sheet: the room round its words, its moments under them, and its height with its keys at its foot. */
private const val SHEET_PAD = Space.S48
private const val MOMENTS_TOP = SHEET_PAD + PageGrid.EYEBROW_H + PageGrid.LINE_GAP + PageGrid.TITLE_H + Space.S12
private val SHEET_H = MOMENTS_TOP + shelfCardHeight(MOMENT) + Space.S32 + PageGrid.LINE_H + Space.S32

/**
 * A moment of Partidas, the kit's card ([ShelfCard], [CardShape.MOMENT]): its picture whole ([GameArt], the save's sign
 * without one), its name (automatic or by hand) and when it was saved.
 */
@Composable
private fun MomentTile(shown: ShownSlot, context: Context, focus: Modifier, modifier: Modifier, onClick: () -> Unit) {
    ShelfCard(MOMENT, slotName(context, shown.slot), spokenWhen(context, shown.slot.at), onClick = onClick, modifier = modifier,
        card = focus) {
        GameArt(shown.picture, shown.slot.state.path, MOMENT.w, MOMENT.h, Modifier.matchParentSize(), Icons.save)
    }
}
