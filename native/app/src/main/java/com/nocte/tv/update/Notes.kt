package com.nocte.tv.update

/**
 * Novedades' words from a release's notes (the Spanish notes file release.py published as the release's text): its lines
 * as the household reads them, a heading without its marks, a list's item as a bullet, Markdown's emphasis gone, one
 * empty line at most between parts, and [MOST] lines at most, the last cut ending in an ellipsis. Pure (UpdaterTest).
 */
object Notes {
    /** The most lines Novedades shows: the notes of a version are short. */
    const val MOST = 12
    const val BULLET = "•"

    fun lines(notes: String): List<String> {
        val out = mutableListOf<String>()
        for (raw in notes.replace("\r\n", "\n").lines()) {
            val line = raw.trim()
            if (line.isEmpty()) {
                if (out.isNotEmpty() && out.last().isNotEmpty()) out += ""
                continue
            }
            val text = plain(when {
                line.startsWith("#") -> line.trimStart('#').trim()
                // A list's item with nothing in it
                line.length == 1 && line[0] in "-*+" -> ""
                ITEM.containsMatchIn(line) -> "$BULLET " + line.replaceFirst(ITEM, "").trim()
                else -> line
            })
            if (text.isNotEmpty() && text != BULLET) out += text
        }
        while (out.lastOrNull()?.isEmpty() == true) out.removeAt(out.lastIndex)
        if (out.size <= MOST) return out
        val kept = out.take(MOST).toMutableList()
        while (kept.lastOrNull()?.isEmpty() == true) kept.removeAt(kept.lastIndex)
        kept[kept.lastIndex] = kept.last().trimEnd('.', ',', ';', ':') + "…"
        return kept
    }

    /** A list's item: a dash, a star or a plus, then a space. */
    private val ITEM = Regex("""^[-*+]\s+""")
    private val EMPHASIS = Regex("""\*\*|__|`""")

    private fun plain(text: String): String = EMPHASIS.replace(text, "").trim()
}
