package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.R

/** What there is to do where there is nothing to show: its button's word and [icon], and what OK does. */
@Immutable
class StateAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * Nothing to show (Brisa's board 28, «Vacíos y fallos»: «Una frase donde empezaría el contenido, en palabras de casa, y qué
 * hacer»), the one piece for the whole app: nothing kept yet, nothing found, no Jellyfin. Where its content would begin
 * ([modifier] places it): its [icon] in the accent on a tile of the accent's own tint, what is so in [title], what to do or
 * what comes in [line], and the kit's button that does it ([action]), which [button] gives its focus and its keys. It
 * fades in where it stands ([appear]). What did not come is [FailedState].
 */
@Composable
fun NothingState(icon: ImageVector, title: String, modifier: Modifier = Modifier, line: String? = null, action: StateAction? = null,
                 button: Modifier = Modifier) {
    Column(modifier.appear().widthIn(max = STATE_W.dp)) {
        StateTile(icon)
        BasicText(title, Modifier.padding(top = STATE_TITLE_GAP.dp), style = Type.section, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (line != null) {
            BasicText(line, Modifier.padding(top = STATE_LINE_GAP.dp), style = Type.emptyLine, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        if (action != null) ActionPill(action.label, action.icon, action.onClick, Modifier.padding(top = STATE_BUTTON_GAP.dp).then(button))
    }
}

/**
 * A state's icon in the accent, on its tile of the accent's own tint (board 28): what a page with nothing in it shows of itself,
 * and what a card with no picture of its own stands for (Buscar's Más ideas).
 */
@Composable
fun StateTile(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(modifier.size(STATE_TILE.dp).drawBehind {
        // The accent at 14 % over the pieces' surface (CSS's color-mix), its light along the top and its rim: at rest, flat
        surface(Brisa.accent.copy(alpha = STATE_TINT).compositeOver(Brisa.look.surface), STATE_TILE_RADIUS.dp.toPx(), lift = null)
    }, contentAlignment = Alignment.Center) {
        Icon(icon, { Brisa.accent }, STATE_ICON.dp)
    }
}

/**
 * What did not come (board 28's «fallo»): the cloud, what failed in [title], the one line every failure says, and
 * Reintentar, which asks again ([onRetry]). [NothingState]'s piece and places.
 */
@Composable
fun FailedState(title: String, onRetry: () -> Unit, modifier: Modifier = Modifier, button: Modifier = Modifier) =
    NothingState(Icons.cloud, title, modifier, stringResource(R.string.try_again),
        StateAction(stringResource(R.string.state_retry), Icons.restart, onRetry), button)

/**
 * No Jellyfin set up: what every page made of it says where its content would be, and the way to connect it, Ajustes
 * ([onSettings]). [NothingState]'s piece and places.
 */
@Composable
fun NoJellyfinState(onSettings: () -> Unit, modifier: Modifier = Modifier, button: Modifier = Modifier) =
    NothingState(Icons.film, stringResource(R.string.no_jellyfin), modifier, stringResource(R.string.no_jellyfin_line),
        StateAction(stringResource(R.string.state_settings), Icons.gear, onSettings), button)

/**
 * Where a page's state stands, whether its page has chips over its content or its name alone: one height for every place
 * (a grid's first row's).
 */
const val STATES_TOP = PageGrid.PILLS_TOP + PageGrid.PILLS_H + Space.S48

/** Board 28's measures: the tile and its icon, its tint, the words' width, and the gaps from the tile down to the button. */
private const val STATE_TILE = 88
private const val STATE_TILE_RADIUS = 22
private const val STATE_ICON = 44
private const val STATE_TINT = .14f
private const val STATE_W = 584
private const val STATE_TITLE_GAP = 26
private const val STATE_LINE_GAP = 10
private const val STATE_BUTTON_GAP = 28
