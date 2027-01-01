package com.nocte.tv.music

import android.net.Uri
import com.nocte.tv.Out
import com.nocte.tv.youtube.Unplayable
import com.nocte.tv.youtube.YouTube
import com.nocte.tv.youtube.YouTubeException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.FileNotFoundException
import java.io.IOException

/** A song YouTube does not give, for a reason another ask would not change ([why]): the player asks no more for it. */
class NoSound(val why: Unplayable) : FileNotFoundException("no sound: ${why.name.lowercase()}")

/**
 * A song's sound for the player: its id in, the address of its best sound out (NewPipe's streams, [YouTube.streams]),
 * kept 4 hours (YouTube's addresses last about six) and asked once however many wait for it: the player opening the song that
 * was being asked ahead waits for that same ask. An address googlevideo refuses is forgotten ([refused]), so the player's own
 * next try asks for another; an ask nobody waits for any more (the household went on to another song) gives its turn up.
 */
object SongStreams {
    const val SCHEME = "ytm"
    private const val KEEP_MS = 4 * 3600_000L
    private const val MOST = 200

    private class Kept(val at: Long, val url: String)
    private class Asking(val sound: Deferred<String>) {
        var waiting = 0
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val kept = object : LinkedHashMap<String, Kept>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Kept>?) = size > MOST
    }
    private val asking = HashMap<String, Asking>()
    /** Why a song had no sound the last time it was asked. */
    private val whys = object : LinkedHashMap<String, Unplayable>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unplayable>?) = size > MOST
    }

    fun uri(videoId: String): Uri = Uri.parse("$SCHEME://$videoId")

    /** Kept, or asked now: the player's loading thread waits for it (a second or two, once a song). */
    fun urlBlocking(http: OkHttpClient, videoId: String): String = try {
        runBlocking(Dispatchers.IO) { url(http, videoId) }
    } catch (e: YouTubeException) {
        // Asked again only where another ask may go better: never for a song that is not there, nor a YouTube that says to wait
        if (e.why == Unplayable.FAILED) throw IOException("no stream for this song", e) else throw NoSound(e.why)
    } catch (e: Exception) {
        throw IOException("no stream for this song", e)
    }

    suspend fun url(http: OkHttpClient, videoId: String): String = shared(videoId) {
        YouTube.streams(http, videoId, picture = false, language = null).audio.url
    }

    /** [ask]'s address for [videoId]: the one kept, or the ask already under way, or a new one. */
    internal suspend fun shared(videoId: String, ask: suspend () -> String): String {
        val now = synchronized(kept) {
            kept[videoId]?.takeIf { System.currentTimeMillis() - it.at < KEEP_MS }?.let { return it.url }
            asking.getOrPut(videoId) { Asking(scope.async { asked(videoId, ask) }) }.also { it.waiting++ }
        }
        try {
            return now.sound.await()
        } finally {
            synchronized(kept) {
                if (--now.waiting == 0) {
                    now.sound.cancel()
                    if (asking[videoId] === now) asking -= videoId
                }
            }
        }
    }

    private suspend fun asked(videoId: String, ask: suspend () -> String): String = try {
        ask().also { url ->
            synchronized(kept) {
                kept[videoId] = Kept(System.currentTimeMillis(), url)
                whys -= videoId
            }
        }
    } catch (e: YouTubeException) {
        synchronized(kept) { whys[videoId] = e.why }
        throw e
    }

    /** googlevideo refused [url] with [code]: out of date, or not for this ask. It is asked anew; a server's fault keeps it. */
    fun refused(url: String, code: Int) {
        Out.i("music: an address refused ($code)")
        if (code in 400..499 && code != 429) synchronized(kept) { kept.values.removeAll { it.url == url } }
    }

    /** Why [videoId] had no sound the last time it was asked; null where it had one. */
    fun why(videoId: String): Unplayable? = synchronized(kept) { whys[videoId] }
}
