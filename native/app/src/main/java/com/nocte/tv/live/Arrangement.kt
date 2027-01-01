package com.nocte.tv.live

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/*
 * Editar canales (the household, 29 December 2026, after TiviMate): the channels in the household's own order, each
 * numbered as it comes, from 1; the ones they hid left out of every list; and groups of their own. Kept on the device
 * alone (channels.json, which the move carries: dev/Move.kt), never anywhere else.
 */

/** A group of the household's own: its name, and the channels they put in it (by key). */
data class OwnGroup(val id: String, val name: String, val keys: List<String>) {
    operator fun contains(key: String) = key in keys
}

/**
 * How the household arranged their channels: every channel's key in their [order], first to last (empty until they
 * first move one: until then, the order the channels are offered in, [ChannelOrder.default]); the ones they [hidden];
 * their own [groups], in the order they made them. A channel gone from the lineup keeps its place and its marks, for
 * the day it comes back.
 */
data class ChannelArrangement(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val groups: List<OwnGroup> = emptyList(),
) {
    /** [key] hidden, or shown again. */
    fun hiddenToggled(key: String): ChannelArrangement = copy(hidden = if (key in hidden) hidden - key else hidden + key)

    /** A new group named [name] (its spaces trimmed), last: the arrangement with it, and the group. */
    fun withGroup(name: String): Pair<ChannelArrangement, OwnGroup> {
        val next = (groups.mapNotNull { it.id.removePrefix(GROUP).toIntOrNull() }.maxOrNull() ?: 0) + 1
        val group = OwnGroup(GROUP + next, name.trim(), emptyList())
        return copy(groups = groups + group) to group
    }

    fun renamed(id: String, name: String): ChannelArrangement =
        copy(groups = groups.map { if (it.id == id) it.copy(name = name.trim()) else it })

    fun withoutGroup(id: String): ChannelArrangement = copy(groups = groups.filter { it.id != id })

    /** [key] put in group [id], or taken out of it. */
    fun memberToggled(id: String, key: String): ChannelArrangement = copy(groups = groups.map { group ->
        if (group.id != id) group else group.copy(keys = if (key in group) group.keys - key else group.keys + key)
    })

    fun encode(): String = JSONObject()
        .put("version", VERSION)
        .put("order", JSONArray(order))
        .put("hidden", JSONArray(hidden.toList()))
        .put("groups", JSONArray(groups.map { group ->
            JSONObject().put("id", group.id).put("name", group.name).put("keys", JSONArray(group.keys))
        }))
        .toString()

    companion object {
        val NONE = ChannelArrangement()
        private const val VERSION = 1
        private const val GROUP = "g"

        /** As [encode] wrote it; nothing for anything else, and of a part that does not read, that part alone. */
        fun decode(text: String?): ChannelArrangement {
            if (text.isNullOrBlank()) return NONE
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return NONE
            fun keys(array: JSONArray?): List<String> = array?.let { a ->
                (0 until a.length()).mapNotNull { a.optString(it).takeIf { key -> key.contains(':') } }.distinct()
            }.orEmpty()
            val groups = json.optJSONArray("groups")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { group ->
                    val id = group.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = group.optString("name").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    OwnGroup(id, name, keys(group.optJSONArray("keys")))
                }.distinctBy { it.id }
            }.orEmpty()
            return ChannelArrangement(keys(json.optJSONArray("order")), keys(json.optJSONArray("hidden")).toSet(), groups)
        }
    }
}

/**
 * The household's dial: the channels every list shows (Directo, the guide, the list over the video), in the household's
 * order with the hidden ones left out, each numbered by its place, from 1. The remote's digits and the phone's pad
 * put a channel on by its number ([at]).
 */
class Dial(val channels: List<Channel>) {
    private val numbers = HashMap<String, Int>(channels.size * 2).apply {
        channels.forEachIndexed { index, channel -> put(channel.key, index + 1) }
    }

    /** [key]'s number; none for a channel hidden or not offered. */
    fun number(key: String): Int? = numbers[key]

    /** The channel numbered [number]. */
    fun at(number: Int): Channel? = channels.getOrNull(number - 1)

    val size: Int get() = channels.size

    companion object {
        val NONE = Dial(emptyList())
    }
}

/** The order the channels are numbered in: the default one, and the household's over it. Pure, tested. */
object ChannelOrder {
    /**
     * The order before the household moves any channel: first the dial the household knows, the broadcasters' and their
     * apps' channels in [LiveCatalog.ORDER] (La 1 the 1, La 2 the 2, Antena 3 the 3...); then the household's own IPTV
     * lists, each list's channels together, the lists in their order, a list's by the numbers it gives them ([hint]: an
     * M3U list's tvg-chno), its unnumbered ones after (the household, 29 December 2026: the TDT keeps its numbers, a list
     * goes after it); Nocte's own channels, made of the library; then Rakuten's, Samsung's and Pluto's, each source's
     * together in Directo's order ([offered]'s), so a source changing its lineup moves no number before it.
     */
    fun default(offered: List<Channel>, hint: (Channel) -> Int? = { null }): List<Channel> {
        val dial = LiveCatalog.ORDER.withIndex().associate { it.value to it.index }
        // Where each list's first channel stands in [offered]: a list's channels stay together, the lists in their order
        val lists = HashMap<String, Int>()
        offered.forEachIndexed { index, channel -> Iptv.listOf(channel.key)?.let { lists.putIfAbsent(it, index) } }
        return offered.withIndex().sortedWith(compareBy(
            { blockOf(it.value) },
            { Iptv.listOf(it.value.key)?.let(lists::get) ?: 0 },
            { hint(it.value) ?: Int.MAX_VALUE },
            { dial[it.value.key] ?: Int.MAX_VALUE },
            { it.index },
        )).map { it.value }
    }

    /** Where each source's channels are numbered (any source not named here comes last): the household's lists after the dial. */
    private val BLOCKS = mapOf(Origin.BROADCASTER to 0, Origin.APP to 0, Origin.YOUTUBE to 0, Origin.IPTV to 1,
        Origin.LIBRARY to 2, Origin.RAKUTEN to 3, Origin.SAMSUNG to 4, Origin.PLUTO to 5)
    /** The same by a key's source, for a key no longer offered ("pluto:...", Nocte's own "nocte:...", a list's "iptv:..."). */
    private val PREFIXES = mapOf("tdt" to 0, "app" to 0, "yt" to 0, "iptv" to 1, "nocte" to 2, "rakuten" to 3, "samsung" to 4,
        "pluto" to 5)

    /** [channel]'s block: its source's ([BLOCKS]). */
    fun blockOf(channel: Channel): Int = BLOCKS[channel.origin] ?: BLOCKS.size

    /** A key's block when its channel is not to hand, by its source's prefix. */
    fun blockOf(key: String): Int = PREFIXES[key.substringBefore(':')] ?: BLOCKS.size

    /**
     * Every key in the household's order: [saved] as it is, the ones no longer offered kept in their places, and each
     * channel new to it (not in [saved], from [defaults]) after the last of its own source's in [saved] ([blockOf]: a
     * new Samsung channel after Samsung's, wherever the household put one of Pluto's), a source new to it after the
     * sources before it, in the default order. With nothing saved, the default order.
     */
    fun keys(saved: List<String>, defaults: List<String>, blockOf: (String) -> Int = ::blockOf): List<String> {
        if (saved.isEmpty()) return defaults
        val known = saved.toHashSet()
        // Where each source last comes in the household's order
        val last = HashMap<Int, Int>()
        saved.forEachIndexed { index, key -> last[blockOf(key)] = index }
        // The new keys after the place they go after (-1: before everything)
        val after = HashMap<Int, MutableList<String>>()
        for (key in defaults) {
            if (key in known) continue
            val block = blockOf(key)
            val at = last[block] ?: last.filterKeys { it < block }.values.maxOrNull() ?: -1
            after.getOrPut(at) { ArrayList() } += key
        }
        val all = ArrayList<String>(saved.size + defaults.size)
        after[-1]?.let { all += it }
        saved.forEachIndexed { index, key ->
            all += key
            after[index]?.let { all += it }
        }
        return all
    }

    /** Every channel [offered] in the household's order, the hidden ones too (Editar canales lists them all). */
    fun all(offered: List<Channel>, arrangement: ChannelArrangement, hint: (Channel) -> Int? = { null }): List<Channel> {
        val defaults = default(offered, hint)
        if (arrangement.order.isEmpty()) return defaults
        val byKey = offered.associateBy { it.key }
        return keys(arrangement.order, defaults.map { it.key }, blocks(offered)).mapNotNull { byKey[it] }
    }

    /** Each offered channel's block by its key, a key no longer offered by its prefix. */
    fun blocks(offered: List<Channel>): (String) -> Int {
        val known = offered.associate { it.key to blockOf(it) }
        return { key -> known[key] ?: blockOf(key) }
    }

    /** The household's dial of [offered]: [all] without the hidden ones, numbered. */
    fun dial(offered: List<Channel>, arrangement: ChannelArrangement, hint: (Channel) -> Int? = { null }): Dial =
        Dial(all(offered, arrangement, hint).filter { it.key !in arrangement.hidden })

    /**
     * [full] (every key, [keys]) with the channels offered in [arranged]'s order instead, the keys no longer offered
     * staying where they were: what a move in Editar canales saves.
     */
    fun reordered(full: List<String>, arranged: List<String>): List<String> {
        val moving = arranged.toHashSet()
        val there = full.toHashSet()
        val next = arranged.filter { it in there }.iterator()
        return full.map { if (it in moving && next.hasNext()) next.next() else it } + arranged.filter { it !in there }
    }

    /** [list] with its item at [from] moved [by] places (one up is -1), kept inside it. */
    fun <T> stepped(list: List<T>, from: Int, by: Int): List<T> {
        if (from !in list.indices) return list
        val to = (from + by).coerceIn(0, list.lastIndex)
        if (to == from) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }
}

/**
 * A row of Directo's and a choice of the player's list: Favoritos, one of the household's own groups ([own]), or one
 * of the catalog's ([group]); its [channels] in the household's order.
 */
data class ChannelSet(val id: String, val group: Group?, val own: OwnGroup?, val channels: List<Channel>) {
    companion object {
        const val FAVOURITES = "favourites"

        /**
         * Directo's rows, the player's list's choices: Favoritos first while any is marked (Los que marcaste, primero),
         * then the household's own groups that hold any channel shown, then each of the catalog's that has channels.
         */
        fun of(dial: Dial, favourites: Favourites, arrangement: ChannelArrangement): List<ChannelSet> {
            val channels = dial.channels
            val marked = favourites.of(channels)
            val own = arrangement.groups.mapNotNull { group ->
                channels.filter { it.key in group }.takeIf { it.isNotEmpty() }?.let { ChannelSet("own:${group.id}", null, group, it) }
            }
            val groups = channels.groupBy { it.group }
            return listOfNotNull(if (marked.isEmpty()) null else ChannelSet(FAVOURITES, Group.FAVOURITES, null, marked)) + own +
                Group.entries.filter { it != Group.FAVOURITES }.mapNotNull { group ->
                    groups[group]?.let { ChannelSet("group:${group.name}", group, null, it) }
                }
        }
    }
}

/**
 * The household's arrangement kept on the device: Directo, the guide, the list over the video and Editar canales read
 * and change the same one, and every screen follows a change at once.
 */
object LiveArrangement {
    private const val FILE = "channels.json"

    private var loaded = false
    var current by mutableStateOf(ChannelArrangement.NONE)
        private set

    /**
     * The number a channel's own list gives it, its place among its list's channels in the default order, after the dial
     * ([ChannelOrder.default]): an M3U list's tvg-chno, which the list's reader keeps on its channel ([Channel.listNumber],
     * live/Iptv.kt).
     */
    @Volatile
    var hint: (Channel) -> Int? = { it.listNumber }

    fun load(context: Context): ChannelArrangement {
        if (!loaded) {
            current = ChannelArrangement.decode(runCatching { File(context.filesDir, FILE).readText() }.getOrNull())
            loaded = true
        }
        return current
    }

    fun save(context: Context, next: ChannelArrangement) {
        current = next
        loaded = true
        val file = File(context.filesDir, FILE)
        val fresh = File(context.filesDir, "$FILE.new")
        runCatching {
            fresh.writeText(next.encode())
            if (!fresh.renameTo(file)) {
                file.delete()
                fresh.renameTo(file)
            }
        }
    }

    /** The household's dial of [offered], as every list shows it. */
    fun dial(offered: List<Channel>, arrangement: ChannelArrangement = current): Dial = ChannelOrder.dial(offered, arrangement, hint)

    /** Every channel [offered] in the household's order, the hidden ones too. */
    fun all(offered: List<Channel>, arrangement: ChannelArrangement = current): List<Channel> =
        ChannelOrder.all(offered, arrangement, hint)

    /** Every key in the household's order, those no longer offered too: what a move starts from. */
    fun keys(offered: List<Channel>, arrangement: ChannelArrangement = current): List<String> =
        ChannelOrder.keys(arrangement.order, ChannelOrder.default(offered, hint).map { it.key }, ChannelOrder.blocks(offered))

    /** The shots' household: an arrangement set by hand, never saved. */
    fun standIn(arrangement: ChannelArrangement) {
        current = arrangement
        loaded = true
    }
}

/** How many channels the guide shows at once (the household, 29 December 2026: as TiviMate's), kept with the favourites. */
object GuideSize {
    private const val FILE = "live"
    private const val KEY = "guide_rows"

    /** Five, as the guide always had; eight; or twelve. */
    val SIZES = listOf(5, 8, 12)
    const val DEFAULT = 5

    private var loaded = false
    var current by mutableStateOf(DEFAULT)
        private set

    fun load(context: Context): Int {
        if (!loaded) {
            current = of(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY, DEFAULT))
            loaded = true
        }
        return current
    }

    fun save(context: Context, rows: Int) {
        current = of(rows)
        loaded = true
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(KEY, current).apply()
    }

    /** The size after [rows], round from twelve to five: the guide's own pill. */
    fun next(rows: Int): Int = SIZES[(SIZES.indexOf(of(rows)) + 1) % SIZES.size]

    /** [rows] if it is one of [SIZES], else the default. */
    fun of(rows: Int): Int = if (rows in SIZES) rows else DEFAULT

    /** The shots' guide: a size set by hand, never saved. */
    fun standIn(rows: Int) {
        current = of(rows)
        loaded = true
    }
}
