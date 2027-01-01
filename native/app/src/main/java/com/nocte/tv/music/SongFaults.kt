package com.nocte.tv.music

import com.nocte.tv.youtube.Unplayable

/** What comes after a song that could not be heard, once its own tries are spent. */
internal sealed interface AfterFault {
    /** The next one of the queue. */
    data object Next : AfterFault
    /** The music stops, on the song at [at], which Reproducir tries again. */
    data class Stop(val at: Int) : AfterFault
}

/**
 * Songs that could not be heard, in a row. One that is not there for anybody here (gone, for adults, for another country) gives
 * way to the next; one that failed does too, but [MOST] in a row say that it is not the songs: the music stops on the first of
 * them, and never runs through the whole queue in silence. With no network, or with YouTube asking to wait, it stops at once.
 * Pure, tested.
 */
internal class SongFaults {
    private var row = 0
    private var first = -1

    /** A song was heard, or the household asks again: what failed before no longer counts. */
    fun clear() {
        row = 0
        first = -1
    }

    /** The song at [at] could not be heard: [why] where YouTube said, [offline] where the network did; [hasNext], one comes after it. */
    fun failed(at: Int, why: Unplayable?, offline: Boolean, hasNext: Boolean): AfterFault {
        val gone = why == Unplayable.GONE || why == Unplayable.AGE || why == Unplayable.REGION
        if (gone && hasNext) return AfterFault.Next
        if (!gone && first < 0) first = at
        if (!gone) row++
        val on = hasNext && !offline && why != Unplayable.BLOCKED && row < MOST
        return if (on) AfterFault.Next else AfterFault.Stop(if (first >= 0) first else at)
    }

    companion object {
        const val MOST = 3
    }
}
