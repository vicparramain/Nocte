package com.nocte.tv.live

import android.content.Context
import android.os.Process
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.NocteApp
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.player.Pluto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel as Signal
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.Reader
import java.net.InetAddress
import java.util.zip.GZIPInputStream

/**
 * En directo's channels and guide, kept in the app's files and asked for in the background (Kodyfin's dailyrows' rules, as
 * DailyKeeper's): the lineup in parts ([LineupParts]: the broadcasters' streams from TDTChannels' list, Rakuten TV's, Samsung
 * TV Plus's and Pluto TV's channels, each of the household's IPTV lists), each made again once a day; and the guide
 * (TDTChannels' XMLTV, Rakuten's, Pluto's and Samsung's own, each list's, dobleM's for Atresmedia while atresplayer is on
 * the TV), each kept for a day and a half, Samsung's, Pluto's and Rakuten's again within the day when what is kept ends
 * within three hours. One request at a time, each after a pause, only while nobody presses a key and nothing plays
 * ([Quiet]); never as Inicio loads.
 *
 * What a live screen needs is fetched as it opens (CLAUDE.md; the household's fresh install, 29 December 2026: its first
 * Directo showed the broadcasters alone, no logos and no pictures, for a day):
 * - Directo makes what of the lineup is missing as it opens ([ensure]), in the keeper's own scope, so leaving Directo never
 *   cuts it short: each part shows as it comes, one that fails is asked for again ten minutes on, never taken as made.
 * - While Directo or the guide is open ([attend]), nothing they lack waits for a quiet moment: the parts missing, a guide
 *   never read, the logos not measured yet, eight at a time, each batch drawn as it is measured, beside the guide.
 * Logs carry counts and times alone; Pluto's session and boot's answer, and the lists' addresses, are never kept in a log.
 */
object LiveKeeper {
    /** After Inicio's own requests, the weather's and the daily pass's start. */
    private const val START_AFTER_MS = 120_000L
    private const val LOOK_EVERY_MS = 3_600_000L
    private const val PAUSE_MS = 1_500L
    private const val LINEUP_FILE = "live-lineup.json"
    private const val GUIDE_FILE = "live-guide.json"
    /** What the keeper knows of each list (its header's guides, its counts): the app's private storage, out of the logs. */
    private const val LISTS_FILE = "iptv-state.json"
    /** What the guide keeps: from an hour ago to a day and a half ahead. */
    private const val BEHIND_S = 3_600L
    private const val AHEAD_S = 36 * 3_600L
    /** A source read longer ago than this is read again (the hourly look finds it the next day). */
    private const val DAY_S = GuideDue.DAY_S
    /** Samsung's and Pluto's are asked again when what is kept of them ends within this. */
    private const val SHORT_S = 3 * 3_600L
    /** Pluto's timelines: channels a request, and how far ahead (its schedule is asked again as it runs short). */
    private const val PLUTO_CHUNK = 10
    private const val PLUTO_MINUTES = 13 * 60
    /** How far ahead Rakuten's programmes are asked for (its listing answers up to a day and a half). */
    private const val RAKUTEN_AHEAD_S = 12 * 3_600L
    /** The requests' user agent: a plain client name. */
    private const val AGENT = "Nocte"

    /** The lineup and the guide as the sources gave them (the files'): the library's channels are not theirs. */
    private var sourced by mutableStateOf<Lineup?>(null)
    private var fetched by mutableStateOf(Guide.EMPTY)

    /**
     * The channels Nocte plays itself: the sources' lineup, then the channels made of the library (LibraryKeeper), which
     * are Jellyfin's: none while Ajustes › Fuentes has it off (Sources).
     */
    val lineup: Lineup? by derivedStateOf {
        val library = if (com.nocte.tv.Sources.on(com.nocte.tv.Source.JELLYFIN)) LibraryKeeper.channels else emptyList()
        sourced?.let { if (library.isEmpty()) it else it + library }
            ?: library.takeIf { it.isNotEmpty() }?.let { Lineup(0, it) }
    }

    /** What is on every channel: the sources' guide, and the library channels' days. */
    val guide: Guide by derivedStateOf {
        val library = LibraryKeeper.guide
        if (library.channels.isEmpty() || !com.nocte.tv.Sources.on(com.nocte.tv.Source.JELLYFIN)) fetched
        else Guide(fetched.made, fetched.channels + library.channels)
    }

    /** Parts of the lineup are being made: Directo's loader while it has no channel yet. */
    var preparing by mutableStateOf(false)
        private set

    /** What the keeper knows of each of the household's lists, by its id (Ajustes › Directo › Listas shows it). */
    var lists by mutableStateOf<Map<String, ListState>>(emptyMap())
        private set

    /** The lists being read now, by id: Ajustes says so on their row. */
    var reading by mutableStateOf<Set<String>>(emptySet())
        private set

    @Volatile
    private var sources: Map<String, Long> = emptyMap()
    /** The channels each source was last read for ([GuideDue]). */
    @Volatile
    private var asked: Map<String, Set<String>> = emptyMap()
    @Volatile
    private var loaded = false
    /** The logos asked for since Nocte started: one that could not be had waits for the next lineup, not the next hour. */
    @Volatile
    private var tried: Set<String> = emptySet()
    /** The lineup (its time made) whose measured logos were last looked for in Coil's disk cache. */
    @Volatile
    private var warmed = -1L
    /** The parts of the lineup that failed, by when: each asked for again [LineupParts.RETRY_S] later, not at every look. */
    @Volatile
    private var failed: Map<String, Long> = emptyMap()
    /** The live screens open now (Directo, the guide): while any is, what they lack waits for no quiet moment. */
    @Volatile
    private var attending = 0
    private val kick = Signal<Unit>(Signal.CONFLATED)
    private val busy = Mutex()
    /** One writer at a time for the keeper's files: the lineup is made in its own scope while the pass measures logos. */
    private val files = Mutex()
    /** The keeper's own work, which no screen's leaving cuts short: a lineup Directo asked for, a list just added. */
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    /** The lineup's parts being made, whoever asked: a second asker waits for it. */
    private var making: Job? = null

    private fun epoch() = System.currentTimeMillis() / 1000

    /** What is kept, read once into memory (Directo and the player read [lineup] and [guide]). */
    suspend fun load(context: Context) {
        if (loaded) return
        withContext(Dispatchers.IO) {
            if (loaded) return@withContext
            val started = System.nanoTime()
            Lineup.read(read(context, LINEUP_FILE))?.let { sourced = it }
            GuideFile.read(read(context, GUIDE_FILE))?.let {
                fetched = it.guide
                sources = it.sources
                asked = it.asked
            }
            lists = ListState.readAll(readPrivate(context, LISTS_FILE))
            IptvLists.load(context)
            loaded = true
            Out.i("live: kept ${sourced?.channels?.size ?: 0} channels, ${fetched.channels.values.sumOf { it.size }} programmes " +
                "read in ${(System.nanoTime() - started) / 1_000_000} ms")
        }
        // The library's channels with them: their days as kept, those missing made
        LibraryKeeper.load(context)
    }

    /**
     * A live screen opened (Directo, the guide): until the returned call says it closed, what it lacks is fetched at once
     * (the parts missing, a guide never read, the logos not measured), and the pass looks now.
     */
    fun attend(): () -> Unit {
        attending++
        kick.trySend(Unit)
        var gone = false
        return {
            if (!gone) {
                gone = true
                attending = (attending - 1).coerceAtLeast(0)
            }
        }
    }

    /**
     * Directo opens: what is kept shows at once, and the parts of the lineup it lacks (never made, two days old, or one that
     * failed over ten minutes ago) are made now, in the keeper's scope, each showing as it comes; then the guide and the
     * logos at the pass's next look, at once while Directo stays open.
     */
    suspend fun ensure(context: Context) {
        load(context)
        makeParts(context.applicationContext, stale = false)
        kick.trySend(Unit)
    }

    /** MainActivity runs this while it is started: the lineup and the guide kept fresh, never while the TV sleeps. */
    suspend fun run(context: Context) {
        withTimeoutOrNull(START_AFTER_MS) { kick.receive() }
        while (true) {
            try {
                busy.withLock { step(context) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                Out.failure("live: failed", failed)
            }
            withTimeoutOrNull(LOOK_EVERY_MS) { kick.receive() }
        }
    }

    private suspend fun step(context: Context) {
        load(context)
        sources(context)
        // The library's channels (LibraryKeeper): their days rolled on, and once a day what they air made again
        try {
            LibraryKeeper.step(context) { quiet() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failed: Exception) {
            Out.failure("live: the library's channels failed", failed)
        }
    }

    /** The parts the lineup is made of now: the sources', then each of the household's lists. */
    private fun wanted(): List<String> = LineupParts.SOURCES + IptvLists.lists.map { LineupParts.list(it.id) }

    /** What of the lineup is due ([LineupParts.due]): missing alone, or with [stale] what is a day old too. */
    private fun due(stale: Boolean): List<String> =
        LineupParts.due(sourced?.parts.orEmpty(), wanted(), failed, epoch(), stale)

    /**
     * The parts due made, in the keeper's scope: a part being made by another asker is waited for, and what is still due
     * after it (a list added meanwhile) made next. None while Ajustes › Fuentes has Directo off (Sources): a list added
     * from the phone meanwhile is kept, and read as Directo comes back on (the pass starts again with it).
     */
    private suspend fun makeParts(context: Context, stale: Boolean) {
        if (!com.nocte.tv.Sources.on(context, com.nocte.tv.Source.LIVE)) return
        repeat(2) {
            if (due(stale).isEmpty()) return
            val job = making?.takeIf { it.isActive } ?: scope.launch { makeLineup(context, stale) }.also { making = it }
            job.join()
        }
    }

    /** The lineup and the guide's sources, each when it is due; the logos beside the guide. */
    private suspend fun sources(context: Context) {
        makeParts(context.applicationContext, stale = true)
        val kept = sourced ?: return
        coroutineScope {
            // The logos beside the guide, never after it (Directo waits for both); one failing leaves the guide as it is
            launch {
                try {
                    logos(context)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failed: Exception) {
                    Out.failure("live: the logos failed", failed)
                }
            }
            guides(context, kept)
        }
    }

    /** The guide's sources, each when it is due: those most channels need first, dobleM's slow read last. */
    private suspend fun guides(context: Context, kept: Lineup) {
        val now = epoch()
        val app = NocteApp.of(context)
        // Each source again once a day, and within the hour for a channel it was never read for and has nothing kept now
        val offered = LiveChannels.guided(kept)
        fun due(source: String, wanted: Set<String>) = GuideDue.due(sources[source], asked[source].orEmpty(), wanted, fetched, now)
        // TDTChannels' guide: the broadcasters' and most apps' channels
        val tdt = LiveCatalog.guideIds(GuideSource.TDT).values.filter { it in offered }.toSet()
        if (due(GuideFile.TDT, tdt)) source(context, GuideFile.TDT, tdt) {
            readGuide(app.http, TDT_GUIDE, LiveCatalog.guideIds(GuideSource.TDT), stopEarly = false, art = false)
        }
        // Rakuten's, its listing's pages with half a day of programmes (about 700 KB each), again as it runs short
        val rakuten = kept.channels.filter { it.origin == Origin.RAKUTEN }
        val rakutenKeys = rakuten.map { it.key }.toSet()
        if (rakuten.isNotEmpty() && (runsShort(GuideFile.RAKUTEN, rakuten, now) || due(GuideFile.RAKUTEN, rakutenKeys))) {
            source(context, GuideFile.RAKUTEN, rakutenKeys) {
                val pages = RakutenTv.listing(app.http, now - BEHIND_S, now + RAKUTEN_AHEAD_S) { pause { hurry(GuideFile.RAKUTEN, rakutenKeys) } }
                Rakuten.programmes(pages, rakutenKeys)
            }
        }
        // Pluto's, a few channels a request
        val pluto = kept.channels.filter { it.origin == Origin.PLUTO }
        val plutoKeys = pluto.map { it.key }.toSet()
        if (pluto.isNotEmpty() && (runsShort(GuideFile.PLUTO, pluto, now) || due(GuideFile.PLUTO, plutoKeys))) {
            source(context, GuideFile.PLUTO, plutoKeys) {
                val session = Pluto.session(app.http)
                val out = LinkedHashMap<String, List<Programme>>()
                for (chunk in pluto.mapNotNull { PlutoGuide.idOf(it.key) }.chunked(PLUTO_CHUNK)) {
                    pause { hurry(GuideFile.PLUTO, plutoKeys) }
                    out.putAll(PlutoGuide.programmes(Pluto.timelines(app.http, session, chunk, now - BEHIND_S, PLUTO_MINUTES)))
                }
                out
            }
        }
        // Samsung's, a few hours long: again as it runs short
        val samsung = kept.channels.filter { it.origin == Origin.SAMSUNG }
        val samsungKeys = samsung.map { it.key }.toSet()
        if (samsung.isNotEmpty() && (runsShort(GuideFile.SAMSUNG, samsung, now) || due(GuideFile.SAMSUNG, samsungKeys))) {
            source(context, GuideFile.SAMSUNG, samsungKeys) {
                readGuide(app.http, Samsung.GUIDE, samsung.associate { it.key.removePrefix("samsung:") to it.key }, stopEarly = false,
                    art = true)
            }
        }
        // Each of the household's lists, from the guide it was given, else the one its header names
        for (list in IptvLists.lists) {
            val channels = kept.channels.filter { LineupParts.of(it) == LineupParts.list(list.id) }
            val ids = Iptv.guideIds(channels)
            val addresses = list.guide?.let { listOf(it) } ?: lists[list.id]?.guides.orEmpty()
            if (ids.isEmpty() || addresses.isEmpty()) continue
            val name = GuideFile.list(list.id)
            val keys = ids.values.toSet()
            if (due(name, keys)) source(context, name, keys) { listGuide(context, list.id, addresses, ids) }
        }
        // dobleM's, for Atresmedia's channels alone, which open in their app: only while atresplayer is on the TV, last,
        // as it is the slowest read
        val atres = LiveCatalog.APPS.filter { it.guide?.first == GuideSource.DOBLEM }
        val installed = withContext(Dispatchers.IO) { AppCatalog.installed(context).mapValues { it.value.label } }
        val doblem = LiveCatalog.guideIds(GuideSource.DOBLEM).values.filter { it in offered }.toSet()
        if (atres.any { LiveCatalog.appOnTv(it, installed) != null } && due(GuideFile.DOBLEM, doblem)) {
            source(context, GuideFile.DOBLEM, doblem) {
                readGuide(app.http, DOBLEM_GUIDE, LiveCatalog.guideIds(GuideSource.DOBLEM), stopEarly = true, art = false)
            }
        }
    }

    /**
     * A list's guide from [addresses] (the household's own, else up to three its header names), for the list's channels
     * ([ids]: the guide's id to the key), the pictures with them: the household chose that guide. Its counts kept for
     * Ajustes.
     */
    private suspend fun listGuide(context: Context, id: String, addresses: List<String>, ids: Map<String, String>): Map<String, List<Programme>> {
        val http = NocteApp.of(context).lists
        val out = LinkedHashMap<String, List<Programme>>()
        var failure: Exception? = null
        for (address in addresses) {
            val left = ids.filterValues { it !in out }
            if (left.isEmpty()) break
            try {
                out.putAll(readGuide(http, IptvName.asked(address), left, stopEarly = false, art = true))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                failure = failed
            }
        }
        if (out.isEmpty() && failure != null) throw failure
        updateList(context, id) { it.copy(guided = out.size) }
        return out
    }

    /**
     * The logos the lineup's channels and the catalog's want and nobody measured yet (a new lineup's, or all of them the
     * first time), fetched through Coil a few at a time and measured (LiveLogos), each batch drawn as it is measured and the
     * file written with them; what is no longer wanted forgotten. Between batches a quiet moment, none while a live screen
     * is open (Directo shows them). Once a lineup, those measured that Coil's disk cache has let go since are fetched again
     * too: the marks read their logos there alone. Logs carry counts and times alone.
     */
    private suspend fun logos(context: Context) {
        val kept = sourced ?: return
        val wanted = LiveLogos.wanted(kept, kept.logos)
        val gone = if (warmed == kept.made) emptySet()
        else withContext(Dispatchers.IO) { LiveLogos.uncached(context, kept.plates.keys.filter { it in wanted }) }
        warmed = kept.made
        val missing = wanted - kept.plates.keys - tried + gone
        if (missing.isEmpty()) return
        val started = System.nanoTime()
        val fresh = LiveLogos.measure(context, missing, between = { pause { attending > 0 } }) { batch ->
            // The lineup as it is now (a part may have come meanwhile), with this batch measured: its marks draw at once
            val now = sourced ?: return@measure
            sourced = now.measured(now.plates + batch)
        }
        tried = tried + missing
        val now = sourced ?: return
        val still = LiveLogos.wanted(now, now.logos)
        sourced = now.measured((now.plates + fresh).filterKeys { it in still })
        saveLineup(context)
        Out.i("live: ${fresh.size} logos measured of ${missing.size} asked for in ${(System.nanoTime() - started) / 1_000_000} ms")
    }

    /** Whether a source was read over a day ago, or what is kept of its channels ends within [SHORT_S]. */
    private fun runsShort(source: String, channels: List<Channel>, now: Long): Boolean {
        if (now - (sources[source] ?: 0L) > DAY_S) return true
        val ends = channels.mapNotNull { channel -> fetched.channels[channel.key]?.let { Schedule.until(it) } }
        return ends.isEmpty() || ends.min() - now < SHORT_S
    }

    /**
     * Whether a source is wanted at once: a live screen is open, and the source was never read or none of its channels
     * ([wanted]) has anything kept for now.
     */
    private fun hurry(source: String, wanted: Set<String>): Boolean {
        if (attending == 0) return false
        if (sources[source] == null) return true
        val now = epoch()
        return wanted.none { GuideDue.covered(fetched[it], now) }
    }

    /**
     * One source of the guide read (after a quiet moment, none while a screen waits for it) for the channels [wanted] from
     * it, and merged into what is kept, the file written at once with when it was read and for which channels.
     */
    private suspend fun source(context: Context, name: String, wanted: Set<String>, fetch: suspend () -> Map<String, List<Programme>>) {
        pause { hurry(name, wanted) }
        val started = System.nanoTime()
        val fresh = try {
            fetch()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failed: Exception) {
            // The failure's type alone: an address may be in its message
            Out.failure("live: the $name guide failed", failed)
            return
        }
        val now = epoch()
        val merged = GuideFile.merged(fetched, fresh, now - BEHIND_S, now + AHEAD_S, LiveChannels.guided(sourced), now)
        val kept = sources + (name to now)
        val readFor = asked + (name to wanted)
        fetched = merged
        sources = kept
        asked = readFor
        files.withLock { withContext(Dispatchers.IO) { write(context, GUIDE_FILE, GuideFile.write(GuideFile.Kept(merged, kept, readFor))) } }
        Out.i("live: $name guide, ${fresh.size} channels, ${fresh.values.sumOf { it.size }} programmes " +
            "in ${(System.nanoTime() - started) / 1_000_000} ms")
    }

    /**
     * The parts of the lineup due now ([LineupParts.due]: missing alone, or with [stale] what is a day old too), one after
     * another, each showing as it comes ([Lineup.with]): one failing leaves what was kept of it, is named in [failed] and
     * asked for again later; the logos measured so far go with each; those new are measured after it ([logos]). Waits for a
     * quiet moment before each, none while a live screen is open.
     */
    private suspend fun makeLineup(context: Context, stale: Boolean) {
        val parts = due(stale)
        if (parts.isEmpty()) return
        val http = NocteApp.of(context).http
        val started = System.nanoTime()
        preparing = true
        try {
            for (part in parts) {
                pause { attending > 0 }
                val made = runPart(part) { makePart(context, http, part) }
                val now = epoch()
                if (made == null) {
                    failed = failed + (part to now)
                    continue
                }
                failed = failed - part
                // A list removed while it was read is not put back
                val listId = LineupParts.listId(part)
                if (listId != null && IptvLists.find(listId) == null) continue
                sourced = (sourced ?: Lineup(now, emptyList())).with(part, made, now)
                // A logo that could not be had yesterday is asked for again with today's lineup
                tried = emptySet()
            }
            saveLineup(context)
        } finally {
            preparing = false
        }
        val made = sourced ?: return
        val counts = made.channels.groupingBy { it.origin }.eachCount()
        Out.i("live: lineup of ${made.channels.size} channels (${counts[Origin.BROADCASTER] ?: 0} broadcasters, " +
            "${counts[Origin.RAKUTEN] ?: 0} Rakuten, ${counts[Origin.SAMSUNG] ?: 0} Samsung, ${counts[Origin.PLUTO] ?: 0} Pluto, " +
            "${counts[Origin.IPTV] ?: 0} from ${IptvLists.lists.size} lists), ${parts.size} parts made, " +
            "${parts.count { it in failed }} failed, in ${(System.nanoTime() - started) / 1_000_000} ms")
    }

    /** One part of the lineup, as its source gives it today. */
    private suspend fun makePart(context: Context, http: OkHttpClient, part: String): List<Channel> = when (part) {
        LineupParts.TDT -> Lineup.broadcasters(withContext(Dispatchers.IO) { TdtList.streams(JSONObject(text(http, TdtList.URL))) })
        LineupParts.RAKUTEN -> Rakuten.lineup(RakutenTv.listing(http) { pause { attending > 0 } })
        // Samsung's while its redirect host resolves to a public address: quietly none when the household's DNS blocks it
        LineupParts.SAMSUNG -> withContext(Dispatchers.IO) {
            val addresses = runCatching { InetAddress.getAllByName(Samsung.REDIRECT_HOST).toList() }.getOrDefault(emptyList())
            if (!Samsung.reachable(addresses)) {
                Out.i("live: Samsung TV Plus's redirect host does not resolve here: its channels are not offered")
                emptyList()
            } else Samsung.channels(JSONObject(text(http, Samsung.CHANNELS)))
        }
        LineupParts.PLUTO -> {
            val session = Pluto.session(http)
            PlutoGuide.lineup(Pluto.channelsJson(http, session), Pluto.categories(http, session))
        }
        else -> listPart(context, LineupParts.listId(part) ?: error("no such part"))
    }

    /** A list's channels, read from its address (gzipped or not), what it says of itself kept for Ajustes. */
    private suspend fun listPart(context: Context, id: String): List<Channel> {
        val list = IptvLists.find(id) ?: return emptyList()
        reading = reading + id
        try {
            val parsed = try {
                withContext(Dispatchers.IO) { stream(NocteApp.of(context).lists, IptvName.asked(list.address)) { M3u.read(it) } }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                updateList(context, id) { it.copy(failed = epoch(), why = ListFailure.of(failed)) }
                throw failed
            }
            if (!parsed.header && parsed.entries.isEmpty()) {
                updateList(context, id) { it.copy(failed = epoch(), why = ListFailure.NOT_A_LIST) }
                throw IOException("not a list")
            }
            val channels = Iptv.channels(id, parsed)
            updateList(context, id) {
                ListState(guides = parsed.guides, channels = channels.size, skipped = parsed.skipped, cut = parsed.cut,
                    at = epoch(), guided = it.guided)
            }
            Out.i("live: a list of ${channels.size} channels (${parsed.skipped} left out, ${parsed.guides.size} guides named)")
            return channels
        } finally {
            reading = reading - id
        }
    }

    /**
     * A list the household added (Ajustes › Directo › Listas, the phone's page): read at once, in the keeper's scope, then
     * its guide and its logos with the pass's next look.
     */
    fun added(context: Context, id: String) {
        val app = context.applicationContext
        scope.launch {
            load(app)
            failed = failed - LineupParts.list(id)
            makeParts(app, stale = false)
            kick.trySend(Unit)
        }
    }

    /** Actualizar on a list: read again now, its guide with it. */
    fun refresh(context: Context, id: String) {
        val app = context.applicationContext
        scope.launch {
            load(app)
            val part = LineupParts.list(id)
            failed = failed - part
            // Its time forgotten, so the part is due, and its guide's, so the guide is read again with it
            sourced = sourced?.let { Lineup(it.made, it.channels, it.plates, it.logos, it.parts - part) }
            sources = sources - GuideFile.list(id)
            makeParts(app, stale = false)
            kick.trySend(Unit)
        }
    }

    /** Quitar on a list: its channels leave Directo at once, what is kept of it with them. */
    fun removed(context: Context, id: String) {
        val app = context.applicationContext
        scope.launch {
            load(app)
            val part = LineupParts.list(id)
            failed = failed - part
            sourced = sourced?.without(part)
            sources = sources - GuideFile.list(id)
            asked = asked - GuideFile.list(id)
            lists = lists - id
            saveLineup(app)
            saveLists(app)
        }
    }

    /** What is known of list [id] changed by [change], and written. */
    private suspend fun updateList(context: Context, id: String, change: (ListState) -> ListState) {
        lists = lists + (id to change(lists[id] ?: ListState()))
        saveLists(context)
    }

    private suspend fun saveLists(context: Context) {
        val kept = lists.filterKeys { id -> IptvLists.find(id) != null }
        files.withLock { withContext(Dispatchers.IO) { writePrivate(context, LISTS_FILE, ListState.writeAll(kept)) } }
    }

    /** The lineup as it is now, written whole (one writer at a time). */
    private suspend fun saveLineup(context: Context) {
        files.withLock {
            val now = sourced ?: return@withLock
            withContext(Dispatchers.IO) { write(context, LINEUP_FILE, now.write()) }
        }
    }

    /** A part of the lineup, or null when it failed (its type logged alone). */
    private suspend fun <T> runPart(name: String, part: suspend () -> T): T? = try {
        part()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failed: Exception) {
        // A list's part by its kind alone: its id is no one's business either
        Out.failure("live: the lineup's ${if (LineupParts.isList(name)) "list" else name} part failed", failed)
        null
    }

    /** A channel the player can put on: the lineup's, or a broadcaster's on YouTube live (La Séptima), which needs none. */
    fun find(key: String): Channel? {
        val lineup = lineup
        return lineup?.find(key) ?: LiveChannels.catalogs(lineup, LiveCatalog.onYouTube()).firstOrNull { it.key == key }
    }

    /** The guide's XMLTV from [url], gzipped or not, read as a stream at a low priority: the wanted channels alone. */
    private suspend fun readGuide(http: OkHttpClient, url: String, wanted: Map<String, String>, stopEarly: Boolean,
                                  art: Boolean): Map<String, List<Programme>> = withContext(Dispatchers.IO) {
        val now = epoch()
        stream(http, url) { reader ->
            Xmltv.read(reader, wanted, now - BEHIND_S, now + AHEAD_S, stopEarly, art)
        }
    }

    private fun <T> stream(http: OkHttpClient, url: String, read: (Reader) -> T): T {
        val request = Request.Builder().url(url).header("User-Agent", AGENT).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpRefused(response.code)
            val input = BufferedInputStream(response.body?.byteStream() ?: throw IOException("no body"), 65_536)
            input.mark(2)
            val gzipped = input.read() == 0x1f && input.read() == 0x8b
            input.reset()
            val raw = if (gzipped) GZIPInputStream(input, 65_536) else input
            val priority = Process.getThreadPriority(Process.myTid())
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            try {
                return InputStreamReader(raw, Charsets.UTF_8).use { read(it) }
            } finally {
                Process.setThreadPriority(priority)
            }
        }
    }

    /** An answer that was not a success: its code alone. */
    class HttpRefused(val code: Int) : IOException("answered $code")

    /** A JSON file, gzipped or not, whole: TDTChannels' list (half a megabyte) and Samsung's line-up (two). */
    private fun text(http: OkHttpClient, url: String): String = stream(http, url) { it.readText() }

    /** A quiet moment before the next request ([pause] with nothing to hurry it): the library's channels' pass. */
    private suspend fun quiet() = pause { false }

    /**
     * A quiet moment, as the daily work waits for one: nobody pressing a key and nothing playing, a short pause, and quiet
     * again; none while [hurry] says a screen is waiting for what comes next, looked at as it waits.
     */
    private suspend fun pause(hurry: () -> Boolean) {
        suspend fun calm() {
            while (!hurry() && !Quiet.now()) delay(500)
        }
        calm()
        var waited = 0L
        while (waited < PAUSE_MS && !hurry()) {
            delay(250)
            waited += 250
        }
        calm()
    }

    private fun read(context: Context, name: String): String? =
        File(context.filesDir, name).takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

    private fun readPrivate(context: Context, name: String): String? =
        File(context.noBackupFilesDir, name).takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

    private fun write(context: Context, name: String, text: String) = writeIn(context.filesDir, name, text)

    private fun writePrivate(context: Context, name: String, text: String) = writeIn(context.noBackupFilesDir, name, text)

    private fun writeIn(folder: File, name: String, text: String) {
        val target = File(folder, name)
        val incoming = File(folder, "$name.new")
        incoming.writeText(text)
        if (!incoming.renameTo(target)) {
            target.delete()
            incoming.renameTo(target)
        }
    }

    /** The shots' household: a lineup and a guide set by hand, never written. */
    fun standIn(lineup: Lineup, guide: Guide, lists: Map<String, ListState> = emptyMap(), reading: Set<String> = emptySet()) {
        sourced = lineup
        fetched = guide
        standInLists(lists, reading)
    }

    /** The shots' Ajustes › Directo: how each of the household's lists stands, set by hand, never written. */
    fun standInLists(lists: Map<String, ListState>, reading: Set<String> = emptySet()) {
        this.lists = lists
        this.reading = reading
        loaded = true
    }

    private const val TDT_GUIDE = "https://www.tdtchannels.com/epg/TV.xml.gz"
    private const val DOBLEM_GUIDE = "https://raw.githubusercontent.com/davidmuma/EPG_dobleM/master/guiatv.xml.gz"
}

/** Why a list could not be read, as Ajustes says it. */
enum class ListFailure {
    /** Its address answered nothing, or an error. */
    UNREACHABLE,
    /** What came is no M3U list. */
    NOT_A_LIST;

    companion object {
        fun of(@Suppress("UNUSED_PARAMETER") failed: Exception): ListFailure = UNREACHABLE
    }
}

/**
 * What the keeper knows of one list (Ajustes › Directo › Listas): the guides its header names, its channels, those left
 * out, whether it brought more than Nocte keeps ([cut]), when it was read and when it last failed and why, and how many
 * of its channels its guide had. Kept in the app's private storage: a guide's address is the household's too.
 */
data class ListState(val guides: List<String> = emptyList(), val channels: Int = 0, val skipped: Int = 0, val cut: Boolean = false,
                     val at: Long = 0, val failed: Long = 0, val why: ListFailure? = null, val guided: Int = 0) {
    /** Whether its last read failed (after its last good one). */
    val failing: Boolean get() = why != null && failed >= at

    companion object {
        fun writeAll(states: Map<String, ListState>): String = JSONObject().apply {
            states.forEach { (id, s) ->
                put(id, JSONObject().put("guides", org.json.JSONArray(s.guides)).put("channels", s.channels).put("skipped", s.skipped)
                    .put("cut", s.cut).put("at", s.at).put("failed", s.failed).put("guided", s.guided)
                    .apply { s.why?.let { put("why", it.name) } })
            }
        }.toString()

        fun readAll(text: String?): Map<String, ListState> {
            val json = runCatching { JSONObject(text ?: return emptyMap()) }.getOrNull() ?: return emptyMap()
            return json.keys().asSequence().mapNotNull { id ->
                val o = json.optJSONObject(id) ?: return@mapNotNull null
                val guides = o.optJSONArray("guides")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf(M3u::web) } }
                id to ListState(guides.orEmpty(), o.optInt("channels"), o.optInt("skipped"), o.optBoolean("cut"), o.optLong("at"),
                    o.optLong("failed"), ListFailure.entries.firstOrNull { it.name == o.optString("why") }, o.optInt("guided"))
            }.toMap()
        }
    }
}
