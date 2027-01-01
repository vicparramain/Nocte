package com.nocte.tv.ui

import com.nocte.tv.jellyfin.Kind
import android.content.res.Resources
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.dream.skyWords
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.ShelfMark
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Schedule
import com.nocte.tv.music.MusicHub
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LiveTag
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.SlimArt
import com.nocte.tv.ui.look.SlimIcon
import com.nocte.tv.ui.look.WidgetArt
import com.nocte.tv.ui.look.WidgetCaption
import com.nocte.tv.ui.look.WidgetDay
import com.nocte.tv.ui.look.WidgetEntries
import com.nocte.tv.ui.look.WidgetEntry
import com.nocte.tv.ui.look.WidgetGrid
import com.nocte.tv.ui.look.WidgetHour
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.WidgetLines
import com.nocte.tv.ui.look.WidgetNext
import com.nocte.tv.ui.look.WidgetPosterRow
import com.nocte.tv.ui.look.WidgetPosters
import com.nocte.tv.ui.look.WidgetShape
import com.nocte.tv.ui.look.WidgetSkies
import com.nocte.tv.ui.look.WidgetSky
import com.nocte.tv.ui.look.WidgetSlim
import com.nocte.tv.ui.look.WidgetSong
import com.nocte.tv.ui.look.WidgetTower
import com.nocte.tv.ui.look.WidgetWaiting
import com.nocte.tv.ui.look.WidgetWords
import com.nocte.tv.ui.look.widgetArtLines
import com.nocte.tv.ui.look.widgetArtSize
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.SkyDay
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/*
 * Each widget as it is drawn from its [WidgetData], as wide and as high as the household made it ([WidgetShape]) and in its states
 * (what it shows, waiting, with nothing to say), of the kit's pieces alone (ui/look/WidgetParts.kt). Where they stand is the
 * desktop's (DeskWidgets.kt); what a press opens, the mini apps' (MiniApp.kt).
 */

private val WidgetSize.shape: WidgetShape get() = WidgetShape.of(w, h)

/** What the widget [kind] shows inside its card of [size]; [key], the music's control the arrows are on. [at]: a still clock (the shots). */
@Composable
internal fun BoxScope.WidgetFace(kind: WidgetKind, size: WidgetSize, data: WidgetData, at: LocalDateTime? = null, key: SongKey? = null) = when (kind) {
    WidgetKind.WEATHER -> WeatherFace(size, at)
    WidgetKind.ASK -> Said(kind, size, stringResource(R.string.widget_ask_title), stringResource(R.string.widget_ask_line))
    WidgetKind.MUSIC -> MusicFace(size, data, key)
    WidgetKind.GAME -> data.game?.let { GameFace(size, it) } ?: Nothing(kind, size, data.ready)
    WidgetKind.LIVE -> ChannelWidget(size, data)
    WidgetKind.MY_LIST -> PostersFace(kind, size, data.list, data.ready, data.saved)
    WidgetKind.ADDED -> PostersFace(kind, size, data.added, data.ready)
    WidgetKind.TONIGHT -> if (data.tonight.isEmpty() && data.evening.isEmpty()) Nothing(kind, size, data.ready)
        else WidgetEntries(size.w, size.h, (data.tonight.map { WidgetEntry(it.icon, it.name, tonightLine(it)) } +
            data.evening.map { (channel, programme) -> WidgetEntry(Icons.live, programme.title, clockOf(programme.start) + SEPARATOR + channel.name) })
            .take(WidgetLines.fit(size.w, size.h))) { Caption(kind, size) }
    WidgetKind.COMING -> if (data.coming.none) Nothing(kind, size, data.ready)
        else WidgetEntries(size.w, size.h, comingItems(data.coming, WidgetLines.fit(size.w, size.h)).map { WidgetEntry(it.icon, it.name, comingParts(it).joinToString(SEPARATOR)) }) { Caption(kind, size) }
}

/** A widget's name, and its icon. */
internal val WidgetKind.words: Int get() = when (this) {
    WidgetKind.WEATHER -> R.string.widget_weather
    WidgetKind.MY_LIST -> R.string.place_my_list
    WidgetKind.MUSIC -> R.string.place_music
    WidgetKind.TONIGHT -> R.string.widget_tonight
    WidgetKind.COMING -> R.string.widget_coming
    WidgetKind.ADDED -> R.string.widget_added_title
    WidgetKind.GAME -> R.string.widget_game
    WidgetKind.LIVE -> R.string.place_live
    WidgetKind.ASK -> R.string.ask_pill
}

internal val WidgetKind.icon: ImageVector get() = when (this) {
    WidgetKind.TONIGHT -> Icons.clock
    WidgetKind.COMING -> Icons.calendar
    WidgetKind.ADDED -> Icons.star
    WidgetKind.WEATHER -> Icons.cloudSun
    WidgetKind.MY_LIST -> Icons.bookmark
    WidgetKind.MUSIC -> MusicIcons.note
    WidgetKind.GAME -> Icons.game
    WidgetKind.LIVE -> Icons.live
    WidgetKind.ASK -> Icons.spark
}

/** What it is, and how many things it holds ([count]); one cell wide, its icon and the figure alone. */
@Composable
private fun Caption(kind: WidgetKind, size: WidgetSize, count: Int? = null, onArt: Boolean = false) =
    WidgetCaption(kind.icon, if (size.w == 1) count?.toString().orEmpty() else stringResource(kind.words) + (count?.let { SEPARATOR + it } ?: ""), onArt = onArt)

/** A sentence and a quieter one, in whatever room there is. */
@Composable
private fun Said(kind: WidgetKind, size: WidgetSize, title: String, line: String) = when (size.shape) {
    WidgetShape.SLIM -> WidgetSlim(size.w, title, line) { SlimIcon(kind.icon) }
    WidgetShape.TOWER -> WidgetTower(null, title) { Caption(kind, size) }
    else -> WidgetWords(title, line) { Caption(kind, size) }
}

/** What [kind] shows with nothing to say: its wait until everything is read, then a sentence of its own. */
@Composable
private fun Nothing(kind: WidgetKind, size: WidgetSize, ready: Boolean) {
    if (!ready) return WidgetWaiting(size.shape) { Caption(kind, size) }
    val (title, line) = when (kind) {
        WidgetKind.MY_LIST -> R.string.widget_list_none to R.string.widget_list_none_line
        WidgetKind.MUSIC -> R.string.music_nothing_playing to R.string.widget_music_none_line
        WidgetKind.TONIGHT -> R.string.widget_tonight_none to R.string.widget_tonight_none_line
        WidgetKind.COMING -> R.string.widget_coming_none to R.string.widget_coming_none_line
        WidgetKind.ADDED -> R.string.widget_added_none to R.string.widget_added_none_line
        WidgetKind.GAME -> R.string.widget_game_none to R.string.widget_game_none_line
        WidgetKind.LIVE -> R.string.widget_live_none to R.string.widget_live_none_line
        else -> R.string.widget_weather_none to R.string.widget_weather_none_line
    }
    Said(kind, size, stringResource(title), stringResource(line))
}

/** Titles by their posters, as many as fit, and how many there are ([saved]); in one line, their names. */
@Composable
private fun PostersFace(kind: WidgetKind, size: WidgetSize, titles: List<Title>, ready: Boolean, saved: Int? = null) {
    if (titles.isEmpty()) return Nothing(kind, size, ready)
    if (size.shape == WidgetShape.SLIM) return WidgetSlim(size.w, stringResource(kind.words), titles.take(NAMES).joinToString(SEPARATOR) { it.name },
        saved?.toString()) { SlimIcon(kind.icon) }
    val side = WidgetPosters.w(size.w)
    WidgetPosterRow(size.w, size.h, titles.size, { Caption(kind, size, saved) }) { index ->
        ShelfPicture(titles[index].art, side, side * 3 / 2, Modifier.matchParentSize(), plainCoverOf(titles[index]))
    }
}

/** The game left last, by its picture. */
@Composable
private fun GameFace(size: WidgetSize, game: Title) {
    val (w, h) = widgetArtSize(size.w, size.h)
    if (size.shape == WidgetShape.SLIM) return WidgetSlim(size.w, game.name, gameLine(game), mark = {
        SlimArt(wide = true) { ShelfPicture(game.art, w, h, Modifier.matchParentSize(), plainCoverOf(game)) }
    })
    WidgetArt(size.w, size.h, game.name, gameLine(game), { onArt -> Caption(WidgetKind.GAME, size, onArt = onArt) }) {
        ShelfPicture(game.art, w, h, Modifier.matchParentSize(), plainCoverOf(game))
    }
}

@Composable
internal fun gameLine(title: Title): String? = (title.special as? ShelfMark)?.let { mark -> mark.savedAt?.let { savedWords(it) } ?: mark.subtitle }

/** What is on a channel now, over its picture, and what comes next where there is room; the channel's own face where it has none. */
@Composable
private fun ChannelWidget(size: WidgetSize, data: WidgetData) {
    val live = data.live
    val channel = data.channel
    if (live == null || channel == null) return Nothing(WidgetKind.LIVE, size, data.ready)
    val on = data.on
    val line = on?.let { channel.name + SEPARATOR + stringResource(R.string.desk_until, clockOf(it.stop)) }
    val art = on?.art
    val slim = size.shape == WidgetShape.SLIM
    // With no picture of what is on, the channel's logo stands whole beside the words, as a song's cover does, never under them
    // Its foot says what comes next and at what time: only without it is there an «until»
    val told = on != null && !slim && (size.shape != WidgetShape.TOWER || size.w > 1) && nextOf(on, live.guide[channel.key]) != null
    if (art == null || slim) return WidgetSong(size.w, size.h, on?.title ?: channel.name, if (told) channel.name else line ?: stringResource(R.string.place_live), queued = false,
        playing = false, { Caption(WidgetKind.LIVE, size) }, foot = on?.let { { ChannelNext(it, live.guide[channel.key]) } }) {
        val side = WidgetGrid.songCover(size.w, size.h)
        ChannelFace(channel, live.apps, side, side, WidgetGrid.SONG_RADIUS.dp, Modifier.matchParentSize())
    }
    val lines = widgetArtLines(size.w, size.h)
    val next = remember(on, live, lines) {
        Schedule.window(live.guide[channel.key], on.stop, on.stop + NEXT_S).filter { it.start >= on.stop }.take(lines).map { clockOf(it.start) to it.title }
    }
    WidgetArt(size.w, size.h, on.title, line, { onArt -> if (onArt && size.w > 1) LiveTag(stringResource(R.string.place_live)) else Caption(WidgetKind.LIVE, size, onArt = onArt) }, next) {
        val (w, h) = widgetArtSize(size.w, size.h)
        ShelfPicture(artAt(art, maxOf(w, Server.LANDSCAPE_W), maxOf(h, Server.LANDSCAPE_H)), w, h, Modifier.matchParentSize())
    }
}

/** What comes right after [on] among its channel's [programmes]. */
private fun nextOf(on: Programme, programmes: List<Programme>?): Programme? = programmes?.let { Schedule.after(it, on.start) }?.takeIf { it.start - on.stop < NEXT_S }

/** How far [on] has gone, and what comes after it on its channel ([programmes]). */
@Composable
private fun ChannelNext(on: Programme, programmes: List<Programme>) {
    val next = remember(on, programmes) { nextOf(on, programmes)?.let { clockOf(it.start) to it.title } }
    WidgetNext(Schedule.progress(on, rememberLiveNow()), next)
}

/** What sounds (a song, an episode, the radio), else what was listened to last, with its controls ([songKeys]), the arrows on [key]. */
@Composable
private fun MusicFace(size: WidgetSize, data: WidgetData, key: SongKey?) {
    val song = songNow() ?: data.listening?.let { SongNow(it.name, songFailure() ?: (it.special as? ShelfMark)?.subtitle, it.art) } ?: return Nothing(WidgetKind.MUSIC, size, data.ready)
    val keys = songKeys(WidgetSpot(WidgetKind.MUSIC, 0, 0, size), data)
    WidgetSong(size.w, size.h, song.name, song.line, songSounds(), MusicHub.playing, { Caption(WidgetKind.MUSIC, size) },
        keys.map { GroupButton(it.icon, stringResource(it.words), key = it) }, keys.indexOf(SongKey.on(keys, key))) {
        MusicCover(song.cover, maxOf(WidgetGrid.songCover(size.w, size.h), Server.LANDSCAPE_H), Modifier.matchParentSize(), plate = song.plate, outside = song.outside, seed = song.name)
        LoadingMark(songComing(), Modifier.matchParentSize(), MarkSize.SMALL, halo = Look.Player.knobShadow)
    }
}

/** One of Esta noche's things: its icon and its name, */
internal val TonightItem.icon: ImageVector get() = when (this) {
    is TonightItem.Episode -> Icons.tv
    is TonightItem.Marked -> Icons.live
    is TonightItem.Added -> Icons.star
}

internal val TonightItem.name: String get() = when (this) {
    is TonightItem.Episode -> series.name
    is TonightItem.Marked -> programme.title
    is TonightItem.Added -> title.name
}

/** and what it is: «Episodio nuevo · T2 · E1», «22:30 · Canal 4», «Añadida hoy». */
internal fun tonightLine(resources: Resources, item: TonightItem): String = when (item) {
    is TonightItem.Episode -> resources.getString(R.string.widget_new) + SEPARATOR + resources.getString(R.string.season_episode, item.coming.season, item.coming.episode)
    is TonightItem.Marked -> clockOf(item.programme.start) + SEPARATOR + item.programme.channelName
    is TonightItem.Added -> resources.getString(R.string.widget_added)
}

@Composable
private fun tonightLine(item: TonightItem) = tonightLine(LocalContext.current.resources, item)

private val ComingItem.icon: ImageVector get() = if (this is ComingItem.Titled && title.kind == Kind.SERIES) Icons.tv else Icons.film

private val ComingItem.name: String get() = when (this) {
    is ComingItem.Titled -> title.name
    is ComingItem.Cinema -> film.name
}

/** When it comes, what of it and where: «16 ene», «T3», «Netflix»; «Mañana», «En cines». */
@Composable
internal fun comingParts(item: ComingItem): List<String> {
    val locale = LocalConfiguration.current.locales[0]
    val day = comingDay(item.day)?.replaceFirstChar { it.titlecase(locale) }
    return when (item) {
        is ComingItem.Titled -> listOfNotNull(day, item.title.coming?.let { comingNumbers(it) }, item.title.elsewhere?.serviceName)
        is ComingItem.Cinema -> listOfNotNull(day, stringResource(R.string.premiere_cinema))
    }
}

/** «Miércoles, 30 de diciembre», as the desktop's clock says it. */
@Composable
internal fun dayWords(now: LocalDateTime): String {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = stringResource(R.string.reposo_date)
    return remember(now.toLocalDate(), pattern, locale) {
        runCatching { now.format(DateTimeFormatter.ofPattern(pattern, locale)) }.getOrDefault("").replaceFirstChar { it.titlecase(locale) }
    }
}

/** A day of the forecast by its name: «Hoy», «Viernes», or [short], «Vie». */
@Composable
internal fun skyDayName(day: SkyDay, today: LocalDate, short: Boolean = false): String {
    val date = Instant.ofEpochSecond(day.at).atZone(ZoneId.systemDefault()).toLocalDate()
    if (date == today) return stringResource(R.string.sky_today)
    val locale = LocalConfiguration.current.locales[0]
    return date.dayOfWeek.getDisplayName(if (short) TextStyle.SHORT else TextStyle.FULL, locale).removeSuffix(".").replaceFirstChar { it.titlecase(locale) }
}

/** Where a day's low and high stand within all of [days], 0 to 1. */
internal fun spanOf(day: SkyDay, days: List<SkyDay>): Pair<Float, Float> {
    val low = days.minOf { it.low }
    val wide = (days.maxOf { it.high } - low).coerceAtLeast(1.0)
    return ((day.low - low) / wide).toFloat() to ((day.high - low) / wide).toFloat()
}

/** The icon of an hour's sky, by the sun of its own day. */
internal fun hourIcon(sky: Sky, code: Int, day: Boolean): ImageVector = skyIcon(sky.copy(code = code), if (day) sky.sunrise else sky.sunset)

/** The sky now, the next hours and days, of the last forecast heard while it is recent; the sun's next turn where it brought no hours. */
@Composable
private fun WeatherFace(size: WidgetSize, at: LocalDateTime?) {
    minuteNow()
    val wall = System.currentTimeMillis() / 1000
    val epoch = at?.atZone(ZoneId.systemDefault())?.toEpochSecond() ?: wall
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, wall) ?: return Nothing(WidgetKind.WEATHER, size, ready = !WeatherKeeper.waiting)
    val hours = sky.next(epoch, WidgetSkies.hours(size.w, size.h)).map { hour ->
        WidgetHour(Instant.ofEpochSecond(hour.at).atZone(ZoneId.systemDefault()).hour.toString(), hourIcon(sky, hour.code, sky.dayAt(hour)), Weather.degrees(hour.temperature))
    }
    val today = remember(epoch / 60) { Instant.ofEpochSecond(epoch).atZone(ZoneId.systemDefault()).toLocalDate() }
    val days = sky.days.filter { it.at + 86_400 > epoch }.take(WidgetSkies.days(size.w, size.h)).map { day ->
        val (from, to) = spanOf(day, sky.days)
        WidgetDay(skyDayName(day, today, short = size.w == 2), hourIcon(sky, day.code, day = true), Weather.degrees(day.low), Weather.degrees(day.high), from, to)
    }
    val sun = when {
        epoch < sky.sunrise -> stringResource(R.string.widget_sunrise, clockOf(sky.sunrise))
        epoch < sky.sunset -> stringResource(R.string.widget_sunset, clockOf(sky.sunset))
        else -> null
    }
    val range = sky.today(epoch)?.let { stringResource(R.string.sky_range, Weather.degrees(it.low), Weather.degrees(it.high)) }
    WidgetSky(size.w, size.h, skyIcon(sky, epoch), stringResource(skyWords(Weather.kindOf(sky.code))), Weather.degrees(sky.temperature), range, hours, days, sun)
}

/** How many names one line tells, and how far on a channel's next programmes are looked for. */
private const val NAMES = 4
private const val NEXT_S = 12 * 3600L
