package com.nocte.tv.trailer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * A page's trailers, found once it has read its title (Jellyfin's item said its local ones and YouTube links) and
 * rested a moment, so the page's own requests go first; TMDb's videos one request more. Null until known.
 */
suspend fun pageTrailers(context: Context, ask: TrailerAsk, restMs: Long = 600L): List<TrailerRef> {
    TrailerKeeper.known(ask)?.let { return it }
    delay(restMs)
    return TrailerKeeper.find(context, ask)
}
