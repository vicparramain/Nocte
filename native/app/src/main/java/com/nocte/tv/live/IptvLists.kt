package com.nocte.tv.live

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * One of the household's IPTV lists (roadmap.md, step 3): its id (its channels' keys carry it, so their favourites and
 * reminders outlive a refresh), the name it shows by, its address, the guide's address the household gave (else the one
 * its own header names), and when it was added.
 */
data class IptvList(val id: String, val name: String, val address: String, val guide: String? = null, val added: Long = 0)

/** The lists' file, as written: pure, so the computer's tests run it. */
object IptvListsFile {
    fun write(lists: List<IptvList>): String = JSONObject().put("lists", JSONArray().apply {
        for (list in lists) put(JSONObject().put("id", list.id).put("name", list.name).put("address", list.address)
            .put("added", list.added).apply { list.guide?.let { put("guide", it) } })
    }).toString()

    /** As [write] wrote it; a list it cannot read is left out, anything else none. */
    fun read(text: String?): List<IptvList> {
        val json = runCatching { JSONObject(text ?: return emptyList()) }.getOrNull() ?: return emptyList()
        val array = json.optJSONArray("lists") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val o = array.optJSONObject(index) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { ID.matches(it) } ?: return@mapNotNull null
            val address = o.optString("address").takeIf { M3u.web(it) } ?: return@mapNotNull null
            IptvList(id, o.optString("name").ifBlank { id }, address, o.optString("guide").takeIf { M3u.web(it) },
                o.optLong("added"))
        }.distinctBy { it.id }
    }

    /** A list's id: a few letters and figures, as [IptvLists] makes them. */
    val ID = Regex("[a-z0-9]{4,16}")
}

/**
 * The household's IPTV lists (roadmap.md, step 3), added from the phone's page or in Ajustes › Directo › Listas: kept in the
 * app's private storage out of Android's backups (noBackupFilesDir, as the adb key: an address may carry the household's
 * own name and password for their list), carried by the move (dev/Move.kt), never logged, never in an error: the logs
 * say counts. Nocte ships no list and suggests none (CLAUDE.md: free and legal sources only).
 */
object IptvLists {
    const val FILE = "iptv-lists.json"
    /** The most lists the household keeps. */
    const val MOST = 12
    /** A list's name, at most. */
    const val LONGEST_NAME = 40
    /** An address, at most. */
    const val LONGEST_ADDRESS = 2_048

    var lists by mutableStateOf<List<IptvList>>(emptyList())
        private set

    @Volatile
    private var loaded = false
    private val lock = Any()

    /** What became of a list asked to be added. */
    sealed interface Added {
        data class Done(val list: IptvList) : Added
        /** Its address is not one Nocte reads (an http or https address). */
        data object Address : Added
        /** Its guide's address is not one either. */
        data object Guide : Added
        /** The household has it already. */
        data object Twice : Added
        /** [MOST] lists already. */
        data object Full : Added
    }

    /** What is kept, read once (Ajustes, the keeper and the phone read [lists]). */
    fun load(context: Context): List<IptvList> {
        if (loaded) return lists
        synchronized(lock) {
            if (!loaded) {
                val read = IptvListsFile.read(runCatching { file(context).takeIf { it.isFile }?.readText() }.getOrNull())
                publish(read)
                loaded = true
            }
        }
        return lists
    }

    /**
     * A list added by its [address], with [name] (else [fallback], Ajustes' «Lista 2») and the guide's address the
     * household gave ([guide], else its own header's).
     */
    fun add(context: Context, name: String, address: String, guide: String?, fallback: String): Added = synchronized(lock) {
        load(context)
        val clean = address.trim()
        val guideClean = guide?.trim()?.takeIf { it.isNotEmpty() }
        if (clean.length > LONGEST_ADDRESS || !M3u.web(clean)) return Added.Address
        if (guideClean != null && (guideClean.length > LONGEST_ADDRESS || !M3u.web(guideClean))) return Added.Guide
        if (lists.any { it.address == clean }) return Added.Twice
        if (lists.size >= MOST) return Added.Full
        val list = IptvList(newId(), nameOf(name, fallback), clean, guideClean, System.currentTimeMillis() / 1000)
        save(context, lists + list)
        Added.Done(list)
    }

    /** [id]'s name now [name] (an empty one leaves it as it was). */
    fun rename(context: Context, id: String, name: String): Boolean = synchronized(lock) {
        load(context)
        val clean = name.trim().take(LONGEST_NAME).takeIf { it.isNotEmpty() } ?: return false
        if (lists.none { it.id == id }) return false
        save(context, lists.map { if (it.id == id) it.copy(name = clean) else it })
        true
    }

    /** [id] gone. */
    fun remove(context: Context, id: String): Boolean = synchronized(lock) {
        load(context)
        if (lists.none { it.id == id }) return false
        save(context, lists.filter { it.id != id })
        true
    }

    fun find(id: String): IptvList? = lists.firstOrNull { it.id == id }

    /** The shots' household: lists set by hand, never written. */
    fun standIn(made: List<IptvList>) {
        publish(made)
        loaded = true
    }

    private fun nameOf(name: String, fallback: String): String = name.trim().take(LONGEST_NAME).ifEmpty { fallback }

    private fun newId(): String {
        while (true) {
            val id = UUID.randomUUID().toString().replace("-", "").take(8)
            if (lists.none { it.id == id }) return id
        }
    }

    private fun save(context: Context, next: List<IptvList>) {
        val target = file(context)
        val incoming = File(target.parentFile, "$FILE.new")
        incoming.writeText(IptvListsFile.write(next))
        if (!incoming.renameTo(target)) {
            target.delete()
            incoming.renameTo(target)
        }
        publish(next)
    }

    private fun publish(next: List<IptvList>) {
        Snapshot.withMutableSnapshot { lists = next }
    }

    private fun file(context: Context): File = File(context.noBackupFilesDir, FILE)
}
