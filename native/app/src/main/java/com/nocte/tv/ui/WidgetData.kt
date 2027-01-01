package com.nocte.tv.ui

import com.nocte.tv.daily.PremieresShown
import com.nocte.tv.daily.Upcoming
import com.nocte.tv.jellyfin.Coming
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.Guide
import com.nocte.tv.live.LiveHero
import com.nocte.tv.live.Programme
import com.nocte.tv.live.ProgrammeReminder
import com.nocte.tv.live.Reminder
import com.nocte.tv.live.Schedule
import com.nocte.tv.tmdb.CareerCredit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/*
 * What the desktop's widgets show, all of it what Inicio has read already or Nocte keeps, pure (WidgetDataTest): nothing here
 * asks anyone. Which widget needs what:
 *
 *   Esta noche         the followed series' episodes of today, the programmes marked, what came to Jellyfin today (the rows' titles),
 *                      then what is on their channels tonight ([evening])
 *   Próximos estrenos  the rows' titles with a day to come, and the day's premieres (daily/Premieres.kt)
 *   Sonando            MusicHub: what is queued, the radio or the podcast; else Seguir escuchando's first
 *   El tiempo          WeatherKeeper's last sky: now and the hours that came with it, in its one request
 *   En directo         a favourite channel's programme on now ([widgetChannel]), with the guide kept
 *   Mi lista           Inicio's row Mi lista: its titles, and how many there are (MyListRow.saved)
 *   Recién añadidas    the rows' newest titles of Jellyfin's
 *   Sigue jugando      Seguir jugando's first
 *   ¿Qué vemos?        nothing: whether Gemini can answer
 */

/**
 * What the widgets are drawn from. [ready]: it has all been read; before that, what is not there yet is waited for. Equal where
 * they would draw the same: the programme [on], not the time, so a minute's turn composes none of them.
 */
internal data class WidgetData(
    val ready: Boolean, val tonight: List<TonightItem> = emptyList(), val list: List<Title> = emptyList(), val saved: Int = list.size,
    val added: List<Title> = emptyList(), val listening: Title? = null, val game: Title? = null,
    val channel: Channel? = null, val on: Programme? = null, val live: LiveNow? = null, val coming: ComingLists = ComingLists(),
    val evening: List<Pair<Channel, Programme>> = emptyList(),
)

/** Próximos estrenos, each list by day: what the household follows or saved, what begins on their services, and what comes to the cinemas. */
internal data class ComingLists(val theirs: List<Title> = emptyList(), val services: List<Title> = emptyList(), val cinema: List<CareerCredit> = emptyList()) {
    val none: Boolean get() = theirs.isEmpty() && services.isEmpty() && cinema.isEmpty()
}

/** One thing of Próximos estrenos, and its [day]. */
internal sealed interface ComingItem {
    val day: Long
    /** A title of the library's or of a service of theirs. */
    data class Titled(val title: Title, override val day: Long) : ComingItem
    /** A film the cinemas will have. */
    data class Cinema(val film: CareerCredit, override val day: Long) : ComingItem
}

/** The rows' [titles] with a day from [today] on (by what they say comes next or by [coming]), then [made]'s without those. */
internal fun comingLists(titles: Sequence<Title>, coming: Map<UUID, Coming>, made: PremieresShown, today: Long): ComingLists {
    val theirs = titles.filter { it.special == null && (it.kind == Kind.SERIES || it.kind == Kind.MOVIE) }.distinctBy { it.id }
        .mapNotNull { title -> (title.coming ?: coming[title.id])?.takeIf { (it.day ?: -1L) >= today }?.let { title.copy(coming = it) } }
        .sortedBy { it.coming?.day }.toList()
    val ids = theirs.mapTo(HashSet()) { it.id }
    val refs = theirs.mapNotNullTo(HashSet()) { it.elsewhere?.ref }
    return ComingLists(theirs, made.services.filter { it.id !in ids }, made.cinema.filter { it.ref !in refs })
}

/** What a widget tells of [lists]: the soonest of each in turn, [most] in all, so each kind is told while there is room; then by day. */
internal fun comingItems(lists: ComingLists, most: Int): List<ComingItem> {
    fun titled(title: Title) = title.coming?.day?.let { ComingItem.Titled(title, it) }
    val kinds = listOf(lists.theirs.mapNotNull(::titled), lists.services.mapNotNull(::titled),
        lists.cinema.mapNotNull { film -> Upcoming.dayOf(film.date)?.let { ComingItem.Cinema(film, it) } })
    return (0 until most).flatMap { turn -> kinds.mapNotNull { it.getOrNull(turn) } }.take(most).sortedBy { it.day }
}

/** One thing of Esta noche. */
internal sealed interface TonightItem {
    /** A new episode today of a [series] the household follows. */
    data class Episode(val series: Title, val coming: Coming) : TonightItem
    /** A programme they marked (Avísame) still to start today. */
    data class Marked(val programme: ProgrammeReminder) : TonightItem
    /** A film or a series that came to Jellyfin today. */
    data class Added(val title: Title) : TonightItem
}

/** How many things Esta noche tells. */
internal const val TONIGHT_ITEMS = 12

/**
 * Esta noche: the followed series' episodes of today (a card among the rows' [titles], by what they say comes next or by
 * [coming], the household's calendar), the programmes marked that start after [now] and before the night ends, and what came
 * to Jellyfin today, the newest first; one of each in turn, so each kind is told while there is room, [TONIGHT_ITEMS] at most.
 */
internal fun tonightItems(titles: Sequence<Title>, coming: Map<UUID, Coming>, reminders: List<Reminder>, now: Long,
                          zone: ZoneId = ZoneId.systemDefault()): List<TonightItem> {
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val mine = theirs(titles)
    val episodes = episodesOf(mine, coming, today)
    val kinds = listOf(episodes, markedOf(reminders, now + 1, nightEnds(today, zone)), addedOn(mine, today, now, zone, episodes))
    return (0 until TONIGHT_ITEMS).flatMap { turn -> kinds.mapNotNull { it.getOrNull(turn) } }.take(TONIGHT_ITEMS)
}

/** Jellyfin's films and series among the rows' [titles], once each. */
private fun theirs(titles: Sequence<Title>): List<Title> =
    titles.filter { it.elsewhere == null && it.special == null && (it.kind == Kind.SERIES || it.kind == Kind.MOVIE) }.distinctBy { it.id }.toList()

private fun episodesOf(mine: List<Title>, coming: Map<UUID, Coming>, day: LocalDate): List<TonightItem.Episode> = mine.filter { it.kind == Kind.SERIES }.mapNotNull { title ->
    (title.coming ?: coming[title.id])?.takeIf { it.day == day.toEpochDay() && it.season > 0 }?.let { TonightItem.Episode(title, it) }
}

private fun markedOf(reminders: List<Reminder>, from: Long, until: Long): List<TonightItem.Marked> =
    reminders.filterIsInstance<ProgrammeReminder>().filter { it.start in from until until }.sortedBy { it.start }.map { TonightItem.Marked(it) }

private fun addedOn(mine: List<Title>, day: LocalDate, now: Long, zone: ZoneId, episodes: List<TonightItem.Episode>): List<TonightItem.Added> {
    val start = day.atStartOfDay(zone).toEpochSecond()
    return mine.filter { title -> (title.dateAdded ?: 0L) in start..now && episodes.none { it.series.id == title.id } }
        .sortedByDescending { it.dateAdded }.map { TonightItem.Added(it) }
}

/** When the night of [day] ends: a programme at one in the morning is still its own. */
private fun nightEnds(day: LocalDate, zone: ZoneId): Long = day.plusDays(1).atTime(NIGHT_ENDS, 0).atZone(zone).toEpochSecond()

private const val NIGHT_ENDS = 5

/** A day of Esta noche's mini app: what comes that day, the followed series' episodes first, then the programmes marked, by their hour. */
internal data class AgendaDay(val day: LocalDate, val items: List<TonightItem>)

/** Esta noche and the days after it, [AGENDA_DAYS] in all, those with something: [tonightItems]'s own things, all of them. */
internal fun agenda(titles: Sequence<Title>, coming: Map<UUID, Coming>, reminders: List<Reminder>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<AgendaDay> {
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val mine = theirs(titles)
    return (0L until AGENDA_DAYS).map { ahead ->
        val day = today.plusDays(ahead)
        val episodes = episodesOf(mine, coming, day)
        val from = if (ahead == 0L) now + 1 else nightEnds(day.minusDays(1), zone)
        AgendaDay(day, episodes + markedOf(reminders, from, nightEnds(day, zone)) + if (ahead == 0L) addedOn(mine, day, now, zone, episodes) else emptyList())
    }.filter { it.items.isNotEmpty() }
}

/**
 * What is on tonight on [channels]: of each, the programme that has most of the evening still to come ([PRIME_FROM] to [PRIME_TO]), past it
 * the one on; the channels in their order, those the guide says nothing of left out.
 */
internal fun primeTime(channels: List<Channel>, guide: Guide, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Pair<Channel, Programme>> {
    val here = Instant.ofEpochSecond(now).atZone(zone)
    // Before the morning it is still last night's
    val night = if (here.hour < NIGHT_ENDS) here.toLocalDate().minusDays(1) else here.toLocalDate()
    val from = night.atTime(PRIME_FROM, 0).atZone(zone).toEpochSecond()
    val to = night.plusDays(1).atTime(PRIME_TO, 0).atZone(zone).toEpochSecond()
    val since = maxOf(from, now)
    return channels.mapNotNull { channel ->
        val programmes = guide[channel.key]
        val best = if (since >= to) Schedule.now(programmes, now)
            else Schedule.window(programmes, since, to).maxByOrNull { minOf(it.stop, to) - maxOf(it.start, since) }
        best?.let { channel to it }
    }
}

/** Esta noche's last lines, after the household's own ([told]): what is on [channels] tonight, those marked not twice. */
internal fun evening(channels: List<Channel>, guide: Guide, now: Long, told: List<TonightItem>, zone: ZoneId = ZoneId.systemDefault()): List<Pair<Channel, Programme>> {
    val marked = told.mapNotNullTo(HashSet()) { (it as? TonightItem.Marked)?.programme?.run { channel to start } }
    return primeTime(channels, guide, now, zone).filter { (channel, programme) -> (channel.key to programme.start) !in marked }.take(TONIGHT_ITEMS)
}

private const val AGENDA_DAYS = 7L
/** The evening's hours: the news over, the film on. */
private const val PRIME_FROM = 21
private const val PRIME_TO = 1

/** Recién añadidas: Jellyfin's films and series among the rows' [titles], the last to come first, [most] at most. */
internal fun newest(titles: Sequence<Title>, most: Int): List<Title> =
    titles.filter { it.elsewhere == null && it.special == null && (it.kind == Kind.SERIES || it.kind == Kind.MOVIE) && it.dateAdded != null }
        .distinctBy { it.id }.sortedByDescending { it.dateAdded }.take(most).toList()

/**
 * En directo's channel: a favourite with a programme on at [now], one with a picture first; else one watched lately ([recent],
 * the last first) with something on; else a first channel of the lineup's with something on ([LiveHero.firstChannels]).
 */
internal fun widgetChannel(live: LiveNow?, favourites: Favourites, recent: List<String>, now: Long): Channel? {
    val offered = live?.offered?.takeIf { it.isNotEmpty() } ?: return null
    fun on(channel: Channel) = Schedule.now(live.guide[channel.key], now)
    val theirs = favourites.of(offered).filter { on(it) != null }
    return theirs.firstOrNull { on(it)?.art != null } ?: theirs.firstOrNull()
        ?: recent.firstNotNullOfOrNull { key -> live.channel(key)?.takeIf { on(it) != null } }
        ?: LiveHero.firstChannels(offered, live.guide, now).firstOrNull()
}
