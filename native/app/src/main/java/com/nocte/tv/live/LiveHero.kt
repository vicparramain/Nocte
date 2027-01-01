package com.nocte.tv.live

/**
 * Inicio without Jellyfin (native/docs/roadmap.md, step 3): the channels its row holds while the household has none of its own.
 * Nocte's own channels made of the library are Jellyfin's, and are never among them.
 */
object LiveHero {
    /** How many of the lineup's first channels the row holds where the household has none of its own yet. */
    const val FIRST_CHANNELS = 12

    /**
     * The row of channels where the household has none of its own yet (no favourite, nothing watched): the lineup's first
     * with something on now, Nocte's own plays first, [FIRST_CHANNELS] at most; the lineup's first where the guide has
     * nothing yet.
     */
    fun firstChannels(offered: List<Channel>, guide: Guide, now: Long): List<Channel> {
        val shown = offered.filter { it.origin != Origin.LIBRARY }
        val on = shown.filter { Schedule.now(guide[it.key], now) != null }
        val picked = (on.filter { it.origin != Origin.APP } + on.filter { it.origin == Origin.APP }).take(FIRST_CHANNELS)
        return picked.ifEmpty { shown.take(FIRST_CHANNELS) }
    }
}
