package com.nocte.tv.ui

import android.content.Context
import android.os.SystemClock
import coil3.SingletonImageLoader
import com.nocte.tv.NocteApp
import com.nocte.tv.jellyfin.Ficha
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/**
 * A title's page read from Jellyfin while the focus rests on its card, so it opens whole: asked as OK is pressed, its answer came
 * half a second later, and the page filled a piece at a time (the household, 31 December 2026: «cero fluida», «seco»). One title at
 * a time, the last one rested on; a walk along a row asks nothing, and a card left while its answer is on its way lets it go. From
 * the main thread alone.
 */
internal object FichaAhead {
    /** How long the focus rests on a card, once its page tells it, before its page is read. */
    private const val REST_MS = 350L
    /** An answer this old is shown as the page opens, and read again. */
    private const val FRESH_MS = 60_000L
    /** Older than this it is not shown at all. */
    private const val KEEP_MS = 30 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var last: Read? = null

    /** One title's reading: [ficha] once Jellyfin has answered, null for good where it did not. */
    class Read internal constructor(server: Server, val id: UUID) {
        @Volatile
        var ficha: Ficha? = null
            private set
        /** A page has it: it goes on whatever the focus does. */
        internal var taken = false
        private val at = SystemClock.uptimeMillis()
        private val landed = Marked.landed
        internal val answer = scope.async { runCatching { server.ficha(id) }.getOrNull().also { ficha = it } }

        private fun younger(than: Long) = landed == Marked.landed && SystemClock.uptimeMillis() - at < than
        /** Nothing to read again: the page has what Jellyfin says now. */
        val fresh: Boolean get() = younger(FRESH_MS) && !(answer.isCompleted && ficha == null)
        internal val kept: Boolean get() = younger(KEEP_MS)

        suspend fun await(): Ficha? = answer.await()
    }

    /** The focus rests on [title]'s card; cancelled as it goes. */
    suspend fun rest(context: Context, title: Title) {
        if (title.elsewhere != null || title.kind != Kind.MOVIE && title.kind != Kind.SERIES) return
        if (last?.let { it.id == title.id && it.fresh } == true) return
        delay(REST_MS)
        val server = NocteApp.of(context).server() ?: return
        val read = Read(server, title.id)
        last = read
        try {
            // Its artwork and its logo too, which a grid has not shown
            read.await()?.title?.let { page ->
                page.backdrop?.let { BackdropsAhead.ask(context, listOf(it)) }
                page.logo?.let { SingletonImageLoader.get(context).enqueue(spotLogoRequest(context, it)) }
            }
        } finally {
            if (!read.answer.isCompleted && !read.taken) {
                read.answer.cancel()
                if (last === read) last = null
            }
        }
    }

    /** [id]'s reading, for its page as it opens: once, as what is done there changes it. */
    fun take(id: UUID): Read? = last?.takeIf { it.id == id && it.kept }?.also {
        it.taken = true
        last = null
    }

    /** What the household played or marked elsewhere: nothing read before it counts. */
    fun forget() {
        last = null
    }
}
