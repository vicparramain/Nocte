package com.nocte.tv.ui

import com.nocte.tv.ui.look.HintText
import com.nocte.tv.ui.look.LiveLead
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.R
import com.nocte.tv.jellyfin.AppCard
import com.nocte.tv.jellyfin.Fresh
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.LiveMark
import com.nocte.tv.jellyfin.ShelfMark
import com.nocte.tv.jellyfin.SpanishPlots
import com.nocte.tv.jellyfin.TileMark
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.VideoMark
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.jellyfin.spokenRating
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Reminders
import com.nocte.tv.live.Schedule
import com.nocte.tv.live.episodeId
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import com.nocte.tv.ui.look.SpotGrid
import com.nocte.tv.ui.look.SpotWords
import com.nocte.tv.ui.look.SpotlightChange
import com.nocte.tv.ui.look.SpotlightWords
import com.nocte.tv.ui.look.BegunBar
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import java.time.Instant
import java.time.ZoneId

/**
 * What Inicio's spotlight says (Brisa's hero, the kit's [SpotlightWords]): [eyebrow] in the accent over the title (why it is
 * here, its place in Top 10, what comes, where it is), with its service's logo ([service]) or the live dot ([live]) before
 * it; the title's logo, else its [name]; its [facts] in their order (else one [line] of them), the rating with its star
 * after them; its [tags] on their own line; its [plot]; a quieter [note] (what OK does, where that is not plain); how far
 * along ([progress], [remaining]). [key] tells one title from the next, for the change between them. A channel at the top
 * of Inicio without Jellyfin brings its mark ([channel], with the apps whose icons it may take).
 */
internal data class SpotText(val key: Any, val name: String, val logo: String? = null, val eyebrow: String? = null,
                             val line: String? = null, val rating: String? = null, val note: String? = null,
                             val progress: Float? = null, val remaining: String? = null,
                             val service: Pair<String?, String>? = null, val live: Boolean = false,
                             val plot: String? = null, val channel: Pair<Channel, LiveApps>? = null,
                             val facts: List<String> = emptyList(), val tags: List<String> = emptyList()) {
    /** Its words as the kit's head says them, the logo asked for at the spotlight's size ([request]). */
    fun words(request: (String) -> Any?): SpotWords = SpotWords(name, key, eyebrow, logo?.let(request),
        facts.ifEmpty { listOfNotNull(line) }, rating, tags, plot)
}

/**
 * The plot the ficha shows, here too (the household, 13 December 2026, after the spotlight had lost it in the redo: «he
 * perdido las sinopsis, ahora necesito un paso más de entrar a la ficha»): TMDb's Spanish where Jellyfin's reads as English,
 * from the moment it is found ([SpanishPlots.of], a state), else the title's own: an episode's its own, a title of the
 * household's services TMDb's premise. Null where there is none: the spotlight then says what it said before.
 */
internal fun plotOf(title: Title): String? = (SpanishPlots.of(title.id) ?: title.overview)?.takeIf { it.isNotBlank() }

/**
 * The focused card in the spotlight, as Vesper Home's showItem tells it: its title, its line (an episode's numbers and
 * name, else its facts), its plot (an episode's own), how far along and when it would end ([now], seconds since 1970),
 * over the eyebrow of what the row does not say: its place in Top 10 ([rank]), what comes of a followed series, the
 * service it is on, why it is suggested. A tile, a channel on now, another part's item, a service's card and a video tell
 * their own, with no plot.
 */
@Composable
internal fun cardSpot(title: Title, rank: Int?, live: LiveNow?, now: Long): SpotText {
    when (val special = title.special) {
        is TileMark -> return SpotText(title.id, title.name, line = tileCount(special),
            note = latestLine(special.latest, Home.TEXT_W, Type.note))
        is LiveMark -> {
            val channel = live?.channel(special.channel)
            val on = if (live == null || channel == null) null else Schedule.now(live.guide[channel.key], now)
            val facts = when {
                on != null -> listOfNotNull(timesOf(on), on.genre?.let { stringResource(it.label) })
                channel != null && channel.origin == Origin.APP -> listOf(inAppLine(channel, live.apps))
                else -> emptyList()
            }
            val next = if (live == null || channel == null) null else Schedule.after(live.guide[channel.key].orEmpty(), now)
            return SpotText(title.id, on?.let { fullTitle(it) } ?: special.channelName,
                eyebrow = special.channelName, live = true, facts = facts,
                note = next?.let { stringResource(R.string.live_next_line, clockOf(it.start), fullTitle(it)) },
                progress = on?.let { Schedule.progress(it, now) },
                remaining = on?.let { stringResource(R.string.left, spokenMinutes(Schedule.minutesLeft(it, now))) })
        }
        is ShelfMark -> return SpotText(title.id, title.name, logo = null, line = special.subtitle, progress = title.progress)
        is AppCard -> return SpotText(title.id, title.name, eyebrow = stringResource(R.string.app_card_eyebrow, special.serviceName),
            service = special.logo to special.serviceName, facts = appEpisode(title),
            note = stringResource(R.string.app_card_ok, special.serviceName), progress = title.progress,
            remaining = title.remainingMinutes?.let { remainingLine(it, now) })
        is VideoMark -> return SpotText(title.id, title.name, eyebrow = stringResource(R.string.row_youtube),
            service = special.logo to "YouTube", facts = videoFacts(special), note = stringResource(R.string.video_card_ok))
        null -> Unit
    }
    val mark = title.elsewhere
    val coming = title.coming
    val eyebrow = when {
        rank != null -> stringResource(R.string.top10_rank, rank)
        coming != null -> comingWords(coming) +
            if (mark == null && Reminders.has(episodeId(title.id.toString(), coming.season, coming.episode)))
                " · " + stringResource(R.string.reminder_episode_line) else ""
        mark != null -> stringResource(R.string.on_service, mark.serviceName)
        // Why it is suggested, else what is new in a series the household watches (its poster's chip, before)
        else -> title.reason ?: Freshness.series[title.id]?.let {
            stringResource(if (it == Fresh.SEASON) R.string.chip_new_season else R.string.chip_new_episode)
        }
    }
    val episode = if (title.kind == Kind.EPISODE) episodeLine(title) else emptyList()
    return SpotText(title.id, title.name, logo = title.logo, eyebrow = eyebrow,
        service = mark?.let { it.logo to it.serviceName },
        facts = episode.ifEmpty { factsOf(title) }, tags = if (episode.isEmpty()) tagsOf(title) else emptyList(),
        rating = if (episode.isEmpty()) title.rating?.let { spokenRating(it) } else null,
        plot = plotOf(title),
        note = mark?.let { stringResource(if (it.noted) R.string.elsewhere_ok_noted else R.string.elsewhere_ok, it.serviceName) },
        progress = title.progress?.takeIf { Marked.played(title.id) == null },
        remaining = title.remainingMinutes?.let { remainingLine(it, now) })
}

/**
 * "Quedan 1 h 12 min · termina a las 22:40" (Vesper Home's "1h 12m left · done by 22:40"); its plural is the hour's, for
 * "a la 1:10".
 */
@Composable
private fun remainingLine(minutes: Int, now: Long): String {
    val end = now + minutes * 60L
    val hour = Instant.ofEpochSecond(end).atZone(ZoneId.systemDefault()).hour
    return pluralStringResource(R.plurals.left_ends, hour, spokenMinutes(minutes), clockOf(end))
}

/**
 * A title's facts, the boards' order (Brisa's hero: «2026 · Drama · 1 h 52 min»): its year, its first genre, its length or
 * its seasons. Its age rating and its picture's and sound's marks are its tags ([tagsOf]), on their own line.
 */
@Composable
internal fun factsOf(title: Title): List<String> = buildList {
    title.year?.let { add(it.toString()) }
    title.genres.firstOrNull()?.let { add(it) }
    if (title.kind == Kind.SERIES) title.seasons?.let { add(pluralSeasons(it)) }
    else title.minutes?.let { add(spokenMinutes(it)) }
}

/** A title's tags: its age rating, then its picture's and its sound's marks (4K, HDR, 5.1). */
internal fun tagsOf(title: Title): List<String> = listOfNotNull(title.ageRating) + title.badges

/** An episode's numbers and name: «T1 · E4», «La saeta»; the next one, «Siguiente · T3 · E1». */
@Composable
private fun episodeLine(title: Title): List<String> {
    val numbers = if (title.season != null && title.episode != null) stringResource(R.string.season_episode, title.season,
        title.episode) else null
    if (title.nextUp && numbers != null) return listOf(stringResource(R.string.next_episode, numbers))
    return listOfNotNull(numbers, title.episodeName)
}

/** A service's card's episode as its app names it, else whose it is. */
@Composable
private fun appEpisode(title: Title): List<String> {
    val numbers = if (title.season != null && title.episode != null) stringResource(R.string.season_episode, title.season,
        title.episode) else null
    val lead = if (title.nextUp && numbers != null) stringResource(R.string.next_episode, numbers) else numbers
    return listOfNotNull(lead, title.episodeName)
}

/** A video's channel and length: «Canal de alguien · 12 min». */
private fun videoFacts(mark: VideoMark): List<String> {
    val minutes = ((mark.durationMs + 30_000L) / 60_000L).toInt()
    return listOfNotNull(mark.author, minutes.takeIf { it > 0 }?.let(::spokenMinutes))
}

/**
 * Inicio's spotlight's words (Brisa's hero, make.py's hero_words): the kit's head ([SpotlightWords]) at its grid
 * ([SpotGrid.HERO]), [compact] over the open rows (a smaller title, two lines of plot, within [COMPACT_ROOM]); a new
 * title, or the same at its other size, changes as every head does ([SpotlightChange]), once its logo is there.
 */
@Composable
internal fun InicioSpotlight(text: SpotText?, compact: Boolean, modifier: Modifier = Modifier) {
    val context = LocalPlatformContext.current
    SpotlightChange(text?.let { it to compact }, key = { (spot, small) -> spot.key to small },
        logo = { (spot, _) -> spot.logo?.let { spotLogoRequest(context, it) } }, modifier = modifier) { (spot, small) ->
        val words = remember(spot) { spot.words { spotLogoRequest(context, it) } }
        SpotlightWords(words, grid = SpotGrid.HERO, compact = small, room = if (small) COMPACT_ROOM else SpotGrid.HERO.room,
            lead = spotLead(spot), more = spotMore(spot))
    }
}

/**
 * Over the open shelves, the words' room: from the grid's top to the compact window's foot, where the shelves start, so the
 * logo never reaches them; a title that would need more gives up lines of its plot first.
 */
private const val COMPACT_ROOM = Home.HERO_COMPACT_TOP + Home.HERO_COMPACT_H - 168

/** A channel's mark before the spotlight's eyebrow (Inicio without Jellyfin), the guide's rows' size. */
private const val SPOT_MARK = 44
private const val SPOT_MARK_RADIUS = 10

/** What stands before the eyebrow: a channel's mark, the kit's tag of what is on the air, a service's logo; null where nothing does. */
internal fun spotLead(text: SpotText): (@Composable RowScope.() -> Unit)? {
    // A service with no logo at hand is named by the eyebrow alone: never a letter in its place
    val service = text.service?.takeIf { it.first != null }
    if (text.channel == null && !text.live && service == null) return null
    return {
        text.channel?.let { (channel, apps) ->
            ChannelMark(channel, apps, side = SPOT_MARK, radius = SPOT_MARK_RADIUS)
            Spacer(Modifier.width(Space.S16.dp))
        }
        if (text.live) {
            LiveLead(stringResource(R.string.live_no_guide))
        }
        service?.let { (logo, name) ->
            ServiceMark(logo, name)
            Spacer(Modifier.width(Space.S16.dp))
        }
    }
}

/** Under the plot: the note (what OK does), and a begun title's bar ([BegunBar], the ficha's) with what is left beside it. */
internal fun spotMore(text: SpotText): (@Composable ColumnScope.() -> Unit)? {
    val progress = text.progress
    if (text.note == null && progress == null && text.remaining == null) return null
    return {
        text.note?.let {
            HintText(it, Modifier.padding(top = Space.S12.dp), style = Type.note)
        }
        if (progress != null || text.remaining != null) {
            Row(Modifier.padding(top = Space.S20.dp), verticalAlignment = Alignment.CenterVertically) {
                if (progress != null) {
                    BegunBar(progress)
                    Spacer(Modifier.width(Space.S20.dp))
                }
                text.remaining?.let { BasicText(it, style = Type.note, maxLines = 1) }
            }
        }
    }
}

/**
 * The spotlight's logo as it is asked for (the preload's too, so it is found in memory): Jellyfin's at the spotlight's
 * own size (its listing asks for a smaller one, which drawn as large as Vesper Home's would blur), whole within it.
 */
internal fun spotLogoRequest(context: coil3.PlatformContext, url: String): ImageRequest =
    ImageRequest.Builder(context).data(spotLogo(url)).size(Home.LOGO_W, Home.LOGO_H).scale(Scale.FIT).build()

private fun spotLogo(url: String): String = if (!url.contains("maxWidth=")) url
    else url.replace(MAX_WIDTH, "maxWidth=${Home.LOGO_W}").replace(MAX_HEIGHT, "maxHeight=${Home.LOGO_H}")

private val MAX_WIDTH = Regex("maxWidth=\\d+")
private val MAX_HEIGHT = Regex("maxHeight=\\d+")

/** "Nueva temporada · llega el 16 de enero": what comes of a followed series, as its hero said it. */
@Composable
private fun comingWords(coming: com.nocte.tv.jellyfin.Coming): String = comingLine(coming)
