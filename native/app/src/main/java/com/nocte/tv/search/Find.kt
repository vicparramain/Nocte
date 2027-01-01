package com.nocte.tv.search

import java.text.Normalizer

/**
 * Buscar en todo's rules (the board buscar-todo, the household's choice of 30 December 2026): how what Nocte holds itself
 * (channels, stations, games, apps, settings) answers the words typed, and in what order the rows stand. Pure: what is typed
 * goes nowhere from here, and nothing asks the network.
 */
object Find {
    /** The letters from which what Nocte holds answers, and a setting's or an app's row may go over the titles. */
    const val LETTERS = 2
    /** The letters from which a name answers with the words in its middle («bram» for «Alambrama»). */
    private const val INSIDE_LETTERS = 3

    /** The results' rows, each a kind of thing. */
    enum class Row { ASK, TITLES, LIVE, MUSIC, PEOPLE, APPS, SETTINGS }

    private val MARKS = Regex("\\p{Mn}+")
    private val NOT_WORDS = Regex("[^\\p{L}\\p{N}]+")

    /** [text] as it is compared: its letters without accents, small, its words a space apart. */
    fun fold(text: String): String =
        MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase().replace(NOT_WORDS, " ").trim()

    /** How well a [name] answers what is typed ([query], folded): 0 it starts so, 1 its words do, 2 it holds it; null, it does not. */
    fun rank(name: String, query: String): Int? {
        val folded = fold(name)
        if (query.isEmpty() || folded.isEmpty()) return null
        if (folded.startsWith(query)) return 0
        val words = folded.split(' ')
        if (query.split(' ').all { typed -> words.any { it.startsWith(typed) } }) return 1
        return if (query.length >= INSIDE_LETTERS && query in folded) 2 else null
    }

    /** The [items] any of whose [names] answers what is typed, the best first and as they came among equals. */
    fun <T> matches(items: List<T>, typed: String, limit: Int, inside: Boolean = true, names: (T) -> List<String>): List<T> {
        val query = fold(typed)
        if (query.length < LETTERS) return emptyList()
        return items.mapNotNull { item ->
            val best = names(item).mapNotNull { rank(it, query) }.minOrNull() ?: return@mapNotNull null
            if (best == 2 && !inside) null else item to best
        }.sortedBy { it.second }.take(limit).map { it.first }
    }

    /**
     * Jellyfin's people ([items]) for what is typed, the ones whose name starts so first, then those one of whose words does;
     * a name that begins with a nickname in quotes after the others. Jellyfin gives them by their letters, quotes first.
     */
    fun <T> people(items: List<T>, typed: String, name: (T) -> String): List<T> {
        val query = fold(typed)
        return items.sortedBy { item ->
            val words = name(item)
            (rank(words, query) ?: 3) * 2 + if (words.firstOrNull()?.isLetter() == true) 0 else 1
        }
    }

    /** Whether what is typed is the beginning of one of the [names]: two letters at least. */
    fun starts(typed: String, names: List<String>): Boolean {
        val query = fold(typed)
        return query.length >= LETTERS && names.any { fold(it).startsWith(query) }
    }

    /**
     * The rows' order: Jellyfin's titles first, always, under what Gemini picked for a request; but the settings and the apps
     * go over them when what is typed is the beginning of one's name (the one exception, the household's: «wifi»).
     */
    fun order(settings: Boolean, apps: Boolean): List<Row> = buildList {
        add(Row.ASK)
        if (settings) add(Row.SETTINGS)
        if (apps) add(Row.APPS)
        add(Row.TITLES)
        add(Row.LIVE)
        add(Row.MUSIC)
        add(Row.PEOPLE)
        if (!apps) add(Row.APPS)
        if (!settings) add(Row.SETTINGS)
    }

    /** One from each of the [lists] in turn, so a row of several kinds starts with the best of each. */
    fun <T> interleave(vararg lists: List<T>): List<T> = buildList {
        for (at in 0 until (lists.maxOfOrNull { it.size } ?: 0)) lists.forEach { list -> list.getOrNull(at)?.let(::add) }
    }

    /** Films and series in one row: those that answer best first, one of each in turn among equals. */
    fun <T> blend(films: List<T>, series: List<T>, typed: String, name: (T) -> String): List<T> {
        val query = fold(typed)
        return interleave(films, series).sortedBy { rank(name(it), query) ?: 3 }
    }

    /** What a suggestion under the keys is: its [text], to take whole, and the [mark] of its kind. */
    data class Suggested<M>(val text: String, val mark: M)

    /**
     * The suggestions, [room] at most: the rows' [groups] in their order, each with its best first. Every kind has a place
     * before one has a second; never the words typed themselves, nor a name twice.
     */
    fun <M> suggestions(groups: List<List<Suggested<M>>>, typed: String, room: Int): List<Suggested<M>> {
        val seen = hashSetOf(fold(typed))
        val left = groups.map { group -> ArrayDeque(group) }
        val taken = groups.map { ArrayList<Suggested<M>>() }
        var count = 0
        while (count < room && left.any { it.isNotEmpty() }) {
            left.forEachIndexed { at, group ->
                if (count >= room) return@forEachIndexed
                while (group.isNotEmpty()) {
                    val next = group.removeFirst()
                    if (!seen.add(fold(next.text))) continue
                    taken[at] += next
                    count++
                    break
                }
            }
        }
        return taken.flatten()
    }

    /** A row that changes with the focus in it: what it showed stays where it was, and what is new comes after. */
    fun <T> steady(shown: List<T>, next: List<T>, key: (T) -> Any): List<T> {
        val fresh = next.associateBy(key)
        val kept = shown.mapNotNull { fresh[key(it)] }
        val keys = kept.mapTo(HashSet(), key)
        return kept + next.filter { key(it) !in keys }
    }
}
