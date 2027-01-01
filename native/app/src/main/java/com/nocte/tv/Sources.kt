package com.nocte.tv

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.jellyfin.InicioRows
import com.nocte.tv.ui.Place

/**
 * What Nocte draws from, each chosen by the household (native/docs/roadmap.md, step 3): their Jellyfin, live TV (Directo),
 * Música, Juegos and the services, the TV's apps. Each is on until switched off, in the first-run wizard's Fuentes or in
 * Ajustes › Fuentes, and only where this edition has it ([inEdition]: both editions have every source since the third one
 * retired on 29 December 2026). A source off takes its places off the dock, its rows off Inicio and its results out of
 * Buscar, and its keepers stop asking for anything.
 */
enum class Source(val key: String, val inEdition: Boolean = true) {
    JELLYFIN("jellyfin"),
    LIVE("live"),
    MUSIC("music"),
    GAMES("games"),
    /** The household's services and the TV's apps: Aplicaciones, Seguir viendo's cards, their titles, Recomendado en YouTube. */
    SERVICES("services"),
}

/**
 * The sources switched off, and the dock's places as the household hid and ordered them (Ajustes › Inicio's Dock), kept
 * in the app's own storage (the move's "sources" part, dev/Move.kt). States, so the dock, Inicio and Ajustes follow a
 * switch at once; read once, as Nocte starts ([load]), and by any thread after. The pure rules are [placeOn], [rowOn] and
 * [dockPlaces] (SourcesTest).
 */
object Sources {
    const val FILE = "sources"
    private const val OFF = "off"
    private const val RAIL_HIDDEN = "rail_hidden"
    private const val RAIL_ORDER = "rail_order"

    /** The dock's places that may be hidden and moved: every middle place but Inicio, which leads them. */
    val MOVABLE: List<Place> = Place.entries.filter { it.group == 1 && it != Place.HOME }

    /** The apps on Inicio's dock ([com.nocte.tv.ui.InicioPrefs.APPS_ROW]), the services' own. */
    private const val APPS_ROW = "dock_apps"

    var off by mutableStateOf<Set<Source>>(emptySet())
        private set
    var hiddenPlaces by mutableStateOf<Set<Place>>(emptySet())
        private set
    var placeOrder by mutableStateOf<List<Place>>(emptyList())
        private set
    /** One more each time a source is switched: what lists by them (Inicio's rows) lists again. */
    var version by mutableIntStateOf(0)
        private set

    @Volatile
    private var loaded = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** What is kept, read once. */
    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = prefs(context)
            off = decodeSources(prefs.getString(OFF, null))
            hiddenPlaces = decodePlaces(prefs.getString(RAIL_HIDDEN, null)).toSet()
            placeOrder = decodePlaces(prefs.getString(RAIL_ORDER, null))
            loaded = true
        }
    }

    /** Whether [source] is on: in this edition, and not switched off. */
    fun on(source: Source): Boolean = source.inEdition && source !in off

    fun on(context: Context, source: Source): Boolean {
        load(context)
        return on(source)
    }

    /** [source] switched [on] or off, kept at once. */
    fun set(context: Context, source: Source, on: Boolean) {
        load(context)
        val next = if (on) off - source else off + source
        if (next == off) return
        off = next
        prefs(context).edit().putString(OFF, encodeSources(next)).apply()
        version++
        Out.i("sources: ${source.key} ${if (on) "on" else "off"}")
    }

    /** The dock's place [place] hidden or shown (Ajustes › Inicio's Dock). */
    fun setPlaceHidden(context: Context, place: Place, hidden: Boolean) {
        load(context)
        val next = if (hidden) hiddenPlaces + place else hiddenPlaces - place
        if (next == hiddenPlaces) return
        hiddenPlaces = next
        prefs(context).edit().putString(RAIL_HIDDEN, MOVABLE.filter { it in next }.joinToString(",") { it.name }).apply()
    }

    /** The dock's places in the order Mover left them. */
    fun setPlaceOrder(context: Context, order: List<Place>) {
        load(context)
        val next = order.filter { it in MOVABLE }.distinct()
        if (next == placeOrder) return
        placeOrder = next
        prefs(context).edit().putString(RAIL_ORDER, next.joinToString(",") { it.name }).apply()
    }

    /** The dock's movable places in the household's order: those they ordered as they left them, a place new since after them. */
    fun ordered(order: List<Place>): List<Place> = order.filter { it in MOVABLE }.distinct() + MOVABLE.filter { it !in order }

    /** The source a place of the dock shows, null for those of every Nocte (Inicio, Buscar, Mi lista, Ajustes). */
    fun sourceOf(place: Place): Source? = when (place) {
        Place.MOVIES, Place.SERIES, Place.ANIME, Place.DOCUMENTARIES -> Source.JELLYFIN
        Place.LIVE -> Source.LIVE
        Place.MUSIC -> Source.MUSIC
        Place.GAMES -> Source.GAMES
        Place.SEARCH, Place.MY_LIST, Place.HOME, Place.SETTINGS -> null
    }

    /**
     * The source an Inicio row comes from, by its key (a day's several rows by the part before the colon); null for Seguir
     * viendo, which holds both Jellyfin's titles and the services' cards, each gated where it is read.
     */
    fun sourceOfRow(key: String): Source? = when (key.substringBefore(':')) {
        InicioRows.CONTINUE -> null
        InicioRows.LIVE -> Source.LIVE
        InicioRows.LISTENING -> Source.MUSIC
        InicioRows.GAMES -> Source.GAMES
        InicioRows.YOUTUBE, APPS_ROW -> Source.SERVICES
        else -> Source.JELLYFIN
    }

    /** Whether [place] shows with [off] switched off. */
    fun placeOn(place: Place, off: Set<Source>): Boolean = sourceOf(place)?.let { it.inEdition && it !in off } ?: true

    /** Whether the row [key] shows with [off] switched off. */
    fun rowOn(key: String, off: Set<Source>): Boolean = sourceOfRow(key)?.let { it.inEdition && it !in off } ?: true

    fun placeOn(place: Place): Boolean = placeOn(place, off)

    fun rowOn(key: String): Boolean = rowOn(key, off)

    /**
     * The dock's middle: Inicio first, then the places whose source is on in the household's [order], those they [hidden]
     * left out; with [alone] (Nocte without Jellyfin for now: setup/AppsOnly, a Jellyfin away), Jellyfin's left out too.
     */
    fun dockPlaces(off: Set<Source>, hidden: Set<Place>, order: List<Place>, alone: Boolean = false): List<Place> {
        val gone = if (alone) off + Source.JELLYFIN else off
        return listOf(Place.HOME) + ordered(order).filter { it !in hidden && placeOn(it, gone) }
    }

    /** The dock's middle as now. */
    fun dockPlaces(alone: Boolean = false): List<Place> = dockPlaces(off, hiddenPlaces, placeOrder, alone)

    /** As kept: the sources' keys, in their order. */
    fun encodeSources(sources: Set<Source>): String = Source.entries.filter { it in sources }.joinToString(",") { it.key }

    fun decodeSources(text: String?): Set<Source> {
        val keys = text.orEmpty().split(',').map { it.trim() }.toSet()
        return Source.entries.filter { it.key in keys }.toSet()
    }

    private fun decodePlaces(text: String?): List<Place> =
        text.orEmpty().split(',').mapNotNull { name -> MOVABLE.firstOrNull { it.name == name.trim() } }.distinct()

    /** The shots' and the tests' household: what is off and the dock as given, never kept. */
    fun standIn(off: Set<Source> = emptySet(), hidden: Set<Place> = emptySet(), order: List<Place> = emptyList()) {
        this.off = off
        hiddenPlaces = hidden
        placeOrder = order
        loaded = true
        version++
    }
}
