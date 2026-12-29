package com.nocte.tv.ui.look

import kotlin.math.roundToInt

/**
 * Nocte's cards, one table for every screen (the user, 9 December 2026: «los tamaños de los pósters y demás deberían ir
 * estandarizados en toda la app», and «las fichas son pequeñas para la tele» of a person's page and a title's): each
 * shape's size and corners in board pixels (docs/redesign: .poster, .land, .tile), the gap between two cards of a row, and
 * how far a row's title (36 px) stands over its cards so a focused card at full lift ([rise]) stays clear of it. What is
 * written under a card is a name and lines at 20 px or more ([Styles.cardName]; look.md 2: nothing under 20).
 *
 * | Shape | Size | Where |
 * |---|---|---|
 * | [POSTER] | 288 x 432 | Inicio's poster rows and Top 10, the rail's grids and their free block, Buscar, Mi lista, a person's Para ver and También en su carrera, a title's Más como esta |
 * | [LAND] | 352 x 198 | Seguir viendo and Inicio's landscape rows, a series' episodes, La saga, Directo's channels, the end panel's Más como esta |
 * | [TILE] | 320 x 180 | Inicio's apps, Bibliotecas and Explorar por género |
 * | [SQUARE] | 240 x 240 | covers (Música's once it takes this shape) |
 * | [GAME] | 352 x 264 | Juegos' games: a game's screen whole, 4:3 |
 * | [MOMENT] | 304 x 228 | Juegos' saved moments (Partidas), four across its sheet |
 * | [COVER] | 360 x 360 | Inicio's Seguir escuchando: an album's, a list's or a mix's cover whole at the posters' height |
 * | [PERSON] | 180 round | someone's photo in a row: a title's Reparto, Buscar's people |
 * | [APP_SMALL] | 176 x 99 | Ajustes › Aplicaciones' grid of every app, at 55 % of Inicio's tile |
 *
 * The boards' smaller posters (Persona's 200 x 300 and 128 x 192, Mi lista's 200 x 300, Buscar's 168 x 252) and Reparto's 150
 * are gone: on the TV they read as too small. On 13 December 2026, after the look's redo, the household still found
 * Buscar's 240 x 360 and the ficha's Más como esta (132 x 198) «bastante pequeños» and chose one poster of 288 x 432 for
 * the whole app, sheets included: a grid shows five across (Rejilla). The ficha's Reparto (Vesper Home's faces of 96)
 * still looked small to them that day, and someone in a row went to 240 round; that evening, on the pages the whole
 * screen, those faces looked «enormes», and someone in a row is 180 round again wherever they show (Buscar's before).
 */
enum class CardShape(val w: Int, val h: Int, val radius: Int, val gap: Int, val titleToCards: Int) {
    POSTER(288, 432, 18, Gaps.CARDS, 70),
    LAND(352, 198, 18, 32, 58),
    TILE(320, 180, 22, Gaps.CARDS, 58),
    SQUARE(240, 240, 16, Gaps.CARDS, 60),
    COVER(360, 360, 18, Gaps.CARDS, 66),
    PERSON(180, 180, 90, 40, 58),
    APP_SMALL(176, 99, 14, 20, 58),

    /**
     * A game's screen (Juegos): 4:3, as the consoles' own televisions were, its picture whole in it, larger than Inicio's
     * 16:9 cards as a console's library shows them; its saved moments (Partidas) a little smaller, four across its sheet.
     */
    GAME(352, 264, 18, Gaps.CARDS, 62),
    MOMENT(304, 228, 18, Gaps.CARDS, 60),

    /**
     * Música's own until it takes [SQUARE] and [PERSON]: its covers at a poster's width and its round artists, and Buscar
     * of Música's at 300, as readable as Buscar's posters.
     */
    MUSIC(240, 240, 16, Gaps.CARDS, 60),
    MUSIC_ARTIST(240, 240, 120, Gaps.CARDS, 60),
    MUSIC_SEARCH(300, 300, 18, 24, 63),
    MUSIC_SEARCH_ARTIST(300, 300, 150, 24, 63),

    /**
     * A pódcast's episode on YouTube: its video's picture whole (16:9), at a cover's height on Música's rows and at the
     * covers' of Buscar of Música.
     */
    MUSIC_EPISODE(427, 240, 16, Gaps.CARDS, 60),
    MUSIC_SEARCH_EPISODE(533, 300, 18, 24, 63);

    /**
     * How far a focused card grows each side (LiftCard, focusRise): [GROW_CARD] px, a twentieth of its width at most, and
     * never more than its gap leaves, [ROOM] clear of its neighbour, so no card runs into the next (the household's TV,
     * 28 December 2026: Seguir viendo's cards «chocan mucho cuando se enfocan y elevan»).
     */
    val side: Float get() = minOf(Grow.CARD.within(gap), LIFT_SCALE * w / 2f)

    /** How much larger a focused card is: [side] each side, as a share of its width. */
    val lift: Float get() = 2f * side / w

    /** How far a focused card's top rises at full lift: [lift] larger about its middle and [LIFT_UP] px up. */
    val rise: Float get() = h * lift / 2f + LIFT_UP

    /**
     * The size a focused card's picture is drawn at, in board pixels: the card's lift and the picture's own zoom within it
     * together (LiftCard). A picture made at this size is drawn pixel for pixel on the card looked at (the apps' banners).
     */
    val focusedW: Int get() = (w * (1 + lift) * (1 + ART_ZOOM)).roundToInt()
    val focusedH: Int get() = (h * (1 + lift) * (1 + ART_ZOOM)).roundToInt()

    companion object {
        /** A focused card's lift (LiftCard, focusRise): its scale at most, and how far it goes up. */
        const val LIFT_SCALE = .10f
        const val LIFT_UP = RISE_CARD.toFloat()
        /** How much a focused card's picture grows within it (Foco: Paralaje; LiftCard). */
        const val ART_ZOOM = .05f
        /** A row's title line: a card's top stays this far under it at least, with the lift ([titleToCards]). */
        const val TITLE_LINE = 36
    }
}
