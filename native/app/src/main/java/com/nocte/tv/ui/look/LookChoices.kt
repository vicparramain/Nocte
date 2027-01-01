package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R

/*
 * Brisa's choice of itself (Ajustes › Pantalla y aspecto, and the wizard's first step, the same pieces): the variant as
 * three small screens ([VariantMini]), the accent as chips with their swatch ([SelectChip]), and Tinte de la imagen.
 */

/** A variant's name: Noche, Día, Según la hora. */
@Composable
fun variantName(choice: VariantChoice): String = stringResource(when (choice) {
    VariantChoice.NOCHE -> R.string.variant_night
    VariantChoice.DIA -> R.string.variant_day
    VariantChoice.HORA -> R.string.variant_hour
})

/** An accent's name: its own, or Sigue a la imagen. */
@Composable
fun accentName(accent: Accent): String = if (accent == Accent.IMAGEN) stringResource(R.string.accent_image) else accent.title

/** A look as the household reads it: «Noche · Cielo». */
@Composable
fun lookTitle(look: Look): String = stringResource(R.string.look_title, variantName(look.choice), accentName(look.accentChoice))

/**
 * An accent's swatch on its chip: its colour in [look]'s variant; Sigue a la imagen's, every accent round a wheel (a
 * picture's colour, whichever it is).
 */
fun accentSwatch(accent: Accent, look: Look): Brush =
    if (accent == Accent.IMAGEN) Brush.sweepGradient(WHEEL)
    else SolidColor(Color(if (look.light) accent.day else accent.night))

private val WHEEL = listOf(Color(0xFFFF9B6B), Color(0xFFF6B140), Color(0xFF36D4B7), Color(0xFF45B5F2), Color(0xFFAC97FF),
    Color(0xFFFF9B6B))

/**
 * The look's choices, two cards in a pane ([OptionCard]): Variante, its three small screens, and Acento, its chips. OK
 * chooses ([onLook]) and the whole of Nocte turns at once, the bar saying so; [first] takes the focus first, on the
 * variant in use; [hint] the keys the bar tells.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookChoices(look: Look, onLook: (Look) -> Unit, hint: String, first: FocusRequester? = null) {
    val bar = LocalSettingsBar.current
    val context = LocalContext.current
    OptionCard(stringResource(R.string.look_variant), stringResource(R.string.look_variant_note)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VARIANT_MINI_GAP.dp)) {
            for (choice in VariantChoice.entries) {
                val name = variantName(choice)
                val help = if (choice == VariantChoice.HORA) stringResource(R.string.variant_hour_note)
                    else stringResource(R.string.look_variant_note)
                VariantMini(choice, name, selected = choice == look.choice,
                    onClick = {
                        if (choice != look.choice) onLook(Looks.look(choice, look.accentChoice))
                        bar.say(context.getString(R.string.look_said, name))
                    },
                    modifier = Modifier
                        .then(if (first != null && choice == look.choice) Modifier.focusRequester(first) else Modifier)
                        .helps(help, hint))
            }
        }
    }
    OptionCard(stringResource(R.string.look_accent), stringResource(R.string.look_accent_note)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp),
            verticalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
            for (accent in Accent.entries) {
                val name = accentName(accent)
                val help = if (accent == Accent.IMAGEN) stringResource(R.string.accent_image_note)
                    else stringResource(R.string.accent_note, name)
                SelectChip(name, on = accent == look.accentChoice, swatch = accentSwatch(accent, look),
                    onClick = {
                        if (accent != look.accentChoice) onLook(Looks.look(look.choice, accent))
                        bar.say(context.getString(R.string.look_said, name))
                    },
                    modifier = Modifier.helps(help, hint))
            }
        }
    }
}

/** A ground's name: Cordillera, Mar abierto, Luz. */
@Composable
fun groundName(ground: DeskGround): String = stringResource(when (ground) {
    DeskGround.CORDILLERA -> R.string.ground_mountains
    DeskGround.MAR -> R.string.ground_sea
    DeskGround.LUZ -> R.string.ground_light
})

/** Fondo del escritorio, a card in a pane: its three grounds as small screens ([GroundMini]), the desktop on the one OK chooses. */
@Composable
fun GroundChoice(hint: String) {
    val bar = LocalSettingsBar.current
    val context = LocalContext.current
    OptionCard(stringResource(R.string.ground_title), stringResource(R.string.ground_note)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VARIANT_MINI_GAP.dp)) {
            for (ground in DeskGround.entries) {
                val name = groundName(ground)
                val help = stringResource(when (ground) {
                    DeskGround.CORDILLERA -> R.string.ground_mountains_note
                    DeskGround.MAR -> R.string.ground_sea_note
                    DeskGround.LUZ -> R.string.ground_light_note
                })
                GroundMini(rememberGround(ground), name, selected = ground == Looks.ground,
                    onClick = {
                        Looks.stand(context, ground)
                        bar.say(context.getString(R.string.ground_said, name))
                    },
                    modifier = Modifier.helps(help, hint))
            }
        }
    }
}

/**
 * A card in a pane (Brisa's settings card): [title] and its line [sub] over what it holds ([content]), set into the
 * sheet ([Look.inset], a rim), corners 18, its room the kit's.
 */
@Composable
fun OptionCard(title: String, sub: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier
        .insetCard()
        .padding(start = Space.S28.dp, top = Space.S24.dp, end = Space.S28.dp, bottom = Space.S28.dp)) {
        CardText(title, sub)
        Column(Modifier.padding(top = Space.S20.dp)) { content() }
    }
}
