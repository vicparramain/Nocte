package com.nocte.tv.update

import android.content.Context
import com.nocte.tv.BuildConfig
import com.nocte.tv.Edition
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.dev.Config
import com.nocte.tv.dev.ConfigStore
import com.nocte.tv.setup.KeyKind
import com.nocte.tv.setup.SubsAccount
import com.nocte.tv.trakt.TraktAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * The shared Nocte's deliveries ([Delivery]; Edition.DELIVERIES): a friend's TV in another city takes its keys and its
 * Trakt by itself. It looks in the updater's own jobs: as soon as a new version has started, then with the day's look, and
 * with Ajustes' Buscar ahora. What a file brings goes where the phone's page puts it (the config; Trakt's account, unless
 * the household connected one here), once: an older or the same file changes nothing. The status corner tells it
 * (notices/, [news]). The log says counts alone.
 */
object Deliveries {
    private const val FILE = "delivery.json"
    private const val MOST = 64 * 1024
    /** A new version looks this soon after its start: the network settles first. */
    const val SOON_MS = 20_000L
    /** How long the corner has to tell a delivery. */
    private const val NEWS_S = 3 * 86_400L

    private val lock = Mutex()
    private val came = MutableStateFlow<Long?>(null)

    /** When the last delivery came (epoch seconds), while it is news. */
    val news: StateFlow<Long?> = came.asStateFlow()

    /** [made]: the last taken; [digest]: GitHub's sum of it; [version]: the Nocte that looked last, at [lookedAt] (ms). */
    private class Record(val made: Long = 0L, val digest: String = "", val version: String = "", val lookedAt: Long = 0L, val takenAt: Long = 0L)

    /** Nocte's start: whether this version has still to look, and what is news from the last time. */
    fun start(app: Context): Boolean {
        if (!Edition.DELIVERIES) return false
        val record = load(app)
        tell(record)
        return record.version != BuildConfig.VERSION_NAME && Updater.repo(app) != null && Delivery.secret(ConfigStore.load(app)?.tmdbKey) != null
    }

    /** One look for this TV's file, taken when it is new: what came of it, in a word. */
    suspend fun look(context: Context, why: Updater.Why): String {
        if (!Edition.DELIVERIES) return "off"
        val app = context.applicationContext
        val repo = Updater.repo(app) ?: return "off"
        return lock.withLock {
            val record = load(app)
            val now = System.currentTimeMillis()
            val recent = record.version == BuildConfig.VERSION_NAME && now - record.lookedAt < Updater.DAY_MS
            if (why == Updater.Why.DAILY && recent) return@withLock "today"
            val config = ConfigStore.load(app)
            val secret = Delivery.secret(config?.tmdbKey)
            if (config == null || secret == null) return@withLock "no key"
            val next = withContext(Dispatchers.IO) {
                try {
                    take(app, repo, config, secret, record, now)
                } catch (e: IOException) {
                    Out.i("deliveries: no answer (${e.javaClass.simpleName})")
                    null
                }
            }
            if (next == null) {
                UpdateJobs.soon(app, Updater.RETRY_MS)
                return@withLock "no answer"
            }
            save(app, next)
            tell(next)
            if (next.takenAt > record.takenAt) "taken" else "nothing new"
        }
    }

    private fun take(app: Context, repo: String, config: Config, secret: ByteArray, record: Record, now: Long): Record {
        fun looked(made: Long = record.made, digest: String = record.digest, takenAt: Long = record.takenAt) =
            Record(made, digest, BuildConfig.VERSION_NAME, now, takenAt)
        val fake = Updater.fake(app)
        val client = UpdateGuard.client(NocteApp.of(app).http, fake)
        val base = fake?.toString()?.trimEnd('/') ?: UpdateGuard.API
        val asked = Request.Builder().url("$base/repos/$repo/releases/tags/${Delivery.RELEASE}")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", Updater.USER_AGENT)
            .build()
        val answer = client.newCall(asked).execute().use { response ->
            when {
                response.code == 404 -> return looked()
                !response.isSuccessful -> throw IOException("HTTP ${response.code}")
                else -> response.body?.string() ?: throw IOException("no body")
            }
        }
        val asset = Release.assets(answer).firstOrNull { it.name == Delivery.name(secret) } ?: return looked()
        if (asset.digest != null && asset.digest == record.digest) return looked()
        val sent = Delivery.open(secret, Updater.bytes(client, asset.url, MOST))
        if (sent == null) {
            Out.w("deliveries: a file not read")
            return looked()
        }
        val digest = asset.digest.orEmpty()
        if (sent.made <= record.made) return looked(digest = digest)
        val keyed = KeyKind.into(config, sent.keys)
        val account = sent.user.isNotEmpty() && SubsAccount.problem(sent.user, sent.password) == null && keyed.openSubtitlesKey != null
        val whole = if (account) keyed.copy(openSubtitlesUser = sent.user, openSubtitlesPassword = sent.password) else keyed
        if (whole != config && !ConfigStore.save(app, whole)) throw IOException("not saved")
        val trakt = sent.trakt?.let { NocteApp.of(app).trakt.take(TraktAccount.connected(it, it, now / 1000), sent.sync) } == true
        Out.i("deliveries: taken (${sent.keys.size} keys, account $account, trakt $trakt)")
        return looked(sent.made, digest, now / 1000)
    }

    private fun tell(record: Record) {
        came.value = record.takenAt.takeIf { it > 0 && System.currentTimeMillis() / 1000 < it + NEWS_S }
    }

    /** Until when the corner may tell the delivery that came [at]. */
    fun until(at: Long): Long = at + NEWS_S

    private fun load(app: Context): Record = runCatching {
        JSONObject(File(Updater.dir(app), FILE).readText()).run {
            Record(optLong("made"), optString("digest"), optString("version"), optLong("looked"), optLong("taken"))
        }
    }.getOrDefault(Record())

    private fun save(app: Context, record: Record) {
        runCatching {
            File(Updater.dir(app), FILE).writeText(JSONObject().put("made", record.made).put("digest", record.digest)
                .put("version", record.version).put("looked", record.lookedAt).put("taken", record.takenAt).toString())
        }.onFailure { Out.w("deliveries: not kept (${it.javaClass.simpleName})") }
    }
}
