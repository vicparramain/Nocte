package com.nocte.tv.resumen

import android.content.Context
import com.nocte.tv.Out
import com.nocte.tv.daily.DailyKeeper
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.sameTitle
import com.nocte.tv.player.EndRules
import com.nocte.tv.services.PutAside
import com.nocte.tv.services.Ratings
import com.nocte.tv.ui.Seen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId
import java.util.UUID

/**
 * Tu perfil's reads ([Perfil]): the daily pass works the record out once a day, and the page itself where none is kept or
 * the one kept is older than [STALE_S], drawing meanwhile what there is. It reads, and writes one file on the TV; the log
 * says counts only.
 */
object PerfilKeeper {
    private const val IDS_A_REQUEST = 100
    /** The page asks again past this age. */
    const val STALE_S = 6 * 3600L
    /** The daily pass's: once a day, whatever its hour. */
    private const val DAILY_S = 20 * 3600L
    /** «Uno como este»: its titles at most, the fewest that make a row, and how many of the seeds it asks for at most. */
    const val PICKS = 12
    const val PICKS_LEAST = 5
    private const val SEEDS_ASKED = 3

    private val working = Mutex()

    private fun file(context: Context) = File(context.filesDir, Perfil.FILE)

    fun read(context: Context): Perfil.Record? =
        Perfil.read(file(context).takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() })

    fun stale(record: Perfil.Record?, now: Long = System.currentTimeMillis() / 1000, age: Long = STALE_S): Boolean =
        record == null || now - record.at !in 0..age

    /** The daily work. */
    suspend fun keep(context: Context, server: Server, pause: suspend () -> Unit) {
        if (stale(withContext(Dispatchers.IO) { read(context) }, age = DAILY_S)) make(context, server, pause)
    }

    /** The record worked out now and kept; one at a time (the page's and the daily pass's), the second taking the first's. */
    suspend fun make(context: Context, server: Server, pause: suspend () -> Unit = {}): Perfil.Record = working.withLock {
        withContext(Dispatchers.IO) { read(context) }?.takeIf { !stale(it, age = JUST_MADE_S) }?.let { return it }
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis() / 1000
        val plays = ResumenKeeper.plays(context, server, null, now + 1, zone, pause)
        val facts = HashMap<UUID, Perfil.Facts>()
        for (chunk in plays.map { it.title.id }.distinct().chunked(IDS_A_REQUEST)) {
            pause()
            facts += withContext(Dispatchers.IO) { server.perfilFacts(chunk) }
        }
        val record = withContext(Dispatchers.Default) { Perfil.record(plays, facts, now, zone) }
        withContext(Dispatchers.IO) {
            val incoming = File(context.filesDir, "${Perfil.FILE}.new")
            incoming.writeText(Perfil.write(record))
            if (!incoming.renameTo(file(context))) {
                file(context).delete()
                incoming.renameTo(file(context))
            }
        }
        Out.i("perfil: ${plays.size} plays of ${facts.size} titles, " +
            record.spans.entries.joinToString { (span, p) -> "${span.name.lowercase()} ${p.hours} h" })
        record
    }

    private const val JUST_MADE_S = 60L

    /** «Uno como este»: the title it starts from and those like it, all of them the library's and none watched. */
    data class Picks(val seed: Perfil.Seed, val titles: List<Title>)

    /**
     * The first of [seeds] with [PICKS_LEAST] titles like it to play: Jellyfin's own likeness, less what the household
     * watched as far as Nocte knows (Jellyfin, Trakt, Ya la he visto), began, put aside or did not like. Null: none has.
     */
    suspend fun picks(context: Context, server: Server, seeds: List<Perfil.Seed>): Picks? = withContext(Dispatchers.IO) {
        Seen.refresh(server)
        val index = DailyKeeper.index(context)
        val aside = PutAside.refs(context).flatMapTo(HashSet()) { index?.copies(it).orEmpty() }
        val disliked = Ratings.read(context).filterValues { it.rating == Ratings.DOWN }.keys
        for (seed in seeds.take(SEEDS_ASKED)) {
            val titles = unwatched(server.similarCards(seed.id, landscape = false), seed, aside, disliked) { Seen.of(it) }
            if (titles.size >= PICKS_LEAST) return@withContext Picks(seed, titles)
        }
        null
    }

    fun unwatched(similar: List<Title>, seed: Perfil.Seed, aside: Set<UUID>, disliked: Set<String>, seen: (Title) -> Boolean): List<Title> =
        similar.filter { it.id != seed.id && !seen(it) && (it.progress ?: 0f) <= 0f && it.id !in aside && EndRules.recordKey(it) !in disliked }
            .distinctBy { it.sameTitle() }.take(PICKS)
}
