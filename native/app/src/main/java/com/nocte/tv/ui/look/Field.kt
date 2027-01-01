package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * A field to type in with the TV's keyboard (board 14; OK brings it up; Up and Down leave it, as Compose's text fields take
 * the remote): 72 high, a piece's surface, its [icon] saying what it is for (the accent's with the focus), the words at 24 and
 * the [hint] in the quiet tone while it is empty, the caret in the accent; focused, the kit's ring, larger as a row is.
 * [field] goes on the text field itself (its FocusRequester, its focus properties); [password] hides what is typed;
 * [onFocused] hears the focus come and go.
 */
@Composable
fun GlassField(value: String, onValue: (String) -> Unit, hint: String, modifier: Modifier = Modifier, field: Modifier = Modifier,
               password: Boolean = false, keyboard: KeyboardOptions = KeyboardOptions.Default,
               actions: KeyboardActions = KeyboardActions.Default, longest: Int = 512, onFocused: (Boolean) -> Unit = {},
               icon: ImageVector? = null) {
    val look = LocalLook.current
    val p = rememberFocusGlide()
    val style = remember(look) { inter(FIELD_WORDS, 560, look.text) }
    // What is typed, with its caret and the keyboard's composing. The caret starts after the words, and goes there again
    // when they change from outside (the phone's address): a plain String field starts it before the first letter, where
    // the keyboard's delete has nothing to take.
    var typed by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (typed.text == value) typed else TextFieldValue(value, TextRange(value.length))
    SideEffect { if (shown != typed) typed = shown }
    Box(modifier
        .fillMaxWidth()
        .height(FIELD_H.dp)
        .graphicsLayer { focusRise(p.value, Grow.ROW) }
        // Stage 1's board 14: the surface lifted E1, its corners 12; focused, the piece's focus
        .drawBehind {
            val r = FIELD_RADIUS.dp.toPx()
            surface(Brisa.look.surface, r, Lift.E1)
            cinemaGlass(r, p.value, fill = false)
        }
        .padding(horizontal = 24.dp), contentAlignment = Alignment.CenterStart) {
        if (icon != null) Icon(icon, { lerp(Brisa.look.meta, Brisa.accent, p.value) }, FIELD_ICON.dp)
        val words = if (icon != null) Modifier.padding(start = (FIELD_ICON + Space.S16).dp) else Modifier
        if (value.isEmpty()) {
            BasicText(hint, words, style = style.copy(color = Brisa.look.quiet), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BasicTextField(value = shown, onValueChange = {
                val next = if (it.text.length > longest) it.copy(text = it.text.take(longest)) else it
                typed = next
                if (next.text != value) onValue(next.text)
            }, singleLine = true, textStyle = style,
            cursorBrush = SolidColor(Brisa.accent),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = keyboard, keyboardActions = actions,
            modifier = field
                .then(words)
                .fillMaxWidth()
                .onFocusChanged {
                    p.focus(it.isFocused)
                    onFocused(it.isFocused)
                })
    }
}

/** Board 14's field: its height, its words and its icon; its corners. */
const val FIELD_H = 72
const val FIELD_WORDS = 24
private const val FIELD_ICON = 28
private const val FIELD_RADIUS = 12
