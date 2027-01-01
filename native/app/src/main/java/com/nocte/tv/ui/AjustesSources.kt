package com.nocte.tv.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nocte.tv.R
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.dev.ConfigStore
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection

/** A source's name, as Ajustes › Fuentes and the wizard's Fuentes list it. */
@StringRes
internal fun labelOf(source: Source): Int = when (source) {
    Source.JELLYFIN -> R.string.source_jellyfin
    Source.LIVE -> R.string.source_live
    Source.MUSIC -> R.string.source_music
    Source.GAMES -> R.string.source_games
    Source.SERVICES -> R.string.source_services
}

/** What a source brings, in the bar while its row has the focus. */
@StringRes
internal fun noteOf(source: Source): Int = when (source) {
    Source.JELLYFIN -> R.string.source_jellyfin_note
    Source.LIVE -> R.string.source_live_note
    Source.MUSIC -> R.string.source_music_note
    Source.GAMES -> R.string.source_games_note
    Source.SERVICES -> R.string.source_services_note
}

/** The sources this Nocte has ([Source.inEdition]), in their order. */
internal val EDITION_SOURCES: List<Source> = Source.entries.filter { it.inEdition }

/**
 * What the sources on but Jellyfin bring, in a sentence («la tele en directo, tu música y tus apps»): Listo's without
 * Jellyfin. Null with none on.
 */
@Composable
internal fun sourcesPhrase(): String? {
    val phrases = EDITION_SOURCES.filter { it != Source.JELLYFIN && Sources.on(it) }.map { source ->
        stringResource(when (source) {
            Source.LIVE -> R.string.source_live_phrase
            Source.MUSIC -> R.string.source_music_phrase
            Source.GAMES -> R.string.source_games_phrase
            else -> R.string.source_services_phrase
        })
    }
    return when (phrases.size) {
        0 -> null
        1 -> phrases.single()
        else -> stringResource(R.string.and_list, phrases.dropLast(1).joinToString(", "), phrases.last())
    }
}

/**
 * The sources as switches (Ajustes › Fuentes and the wizard's Fuentes): each its name, what it brings in the bar, and OK
 * turning it on or off at once, the bar saying so ([Sources.set]: its places on the rail, its rows on Inicio and its
 * results in Buscar come and go with it). Tu Jellyfin on but not yet connected says where it is connected ([unset]). [first]
 * the first row.
 */
@Composable
internal fun SourceSwitches(first: FocusRequester?, unset: Int = R.string.source_jellyfin_unset) {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    val off = Sources.off
    val connected = remember { ConfigStore.load(context) != null }
    EDITION_SOURCES.forEachIndexed { index, source ->
        val on = source !in off
        val note = if (source == Source.JELLYFIN && on && !connected) stringResource(unset)
            else stringResource(noteOf(source))
        SwitchSetting(stringResource(labelOf(source)), on, note,
            if (index == 0 && first != null) Modifier.focusRequester(first) else Modifier) {
            Sources.set(context, source, !on)
            bar.say(context.getString(if (on) R.string.sources_said_off else R.string.sources_said_on,
                context.getString(labelOf(source))))
        }
    }
}

/**
 * Ajustes › Fuentes (native/docs/roadmap.md, step 3): what Nocte brings, a switch a source, how many are on in the
 * group's heading. A source off leaves the rail, Inicio and Buscar at once, and its sections leave Ajustes' rail (Tu
 * Jellyfin and Trakt with Jellyfin, Mis servicios and Aplicaciones with the apps, Juegos with the games).
 */
@Composable
internal fun SourcesPanel(first: FocusRequester) {
    val off = Sources.off
    PaneList {
        PaneSection(stringResource(R.string.sources_group),
            stringResource(R.string.sources_count, EDITION_SOURCES.count { it !in off }, EDITION_SOURCES.size), first = true)
        SourceSwitches(first)
    }
}
