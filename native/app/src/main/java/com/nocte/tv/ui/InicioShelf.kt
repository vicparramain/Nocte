package com.nocte.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nocte.tv.R
import com.nocte.tv.Tuning
import com.nocte.tv.daily.ComingDay
import com.nocte.tv.daily.Upcoming
import com.nocte.tv.jellyfin.Shelf
import com.nocte.tv.jellyfin.AppCard
import com.nocte.tv.jellyfin.Coming
import com.nocte.tv.jellyfin.InicioRows
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.LiveMark
import com.nocte.tv.jellyfin.Row as MediaRowData
import com.nocte.tv.jellyfin.RowShape
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.ShelfMark
import com.nocte.tv.jellyfin.TileMark
import com.nocte.tv.jellyfin.VideoMark
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.LibraryArt
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Schedule
import com.nocte.tv.ui.look.givesWay
import com.nocte.tv.ui.look.seenMark
import com.nocte.tv.ui.look.RANKED_POSTER_H
import com.nocte.tv.ui.look.RankedPoster
import com.nocte.tv.ui.look.picture
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.CardWords
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.CARD_WORDS_GAP
import com.nocte.tv.ui.look.ContinueCard
import com.nocte.tv.ui.look.StillCard
import com.nocte.tv.ui.look.CardNumber
import com.nocte.tv.ui.look.LineWays
import com.nocte.tv.ui.look.cardRest
import com.nocte.tv.ui.look.cardRim
import com.nocte.tv.ui.look.footDrop
import com.nocte.tv.ui.look.stillCardHeight
import com.nocte.tv.ui.look.GenreArt
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.ServiceTile
import com.nocte.tv.ui.look.CARD_RADIUS
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.cinemaRing
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.pressed
import com.nocte.tv.ui.look.rememberFocusGlide
import java.time.LocalDate

/**
 * How a row of Inicio shows as one of Vesper Home's shelves (HomeActivity's shelves box): Seguir viendo as its continue
 * cards, the rows of tiles (Bibliotecas, Explorar por género) as its service tiles, the covers of Seguir escuchando
 * square, the rows of titles as posters, and the landscape rows (channels, videos, games) as its 16:9 title cards.
 * Posters, not Vesper Home's 16:9 cards, for films and series: a poster cut to 16:9 showed a band of it, and the
 * household found them worse than Inicio's posters (13 December 2026: «era mejor como póster»).
 */
internal enum class ShelfKind { CONTINUE, POSTERS, TITLES, TILES, COVERS }

internal fun shelfKind(row: MediaRowData): ShelfKind = when {
    row.key == InicioRows.CONTINUE -> ShelfKind.CONTINUE
    row.shape == RowShape.TILE -> ShelfKind.TILES
    row.shape == RowShape.COVER -> ShelfKind.COVERS
    row.shape == RowShape.POSTER -> ShelfKind.POSTERS
    else -> ShelfKind.TITLES
}

/**
 * A poster of the shelves: the one poster of the whole app (CardShape.POSTER, 288 by 432 since 13 December 2026, the
 * household's choice), its corners and its ground the standard card's ([com.nocte.tv.ui.look.LiftCard]'s).
 */
private val POSTER = CardShape.POSTER
/** A square cover of the shelves (Seguir escuchando): Música's covers (CardShape.MUSIC), their size and corners. */
private val COVER = CardShape.MUSIC
/** A cover's words under it, as every card's with words (PosterCard's): 18 under its picture, its name and its line. */
private const val COVER_WORDS_GAP = CARD_WORDS_GAP
private const val COVER_WORDS_H = 28 + 26

/**
 * A shelf's cards' height: the cards' frames (their picture and 6 px round it), and the words under a landscape card
 * ([stillCardHeight]), a cover and a [ranked] poster.
 */
private fun cardsHeight(kind: ShelfKind, ranked: Boolean) = when (kind) {
    ShelfKind.CONTINUE -> Cinema.CW_H + 2 * Cinema.PAD
    ShelfKind.TITLES -> stillCardHeight(Cinema.TILE_W) + Cinema.PAD
    ShelfKind.POSTERS -> (if (ranked) RANKED_POSTER_H else POSTER.h + Cinema.PAD) + Cinema.PAD
    ShelfKind.COVERS -> COVER.h + Cinema.PAD + COVER_WORDS_GAP + COVER_WORDS_H
    else -> Cinema.TILE_H + 2 * Cinema.PAD
}

/** A shelf from its heading to the next one's; none for a row still waiting to be filled, which takes no room. */
internal fun shelfHeight(row: MediaRowData): Int =
    if (row.pending) 0 else Home.HEADING_H + rowTop(shelfKind(row)) + cardsHeight(shelfKind(row), row.ranked) + Home.ROW_BOTTOM + Home.SHELF_TAIL

/**
 * The room between a shelf's heading and its cards' frames: the boards' heading-to-picture ([CardShape.titleToCards]) less
 * the heading's box and the frame's own room round the picture ([Cinema.PAD]): 16:9 cards 58 under the heading's top.
 */
private fun rowTop(kind: ShelfKind): Int = when (kind) {
    ShelfKind.CONTINUE, ShelfKind.TITLES, ShelfKind.TILES -> CardShape.LAND.titleToCards - Home.HEADING_H - Cinema.PAD
    ShelfKind.COVERS -> CardShape.COVER.titleToCards - Home.HEADING_H - Cinema.PAD
    else -> Home.ROW_TOP
}

/**
 * A title's picture on a 16:9 card: a landscape row's own; on a poster row its backdrop at the card's size (Jellyfin's
 * cut to it, TMDb's smallest), else its poster; another part's item, a channel, a tile or a video, its own.
 */
internal fun shelfArt(row: MediaRowData, title: Title): String? = when {
    title.special != null || row.shape == RowShape.LANDSCAPE -> title.art
    else -> title.backdrop?.let(::cardBackdrop) ?: title.art
}

/** A backdrop's address at a card's size. */
internal fun cardBackdrop(url: String): String = when {
    "fillWidth=" in url -> LibraryArt.sized(url, Server.LANDSCAPE_W, Server.LANDSCAPE_H)
    "image.tmdb.org/t/p/" in url -> url.replace(TMDB_SIZE, "/t/p/w300/")
    else -> url
}

private val TMDB_SIZE = Regex("/t/p/[a-z0-9]+/")

/** A row's cards composed ahead as the column brings it near: those in sight, a poster row's six and one more. */
private const val ROW_AHEAD = 7

/**
 * One of Inicio's shelves (HomeActivity's rows of the shelves box): its heading, every row's ([RowHeading]), with its
 * note and while it holds the focus where it stands ("2 de 5", read where it is drawn: a move along the row recomposes
 * nothing else); its cards from the shelves' edge, the focused one settling there as Netflix keeps it, those before it
 * fading out as they slide past; Left on the first and Right on the last keep the focus with Vesper Home's nudge. A card
 * its menu takes off fades out where it was as the rest close up (until 13 December 2026 it vanished and the rest
 * jumped). The cards take the focus only while the shelves are [open] (read where the focus asks: opening composes no row
 * again). [focus] keeps where the row was left; [home] brings it back to its first card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeShelf(row: MediaRowData, focus: RowFocus, at: () -> Int?, open: () -> Boolean, live: LiveNow?, now: Long, home: Int,
                       onFocused: (Int, Title) -> Unit, onClick: (Title) -> Unit, onLongClick: ((Title) -> Unit)?,
                       modifier: Modifier = Modifier) {
    val kind = shelfKind(row)
    Column(modifier.fillMaxWidth().height(shelfHeight(row).dp)) {
        ShelfHeading(row, at)
        Spacer(Modifier.height(rowTop(kind).dp))
        // As the column brings a row near, its cards in sight are composed ahead with it, between frames, rather than in
        // the frame it comes into sight (Compose's own: the first two)
        val rowState = rememberLazyListState(prefetchStrategy = remember { LazyListPrefetchStrategy(ROW_AHEAD) })
        HomeReset(home, rowState)
        // The cards' frames hold 6 px of room round their picture: the pictures start at the shelves' edge, Seguir viendo's
        // the boards' 32 apart
        val lead = Cinema.EDGE - Cinema.PAD
        val gap = ((if (kind == ShelfKind.CONTINUE) Cinema.CW_GAP else Cinema.GAP) - 2 * Cinema.PAD).dp
        val density = LocalDensity.current
        val pivot = remember(lead, density) { RowPivot(with(density) { lead.dp.toPx() }) }
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            LightRow(state = rowState,
                modifier = Modifier.fillMaxWidth().height(cardsHeight(kind, row.ranked).dp).then(focus.row(list = rowState)),
                contentPadding = PaddingValues(start = lead.dp, end = lead.dp),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top) {
                itemsIndexed(row.titles, key = { _, title -> title.id }) { index, title ->
                    // Where the card stands: taken off by its menu it fades out there, the rest closing up along a glide
                    // (Motion's); before the focused one it fades as it slides past the shelves' edge
                    val place = Modifier
                        .then(givesWay())
                        .leavingFade(rowState, index, gap)
                    val focusing = focus.card(index, row.titles.size)
                        .focusProperties { canFocus = open() }
                        .nudge(first = index == 0, last = index == row.titles.lastIndex)
                    val card = place.then(focusing)
                    // A tile, a channel or a video is no title of Jellyfin's: no card's menu; a service's card in Seguir
                    // viendo has its own (Seguir en, Ocultar de Seguir viendo), another part's item its part's (Inicio's)
                    val held = onLongClick?.takeIf { title.special == null || title.special is AppCard || title.special is ShelfMark }
                        ?.let { menu -> { menu(title) } }
                    val focused: (Boolean) -> Unit = { if (it) onFocused(index, title) }
                    when (kind) {
                        ShelfKind.CONTINUE -> ContinueShelfCard(title, card, held, focused) { onClick(title) }
                        ShelfKind.TILES -> ServiceTile(title.name, (title.special as? TileMark)?.let { tileCount(it) },
                            onClick = { onClick(title) }, modifier = card, onFocused = focused,
                            art = genreOf(title)?.let { genre -> { GenreArt(genre, Modifier.matchParentSize(), tile = true) } } ?: title.art?.takeIf { Tuning.on("pictures") }?.let { url ->
                                { ShelfPicture(url, Server.TILE_W, Server.TILE_H, Modifier.matchParentSize()) }
                            })
                        ShelfKind.COVERS -> CoverCard(title.name, (title.special as? ShelfMark)?.subtitle, onClick = { onClick(title) },
                            modifier = place, focus = focusing, onLongClick = held, onFocused = focused) {
                            ShelfPicture(title.art, COVER_REQUEST, COVER_REQUEST, Modifier.matchParentSize(), plainCoverOf(title))
                        }
                        // Top 10: each poster with its place under it (Brisa's board 17)
                        ShelfKind.POSTERS -> if (row.ranked) RankedTitleCard(index + 1, title, card, onLongClick = held,
                                onFocused = focused) { onClick(title) }
                            else PosterShelfCard(row, title, card, held, focused) { onClick(title) }
                        ShelfKind.TITLES -> TitleShelfCard(row, title, live, now, card, held, focused) { onClick(title) }
                    }
                }
            }
        }
    }
}

/** The genre a tile of Explorar por género opens; null for any other card. */
internal fun genreOf(title: Title?): String? = ((title?.special as? TileMark)?.shelf as? Shelf.Genre)?.name

/** A cover's picture is asked for at Música's cards' size, as the preload does (CardShape.COVER). */
private const val COVER_REQUEST = 360

/**
 * The shelf's heading, every row's ([RowHeading]: the AI's spark before an AI row's name, its name in capitals), then
 * lighter its note and, while the shelf holds the focus ([at], read here alone), where it stands and its line after it
 * (Próximamente's: Avísame).
 */
@Composable
private fun ShelfHeading(row: MediaRowData, at: () -> Int?) {
    // The note is made where it composes (RowHeading's note): a press along the row composes that note alone, never the
    // heading round it
    val resources = LocalContext.current.resources
    val count = row.titles.size
    RowHeading(row.title, Modifier.padding(horizontal = Cinema.EDGE.dp), spark = row.spark, at = at, of = count, note = {
        listOfNotNull(row.note, row.caption?.takeIf { at() != null }).joinToString("  ·  ")
    })
}

/**
 * Seguir viendo's card: the kit's plate ([ContinueCard]), its picture and how far along, at its right
 * its name and where the household is; a service's card keeps its service's logo on its picture, and its picture (Watch
 * Next's, its title in it).
 */
@Composable
private fun ContinueShelfCard(title: Title, modifier: Modifier, onLongClick: (() -> Unit)?, onFocused: (Boolean) -> Unit,
                              onClick: () -> Unit) {
    val app = title.special as? AppCard
    // A watched mark set here (a card's menu) clears the resume point in Jellyfin: no bar from then on
    val progress = title.progress?.takeIf { Marked.played(title.id) == null } ?: 0f
    ContinueCard(title.name, continueLine(title), onClick = onClick, modifier = modifier, progress = progress,
        onLongClick = onLongClick, onFocused = onFocused) {
        ShelfPicture(title.art, Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize(), coverOf(title))
        app?.let { CardServiceMark(it.logo, it.serviceName) }
    }
}

/** Where the household is in a title of Seguir viendo: "T1 · E4 · quedan 23 min", "Siguiente · T3 · E1", "Netflix · quedan 1 h". */
@Composable
internal fun continueLine(title: Title): String? {
    val episode = if (title.season != null && title.episode != null)
        stringResource(R.string.season_episode, title.season, title.episode) else null
    val left = title.remainingMinutes?.takeIf { Marked.played(title.id) == null }?.let { stringResource(R.string.left, spokenMinutes(it)) }
    val service = (title.special as? AppCard)?.serviceName
    return when {
        title.nextUp && episode != null -> stringResource(R.string.next_episode, episode)
        episode != null -> listOfNotNull(episode, left).joinToString(" · ")
        service != null -> listOfNotNull(service, left).joinToString(" · ")
        left != null -> left.replaceFirstChar { it.uppercase() }
        else -> title.year?.toString()
    }
}

/**
 * A landscape card of the shelves, the kit's ([StillCard]): its 16:9 picture, its name and its line under it; a channel
 * of Ahora en directo shows what is on (else its face) with its mark, how far along, and under it the programme and
 * «La 1 · hasta las 22:30»; a title of the household's services carries its service's logo, a title watched its mark (not
 * Próximamente's, whose next is on its way).
 */
@Composable
private fun TitleShelfCard(row: MediaRowData, title: Title, live: LiveNow?, now: Long, modifier: Modifier, onLongClick: (() -> Unit)?,
                           onFocused: (Boolean) -> Unit, onClick: () -> Unit) {
    val channel = (title.special as? LiveMark)?.let { live?.channel(it.channel) }
    if (channel != null && live != null) {
        val on = Schedule.now(live.guide[channel.key], now)
        val number = live.number(channel.key)
        StillCard(on?.let { fullTitle(it) } ?: channel.name, null, onClick = onClick, modifier = modifier,
            progress = on?.let { Schedule.progress(it, now) } ?: 0f, ways = on?.let { untilWays(number, channel.name, it.stop) },
            onFocused = onFocused) {
            ChannelCardArt(channel, on, live.apps, number)
        }
        return
    }
    val progress = title.progress?.takeIf { Marked.played(title.id) == null } ?: 0f
    StillCard(captionOf(title), stillLine(title), onClick = onClick, modifier = modifier, progress = progress,
        onLongClick = onLongClick, onFocused = onFocused) {
        ShelfPicture(shelfArt(row, title), Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize(), coverOf(title))
        CardCorner(title, seen = row.key != InicioRows.UPCOMING)
        if (row.key == InicioRows.UPCOMING) title.coming?.let { ComingChip(it) }
    }
}

/**
 * What is on a channel, under its card's name: «12 · Océano · hasta las 22:30» (Brisa's board 19), its number first.
 * Where it does not fit, whole parts go, never the hour: the number first (it is on the picture), then «hasta las»
 * («Planeta Salvaje · 22:10»); last of all the channel's name ends in an ellipsis.
 */
@Composable
private fun untilWays(number: Int?, channel: String, stop: Long): LineWays {
    val hour = java.time.Instant.ofEpochSecond(stop).atZone(java.time.ZoneId.systemDefault()).hour
    val clock = clockOf(stop)
    val until = stringResource(if (hour == 1) R.string.live_until_one else R.string.live_until, clock)
    return LineWays(listOfNotNull(listOfNotNull(number?.toString(), channel, until).takeIf { number != null },
        listOf(channel, until), listOf(channel, clock)), squeezed = 0)
}

/**
 * A landscape card's line under its name: another part's item's own (a game's console), a video's channel and length,
 * else a title's year and first genre.
 */
@Composable
private fun stillLine(title: Title): String? = when (val special = title.special) {
    is ShelfMark -> special.subtitle
    is VideoMark -> listOfNotNull(special.author, (special.durationMs / 60_000L).toInt().takeIf { it > 0 }?.let { spokenMinutes(it) })
        .joinToString(" · ").ifEmpty { null }
    else -> listOfNotNull(title.year?.toString(), title.genres.firstOrNull()).joinToString(" · ").ifEmpty { null }
}

/**
 * A poster of the shelves: the title's poster whole (its name is in it), Vesper Home's focus (6 % larger, the ring 6 px
 * round it), how far along at its foot, and its corner's mark (a service's logo, the watched tick).
 */
@Composable
private fun PosterShelfCard(row: MediaRowData, title: Title, modifier: Modifier, onLongClick: (() -> Unit)?,
                            onFocused: (Boolean) -> Unit, onClick: () -> Unit) {
    val glide = rememberFocusGlide()
    val p by glide
    val surface = LocalLook.current.surface
    val progress = title.progress?.takeIf { Marked.played(title.id) == null } ?: 0f
    Box(modifier
        .pressed(onClick, onLongClick) { glide.focus(it); onFocused(it) }
        .size((POSTER.w + 2 * Cinema.PAD).dp, (POSTER.h + 2 * Cinema.PAD).dp)
        .graphicsLayer { focusRise(p, Grow.CARD, POSTER.side) }
        .drawWithContent {
            cardRest(POSTER.radius.dp.toPx(), p, Cinema.PAD.dp.toPx())
            drawContent()
            cinemaRing((POSTER.radius + Cinema.PAD).dp.toPx(), p)
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(POSTER.w.dp, POSTER.h.dp).picture(POSTER.radius.dp)) {
            ShelfPicture(title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(title))
            if (progress > 0f) CardBar(progress)
            CardCorner(title, seen = row.key != InicioRows.UPCOMING)
            if (row.key == InicioRows.UPCOMING) title.coming?.let { ComingChip(it) }
            Spacer(Modifier.matchParentSize().drawBehind { cardRim(POSTER.radius.dp.toPx()) })
        }
    }
}

/**
 * A title with its [place] in a ranking (Inicio's Top 10, Buscar's, Tu resumen's Tu top 5): the kit's poster with its place
 * ([RankedPoster]): its picture, or its made cover, how far along, its corner's mark; under it its [name] and its [line],
 * what the title is or what is left of it ([rankedLine]) where its row says nothing else. No [marks] where every title of it
 * was watched (Tu resumen's); [look], the tones of a ground of its own.
 */
@Composable
internal fun RankedTitleCard(place: Int, title: Title, modifier: Modifier = Modifier, name: String = title.name,
                             line: String? = rankedLine(title), marks: Boolean = true, look: Look? = null, onLongClick: (() -> Unit)? = null,
                             onFocused: (Boolean) -> Unit = {}, onClick: () -> Unit = {}) {
    val progress = title.progress?.takeIf { marks && Marked.played(title.id) == null } ?: 0f
    RankedPoster(place, name, line, onClick, modifier, progress, look = look, onLongClick = onLongClick, onFocused = onFocused) {
        ShelfPicture(title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(title))
        if (marks) CardCorner(title, seen = true)
    }
}

/** What a title of a ranking is («Película · 2026»), or what is left of one begun («Quedan 36 min»). */
@Composable
private fun rankedLine(title: Title): String? {
    val left = title.remainingMinutes?.takeIf { title.progress != null && Marked.played(title.id) == null }
    return if (left != null) stringResource(R.string.left, spokenMinutes(left)).replaceFirstChar { it.uppercase() }
        else coverOf(title).line
}

/** A title card's words with the focus (Vesper Home's caption): its name, an episode's numbers before it. */
@Composable
private fun captionOf(title: Title): String {
    // An episode by its numbers before its name; a film or a series by its name alone (the spotlight says the rest)
    val episode = if (title.special == null && title.kind == Kind.EPISODE && title.season != null && title.episode != null)
        stringResource(R.string.season_episode, title.season, title.episode) else null
    return listOfNotNull(episode, title.name).joinToString(" · ")
}

/**
 * What a channel's card shows (Brisa's board 19): what is on with the channel's mark at its top right, where a service's
 * stands, else its tone with the mark in the middle; its number at the top left either way ([CardNumber]; on a
 * plate in the plate's own ink).
 */
@Composable
internal fun BoxScope.ChannelCardArt(channel: Channel, on: Programme?, apps: LiveApps, number: Int?) {
    val art = on?.art?.takeIf { Tuning.on("pictures") }
    if (art != null) {
        ShelfPicture(artAt(art, Server.LANDSCAPE_W, Server.LANDSCAPE_H), Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize())
        ChannelMark(channel, apps, side = 40, radius = 10, letters = 14,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = CARD_MARK_IN.dp, top = CARD_MARK_IN.dp))
        number?.let { CardNumber(it) }
    } else {
        // The channel itself, its logo the card's subject above the name on its foot (Directo's cards' face)
        ChannelFace(channel, apps, Cinema.TILE_W, Cinema.TILE_H, CARD_RADIUS.dp, Modifier.matchParentSize(),
            room = Cinema.TILE_H - CAPTION_ROOM, number = number)
    }
}

/** The foot of a card its name takes (TitleCardFace's caption): a channel's logo stands above it. */
private const val CAPTION_ROOM = Space.S48

/** A title of the household's services: its service's logo at its top right; a title watched: its mark there instead. */
@Composable
private fun BoxScope.CardCorner(title: Title, seen: Boolean) {
    val mark = title.elsewhere
    when {
        mark != null -> CardServiceMark(mark.logo, mark.serviceName)
        seen && Seen.of(title) -> Spacer(Modifier.matchParentSize().drawBehind { seenMark() })
    }
}

/**
 * When what a card of Próximamente brings comes, at its picture's top left as every tag (Brisa's board 17), one chip (look.md: words on a picture): "T2 · E7 ·
 * 16 DIC", "T3 · MAÑANA", "HOY", a film's day alone, a season with no day yet its number alone. The household, 17 December
 * 2026: «en Próximos no me salen fechas»; the chip had gone with the tvOS cards on 13 December, the day left only in the
 * spotlight's words over the focused card, which still say it whole.
 */
@Composable
private fun BoxScope.ComingChip(coming: Coming) {
    val words = comingChip(coming) ?: return
    ArtChip(words, Modifier.align(Alignment.TopStart).padding(start = CARD_MARK_IN.dp, top = CARD_MARK_IN.dp))
}

/** The chip's words: the season ("T3") or the episode ("T2 · E7"), then the day (hoy, mañana, 16 dic, 2027); null for neither. */
@Composable
private fun comingChip(coming: Coming): String? =
    listOfNotNull(comingNumbers(coming), comingDay(coming.day)).joinToString(" · ").takeIf { it.isNotEmpty() }

/** What of a series comes: a season («T3») or an episode («T2 · E7»); null for a film. */
@Composable
internal fun comingNumbers(coming: Coming): String? = when {
    coming.season <= 0 -> null
    coming.opensSeason -> stringResource(R.string.upcoming_chip_season, coming.season)
    else -> stringResource(R.string.season_episode, coming.season, coming.episode)
}

/** A day to come, short: hoy, mañana, 16 dic, 2027; null for none known. */
@Composable
internal fun comingDay(day: Long?): String? {
    val months = stringArrayResource(R.array.months_short)
    return when (val spoken = Upcoming.spoken(day, LocalDate.now().toEpochDay())) {
        ComingDay.Today -> stringResource(R.string.upcoming_today)
        ComingDay.Tomorrow -> stringResource(R.string.upcoming_tomorrow)
        is ComingDay.Weekday -> stringResource(R.string.upcoming_chip_date, spoken.date.dayOfMonth, months[spoken.date.monthValue - 1])
        is ComingDay.Date -> stringResource(R.string.upcoming_chip_date, spoken.date.dayOfMonth, months[spoken.date.monthValue - 1])
        is ComingDay.Year -> spoken.year.toString()
        ComingDay.Unknown -> null
    }
}


/**
 * A square cover of the shelves (Seguir escuchando's albums, lists and mixes), as Música's cards: its picture whole, the
 * standard card's focus (the ring, 6 % larger), and under it its [name] and its [line], readable at rest and full with the
 * focus, as every card with words (look.md: a card's name reads whether it has the focus or not; until 13 December 2026
 * the name showed only with the focus). [focus] goes on the picture, which takes the focus; [modifier] on the whole card.
 */
@Composable
private fun CoverCard(name: String, line: String?, onClick: () -> Unit, modifier: Modifier, focus: Modifier,
                      onLongClick: (() -> Unit)?, onFocused: (Boolean) -> Unit, art: @Composable BoxScope.() -> Unit) {
    val glide = rememberFocusGlide()
    val p by glide
    val surface = LocalLook.current.surface
    Column(modifier.width((COVER.w + 2 * Cinema.PAD).dp)) {
        Box(focus
            .pressed(onClick, onLongClick) { glide.focus(it); onFocused(it) }
            .size((COVER.w + 2 * Cinema.PAD).dp)
            .graphicsLayer { focusRise(p, Grow.CARD, COVER.side) }
            .drawWithContent {
                cardRest(COVER.radius.dp.toPx(), p, Cinema.PAD.dp.toPx())
                drawContent()
                cinemaRing((COVER.radius + Cinema.PAD).dp.toPx(), p)
            }, contentAlignment = Alignment.Center) {
            Box(Modifier.size(COVER.w.dp).picture(COVER.radius.dp)) {
                art()
                Spacer(Modifier.matchParentSize().drawBehind { cardRim(COVER.radius.dp.toPx()) })
            }
        }
        Spacer(Modifier.height((COVER_WORDS_GAP - Cinema.PAD).dp))
        CardWords(name, line, { p }, Modifier.padding(horizontal = Cinema.PAD.dp).zIndex(2f).graphicsLayer {
            translationY = footDrop(p, COVER.w, COVER.h, COVER.side).dp.toPx()
        })
    }
}

/**
 * A card's picture on the shelves: [Picture]'s, the same request (so the preload's is found; asked again twice where it
 * failed, then the title's own cover). It fades in once as it comes, by Coil's crossfade as every picture does
 * (NocteApp), at once from the memory cache: until 13 December 2026 a fade of its own ran under Coil's, so a picture came
 * in twice.
 */
@Composable
internal fun ShelfPicture(url: String?, width: Int, height: Int, modifier: Modifier, cover: MadeCover? = null) =
    Picture(url, width, height, modifier, cover)
