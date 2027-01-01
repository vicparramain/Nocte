package com.nocte.tv.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.apps.AppRow
import com.nocte.tv.apps.AppTile
import com.nocte.tv.games.Game
import com.nocte.tv.games.GamesKeeper
import com.nocte.tv.games.Saves
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Guide
import com.nocte.tv.live.LiveArrangement
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Schedule
import com.nocte.tv.music.Artist
import com.nocte.tv.music.Collection
import com.nocte.tv.music.CollectionKind
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.MusicParse
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.RadioStations
import com.nocte.tv.music.Separators
import com.nocte.tv.music.Song
import com.nocte.tv.music.Station
import com.nocte.tv.search.Find
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LineWays
import com.nocte.tv.ui.look.PLATE_ART_RADIUS
import com.nocte.tv.ui.look.PlateGlyph
import com.nocte.tv.ui.look.PlateSquare
import com.nocte.tv.ui.look.ResumeGrid
import com.nocte.tv.ui.look.ResumePlate
import com.nocte.tv.ui.look.SEPARATOR
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** What Buscar finds that is no title nor person: each a plate as «Sigue donde estabas»'s ([FoundPlate]). */
internal sealed interface Found {
    val key: String
    /** What it is called, as its suggestion types it. */
    val name: String
    val icon: ImageVector

    /** A [channel]: found by its own name, or by what is [on] it now or next ([byProgramme]; [now], whether it is on already). */
    data class OnAir(val channel: Channel, val on: Programme?, val byProgramme: Boolean, val now: Boolean, val apps: LiveApps) : Found {
        override val key get() = "found:live:${channel.key}"
        override val name get() = if (byProgramme && on != null) on.title else channel.name
        override val icon get() = Icons.live
    }

    /** A radio station, or what YouTube Music answered: a song, an artist, an album, a pódcast. */
    data class Heard(val item: MusicItem) : Found {
        override val key get() = "found:${item.key}"
        override val name get() = item.title
        override val icon get() = if (item is Station) Icons.live else MusicIcons.note
    }

    /** A game of Juegos', its [art] where it was left or its cover, and when it was [left]. */
    data class Playable(val game: Game, val art: String? = null, val left: Long? = null) : Found {
        override val key get() = "found:game:${game.key}"
        override val name get() = game.title
        override val icon get() = Icons.game
    }

    /** An app of the TV's. */
    data class App(val app: AppTile) : Found {
        override val key get() = "found:app:${app.packageName}"
        override val name get() = app.label
        override val icon get() = Icons.grid
    }

    /** One of Ajustes', its [name] as the household reads it; [page], Android's own page for it. */
    data class Setting(val entry: SettingEntry, override val name: String, val page: Intent? = null) : Found {
        override val key get() = "found:setting:${entry.key}"
        override val icon get() = entry.icon
    }
}

/** What the words found among what Nocte holds, a row each. */
internal data class FoundHere(val typed: String, val channels: List<Found> = emptyList(), val stations: List<Found> = emptyList(),
                              val games: List<Found> = emptyList(), val apps: List<Found> = emptyList(),
                              val settings: List<Found> = emptyList(), val settingsFirst: Boolean = false, val appsFirst: Boolean = false) {
    /** Directo y radio: one of each in turn. */
    val live: List<Found> get() = Find.interleave(channels, stations)
}

/**
 * What Nocte holds itself, in memory or on the device, read once as Buscar opens ([read]) so each letter answers at once
 * ([find]): nothing here ever asks the network, and what is typed never leaves it.
 */
internal class FoundShelf(private val channels: List<Channel> = emptyList(), private val apps: LiveApps = LiveApps.NONE,
                          private val stations: List<Station> = emptyList(), private val games: List<Game> = emptyList(),
                          private val tvApps: List<AppTile> = emptyList(), private val settings: List<Found.Setting> = emptyList()) {

    /**
     * What [typed] finds, with what [guide] has on at [at] (seconds): a channel once, by its name, else by what is on it now,
     * else by what comes next.
     */
    fun find(typed: String, guide: Guide, at: Long): FoundHere {
        val aired = channels.map { channel ->
            val day = guide[channel.key]
            Triple(channel, Schedule.now(day, at), Schedule.after(day, at))
        }
        val live = Find.matches(aired, typed, ROW) { (channel, now, next) -> listOfNotNull(channel.name, now?.title, next?.title) }
            .map { (channel, now, next) ->
                val query = Find.fold(typed)
                val own = Find.rank(channel.name, query)
                val on = now?.title?.let { Find.rank(it, query) }
                val then = next?.title?.let { Find.rank(it, query) }
                when {
                    own != null -> Found.OnAir(channel, now, byProgramme = false, now = true, apps)
                    on != null || then == null -> Found.OnAir(channel, now, byProgramme = true, now = true, apps)
                    else -> Found.OnAir(channel, next, byProgramme = true, now = false, apps)
                }
            }
        val opened = Find.matches(settings, typed, ROW, inside = false) { listOf(it.name) + it.entry.spoken }
        val installed = Find.matches(tvApps, typed, ROW) { listOf(it.label) }
        return FoundHere(typed, live, Find.matches(stations, typed, ROW) { listOf(it.title) }.map { Found.Heard(it) },
            Find.matches(games, typed, ROW) { listOf(it.title) }.map { Found.Playable(it) }, installed.map { Found.App(it) }, opened,
            settingsFirst = Find.starts(typed, opened.flatMap { listOf(it.name) + it.entry.spoken }),
            appsFirst = Find.starts(typed, installed.map { it.label }))
    }

    companion object {
        /** As many of a kind as a row may hold. */
        private const val ROW = 12

        /** What there is with the sources that are on: off the main thread. */
        suspend fun read(context: Context): FoundShelf = coroutineScope {
            val app = context.applicationContext
            val live = async(Dispatchers.IO) {
                if (!Sources.on(app, Source.LIVE)) return@async emptyList<Channel>() to LiveApps.NONE
                LiveKeeper.load(app)
                LiveArrangement.load(app)
                val apps = LiveApps.last ?: LiveApps.read(app)
                LiveArrangement.dial(com.nocte.tv.live.LiveChannels.offered(LiveKeeper.lineup, apps.labels)).channels to apps
            }
            val stations = async(Dispatchers.IO) { if (Sources.on(app, Source.MUSIC)) RadioStations.kept(app) else emptyList() }
            val games = async(Dispatchers.IO) {
                if (!Sources.on(app, Source.GAMES)) return@async emptyList<Game>()
                GamesKeeper.load(app)
                GamesKeeper.library.value?.games.orEmpty()
            }
            val tvApps = async(Dispatchers.IO) {
                if (!Section.APPS.shown()) return@async emptyList<AppTile>()
                AppCatalog.labels(app).filterKeys { it !in AppRow.EXCLUDED && AppCatalog.ours(app, it) }
                    .map { (name, label) -> AppTile(name, label, null) }.sortedBy { it.label.lowercase() }
            }
            val settings = async(Dispatchers.IO) { settings(context) }
            val (channels, apps) = live.await()
            FoundShelf(channels, apps, stations.await(), games.await(), tvApps.await(), settings.await())
        }

        /** Ajustes' entries as this TV has them: a page Android has not here is left out. */
        fun settings(context: Context): List<Found.Setting> = SettingsIndex.shown().mapNotNull { entry ->
            val page = SettingsIndex.pageOf(context, entry)
            if (entry.page != null && page == null) null else Found.Setting(entry, context.getString(entry.name), page)
        }

        /** The games found with their pictures and when they were left: a few file checks each, off the main thread. */
        fun pictured(context: Context, found: List<Found>): List<Found> = found.map { one ->
            if (one !is Found.Playable) return@map one
            val folder = Saves.folder(GamesKeeper.root(), one.game.saveKey)
            val left = Saves.lastPlayed(folder)
            val saved = File(folder, Saves.AUTO + ".png").takeIf { left != null && it.isFile }
            val (card, hero) = GamesKeeper.picturesOf(context, one.game.key)
            one.copy(art = saved?.let { Uri.fromFile(it).toString() + "?v=$left" } ?: (card ?: hero)?.let { Uri.fromFile(it).toString() },
                left = left)
        }
    }
}

/** What YouTube Music answered for some words, kept while Nocte runs so the same words ask once. */
internal object FoundMusic {
    private val kept = object : LinkedHashMap<String, List<MusicItem>>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<MusicItem>>?) = size > 20
    }

    fun known(words: String): List<MusicItem>? = synchronized(kept) { kept[words] }

    /** One request: the songs, artists, albums and pódcasts it has for [words] (never a list, whose name is anyone's). */
    suspend fun ask(context: Context, words: String): List<MusicItem>? = try {
        val items = withContext(Dispatchers.IO) { MusicParse.found(MusicHub.tube(context).search(words, null)) }
        items.also { synchronized(kept) { kept[words] = it } }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failed: Exception) {
        // Its message alone could hold the words asked
        Out.i("buscar: YouTube Music did not answer (${failed.javaClass.simpleName})")
        null
    }

    /** Música y juegos: a song, an artist, a game, an album, a pódcast, each in turn. */
    fun row(items: List<MusicItem>, games: List<Found>): List<Found> {
        fun some(most: Int, of: (MusicItem) -> Boolean) = items.filter(of).take(most).map { Found.Heard(it) }
        return Find.interleave(some(8) { it is Song }, some(3) { it is Artist }, games,
            some(4) { it is Collection && (it.kind == CollectionKind.ALBUM || it.kind == CollectionKind.SINGLE) }, some(3) { it is Podcast })
    }
}

/** A result that is no title nor person: «Sigue donde estabas»'s own plate, its picture, its kind, its name and a line. */
@Composable
internal fun FoundPlate(found: Found, modifier: Modifier, onLongClick: (() -> Unit)?, onClick: () -> Unit) {
    val line = lineOf(found)?.takeIf { it.isNotBlank() }?.let { LineWays(listOf(listOf(it))) }
    val whole = found is Found.OnAir || found is Found.Playable
    ResumePlate(found.icon, kindOf(found), found.name, line, onClick, modifier, onLongClick = onLongClick,
        artW = if (whole) ResumeGrid.STILL_W else ResumeGrid.SQUARE_W) { FoundArt(found) }
}

/** What a result is, over its name. */
@Composable
private fun kindOf(found: Found): String = when (found) {
    is Found.OnAir -> stringResource(R.string.place_live)
    is Found.Heard -> if (found.item is Station) stringResource(R.string.find_radio) else musicKind(LocalContext.current, found.item)
    is Found.Playable -> stringResource(R.string.desk_game)
    is Found.App -> stringResource(R.string.find_app)
    is Found.Setting -> stringResource(SECTION_GROUPS.getValue(groupOf(found.entry.section)))
}

@Composable
private fun lineOf(found: Found): String? = when (found) {
    is Found.OnAir -> when {
        !found.byProgramme -> found.on?.title
        found.now -> stringResource(R.string.find_on_now, found.channel.name)
        else -> found.on?.let { stringResource(R.string.find_on_at, found.channel.name, clockOf(it.start)) }
    }
    is Found.Heard -> withoutKind(found.item.shownLine(), kindOf(found))
    is Found.Playable -> found.left?.let { savedWords(it) }
        ?: com.nocte.tv.games.Systems.BY_KEY[found.game.system]?.name
    is Found.App -> stringResource(R.string.find_installed)
    is Found.Setting -> stringResource(if (found.entry.whole) found.entry.section.sub else found.entry.section.label)
}

/** An item's line without the kind it opens with («Artista · 1,2 M»), which the plate says over its name. */
internal fun withoutKind(line: String, kind: String): String {
    val parts = Separators.parts(line)
    return if (parts.size > 1 && parts.first().trim().equals(kind, ignoreCase = true)) parts.drop(1).joinToString(SEPARATOR) else line
}

@Composable
private fun BoxScope.FoundArt(found: Found) {
    val fill = Modifier.matchParentSize()
    when (found) {
        is Found.OnAir -> {
            val art = found.on?.art
            if (art != null) ShelfPicture(artAt(art, Server.LANDSCAPE_W, Server.LANDSCAPE_H), Server.LANDSCAPE_W, Server.LANDSCAPE_H, fill)
            else ChannelFace(found.channel, found.apps, ResumeGrid.STILL_W, ResumeGrid.ART_H, PLATE_ART_RADIUS.dp, fill)
        }
        is Found.Heard -> when (val item = found.item) {
            is Station -> StationCover(item, ResumeGrid.SQUARE_W, fill, PLATE_ART_RADIUS.dp)
            is Podcast -> MusicCover(item.cover, ResumeGrid.SQUARE_W, fill, fallback = Icons.mic, outside = item.outside, seed = item.key)
            else -> MusicCover(item.cover, ResumeGrid.SQUARE_W, fill, fallback = if (item is Artist) Icons.user else MusicIcons.note, seed = item.key)
        }
        is Found.Playable -> if (found.art != null) ShelfPicture(found.art, Server.LANDSCAPE_W, Server.LANDSCAPE_H, fill)
            else PlateGlyph(Icons.game)
        is Found.App -> PlateSquare(found.app.packageName) { DockAppArt(found.app, ResumeGrid.SQUARE_W) }
        is Found.Setting -> PlateGlyph(found.icon)
    }
}
