package com.nocte.tv.ui

import android.content.Context
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nocte.tv.R
import com.nocte.tv.dream.DreamScene
import com.nocte.tv.dream.RestScene
import com.nocte.tv.dream.RestTimes
import com.nocte.tv.dream.TvRest
import com.nocte.tv.ui.look.ChoiceLine
import com.nocte.tv.ui.look.ChoiceWord
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import com.nocte.tv.ui.look.SettingCard
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.helps

/**
 * Ajustes › Reposo, in Esta tele: when the screen dims and when the TV turns off after a while without a key (the
 * household, 13 December 2026: «me gustaría poder gestionar cuándo se apaga la tele después de inactividad»), each a row
 * whose times sit in it (Nocte's inline choices), the TV's own time after the row's name where it is none of them:
 * - Salvapantallas: the scene chosen, whose Ver ahora shows it over Ajustes as the TV will ([onReposo], with the row);
 * - Escena: Carátulas (Inicio en reposo, the default) or Eclipse (dream/Eclipse.kt); for Eclipse, Efectos del tiempo, its
 *   snow, rain, petals, leaves, fireflies and motes (Sí by default);
 * - Atenuar tras: 5, 10, 15 or 30 minutes, or Nunca (dream/Rest.kt: Settings.System's screen_off_timeout);
 * - Apagar la tele tras: 15 or 30 minutes, 1, 2 or 4 hours, or Nunca (Settings.Secure's sleep_timeout, through the music's
 *   hold: chosen while music plays, it is the value the hold puts back);
 * - a card of what else decides it: music keeps the TV on, Android asks after hours without a key (attentive_timeout),
 *   and times under which the TV turns off before it dims.
 * The values are read from the TV as the pane opens and again after each choice; OK on a time writes it and the bar says
 * so. Without WRITE_SECURE_SETTINGS (a TV the computer never paired) the rows show the TV's values and the bar says why OK
 * changes nothing. Up and Down go from a row to the next row's chosen time and back, as Aspecto de los subtítulos' rows.
 */
@Composable
internal fun RestPanel(first: FocusRequester, onReposo: (FocusRequester) -> Unit) {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    var state by remember { mutableStateOf(TvRest.read(context)) }
    val may = remember { TvRest.mayWrite(context) }
    val reposoRow = remember { FocusRequester() }
    val sceneEntry = remember { FocusRequester() }
    val dimEntry = remember { FocusRequester() }
    val offEntry = remember { FocusRequester() }
    val hint = stringResource(R.string.settings_hint_row)
    val dim = state.dim
    val off = state.off
    val asks = RestTimes.asksAt(state)
    remember { DreamScene.load(context) }
    val scene = DreamScene.scene
    val eclipse = scene == RestScene.ECLIPSE

    /** OK on a time: the TV's setting written (nothing where it is the TV's already), and the bar says what it does now. */
    fun pick(choice: Long, now: Long?, write: (Context, Long) -> Boolean, said: String) {
        when {
            choice == now -> bar.say(said)
            !may -> bar.say(context.getString(R.string.rest_refused), long = true)
            write(context, choice) -> {
                state = TvRest.read(context)
                bar.say(said)
            }
            else -> bar.say(context.getString(R.string.rest_failed), long = true)
        }
    }

    PaneList {
        // The screensaver in its scene: Ver ahora
        PaneSection(stringResource(R.string.home_screensaver), first = true)
        ValueSetting(stringResource(if (eclipse) R.string.rest_scene_eclipse else R.string.home_screensaver_row),
            stringResource(R.string.home_screensaver_now),
            stringResource(if (eclipse) R.string.rest_eclipse_note else R.string.home_screensaver_note), Modifier
                .focusRequester(reposoRow)
                .focusRequester(first)) {
            onReposo(reposoRow)
        }
        // Escena: Carátulas or Eclipse
        val sceneHelp = stringResource(R.string.rest_scene_note)
        ChoiceLine(stringResource(R.string.rest_scene), entry = sceneEntry) {
            RestScene.entries.forEach { choice ->
                ChoiceWord(stringResource(sceneName(choice)), choice == scene, onClick = {
                        DreamScene.choose(context, choice)
                        bar.say(context.getString(R.string.rest_said_scene, context.getString(sceneName(choice))))
                    },
                    modifier = Modifier
                        .then(if (choice == scene) Modifier.focusRequester(sceneEntry) else Modifier)
                        .helps(sceneHelp, hint))
            }
        }
        // Eclipse's weather effects: its particles, or the scene without them (a switch's row, as every on/off one)
        if (eclipse) {
            val effects = DreamScene.effects
            SwitchSetting(stringResource(R.string.rest_effects), effects, stringResource(R.string.rest_effects_note)) {
                DreamScene.showEffects(context, !effects)
            }
        }
        // The screensaver's own rows follow Ver ahora: the times' lines under them take the focus on their kept time from
        // wherever it comes (ChoiceLine's entry), so a row added here needs no link to them
        // Atenuar tras: when the screensaver starts. The TV's own time, where it is none of these, after the row's name
        val dimHelp = stringResource(R.string.rest_dim_note)
        val dimAt = RestTimes.DIM.indexOf(dim).coerceAtLeast(0)
        ChoiceLine(stringResource(R.string.rest_dim), value = restWords(context, dim).takeIf { dim !in RestTimes.DIM },
            entry = dimEntry) {
            RestTimes.DIM.forEachIndexed { index, choice ->
                // What the bar says, put together only as OK asks for it
                fun said() = if (choice > 0) context.getString(R.string.rest_said_dim, restWords(context, choice))
                    else context.getString(R.string.rest_said_dim_never)
                ChoiceWord(restWords(context, choice), choice == dim, onClick = { pick(choice, dim, TvRest::chooseDim, said()) },
                    modifier = Modifier
                        .then(if (index == dimAt) Modifier.focusRequester(dimEntry) else Modifier)
                        .helps(dimHelp, hint))
            }
        }
        // Apagar la tele tras: when the TV sleeps
        val offHelp = stringResource(R.string.rest_off_note)
        val offAt = RestTimes.OFF.indexOf(off).coerceAtLeast(0)
        ChoiceLine(stringResource(R.string.rest_off), value = restWords(context, off).takeIf { off !in RestTimes.OFF },
            entry = offEntry) {
            RestTimes.OFF.forEachIndexed { index, choice ->
                fun said() = when {
                    choice > 0 -> context.getString(R.string.rest_said_off, restWords(context, choice))
                    asks != null -> context.getString(R.string.rest_said_off_never_asks, restWords(context, asks))
                    else -> context.getString(R.string.rest_said_off_never)
                }
                ChoiceWord(restWords(context, choice), choice == off, onClick = { pick(choice, off, TvRest::chooseOff, said()) },
                    modifier = Modifier
                        .then(if (index == offAt) Modifier.focusRequester(offEntry) else Modifier)
                        .helps(offHelp, hint))
            }
        }
        // What else decides it, said where it applies
        val lines = listOfNotNull(
            stringResource(R.string.rest_card_cannot).takeIf { !may },
            stringResource(R.string.rest_card_first).takeIf { RestTimes.sleepsFirst(dim, off) },
            stringResource(R.string.rest_card_music),
            asks?.let { stringResource(R.string.rest_card_asks, restWords(context, it)) },
        )
        PaneSection(stringResource(R.string.rest_card_title), grid = true)
        SettingCard {
            BasicText(lines.joinToString("\n"), Modifier.weight(1f), style = Type.note)
        }
    }
}

/** A scene's name: Carátulas, Eclipse. */
private fun sceneName(scene: RestScene): Int = when (scene) {
    RestScene.COVERS -> R.string.rest_scene_covers
    RestScene.ECLIPSE -> R.string.rest_scene_eclipse
}

/** A time's words: "15 min", "1 h", "1 h 30 min", "Nunca"; none where unknown. */
internal fun restWords(context: Context, ms: Long?): String {
    if (ms == null) return ""
    if (ms <= 0) return context.getString(R.string.rest_never)
    val (hours, minutes, seconds) = RestTimes.parts(ms)
    return when {
        hours > 0 && minutes > 0 -> context.getString(R.string.rest_hours_minutes, hours.toInt(), minutes.toInt())
        hours > 0 -> context.getString(R.string.rest_hours, hours.toInt())
        minutes > 0 -> context.getString(R.string.rest_minutes, minutes.toInt())
        else -> context.getString(R.string.rest_seconds, seconds.toInt())
    }
}
