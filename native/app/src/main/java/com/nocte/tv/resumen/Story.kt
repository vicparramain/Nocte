package com.nocte.tv.resumen

import com.nocte.tv.resumen.Resumen.Summary

/**
 * Tu resumen told as a story, one page at a time (the user, 9 December 2026: "me parece extraño con todo a la izquierda,
 * y me gustaría un auto scroll"; their exception to nothing moving by itself, for this screen alone): which page shows
 * ([card], its index), how long it has shown, and whether it waits. While it plays, the page's time runs ([times], ms
 * each) and at its end the next page comes; the last one stays once its time has run, every bar full, and the story ends
 * there (no loop). Right and Left step a page and the story plays on from that page's start, as a tap does in Spotify's
 * and Instagram's stories; OK pauses and plays on, and after the end starts again from the first page. Pure and
 * immutable: the screen feeds it the frames' times and the keys, the tests feed it numbers. Its pages are the summary's
 * cards ([pagesOf]).
 */
data class Story(
    val times: List<Long>,
    val card: Int = 0,
    /** How long the card on show has shown, in ms: up to its time. */
    val elapsed: Long = 0L,
    val paused: Boolean = false,
) {
    init {
        require(times.isNotEmpty() && times.all { it > 0 }) { "A story needs cards, each with a time" }
        require(card in times.indices) { "No card $card of ${times.size}" }
    }

    val last: Int get() = times.lastIndex

    /** The last card's time has run: the story stands on it, every bar full. */
    val ended: Boolean get() = card == last && elapsed >= times[last]

    /** Whether its time runs: neither paused nor ended. */
    val running: Boolean get() = !paused && !ended

    /** How full card [index]'s bar is, 0 to 1: those before the card on show full, those after it empty. */
    fun fill(index: Int): Float = when {
        index < card -> 1f
        index > card -> 0f
        else -> (elapsed.toFloat() / times[card]).coerceIn(0f, 1f)
    }

    /** [ms] more of the card on show; at the end of its time the next card from its start (what is left over is dropped). */
    fun tick(ms: Long): Story {
        if (!running || ms <= 0) return this
        val now = elapsed + ms
        return when {
            now < times[card] -> copy(elapsed = now)
            card < last -> copy(card = card + 1, elapsed = 0L)
            else -> copy(elapsed = times[last])
        }
    }

    /** Right: the next card from its start, playing; on the last one, the end (its bar full). */
    fun next(): Story = if (card < last) copy(card = card + 1, elapsed = 0L, paused = false)
        else copy(elapsed = times[last], paused = false)

    /** Left: the card before from its start, playing; on the first, its start again. */
    fun previous(): Story = copy(card = (card - 1).coerceAtLeast(0), elapsed = 0L, paused = false)

    /** OK (and play/pause): pause, or play on; after the end, the story again from its first card. */
    fun toggle(): Story = if (ended) Story(times) else copy(paused = !paused)

    /** Any other key: it waits where it is (nothing to wait for once ended). */
    fun pause(): Story = if (ended) this else copy(paused = true)

    /** The remote's play: plays on, or from the first card after the end. */
    fun play(): Story = if (ended) Story(times) else copy(paused = false)

    /**
     * A page of the story: one of the summary's cards ([Resumen.cards]), Tus favoritos told as two, its series and then
     * its [film] (the household, 29 December 2026: one idea to a page); [line], whether Gemini's line for its card shows
     * on it (Tus favoritos' on its last page).
     */
    data class Page(val card: String, val film: Boolean = false, val line: Boolean = false)

    companion object {
        /** A page's time: about what the household reads in it (the lead's 6 to 7 s, a little more with more to read). */
        const val BASE_MS = 6_500L
        /** More for Gemini's line under a page (up to two lines, 90 characters). */
        const val LINE_MS = 1_000L
        /** More for a page of titles to read: Tu top 5. */
        const val TITLES_MS = 1_000L
        /**
         * More for a ranking's countdown where its row runs past the screen (more than [ROW_FITS] places, posters of 288
         * the boards' 32 apart between the gutters): its last places first, then the row glides to its first.
         */
        const val COUNTDOWN_MS = 1_500L
        const val ROW_FITS = 5
        /** Tu top 5's places at most. */
        const val TOP_PLACES = 5

        /** The pages of [summary], in their order: its cards ([Resumen.cards]), Tus favoritos' series and film apart. */
        fun pagesOf(summary: Summary): List<Page> = Resumen.cards(summary).flatMap { card ->
            val line = !summary.texts[card].isNullOrEmpty()
            if (card != Resumen.FAVOURITES) listOf(Page(card, line = line))
            else listOfNotNull(
                summary.topSeries?.let { Page(card, line = line && summary.topFilm == null) },
                summary.topFilm?.let { Page(card, film = true, line = line) })
        }

        fun timeOf(page: Page, summary: Summary): Long {
            var time = BASE_MS
            if (page.line) time += LINE_MS
            if (page.card == Resumen.TOP) {
                time += TITLES_MS
                if (minOf(summary.titles.size, TOP_PLACES) > ROW_FITS) time += COUNTDOWN_MS
            }
            return time
        }

        /** The times of [summary]'s pages, in their order ([pagesOf]). */
        fun timesOf(summary: Summary): List<Long> = pagesOf(summary).map { timeOf(it, summary) }
    }
}
