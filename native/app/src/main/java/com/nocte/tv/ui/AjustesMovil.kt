package com.nocte.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.phone.PhoneService
import com.nocte.tv.setup.QrTile
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import com.nocte.tv.ui.look.SettingCard
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.night
import kotlinx.coroutines.delay

/**
 * Ajustes › Nocte en el móvil as Vesper Home's pane (phone/PhoneServer.kt): a card with the page's QR code, which pairs a
 * phone as its camera reads it, its address and the code for a phone that types them (as the first-run wizard's phone step
 * shows its own); then whether phones are let in, how many are paired and Olvidar los móviles. A code opens as the section
 * shows and closes as it goes: one phone a code, ten minutes at most, a new one at once after each.
 */
@Composable
internal fun PhonePanel(first: FocusRequester) {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    val state by PhoneService.state.collectAsState()
    val on = PhoneService.on
    DisposableEffect(Unit) {
        PhoneService.pair()
        onDispose { PhoneService.stopPairing() }
    }
    // A code that ran out (its ten minutes) gives way to a new one
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            PhoneService.keepPairing()
        }
    }
    val url = PhoneService.pairingUrl(state)
    val paired = state.paired
    PaneList {
        SettingCard {
            if (on && url != null) {
                QrTile(url, side = QR)
            } else {
                // The code's place, quiet: the phone's mark where it would be
                Box(Modifier.size(QR.dp).night(round = false, corner = QR_RADIUS.dp),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.phone, Look.Dark.quiet, size = 64.dp)
                }
            }
            Column(Modifier.weight(1f).padding(start = Space.S40.dp)) {
                val note = Type.note
                when {
                    !on -> BasicText(stringResource(R.string.phone_off), style = note)
                    state.address == null -> BasicText(stringResource(R.string.phone_no_network), style = note)
                    state.locked -> BasicText(stringResource(R.string.phone_locked), style = note)
                    else -> {
                        BasicText(state.address.orEmpty().removePrefix("http://"), style = Type.code(30),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(stringResource(R.string.phone_code, state.code?.chunked(3)?.joinToString(" ") ?: "··· ···"),
                            Modifier.padding(top = Space.S12.dp), style = Type.code(42),
                            maxLines = 1)
                        BasicText(stringResource(R.string.phone_how), Modifier.padding(top = Space.S16.dp), style = note)
                    }
                }
            }
        }
        PaneSection(stringResource(R.string.settings_phone_heading))
        SwitchSetting(stringResource(R.string.phone_switch), on, null, Modifier.focusRequester(first)) {
            PhoneService.setOn(context, !on)
        }
        ValueSetting(stringResource(R.string.phone_paired),
            if (paired == 0) stringResource(R.string.phone_paired_none) else pluralStringResource(R.plurals.phone_paired_count, paired, paired),
            null)
        ValueSetting(stringResource(R.string.phone_forget), null, null) {
            if (paired > 0) {
                PhoneService.forget()
                bar.say(context.getString(R.string.settings_said_forgot))
            }
        }
    }
}

/** The QR code's side in its card. */
private const val QR = 220
/** The code's tile's corners, the QR's own (QrTile). */
private const val QR_RADIUS = 24
