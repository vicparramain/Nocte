package com.nocte.tv.ui

import android.content.Context
import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.apps.AppTile
import com.nocte.tv.apps.TvListings
import com.nocte.tv.games.Game
import com.nocte.tv.games.GameStart
import com.nocte.tv.games.StartFrom
import com.nocte.tv.games.Systems
import com.nocte.tv.jellyfin.AppCard
import com.nocte.tv.jellyfin.Copies
import com.nocte.tv.jellyfin.ElsewhereMark
import com.nocte.tv.jellyfin.EndMarks
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.TitleMarks
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Reminders
import com.nocte.tv.live.episodeId
import com.nocte.tv.music.Artist
import com.nocte.tv.music.Collection
import com.nocte.tv.music.CollectionKind
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.MusicSaved
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.Song
import com.nocte.tv.music.Station
import com.nocte.tv.player.PickedCopy
import com.nocte.tv.services.Elsewhere
import com.nocte.tv.services.MyListDates
import com.nocte.tv.services.PutAside
import com.nocte.tv.services.Ratings
import com.nocte.tv.services.SavedTitle
import com.nocte.tv.services.SavedTitles
import com.nocte.tv.services.Services
import com.nocte.tv.services.Whereabouts
import com.nocte.tv.ui.look.Settles
import com.nocte.tv.ui.look.rememberSettling
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.ui.look.FootNote
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Menu
import com.nocte.tv.ui.look.MenuLine
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.StillMoment
import kotlinx.coroutines.android.awaitFrame

/** How long a note stays, and one that says what OK takes back: time to read it and to answer. */
private const val NOTE_HOLD_MS = 3200L
internal const val NOTE_LONG_MS = 5000L
/** The note's distance from the screen's foot, unless the screen under it asks for another (CardMenus.noteBottom). */
private const val NOTE_BOTTOM = PageGrid.BOTTOM

/** A line of a card's menu (Kodyfin's item menu; spec: Item menu), in the order a menu lists them. */
internal enum class Choice {
    RESUME, PLAY, RESTART,
    /** Elegir versión: a film of Jellyfin's in several copies (Copies), picked before it plays. */
    VERSION,
    PAGE, SERIES, WATCH_ON, CONTINUE_ON, TRAILER, ADD_TO_LIST, REMOVE_FROM_LIST, MARK_WATCHED,
    MARK_UNWATCHED,
    /** Valorar: a film's or a series' of Jellyfin's, the page's three ratings a step after it ([PageMarks]). */
    RATE,
    HIDE_FROM_CONTINUE, HIDE_SERVICE_CARD,
    /** A title of the household's services: Ya la he visto (to the Trakt account's history too) and No me interesa. */
    SEEN_IT, NOT_INTERESTED,
    OPEN_APP, MOVE_APP, REMOVE_APP, SORT_APPS,
    /** Próximamente's: Avísame when what comes of the series reaches Nocte (live/Reminders.kt), or Quitar aviso. */
    REMIND, UNREMIND,
    /** A game of Juegos': Continuar (Jugar, never left), Desde el principio, Partidas and Eliminar de la tele. */
    GAME_CONTINUE, GAME_PLAY, GAME_RESTART, GAME_SAVES, GAME_DELETE,
    /** A card of Música's: Abrir its page (an album, a playlist, an artist, a podcast), Escuchar a live station. */
    MUSIC_OPEN, MUSIC_LISTEN,
    /** A widget of the desktop's (DeskWidgets.kt): the music's own first, where the widget is too small to draw its keys. */
    WIDGET_PAUSE, WIDGET_PREVIOUS, WIDGET_NEXT, WIDGET_STOP, WIDGET_CHANGE, WIDGET_MOVE, WIDGET_SIZE, WIDGET_ADD, WIDGET_REMOVE;

    /**
     * It takes something away: in the danger's red, as stage 1's boards draw it (Quitar de Seguir viendo). Mi lista's and
     * a reminder's are switches, on or off, and keep a line's own tones (the board's menu).
     */
    val takesAway: Boolean get() = this == HIDE_FROM_CONTINUE || this == HIDE_SERVICE_CARD || this == REMOVE_APP || this == GAME_DELETE ||
        this == WIDGET_REMOVE

}

/** Where a card's menu opens, for what it offers there. */
internal enum class MenuAt {
    /** A row of Inicio or of a page, a grid, someone's Para ver. */
    ROW,
    /** Seguir viendo: playing goes on from where it was, and the card can be taken off. */
    CONTINUE,
    /** A series' own page: its episodes need no Ir a la serie. */
    SERIES_PAGE,
    /** Mi lista: everything there is in it, and nothing is a suggestion to put aside. */
    MY_LIST,
}

/**
 * What each card's menu offers (Kodyfin's item menu; spec: Item menu):
 *
 * - a film of Jellyfin's: Reproducir, or Reanudar and Desde el principio where it has a resume point; Elegir versión where
 *   it is in several copies ([versions]); Ver ficha; Añadir a, or Quitar de, Mi lista; Marcar como vista or no vista;
 *   Valorar ([rate]); in Seguir viendo, Quitar de Seguir viendo;
 * - a series: Ver ficha, Mi lista, Marcar la serie como vista or no vista, Valorar;
 * - an episode: its playing, Ir a la serie (not on the series' own page), Marcar como visto or no visto, and in
 *   Seguir viendo Quitar de Seguir viendo;
 * - a title of the household's services: Ver en <servicio> (as OK), Mi lista (kept on the device), Ya la he visto (never
 *   suggested again, and to the Trakt account's history while one is connected, as Kodyfin's) and No me interesa (not in
 *   Mi lista, where nothing is a suggestion);
 * - a service's card in Seguir viendo: Seguir en <servicio> (as OK) and Ocultar de Seguir viendo;
 * - an app of Inicio's row: Abrir, Mover, Quitar de Inicio (never the Play Store) and Ordenar en Ajustes;
 * - a series of Próximamente ([reminded] not null): Avísame, or Quitar aviso, after Ver ficha;
 * - a game of Juegos: Continuar or Jugar, Desde el principio, Partidas and Eliminar de la tele ([game]);
 * - a widget of the desktop's: Sonando's Pausa and Siguiente while something is on, then Cambiar, Mover, Tamaño, Añadir widget and Quitar (DeskWidgets.kt);
 * - a card of Música's (an album, a playlist, an artist, a live station, a podcast): Abrir or Escuchar, and Mi lista, kept
 *   on the device ([music]).
 *
 * Ver tráiler ([trailer]: where Nocte can open one) follows Ver ficha on a film or a series (Avísame first where it is
 * offered), and Ver en <servicio> on a service's title; never on an episode, nor on Seguir viendo's card of a service.
 * Valorar ([rate]: a title of Jellyfin's) follows the watched mark, as on the page (the household, 29 December 2026: a film
 * rated without opening its page); its three ratings come a step after it, the page's own.
 */
internal object CardChoices {
    fun of(title: Title, at: MenuAt, favourite: Boolean, played: Boolean, saved: Boolean, resumable: Boolean,
           reminded: Boolean? = null, trailer: Boolean = false, versions: Boolean = false, rate: Boolean = false): List<Choice> {
        val trailers = Choice.TRAILER.takeIf { trailer && (title.kind == Kind.MOVIE || title.kind == Kind.SERIES) }
        // A service's card of Seguir viendo, from its app's Watch Next: going on there, or out of the row
        if (title.special is AppCard) return listOf(Choice.CONTINUE_ON, Choice.HIDE_SERVICE_CARD)
        if (title.elsewhere != null) {
            return if (at == MenuAt.CONTINUE) listOf(Choice.CONTINUE_ON, Choice.HIDE_SERVICE_CARD)
                else listOfNotNull(Choice.WATCH_ON, trailers, if (saved) Choice.REMOVE_FROM_LIST else Choice.ADD_TO_LIST,
                    Choice.SEEN_IT, Choice.NOT_INTERESTED.takeIf { at != MenuAt.MY_LIST })
        }
        val playing = if (resumable) listOf(Choice.RESUME, Choice.RESTART) else listOf(Choice.PLAY)
        val list = if (favourite) Choice.REMOVE_FROM_LIST else Choice.ADD_TO_LIST
        val mark = if (played) Choice.MARK_UNWATCHED else Choice.MARK_WATCHED
        val hide = Choice.HIDE_FROM_CONTINUE.takeIf { at == MenuAt.CONTINUE }
        return when (title.kind) {
            Kind.SERIES -> listOfNotNull(Choice.PAGE, reminded?.let { if (it) Choice.UNREMIND else Choice.REMIND }, trailers,
                list, mark, Choice.RATE.takeIf { rate })
            Kind.EPISODE -> playing + listOfNotNull(Choice.SERIES.takeIf { at != MenuAt.SERIES_PAGE && title.seriesId != null },
                mark, hide)
            // Elegir versión after the playing, as another way of playing (Kodyfin's had it after Ver tráiler)
            else -> playing + listOfNotNull(Choice.VERSION.takeIf { versions && title.kind == Kind.MOVIE }, Choice.PAGE, trailers,
                list, mark, Choice.RATE.takeIf { rate && title.kind == Kind.MOVIE }, hide)
        }
    }

    /** A widget of the desktop's: another in its place while some are left ([others]), Mover, its size, another beside it, Quitar. Sonando's, while it has a [song]: its pause, and the [next] one, first. */
    fun widget(others: Boolean, moves: Boolean, song: Boolean = false, tracks: Boolean = false): List<Choice> = listOfNotNull(
        Choice.WIDGET_PAUSE.takeIf { song }, Choice.WIDGET_PREVIOUS.takeIf { song && tracks }, Choice.WIDGET_NEXT.takeIf { song && tracks }, Choice.WIDGET_STOP.takeIf { song },
        Choice.WIDGET_CHANGE.takeIf { others }, Choice.WIDGET_MOVE.takeIf { moves }, Choice.WIDGET_SIZE,
        Choice.WIDGET_ADD.takeIf { others }, Choice.WIDGET_REMOVE)

    fun app(moves: Boolean = true): List<Choice> =
        listOfNotNull(Choice.OPEN_APP, Choice.MOVE_APP.takeIf { moves }, Choice.REMOVE_APP, Choice.SORT_APPS)

    /**
     * A game of Juegos (Kodyfin's game menu): Continuar where it was left ([saved]), else Jugar; Desde el principio where
     * it was left; Partidas where it keeps [moments]; Eliminar de la tele, last.
     */
    fun game(saved: Boolean, moments: Boolean): List<Choice> = listOfNotNull(
        if (saved) Choice.GAME_CONTINUE else Choice.GAME_PLAY, Choice.GAME_RESTART.takeIf { saved },
        Choice.GAME_SAVES.takeIf { moments }, Choice.GAME_DELETE)

    /** A card of Música's: what OK does (Escuchar a [station], Abrir anything else), then into or out of Mi lista ([saved]). */
    fun music(station: Boolean, saved: Boolean): List<Choice> =
        listOf(if (station) Choice.MUSIC_LISTEN else Choice.MUSIC_OPEN, if (saved) Choice.REMOVE_FROM_LIST else Choice.ADD_TO_LIST)
}

/**
 * A card's menu on show: the line under its heading, the heading, its lines ([focusAt] focused as it opens), and the way
 * back to the card; [back], where Back goes a step back instead (Elegir versión's second step, to the versions; Valorar's,
 * to the card's menu); [note], a quiet line of help at its foot (Valorar's: where a rating goes).
 */
internal class CardMenu(val eyebrow: String, val title: String, items: List<MenuItem>, val focusBack: () -> Unit,
                        val focusAt: Int = 0, val back: (() -> Unit)? = null, val note: String? = null) {
    /** Its lines as they read now: one may say more once what it tells has been read (Valorar's rating given). */
    var items by mutableStateOf(items)
    /** A line was picked: it closes for that, not for Back. */
    var picked = false
}

/**
 * A line of a card's menu: its [label], a quiet word that says more of it ([hint]: «vuelve si la sigues»), its [icon] where
 * it is not its [choice]'s own, and what it is now ([value]: the rating given).
 */
internal class MenuItem(val choice: Choice, val label: String, val hint: String? = null, val icon: ImageVector? = null,
                        val value: String? = null, val act: () -> Unit)

/**
 * What each action shows before its words (look.md 5: an action says what it does with an icon and a word), the same
 * as the page's own button for it: Mi lista's bookmark, Vista's tick on its disc, Elegir versión's layers, Avísame's bell.
 */
internal fun Choice.icon(): ImageVector = when (this) {
    Choice.RESUME, Choice.PLAY, Choice.WATCH_ON, Choice.CONTINUE_ON, Choice.GAME_CONTINUE, Choice.GAME_PLAY, Choice.MUSIC_LISTEN -> Icons.play
    Choice.RESTART, Choice.GAME_RESTART -> Icons.restart
    Choice.VERSION -> Icons.layers
    Choice.PAGE, Choice.MUSIC_OPEN -> Icons.info
    Choice.SERIES -> Icons.tv
    Choice.TRAILER -> Icons.clap
    // Mi lista either way (Brisa's board 22), as its button on a title's page: never a heart, which is Valorar's
    Choice.ADD_TO_LIST, Choice.REMOVE_FROM_LIST -> Icons.bookmark
    Choice.MARK_WATCHED, Choice.SEEN_IT -> Icons.seen
    Choice.MARK_UNWATCHED -> Icons.eye
    Choice.RATE -> RatingIcons.of(Ratings.NONE)
    Choice.HIDE_FROM_CONTINUE, Choice.HIDE_SERVICE_CARD, Choice.NOT_INTERESTED, Choice.UNREMIND -> Icons.close
    Choice.OPEN_APP -> Icons.exit
    Choice.MOVE_APP, Choice.WIDGET_MOVE -> Icons.reorder
    Choice.WIDGET_PAUSE -> Icons.pause
    Choice.WIDGET_PREVIOUS -> MusicIcons.previous
    Choice.WIDGET_NEXT -> Icons.skip
    Choice.WIDGET_STOP -> MusicIcons.stop
    Choice.WIDGET_CHANGE -> Icons.sync
    Choice.WIDGET_SIZE -> Icons.layers
    Choice.WIDGET_ADD -> Icons.plus
    Choice.REMOVE_APP, Choice.GAME_DELETE, Choice.WIDGET_REMOVE -> Icons.trash
    Choice.SORT_APPS -> Icons.sort
    Choice.REMIND -> Icons.bell
    Choice.GAME_SAVES -> Icons.save
}

/** A screen's own ways for its cards' menus: a title's page, playing from a point, a service's app on a title. */
internal class CardActions(val open: (Title) -> Unit, val play: (UUID, Int) -> Unit,
                           val outside: (ElsewhereMark, String) -> Unit)

/**
 * Something said at the screen's foot ([CardMenus.say]): its words, its icon, how long it stays, and what takes back what
 * it tells ([undo]), where something does: the note then says OK does.
 */
internal class Said(val text: String, val icon: ImageVector, val holdMs: Long, val undo: (() -> Unit)?)

/**
 * The cards' menus, app-wide (MainActivity's, and the shots' stage): the one on show, drawn over every screen by
 * [CardMenuHost], and the app's one note at the screen's foot ([say]), whoever says it: a mark Jellyfin refused, a title
 * put in Mi lista, a reminder set, a plan made.
 */
@Stable
internal class CardMenus {
    /**
     * The menus' way in for the focus, and whether the menu on show holds it: one on show without it (something under
     * it took it, or it found none as it came) gets it back with the next key, Back then closing it (MainActivity).
     */
    val focus = FocusRequester()
    var focused = false
    var shown by mutableStateOf<CardMenu?>(null)
        private set
    /** The note on show; none once it has gone. */
    var note by mutableStateOf<Said?>(null)
        private set
    /**
     * The note's distance from the screen's foot (dp), for a screen whose rows reach lower than the note's usual place (the
     * guide's: it takes its own hint's place), set while that screen shows; null for the usual one.
     */
    var noteBottom by mutableStateOf<Int?>(null)
    /** What opens a title's trailer (MainActivity's): a menu offers Ver tráiler only where there is one. */
    var trailer: ((Title) -> Unit)? = null

    fun show(menu: CardMenu) {
        shown = menu
    }

    fun closed(menu: CardMenu) {
        if (shown === menu) shown = null
    }

    /** What a pick asked to follow the menu on show once it has gone (Elegir versión's next step), with that menu. */
    private var following: Pair<CardMenu, () -> Unit>? = null

    /** [next] once the menu on show has faded out, the focus back on its card meanwhile ([gone]). */
    fun follow(next: () -> Unit) {
        following = shown?.let { it to next }
    }

    /**
     * [menu] has faded out: the focus back where it was, then what a pick in it asked to follow ([follow]), else Back's
     * step back ([CardMenu.back]). The focus goes back even where a step follows: its focused line leaving with nothing
     * to take its place, Compose gave the focus to the screen's topmost piece, so Inicio's spotlight and rows moved under
     * the next step and the focus came back to the wrong row after it (the shots, 29 December 2026).
     */
    fun gone(menu: CardMenu) {
        closed(menu)
        val next = following?.takeIf { it.first === menu }?.second
        if (following?.first === menu) following = null
        val back = menu.back
        menu.focusBack()
        when {
            next != null -> next()
            !menu.picked && back != null -> back()
        }
    }

    /**
     * [text] said at the screen's foot, with its [icon], gone by itself after [holdMs]. [undo], what takes back what it
     * tells: the note then says so, and OK, the very next key, does it ([takes]).
     */
    fun say(text: String, icon: ImageVector = Icons.info, holdMs: Long = NOTE_HOLD_MS, undo: (() -> Unit)? = null) {
        note = Said(text, icon, if (undo == null) holdMs else maxOf(holdMs, NOTE_LONG_MS), undo)
    }

    /** [said] has had its time: it goes, unless another has taken its place. */
    fun quiet(said: Said) {
        if (note === said) note = null
    }

    /** The key that took something back, until it is let go: its repeats and its release are nobody's. */
    private var taken = 0

    /**
     * A key before any screen takes it (MainActivity's keys, the shots' stage's): true where the note takes it. A note never
     * has the focus, so while one that can be taken back shows, OK takes it back ([Said.undo]); any other key of the pad lets
     * it go at once and does its own, so an OK after a move is the card's again. A menu on show keeps its keys.
     */
    fun takes(event: KeyEvent): Boolean {
        if (taken != 0 && event.keyCode == taken) {
            if (event.action == KeyEvent.ACTION_UP) taken = 0
            return true
        }
        val undo = note?.undo ?: return false
        if (shown != null || event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) return false
        if (event.keyCode !in NOTE_KEYS && event.keyCode !in OK_KEYS) return false
        note = null
        if (event.keyCode !in OK_KEYS) return false
        taken = event.keyCode
        Out.i("menu: the note's taken back")
        undo()
        return true
    }

    private companion object {
        /** OK, as the remote, a keyboard and a pad send it, and the keys that move on from a note. */
        val OK_KEYS = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A)
        val NOTE_KEYS = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BACK)
    }
}

internal val LocalCardMenus = staticCompositionLocalOf { CardMenus() }

/**
 * A title's menu, opened by OK held on its card ([at] where): its heading (an episode's own name), its line under it
 * ("Película · 2024 · 1 h 58 min", an episode's series) and what [CardChoices] offers, each mark as this device last
 * set it ([Marked]); Valorar's icon and word the rating given once read ([CardRating]). [focusBack] gives the focus back
 * to the card as it closes; [focusOn], the line focused as it opens (Valorar's, back from its step).
 */
internal fun CardMenus.title(context: Context, title: Title, at: MenuAt, actions: CardActions, focusBack: () -> Unit,
                             focusOn: Choice? = null) {
    val mark = title.elsewhere
    val favourite = Marked.favourite(title.id, title.favourite || (at == MenuAt.MY_LIST && mark == null))
    val marked = Marked.played(title.id)
    // As the card shows it: a film watched in another copy is watched ([Seen])
    val played = Seen.of(title)
    // A mark set here cleared the resume point in Jellyfin
    val resumable = marked == null && title.progress != null && title.resumeSeconds > 0
    val saved = mark != null && (Marked.saved(mark.ref) ?: SavedTitles.has(context, mark.ref))
    val trailer = this.trailer
    // What comes of a followed series (Próximamente's card): Avísame. Its alarm and notice are Directo's (live/Reminders.kt)
    if (title.coming != null) Reminders.load(context.applicationContext)
    val reminded = title.coming?.takeIf { mark == null }
        ?.let { Reminders.has(episodeId(title.id.toString(), it.season, it.episode)) }
    // A film of Jellyfin's in several copies, as the daily index knows them (Seen's groups, in memory): Elegir versión,
    // its copies read as the menu opens, so the pick finds them
    val several = title.kind == Kind.MOVIE && mark == null && Seen.copiesOf(title.id).size > 1
    val copies = if (several) readCopies(context, title) else null
    // Valorar, a title of Jellyfin's: its marks and the record read as the menu opens, as the end panel reads them
    val choices = CardChoices.of(title, at, favourite, played, saved, resumable, reminded, trailer = trailer != null,
        versions = several, rate = mark == null && title.special == null)
    val menus = this
    val rating = if (Choice.RATE in choices) CardRating(context, title, menus) else null
    val place = ListPlace()
    val items = choices.map { choice ->
        MenuItem(choice, label(context, choice, title), hint(context, choice)) {
            when (choice) {
                Choice.RESUME -> actions.play(title.id, title.resumeSeconds)
                Choice.PLAY, Choice.RESTART -> actions.play(title.id, 0)
                // Once this menu has gone: its resume point is any copy's, unless a mark set here cleared it
                Choice.VERSION -> copies?.let { read ->
                    follow { versions(context, title, read, resumable = marked == null, actions.play, focusBack) }
                }
                Choice.PAGE -> actions.open(title)
                Choice.SERIES -> seriesOf(title)?.let(actions.open)
                Choice.WATCH_ON, Choice.CONTINUE_ON -> when (val app = title.special) {
                    // In its app, where it was left (Inicio's OK)
                    is AppCard -> if (!TvListings.open(context, app.packageName, app.intent)) {
                        Out.i("menu: ${app.service}'s app did not open")
                    }
                    else -> mark?.let { actions.outside(it, title.name) }
                }
                Choice.ADD_TO_LIST, Choice.REMOVE_FROM_LIST -> {
                    fun keep(on: Boolean) =
                        if (mark != null) saveOutside(context, title, mark, on, place) else markFavourite(context, menus, title, on, place)
                    val on = choice == Choice.ADD_TO_LIST
                    keep(on)
                    say(context.getString(if (on) R.string.list_added else R.string.list_taken), Icons.bookmark) { keep(!on) }
                }
                Choice.MARK_WATCHED -> markPlayed(context, menus, title, true)
                Choice.MARK_UNWATCHED -> markPlayed(context, menus, title, false)
                // Once this menu has gone: the three ratings, Back back to this menu on Valorar
                Choice.RATE -> rating?.let { read ->
                    follow {
                        rate(context, title, read, focusBack,
                            again = { menus.title(context, title, at, actions, focusBack, focusOn = Choice.RATE) })
                    }
                }
                Choice.HIDE_FROM_CONTINUE, Choice.HIDE_SERVICE_CARD -> ContinueHidden.hide(context, title)
                Choice.NOT_INTERESTED -> mark?.let { PutAside.add(context, it.ref) }
                Choice.SEEN_IT -> mark?.let { seenIt(context, menus, title, it) }
                Choice.TRAILER -> trailer?.invoke(title)
                Choice.REMIND, Choice.UNREMIND -> if (Reminders.toggleEpisode(context, title)) {
                    say(context.getString(R.string.reminder_episode_set), Icons.bell) { Reminders.toggleEpisode(context, title) }
                }
                else -> Unit
            }
        }
    }.map { item -> if (item.choice == Choice.RATE) rateLine(context, null, item.act) else item }
    Out.i("menu: a ${if (mark != null || title.special is AppCard) "service's" else title.kind.name.lowercase()} card's, " +
        "${items.size} choices")
    val menu = CardMenu(eyebrowOf(context, title), headingOf(context, title), items, focusBack,
        focusAt = focusOn?.let { on -> items.indexOfFirst { it.choice == on } }?.takeIf { it >= 0 } ?: 0)
    show(menu)
    // Valorar says the rating given as it comes, in place: the same line, its icon and its word
    rating?.let { read ->
        ratingWaits.launch {
            if (runCatching { withTimeout(RATING_WAIT_MS) { read.read.await() } }.isFailure || shown !== menu) return@launch
            menu.items = menu.items.map { item -> if (item.choice == Choice.RATE) rateLine(context, read.given(), item.act) else item }
        }
    }
}

/**
 * An app's menu on Inicio's row (spec: Inicio, the apps' row): "APLICACIÓN · 3 DE 6 EN INICIO" over its name, and
 * Abrir, Mover (along the dock, in the hand: [onMove]; none in Buscar, away from it), Quitar de Inicio ([onRemove]; it stays installed) and Ordenar en Ajustes ([onSort], Ajustes on Aplicaciones).
 */
internal fun CardMenus.app(context: Context, app: AppTile, index: Int, count: Int, onRemove: () -> Unit, onMove: (() -> Unit)? = null,
                           onSort: () -> Unit, focusBack: () -> Unit) {
    val items = CardChoices.app(moves = onMove != null && count > 1).map { choice ->
        MenuItem(choice, label(context, choice, null), hint(context, choice)) {
            when (choice) {
                Choice.OPEN_APP -> AppCatalog.openOut(context, app.packageName)
                Choice.MOVE_APP -> onMove?.let(::follow)
                Choice.REMOVE_APP -> onRemove()
                Choice.SORT_APPS -> onSort()
                else -> Unit
            }
        }
    }
    Out.i("menu: an app's, ${items.size} choices")
    show(CardMenu(context.getString(R.string.apps_menu_sub, index + 1, count), app.label, items, focusBack))
}

/** OK held on a place of the dock: Abrir, and Mover among the others, in the hand. */
internal fun CardMenus.place(context: Context, place: Place, onOpen: () -> Unit, onMove: () -> Unit, focusBack: () -> Unit) =
    show(CardMenu(context.getString(R.string.home_menu), context.getString(place.label), listOf(
        MenuItem(Choice.OPEN_APP, label(context, Choice.OPEN_APP, null)) { follow(onOpen) },
        MenuItem(Choice.MOVE_APP, label(context, Choice.MOVE_APP, null)) { follow(onMove) }), focusBack))

/**
 * A game's menu in Juegos (Kodyfin's): its console over its name, then [CardChoices.game]'s lines. Playing goes through
 * Juegos' own start ([onStart]), Partidas opens its sheet ([onSaves]) and Eliminar de la tele its confirmation ([onDelete]).
 */
internal fun CardMenus.game(context: Context, game: Game, saved: Boolean, moments: Boolean, onStart: (GameStart) -> Unit,
                            onSaves: () -> Unit, onDelete: () -> Unit, focusBack: () -> Unit) {
    val items = CardChoices.game(saved, moments).map { choice ->
        MenuItem(choice, label(context, choice, null), hint(context, choice)) {
            when (choice) {
                Choice.GAME_CONTINUE -> onStart(GameStart(game, StartFrom.Left))
                Choice.GAME_PLAY, Choice.GAME_RESTART -> onStart(GameStart(game, StartFrom.Beginning))
                Choice.GAME_SAVES -> onSaves()
                Choice.GAME_DELETE -> onDelete()
                else -> Unit
            }
        }
    }
    Out.i("menu: a game's, ${items.size} choices")
    show(CardMenu(Systems.BY_KEY[game.system]?.name.orEmpty(), game.title, items, focusBack))
}

/**
 * A card of Música's menu (an album, a playlist, an artist, a live station, a podcast; never a song, whose Me gusta is
 * YouTube Music's own), opened by OK held on it: its kind over its name, then what OK does ([open]: Abrir, or Escuchar for
 * a station) and Añadir a or Quitar de Mi lista, kept on the device (music/MusicSaved.kt: nothing goes to YouTube Music,
 * Apple or Jellyfin), and [last] at its end (the desktop's plate: [resumeOff]). What OK does follows once the menu has gone, as the page or Sonando ahora it opens takes the focus.
 */
internal fun CardMenus.music(context: Context, item: MusicItem, open: () -> Unit, focusBack: () -> Unit, last: MenuItem? = null) {
    if (!MusicSaved.savable(item)) return
    val items = CardChoices.music(station = item is Station, saved = MusicSaved.has(item)).map { choice ->
        MenuItem(choice, label(context, choice, null), hint(context, choice)) {
            when (choice) {
                Choice.ADD_TO_LIST, Choice.REMOVE_FROM_LIST -> {
                    val on = choice == Choice.ADD_TO_LIST
                    MusicSaved.save(context, item, on)
                    say(context.getString(if (on) R.string.list_music_added else R.string.list_music_taken), Icons.bookmark) {
                        MusicSaved.save(context, item, !on)
                    }
                }
                else -> follow(open)
            }
        }
    }
    Out.i("menu: a music card's, ${items.size} choices")
    show(CardMenu(musicKind(context, item), item.title, items + listOfNotNull(last), focusBack))
}

/** Quitar de «Sigue donde estabas»: a plate of music's, a channel's or a game's ([part]), until the household plays there again. */
internal fun resumeOff(context: Context, part: String) = MenuItem(Choice.HIDE_FROM_CONTINUE, context.getString(R.string.menu_hide_resume),
    context.getString(R.string.menu_hide_resume_hint)) { ContinueHidden.hidePart(context, part) }

/** What a card of Música is, as its hero and its menu say it: Álbum, Sencillo, Lista, Mix, Artista, Emisora, Pódcast. */
internal fun musicKind(context: Context, item: MusicItem): String = context.getString(when (item) {
    is Song -> R.string.music_song
    is Artist -> R.string.music_artist
    is Station -> R.string.radio_station
    is Podcast -> R.string.podcast_kind
    is com.nocte.tv.music.PodcastEpisode -> R.string.podcast_episode
    is Collection -> when (item.kind) {
        CollectionKind.ALBUM -> R.string.music_album
        CollectionKind.SINGLE -> R.string.music_single
        CollectionKind.MIX -> R.string.music_mix
        CollectionKind.PLAYLIST, CollectionKind.PODCAST -> R.string.music_playlist
    }
})

// ----- Valorar ---------------------------------------------------------------------------------------

/** Where a card's Valorar reads its title's marks, off the screen's thread. */
private val ratingReads = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * Where a card's Valorar waits for them: the screen's thread, as the menus show. Made at its first use, as the JVM tests of
 * this file's rules have no main thread to make it with.
 */
private val ratingWaits by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

/** How long Valorar waits for marks still on their way before it says they could not be read. */
private const val RATING_WAIT_MS = 5_000L

/** Where a card's Valorar reads a title's marks: Jellyfin (GET /Items/{itemId}, the end panel's read), or the shots'. */
internal object CardRatings {
    @Volatile
    private var invented: ((Title) -> TitleMarks)? = null

    /** The shots' household: each title's marks made by hand, Jellyfin never asked; null, Jellyfin's again. */
    fun standIn(marks: ((Title) -> TitleMarks)?) {
        invented = marks
    }

    suspend fun read(context: Context, title: Title): EndMarks = invented?.let { EndMarks(it(title), ended = false) }
        ?: (NocteApp.of(context).server() ?: throw IOException("no server configured")).endMarks(title.id)
}

/**
 * A film's or a series' Valorar from its card's menu, the page's own ([PageMarks]: its three ratings, its writes to
 * Jellyfin, Me encanta's favourite and Mi lista's date, the record, Trakt): Jellyfin's marks (a film's copies with theirs)
 * and the record's word on the title, read as the menu opens ([read]), as the end panel reads them. A refusal is said at
 * the screen's foot.
 */
private class CardRating(context: Context, title: Title, menus: CardMenus) {
    private val app = context.applicationContext
    val marks = PageMarks(app, title.id, title.kind == Kind.SERIES, refused = { menus.say(it, Icons.cloud) })
    val read: Deferred<Unit> = ratingReads.async {
        val record = runCatching { Ratings.read(app) }.getOrDefault(emptyMap())
        val known = CardRatings.read(app, title)
        withContext(Dispatchers.Main) {
            marks.take(known.marks, known.copies)
            marks.takeEntry(record[MyListDates.key(title.id.toString())])
        }
    }

    /** The rating given, once read; null before, or when there is none. */
    fun given(): String? = marks.rating.takeIf { marks.known && it != Ratings.NONE }
}

/** Valorar's line in a card's menu: its word, the rating [given] at its right, and that rating's icon (the thumb if none). */
private fun rateLine(context: Context, given: String?, act: () -> Unit): MenuItem =
    MenuItem(Choice.RATE, context.getString(R.string.mark_rate), icon = RatingIcons.of(given ?: Ratings.NONE),
        value = given?.let { context.getString(RatingIcons.label(it)) }, act = act)

/**
 * Valorar's step, once the card's menu has gone, the focus back on the card meanwhile ([CardMenus.gone]): the page's three
 * (Me encanta, Me gusta, No me gusta: [PageMarks.rateChoices]), under the title's name, the rating given said and
 * focused, picked again taken back, and at its foot where a rating goes (the end panel's line: Me encanta adds it to the
 * favourites). It shows as its marks come, at once when they have, within [RATING_WAIT_MS]; none read, the note says so.
 * Back goes back to the card's menu ([again]).
 */
private fun CardMenus.rate(context: Context, title: Title, rating: CardRating, focusBack: () -> Unit, again: () -> Unit) {
    ratingWaits.launch {
        runCatching { withTimeout(RATING_WAIT_MS) { rating.read.await() } }.exceptionOrNull()?.let { failed ->
            Out.failure("menu: the title's rating not read", failed)
            say(context.getString(R.string.rating_not_read), Icons.cloud)
            return@launch
        }
        val choices = rating.marks.rateChoices()
        val yours = context.getString(R.string.rate_yours)
        Out.i("menu: Valorar, ${rating.given() ?: "none"} given")
        show(CardMenu(headingOf(context, title), context.getString(R.string.mark_rate),
            choices.map { choice -> MenuItem(Choice.RATE, choice.label, icon = choice.icon, value = yours.takeIf { choice.on }) {
                choice.pick()
            } },
            focusBack, focusAt = choices.indexOfFirst { it.on }.takeIf { it >= 0 } ?: 1, back = again,
            note = context.getString(R.string.end_note)))
    }
}

// ----- Elegir versión ---------------------------------------------------------------------------------

/** The copies a card's menu offers Elegir versión for, read as the menu opens, off the screen's thread. */
private val versionReads = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** A film's copies with their media sources and marks (Server.filmCopies, one request), for its card's Elegir versión. */
private fun readCopies(context: Context, title: Title): Deferred<List<Copies.Copy>> {
    val app = context.applicationContext
    return versionReads.async {
        val server = NocteApp.of(app).server() ?: throw IOException("no server configured")
        server.filmCopies(title.id)
    }
}

/** How long a card's Elegir versión waits for copies still on their way before it says they could not be read. */
private const val VERSIONS_WAIT_MS = 5_000L

/**
 * A card's Elegir versión once its menu has gone: the copies read as the menu opened, at once when they have come. Still
 * on their way, the focus goes back to the card meanwhile, so no key is lost, and the versions show as they come, within
 * [VERSIONS_WAIT_MS]; none read, the note says so, the focus back on the card.
 */
private fun CardMenus.versions(context: Context, title: Title, read: Deferred<List<Copies.Copy>>, resumable: Boolean,
                               play: (UUID, Int) -> Unit, focusBack: () -> Unit) {
    val waiting = !read.isCompleted
    if (waiting) focusBack()
    // In place when they have come (Main.immediate on the screen's thread)
    versionWaits.launch {
        val outcome = runCatching { withTimeout(VERSIONS_WAIT_MS) { read.await() } }
        val copies = outcome.getOrNull().orEmpty()
        if (copies.isEmpty()) {
            outcome.exceptionOrNull()?.let { Out.failure("menu: the film's versions not read", it) }
            say(context.getString(R.string.version_not_read), Icons.cloud)
            if (!waiting) focusBack()
        } else versions(context, title, copies, resumable, play, focusBack)
    }
}

/**
 * Where a card's Elegir versión waits for its copies: the screen's thread, as the menus show. Made at its first use, as
 * the JVM tests of this file's rules have no main thread to make it with.
 */
private val versionWaits by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

/**
 * Elegir versión (Kodyfin's; a film page's button and a film's card menu): the film's name over it, its copies in
 * Versión's order with Copies' names ([Copies.versions]), [focusAt] focused (the copy picked, back from the next step). A
 * pick plays that copy as it is ([PickedCopy]) through the screen's own way of playing ([play]): from the start, or,
 * where the household left the film unfinished in a copy of its length, after Reanudar or Desde el principio, as the
 * page's buttons ([versionStart]); a copy of another cut says it starts from the beginning. Back closes it, the focus
 * back where it was ([focusBack]). Jellyfin hears nothing but the play.
 */
internal fun CardMenus.versions(context: Context, title: Title, copies: List<Copies.Copy>, resumable: Boolean,
                                play: (UUID, Int) -> Unit, focusBack: () -> Unit, focusAt: Int = 0) {
    val lines = Copies.versions(copies, resumable)
    val resuming = lines.any { it.resumeAt > 0 }
    val fromStart = context.getString(R.string.version_from_start)
    val items = lines.mapIndexed { index, line ->
        MenuItem(Choice.PLAY, line.name, hint = fromStart.takeIf { resuming && line.resumeAt == 0 }) {
            if (line.resumeAt > 0) {
                follow {
                    versionStart(context, title, line, play, focusBack,
                        back = { versions(context, title, copies, resumable, play, focusBack, focusAt = index) })
                }
            } else playCopy(line.id, 0, play)
        }
    }
    Out.i("menu: Elegir versión, ${lines.size} copies${if (resuming) ", left unfinished" else ""}")
    show(CardMenu(title.name, context.getString(R.string.version_choose), items, focusBack,
        focusAt = focusAt.coerceIn(0, (items.size - 1).coerceAtLeast(0))))
}

/**
 * Elegir versión's second step, for a copy the household can go on in: Reanudar en 1:34:10 or Desde el principio, as the
 * page's buttons, under the copy's name. Back goes back to the versions ([back]).
 */
private fun CardMenus.versionStart(context: Context, title: Title, line: Copies.Version, play: (UUID, Int) -> Unit,
                                   focusBack: () -> Unit, back: () -> Unit) {
    val items = listOf(
        MenuItem(Choice.RESUME, context.getString(R.string.resume_at, clockTime(line.resumeAt))) {
            playCopy(line.id, line.resumeAt, play)
        },
        MenuItem(Choice.RESTART, context.getString(R.string.restart)) { playCopy(line.id, 0, play) },
    )
    show(CardMenu(title.name, line.name, items, focusBack, back = back))
}

/** The copy picked plays as it is: noted for the play that follows at once ([PickedCopy]), then played the screen's way. */
private fun playCopy(id: UUID, startS: Int, play: (UUID, Int) -> Unit) {
    PickedCopy.pick(id)
    play(id, startS)
}

private fun label(context: Context, choice: Choice, title: Title?): String {
    val kind = title?.kind
    val service = title?.elsewhere?.serviceName ?: (title?.special as? AppCard)?.serviceName.orEmpty()
    return when (choice) {
        Choice.RESUME -> context.getString(R.string.resume)
        Choice.PLAY -> context.getString(R.string.play)
        Choice.RESTART -> context.getString(R.string.restart)
        Choice.VERSION -> context.getString(R.string.version_choose)
        Choice.PAGE -> context.getString(R.string.view_page)
        Choice.SERIES -> context.getString(R.string.menu_series)
        Choice.WATCH_ON -> context.getString(R.string.menu_watch_on, service)
        Choice.CONTINUE_ON -> context.getString(R.string.menu_continue_on, service)
        Choice.TRAILER -> context.getString(R.string.watch_trailer)
        Choice.ADD_TO_LIST -> context.getString(R.string.add_to_my_list)
        Choice.REMOVE_FROM_LIST -> context.getString(R.string.remove_from_my_list)
        Choice.RATE -> context.getString(R.string.mark_rate)
        Choice.MARK_WATCHED -> context.getString(when (kind) {
            Kind.SERIES -> R.string.mark_series_watched
            Kind.EPISODE -> R.string.menu_mark_episode_watched
            else -> R.string.mark_watched
        })
        Choice.MARK_UNWATCHED -> context.getString(when (kind) {
            Kind.SERIES -> R.string.mark_series_unwatched
            Kind.EPISODE -> R.string.menu_mark_episode_unwatched
            else -> R.string.menu_mark_unwatched
        })
        Choice.HIDE_FROM_CONTINUE -> context.getString(R.string.menu_hide_continue)
        Choice.HIDE_SERVICE_CARD -> context.getString(R.string.menu_hide_service)
        Choice.NOT_INTERESTED -> context.getString(R.string.menu_not_interested)
        Choice.SEEN_IT -> context.getString(R.string.menu_seen_it)
        Choice.OPEN_APP -> context.getString(R.string.apps_open)
        Choice.MOVE_APP -> context.getString(R.string.apps_move)
        Choice.REMOVE_APP -> context.getString(R.string.apps_remove)
        Choice.SORT_APPS -> context.getString(R.string.apps_sort)
        Choice.REMIND -> context.getString(R.string.live_remind)
        Choice.UNREMIND -> context.getString(R.string.live_unremind)
        Choice.GAME_CONTINUE -> context.getString(R.string.games_continue)
        Choice.GAME_PLAY -> context.getString(R.string.games_play)
        Choice.GAME_RESTART -> context.getString(R.string.games_from_start)
        Choice.GAME_SAVES -> context.getString(R.string.games_saves)
        Choice.GAME_DELETE -> context.getString(R.string.games_delete_from_tv)
        Choice.MUSIC_OPEN -> context.getString(R.string.music_open)
        Choice.MUSIC_LISTEN -> context.getString(R.string.music_listen)
        Choice.WIDGET_PAUSE -> context.getString(R.string.music_pause)
        Choice.WIDGET_PREVIOUS -> context.getString(R.string.music_previous)
        Choice.WIDGET_NEXT -> context.getString(R.string.music_next)
        Choice.WIDGET_STOP -> context.getString(R.string.music_stop)
        Choice.WIDGET_CHANGE -> context.getString(R.string.widget_change)
        Choice.WIDGET_MOVE -> context.getString(R.string.apps_move)
        Choice.WIDGET_SIZE -> context.getString(R.string.widget_size)
        Choice.WIDGET_ADD -> context.getString(R.string.widget_add)
        Choice.WIDGET_REMOVE -> context.getString(R.string.widget_remove)
    }
}

/** The quiet word of a line that says more: how Mover moves, that a card taken off comes back. */
private fun hint(context: Context, choice: Choice): String? = when (choice) {
    Choice.HIDE_FROM_CONTINUE, Choice.HIDE_SERVICE_CARD -> context.getString(R.string.menu_comes_back)
    Choice.REMOVE_APP -> context.getString(R.string.apps_remove_hint)
    Choice.REMIND -> context.getString(R.string.reminder_episode_hint)
    else -> null
}

/**
 * The line under a title's menu's heading, in sentence case as a page's facts: "Película · 2024 · 1 h 58 min", "Serie ·
 * 2019 · 3 temporadas", an episode's "Bruma · T2 · E4 · 48 min", a service's "Película · 2024 · En Filmin".
 */
internal fun eyebrowOf(context: Context, title: Title): String {
    // A service's card of Seguir viendo: its episode where its app names one, and whose it is («T1 · E3 · EN NETFLIX»)
    (title.special as? AppCard)?.let { app ->
        return listOfNotNull(seasonEpisode(context, title), context.getString(R.string.on_service, app.serviceName))
            .joinToString(" · ")
    }
    val mark = title.elsewhere
    val parts = if (title.kind == Kind.EPISODE && mark == null) {
        listOfNotNull(title.name, seasonEpisode(context, title), title.minutes?.let(::spokenMinutes))
    } else {
        listOfNotNull(
            context.getString(if (title.kind == Kind.SERIES) R.string.kind_series else R.string.eyebrow_movie),
            title.year?.toString(),
            when {
                mark != null -> context.getString(R.string.on_service, mark.serviceName)
                title.kind == Kind.SERIES -> title.seasons?.let { context.resources.getQuantityString(R.plurals.seasons, it, it) }
                else -> title.minutes?.let(::spokenMinutes)
            })
    }
    return parts.joinToString(" · ")
}

/** The heading: the title's name, an episode's own ("T2 · E4" where it has none). */
internal fun headingOf(context: Context, title: Title): String =
    if (title.kind == Kind.EPISODE && title.elsewhere == null) {
        title.episodeName?.takeIf { it.isNotBlank() } ?: seasonEpisode(context, title) ?: title.name
    } else title.name

private fun seasonEpisode(context: Context, title: Title): String? {
    val season = title.season ?: return null
    val episode = title.episode ?: return null
    return context.getString(R.string.season_episode, season, episode)
}

/** An episode's series as its page opens on it until the page's own listing comes: its name and pictures. */
internal fun seriesOf(episode: Title): Title? {
    val id = episode.seriesId ?: return null
    return Title(id = id, kind = Kind.SERIES, name = episode.name, backdrop = episode.backdrop, logo = episode.logo,
        blurred = episode.blurred)
}

/** OK on a title of the household's services, as every screen's: its app on the TV, on the title's search where it has one. */
internal fun openOnService(context: Context, scope: CoroutineScope, mark: ElsewhereMark, name: String) {
    val service = Services.of(mark.service) ?: return
    scope.launch {
        if (!AppCatalog.openService(context, service, name)) Out.i("menu: ${service.key}'s app did not open")
    }
}

// ----- what the choices write -------------------------------------------------------------------------

/** The menu's own writes of the device's files (Mi lista's titles from elsewhere), one at a time, off the screen's thread. */
@OptIn(ExperimentalCoroutinesApi::class)
private val fileWrites = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

/**
 * Where a title stood in Mi lista as its card's menu took it out: when it was saved (Jellyfin's, [seconds]), or as it was
 * kept (a service's, [saved]). Brought back by the note's OK, it goes where it was, not first.
 */
private class ListPlace {
    @Volatile
    var seconds: Long? = null
    @Volatile
    var saved: SavedTitle? = null
}

/**
 * Mi lista from a card: Jellyfin's favourite, shown at once, its date for Mi lista's order (as the page's heart; the one
 * it had, brought back: [place]). A film in several libraries goes in as the card's copy and out from every copy in it, as a
 * page's heart does (Copies).
 */
private fun markFavourite(context: Context, menus: CardMenus, title: Title, on: Boolean, place: ListPlace) {
    val app = context.applicationContext
    val id = title.id
    val before = Marked.favourite(id)
    Marked.setFavourite(id, on)
    write(app, menus, "favourite", undo = { Marked.restoreFavourite(id, on, before) }) { server ->
        for (target in Copies.favouriteTargets(copiesOf(server, title), id, on)) server.favourite(target, on)
        val key = MyListDates.key(id.toString())
        if (on) MyListDates.saved(app, key, place.seconds ?: (System.currentTimeMillis() / 1000))
        else {
            place.seconds = MyListDates.read(app)[key]
            MyListDates.dropped(app, key)
        }
    }
}

/**
 * Marcar como vista from a card: Jellyfin's watched mark (a series': every episode), shown at once. A film in several
 * libraries is marked, or taken back, in every copy that needs it, as a page's button does (Copies).
 */
private fun markPlayed(context: Context, menus: CardMenus, title: Title, on: Boolean) {
    val app = context.applicationContext
    val id = title.id
    val before = Marked.played(id)
    Marked.setPlayed(id, on)
    write(app, menus, "watched", undo = { Marked.restorePlayed(id, on, before) }) { server ->
        for (target in Copies.playedTargets(copiesOf(server, title), id, on)) server.played(target, on)
    }
}

/**
 * A film's copies with their marks (Copies), read as its mark goes: none for anything else, nor when they cannot be
 * read, and the mark then goes to the card's copy alone.
 */
private suspend fun copiesOf(server: Server, title: Title): List<Copies.Copy> {
    if (title.kind != Kind.MOVIE || title.elsewhere != null) return emptyList()
    return try {
        server.filmCopies(title.id)
    } catch (failed: CancellationException) {
        throw failed
    } catch (failed: Exception) {
        Out.failure("menu: the film's other copies not read", failed)
        emptyList()
    }
}

/**
 * One write in the marks' turn ([MarkWrites], the pages' too), through jellyfin/Marks.kt's allowlisted routes: once
 * Jellyfin has it an open page reads itself again ([Marked.landed]); a refusal puts the look back and says so.
 */
private fun write(app: Context, menus: CardMenus, what: String, undo: () -> Unit, block: suspend (Server) -> Unit) {
    Out.i("menu: $what")
    MarkWrites.launch {
        val outcome = runCatching {
            val server = NocteApp.of(app).server() ?: throw IOException("no server configured")
            block(server)
        }
        withContext(Dispatchers.Main) {
            outcome.onSuccess { Marked.land() }
            outcome.onFailure { failure ->
                Out.failure("menu: $what not saved", failure)
                undo()
                menus.say(app.getString(R.string.mark_not_saved), Icons.cloud)
            }
        }
    }
}

/**
 * A title of the household's services in or out of Mi lista: kept on the device only, nothing sent anywhere
 * (SavedTitles, as a person's sheet keeps one; brought back, as it was: [place]); where it is goes with it, so Mi lista
 * shows it at once as that service's, until the daily look.
 */
private fun saveOutside(context: Context, title: Title, mark: ElsewhereMark, on: Boolean, place: ListPlace) {
    val app = context.applicationContext
    Marked.setSaved(mark.ref, on)
    Out.i("menu: a service's title ${if (on) "saved in" else "taken from"} Mi lista")
    fileWrites.launch {
        runCatching {
            val was = place.saved
            if (on && was != null) SavedTitles.imported(app, listOf(was))
            else if (on) {
                SavedTitles.add(app, SavedTitle(mark.ref, title.name, tmdbPath(title.art), title.year?.toString().orEmpty(),
                    System.currentTimeMillis()))
            } else {
                place.saved = SavedTitles.all(app).firstOrNull { it.ref == mark.ref }
                SavedTitles.remove(app, mark.ref)
            }
            val saved = SavedTitles.all(app).map { it.ref }.toSet()
            val where = Whereabouts(mark.service, LocalDate.now().toEpochDay(), backdrop = tmdbPath(title.backdrop),
                overview = title.overview.orEmpty(), genres = title.genres, minutes = title.minutes, rating = title.rating)
            Elsewhere.change(app, saved, if (on) mapOf(mark.ref to where) else emptyMap())
        }.onFailure { Out.failure("menu: Mi lista's titles from elsewhere not written", it) }
    }
}

/**
 * Ya la he visto on a title of the household's services (Kodyfin's put_aside, seen): never suggested again, at once, and
 * while a Trakt account is connected it goes to that account's history (a film, or a whole series), which the note says.
 * In Mi lista it stays: the list is the household's own.
 */
private fun seenIt(context: Context, menus: CardMenus, title: Title, mark: ElsewhereMark) {
    val app = context.applicationContext
    PutAside.add(app, mark.ref, why = PutAside.SEEN)
    Out.i("menu: a service's title seen")
    fileWrites.launch {
        val told = runCatching { NocteApp.of(app).trakt.seen(mark.ref.kind, mark.ref.id, title.name, title.year) }
            .onFailure { Out.failure("menu: Ya la he visto not kept for Trakt", it) }.getOrDefault(false)
        if (told) withContext(Dispatchers.Main) { menus.say(app.getString(R.string.seen_on_trakt), Icons.seen) }
    }
}

/** A TMDb picture's path ("/abc.jpg") from its address at any size (Tmdb.picture's), as the device's files keep it. */
internal fun tmdbPath(url: String?): String? {
    val rest = url?.substringAfter("image.tmdb.org/t/p/", "")?.takeIf { it.isNotEmpty() } ?: return null
    return rest.substringAfter('/', "").takeIf { it.isNotEmpty() }?.let { "/$it" }
}

// ----- on screen --------------------------------------------------------------------------------------

/**
 * The cards' menus over the screen they were opened on ([CardMenuPanel]), and the app's note at the screen's foot
 * ([MenuNote]). Last in MainActivity's composition, over the pages and the player, so a menu of a person's page over the
 * player shows too; the shots' stage draws it as well.
 */
@Composable
internal fun CardMenuHost(menus: CardMenus) {
    Box(Modifier.fillMaxSize().focusRequester(menus.focus).onFocusChanged { menus.focused = it.hasFocus }) {
        menus.shown?.let { menu -> key(menu) { CardMenuPanel(menus, menu) } }
        SaidNote(menus)
    }
}

/**
 * A card's menu on show: the kit's ([Menu]) in the middle of the screen, a still moment as every dialog ([Settles]:
 * it fades in over the screen, which dims under it). Its line [CardMenu.focusAt] is focused as it
 * opens. OK picks and closes it: what follows it (Elegir versión's next step), else the focus back on its card
 * ([CardMenus.gone]); Back closes it, or goes its step back; Left and Right go nowhere.
 *
 * OK held on a card opens its menu: the key's repeats and its release come here after it, and a line took a repeat for a
 * press of its own and clicked as the key was let go. So OK counts only from a press that starts while the menu shows.
 */
@Composable
private fun CardMenuPanel(menus: CardMenus, menu: CardMenu) {
    val first = remember { FocusRequester() }
    val show = rememberSettling()
    var armed by remember { mutableStateOf(false) }
    fun leave() = show.leave { menus.gone(menu) }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    val items = menu.items
    val lines = remember(items) { items.map { MenuLine(it.label, it.icon ?: it.choice.icon(), it.value, it.hint, danger = it.choice.takesAway) } }
    val focused = menu.focusAt.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            if (!armed && (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) armed = true
                else return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent show.leaving
            when {
                show.leaving -> true
                event.key == Key.Back -> {
                    leave()
                    true
                }
                event.key == Key.DirectionLeft || event.key == Key.DirectionRight -> true
                else -> false
            }
        }
        .focusGroup()) {
        StillMoment {
            Menu(menu.title, menu.eyebrow, lines, note = menu.note, modifier = Modifier.align(Alignment.Center), settling = show, onPick = { index ->
                if (!show.leaving) {
                    menu.picked = true
                    menu.items.getOrNull(index)?.act?.invoke()
                    leave()
                }
            }) { index ->
                (if (index == focused) Modifier.focusRequester(first) else Modifier).focusProperties {
                    if (index == 0) up = FocusRequester.Cancel
                    if (index == items.lastIndex) down = FocusRequester.Cancel
                }
            }
        }
    }
}

/**
 * The app's note ([FootNote]) at the screen's foot, in the middle: what [CardMenus.say] says, fading in, gone by itself;
 * «OK Deshacer» where something takes it back ([CardMenus.takes]).
 */
@Composable
private fun SaidNote(menus: CardMenus) {
    val said = menus.note
    // Kept while it fades, once it has gone
    var last by remember { mutableStateOf<Said?>(null) }
    val alpha = animateFloatAsState(if (said != null) 1f else 0f, Motion.fade(), label = "menu note")
    LaunchedEffect(said) {
        said ?: return@LaunchedEffect
        last = said
        delay(said.holdMs)
        menus.quiet(said)
    }
    val line = said ?: last ?: return
    Box(Modifier.fillMaxSize()) {
        FootNote(line.text, Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = (menus.noteBottom ?: NOTE_BOTTOM).dp)
            .graphicsLayer {
                this.alpha = alpha.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }, line.icon, keys = if (line.undo != null) stringResource(R.string.note_undo) else null)
    }
}
