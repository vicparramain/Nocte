package com.nocte.tv.music

import com.nocte.tv.ui.look.SEPARATOR

/**
 * The kit's one separator in what the sources write (the household, 29 December 2026: an album's page read «Laria · 6
 * canciones • 22 minutos»): YouTube Music's «•», and a feed's or a station's « | », between two words of a line become
 * the kit's « · » ([SEPARATOR]), as every line of Nocte's writes it. A bullet that starts a line (a list in an episode's
 * notes) stays a bullet, and a bar inside a word («AC|DC») a bar. Pure, tested.
 */
internal object Separators {
    fun kit(text: String): String =
        if ('•' !in text && '|' !in text) text else text.replace(BULLET, SEPARATOR).replace(BAR, SEPARATOR)

    /** A source's line in its parts, at the kit's separator or at a «•» still there (a list kept before it was the kit's). */
    fun parts(text: String): List<String> = text.split(SEPARATOR, OLD)

    private val BULLET = Regex("""(?<=\S)[ \t]*•[ \t]*(?=\S)""")
    private val BAR = Regex("""(?<=\S)[ \t]+\|[ \t]+(?=\S)""")
    private const val OLD = " • "
}
