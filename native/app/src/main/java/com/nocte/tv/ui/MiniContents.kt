package com.nocte.tv.ui

import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.InicioRows
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.ShelfMark
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.daily.Upcoming
import com.nocte.tv.live.Channel
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveHero
import com.nocte.tv.live.LiveWatched
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Reminders
import com.nocte.tv.live.Schedule
import com.nocte.tv.live.programmeId
import com.nocte.tv.music.MusicHub
import com.nocte.tv.tmdb.CareerCredit
import com.nocte.tv.tmdb.Tmdb
import com.nocte.tv.ui.look.GenreArt
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LineWays
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.NightSign
import com.nocte.tv.ui.look.NightTone
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.StateAction
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/*
 * What each widget's mini app holds (MiniApp.kt draws them all but El tiempo's, MiniTiempo.kt's): the same things its widget tells and
 * the rest of them, by its tabs, and the way to the part of Nocte that has them all. Nothing here asks anyone: it is what Inicio has read
 * ([MiniFeed]).
 */

/** The mini app of the widget [kind], over the desktop. [at]: a still clock (the shots). */
@Composable
internal fun MiniScreen(kind: WidgetKind, feed: MiniFeed, onBack: () -> Unit, at: LocalDateTime? = null) = when (kind) {
    WidgetKind.WEATHER -> MiniTiempo(feed, onBack, at)
    WidgetKind.TONIGHT -> TonightApp(feed, onBack, at)
    WidgetKind.COMING -> ComingApp(feed, onBack)
    WidgetKind.LIVE -> LiveApp(feed, onBack)
    WidgetKind.MY_LIST -> MyListApp(feed, onBack)
    WidgetKind.ADDED -> AddedApp(feed, onBack)
    WidgetKind.GAME -> GamesApp(feed, onBack)
    WidgetKind.MUSIC -> MusicApp(feed, onBack)
    WidgetKind.ASK -> AskApp(feed, onBack)
}

// ----- the titles ---------------------------------------------------------------------------------------------------------

/** A title's picture as wide as it is asked for: its backdrop, else its card's. */
@Composable
private fun BoxScope.TitleArt(title: Title, w: Int, h: Int) {
    val wide = maxOf(w, Server.LANDSCAPE_W)
    val high = maxOf(h, Server.LANDSCAPE_H)
    ShelfPicture(title.backdrop?.let { artAt(it, wide, high) } ?: title.art, wide, high, Modifier.matchParentSize(), plainCoverOf(title))
}

/** [parts] on one line, the last ones left out where they do not fit. */
private fun waysOf(parts: List<String>): LineWays? =
    if (parts.isEmpty()) null else LineWays((parts.size downTo 1).map { parts.take(it) })

/**
 * A title among a mini app's things: [line] under its name (its facts, where nothing else is said of it), [why] in the accent on the
 * stage. [row]: the row of Inicio's it is of, whose menu it opens.
 */
private fun titleItem(feed: MiniFeed, title: Title, row: String = "", why: (@Composable () -> String?)? = null, line: (@Composable () -> List<String>)? = null) = MiniItem(
    title.id, title.name, open = { feed.acts.open(title) },
    label = { plateKind(title) },
    line = { waysOf(line?.invoke() ?: factsOf(title)) },
    spot = {
        val text = cardSpot(title, null, null, feed.now)
        why?.invoke()?.let { text.copy(eyebrow = it) } ?: text
    },
    logo = title.logo, progress = title.progress ?: 0f, menu = { back -> feed.acts.menu(title, row, back) }, seen = title.played) { w, h -> TitleArt(title, w, h) }

// ----- Esta noche ---------------------------------------------------------------------------------------------------------

@Composable
private fun TonightApp(feed: MiniFeed, onBack: () -> Unit, at: LocalDateTime?) {
    val data = feed.data
    val zone = ZoneId.systemDefault()
    val reminders = Reminders.current
    val minute = feed.now / 60
    val days = remember(data, reminders, minute) { agenda(feed.cards().asSequence(), feed.coming, reminders, feed.now, zone) }
    val favourites = LiveFavourites.current
    val screen = remember(data.live, favourites, minute) {
        data.live?.let { live -> primeTime(theirChannels(live, favourites, feed.now), live.guide, feed.now, zone) }.orEmpty()
    }
    val today = Instant.ofEpochSecond(feed.now).atZone(zone).toLocalDate()
    val tabs = days.take(DAYS_SHOWN).map { day -> MiniTab(agendaName(day.day, today), day.items.map { tonightItem(feed, it, day.day) }) }.toMutableList()
    // What is on tonight stands after today's own, before the days to come
    tabs.add(if (days.firstOrNull()?.day == today) 1 else 0, MiniTab(stringResource(R.string.mini_on_tv), screen.map { (channel, programme) -> programmeItem(feed, channel, programme) }))
    MiniApp(stringResource(R.string.widget_tonight), dayWords(at ?: LocalDateTime.now()), tabs, listOfNotNull(
        MiniAction(stringResource(R.string.live_guide), Icons.guide) { feed.acts.guide(null) }.takeIf { data.live != null }),
        data.ready, MiniNothing(Icons.clock, stringResource(R.string.widget_tonight_none), stringResource(R.string.mini_tonight_none_line)), onBack)
}

/** «Hoy», «Mañana», then the day by its short name: all of a week's stand on one line. */
@Composable
private fun agendaName(day: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, day)) {
    0L -> stringResource(R.string.sky_today)
    1L -> stringResource(R.string.mini_tomorrow)
    else -> {
        val locale = LocalConfiguration.current.locales[0]
        day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').replaceFirstChar { it.titlecase(locale) }
    }
}

private fun tonightItem(feed: MiniFeed, item: TonightItem, day: LocalDate): MiniItem = when (item) {
    is TonightItem.Episode -> titleItem(feed, item.series, why = { comingLine(item.coming) }) {
        listOf(stringResource(if (item.coming.opensSeason) R.string.upcoming_season else R.string.widget_new), stringResource(R.string.season_episode, item.coming.season, item.coming.episode))
    }.keyed("${item.series.id}:$day")
    is TonightItem.Added -> titleItem(feed, item.title, why = { stringResource(R.string.widget_added) }) { listOf(stringResource(R.string.widget_added)) }
    is TonightItem.Marked -> {
        val marked = item.programme
        MiniItem(marked.id, marked.title, open = { feed.acts.guide(marked.channel) },
            label = { Icons.bell to stringResource(R.string.mini_marked) },
            line = { waysOf(listOf(clockOf(marked.start), marked.channelName)) },
            spot = { SpotText(marked.id, marked.title, eyebrow = marked.channelName, facts = listOf(clockOf(marked.start) + " – " + clockOf(marked.stop)),
                plot = marked.subtitle, note = stringResource(R.string.mini_marked_note)) }) { w, h ->
            ProgrammeArt(feed.data.live?.channel(marked.channel), marked.art, feed.data.live, w, h)
        }
    }
}

/** A programme's picture; its channel's own face where it has none, and a sign of the night's where neither is known. */
@Composable
private fun BoxScope.ProgrammeArt(channel: Channel?, art: String?, live: LiveNow?, w: Int, h: Int) {
    val wide = maxOf(w, Server.LANDSCAPE_W)
    val high = maxOf(h, Server.LANDSCAPE_H)
    when {
        art != null -> ShelfPicture(artAt(art, wide, high), wide, high, Modifier.matchParentSize())
        channel != null -> ChannelFace(channel, live?.apps, w, h, 0.dp, Modifier.matchParentSize())
        else -> NightSign(NightTone.TINTA, Icons.live, Modifier.fillMaxSize())
    }
}

/** A programme of tonight's on a channel of theirs: OK watches it once it is on, and until then says when it starts, or no longer. */
private fun programmeItem(feed: MiniFeed, channel: Channel, programme: Programme): MiniItem {
    val on = programme.start <= feed.now
    val id = programmeId(channel.key, programme.start)
    return MiniItem(id, programme.title, open = { if (programme.start <= feed.now) feed.acts.open(channelTitle(channel)) else feed.acts.remind(channel, programme) },
        label = { (if (Reminders.has(id)) Icons.bell else Icons.live) to channel.name },
        line = { waysOf(listOf(timesOf(programme)) + listOfNotNull(programme.genre?.let { stringResource(it.label) })) },
        spot = {
            SpotText(id, fullTitle(programme), eyebrow = channel.name, live = on, facts = listOfNotNull(timesOf(programme), programme.genre?.let { stringResource(it.label) }),
                plot = programme.plot, note = if (on) null else stringResource(if (Reminders.has(id)) R.string.mini_unremind else R.string.mini_remind))
        }, progress = if (on) Schedule.progress(programme, feed.now) else 0f) { w, h -> ProgrammeArt(channel, programme.art, feed.data.live, w, h) }
}

// ----- Próximos estrenos --------------------------------------------------------------------------------------------------

/**
 * What the household follows, what begins on their services and what comes to the cinemas, each by its day. OK on a title of theirs does what it
 * does on Inicio; on a film of the cinemas', opens its sheet: its trailer, and Mi lista, which tells them when it is somewhere they have.
 */
@Composable
private fun ComingApp(feed: MiniFeed, onBack: () -> Unit) {
    val lists = feed.data.coming
    var film by remember { mutableStateOf<CareerCredit?>(null) }
    val shown = remember(film) { Animatable(0f) }
    MiniApp(stringResource(R.string.widget_coming), stringResource(R.string.mini_coming_note), listOf(
        MiniTab(stringResource(R.string.mini_coming_mine), lists.theirs.map { comingTitle(feed, it, InicioRows.UPCOMING) }),
        MiniTab(stringResource(R.string.mini_coming_services), lists.services.map { comingTitle(feed, it) }),
        MiniTab(stringResource(R.string.premiere_cinema), lists.cinema.map { credit -> cinemaItem(credit) { film = credit } })), emptyList(),
        feed.data.ready, MiniNothing(Icons.calendar, stringResource(R.string.widget_coming_none), stringResource(R.string.mini_coming_none_line)), onBack, under = film != null)
    film?.let { open -> key(open.ref) { CareerSheet(open, null, null, LocalDate.now().toString(), shown, onClose = { film = null }) } }
}

private fun comingTitle(feed: MiniFeed, title: Title, row: String = "") = titleItem(feed, title, row, why = { title.coming?.let { comingLine(it) } }) {
    title.coming?.day?.let { comingParts(ComingItem.Titled(title, it)) }.orEmpty()
}

private fun cinemaItem(film: CareerCredit, onOpen: () -> Unit): MiniItem {
    val day = Upcoming.dayOf(film.date) ?: 0L
    return MiniItem(film.ref, film.name, open = onOpen, label = { Icons.film to stringResource(R.string.genre_film) }, line = { waysOf(comingParts(ComingItem.Cinema(film, day))) },
        spot = {
            SpotText(film.ref, film.name, eyebrow = listOfNotNull(stringResource(R.string.premiere_cinema), comingDayWords(day)).joinToString(SEPARATOR),
                plot = film.overview, note = stringResource(R.string.mini_coming_film))
        }) { w, h ->
        val wide = maxOf(w, Server.LANDSCAPE_W)
        ShelfPicture((film.backdrop ?: film.poster)?.let { Tmdb.picture(it, 1280) }, wide, maxOf(h, Server.LANDSCAPE_H), Modifier.matchParentSize(),
            coverOf(film.name, film.ref.kind, film.date.take(4).toIntOrNull(), "tmdb:${film.ref.kind}:${film.ref.id}"))
    }
}

// ----- En directo ---------------------------------------------------------------------------------------------------------

/** The household's channels with the one its widget tells first; the lineup's first where it has none of its own. */
internal fun theirChannels(live: LiveNow, favourites: com.nocte.tv.live.Favourites, now: Long): List<Channel> =
    favourites.of(live.offered).ifEmpty { LiveHero.firstChannels(live.offered, live.guide, now) }

@Composable
private fun LiveApp(feed: MiniFeed, onBack: () -> Unit) {
    val data = feed.data
    val live = data.live
    val favourites = LiveFavourites.current
    val watched = LiveWatched.current
    val minute = feed.now / 60
    val tabs = if (live == null) emptyList() else {
        val names = listOf(R.string.mini_channels_mine, R.string.mini_channels_last, R.string.mini_all).map { stringResource(it) }
        remember(live, data.channel, favourites, watched, minute, names) {
            val mine = theirChannels(live, favourites, feed.now)
            listOf(MiniTab(names[0], (listOfNotNull(data.channel) + mine).distinctBy { it.key }.map { channelItem(feed, live, it) }),
                MiniTab(names[1], watched.recent(LiveWatched.nowSeconds()).distinct().mapNotNull(live::channel).map { channelItem(feed, live, it) }),
                MiniTab(names[2], live.offered.map { channelItem(feed, live, it) }))
        }
    }
    MiniApp(stringResource(R.string.place_live), live?.let { pluralStringResource(R.plurals.mini_channels, it.offered.size, it.offered.size) }, tabs, listOf(
        MiniAction(stringResource(R.string.live_guide), Icons.guide) { feed.acts.guide(data.channel?.key) }),
        data.ready, MiniNothing(Icons.live, stringResource(R.string.widget_live_none), stringResource(R.string.widget_live_none_line),
            StateAction(stringResource(R.string.mini_open_live), Icons.live) { feed.acts.place(Place.LIVE) }), onBack)
}

private fun channelItem(feed: MiniFeed, live: LiveNow, channel: Channel): MiniItem {
    val now = feed.now
    val programmes = live.guide[channel.key]
    val on = Schedule.now(programmes, now)
    val title = channelTitle(channel)
    return MiniItem(channel.key, on?.title ?: channel.name, open = { feed.acts.open(title) },
        label = { Icons.live to channel.name },
        line = {
            val next = Schedule.after(programmes, now)?.let { stringResource(R.string.mini_then, it.title) }
            on?.let { waysOf(listOfNotNull(stringResource(R.string.desk_until, clockOf(it.stop)), next)) }
        },
        spot = { cardSpot(title, null, live, now).copy(plot = on?.plot) },
        progress = on?.let { Schedule.progress(it, now) } ?: 0f) { w, h -> ProgrammeArt(channel, on?.art, live, w, h) }
}

// ----- Mi lista, Recién añadidas -------------------------------------------------------------------------------------------

/** [titles] by their tabs: all, the films, the series; a tab alone says nothing, and is not shown. */
@Composable
private fun byKind(titles: List<Title>, item: (Title) -> MiniItem): List<MiniTab> {
    val films = titles.filter { it.kind == Kind.MOVIE }
    val series = titles.filter { it.kind == Kind.SERIES }
    val all = MiniTab(stringResource(R.string.mini_all), titles.map(item))
    if (films.isEmpty() || series.isEmpty()) return listOf(all)
    return listOf(all, MiniTab(stringResource(R.string.place_movies), films.map(item)), MiniTab(stringResource(R.string.place_series), series.map(item)))
}

@Composable
private fun MyListApp(feed: MiniFeed, onBack: () -> Unit) {
    val data = feed.data
    val item = { title: Title -> titleItem(feed, title, InicioRows.MY_LIST) }
    val short = data.list.filter { it.kind == Kind.MOVIE && (it.minutes ?: Int.MAX_VALUE) <= SHORT_MINUTES }
    val tabs = byKind(data.list, item).let { tabs -> if (short.isEmpty() || short.size == data.list.size) tabs else tabs + MiniTab(stringResource(R.string.mini_short), short.map(item)) }
    MiniApp(stringResource(R.string.place_my_list), data.saved.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.mini_titles, it, it) }, tabs,
        listOf(MiniAction(stringResource(R.string.mini_pick), Icons.dice, picks = true),
            MiniAction(stringResource(R.string.mini_whole_list), Icons.bookmark) { feed.acts.place(Place.MY_LIST) }),
        data.ready, MiniNothing(Icons.bookmark, stringResource(R.string.widget_list_none), stringResource(R.string.mini_list_none_line)), onBack)
}

@Composable
private fun AddedApp(feed: MiniFeed, onBack: () -> Unit) {
    val data = feed.data
    val tabs = byKind(data.added) { title -> titleItem(feed, title, why = { addedWords(title) }) { listOfNotNull(addedWords(title), title.genres.firstOrNull()) } }
    MiniApp(stringResource(R.string.widget_added_title), stringResource(R.string.mini_added_note), tabs, emptyList(), data.ready,
        MiniNothing(Icons.star, stringResource(R.string.widget_added_none), stringResource(R.string.mini_added_none_line)), onBack)
}

/** When it came: «Añadida hoy», «Añadida ayer», «Añadida el martes», «Añadida el 12 de diciembre». */
@Composable
private fun addedWords(title: Title): String? {
    val day = Instant.ofEpochSecond(title.dateAdded ?: return null).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (ChronoUnit.DAYS.between(day, LocalDate.now())) {
        0L -> stringResource(R.string.widget_added)
        1L -> stringResource(R.string.mini_added_yesterday)
        in 2L..6L -> stringResource(R.string.mini_added_on, stringResource(R.string.mini_the_day, day.dayOfWeek.getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])))
        else -> stringResource(R.string.mini_added_on, stringResource(R.string.upcoming_date, day.dayOfMonth, stringArrayResource(R.array.months)[day.monthValue - 1]))
    }
}

// ----- Sigue jugando, Música -----------------------------------------------------------------------------------------------

@Composable
private fun GamesApp(feed: MiniFeed, onBack: () -> Unit) {
    val games = feed.games()
    MiniApp(stringResource(R.string.widget_game), stringResource(R.string.mini_games_note), listOf(MiniTab("", games.map { game ->
        MiniItem(game.id, game.name, open = { feed.acts.open(game) }, label = { plateKind(game) }, line = { gameLine(game)?.let { waysOf(listOf(it)) } },
            spot = { SpotText(game.id, game.name, eyebrow = gameLine(game), line = (game.special as? ShelfMark)?.subtitle, note = stringResource(R.string.mini_games_ok)) },
            menu = { back -> feed.acts.menu(game, InicioRows.GAMES, back) }) { w, h ->
            ShelfPicture(game.art, maxOf(w, Server.LANDSCAPE_W), maxOf(h, Server.LANDSCAPE_H), Modifier.matchParentSize(), plainCoverOf(game))
        }
    })), listOf(MiniAction(stringResource(R.string.mini_all_games), Icons.game) { feed.acts.place(Place.GAMES) }), feed.data.ready,
        MiniNothing(Icons.game, stringResource(R.string.widget_game_none), stringResource(R.string.mini_games_none_line)), onBack)
}

@Composable
private fun MusicApp(feed: MiniFeed, onBack: () -> Unit) {
    val last = feed.listening()
    val sounds = songSounds()
    val song = songNow()?.takeIf { sounds }
    // What sounds, else the last that did, stands at the left with its controls, Pausa with the focus as it opens (the household, 31 December 2026)
    val tracks = songTracks()
    val keys = SongKey.of(sounds, tracks).map { key -> MiniAction(stringResource(key.words), key.icon, id = key) { feed.acts.song(key) } }
    val time = if (song != null && MusicHub.station == null) rememberMusicTime() else null
    val deck = when {
        song != null -> MiniDeck(nowItem(feed, song), keys + MiniAction(stringResource(if (tracks) R.string.mini_music_whole else R.string.music_now_playing),
            if (tracks) MusicIcons.lyrics else MusicIcons.note, id = "whole") { feed.acts.playing() }, SongKey.PLAY, time?.let { { MusicLine(it) } })
        last.isNotEmpty() -> MiniDeck(lastItem(feed, last[0]), keys, SongKey.PLAY)
        else -> null
    }
    MiniApp(stringResource(R.string.place_music), stringResource(R.string.row_listening), listOf(MiniTab("", last.map { record ->
        MiniItem(record.id, record.name, open = { feed.acts.open(record) }, label = { plateKind(record) },
            line = { (record.special as? ShelfMark)?.subtitle?.let { waysOf(listOf(it)) } },
            spot = { SpotText(record.id, record.name, line = (record.special as? ShelfMark)?.subtitle, note = stringResource(R.string.mini_music_ok)) },
            square = true, menu = { back -> feed.acts.menu(record, InicioRows.LISTENING, back) }) { w, h ->
            MusicCover(record.art, maxOf(w, h, Server.LANDSCAPE_H), Modifier.matchParentSize(), seed = record.name)
        }
    })), listOf(MiniAction(stringResource(R.string.mini_open_music), MusicIcons.note) { feed.acts.place(Place.MUSIC) }), feed.data.ready || song != null,
        MiniNothing(MusicIcons.note, stringResource(R.string.music_nothing_playing), stringResource(R.string.mini_music_none_line)), onBack, deck)
}

/** What was listened to last, with nothing sounding: Reproducir puts it on. */
private fun lastItem(feed: MiniFeed, record: Title) = MiniItem("last", record.name, open = { feed.acts.open(record) }, label = { plateKind(record) }, line = { null },
    spot = { SpotText("last", record.name, eyebrow = stringResource(R.string.row_listening), line = songFailure() ?: (record.special as? ShelfMark)?.subtitle) }, square = true) { w, h ->
    MusicCover(record.art, maxOf(w, h, Server.LANDSCAPE_H), Modifier.matchParentSize(), seed = record.name)
    LoadingMark(songComing(), Modifier.matchParentSize(), halo = Look.Player.knobShadow)
}

/** What sounds, as the player tells it. */
private fun nowItem(feed: MiniFeed, song: SongNow) = MiniItem("now", song.name, open = { feed.acts.playing() },
    label = { MusicIcons.note to stringResource(R.string.music_now_playing) }, line = { song.line?.let { waysOf(listOf(it)) } },
    spot = { SpotText("now", song.name, eyebrow = stringResource(R.string.music_now_playing), line = song.line) }, square = true) { w, h ->
    MusicCover(song.cover, maxOf(w, h, Server.LANDSCAPE_H), Modifier.matchParentSize(), plate = song.plate, outside = song.outside, seed = song.name)
    LoadingMark(songComing(), Modifier.matchParentSize(), halo = Look.Player.knobShadow)
}

// ----- ¿Qué vemos? --------------------------------------------------------------------------------------------------------

/** What may be asked without saying it: [words], as Buscar gets them, told by [genre]'s picture. */
private enum class Idea(val genre: String, @StringRes val words: Int) {
    LAUGH("Comedia", R.string.idea_laugh), HOOK("Suspense", R.string.idea_hook), FAMILY("Familia", R.string.idea_family), FEAR("Terror", R.string.idea_fear),
    SPACE("Ciencia ficción", R.string.idea_space), LOVE("Romance", R.string.idea_love), REAL("Crimen", R.string.idea_real), LEARN("Documental", R.string.idea_learn),
    ACTION("Acción", R.string.idea_action), ANIME("Anime", R.string.idea_anime), CRY("Drama", R.string.idea_cry), PAST("Historia", R.string.idea_past),
}

@Composable
private fun AskApp(feed: MiniFeed, onBack: () -> Unit) {
    val context = LocalContext.current
    val voice = MiniItem("voice", stringResource(R.string.mini_voice), open = { feed.acts.voice() }, label = { Icons.mic to stringResource(R.string.search_voice) },
        line = { waysOf(listOf(stringResource(R.string.widget_ask_line))) },
        spot = { SpotText("voice", stringResource(R.string.ask_prompt), eyebrow = stringResource(R.string.search_voice), plot = stringResource(R.string.mini_voice_plot)) }) { _, _ ->
        NightSign(NightTone.CIRUELA, Icons.mic, Modifier.fillMaxSize())
    }
    MiniApp(stringResource(R.string.ask_pill), stringResource(R.string.mini_ask_note), listOf(MiniTab("", listOf(voice) + Idea.entries.map { idea -> ideaItem(context, feed, idea) })),
        listOf(MiniAction(stringResource(R.string.mini_write), Icons.keyboard) { feed.acts.place(Place.SEARCH) }), ready = true,
        MiniNothing(Icons.spark, "", ""), onBack)
}

private fun ideaItem(context: Context, feed: MiniFeed, idea: Idea): MiniItem {
    val words = context.getString(idea.words)
    return MiniItem(idea, words, open = { feed.acts.ask(words) }, label = { Icons.spark to stringResource(R.string.mini_idea) }, line = { waysOf(listOf(idea.genre)) },
        spot = { SpotText(idea, words, eyebrow = idea.genre, plot = stringResource(R.string.mini_idea_plot)) }) { _, _ -> GenreArt(idea.genre, Modifier.fillMaxSize()) }
}

/** The days of Esta noche whose tabs fit over its plates. */
private const val DAYS_SHOWN = 6
/** A film this long at most is a short one: an evening that starts late. */
private const val SHORT_MINUTES = 100
