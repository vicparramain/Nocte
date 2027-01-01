package com.nocte.tv.dev

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.core.app.AlarmManagerCompat
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.apps.AdbTls
import com.nocte.tv.live.IptvLists
import com.nocte.tv.live.LibraryKind
import com.nocte.tv.live.ReminderReceiver
import com.nocte.tv.music.MusicAccount
import com.nocte.tv.music.MusicStore
import com.nocte.tv.services.Elsewhere
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The household's move (native/docs/roadmap.md, step 2; spike.md: Nocte: the household's move): everything the household
 * set that Jellyfin doesn't keep, carried from the app their TV ran before Nocte ([BEFORE]) into NocteOS as one versioned
 * JSON, in memory all the way: the computer reads the old app's export (`adb exec-out content read --uri
 * content://<its id>.dev/export`) and writes it whole into this Nocte's import (`adb shell content write --uri
 * content://com.nocte.os.dev/import`, from stdin: [DevProvider]), native/tools/tvspike.py's `move settings`. This Nocte
 * exports its own the same way (`.../export`), so a later move from one Nocte to another works too. The JSON carries
 * secrets (the Trakt and YouTube Music sign-ins, the phones' pairings, the adb key), so it never reaches a log, a file on
 * disk or a console: the log counts its parts by kind.
 *
 * Version 1: {"move": 1, "app", "edition", "count": the number of parts, "parts": [...]}, each part one store and its
 * kind, the word the counts go by:
 * - {"kind", "prefs": a SharedPreferences' name, "values": {key: {"s"|"b"|"i"|"l"|"f": value} or {"set": [strings]}}};
 * - {"kind", "file": a path under the app's files, "text"}: every file carried is text (UTF-8);
 * - {"kind", "private": a path under the app's files kept out of backups (noBackupFilesDir), "text"};
 * - {"kind", "music": {"cookie", "visitorData", "dataSyncId", "name"}}: YouTube Music's session, open (sealed again here,
 *   with this Nocte's own key from Android's keystore, which never hands one out).
 *
 * The import ([plan], [apply]): taken whole or not at all, as the config is. A write cut short, or anything that is not
 * such an export, changes nothing; each store is written whole, and should one fail, those written before it are put back
 * as they were. Only the stores of [PARTS] are written, and only those this edition has (the shared Nocte has no Cast's
 * keeper, no Sonos and no hold on the TV's sleep): anything else is left and counted. From the old app it maps what
 * Nocte renamed (spike.md, Nocte: the rebirth's phase A): Mi lista's place for the library's titles, the library
 * channels' ids, the adb key's name. The phones paired keep the old app's cookie: the phone's page takes it
 * ([PHONE_COOKIE_BEFORE]). Taken, NocteOS starts again, so that every screen reads the stores anew.
 *
 * What stays behind, by design: the caches and what the daily pass makes again; the config, which the computer sends from
 * .env; the wizard's own state, Ajustes' last section and the dry run; and Juegos' saves, which NocteOS copies once by
 * itself (games/Saves.kt). The remote's keys keep nothing in the app: the move turns NocteOS's KeyService on in the old
 * app's place.
 *
 * The move's code alone names the old app ([OLD]: native/tools/nocte_check.py's exemption for that line alone).
 */
internal object Move {
    const val VERSION = 1

    const val LOOK = "look"
    const val INICIO = "inicio"
    /** The sources chosen (Jellyfin, Directo, Música, Juegos, the services) and the rail's places as ordered: Sources.kt. */
    const val SOURCES = "sources"
    const val APPS = "apps"
    const val SERVICES = "services"
    const val SIGNINS = "signins"
    const val LISTS = "lists"
    const val MUSIC = "music"
    const val PLAYER = "player"
    const val CHANNELS = "channels"
    const val IPTV = "iptv"
    const val REST = "reposo"
    const val WEATHER = "weather"
    const val PHONE = "phone"
    const val SONOS = "sonos"
    const val CAST = "cast"
    const val HISTORY = "history"

    /** The household's app before Nocte: the name its ids and the values it stored were made of. */
    const val OLD = "vesper"

    /**
     * The old app's ids, the apps of this code before Nocte (its OS, App and Plus): NocteOS leaves them out of its apps and
     * of Seguir viendo while both are on the TV (apps/AppCatalog.kt, ui/TvRows.kt), and maps what an export of theirs kept
     * under its old names.
     */
    val BEFORE: Set<String> = setOf("com.$OLD.tv", "com.$OLD.tv.app", "com.$OLD.tv.plus")

    /** The apps whose export this Nocte takes: the old app's, and either Nocte's. */
    val FROM: Set<String> = BEFORE + setOf("com.nocte.os", "com.nocte.tv")

    /**
     * The phone page's cookie in the old app (phone/PhoneServer.kt): a phone it paired still sends it, and the page takes
     * it as its own, handing the phone the new one.
     */
    const val PHONE_COOKIE_BEFORE = OLD

    /** The old app's name for Mi lista's place of the library's titles ([Elsewhere.LIBRARY] now). */
    private const val LIBRARY_BEFORE = OLD

    /** The name the old app gave its adb key, at the public half's end ([AdbTls.NAME] now). */
    private const val ADB_NAME_BEFORE = OLD + "@tv"

    /** The library channels' ids in the old app ("<old>:cine"), each to its own now ("nocte:cine"). */
    private val CHANNELS_BEFORE: Map<String, String> =
        LibraryKind.entries.associate { OLD + ":" + it.key.substringAfter(':') to it.key }

    /** One of the old app's channel ids between a JSON string's quotes, as the channels' stores write it. */
    private val QUOTED_CHANNEL = Regex("\"($OLD:[a-z]+)\"")

    /** Where a store lives. */
    sealed interface Store

    /** SharedPreferences [name]: whole, or its [keys] alone. */
    data class Prefs(val name: String, val keys: Set<String>? = null) : Store

    /** A file under the app's files. */
    data class AppFile(val path: String) : Store

    /** Every file under [path] in the app's files, at any depth, but those named in [leave]. */
    data class Folder(val path: String, val leave: Set<String> = emptySet()) : Store

    /** A file under the app's files kept out of backups (noBackupFilesDir). */
    data class Private(val path: String) : Store

    /** YouTube Music's session ([MusicStore]). */
    data object Music : Store

    /** One store the move carries: the kind its count goes under, where it is, and whether this edition has it. */
    data class Part(val kind: String, val store: Store, val inEdition: Boolean = true)

    /** Every store the move carries, under the same names in the old app and here (spike.md: the household's move). */
    val PARTS: List<Part> = listOf(
        // The look: the theme and El color sigue a la imagen (look), Menos animaciones (motion), the evening's warmth
        // (evening), Buenos días (morning), Ambiente (atmosphere)
        Part(LOOK, Prefs("look")), Part(LOOK, Prefs("motion")), Part(LOOK, Prefs("evening")), Part(LOOK, Prefs("morning")), Part(LOOK, Prefs("atmosphere")),
        // Inicio: its rows' order and switches and the carousel (inicio), Seguir viendo's services (tv-rows), the grids'
        // orders (shelves), the libraries switched off or taken out of a place (libraries)
        Part(INICIO, Prefs("inicio")), Part(INICIO, Prefs("tv-rows")), Part(INICIO, Prefs("shelves")),
        Part(INICIO, Prefs("libraries")), Part(INICIO, Prefs("widgets")),
        // What Nocte draws from (Ajustes › Fuentes), and the rail's places as Ajustes › Inicio hid and ordered them
        Part(SOURCES, Prefs(com.nocte.tv.Sources.FILE)),
        // The apps: Inicio's row and the dock in the household's order (app-row.json), Todas las apps' sections and hidden
        // apps (all-apps), when each was last opened (apps-opened)
        Part(APPS, AppFile("app-row.json")), Part(APPS, Prefs("all-apps")), Part(APPS, Prefs("apps-opened")),
        // Mis servicios and Mostrar alquiler y compra
        Part(SERVICES, Prefs("services")),
        // The sign-ins: Trakt's account with its sync's record and switch, its outbox and its lists as last read (the
        // calendar is read again), and YouTube Music's session
        Part(SIGNINS, Folder("trakt", leave = setOf("calendar.json"))), Part(SIGNINS, Music),
        // The household's lists: the services' titles in Mi lista and where each is, when each favourite was saved, No me
        // interesa and Ya la he visto, the ratings' record, what left Seguir viendo, the marathon's plan, and Kodyfin's
        // records as they came (still read: the ratings and No me interesa under the app's own, the apps row's first order)
        Part(LISTS, AppFile("mylist-elsewhere.json")), Part(LISTS, AppFile("mylist-where.json")),
        Part(LISTS, AppFile("mylist-dates.json")), Part(LISTS, AppFile("dismissed.json")), Part(LISTS, AppFile("ratings.json")),
        Part(LISTS, AppFile("continue-hidden.json")), Part(LISTS, AppFile("marathon.json")), Part(LISTS, Folder("kodyfin")),
        // Música: what it saved, the podcasts followed and where their episodes were left, what played lately
        Part(MUSIC, AppFile("mylist-music.json")), Part(MUSIC, AppFile("podcasts.json")), Part(MUSIC, AppFile("music-recent.json")),
        // The player: its settings (playback) and skips, each series' and each channel's audio and subtitles
        Part(PLAYER, Prefs("playback")), Part(PLAYER, Prefs("skips")), Part(PLAYER, AppFile("series_tracks.json")),
        Part(PLAYER, AppFile("channel_tracks.json")),
        // The channels: the favourites and those watched lately (live), the reminders, and whether Android asked for
        // their notifications (reminders)
        Part(CHANNELS, Prefs("live")), Part(CHANNELS, AppFile("reminders.json")), Part(CHANNELS, Prefs("reminders")),
        // Editar canales: the household's order (the numbers), hidden channels and their own groups (live/Arrangement.kt)
        Part(CHANNELS, AppFile("channels.json")),
        // The household's IPTV lists (live/IptvLists.kt): their names and addresses, kept out of backups as the adb key is,
        // an address may carry their own name and password for a list; what the keeper read of them is read again
        Part(IPTV, Private(IptvLists.FILE)),
        // Reposo's own choices: the screensaver's scene and its effects; and, while music holds the TV awake, the
        // household's own sleep to put back (NocteOS's alone: Edition.TV_SETTINGS)
        Part(REST, Prefs("dream_scene")), Part(REST, Prefs("music-awake"), Edition.TV_SETTINGS),
        // The weather: the city typed in Ajustes alone (the network's place and the last sky are asked again)
        Part(WEATHER, Prefs("weather", keys = setOf("city"))),
        // Nocte en el móvil: on or off, and the phones paired (their tokens' hashes)
        Part(PHONE, Prefs("phone")),
        // The Sonos (sonos/): the soundbar's record (NocteOS's alone: Edition.SOUNDBAR)
        Part(SONOS, AppFile("soundbar.json"), Edition.SOUNDBAR),
        // Cast's keeper: its record, its way in, and the adb key the TV trusts: carried, the TV asks nothing (NocteOS's
        // alone: Edition.HOME)
        Part(CAST, Private("cast-keeper.json"), Edition.HOME), Part(CAST, Private("adb-route"), Edition.HOME),
        Part(CAST, Private("adb/adbkey"), Edition.HOME), Part(CAST, Private("adb/adbkey.pub"), Edition.HOME),
        // Tu resumen's plays, from the day the household's app took over (Kodyfin's December among them)
        Part(HISTORY, AppFile("playlog.jsonl")),
    )

    /** How the stores are read: the app's own ([OnDevice]), or invented ones in the tests. */
    interface Reader {
        /** SharedPreferences [name]'s entries; none for a name never written. */
        fun prefs(name: String): Map<String, *>

        /** The file at [path] under the app's files; null when there is none. */
        fun file(path: String): ByteArray?

        /** The files under [folder] in the app's files, at any depth, by their paths from the app's files. */
        fun files(folder: String): List<String>

        /** The file at [path] under the files kept out of backups; null when there is none. */
        fun private(path: String): ByteArray?

        /** YouTube Music's session; null while nobody is signed in. */
        fun music(): MusicAccount?
    }

    /** How the stores are written, each whole or not at all: the app's own ([OnDevice]), or invented ones in the tests. */
    interface Writer : Reader {
        /** [values] into SharedPreferences [name]: in place of all it held ([whole]), or beside it. */
        fun putPrefs(name: String, values: Map<String, *>, whole: Boolean)

        /** [bytes] as the file at [path] under the app's files; null deletes it. */
        fun putFile(path: String, bytes: ByteArray?)

        /** [bytes] as the file at [path] under the files kept out of backups; null deletes it. */
        fun putPrivate(path: String, bytes: ByteArray?)

        /** YouTube Music's session; null signs out. */
        fun putMusic(account: MusicAccount?)
    }

    // ----- the export ------------------------------------------------------------------------------------------------

    /** The export: its bytes, for the pipe alone, and its parts by kind, for the log. */
    class Exported(val bytes: ByteArray, val kinds: Map<String, Int>) {
        val parts: Int get() = kinds.values.sum()

        /** "31 parts: look 4, inicio 3, ...": counts alone. */
        override fun toString(): String = "$parts parts: " + kinds.entries.joinToString { "${it.key} ${it.value}" }
    }

    /** The household's stores as the export's JSON, the empty ones left out, in [PARTS]' order. Pure but for [reader]. */
    fun export(reader: Reader, app: String, edition: String, parts: List<Part> = PARTS): Exported {
        val list = JSONArray()
        val kinds = LinkedHashMap<String, Int>()
        fun add(kind: String, part: JSONObject) {
            list.put(part.put("kind", kind))
            kinds[kind] = (kinds[kind] ?: 0) + 1
        }
        for (part in parts) {
            if (!part.inEdition) continue
            when (val store = part.store) {
                is Prefs -> {
                    val values = JSONObject()
                    for ((key, value) in reader.prefs(store.name)) {
                        if (store.keys != null && key !in store.keys) continue
                        typed(value)?.let { values.put(key, it) }
                    }
                    if (values.length() > 0) add(part.kind, JSONObject().put("prefs", store.name).put("values", values))
                }
                is AppFile -> reader.file(store.path)?.let(::text)?.let {
                    add(part.kind, JSONObject().put("file", store.path).put("text", it))
                }
                is Folder -> for (path in reader.files(store.path)) {
                    if (!owns(store, path)) continue
                    reader.file(path)?.let(::text)?.let { add(part.kind, JSONObject().put("file", path).put("text", it)) }
                }
                is Private -> reader.private(store.path)?.let(::text)?.let {
                    add(part.kind, JSONObject().put("private", store.path).put("text", it))
                }
                Music -> reader.music()?.let { account ->
                    add(part.kind, JSONObject().put("music", JSONObject().put("cookie", account.cookie)
                        .put("visitorData", account.visitorData ?: "").put("dataSyncId", account.dataSyncId ?: "")
                        .put("name", account.name ?: "")))
                }
            }
        }
        val whole = JSONObject().put("move", VERSION).put("app", app).put("edition", edition).put("count", list.length())
            .put("parts", list)
        return Exported(whole.toString().toByteArray(Charsets.UTF_8), kinds)
    }

    /** A file on its way into a store ("x.json.new", Trakt's "x.json.1a2b3c4d.tmp"): never carried. */
    fun passing(name: String): Boolean = name.endsWith(".new") || name.endsWith(".tmp") || name.endsWith(".part")

    /** Whether [path] is one of [folder]'s files the move carries. */
    private fun owns(folder: Folder, path: String): Boolean {
        if (!path.startsWith(folder.path + "/")) return false
        val name = path.substringAfterLast('/')
        return name !in folder.leave && !passing(name)
    }

    /** A SharedPreferences value with its type, as the import puts it back; null for a value it cannot hold. */
    fun typed(value: Any?): JSONObject? = when (value) {
        is String -> JSONObject().put("s", value)
        is Boolean -> JSONObject().put("b", value)
        is Int -> JSONObject().put("i", value)
        is Long -> JSONObject().put("l", value)
        is Float -> if (value.isFinite()) JSONObject().put("f", value.toDouble()) else null
        is Set<*> -> JSONObject().put("set", JSONArray(value.filterIsInstance<String>().sorted()))
        else -> null
    }

    /** [bytes] as text, or null when they are not UTF-8. */
    fun text(bytes: ByteArray): String? = try {
        Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    // ----- the import ------------------------------------------------------------------------------------------------

    /** An import refused whole: nothing changed. [why] is for the log, words alone (never a value). */
    class Refused(val why: String) : Exception(why)

    /** One store's write, under its part's kind. */
    sealed interface Write {
        val kind: String
    }

    data class PutPrefs(override val kind: String, val name: String, val values: Map<String, Any>, val whole: Boolean) : Write
    data class PutFile(override val kind: String, val path: String, val text: String) : Write
    data class PutPrivate(override val kind: String, val path: String, val text: String) : Write
    data class PutMusic(override val kind: String, val account: MusicAccount) : Write

    /** What an export brings here: its writes in its order, and how many of its parts this Nocte leaves. */
    class Plan(val from: String, val writes: List<Write>, val left: Int) {
        /** The writes by kind, in [PARTS]' order of kinds. */
        val kinds: Map<String, Int>
            get() {
                val order = PARTS.map { it.kind }.distinct()
                return writes.groupingBy { it.kind }.eachCount().toList()
                    .sortedBy { (kind, _) -> order.indexOf(kind).let { if (it < 0) order.size else it } }.toMap()
            }
    }

    /**
     * The export [text] read and checked whole, mapped from the old app's names where it is its: every write it brings, or
     * [Refused] when it is not a move's export, was cut short, or holds a part of no form it knows. A part this Nocte
     * keeps no such store for, or whose store this edition lacks, is left, never an error. Pure.
     */
    fun plan(text: String, parts: List<Part> = PARTS): Plan {
        val json = try {
            JSONObject(text)
        } catch (_: JSONException) {
            throw Refused("not JSON, or cut short")
        }
        val version = json.optInt("move", 0)
        if (version < 1) throw Refused("not a move's export")
        if (version > VERSION) throw Refused("a newer export (version $version)")
        val from = json.optString("app")
        if (from !in FROM) throw Refused("not from an app of this code")
        val list = json.optJSONArray("parts") ?: throw Refused("no parts")
        if (json.optInt("count", -1) != list.length()) throw Refused("cut short (${list.length()} parts of ${json.optInt("count", -1)})")
        val mapping = from in BEFORE
        val writes = ArrayList<Write>()
        var left = 0
        for (index in 0 until list.length()) {
            val item = list.optJSONObject(index) ?: throw Refused("a part that is no object")
            val write = write(item, parts, mapping)
            if (write == null) left++ else writes += write
        }
        return Plan(from, writes, left)
    }

    /** One part's write; null when this Nocte leaves it. */
    private fun write(item: JSONObject, parts: List<Part>, mapping: Boolean): Write? = when {
        item.has("prefs") -> {
            val name = item.optString("prefs")
            val values = item.optJSONObject("values") ?: throw Refused("a store's values missing")
            parts.firstOrNull { (it.store as? Prefs)?.name == name }?.takeIf { it.inEdition }?.let { part ->
                val store = part.store as Prefs
                val taken = LinkedHashMap<String, Any>()
                for (key in values.keys()) {
                    val value = untyped(values.optJSONObject(key)) ?: throw Refused("a value of no type it knows")
                    if (store.keys == null || key in store.keys) taken[key] = if (mapping) mappedValue(value) else value
                }
                PutPrefs(part.kind, name, taken, whole = store.keys == null)
            }
        }
        item.has("file") -> {
            val path = item.optString("file")
            val text = item.opt("text") as? String ?: throw Refused("a file without its text")
            if (!safe(path)) throw Refused("a path outside the app's files")
            parts.firstOrNull { part ->
                when (val store = part.store) {
                    is AppFile -> store.path == path
                    is Folder -> owns(store, path)
                    else -> false
                }
            }?.takeIf { it.inEdition }?.let { part -> PutFile(part.kind, path, if (mapping) mappedFile(path, text) else text) }
        }
        item.has("private") -> {
            val path = item.optString("private")
            val text = item.opt("text") as? String ?: throw Refused("a file without its text")
            if (!safe(path)) throw Refused("a path outside the app's files")
            parts.firstOrNull { (it.store as? Private)?.path == path }?.takeIf { it.inEdition }?.let { part ->
                PutPrivate(part.kind, path, if (mapping) mappedPrivate(path, text) else text)
            }
        }
        item.has("music") -> {
            val music = item.optJSONObject("music") ?: throw Refused("a music session that is no object")
            val cookie = music.optString("cookie").ifEmpty { throw Refused("a music session without its cookie") }
            parts.firstOrNull { it.store == Music }?.takeIf { it.inEdition }?.let { part ->
                PutMusic(part.kind, MusicAccount(cookie, music.optString("visitorData").ifEmpty { null },
                    music.optString("dataSyncId").ifEmpty { null }, music.optString("name").ifEmpty { null }))
            }
        }
        else -> throw Refused("a part of no form it knows")
    }

    /** A path under the app's files, of plain names: never absolute, never up. */
    fun safe(path: String): Boolean = path.isNotEmpty() && path.length <= 200 &&
        path.split('/').all { it.isNotEmpty() && it != "." && it != ".." && it.all { c -> c.isLetterOrDigit() || c in "._-" } }

    /** A SharedPreferences value as [typed] wrote it; null for anything else. */
    fun untyped(value: JSONObject?): Any? {
        if (value == null || value.length() != 1) return null
        return when {
            value.has("s") -> value.opt("s") as? String
            value.has("b") -> value.opt("b") as? Boolean
            value.has("i") -> (value.opt("i") as? Number)?.let { number ->
                number.toLong().takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE && number.toDouble() == it.toDouble() }?.toInt()
            }
            value.has("l") -> (value.opt("l") as? Number)?.let { number -> number.toLong().takeIf { number.toDouble() == it.toDouble() } }
            value.has("f") -> (value.opt("f") as? Number)?.toFloat()?.takeIf { it.isFinite() }
            value.has("set") -> value.optJSONArray("set")?.let { array ->
                val strings = (0 until array.length()).map { array.opt(it) as? String }
                if (strings.any { it == null }) null else strings.filterNotNull().toSet()
            }
            else -> null
        }
    }

    // ----- the old app's names, mapped -------------------------------------------------------------------------------

    /** A SharedPreferences value of the old app's under Nocte's names: a library channel's id, alone or in a JSON's text. */
    private fun mappedValue(value: Any): Any = when (value) {
        is String -> CHANNELS_BEFORE[value] ?: mappedChannels(value)
        is Set<*> -> value.map { if (it is String) mappedValue(it) else it }.toSet()
        else -> value
    }

    /** The library channels' ids in a JSON's text (the favourites, the reminders, each channel's audio and subtitles). */
    private fun mappedChannels(text: String): String = QUOTED_CHANNEL.replace(text) { match ->
        CHANNELS_BEFORE[match.groupValues[1]]?.let { "\"$it\"" } ?: match.value
    }

    /** One of the old app's files under Nocte's names: its channels' ids, and Mi lista's place of the library's titles. */
    private fun mappedFile(path: String, text: String): String {
        val channels = mappedChannels(text)
        if (path != "mylist-where.json") return channels
        val list = try {
            JSONArray(channels)
        } catch (_: JSONException) {
            return channels
        }
        for (index in 0 until list.length()) {
            val entry = list.optJSONObject(index) ?: continue
            if (entry.optString("where") == LIBRARY_BEFORE) entry.put("where", Elsewhere.LIBRARY)
        }
        return list.toString()
    }

    /** The old app's adb key under Nocte's name (the key itself the same: the TV trusts it as it is). */
    private fun mappedPrivate(path: String, text: String): String =
        if (path == "adb/adbkey.pub") text.replace(" $ADB_NAME_BEFORE", " ${AdbTls.NAME}") else text

    /**
     * Every write of [plan], each store whole, in its order. Should one fail, those written before it are put back as they
     * were, and [Refused] says so: the stores stay as they were before the import.
     */
    fun apply(plan: Plan, to: Writer) {
        val undo = ArrayList<() -> Unit>()
        try {
            for (write in plan.writes) when (write) {
                is PutPrefs -> {
                    val before = HashMap(to.prefs(write.name))
                    undo += { to.putPrefs(write.name, before, whole = true) }
                    to.putPrefs(write.name, write.values, write.whole)
                }
                is PutFile -> {
                    val before = to.file(write.path)
                    undo += { to.putFile(write.path, before) }
                    to.putFile(write.path, write.text.toByteArray(Charsets.UTF_8))
                }
                is PutPrivate -> {
                    val before = to.private(write.path)
                    undo += { to.putPrivate(write.path, before) }
                    to.putPrivate(write.path, write.text.toByteArray(Charsets.UTF_8))
                }
                is PutMusic -> {
                    val before = to.music()
                    undo += { to.putMusic(before) }
                    to.putMusic(write.account)
                }
            }
        } catch (failed: Exception) {
            for (step in undo.asReversed()) runCatching { step() }
            throw Refused("a store not written (${failed.javaClass.simpleName}): every one put back")
        }
    }

    /**
     * Every store of [parts] this edition has, as a fresh install has them: the import's undo (tvspike.py's move restore).
     * How many were there.
     */
    fun forget(to: Writer, parts: List<Part> = PARTS): Int {
        var gone = 0
        for (part in parts) {
            if (!part.inEdition) continue
            when (val store = part.store) {
                is Prefs -> {
                    val held = to.prefs(store.name)
                    val only = store.keys
                    if (if (only == null) held.isNotEmpty() else held.keys.any { it in only }) {
                        to.putPrefs(store.name, if (only == null) emptyMap<String, Any>() else held.filterKeys { it !in only },
                            whole = true)
                        gone++
                    }
                }
                is AppFile -> if (to.file(store.path) != null) {
                    to.putFile(store.path, null)
                    gone++
                }
                is Folder -> for (path in to.files(store.path)) {
                    if (!owns(store, path)) continue
                    to.putFile(path, null)
                    gone++
                }
                is Private -> if (to.private(store.path) != null) {
                    to.putPrivate(store.path, null)
                    gone++
                }
                Music -> if (to.music() != null) {
                    to.putMusic(null)
                    gone++
                }
            }
        }
        return gone
    }

    // ----- on the device ---------------------------------------------------------------------------------------------

    /** The outcome of the last import, counts alone ("move.json" in the app's files; never carried). */
    private const val OUTCOME = "move.json"

    /** The import's longest export: far more than any household's stores. */
    const val MOST_BYTES = 64 * 1_048_576

    /** After a taken import, the process ends this long after, and starts again as anything asks for it. */
    private const val RESTART_MS = 1_500L

    /** The reminders' alarm, after an import that brought them, so the next one is set again (live/ReminderAlarms.kt). */
    private const val REMINDERS_AFTER_MS = 5_000L

    /** The export [bytes] as they came down the pipe, whole: taken or refused, told in counts, NocteOS started again. */
    fun receive(context: Context, bytes: ByteArray) {
        val app = context.applicationContext
        val outcome = try {
            val text = text(bytes) ?: throw Refused("not text")
            val plan = plan(text)
            apply(plan, OnDevice(app))
            if (plan.writes.any { it is PutFile && it.path == "reminders.json" }) remindersSoon(app)
            JSONObject().put("result", "taken").put("from", plan.from).put("parts", plan.writes.size).put("left", plan.left)
                .put("kinds", JSONObject(plan.kinds))
        } catch (refused: Refused) {
            JSONObject().put("result", "refused").put("why", refused.why)
        } catch (failed: Exception) {
            Out.failure("move: the import", failed)
            JSONObject().put("result", "refused").put("why", "failed (${failed.javaClass.simpleName})")
        }
        tell(app, outcome)
    }

    /** The pipe closed before the export's end (adb cut, the computer stopped): nothing taken. */
    fun cutShort(context: Context, why: String) =
        tell(context.applicationContext, JSONObject().put("result", "refused").put("why", why))

    private fun tell(app: Context, outcome: JSONObject) {
        outcome.put("at", System.currentTimeMillis())
        runCatching { File(app.filesDir, OUTCOME).writeText(outcome.toString()) }
        val taken = outcome.optString("result") == "taken"
        if (taken) {
            val kinds = outcome.optJSONObject("kinds")
            val counts = kinds?.keys()?.asSequence()?.joinToString { "$it ${kinds.optInt(it)}" }.orEmpty()
            Out.i("move: taken from ${outcome.optString("from")}: ${outcome.optInt("parts")} parts ($counts), " +
                "${outcome.optInt("left")} left; Nocte starts again to read them")
            Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, RESTART_MS)
        } else {
            Out.w("move: refused, nothing changed (${outcome.optString("why")})")
        }
    }

    /** The last import's outcome, for the computer (DevProvider "move"): its result, when, from where, its counts. */
    fun status(context: Context): Bundle {
        val out = Bundle()
        val kept = runCatching { JSONObject(File(context.filesDir, OUTCOME).readText()) }.getOrNull()
        out.putString("moved", kept?.optString("result") ?: "none")
        if (kept == null) return out
        out.putLong("moved_at", kept.optLong("at"))
        kept.optString("from").takeIf { it.isNotEmpty() }?.let { out.putString("moved_from", it) }
        kept.optString("why").takeIf { it.isNotEmpty() }?.let { out.putString("why", it) }
        if (kept.has("parts")) out.putInt("parts", kept.optInt("parts"))
        if (kept.has("left")) out.putInt("left", kept.optInt("left"))
        kept.optJSONObject("kinds")?.let { kinds -> for (kind in kinds.keys()) out.putInt("kind_$kind", kinds.optInt(kind)) }
        return out
    }

    /** The import's undo: the household's stores gone from this Nocte, then started again. */
    fun forget(context: Context): Bundle {
        val app = context.applicationContext
        val gone = forget(OnDevice(app))
        File(app.filesDir, OUTCOME).delete()
        Out.i("move: the household's stores forgotten ($gone); Nocte starts again")
        Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, RESTART_MS)
        return Bundle().apply { putInt("forgotten", gone) }
    }

    /** The reminders' alarm in a moment, as Reminders.arm sets it: its wake reads the reminders taken and sets the next. */
    private fun remindersSoon(app: Context) {
        val alarms = app.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.ALARM)
        val pending = PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val at = System.currentTimeMillis() + REMINDERS_AFTER_MS
        runCatching {
            if (AlarmManagerCompat.canScheduleExactAlarms(alarms)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }.onFailure { Out.failure("move: the reminders' alarm", it) }
    }

    /** The app's own stores. */
    class OnDevice(private val context: Context) : Writer {
        override fun prefs(name: String): Map<String, *> = context.getSharedPreferences(name, Context.MODE_PRIVATE).all

        override fun file(path: String): ByteArray? = read(File(context.filesDir, path))

        override fun files(folder: String): List<String> {
            val root = context.filesDir
            val start = File(root, folder).takeIf { it.isDirectory } ?: return emptyList()
            return start.walkTopDown().filter { it.isFile }.map { it.relativeTo(root).invariantSeparatorsPath }.sorted().toList()
        }

        override fun private(path: String): ByteArray? = read(File(context.noBackupFilesDir, path))

        override fun music(): MusicAccount? = MusicStore.load(context)

        override fun putPrefs(name: String, values: Map<String, *>, whole: Boolean) {
            val edit = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            if (whole) edit.clear()
            for ((key, value) in values) when (value) {
                is String -> edit.putString(key, value)
                is Boolean -> edit.putBoolean(key, value)
                is Int -> edit.putInt(key, value)
                is Long -> edit.putLong(key, value)
                is Float -> edit.putFloat(key, value)
                is Set<*> -> edit.putStringSet(key, value.filterIsInstance<String>().toSet())
                else -> edit.remove(key)
            }
            check(edit.commit()) { "preferences not written" }
        }

        override fun putFile(path: String, bytes: ByteArray?) = put(File(context.filesDir, path), bytes)

        override fun putPrivate(path: String, bytes: ByteArray?) = put(File(context.noBackupFilesDir, path), bytes)

        override fun putMusic(account: MusicAccount?) {
            if (account == null) MusicStore.clear(context) else MusicStore.save(context, account)
        }

        private fun read(file: File): ByteArray? = file.takeIf { it.isFile }?.let { runCatching { it.readBytes() }.getOrNull() }

        /** Written beside, then moved over the old one: a write cut short leaves the old file whole. */
        private fun put(target: File, bytes: ByteArray?) {
            if (bytes == null) {
                check(!target.exists() || target.delete()) { "not deleted" }
                return
            }
            target.parentFile?.mkdirs()
            val incoming = File(target.parentFile, target.name + ".new")
            incoming.writeBytes(bytes)
            Files.move(incoming.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
    }
}
