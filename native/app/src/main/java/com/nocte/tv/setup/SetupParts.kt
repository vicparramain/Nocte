package com.nocte.tv.setup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.GlassField
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.helps
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

/** A step's button ([ActionPill], [primary] the step's own): the foot shows its key and, where it has one, its [help]. */
@Composable
internal fun StepButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier,
                        primary: Boolean = false, help: String? = null) =
    ActionPill(label, icon, onClick, modifier.helps(help, stringResource(R.string.setup_hint_choose)), primary = primary)

/**
 * A field of the wizard with its name over it ([GlassField], the board's 72 high): OK brings the TV's keyboard up, Up and
 * Down leave it. [password] hides what is typed; [last] its keyboard's key ends ([onDone]) rather than going on.
 */
@Composable
internal fun StepField(value: String, onValue: (String) -> Unit, label: String, hint: String, focus: FocusRequester,
                       modifier: Modifier = Modifier, password: Boolean = false, uri: Boolean = false, last: Boolean = true,
                       onDone: () -> Unit = {}) {
    Column(modifier) {
        BasicText(label, style = Type.cardName, maxLines = 1)
        GlassField(value, onValue, hint, Modifier.padding(top = Space.S12.dp),
            field = Modifier.focusRequester(focus).helps(null, stringResource(R.string.setup_hint_type)),
            password = password,
            keyboard = KeyboardOptions(autoCorrectEnabled = false,
                keyboardType = when {
                    password -> KeyboardType.Password
                    uri -> KeyboardType.Uri
                    else -> KeyboardType.Text
                },
                imeAction = if (last) ImeAction.Done else ImeAction.Next),
            actions = KeyboardActions(onDone = { onDone() }))
    }
}

/** Takes the focus to [requester] a frame after this state is drawn, and again as [again] changes. */
@Composable
internal fun FocusFirst(requester: FocusRequester, again: Any? = null) {
    LaunchedEffect(requester, again) {
        awaitFrame()
        runCatching { requester.requestFocus() }
    }
}

/**
 * A code's life while it shows: [left] of the [whole] it had, read as the bar draws, and its [minutes], which change once a
 * minute, so a second gone by composes nothing.
 */
@Stable
internal class Life(private val until: Long, private val whole: Long, now: Long) {
    var now by mutableLongStateOf(now)
    private val rest: Long get() = (until - now).coerceAtLeast(0L)
    val left: Float get() = (rest / whole.toFloat()).coerceAtMost(1f)
    val minutes: Int by derivedStateOf { (rest / 60_000L).toInt() }
}

/** The [Life] of a code that ends at [until] after [whole], by the clock [now], read again each second. */
@Composable
internal fun rememberLife(until: Long, whole: Long, now: () -> Long): Life {
    val life = remember(until, whole) { Life(until, whole, now()) }
    LaunchedEffect(life) {
        while (true) {
            delay(1_000)
            life.now = now()
        }
    }
    return life
}

/**
 * The foot's keys: what OK does to the focused piece (the first pair of its [hint]: Ajustes' switches bring Back's word of
 * their own pane after it) and what Back does here ([back], empty where it does nothing).
 */
internal fun footKeys(hint: String, back: String): String =
    listOf(hint.substringBefore(SEPARATOR), back).filter { it.isNotEmpty() }.joinToString(SEPARATOR)
