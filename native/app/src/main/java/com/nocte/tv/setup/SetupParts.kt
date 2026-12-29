package com.nocte.tv.setup

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.GlassField
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.ROW_WORDS
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.chosenFrame
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.helps
import com.nocte.tv.ui.look.pillBar
import kotlin.math.roundToInt

/**
 * A step down the wizard's rail, as Vesper Home's sections are (SettingsActivity's category rows), with the line under its
 * name that a step has: its [icon] (a tick in the accent once [done]), its name, and what it is for or how it went. The
 * step on show keeps the rail's quiet fill and rim (a section entered), coming and going over the focus's 160 ms; the
 * steps still to come are quieter. The rail takes no focus: the step on show has it.
 */
@Composable
internal fun StepRow(icon: ImageVector, title: String, sub: String, done: Boolean, current: Boolean) {
    val on by cinemaFocus(current)
    val ahead = !done && !current
    Row(Modifier
        .fillMaxWidth()
        .height(STEP_H.dp)
        .drawBehind { chosenFrame(GLASS_RADIUS.dp.toPx(), on) }
        .padding(horizontal = Space.S20.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (done) Icons.check else icon, if (ahead) Cinema.text.copy(alpha = .50f) else Cinema.text, 28.dp)
        Column(Modifier.weight(1f).padding(start = Space.S16.dp)) {
            BasicText(title, style = Type.cardName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = { if (ahead) Ink.high else Ink.full })
            BasicText(sub, Modifier.padding(top = Space.S4.dp), style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = { if (ahead) Ink.low else Ink.mid })
        }
    }
}

/** A step's row's height: its name and its line under it. */
private const val STEP_H = 84

/**
 * Quick Connect's code in its tiles: three, a gap, three (a longer code goes on in one run), each digit at 84 on a tile of
 * quiet glass with its rim and the glass's sheen (Vesper Home's score box, made for a code read across the room).
 */
@Composable
internal fun CodeTiles(code: String) {
    val digits = code.toList()
    val style = Type.code(84)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        digits.forEachIndexed { index, digit ->
            if (index == 3 && digits.size == 6) Spacer(Modifier.width(Space.S24.dp))
            Box(Modifier
                .size(CODE_TILE_W.dp, CODE_TILE_H.dp)
                .glass(PANEL_RADIUS.dp), contentAlignment = Alignment.Center) {
                BasicText(digit.toString(), style = style, maxLines = 1)
            }
        }
    }
}

/** A code tile's width, and its height: the band the loading mark holds until the code comes. */
private const val CODE_TILE_W = 112
internal const val CODE_TILE_H = 140

/** The code's life's bar, as long as a code's tiles and as thin as a title's begun one. */
private const val EXPIRY_W = 480
private const val EXPIRY_H = 6

/**
 * The code's life: the bar going down in white (the theme's light is the focus's alone), a pill as every bar that runs
 * ([pillBar]), and its words.
 */
@Composable
internal fun ExpiryLine(left: Float, words: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(EXPIRY_W.dp, EXPIRY_H.dp).drawBehind { pillBar(left, Ink.track, Cinema.text) })
        BasicText(words, Modifier.padding(start = Space.S20.dp), style = Type.hint, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** A line of state with its dot, as Ajustes' rail ends: white while all is well, the flame while something fails. */
@Composable
internal fun StatusLine(words: String, trouble: Boolean = false, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val dot = if (trouble) look.flame else Cinema.text
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(Space.S12.dp).drawBehind {
            drawCircle(dot.copy(alpha = .35f), radius = size.minDimension * .9f)
            drawCircle(dot)
        })
        BasicText(words, Modifier.padding(start = Space.S16.dp), style = Type.hint,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The phone's QR code on a white tile, its quiet zone round it, each module a whole number of pixels where it can be
 * (drawn with no smoothing): a phone reads it across the room.
 */
@Composable
internal fun QrTile(url: String, side: Int = 300) {
    val modules = remember(url) { runCatching { Qr.matrix(url) }.getOrNull() }
    val picture = remember(modules) { modules?.let(::bitmapOf) }
    Box(Modifier.size(side.dp).drawBehind {
        drawRoundRect(Color.White, cornerRadius = CornerRadius(24.dp.toPx()))
        val image = picture ?: return@drawBehind
        // Four modules of quiet zone each side, inside the tile
        val count = image.width + 8
        val module = (size.minDimension / count).let { if (it >= 1f) it.toInt().toFloat() else it }
        val drawn = module * image.width
        val left = ((size.width - drawn) / 2).roundToInt()
        val top = ((size.height - drawn) / 2).roundToInt()
        drawImage(image, dstOffset = IntOffset(left, top), dstSize = IntSize(drawn.roundToInt(), drawn.roundToInt()),
            filterQuality = FilterQuality.None)
    })
}

/** The modules as a picture of one pixel each: dark ones near black, the rest white. */
private fun bitmapOf(modules: Array<BooleanArray>): ImageBitmap {
    val size = modules.size
    val pixels = IntArray(size * size) { index ->
        if (modules[index / size][index % size]) Color(0xFF0A0B0E).toArgb() else Color.White.toArgb()
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** A page's address on the home network and its code, as Ajustes › Nocte en el móvil shows its own. */
@Composable
internal fun PageAddress(address: String, code: String, small: Boolean = false) {
    BasicText(address.removePrefix("http://"), style = Type.code(if (small) 24 else 30), maxLines = 1,
        overflow = TextOverflow.Ellipsis)
    BasicText(code, Modifier.padding(top = if (small) Space.S4.dp else Space.S12.dp),
        style = Type.code(if (small) 28 else 42), maxLines = 1)
}

/**
 * A field of the wizard with its name over it in the eyebrows' capitals ([GlassField]): OK brings the TV's keyboard up,
 * Up and Down leave it; the bar shows its [keys]. [password] hides what is typed; [last] its keyboard's key ends
 * ([onDone]) rather than going on.
 */
@Composable
internal fun SetupField(value: String, onValue: (String) -> Unit, label: String, hint: String, keys: String,
                        modifier: Modifier = Modifier, focus: FocusRequester? = null, password: Boolean = false, uri: Boolean = false,
                        last: Boolean = true, onDone: () -> Unit = {}) {
    Column(modifier.width(FIELD_W.dp)) {
        Caps(label, 20, Cinema.text.copy(alpha = .62f), Modifier.padding(bottom = Space.S12.dp))
        GlassField(value, onValue, hint, field = (if (focus != null) Modifier.focusRequester(focus) else Modifier).helps(null, keys),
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

/** A field's width: an address at 30 with room to spare. */
private const val FIELD_W = 860

/**
 * A line of a card that only tells (a key's, what the phone does): its name, at its right how it stands ([state], with a
 * tick in the accent when [has], [fresh] the one just come), and what it is for under it.
 */
@Composable
internal fun InfoLine(name: String, purpose: String, state: String, has: Boolean, fresh: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(name, Modifier.weight(1f), style = ROW_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (has) Icon(Icons.check, if (fresh) Cinema.text else Cinema.text.copy(alpha = .70f), 24.dp, Modifier.padding(end = Space.S12.dp))
            if (state.isNotEmpty()) {
                BasicText(state, style = Type.count, maxLines = 1,
                    color = { if (fresh) Ink.full else if (has) Ink.high else Ink.low })
            }
        }
        BasicText(purpose, Modifier.padding(top = Space.S4.dp), style = Type.note,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
