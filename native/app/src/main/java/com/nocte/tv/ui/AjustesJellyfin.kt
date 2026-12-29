package com.nocte.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.jellyfin.Libraries
import com.nocte.tv.jellyfin.LibraryPrefs
import com.nocte.tv.jellyfin.Shelf
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A place of the menu by its name there (Películas, Series, Anime, Documentales). */
internal fun placeName(shelf: Shelf): Int = when (shelf) {
    Shelf.SERIES -> R.string.place_series
    Shelf.ANIME -> R.string.place_anime
    Shelf.DOCUMENTARIES -> R.string.place_documentaries
    else -> R.string.place_movies
}

/**
 * Ajustes › Tu Jellyfin (28 December 2026; until then the end of Ajustes › Inicio, where the household never found which
 * libraries feed Películas, to take one out of it): Bibliotecas de Jellyfin, every library of films and series, on until
 * switched off and gone everywhere while off; then Bibliotecas en Películas, en Series, en Anime and en Documentales, which
 * of them each place of the menu draws on, every one until taken out. [startAt]: the place whose grid asked for its choice
 * (its Bibliotecas pill), whose first row takes the focus as the pane is entered ([first]); else the pane's first row.
 * The libraries are the server's as last heard, asked again as the pane is composed.
 */
@Composable
fun JellyfinPanel(first: FocusRequester, startAt: Shelf? = null) {
    val context = LocalContext.current
    var libraries by remember { mutableStateOf(LibraryPrefs.known(context)) }
    var off by remember { mutableStateOf(LibraryPrefs.off(context)) }
    /** Each place's libraries taken out of it, by the place's key. */
    var placeOff by remember { mutableStateOf(Libraries.PLACES.associate { it.key to LibraryPrefs.placeOff(context, it) }) }
    LaunchedEffect(Unit) {
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        runCatching { withContext(Dispatchers.IO) { server.libraries() } }.getOrNull()?.let { libraries = it }
    }
    /** Where the focus goes in: the asked place's first library, where it has any; else the first library. */
    val firstPlace = startAt?.takeIf { place -> Libraries.forPlace(libraries, place, off).isNotEmpty() }
    PaneList {
        // None heard yet (no Jellyfin, or not answered): the sentence that says where it is added, a row to rest on
        if (libraries.isEmpty()) {
            PaneSection(stringResource(R.string.home_libraries), first = true)
            ValueSetting(stringResource(R.string.no_jellyfin), null, stringResource(R.string.no_jellyfin_line),
                Modifier.focusRequester(first))
            return@PaneList
        }
        // Bibliotecas de Jellyfin: every library of films and series, on until switched off, gone everywhere while off
        PaneSection(stringResource(R.string.home_libraries), first = true)
        val librariesNote = stringResource(R.string.home_libraries_note)
        libraries.forEachIndexed { index, library ->
            key(library.id) {
                SwitchSetting(library.shown, library.id !in off, librariesNote,
                    if (index == 0 && firstPlace == null) Modifier.focusRequester(first) else Modifier) {
                    LibraryPrefs.setOff(context, library.id, library.id !in off)
                    off = LibraryPrefs.off(context)
                }
            }
        }
        // Bibliotecas en Películas, en Series, en Anime, en Documentales (Kodyfin's): which libraries each of the menu's
        // grids draws on, every one until taken out, apart from the switches above
        val placeNote = stringResource(R.string.home_place_libraries_note)
        Libraries.PLACES.forEach { place ->
            val choices = Libraries.forPlace(libraries, place, off)
            if (choices.isEmpty()) return@forEach
            PaneSection(stringResource(R.string.home_place_libraries, stringResource(placeName(place))))
            choices.forEachIndexed { index, library ->
                key(place.key, library.id) {
                    val drawn = library.id !in (placeOff[place.key] ?: emptySet())
                    SwitchSetting(library.shown, drawn, placeNote,
                        if (index == 0 && place == firstPlace) Modifier.focusRequester(first) else Modifier) {
                        LibraryPrefs.setPlaceOff(context, place, library.id, drawn)
                        placeOff = Libraries.PLACES.associate { it.key to LibraryPrefs.placeOff(context, it) }
                    }
                }
            }
        }
    }
}
