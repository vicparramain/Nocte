package com.nocte.tv.ui.look

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.R
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.SkyKind
import com.nocte.tv.weather.Weather
import java.time.LocalDate
import java.time.MonthDay

/*
 * Nocte's Ambiente (28 December 2026): a quiet light at night over the artwork, and what it catches as it falls or drifts
 * (rain, snow, embers, specks, leaves, sparks, petals), behind every word and every piece of glass. This file says which
 * the household chose and what it draws now; AtmosphereLayer.kt draws it.
 */

/**
 * The household's choices in Ajustes › Pantalla y aspecto › Ambiente, in its grid's order, four to a line: each its name
 * and the line the bar says while its chip has the focus. Kept on the device by their names.
 */
enum class AtmosphereMode(val label: Int, val note: Int) {
    OFF(R.string.atmosphere_off, R.string.atmosphere_off_note),
    /** The default: what the weather beside the clock has. */
    WEATHER(R.string.atmosphere_weather, R.string.atmosphere_weather_note),
    SPECIAL_DAYS(R.string.atmosphere_special, R.string.atmosphere_special_note),
    CHRISTMAS(R.string.atmosphere_christmas, R.string.atmosphere_christmas_note),
    STORM(R.string.atmosphere_storm, R.string.atmosphere_storm_note),
    COSY(R.string.atmosphere_cosy, R.string.atmosphere_cosy_note),
    CINEMA(R.string.atmosphere_cinema, R.string.atmosphere_cinema_note),
    AUTUMN(R.string.atmosphere_autumn, R.string.atmosphere_autumn_note),
}

/** What lies over the artwork now, and its name in a sentence (Ajustes' «Ahora: lluvia»). Its light: AtmosphereLayer's moods. */
enum class AtmosphereEffect(val label: Int) {
    NONE(R.string.atmosphere_now_none),
    /** Rain falling through a cold lamp's light. */
    RAIN(R.string.atmosphere_now_rain),
    /** Snow drifting down in the moon's light, near flakes larger and quicker than far ones. */
    SNOW(R.string.atmosphere_now_snow),
    /** Heavier rain, and now and then the sky lit from behind the clouds. */
    STORM(R.string.atmosphere_now_storm),
    /** A fire's glow breathing at the foot, its embers rising and cooling. */
    COSY(R.string.atmosphere_now_cosy),
    /** Specks of dust that show only in a shaft of light. */
    CINEMA(R.string.atmosphere_now_cinema),
    /** Leaves tumbling down in a street lamp's warm light. */
    AUTUMN(R.string.atmosphere_now_autumn),
    /** Golden sparks rising and twinkling, and far blooms of fireworks. */
    NEW_YEAR(R.string.atmosphere_now_new_year),
    /** Cherry petals turning as they fall. */
    SAKURA(R.string.atmosphere_now_sakura),
}

/**
 * The household's Ambiente ([mode], kept on the device) and what it draws now ([effect]): Según el tiempo, the default,
 * follows the weather beside the clock ([weather]); Días especiales the calendar ([seasonal]); each other one the same all
 * year. Menos animaciones, or Android's animations turned off ([systemAnimations]), keeps it off.
 */
object Atmosphere {
    private const val FILE = "atmosphere"
    private const val MODE = "mode"

    private var mode by mutableStateOf(AtmosphereMode.WEATHER)
    private var loaded = false

    /** What Inicio's layer draws now, NONE when nothing: a glass piece may frost while it snows ([snowRim]). */
    var drawn by mutableStateOf(AtmosphereEffect.NONE)
        internal set

    /** The shots' effect in place of the household's, drawn still from [standInSeed]; null on the TV. */
    var standIn by mutableStateOf<AtmosphereEffect?>(null)
        private set
    var standInSeed = 7L
        private set

    /** The choice, read from the device the first time (Según el tiempo where none was ever made). */
    fun mode(context: Context): AtmosphereMode {
        if (!loaded) {
            loaded = true
            mode = modeOf(prefs(context).getString(MODE, null))
        }
        return mode
    }

    /** Ajustes' choice, kept on the device: Inicio follows it at once. */
    fun choose(context: Context, chosen: AtmosphereMode) {
        loaded = true
        mode = chosen
        prefs(context).edit().putString(MODE, chosen.name).apply()
    }

    /** A kept choice by its name: Según el tiempo for none, or for a name this version does not know. */
    fun modeOf(saved: String?): AtmosphereMode = AtmosphereMode.entries.firstOrNull { it.name == saved } ?: AtmosphereMode.WEATHER

    /** What [mode] draws on [date] under [sky] (the clock's, null without a recent forecast) at [now], Unix seconds. */
    fun effect(mode: AtmosphereMode, sky: Sky?, now: Long, date: LocalDate): AtmosphereEffect = when (mode) {
        AtmosphereMode.OFF -> AtmosphereEffect.NONE
        AtmosphereMode.WEATHER -> sky?.let { weather(it.code, it.day(now)) } ?: AtmosphereEffect.NONE
        AtmosphereMode.SPECIAL_DAYS -> seasonal(date)
        AtmosphereMode.CHRISTMAS -> AtmosphereEffect.SNOW
        AtmosphereMode.STORM -> AtmosphereEffect.STORM
        AtmosphereMode.COSY -> AtmosphereEffect.COSY
        AtmosphereMode.CINEMA -> AtmosphereEffect.CINEMA
        AtmosphereMode.AUTUMN -> AtmosphereEffect.AUTUMN
    }

    /**
     * Según el tiempo, by the sky the clock shows ([Weather.kindOf] of Open-Meteo's [code]): a thunderstorm, snow, or any
     * rain or drizzle as it is; fog, and every other night, the specks in a shaft of light; a dry day nothing.
     */
    fun weather(code: Int, day: Boolean): AtmosphereEffect = when (Weather.kindOf(code)) {
        SkyKind.THUNDERSTORM -> AtmosphereEffect.STORM
        SkyKind.SNOW -> AtmosphereEffect.SNOW
        SkyKind.DRIZZLE, SkyKind.RAIN, SkyKind.HEAVY_RAIN -> AtmosphereEffect.RAIN
        SkyKind.FOG -> AtmosphereEffect.CINEMA
        else -> if (day) AtmosphereEffect.NONE else AtmosphereEffect.CINEMA
    }

    /** Días especiales: the first of [CALENDAR]'s spans [date] falls in, nothing outside them. */
    fun seasonal(date: LocalDate): AtmosphereEffect {
        val day = MonthDay.from(date)
        return CALENDAR.firstOrNull { it.holds(day) }?.effect ?: AtmosphereEffect.NONE
    }

    /** A span of the year, [from] to [to] both kept, across New Year where [to] comes before [from]. */
    private class Span(val from: MonthDay, val to: MonthDay, val effect: AtmosphereEffect) {
        fun holds(day: MonthDay) = if (from <= to) day in from..to else day >= from || day <= to
    }

    /**
     * Sparks from New Year's Eve to 2 January; snow the rest of December and on to Reyes, Spain's last day of Christmas;
     * leaves from October to mid-November; cherry blossom from 20 March to 10 May.
     */
    private val CALENDAR = listOf(
        Span(MonthDay.of(12, 31), MonthDay.of(1, 2), AtmosphereEffect.NEW_YEAR),
        Span(MonthDay.of(12, 1), MonthDay.of(1, 6), AtmosphereEffect.SNOW),
        Span(MonthDay.of(10, 1), MonthDay.of(11, 15), AtmosphereEffect.AUTUMN),
        Span(MonthDay.of(3, 20), MonthDay.of(5, 10), AtmosphereEffect.SAKURA),
    )

    /** Whether Android lets things move: not with its animations off (Accesibilidad's Quitar animaciones sets their scale to 0). */
    fun systemAnimations(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > .01f
    }.getOrDefault(true)

    /** The shots: [effect] drawn still from [seed]'s specks, whatever the household chose and the weather. */
    internal fun standIn(effect: AtmosphereEffect?, seed: Long = 7L) {
        standInSeed = seed
        standIn = effect
    }

    /**
     * The shots, before each run: nothing chosen, as on a fresh install, and nothing drawn unless a screen stands an effect
     * in, so no screen's shots depend on the weather an earlier one left.
     */
    internal fun forget() {
        loaded = false
        mode = AtmosphereMode.WEATHER
        standIn = AtmosphereEffect.NONE
        drawn = AtmosphereEffect.NONE
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
