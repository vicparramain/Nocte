package com.nocte.tv.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.Tuning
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
import com.nocte.tv.games.Systems
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEmpty
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.Shelf
import com.nocte.tv.ui.look.ShelfCard
import com.nocte.tv.ui.look.StillMoment
import com.nocte.tv.ui.look.rememberPageShade
import com.nocte.tv.ui.look.shelfHeight
import com.nocte.tv.ui.look.ArtUnder
import com.nocte.tv.ui.look.BarGlyph
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.DetailsCard
import com.nocte.tv.ui.look.EYEBROW_INK
import com.nocte.tv.ui.look.EmptyState
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.MadeCoverArt
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.WallpaperGround
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.stillDim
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Juegos' page on the one anatomy (PageGrid, look.md 14): the focused game told by the page's head (its console, its
// name, where it was left), its buttons as the head's pills, then a shelf per console, each focused shelf's heading
// landing where the first one's stands, the shelves above it fading as they go up under the buttons
/** The head while a game is told: its console on the first line, its name, what it is now on its line. */
private const val HEAD_FIRST = true
private const val HEAD_LINE = true
/** The game's buttons: Continuar or Jugar, Partidas, Desde el principio, Eliminar (the head's pills). */
private val BUTTONS_TOP = PageGrid.pillsTop(HEAD_FIRST, HEAD_LINE)
/** The shelves' window, from the pills' foot: a shelf going up passes under its top. */
private val ROWS_CLIP = BUTTONS_TOP + PageGrid.PILLS_H
/** The first shelf's heading, where the focused shelf's lands; the next shelf's games show under it. */
private val ROWS_TOP = PageGrid.contentTop(HEAD_FIRST, HEAD_LINE, pills = true)
/** A game's screen whole, 4:3 ([CardShape.GAME]); Partidas' moments a little smaller ([CardShape.MOMENT]). */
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
/** Partidas' sheet: its words, then its moments. */
private const val SHEET_H = 568
private const val MOMENTS_TOP = 204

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
fun JuegosScreen(refresh: Int, onPlay: (Launch) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit) {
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
    val kept by produceState(Triple(emptyMap<String, Long>(), emptyMap<String, List<ShownSlot>>(), emptyMap<String, GamePictures>()),
        library, pictures, refresh) {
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
    val data = JuegosData(access, library, kept.first, kept.second, kept.third, pads, cores)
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
        onPermission = { openAllFilesAccess(context) },
        onPlace = onPlace, onBack = onBack)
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

private fun fileAddress(file: File) = Uri.fromFile(file).toString()

/** Android's All files access for Nocte: its own page where the TV has one, else Nocte's app page. */
internal fun openAllFilesAccess(context: Context) {
    val tries = listOf(
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName)),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)),
    )
    for (intent in tries) {
        if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
    Out.i("games: no page for All files access")
}

/** Where the focus is: the game's buttons, the rows, or the top bar (the round buttons, the music's capsule). */
private enum class GamesZone { BUTTONS, ROWS, TOP }

/**
 * The game's buttons, each with its own focus, so the focus stays on one as others come and go (a game never left): the
 * pills first (Continuar or Jugar, Partidas), then the round ones (Desde el principio, Eliminar), as a title's page has them.
 */
private enum class HeroButton { PLAY, SAVES, RESTART, DELETE }

/** The keys that move the focus, which wait while a deleted game's card fades away. */
private val MOVES = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)

/**
 * Juegos as drawn from what it is given (the shots draw it so), Inicio's page: the focused game's picture full screen under
 * Inicio's shade, its words in the compact spotlight, its buttons under them, the rows under the buttons. Up and Down go by
 * hand between the top bar, the buttons and the rows (Compose's search would skip the rows faded away above the focus);
 * Left and Right at a row's ends keep the focus with the look's nudge. OK held on a game opens its menu. Its Eliminar de
 * la tele, as the buttons' Eliminar, asks first (Cancelar focused); then the game's cards and the rows it leaves empty
 * fade away, Juegos lists again in place, the rows after them move into their places and the focus goes to the game now
 * in its place (Kodyfin's retro study, Deleting a game).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun JuegosContent(data: JuegosData, starting: String?, problem: Pair<String, PlayProblem>?, deletion: GameDeletion,
                           onStart: (GameStart) -> Unit, onPermission: () -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val look = LocalLook.current
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    val scope = rememberCoroutineScope()
    val rows = remember(data.library, data.played, data.access) {
        if (data.access == Access.MISSING) emptyList() else gameRows(context.getString(R.string.games_row_continue), data.library, data.played)
    }
    val permission = remember { FocusRequester() }
    val rowFocus = remember { HashMap<String, RowFocus>() }
    val rowStates = remember { HashMap<String, LazyListState>() }
    val buttons = remember { HeroButton.entries.associateWith { FocusRequester() } }
    val topButtons = remember { List(3) { FocusRequester() } }
    val root = remember { FocusRequester() }
    var zone by remember { mutableStateOf(GamesZone.BUTTONS) }
    var button by remember { mutableStateOf(HeroButton.PLAY) }
    var topAt by remember { mutableIntStateOf(0) }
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
        if (focusedRowKey != focusedKey) focusedRowKey = focusedKey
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
            zone == GamesZone.TOP -> runCatching { topButtons[topAt].requestFocus() }
            data.access == Access.MISSING -> runCatching { permission.requestFocus() }
            rows.isEmpty() || subject == null -> runCatching { root.requestFocus() }
            zone == GamesZone.BUTTONS -> focusButton(button)
            // Its card fades away: the focus waits on the page until Juegos lists again
            leaving != null -> runCatching { root.requestFocus() }
            else -> focusRow(focusedRow)
        }
    }

    /** Up from the page's top: the music's mark while a song is queued, else Buscar. */
    fun toTop() {
        if (!CapsuleKeys.reach()) runCatching { topButtons[0].requestFocus() }
    }

    /** Down from the top bar: back to the buttons (the permission's where it is missing). */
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
            else -> toTop()
        }
    }

    fun goDown() {
        when (zone) {
            // The rows rest under the buttons from their first: Down goes to it
            GamesZone.BUTTONS -> focusRow(0)
            GamesZone.ROWS -> if (focusedRow < rows.lastIndex) focusRow(focusedRow + 1)
            GamesZone.TOP -> Unit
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
    // Not while the rail holds the focus (Left at the page's edge): Right gives it back to the piece it came from
    val railHolds = LocalRail.current?.holds == true
    // The page's content comes with its shade (Page waits for it, the theme's baked once): the focus goes in once it has
    val shaded = rememberPageShade(look) != null
    LaunchedEffect(holding, onRoot, covered, rows.isEmpty(), subject == null, sheetShown, data.access, menuShown, asked, settled,
        railHolds, shaded) {
        if (covered || sheetShown || menuShown || asked || railHolds || !shaded) return@LaunchedEffect
        if (holding && !(onRoot && settled && rows.isNotEmpty() && subject != null)) return@LaunchedEffect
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
    // The spotlight tells the first game at once, then a game only once the focus rests on it (Inicio's rule)
    LaunchedEffect(focusedGame) {
        if (restedGame != null) delay(HERO_REST_MS)
        restedGame = focusedGame
    }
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

    // The game's picture, as the canvas under the page and its shade: a moment of play, else its title screen; a game with
    // no picture keeps the last one's
    val picture = subject?.let { data.pictures[it.key] }?.let { it.hero ?: it.card }
    val lastPicture = remember { arrayOfNulls<String>(1) }
    if (picture != null) lastPicture[0] = picture
    val heroPicture = picture ?: lastPicture[0]
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .background(look.ground)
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
            if (zone == GamesZone.TOP) return@onPreviewKeyEvent false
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
        // The theme's wallpaper washed with the focused game's colour under the page's shade: a game's pixels grown to the
        // screen's size made its score as tall as the top bar (the PC's shots, 13 December), so the page shows its colours
        // without its pixels ([SoftArt]). HeroBackdrop still reads the picture, for that colour and for the pages laid over
        // Juegos, and draws nothing. With none yet (the folder's first reading, an empty Juegos), what lay under it, dimmed
        canvas = {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0f }) { HeroBackdrop(heroPicture) }
            SoftArt()
            val bare by animateFloatAsState(if (heroPicture == null) 1f else 0f, Motion.fade(), label = "under")
            if (bare > 0f) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = bare
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }) { ArtUnder(SHEET_DIM) }
            }
        }
    ) {
        // The page's head tells the game the focus rests on (its console, its name, what it is now), fading from one to
        // the next; with none to tell (the folder's first reading, no games, no leave to read them), Juegos' own name, as
        // every place has it, its sentence or the loading mark where its content comes
        val spot = subject?.let { gameSpot(it, data, starting, problem) }
        val heads = remember { HashMap<String, SpotText>() }
        if (spot != null) heads[spot.key.toString()] = spot
        val juegos = stringResource(Place.GAMES.label)
        FadeSwap(spot?.key?.toString() ?: "") { shown ->
            val told = heads[shown]
            if (told == null) PlaceTitle(juegos)
            // What it is now (where it was left, its emulator coming, why it would not start), then who made it or its versions
            else PageHead(told.name, first = { PageEyebrow(told.eyebrow.orEmpty()) },
                line = listOfNotNull(told.note, told.line).joinToString(" · "))
        }

        when {
            data.access == Access.MISSING -> NoAccess(permission, onPermission)
            data.library != null && data.library.games.isEmpty() -> PageEmpty(stringResource(R.string.games_empty_title),
                line = stringResource(R.string.games_empty_note), icon = Icons.game)
            subject != null -> {
                // Continuar (or Jugar), Partidas, Desde el principio and Eliminar as the head's pills
                Row(Modifier.offset(PageGrid.GUTTER.dp, BUTTONS_TOP.dp), horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    fun Modifier.button(which: HeroButton) = focusRequester(buttons.getValue(which))
                        .onFocusChanged {
                            if (it.isFocused) {
                                zone = GamesZone.BUTTONS
                                button = which
                            }
                        }
                        .nudge(first = which == shownButtons.first(), last = which == shownButtons.last())
                    ActionPill(stringResource(if (hasSave) R.string.games_continue else R.string.games_play), Icons.play,
                        onClick = { onStart(GameStart(subject, if (hasSave) StartFrom.Left else StartFrom.Beginning)) },
                        modifier = Modifier.button(HeroButton.PLAY), primary = true)
                    if (hasSlots) {
                        ActionPill(stringResource(R.string.games_saves), Icons.save, onClick = { partidas = subject },
                            modifier = Modifier.button(HeroButton.SAVES))
                    }
                    if (hasSave) {
                        ActionPill(stringResource(R.string.games_from_start), Icons.restart,
                            onClick = { onStart(GameStart(subject, StartFrom.Beginning)) }, modifier = Modifier.button(HeroButton.RESTART))
                    }
                    ActionPill(stringResource(R.string.games_delete), Icons.trash, onClick = { askDelete(subject) },
                        modifier = Modifier.button(HeroButton.DELETE))
                    // Nocte's loading mark while the game is prepared (its core on its way), past its first 400 ms
                    LoadingMark(starting == subject.key, size = MarkSize.SMALL)
                }
            }
            // The folder's first reading: the kit's loader where the shelves come, under Juegos' name
            else -> PageLoading(true)
        }

        // The shelves' window, under the buttons: only the shelves round the focus are composed, each in its place. Those
        // a deletion leaves empty fade away, and those after them move into their places as the shelves glide. Each is a
        // keyed group of one loop with no condition round it, so a shelf whose place changed keeps its state and glides there
        Box(Modifier
            .fillMaxWidth()
            .offset(y = ROWS_CLIP.dp)
            .height((PageGrid.H - ROWS_CLIP).dp)
            .clipToBounds()) {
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
                        .offset(y = (ROWS_TOP - ROWS_CLIP + index * GAMES_ROW).dp)
                        .graphicsLayer { translationY = ((slot.value - index) * GAMES_ROW - scroll.value).dp.toPx() }) {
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

        // The rail and the clock's corner are the root's: Juegos marks its place (TopButtons) and puts the pad's battery
        // under the clock's box at the right, as a third line of the corner
        val pad = data.pads.firstOrNull()
        TopButtons(Modifier, topButtons, canFocus = { true },
            onPlace = { place -> onPlace(place) },
            onFocused = {
                zone = GamesZone.TOP
                topAt = it
            },
            onLeft = { CapsuleKeys.reach() },
            onDown = { fromTop() }, current = Place.GAMES)
        pad?.let {
            Box(Modifier.align(Alignment.TopEnd).padding(end = PageGrid.RIGHT.dp, top = PageGrid.CLOCK_BOTTOM.dp)) { PadPart(it) }
        }
        // Down or Back from the music's capsule come back to the buttons; Right from its pause goes on to Buscar
        val down: () -> Boolean = remember { { fromTop() } }
        val toButtons: () -> Boolean = remember { { runCatching { topButtons[0].requestFocus() }.getOrDefault(false) } }
        DisposableEffect(covered) {
            if (!covered) {
                CapsuleKeys.down = down
                CapsuleKeys.quick = toButtons
            }
            onDispose {
                if (CapsuleKeys.down === down) CapsuleKeys.down = null
                if (CapsuleKeys.quick === toButtons) CapsuleKeys.quick = null
            }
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
            val choices = listOfNotNull(DialogChoice(stringResource(R.string.games_delete_cancel)),
                DialogChoice(stringResource(R.string.games_delete), danger = true),
                DialogChoice(stringResource(R.string.games_delete_with_saves), danger = true).takeIf { ask.saves })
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

/**
 * Juegos' canvas, a library's: the theme's wallpaper ([WallpaperGround], look.md's glass law: a system screen's canvas),
 * washed with the focused game's colour ([Frost]'s tone), its colours without its pixels, fading from one game's to the
 * next as the glass's do. Since cristal honesto (29 December 2026) nothing is blurred: the frost's soft copy is gone. One
 * picture and a wash drawn, nothing computed a frame.
 */
@Composable
private fun SoftArt() {
    WallpaperGround()
    val frost = LocalFrost.current ?: return
    Spacer(Modifier.fillMaxSize().drawBehind {
        val now = frost.now
        val before = frost.before
        val mix = frost.mix
        before?.let { drawRect(it, alpha = GAME_WASH * if (now == null) 1f - mix else 1f) }
        now?.let { drawRect(it, alpha = GAME_WASH * mix) }
    })
}

/** How much of the focused game's colour washes the wallpaper. */
private const val GAME_WASH = .34f

/**
 * The game in the spotlight, as Inicio tells a title: its console (and a free game's mark) over its name, who made it or
 * its versions; under them where it was left and how to pause, while its console's emulator comes how far it is, or why it
 * could not start.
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
    val note = when {
        problem?.first == game.key -> when (problem.second) {
            PlayProblem.CORE_OFFLINE -> stringResource(R.string.games_core_offline, system?.name.orEmpty())
            PlayProblem.CORE_BROKEN, PlayProblem.NO_CORE -> stringResource(R.string.games_core_broken, system?.name.orEmpty())
            PlayProblem.NO_ACCESS -> stringResource(R.string.games_no_access_title)
            PlayProblem.NO_FILE -> stringResource(R.string.games_no_file, game.title)
            PlayProblem.NOT_OFFERED -> stringResource(R.string.games_not_offered, system?.name.orEmpty())
        }
        coreState is CoreState.Downloading && (starting == game.key || starting == null) -> if (coreState.progress < 0f) {
            stringResource(R.string.games_core_fetching_start, system?.name.orEmpty())
        } else stringResource(R.string.games_core_fetching, system?.name.orEmpty(), (coreState.progress * 100).roundToInt())
        starting == game.key -> stringResource(R.string.games_opening)
        else -> {
            val left = data.played[game.key]
            val where = if (left != null) stringResource(R.string.games_saved_when, spokenWhen(context, left))
                else stringResource(R.string.games_not_started)
            where + " · " + stringResource(R.string.games_pause_hint)
        }
    }
    return SpotText(game.key, game.title, eyebrow = eyebrow, line = line, note = note)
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
                val cover = remember(game.key) { MadeCover(null, null, game.key) }
                ShelfCard(GAME, game.title, null, onClick = { onClick(game) }, onLongClick = { onLongClick(game) },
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
                    GameScreen(picture, GAME, Systems.BY_KEY[game.system]?.name, cover)
                }
            }
        }
    }
}

/**
 * A game's screen on its card ([shape]): its [picture] whole, as a console's library shows its games; with none, the game's
 * own cover in the kit's tones (MadeCoverArt, picked by the game, so a shelf of them is not one colour) with the pad's mark
 * and its console's name ([plate]) on it.
 */
@Composable
private fun BoxScope.GameScreen(picture: String?, shape: CardShape, plate: String?, cover: MadeCover?) {
    if (picture != null) {
        GamePicture(picture, shape.w, shape.h, Modifier.matchParentSize())
        return
    }
    cover?.let { MadeCoverArt(it, Modifier.matchParentSize()) }
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(if (plate != null) Icons.game else Icons.save, if (cover != null) Ink.mid else Look.Dark.quiet, 56.dp)
        plate?.let {
            Spacer(Modifier.height(Gaps.PIECES.dp))
            Caps(it, 20, if (cover != null) Ink.high else Look.Dark.meta)
        }
    }
}

/**
 * A game's picture whole in its screen, asked for at the screen's size. It fades in over the screen's dark as every
 * picture does (Coil's crossfade, NocteApp), at once from the memory cache.
 */
@Composable
private fun GamePicture(url: String, width: Int, height: Int, modifier: Modifier) {
    if (!Tuning.on("pictures")) return
    val context = LocalPlatformContext.current
    val request = remember(url, width, height) {
        ImageRequest.Builder(context).data(url).size(width, height).scale(Scale.FIT).build()
    }
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
}

/**
 * The pad under the clock's corner, drawn as the corner's weather is (its glyph, its gap, its type): the pad's mark and
 * "DualSense · 80 %", its name alone where Android does not know its battery.
 */
@Composable
internal fun PadPart(pad: Pad) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BarGlyph(Icons.game, 26.dp, Ink.high)
        Spacer(Modifier.width(PageGrid.LINE_GAP.dp))
        val text = pad.battery?.let { stringResource(R.string.games_pad_battery, pad.name, it) } ?: pad.name
        // No wider than the clock's box it stands under
        BasicText(text, style = Type.cornerWeather, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = PageGrid.CLOCK_W.dp))
    }
}

/**
 * Without All files access Juegos cannot read the folder: said plainly on glass (EmptyState) where its content starts,
 * under its name, with the way to Android's permission.
 */
@Composable
private fun NoAccess(focus: FocusRequester, onPermission: () -> Unit) {
    Column(Modifier.offset(PageGrid.GUTTER.dp, PageGrid.CONTENT_TOP.dp)) {
        EmptyState(stringResource(R.string.games_no_access_title), line = stringResource(R.string.games_no_access_note),
            icon = Icons.game)
        Spacer(Modifier.height(PageGrid.CONTENT_GAP.dp))
        ActionPill(stringResource(R.string.games_open_permission), Icons.gear, onClick = onPermission,
            modifier = Modifier.focusRequester(focus), primary = true)
    }
}

/**
 * Partidas: the game's saved moments on a sheet over the dimmed page (a title's page's card), each a picture of that
 * moment whole with when it was saved, the newest first. OK starts the game from it; Back closes.
 */
@Composable
private fun PartidasSheet(game: Game, list: List<ShownSlot>, onPick: (Saves.Slot) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val first = remember { FocusRequester() }
    val sheet = remember { FocusRequester() }
    val dim = remember { Animatable(0f) }
    val pivot = remember(density) { RowPivot(with(density) { DetailsCard.PAD_X.dp.toPx() }) }
    val rowState = rememberLazyListState()
    LaunchedEffect(Unit) {
        launch { dim.animateTo(1f, Motion.fade()) }
        awaitFrame()
        // On its first moment; on the sheet itself when none is left, so Back still closes it
        if (list.isEmpty() || runCatching { first.requestFocus() }.isFailure) runCatching { sheet.requestFocus() }
    }
    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            if (event.key != Key.Back) return@onPreviewKeyEvent event.key == Key.DirectionUp || event.key == Key.DirectionDown
            if (event.type == KeyEventType.KeyDown) onClose()
            true
        }
        .focusRequester(sheet)
        .focusable()) {
        Spacer(Modifier.fillMaxSize().stillDim { dim.value })
        StillMoment { MomentsFrame {
            Column(Modifier.padding(start = DetailsCard.PAD_X.dp, top = DetailsCard.PAD_TOP.dp, end = DetailsCard.PAD_X.dp)) {
                Caps(stringResource(R.string.games_saves_eyebrow), 20, EYEBROW_INK)
                Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
                BasicText(game.title, style = Type.sheetTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
                BasicText(stringResource(R.string.games_saves_note), style = Type.hint, maxLines = 1)
            }
            CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
                LightRow(state = rowState,
                    modifier = Modifier.fillMaxWidth().offset(y = MOMENTS_TOP.dp),
                    contentPadding = PaddingValues(start = DetailsCard.PAD_X.dp, end = DetailsCard.PAD_X.dp),
                    horizontalArrangement = Arrangement.spacedBy(MOMENT.gap.dp)) {
                    itemsIndexed(list, key = { _, shown -> shown.slot.state.path }) { index, shown ->
                        MomentTile(shown, context,
                            focus = (if (index == 0) Modifier.focusRequester(first) else Modifier),
                            modifier = Modifier.nudge(first = index == 0, last = index == list.lastIndex).liftedItem(),
                            onClick = { onPick(shown.slot) })
                    }
                }
            }
        } }
    }
}

/**
 * Partidas' sheet in the screen's middle, a still moment: the kit's one glass with the panels' corners over the screen
 * dimmed evenly. It comes as a sheet does, fading in from a little smaller (Menos animaciones: the fade alone).
 */
@Composable
private fun MomentsFrame(content: @Composable BoxScope.() -> Unit) {
    val opened = remember { Animatable(0f) }
    LaunchedEffect(Unit) { opened.animateTo(1f, Motion.fade()) }
    Box(Modifier
        .offset(DetailsCard.X.dp, ((PageGrid.H - SHEET_H) / 2).dp)
        .size(DetailsCard.W.dp, SHEET_H.dp)
        .graphicsLayer {
            val p = opened.value
            alpha = p
            val s = 1f - Motion.zoom(1f - Motion.SHEET_FROM) * (1f - p)
            scaleX = s
            scaleY = s
        }
        .glass(PANEL_RADIUS.dp)
        .clip(RoundedCornerShape(PANEL_RADIUS.dp)), content = content)
}

/**
 * A moment of Partidas, the kit's card ([ShelfCard], [CardShape.MOMENT]): its picture whole in the game's screen (the save's
 * mark without one), its name (automatic or by hand) and when it was saved.
 */
@Composable
private fun MomentTile(shown: ShownSlot, context: Context, focus: Modifier, modifier: Modifier, onClick: () -> Unit) {
    ShelfCard(MOMENT, slotName(context, shown.slot), spokenWhen(context, shown.slot.at), onClick = onClick, modifier = modifier,
        card = focus) {
        GameScreen(shown.picture, MOMENT, null, null)
    }
}
