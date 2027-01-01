package com.nocte.tv.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.R
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.setup.AppsOnly
import com.nocte.tv.ui.look.Icons

/**
 * The place a page was opened from: a title's page opened from Películas' grid is Películas', as Kodyfin
 * kept its place in every window.
 */
val LocalPlace = compositionLocalOf { Place.HOME }

/** Nocte's places: Buscar and Mi lista, the library's places, Ajustes (the dock's, the top bar's, a page's own). */
enum class Place(val icon: ImageVector, @StringRes val label: Int, val group: Int) {
    SEARCH(Icons.search, R.string.place_search, 0),
    MY_LIST(Icons.bookmark, R.string.place_my_list, 0),
    HOME(Icons.home, R.string.place_home, 1),
    MOVIES(Icons.film, R.string.place_movies, 1),
    SERIES(Icons.tv, R.string.place_series, 1),
    ANIME(Icons.anime, R.string.place_anime, 1),
    DOCUMENTARIES(Icons.globe, R.string.place_documentaries, 1),
    LIVE(Icons.live, R.string.place_live, 1),
    MUSIC(MusicIcons.note, R.string.place_music, 1),
    GAMES(Icons.game, R.string.place_games, 1),
    SETTINGS(Icons.gear, R.string.place_settings, 2)
}

/**
 * The places the dock holds, in order: Inicio first (the desktop itself, never a cell), then those whose source is on (Ajustes ›
 * Fuentes) in the household's order, less those they hid (Ajustes › Inicio's Dock: Sources); with the apps alone, those that
 * work without Jellyfin.
 */
internal fun dockPlaces(appsOnly: Boolean = false): List<Place> = Sources.dockPlaces(alone = AppsOnly.on || appsOnly)

/**
 * Whether Buscar has something to search: any source that is on, Jellyfin's titles or the channels, the music, the games and the
 * apps without them (Buscar en todo, 30 December 2026; until then it was Jellyfin's alone).
 */
internal fun searchOn(): Boolean = Source.entries.any { Sources.on(it) }
