package com.nocte.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nocte.tv.R
import com.nocte.tv.ui.look.Atmosphere
import com.nocte.tv.ui.look.AtmosphereEffect
import com.nocte.tv.ui.look.AtmosphereMode
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.WarmFrom
import com.nocte.tv.ui.look.Warmth
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.LocalDate

/**
 * Pantalla y aspecto's Ambiente: a row whose eight atmospheres Left and Right step through in place ([ChoiceSetting]),
 * Inicio following each at once and the bar saying so. The bar tells what the one in use draws (Según el tiempo and Días
 * especiales, what they draw now) and what keeps it off (Menos animaciones, Android's animations).
 */
@Composable
internal fun AtmosphereChoice() {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    val chosen = Atmosphere.mode(context)
    val less = Motion.less
    val system = remember { Atmosphere.systemAnimations(context) }
    // What the weather beside the clock and today's date draw now (the shots' stand-in where they hold one)
    val epoch = System.currentTimeMillis() / 1000
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch)
    val today = LocalDate.now()
    val off = when {
        less -> stringResource(R.string.atmosphere_less_motion_note)
        !system -> stringResource(R.string.atmosphere_system_note)
        else -> null
    }
    val now: AtmosphereEffect? = when (chosen) {
        AtmosphereMode.WEATHER -> Atmosphere.standIn?.takeIf { it != AtmosphereEffect.NONE }
            ?: Atmosphere.effect(chosen, sky, epoch, today)
        AtmosphereMode.SPECIAL_DAYS -> Atmosphere.effect(chosen, sky, epoch, today)
        else -> null
    }
    val note = if (now != null) stringResource(chosen.note, stringResource(now.label)) else stringResource(chosen.note)
    val options = AtmosphereMode.entries.map { it to stringResource(it.label) }
    val names = options.toMap()
    ChoiceSetting(stringResource(R.string.atmosphere_label), options, chosen, if (off != null) "$note $off" else note) { mode ->
        Atmosphere.choose(context, mode)
        bar.say(context.getString(R.string.atmosphere_said, names.getValue(mode)))
    }
}

/** Noche cálida (ui/look/Warmth.kt): when it begins, if ever. */
@Composable
internal fun WarmChoice() {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    remember { Warmth.load(context) }
    val names = mapOf(WarmFrom.NEVER to stringResource(R.string.warm_never), WarmFrom.DUSK to stringResource(R.string.warm_dusk)) +
        WarmFrom.entries.filter { it.hour != null }.associateWith { stringResource(R.string.warm_from, it.hour!!) }
    val title = stringResource(R.string.warm_title)
    ChoiceSetting(title, WarmFrom.entries.map { it to names.getValue(it) }, Warmth.from, stringResource(R.string.warm_note)) {
        Warmth.set(context, it)
        bar.say(title + SEPARATOR + names.getValue(it))
    }
}
