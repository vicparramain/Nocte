package com.nocte.tv.setup

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.Out
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.dev.ConfigStore
import com.nocte.tv.jellyfin.InicioRows
import com.nocte.tv.jellyfin.Row
import com.nocte.tv.jellyfin.RowShape
import com.nocte.tv.ui.Place

/**
 * Ahora no, on the first-run wizard's Bienvenida (asked for on 9 December 2026): Nocte without Jellyfin, for
 * a day the household's Jellyfin cannot be reached. Inicio shows the apps and what needs no Jellyfin (its own rows of
 * channels, music and games when they have something, the clock and the weather), the rail only the places that work
 * without it, and nothing asks a server, as there is none. Kept on the device: Nocte starts on that Inicio, not the
 * wizard, until a config is saved (Ajustes › Configuración's Volver a configurar runs the wizard; the computer's config
 * counts too). The log says the state alone.
 */
object AppsOnly {
    private const val FILE = "apps_only"
    private const val CHOSEN = "chosen"

    /** The rail's places that work without Jellyfin: Inicio, En directo, Música, Juegos and Ajustes. */
    val PLACES: Set<Place> = setOf(Place.HOME, Place.LIVE, Place.MUSIC, Place.GAMES, Place.SETTINGS)

    /**
     * Inicio without Jellyfin's rows, in their first order (native/docs/roadmap.md, step 3): the household's channels, the
     * services' Seguir viendo, Seguir escuchando and Seguir jugando (the desktop's plates but the first: ui/Escritorio.kt).
     */
    val ROWS: List<String> = listOf(InicioRows.LIVE, InicioRows.CONTINUE, InicioRows.LISTENING, InicioRows.GAMES)

    /** Those rows' names, in the household's words (the strings'). */
    data class Titles(val channels: String, val resume: String, val listening: String, val games: String)

    /** Whether Nocte runs without Jellyfin now: a state, so the rail and Inicio follow it at once. */
    var on by mutableStateOf(false)
        private set

    /** Read as Nocte starts: Ahora no chosen and still no config. A config saved since ends it. */
    fun load(context: Context): Boolean {
        val chosen = prefs(context).getBoolean(CHOSEN, false)
        val alone = chosen && ConfigStore.load(context) == null
        if (chosen && !alone) end(context)
        on = alone
        return alone
    }

    /** Bienvenida's Ahora no: Inicio with the apps alone, from now on until a config is saved. */
    fun choose(context: Context) {
        prefs(context).edit().putBoolean(CHOSEN, true).apply()
        on = true
        Out.i("setup: ahora no, the apps alone")
    }

    /** A config saved (the wizard's sign-in, the computer's): Nocte is Jellyfin's again. */
    fun end(context: Context) {
        val prefs = prefs(context)
        if (!on && !prefs.contains(CHOSEN)) return
        prefs.edit().remove(CHOSEN).apply()
        if (on) Out.i("setup: Jellyfin again, ahora no ended")
        on = false
    }

    /** [all] as the rail shows them: without Jellyfin's places while [alone]. */
    fun places(all: List<Place>, alone: Boolean): List<Place> = if (!alone) all else all.filter { it in PLACES }

    /**
     * Inicio's rows without Jellyfin: Tus canales, Seguir viendo (the services' cards alone), Seguir
     * escuchando and Seguir jugando, each of a source that is on ([off]: Sources) and unless hidden in Ajustes ([hidden]),
     * each waiting to be filled by Inicio itself (taking no room while it has nothing), as Server.inicio makes them: the
     * channels' and the games' cards landscape, the music's square covers; Seguir viendo always there, filled as the TV's
     * listings come (TvRows).
     */
    fun rows(titles: Titles, hidden: Set<String>, off: Set<Source> = emptySet()): List<Row> = listOf(
        Row(InicioRows.LIVE, titles.channels, RowShape.LANDSCAPE, emptyList(), pending = true),
        Row(InicioRows.CONTINUE, titles.resume, RowShape.LANDSCAPE, emptyList()),
        Row(InicioRows.LISTENING, titles.listening, RowShape.COVER, emptyList(), pending = true),
        Row(InicioRows.GAMES, titles.games, RowShape.LANDSCAPE, emptyList(), pending = true),
    ).filter { !InicioRows.nowhere(it.key, hidden) && Sources.rowOn(it.key, off) }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
