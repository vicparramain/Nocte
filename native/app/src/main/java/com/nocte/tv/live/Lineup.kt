package com.nocte.tv.live

import com.nocte.tv.services.Services
import org.json.JSONArray
import org.json.JSONObject

/**
 * The channels Nocte plays itself, as the keeper last made them (LiveKeeper): the broadcasters', Samsung's, Pluto's, Rakuten's;
 * every logo the keeper has measured, by its address ([plates]: these channels' and the apps' and La Séptima's, which
 * [LiveChannels.offered] adds), each channel's own given it ([LiveLogos.stamp]); the catalog's channels' logos by key
 * ([logos]: LiveLogos.CATALOG; the shots' painted ones); and when each source's part was last made ([parts],
 * [LineupParts]), so that a part that did not come is asked for again on its own, never taken as made with the rest.
 */
class Lineup(val made: Long, val channels: List<Channel>, val plates: Map<String, LogoPlate> = emptyMap(),
             val logos: Map<String, String> = LiveLogos.CATALOG, val parts: Map<String, Long> = LineupParts.inferred(channels, made)) {
    fun find(key: String): Channel? = channels.firstOrNull { it.key == key }

    /** This lineup with [plates] as what is measured, each channel's logo given its own. */
    fun measured(plates: Map<String, LogoPlate>): Lineup =
        Lineup(made, channels.map { LiveLogos.stamp(it, plates, logos) }, plates, logos, parts)

    /** [more] channels (the library's) after these, the logos as they are. */
    operator fun plus(more: List<Channel>): Lineup = Lineup(made, channels + more, plates, logos, parts)

    /**
     * This lineup with [part]'s channels as [fresh] made them at [at] ([LineupParts.of]): that part's old ones gone, every
     * other part's as it was, each logo measured so far given to its channel.
     */
    fun with(part: String, fresh: List<Channel>, at: Long): Lineup =
        Lineup(at, channels.filter { LineupParts.of(it) != part } + fresh, plates, logos, parts + (part to at)).measured(plates)

    /** This lineup without [part] (a list the household removed): its channels and its time gone. */
    fun without(part: String): Lineup =
        Lineup(made, channels.filter { LineupParts.of(it) != part }, plates, logos, parts - part)

    fun write(): String = JSONObject().put("made", made).put("parts", JSONObject(parts as Map<*, *>)).put("channels", JSONArray().apply {
        for (channel in channels) put(JSONObject()
            .put("key", channel.key).put("name", channel.name).put("group", channel.group.name)
            .put("origin", channel.origin.name).put("short", channel.short).put("tone", channel.tone)
            .put("fps", channel.fps.toDouble())
            .apply {
                channel.stream?.let { put("stream", it) }
                channel.agent?.let { put("agent", it) }
                channel.logo?.let { put("logo", it) }
                channel.listNumber?.let { put("number", it) }
                channel.listGroup?.let { put("listGroup", it) }
                channel.referrer?.let { put("referrer", it) }
                channel.guideId?.let { put("guideId", it) }
            })
    }).put("plates", JSONObject().apply { plates.forEach { (logo, plate) -> put(logo, plate.write()) } }).toString()

    companion object {
        /** As [write] wrote it; null for anything else. A channel of a group or origin this Nocte lacks is left out. */
        fun read(text: String?): Lineup? {
            val json = runCatching { JSONObject(text ?: return null) }.getOrNull() ?: return null
            val array = json.optJSONArray("channels") ?: return null
            val channels = (0 until array.length()).mapNotNull { index ->
                val o = array.optJSONObject(index) ?: return@mapNotNull null
                val group = Group.entries.firstOrNull { it.name == o.optString("group") } ?: return@mapNotNull null
                val origin = Origin.entries.firstOrNull { it.name == o.optString("origin") } ?: return@mapNotNull null
                val key = o.optString("key").takeIf { ':' in it } ?: return@mapNotNull null
                val name = o.optString("name").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                Channel(key, name, group, origin,
                    stream = o.optString("stream").takeIf { it.isNotEmpty() },
                    agent = o.optString("agent").takeIf { it.isNotEmpty() },
                    // A broadcaster's is the catalog's as this Nocte has it (measured gives it), never an older one's
                    logo = o.optString("logo").takeIf { it.isNotEmpty() && origin != Origin.BROADCASTER },
                    short = o.optString("short").ifEmpty { LiveCatalog.letters(name) },
                    tone = o.optInt("tone", 0).coerceIn(0, LiveCatalog.TONES - 1),
                    fps = o.optDouble("fps", 0.0).toFloat(),
                    listNumber = o.optInt("number", 0).takeIf { it > 0 },
                    listGroup = o.optString("listGroup").takeIf { it.isNotEmpty() },
                    referrer = o.optString("referrer").takeIf { it.isNotEmpty() },
                    guideId = o.optString("guideId").takeIf { it.isNotEmpty() })
            }
            // A file of before the logos were measured has none: the keeper measures them at its next pass
            val kept = json.optJSONObject("plates")
            val plates = kept?.keys()?.asSequence()?.mapNotNull { logo -> LogoPlate.read(kept.optJSONObject(logo))?.let { logo to it } }
                ?.toMap().orEmpty()
            val made = json.optLong("made")
            // A file of before the parts were kept (29 December 2026) says nothing of them: each source with channels in it
            // counts as made with the lineup, and one with none as never made, so it is asked for at once
            val parts = json.optJSONObject("parts")?.let { p -> p.keys().asSequence().associateWith { p.optLong(it) } }
                ?: LineupParts.inferred(channels, made)
            return Lineup(made, channels, parts = parts).measured(plates)
        }

        /**
         * The lineup from today's sources: the broadcasters TDTChannels lists today ([streams], key to address), each with
         * its logo ([logos], LiveLogos.CATALOG's), then Samsung's, Pluto's and Rakuten's channels as their parsers made them;
         * the logos measured so far ([plates]) given to their channels.
         */
        fun of(made: Long, streams: Map<String, String>, samsung: List<Channel>, pluto: List<Channel>,
               rakuten: List<Channel> = emptyList(), plates: Map<String, LogoPlate> = emptyMap(),
               logos: Map<String, String> = LiveLogos.CATALOG): Lineup {
            val all = broadcasters(streams, logos) + samsung + pluto + rakuten
            return Lineup(made, all, logos = logos, parts = LineupParts.SOURCES.associateWith { made }).measured(plates)
        }

        /** The broadcasters TDTChannels lists today ([streams], key to address), each with its logo ([logos]). */
        fun broadcasters(streams: Map<String, String>, logos: Map<String, String> = LiveLogos.CATALOG): List<Channel> =
            LiveCatalog.BROADCASTERS.mapNotNull { b ->
                val stream = streams[b.key] ?: return@mapNotNull null
                // Spain's broadcasters send 25 or 50 frames a second: the display goes to 50 Hz before the first frame
                Channel(b.key, b.name, b.group, Origin.BROADCASTER, stream = stream, logo = logos[b.key], short = b.short,
                    tone = b.tone, fps = 50f)
            }
    }
}

/**
 * The lineup's parts, each made on its own (LiveKeeper; the household's fresh install of 29 December 2026, whose first
 * Directo kept the broadcasters alone for a day: the lineup was cut short as Directo closed, and what it had made counted
 * as the whole): TDTChannels' broadcasters, Rakuten's, Samsung's and Pluto's channels, and each of the household's IPTV
 * lists ([list]). Pure, so the computer's tests run it.
 */
object LineupParts {
    const val TDT = "tdt"
    const val RAKUTEN = "rakuten"
    const val SAMSUNG = "samsung"
    const val PLUTO = "pluto"
    private const val LIST = "list:"

    /** The sources' parts in the order they are made: the broadcasters first, Pluto's last (its session first). */
    val SOURCES = listOf(TDT, RAKUTEN, SAMSUNG, PLUTO)

    /** A part made longer ago than this is made again by the hourly look (GuideDue's day). */
    const val DAY_S = GuideDue.DAY_S
    /** A part never made, or made longer ago than this, is missing: Directo waits for it as it opens. */
    const val MISSING_S = 2 * 86_400L
    /** A part that failed is asked for again no sooner than this. */
    const val RETRY_S = 600L

    /** The part of one of the household's lists, by its id (live/Iptv.kt). */
    fun list(id: String): String = LIST + id

    /** Whether [part] is one of the household's lists. */
    fun isList(part: String): Boolean = part.startsWith(LIST)

    /** The list's id of a list's part. */
    fun listId(part: String): String? = part.removePrefix(LIST).takeIf { isList(part) && it.isNotEmpty() }

    /** The part a channel comes from; none for those the lineup does not make (the apps', YouTube's, the library's). */
    fun of(channel: Channel): String? = when (channel.origin) {
        Origin.BROADCASTER -> TDT
        Origin.RAKUTEN -> RAKUTEN
        Origin.SAMSUNG -> SAMSUNG
        Origin.PLUTO -> PLUTO
        Origin.IPTV -> Iptv.listOf(channel.key)?.let(::list)
        Origin.APP, Origin.YOUTUBE, Origin.LIBRARY -> null
    }

    /** A lineup of before the parts were kept: each source with channels in it made at [made]. */
    fun inferred(channels: List<Channel>, made: Long): Map<String, Long> =
        channels.mapNotNullTo(LinkedHashSet()) { of(it) }.associateWith { made }

    /**
     * The parts of [wanted] to make now, in its order: those never made, made over [MISSING_S] ago or in the future (a clock
     * put right), and with [stale] those made over [DAY_S] ago; none that failed within [RETRY_S] ([failed]: when each did).
     */
    fun due(parts: Map<String, Long>, wanted: List<String>, failed: Map<String, Long>, now: Long, stale: Boolean): List<String> =
        wanted.filter { part ->
            val made = parts[part]
            val age = made?.let { now - it }
            val wants = age == null || age < 0 || age > MISSING_S || (stale && age > DAY_S)
            wants && failed[part]?.let { now - it in 0 until RETRY_S } != true
        }
}

/** What Directo, the guide and the player's list offer: the lineup and the apps' channels, by group. */
object LiveChannels {
    /**
     * The channels offered: the lineup's, every app channel, opening its app where it is on the TV ([installed]:
     * package to name) and its Play Store page where it is not (the user, 8 December 2026: Telecinco's were missing),
     * and the broadcasters on YouTube live Nocte plays itself (La Séptima: LiveCatalog.ON_YOUTUBE, no app needed),
     * group by group in Directo's order, the broadcasters' and the apps' first ([LiveCatalog.ORDER]), then Rakuten's,
     * Samsung's and Pluto's in their own order, then the household's lists' in theirs. A channel two sources carry
     * ([sameChannel]: RTVE's Somos Cine on Samsung, Rakuten's Comedia there too) is offered once, from the first of them in
     * that order: the broadcaster's own, else Rakuten's, whose streams need no redirect the household's DNS may block.
     */
    fun offered(lineup: Lineup?, installed: Map<String, String>): List<Channel> {
        val apps = LiveCatalog.APPS.map { app ->
            val pkg = LiveCatalog.appOnTv(app, installed)
            Channel(app.key, app.name, app.group, Origin.APP, app = pkg, link = app.link, short = app.short, tone = app.tone,
                storeName = if (pkg == null) LiveCatalog.storeName(app) else null,
                storeLink = if (pkg == null) LiveCatalog.storeLink(app) else null)
        }
        val all = (lineup?.channels.orEmpty() + catalogs(lineup, LiveCatalog.onYouTube() + apps)).withIndex()
            .sortedWith(compareBy({ ORIGINS.getValue(it.value.origin) }, { it.index }))
            .distinctBy { it.value.key }.distinctBy { sameChannel(it.value) }
        val order = LiveCatalog.ORDER.withIndex().associate { it.value to it.index }
        return all.sortedWith(compareBy(
            { it.value.group.ordinal },
            { ORIGINS.getValue(it.value.origin) },
            { order[it.value.key] ?: Int.MAX_VALUE },
            { it.index },
        )).map { it.value }
    }

    /**
     * The catalog's channels the lineup does not hold (the apps', La Séptima's) with their logos ([Lineup.logos]) and what was
     * measured of them ([Lineup.plates]); without a lineup, as they are (the monogram, or the app's icon).
     */
    fun catalogs(lineup: Lineup?, channels: List<Channel>): List<Channel> =
        if (lineup == null) channels else channels.map { LiveLogos.stamp(it, lineup.plates, lineup.logos) }

    /**
     * Where each source's channels come in a group, and which source keeps a channel two of them carry: the household's
     * own lists last, so a channel Nocte has from its own source (a broadcaster, Pluto's, Samsung's, Rakuten's, with its
     * logo, its guide and its pictures) keeps it, and a list brings what none of them has.
     */
    private val ORIGINS = mapOf(Origin.BROADCASTER to 0, Origin.APP to 0, Origin.YOUTUBE to 0, Origin.LIBRARY to 0,
        Origin.RAKUTEN to 1, Origin.SAMSUNG to 2, Origin.PLUTO to 3, Origin.IPTV to 4)

    /**
     * A channel by its name, whichever source carries it: no case, accents or signs, without Rakuten's tail ("Comedia -
     * Rakuten TV") or RTVE's head ("RTVE Somos Cine"), which the sources add to the same channel.
     */
    fun sameChannel(channel: Channel): String {
        val plain = Services.plain(channel.name).removeSuffix("rakutentv")
        return if (plain.startsWith("rtve") && plain.length > 6) plain.removePrefix("rtve") else plain
    }

    /**
     * The channels whose programmes the guide keeps: the lineup's, every app's (offered with their app or not) and the
     * broadcasters' on YouTube live (La Séptima, whose programmes the merge dropped until 9 December 2026).
     */
    fun guided(lineup: Lineup?): Set<String> =
        (lineup?.channels.orEmpty().map { it.key } + LiveCatalog.APPS.map { it.key } + LiveCatalog.ON_YOUTUBE.map { it.key }).toSet()
}
