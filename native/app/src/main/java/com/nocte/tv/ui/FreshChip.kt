package com.nocte.tv.ui

import com.nocte.tv.ui.look.Tag
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.drawBehind
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.inter
import com.nocte.tv.ui.look.rimmed
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Fresh
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.ui.look.LocalLook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Which series have something new for the household (FreshRule), heard in the background and kept a
 * while. Cards read it as they draw, so a chip comes once it is heard and never holds a row back.
 */
object Freshness {
    /** Asked again after this long, or at once after something played. */
    private const val KEEP_MS = 10 * 60_000L

    var series by mutableStateOf<Map<UUID, Fresh>>(emptyMap())
        private set

    /** The PC's shots: what is new, invented, as if heard ([KEEP_MS] long). */
    internal fun standIn(found: Map<UUID, Fresh>) {
        series = found
        heard = SystemClock.uptimeMillis()
    }
    private var heard = 0L
    private val asking = AtomicBoolean(false)

    suspend fun refresh(server: Server, force: Boolean = false) {
        if (!force && heard != 0L && SystemClock.uptimeMillis() - heard < KEEP_MS) return
        if (!asking.compareAndSet(false, true)) return
        try {
            val started = SystemClock.uptimeMillis()
            val found = withContext(Dispatchers.IO) { server.fresh() }
            series = found
            heard = SystemClock.uptimeMillis()
            Out.i("fresh: ${found.size} series with something new, in ${heard - started} ms")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failed: Exception) {
            Out.failure("fresh: Jellyfin failed", failed)
        } finally {
            asking.set(false)
        }
    }
}

/** Nuevo episodio or Nueva temporada on a series' poster: the kit's [Tag] on artwork, so it reads on any picture. */
@Composable
fun FreshChip(fresh: Fresh, modifier: Modifier = Modifier) =
    Tag(stringResource(if (fresh == Fresh.SEASON) R.string.chip_new_season else R.string.chip_new_episode), modifier,
        onArt = true)

/** A word on artwork («Estás aquí» on the page's own film in its saga, «4K», «Próximamente»): the kit's [Tag] on artwork. */
@Composable
fun ArtChip(text: String, modifier: Modifier = Modifier) = Tag(text, modifier, onArt = true)
