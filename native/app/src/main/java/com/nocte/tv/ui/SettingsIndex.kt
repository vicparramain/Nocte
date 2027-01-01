package com.nocte.tv.ui

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.Edition
import com.nocte.tv.R
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Opening

/**
 * A setting as Buscar finds it: its [name], the [words] it also answers to (Spanish and English, a comma apart), the glyph
 * of its plate and its [section] of Ajustes. [row] is the label of the row the focus goes to, null for a whole section;
 * [page] one of Android's own pages ([SystemPages]), which opens at once, as from Panel rápido. [on]: whether what it
 * needs is there.
 */
internal class SettingEntry(val section: Section, val name: Int, val icon: ImageVector, val words: String, val row: Int? = name,
                            val page: Int? = null, val on: () -> Boolean = { true }) {
    val spoken: List<String> = words.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    /** Whether it is its section itself, which opens on the sections; else the section is entered. */
    val whole: Boolean get() = name == section.label
    val key: String get() = "${section.name}:$name"
}

/** Every setting Buscar finds: Ajustes' own sections, each whole, then the rows and the pages of the TV one looks for by name. */
internal object SettingsIndex {
    /** What each section answers to besides its name. A `when`, so a new section cannot be left out. */
    private fun wordsOf(section: Section): String = when (section) {
        Section.PLAYBACK -> "vídeo, idioma, reproductor, playback, player, language"
        Section.HOME -> "escritorio, dock, filas, home, desktop, rows"
        Section.SOURCES -> "origen, sources"
        Section.JELLYFIN -> "jellyfin, bibliotecas, libraries"
        Section.SERVICES -> "servicios, suscripciones, alquiler y compra, services, streaming"
        Section.TRAKT -> "trakt, historial, history"
        Section.LIVE -> "canales, tele en directo, tdt, live tv, channels"
        Section.APPS -> "aplicaciones, apps, applications"
        Section.LOOK -> "aspecto, apariencia, look, appearance"
        Section.REST -> "salvapantallas, apagar la tele, atenuar, temporizador, screensaver, sleep"
        // The household's own soundbar: its words are not even in the shared Nocte
        Section.SOUND -> if (Edition.SOUNDBAR) "sonos, barra de sonido, altavoz, soundbar, speaker" else ""
        Section.GAMES -> "emuladores, consolas, games, emulators"
        Section.PHONE -> "móvil, teléfono, código qr, mando en el móvil, phone, remote"
        Section.ANDROID -> "sistema, google tv, system"
        Section.SETUP -> "asistente, claves, setup, keys"
        Section.UPDATES -> "actualizar, versión, novedades, updates, version"
        Section.ABOUT -> "acerca, licencias, créditos, about, licences"
    }

    private fun jellyfin() = Sources.on(Source.JELLYFIN)
    private fun services() = Sources.on(Source.SERVICES)

    private val ROWS = listOf(
        // The TV's own, whose pages Android has (Panel rápido's Red opens the same one)
        SettingEntry(Section.ANDROID, R.string.find_wifi, Icons.wifi, "wifi, red, internet, conexión, network, ethernet", page = R.string.android_network),
        SettingEntry(Section.ANDROID, R.string.quick_bluetooth, Icons.bluetooth,
            "bluetooth, auriculares, cascos, emparejar, mando, headphones, pair", page = R.string.android_remotes),
        SettingEntry(Section.ANDROID, R.string.android_display_sound, Icons.tv,
            "brillo, imagen, resolución, hdr, sonido, brightness, display, sound", page = R.string.android_display_sound),
        SettingEntry(Section.ANDROID, R.string.android_energy, Icons.power, "energía, encendido, power, energy", page = R.string.android_energy),
        SettingEntry(Section.ANDROID, R.string.android_date, Icons.clock, "hora, reloj, zona horaria, date, time", page = R.string.android_date),
        SettingEntry(Section.ANDROID, R.string.android_about, Icons.info, "almacenamiento, espacio, storage, device",
            page = R.string.android_about),
        SettingEntry(Section.ANDROID, R.string.tv_restart, Icons.restart, "reiniciar, restart, reboot", on = { Edition.HOME }),
        SettingEntry(Section.ANDROID, R.string.cast_row, Icons.input, "cast, enviar a la tele, chromecast", on = { Edition.HOME }),
        SettingEntry(Section.ANDROID, R.string.keyboard_own, Icons.keyboard, "teclado, escribir, keyboard, type", on = { Edition.HOME }),
        SettingEntry(Section.ANDROID, R.string.home_button, Icons.home, "inicio, botón, mando, home, button, remote", on = { Edition.HOME_BUTTON }),
        // Reproducción's
        SettingEntry(Section.PLAYBACK, R.string.play_audio, Icons.audio, "audio, idioma, doblaje, language, dub"),
        SettingEntry(Section.PLAYBACK, R.string.play_subtitles, Icons.subs, "subtítulos, subs, subtitles, captions"),
        SettingEntry(Section.PLAYBACK, R.string.play_subtitle_look, Icons.subs, "letra, tamaño de los subtítulos, subtitles, font"),
        SettingEntry(Section.PLAYBACK, R.string.play_intro, Icons.skip, "intro, saltar, skip", on = ::jellyfin),
        SettingEntry(Section.PLAYBACK, R.string.player_next_episode, Icons.skip, "siguiente, automático, autoplay, next", on = ::jellyfin),
        SettingEntry(Section.PLAYBACK, R.string.play_filler, Icons.skip, "relleno, anime, filler", on = ::jellyfin),
        // Inicio's
        SettingEntry(Section.HOME, R.string.perfil_title, Icons.user, "perfil, gustos, profile, taste", on = ::jellyfin),
        SettingEntry(Section.HOME, R.string.weather_city_row, Icons.sun, "tiempo, clima, ciudad, weather, city"),
        SettingEntry(Section.HOME, R.string.home_dock_apps, Icons.grid, "dock, apps, cuántas, how many", on = ::services),
        SettingEntry(Section.HOME, R.string.home_widgets, Icons.layers, "widgets, escritorio, desktop"),
        SettingEntry(Section.HOME, R.string.home_services_continue, Icons.play, "seguir viendo, continue watching", on = ::services),
        SettingEntry(Section.HOME, R.string.home_less_motion, Icons.spark, "animaciones, movimiento, motion, animations"),
        SettingEntry(Section.HOME, R.string.home_opening, Icons.spark, "entrada, arranque, logo, opening, splash", on = { !Motion.less }),
        SettingEntry(Section.HOME, R.string.home_opening_sound, Icons.audio, "sonido, entrada, arranque, opening, sound",
            on = { !Motion.less && Opening.on }),
        SettingEntry(Section.HOME, R.string.home_sounds, Icons.audio, "sonidos, clic, teclas, sounds, click"),
        // Pantalla y aspecto's
        SettingEntry(Section.LOOK, R.string.look_variant, Icons.palette, "tema, oscuro, claro, noche, día, theme, dark, light", row = null),
        SettingEntry(Section.LOOK, R.string.look_accent, Icons.palette, "color, acento, accent, colour", row = null),
        SettingEntry(Section.LOOK, R.string.look_tint, Icons.palette, "tinte, tint"),
        SettingEntry(Section.LOOK, R.string.atmosphere_label, Icons.moon, "ambiente, lluvia, nieve, atmosphere, rain, snow"),
        // The rest
        SettingEntry(Section.REST, R.string.home_screensaver, Icons.moon, "salvapantallas, screensaver", row = null),
        SettingEntry(Section.REST, R.string.rest_off, Icons.power, "apagar, temporizador, turn off, sleep timer", row = null),
        SettingEntry(Section.LIVE, R.string.live_edit, Icons.live, "canales, ordenar, ocultar, channels"),
        SettingEntry(Section.LIVE, R.string.live_list_add, Icons.live, "iptv, m3u, listas, playlist"),
        SettingEntry(Section.LIVE, R.string.settings_live_guide, Icons.calendar, "guía, guide"),
        SettingEntry(Section.PHONE, R.string.phone_switch, Icons.phone, "móvil, qr, phone"),
        SettingEntry(Section.UPDATES, R.string.updates_check_now, Icons.update, "actualizar, update"),
        SettingEntry(Section.UPDATES, R.string.updates_notes, Icons.update, "novedades, what's new"),
        SettingEntry(Section.SETUP, R.string.setup_again, Icons.restart, "configurar, asistente, setup"),
    ) + if (!Edition.SOUNDBAR) emptyList() else listOf(
        SettingEntry(Section.SOUND, R.string.sound_night_auto, Icons.moon, "modo noche, night mode"),
        SettingEntry(Section.SOUND, R.string.sound_speech_auto, Icons.soundbar, "diálogos, voces, speech, dialogue"),
    )

    /** Every entry of this edition's, its sections first. */
    val ALL: List<SettingEntry> =
        Section.entries.map { SettingEntry(it, it.label, it.icon, wordsOf(it), row = null) }.plus(ROWS).filter { it.section.inEdition }

    /** Those there are now: a source switched off takes its section's with it, as it takes the section off Ajustes. */
    fun shown(): List<SettingEntry> = ALL.filter { it.section.shown() && it.on() }

    /** The Android page [entry] opens on this TV; null for Nocte's own settings, and where the TV has no such page. */
    fun pageOf(context: Context, entry: SettingEntry) = SystemPages.PAGES.firstOrNull { it.label == entry.page }
        ?.let { SystemPages.intent(context, it) }
}
