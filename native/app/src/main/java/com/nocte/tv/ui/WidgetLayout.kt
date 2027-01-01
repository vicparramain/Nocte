package com.nocte.tv.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.Source
import com.nocte.tv.Sources
import kotlin.math.abs

/*
 * Where the desktop's widgets stand, pure (WidgetLayoutTest): six columns of four cells, each widget as wide and as high as the
 * household makes it (31 December 2026: «cambiarlos de tamaño es extremadamente limitado»), never two on one cell. Every change
 * (moving, stretching, changing, adding) gives a whole new arrangement or none: what is in the way gives way to the nearest place
 * there is, or gives up the cells it is asked for, never under its kind's least; where not even so, the change does not happen.
 */

/** A widget's size, in cells. */
internal data class WidgetSize(val w: Int, val h: Int) {
    val cells: Int get() = w * h

    /** As large as it was in the grid of three by two it is kept from (until 31 December 2026). */
    companion object {
        fun ofOld(name: String?): WidgetSize? = when (name) {
            "one" -> WidgetSize(2, 2)
            "wide" -> WidgetSize(4, 2)
            "tall" -> WidgetSize(2, 4)
            else -> null
        }
    }
}

/** The widgets there are, each by the name it is kept under, its [first] size and the [least] it says something in. */
internal enum class WidgetKind(val key: String, val first: WidgetSize, val least: WidgetSize) {
    TONIGHT("tonight", WidgetSize(2, 4), WidgetSize(2, 1)),
    MUSIC("music", WidgetSize(2, 2), WidgetSize(1, 1)),
    WEATHER("weather", WidgetSize(2, 2), WidgetSize(1, 1)),
    COMING("coming", WidgetSize(2, 2), WidgetSize(2, 1)),
    LIVE("live", WidgetSize(2, 2), WidgetSize(1, 1)),
    MY_LIST("mylist", WidgetSize(2, 2), WidgetSize(1, 1)),
    ADDED("added", WidgetSize(2, 2), WidgetSize(2, 1)),
    GAME("game", WidgetSize(2, 2), WidgetSize(2, 1)),
    ASK("ask", WidgetSize(2, 2), WidgetSize(2, 1));

    /** [size] made one it may have. */
    fun fit(size: WidgetSize): WidgetSize = WidgetSize(size.w.coerceIn(least.w, WidgetLayout.COLUMNS), size.h.coerceIn(least.h, WidgetLayout.ROWS))

    companion object {
        fun of(key: String): WidgetKind? = entries.firstOrNull { it.key == key }
    }
}

/** A widget where it stands: its left column and top row, and its size. */
internal data class WidgetSpot(val kind: WidgetKind, val x: Int, val y: Int, val size: WidgetSize = kind.first) {
    val w: Int get() = size.w
    val h: Int get() = size.h
}

/** A free cell. */
internal data class WidgetCell(val x: Int, val y: Int)

/** Which way a press goes on the grid. */
internal enum class Way(val dx: Int, val dy: Int) { LEFT(-1, 0), RIGHT(1, 0), UP(0, -1), DOWN(0, 1) }

internal object WidgetLayout {
    const val COLUMNS = 6
    const val ROWS = 4

    /** The household's sketch: what stands there until they change it. */
    val FIRST = listOf(WidgetSpot(WidgetKind.TONIGHT, 0, 0), WidgetSpot(WidgetKind.MUSIC, 2, 0), WidgetSpot(WidgetKind.WEATHER, 4, 0),
        WidgetSpot(WidgetKind.LIVE, 2, 2), WidgetSpot(WidgetKind.MY_LIST, 4, 2))

    /** The widgets whose sources are [on]: the weather always, ¿Qué vemos? while there is someone to [ask]. */
    fun offered(on: Set<Source>, ask: Boolean): Set<WidgetKind> = WidgetKind.entries.filterTo(LinkedHashSet()) { kind ->
        when (kind) {
            WidgetKind.WEATHER -> true
            WidgetKind.TONIGHT -> Source.JELLYFIN in on || Source.LIVE in on
            WidgetKind.MUSIC -> Source.MUSIC in on
            WidgetKind.LIVE -> Source.LIVE in on
            WidgetKind.MY_LIST, WidgetKind.ADDED, WidgetKind.COMING -> Source.JELLYFIN in on
            WidgetKind.GAME -> Source.GAMES in on
            WidgetKind.ASK -> ask
        }
    }

    /**
     * What stands on the desktop: the household's own arrangement ([kept], null until they make one) less what is not
     * [offered], its cells left empty: it comes back to them with its source (to others, where they were taken meanwhile).
     */
    fun shown(kept: List<WidgetSpot>?, offered: Set<WidgetKind>): List<WidgetSpot> = repair((kept ?: FIRST).filter { it.kind in offered })

    /** [shown] as it is kept: the widgets of a source that is off ([before]'s, not [offered]) after it, where they stood. */
    fun toKeep(shown: List<WidgetSpot>, before: List<WidgetSpot>?, offered: Set<WidgetKind>): List<WidgetSpot> =
        shown + (before ?: FIRST).filter { spot -> spot.kind !in offered && shown.none { it.kind == spot.kind } }

    /**
     * [spots] made good (kept by another version, or cells taken while a source was off): each kind once, in a size it may have,
     * inside the grid and on no other's cells; one in the way goes to the nearest free place; where there is none the
     * largest are made smaller; and where not even so, the last ones do not show.
     */
    fun repair(spots: List<WidgetSpot>): List<WidgetSpot> {
        var here = spots.distinctBy { it.kind }.map { it.copy(size = it.kind.fit(it.size)) }
        while (true) {
            val still = ArrayList<WidgetSpot>()
            val loose = ArrayList<WidgetSpot>()
            for (spot in here) if (inside(spot) && still.none { overlap(it, spot) }) still += spot else loose += spot
            pack(loose, still)?.let { return inOrder(it + still, here) }
            pack(here, emptyList())?.let { return inOrder(it, here) }
            here = smaller(here) ?: here.dropLast(1)
        }
    }

    /** [spots] with the largest of them a cell less, along its longer side; null where each is at its least. */
    private fun smaller(spots: List<WidgetSpot>): List<WidgetSpot>? {
        val large = spots.filter { less(it) != null }.maxByOrNull { it.size.cells } ?: return null
        return spots.map { if (it === large) less(it)!! else it }
    }

    /** [spot] a cell less, where it stands, along its longer side; null at its kind's least. */
    private fun less(spot: WidgetSpot): WidgetSpot? {
        val narrow = spot.copy(size = WidgetSize(spot.w - 1, spot.h)).takeIf { it.w >= spot.kind.least.w }
        val low = spot.copy(size = WidgetSize(spot.w, spot.h - 1)).takeIf { it.h >= spot.kind.least.h }
        // Never a tower while it may be a line: under two cells across last of all
        return if (spot.w > 2 && 2 * spot.w > spot.h) narrow ?: low else low ?: narrow
    }

    /**
     * [kind], carried from [from] (where it was in [base], the arrangement as it was lifted), one step [way]: the others
     * give way from where they were, and go back as it passes. Further that way where one step does not fit; null where
     * nothing does.
     */
    fun carry(base: List<WidgetSpot>, from: WidgetSpot, way: Way): List<WidgetSpot>? {
        val others = base.filter { it.kind != from.kind }
        for (step in 1 until COLUMNS) {
            val to = from.copy(x = from.x + way.dx * step, y = from.y + way.dy * step)
            if (!inside(to)) return null
            settle(to, others)?.let { return inOrder(it, base) }
        }
        return null
    }

    /**
     * [from] of [base] (the arrangement as it was taken up) one cell wider ([Way.RIGHT]), narrower ([Way.LEFT]), higher ([Way.DOWN])
     * or lower ([Way.UP]): from its right side and its foot, or from the others where it stands against the grid's edge, going back
     * where it came from. The others make room ([room]) from where they were, and are themselves again as it goes back. A larger
     * step where one does not fit; null at its least, at the grid's end and where nothing fits.
     */
    fun stretch(base: List<WidgetSpot>, from: WidgetSpot, way: Way): List<WidgetSpot>? {
        val was = base.firstOrNull { it.kind == from.kind } ?: return null
        val others = base.filter { it.kind != from.kind }
        for (step in 1 until COLUMNS) {
            val size = WidgetSize(from.w + way.dx * step, from.h + way.dy * step)
            if (size != from.kind.fit(size)) return null
            // Grown past the edge it comes in from it; lessened again, first what it took there
            val x = if (way.dx < 0) minOf(from.x + step, maxOf(was.x, from.x)) else minOf(from.x, COLUMNS - size.w)
            val y = if (way.dy < 0) minOf(from.y + step, maxOf(was.y, from.y)) else minOf(from.y, ROWS - size.h)
            room(WidgetSpot(from.kind, x, y, size), others)?.let { return inOrder(it, base) }
        }
        return null
    }

    /**
     * [to] in its place and [others] round it: moved aside where there is room for them as they are; else each it lies on gives up
     * the cells it takes; else they are made smaller, the largest first, until they all fit. Null where they never do.
     */
    private fun room(to: WidgetSpot, others: List<WidgetSpot>): List<WidgetSpot>? {
        settle(to, others)?.let { return it }
        val cut = others.map { if (overlap(it, to)) rest(it, to) else it }
        if (cut.none { it == null }) return cut.filterNotNull() + to
        var here = others.mapIndexed { index, spot -> cut[index] ?: spot }
        while (true) {
            settle(to, here)?.let { return it }
            here = smaller(here) ?: return null
        }
    }

    /** The largest part of [spot] that [to] leaves it, no smaller than its kind's least; null where none is. */
    private fun rest(spot: WidgetSpot, to: WidgetSpot): WidgetSpot? = listOf(
        spot.copy(size = WidgetSize(to.x - spot.x, spot.h)),
        spot.copy(x = to.x + to.w, size = WidgetSize(spot.x + spot.w - to.x - to.w, spot.h)),
        spot.copy(size = WidgetSize(spot.w, to.y - spot.y)),
        spot.copy(y = to.y + to.h, size = WidgetSize(spot.w, spot.y + spot.h - to.y - to.h)))
        .filter { it.w >= spot.kind.least.w && it.h >= spot.kind.least.h }.maxByOrNull { it.size.cells }

    /** [to] in [kind]'s place and size, or the nearest it may have. As they were where [to] is there already. */
    fun change(spots: List<WidgetSpot>, kind: WidgetKind, to: WidgetKind): List<WidgetSpot> = if (spots.any { it.kind == to }) spots
        else repair(spots.map { spot -> if (spot.kind != kind) spot else WidgetSpot(to, spot.x, spot.y, to.fit(spot.size)) })

    /**
     * [kind] added after the others: in its own size at the first free place that takes it, else smaller; with no place free for
     * its least, the largest of the others give up what it needs. Null where it is there already.
     */
    fun add(spots: List<WidgetSpot>, kind: WidgetKind): List<WidgetSpot>? {
        if (spots.any { it.kind == kind }) return null
        var here = spots
        while (true) {
            val taken = taken(here)
            var size: WidgetSpot? = WidgetSpot(kind, 0, 0)
            while (size != null) {
                val tried = size
                places(tried.size).firstOrNull { (x, y) -> mask(x, y, tried.size) and taken == 0 }?.let { (x, y) -> return here + tried.copy(x = x, y = y) }
                size = less(tried)
            }
            here = smaller(here) ?: return null
        }
    }

    /** [spot], taken off before, back: where it stood if that is free, else as [add] does. */
    fun back(spots: List<WidgetSpot>, spot: WidgetSpot): List<WidgetSpot>? = when {
        spots.any { it.kind == spot.kind } -> null
        spot.size == spot.kind.fit(spot.size) && inside(spot) && spots.none { overlap(it, spot) } -> spots + spot
        else -> add(spots, spot.kind)
    }

    fun remove(spots: List<WidgetSpot>, kind: WidgetKind): List<WidgetSpot> = spots.filter { it.kind != kind }

    /** The [offered] ones not among [spots]: what may be added. */
    fun left(spots: List<WidgetSpot>, offered: Set<WidgetKind>): List<WidgetKind> = offered.filter { kind -> spots.none { it.kind == kind } }

    /** The cells with nothing on them, from the top left. */
    fun free(spots: List<WidgetSpot>): List<WidgetCell> {
        val taken = taken(spots)
        return places(CELL).filter { (x, y) -> mask(x, y, CELL) and taken == 0 }.map { (x, y) -> WidgetCell(x, y) }
    }

    /**
     * Up from the plates, whose focused one's middle is over [column] (0 the first column's middle; under 0 at its left): the
     * nearest of the lower row, or of the upper one where that is empty.
     */
    fun above(spots: List<WidgetSpot>, column: Float): Int? {
        val foot = spots.maxOfOrNull { it.y + it.h } ?: return null
        return spots.indices.filter { spots[it].y + spots[it].h == foot }.minByOrNull { abs(spots[it].x + (spots[it].w - 1) / 2f - column) }
    }

    /** Down from the status corner, at the desktop's top right: the widget nearest it. */
    fun corner(spots: List<WidgetSpot>): Int? = spots.indices.minByOrNull { spots[it].y * COLUMNS + COLUMNS - (spots[it].x + spots[it].w) }

    /**
     * Where a press [way] goes from the box at [from] of [boxes]: the nearest that way, on the line one is walking ([lineX],
     * [lineY]: the column and the row kept as one goes through larger ones); one off that line only where there is no other. Null
     * at the grid's edge.
     */
    fun next(boxes: List<WidgetSpot>, from: Int, way: Way, lineX: Int, lineY: Int): Int? {
        val here = boxes[from]
        val across = way.dx != 0
        return boxes.indices.filter { it != from }.mapNotNull { index ->
            val box = boxes[index]
            val far = when (way) {
                Way.RIGHT -> box.x - (here.x + here.w)
                Way.LEFT -> here.x - (box.x + box.w)
                Way.DOWN -> box.y - (here.y + here.h)
                Way.UP -> here.y - (box.y + box.h)
            }
            if (far < 0) return@mapNotNull null
            val line = if (across) lineY else lineX
            val start = if (across) box.y else box.x
            val end = start + (if (across) box.h else box.w) - 1
            val off = maxOf(start - line, line - end, 0)
            val beside = if (across) box.y < here.y + here.h && here.y < box.y + box.h else box.x < here.x + here.w && here.x < box.x + box.w
            index to far * COLUMNS + off + if (beside) 0 else 100 + 16 * off
        }.minByOrNull { it.second }?.first
    }

    // ----- places ---------------------------------------------------------------------------------------------------------

    fun inside(box: WidgetSpot): Boolean = box.x >= 0 && box.y >= 0 && box.x + box.w <= COLUMNS && box.y + box.h <= ROWS

    fun overlap(a: WidgetSpot, b: WidgetSpot): Boolean = a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h

    /** [fixed] where it is and [others] round it: those it lies on give way alone, or all of them where that is not enough. */
    private fun settle(fixed: WidgetSpot, others: List<WidgetSpot>): List<WidgetSpot>? {
        val (loose, still) = others.partition { overlap(it, fixed) }
        return pack(loose, still + fixed)?.let { it + still + fixed } ?: pack(others, listOf(fixed))?.let { it + fixed }
    }

    private fun inOrder(spots: List<WidgetSpot>, order: List<WidgetSpot>) = spots.sortedBy { spot -> order.indexOfFirst { it.kind == spot.kind } }

    private fun mask(x: Int, y: Int, size: WidgetSize): Int {
        var bits = 0
        for (row in y until y + size.h) for (column in x until x + size.w) bits = bits or (1 shl (row * COLUMNS + column))
        return bits
    }

    private fun taken(spots: List<WidgetSpot>): Int = spots.fold(0) { all, spot -> all or mask(spot.x, spot.y, spot.size) }

    /** Every place a [size] fits in, from the top left, row by row. */
    private fun places(size: WidgetSize): List<Pair<Int, Int>> =
        (0..ROWS - size.h).flatMap { y -> (0..COLUMNS - size.w).map { x -> x to y } }

    /**
     * [loose] placed among [still], each as near to where it stands as there is room, moved the least in all; null where
     * they do not fit. The larger ones first, every way of placing them tried (a few at most), then the single cells.
     */
    private fun pack(loose: List<WidgetSpot>, still: List<WidgetSpot>): List<WidgetSpot>? {
        if (loose.isEmpty()) return emptyList()
        val taken = taken(still)
        if (Integer.bitCount(taken) + loose.sumOf { it.size.cells } > COLUMNS * ROWS) return null
        val order = loose.sortedByDescending { it.size.cells }
        val placed = arrayOfNulls<WidgetSpot>(order.size)
        var best: List<WidgetSpot>? = null
        var least = Int.MAX_VALUE
        var tries = 0
        fun place(index: Int, used: Int, cost: Int) {
            if (cost >= least || tries > if (best != null) MOST_TRIES else MOST_TRIES_ALL) return
            if (index == order.size) {
                least = cost
                best = placed.map { it!! }
                return
            }
            val spot = order[index]
            val near = places(spot.size).filter { (x, y) -> mask(x, y, spot.size) and used == 0 }
                .sortedBy { (x, y) -> abs(x - spot.x) + abs(y - spot.y) }
            // Single cells never get in each other's way: the nearest is enough
            for ((x, y) in if (spot.size == CELL) near.take(1) else near) {
                tries++
                placed[index] = spot.copy(x = x, y = y)
                place(index + 1, used or mask(x, y, spot.size), cost + abs(x - spot.x) + abs(y - spot.y))
            }
        }
        place(0, taken, 0)
        return best
    }

    /** How many places are tried: once there is a way, and before any. */
    private const val MOST_TRIES = 4000
    private const val MOST_TRIES_ALL = 40_000
    private val CELL = WidgetSize(1, 1)

    // ----- as it is kept --------------------------------------------------------------------------------------------------

    fun write(spots: List<WidgetSpot>): String = spots.joinToString(";") { "${it.kind.key}:${it.x},${it.y},${it.w}x${it.h}" }

    /**
     * What [write] wrote, whatever of it still reads, an older version's too, whose cells were four of these; null for nothing kept
     * (the first arrangement); empty where they took them all off.
     */
    fun read(kept: String?): List<WidgetSpot>? = kept?.split(';')?.mapNotNull { part ->
        val kind = WidgetKind.of(part.substringBefore(':')) ?: return@mapNotNull null
        val at = part.substringAfter(':', "").split(',')
        val x = at.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
        val y = at.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        val said = at.getOrNull(2)
        WidgetSize.ofOld(said)?.let { return@mapNotNull WidgetSpot(kind, 2 * x, 2 * y, it) }
        val w = said?.substringBefore('x')?.toIntOrNull()
        val h = said?.substringAfter('x', "")?.toIntOrNull()
        WidgetSpot(kind, x, y, if (w == null || h == null) kind.first else WidgetSize(w, h))
    }
}

/** The widgets there may be now; [alone]: on an Inicio without Jellyfin; [ask]: Gemini can answer. */
internal fun widgetsOffered(alone: Boolean, ask: Boolean): Set<WidgetKind> =
    WidgetLayout.offered(Source.entries.filterTo(HashSet()) { Sources.on(it) && !(alone && it == Source.JELLYFIN) }, ask && !alone)

/**
 * The household's arrangement as kept on the device (and in their move, dev/Move.kt): the desktop's hold on a widget and
 * Ajustes › Inicio change it. [version] tells what shows it to read it again.
 */
internal object WidgetStore {
    private const val FILE = "widgets"
    private const val SPOTS = "spots"
    private const val LAST = "last"
    private const val OFF = "off"

    var version by mutableIntStateOf(0)
        private set

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Ajustes › Inicio's «Widgets»: on until switched off. Off, none shows, and they all come back as they were laid out. */
    fun on(context: Context): Boolean = !prefs(context).getBoolean(OFF, false)

    fun setOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(OFF, !on).apply()
        version++
    }

    /** Whether [kind] is on the desktop, its source aside. */
    fun holds(context: Context, kind: WidgetKind): Boolean = on(context) &&
        (WidgetLayout.read(prefs(context).getString(SPOTS, null)) ?: WidgetLayout.FIRST).any { it.kind == kind }

    /** What the desktop shows: none while they are off. */
    fun shown(context: Context, offered: Set<WidgetKind>): List<WidgetSpot> = if (on(context)) laid(context, offered) else emptyList()

    /** As the household laid them out, on or off. */
    fun laid(context: Context, offered: Set<WidgetKind>): List<WidgetSpot> = WidgetLayout.shown(WidgetLayout.read(prefs(context).getString(SPOTS, null)), offered)

    /** [spots] as the household has just left them, with [offered] on now. */
    fun keep(context: Context, spots: List<WidgetSpot>, offered: Set<WidgetKind>) {
        val whole = WidgetLayout.toKeep(spots, WidgetLayout.read(prefs(context).getString(SPOTS, null)), offered)
        prefs(context).edit().putString(SPOTS, WidgetLayout.write(whole)).apply()
        version++
    }

    /** [spot] taken off [spots]: kept apart, for Ajustes › Inicio to bring it back. */
    fun remove(context: Context, spots: List<WidgetSpot>, spot: WidgetSpot, offered: Set<WidgetKind>) {
        prefs(context).edit().putString(LAST, WidgetLayout.write(listOf(spot))).apply()
        keep(context, WidgetLayout.remove(spots, spot.kind), offered)
    }

    /** The last one taken off, while it is not back and there is a cell for it; what the desktop is with it. */
    fun last(context: Context, spots: List<WidgetSpot>, offered: Set<WidgetKind>): Pair<WidgetKind, List<WidgetSpot>>? {
        val spot = WidgetLayout.read(prefs(context).getString(LAST, null))?.firstOrNull()?.takeIf { it.kind in offered } ?: return null
        return WidgetLayout.back(spots, spot)?.let { spot.kind to it }
    }

    /** The first arrangement again, on the desktop. */
    fun reset(context: Context) {
        prefs(context).edit().clear().apply()
        version++
    }
}
