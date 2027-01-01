package com.nocte.tv.live

import com.nocte.tv.sonos.Lan
import okhttp3.Call
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.BufferedReader
import java.io.Reader
import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.net.UnknownHostException
import java.security.MessageDigest

/**
 * An M3U list as the household gives it (roadmap.md, step 3: the IPTV reader), read line by line, never whole: the guide's
 * addresses in its header (url-tvg, x-tvg-url, tvg-url) and each channel's #EXTINF (tvg-id, tvg-name, tvg-logo,
 * group-title, tvg-chno and its name after the comma), the options before its address (#EXTVLCOPT's user agent and
 * referrer, #EXTGRP's group, Kodi's #KODIPROP) and Kodi's headers after a pipe in the address. Only what Nocte can play
 * openly is kept: an address by http or https, never one a #KODIPROP names a licence for (DRM: CLAUDE.md, free and
 * legal sources only). Pure, so the computer's tests run it.
 */
object M3u {
    /** One channel of a list, as the list writes it. */
    data class Entry(
        val name: String,
        val url: String,
        val tvgId: String? = null,
        val tvgName: String? = null,
        val logo: String? = null,
        val group: String? = null,
        val number: Int? = null,
        val agent: String? = null,
        val referrer: String? = null,
    )

    /**
     * A list read: its channels in its order, the guides its header names, how many entries were left out ([skipped]: a
     * licence's, an address Nocte cannot play, a name-less one), whether it had an #EXTM3U header, and whether it brought
     * more than [MOST] channels ([cut]: the rest is not read).
     */
    data class Parsed(val entries: List<Entry>, val guides: List<String>, val skipped: Int, val header: Boolean,
                      val cut: Boolean = false)

    /** The most channels one list brings: Directo, the guide and the player's list stay quick with them. */
    const val MOST = 1_500
    /** The most guides a header may name that are read. */
    const val MOST_GUIDES = 3
    /** A line longer than this is no list's: it is left out. */
    private const val LONGEST_LINE = 8_192

    fun read(reader: Reader, most: Int = MOST): Parsed {
        val lines = if (reader is BufferedReader) reader else BufferedReader(reader, 65_536)
        val entries = ArrayList<Entry>()
        val guides = LinkedHashSet<String>()
        var skipped = 0
        var header = false
        var info: Info? = null
        var group: String? = null
        var agent: String? = null
        var referrer: String? = null
        var licensed = false
        var first = true
        var cut = false
        while (true) {
            var line = lines.readLine() ?: break
            if (first) {
                line = line.removePrefix("\uFEFF")
                first = false
            }
            line = line.trim()
            if (line.isEmpty()) continue
            if (line.length > LONGEST_LINE) {
                if (!line.startsWith("#")) skipped++
                info = null
                continue
            }
            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> {
                    header = true
                    val attributes = attributes(line.substring(7))
                    for (name in GUIDE_ATTRIBUTES) attributes[name]?.split(',')?.map { it.trim() }
                        ?.filter { web(it) }?.forEach { guides.add(it) }
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    // An #EXTINF with no address after it is left out. The options since the last address are this
                    // channel's, before its #EXTINF or after it (Kodi's lists name a licence either side)
                    if (info != null) skipped++
                    info = extinf(line.substring(8))
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> group = line.substring(8).trim().ifEmpty { null }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val option = line.substring(11).trim()
                    val (key, value) = option.substringBefore('=').trim().lowercase() to option.substringAfter('=', "").trim()
                    when (key) {
                        "http-user-agent" -> agent = value.ifEmpty { null }
                        "http-referrer", "http-referer" -> referrer = value.ifEmpty { null }
                    }
                }
                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val key = line.substring(10).substringBefore('=').trim().lowercase()
                    if (key.contains("license") || key.contains("drm")) licensed = true
                }
                line.startsWith("#") -> Unit
                else -> {
                    val made = info?.let { entry(it, line, group, agent, referrer) }
                    if (made == null || licensed) skipped++
                    else if (entries.size >= most) {
                        // A list longer than Nocte keeps: the rest is not read
                        cut = true
                        info = null
                        break
                    } else entries.add(made)
                    info = null
                    group = null
                    agent = null
                    referrer = null
                    licensed = false
                }
            }
        }
        if (info != null) skipped++
        return Parsed(entries, guides.take(MOST_GUIDES), skipped, header, cut)
    }

    /** The guide's addresses a header may name, in the order they are taken. */
    private val GUIDE_ATTRIBUTES = listOf("url-tvg", "x-tvg-url", "tvg-url")

    /** An #EXTINF's attributes and its name. */
    private class Info(val attributes: Map<String, String>, val name: String)

    private fun extinf(rest: String): Info {
        // The name follows the first comma outside the attributes' quotes
        var quote: Char? = null
        var comma = -1
        for ((index, c) in rest.withIndex()) {
            if (quote != null) {
                if (c == quote) quote = null
            } else if (c == '"' || c == '\'') quote = c
            else if (c == ',') {
                comma = index
                break
            }
        }
        val head = if (comma < 0) rest else rest.substring(0, comma)
        val name = if (comma < 0) "" else rest.substring(comma + 1).trim()
        return Info(attributes(head), name)
    }

    /** A channel from its #EXTINF and the address after it, or none for an address Nocte cannot play. */
    private fun entry(info: Info, line: String, group: String?, agent: String?, referrer: String?): Entry? {
        // Kodi's headers after a pipe: "https://…/a.m3u8|User-Agent=…&Referer=…"
        val address = line.substringBefore('|').trim()
        val piped = if ('|' in line) headers(line.substringAfter('|')) else emptyMap()
        if (!web(address)) return null
        val a = info.attributes
        val name = Xmltv.clean(info.name).ifEmpty { a["tvg-name"]?.let(Xmltv::clean).orEmpty() }.takeIf { it.isNotEmpty() } ?: return null
        return Entry(
            name = name,
            url = address,
            tvgId = a["tvg-id"]?.trim()?.takeIf { it.isNotEmpty() },
            tvgName = a["tvg-name"]?.let(Xmltv::clean)?.takeIf { it.isNotEmpty() },
            logo = a["tvg-logo"]?.trim()?.takeIf { web(it) },
            group = (a["group-title"]?.let(Xmltv::clean)?.takeIf { it.isNotEmpty() } ?: group)?.let(::firstGroup),
            number = (a["tvg-chno"] ?: a["channel-number"])?.trim()?.toIntOrNull()?.takeIf { it in 1..99_999 },
            agent = piped["user-agent"] ?: agent ?: a["user-agent"]?.takeIf { it.isNotBlank() },
            referrer = piped["referer"] ?: piped["referrer"] ?: referrer,
        )
    }

    /** A group-title of several groups ("Noticias;Deportes") is its first one's. */
    private fun firstGroup(group: String): String = group.split(';').first().trim().ifEmpty { group }

    /** Kodi's headers after the pipe: names lowered, values as they were before the address was encoded. */
    private fun headers(text: String): Map<String, String> = text.split('&').mapNotNull { pair ->
        val name = pair.substringBefore('=').trim().lowercase().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val value = runCatching { URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8") }.getOrDefault("").trim()
        if (value.isEmpty()) null else name to value
    }.toMap()

    /** Attributes as name="value", name='value' or name=value, names lowered. */
    fun attributes(text: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var at = 0
        val n = text.length
        while (at < n) {
            while (at < n && (text[at].isWhitespace() || text[at] == ',')) at++
            val nameStart = at
            while (at < n && text[at] != '=' && !text[at].isWhitespace()) at++
            val name = text.substring(nameStart, at).lowercase()
            while (at < n && text[at].isWhitespace()) at++
            if (at >= n || text[at] != '=') {
                // A bare word (the duration "-1"): nothing to keep
                if (at == nameStart) at++
                continue
            }
            at++
            while (at < n && text[at].isWhitespace()) at++
            val value: String
            if (at < n && (text[at] == '"' || text[at] == '\'')) {
                val quote = text[at]
                val end = text.indexOf(quote, at + 1).let { if (it < 0) n else it }
                value = text.substring(at + 1, end)
                at = end + 1
            } else {
                val start = at
                while (at < n && !text[at].isWhitespace()) at++
                value = text.substring(start, at)
            }
            if (name.isNotEmpty()) out[name] = Xmltv.entities(value)
        }
        return out
    }

    /** An address Nocte reads or plays: http or https, with a host. */
    fun web(address: String): Boolean {
        val uri = runCatching { URI(address.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        return (scheme == "http" || scheme == "https") && !uri.host.isNullOrEmpty()
    }
}

/** What a list's stream is, as its address says. */
enum class StreamKind { HLS, DASH }

/**
 * The household's IPTV lists as Directo's channels (live/IptvLists.kt keeps the lists; LiveKeeper reads them as parts of its
 * lineup, [LineupParts.list]): each entry a channel of [Origin.IPTV] keyed by its list and its own id there, in the group of
 * Directo its list's group names ([groupOf]), else Tus listas; its logo measured as every channel's (LiveLogos); its
 * programmes from its list's guide by its tvg-id ([guideIds]). Pure.
 */
object Iptv {
    private const val PREFIX = "iptv:"

    /** A list's channel's key: its list's id, then its own (its tvg-id, else its name), made short. */
    fun key(list: String, own: String): String = PREFIX + list + ":" + digest(own.trim().lowercase())

    /** The list a channel's key names; none for a key of another source. */
    fun listOf(key: String): String? = key.removePrefix(PREFIX).substringBefore(':', "").takeIf { key.startsWith(PREFIX) && it.isNotEmpty() }

    /**
     * The channels of list [list] ([parsed]'s entries) in its order: each keyed by its tvg-id, else its name (a second with
     * the same takes a count after it), its group Directo's ([groupOf]), its number and group as its list gives them.
     */
    fun channels(list: String, parsed: M3u.Parsed): List<Channel> {
        val seen = HashMap<String, Int>()
        return parsed.entries.map { entry ->
            val own = entry.tvgId ?: entry.tvgName ?: entry.name
            val count = (seen[own.lowercase()] ?: 0) + 1
            seen[own.lowercase()] = count
            val key = key(list, if (count == 1) own else "$own#$count")
            // A box at home over plain http by its name ([IptvName]): the stream and the logo as Nocte asks them
            Channel(key, entry.name, groupOf(entry.group), Origin.IPTV, stream = IptvName.asked(entry.url), agent = entry.agent,
                logo = entry.logo?.let(IptvName::asked), tone = LiveCatalog.toneOf(key), listNumber = entry.number,
                listGroup = entry.group, referrer = entry.referrer, guideId = entry.tvgId ?: entry.tvgName)
        }
    }

    /**
     * What a stream's address says it is: HLS (.m3u8, .m3u, or m3u8 named in its query), DASH (.mpd); none for anything
     * else (a TS stream, an address that says nothing), which the player reads by what comes.
     */
    fun kindOf(address: String): StreamKind? {
        val uri = runCatching { URI(address.trim()) }.getOrNull() ?: return null
        val path = uri.rawPath?.lowercase().orEmpty()
        val query = uri.rawQuery?.lowercase().orEmpty()
        return when {
            path.endsWith(".m3u8") || path.endsWith(".m3u") || "m3u8" in query -> StreamKind.HLS
            path.endsWith(".mpd") || "format=mpd" in query -> StreamKind.DASH
            else -> null
        }
    }

    /** The guide's ids of a list's channels to their keys (tvg-id, else tvg-name): what its XMLTV is read for. */
    fun guideIds(channels: List<Channel>): Map<String, String> =
        channels.mapNotNull { channel -> channel.guideId?.let { it to channel.key } }.toMap()

    /**
     * Directo's group for a list's group ("Deportes", "UK | News", "Infantiles"), by the words of its name in Spanish and
     * English; Tus listas for one that names none, or no group.
     */
    fun groupOf(title: String?): Group {
        val folded = title?.let { Genres.fold(it) }?.trim().orEmpty()
        if (folded.isEmpty()) return Group.LISTS
        return WORDS.firstOrNull { (word, _) -> word in folded }?.second ?: Group.LISTS
    }

    /** The words of a list's groups, in the order they are tried (an anime series is Anime's, a kids' film Infantil's). */
    private val WORDS: List<Pair<String, Group>> = listOf(
        "anime" to Group.ANIME,
        "infantil" to Group.KIDS, "kids" to Group.KIDS, "ninos" to Group.KIDS, "children" to Group.KIDS, "family" to Group.KIDS,
        "familia" to Group.KIDS, "dibujos" to Group.KIDS, "cartoon" to Group.KIDS,
        "noticia" to Group.NEWS, "news" to Group.NEWS, "informativ" to Group.NEWS,
        "deport" to Group.SPORT, "sport" to Group.SPORT,
        "musica" to Group.MUSIC, "music" to Group.MUSIC,
        "cine" to Group.FILM, "pelicula" to Group.FILM, "movie" to Group.FILM, "film" to Group.FILM,
        "document" to Group.NATURE, "naturaleza" to Group.NATURE, "nature" to Group.NATURE, "viaje" to Group.NATURE,
        "travel" to Group.NATURE,
        "serie" to Group.SERIES,
        "auton" to Group.REGIONAL, "regional" to Group.REGIONAL, "local" to Group.REGIONAL,
        "general" to Group.GENERAL, "nacional" to Group.GENERAL,
        "entreten" to Group.ENTERTAINMENT, "entertainment" to Group.ENTERTAINMENT, "lifestyle" to Group.ENTERTAINMENT,
        "estilo de vida" to Group.ENTERTAINMENT, "cocina" to Group.ENTERTAINMENT, "cooking" to Group.ENTERTAINMENT,
        "comedy" to Group.ENTERTAINMENT, "comedia" to Group.ENTERTAINMENT,
    )

    private fun digest(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8)).take(6).joinToString("") { "%02x".format(it) }
}

/**
 * The name a list's plain-http address at home is asked by ("192-168-1-20.iptv.invalid" for 192.168.1.20: a list, its
 * guide, a logo or a stream a box at home serves), as the soundbar's are made (sonos/SpeakerName), when Android's network
 * security config let plain http reach the names it listed alone (res/xml/network_security_config.xml; since 29 December
 * 2026 it lets it through everywhere, for the household's lists: [ListHttp]). RFC 6761 keeps them from resolving
 * anywhere: [Lookup], on the app's clients, turns one back into its private address. A logo or a programme's picture by
 * plain http still reaches the home network alone, by the app's own client (jellyfin/Guard.kt's HomeNetworkOnly). Pure
 * but [Lookup].
 */
object IptvName {
    const val DOMAIN = "iptv.invalid"

    /** [address] as Nocte asks it: plain http to a private IPv4 address by its name, any other as it is. */
    fun asked(address: String): String {
        val url = address.trim().toHttpUrlOrNull() ?: return address
        if (url.isHttps || Lan.privateBytes(url.host) == null) return address
        return url.newBuilder().host(url.host.replace('.', '-') + "." + DOMAIN).build().toString()
    }

    /** The private address a list's [host] name stands for; null for any other host. */
    fun address(host: String): String? {
        val lower = host.lowercase()
        if (!lower.endsWith(".$DOMAIN")) return null
        val label = lower.removeSuffix(".$DOMAIN")
        if ('.' in label) return null
        return label.replace('-', '.').takeIf { Lan.privateBytes(it) != null }
    }

    /** These names turned back into their addresses, with no lookup; every other by the system's. */
    object Lookup : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (!hostname.lowercase().endsWith(".$DOMAIN")) return Dns.SYSTEM.lookup(hostname)
            val bytes = address(hostname)?.let(Lan::privateBytes) ?: throw UnknownHostException("only a list's name at home")
            return listOf(InetAddress.getByAddress(hostname, bytes))
        }
    }
}

/**
 * The household's IPTV lists' way out (the household, 29 December 2026: «permite http»): a list, its guide and its
 * channels' streams go by their own client (NocteApp.lists: http or https, anywhere, as nobody), every other request by
 * the app's own, which keeps plain http to the home network (jellyfin/Guard.kt's HomeNetworkOnly). The player marks a
 * list channel's requests ([MARK], player/Playback.kt) and [calls] sends those by the lists' client, the mark taken off.
 */
object ListHttp {
    const val MARK = "X-Nocte-List"

    /** [lists] for a request with the [MARK], which it loses; [http] for any other. */
    fun calls(lists: Call.Factory, http: Call.Factory): Call.Factory = object : Call.Factory {
        override fun newCall(request: Request): Call =
            if (request.header(MARK) == null) http.newCall(request) else lists.newCall(request.newBuilder().removeHeader(MARK).build())
    }
}
