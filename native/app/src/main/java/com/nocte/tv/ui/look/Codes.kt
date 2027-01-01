package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.setup.Qr
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The kit's codes: a code to type on another screen, and what a phone's camera reads (Brisa's board 14, and the
 * household's change of 29 December 2026: the characters alone, no tiles). The wizard's, Ajustes' (Nocte en el móvil,
 * Trakt), Juegos' and Música's alike.
 */

/**
 * A code to type on another screen (Quick Connect's, the phone's page's): its characters alone, large, in two halves, the bar
 * of the life it has [left] (0 to 1, read as it draws; null, it has no end) and what is said of it ([note], in the danger's tone
 * while there is [trouble]). Never tiles.
 */
@Composable
fun StepCode(code: String, modifier: Modifier = Modifier, left: (() -> Float)? = null, note: String? = null, trouble: Boolean = false) {
    val look = LocalLook.current
    val style = remember(look) { inter(72, 800, look.text, line = CODE_LINE, tracking = .08f, tabular = true) }
    Column(modifier) {
        BasicText(codeHalves(code), Modifier.lineBox(style), style = style, maxLines = 1)
        if (left != null) LifeBar(left, Modifier.padding(top = CODE_GAP.dp))
        if (note != null) SmallNote(note, Modifier.padding(top = CODE_GAP.dp), trouble)
    }
}

/** The life a code has left, in the accent over the track (Brisa's .bar). */
@Composable
private fun LifeBar(left: () -> Float, modifier: Modifier = Modifier, width: Int = LIFE_W) =
    Spacer(modifier.size(width.dp, LIFE_H.dp).drawBehind { pillBar(left(), Brisa.look.track, Brisa.accent) })

/** A code in two halves, a dot between them («482 · 915»), as it is read out and typed. */
internal fun codeHalves(code: String): String {
    val half = code.length / 2
    return if (half < 2) code else code.take(half) + SEPARATOR + code.drop(half)
}

internal const val CODE_LINE = 84
internal const val CODE_GAP = 10
internal const val CODE_NOTE_LINE = 26
private const val LIFE_W = 300
internal const val LIFE_H = 6

/**
 * A phone's camera's picture of [url] (Brisa's qr(), board 14): ink on a white rounded square in both variants, each module
 * a soft square, the three finders rounded, the brand's crescent in the middle. The picture is made off the main thread, once
 * for each address, and fades in on its square. The code is made with a quarter of it to spare (level Q), as the crescent
 * covers some of its middle.
 */
@Composable
fun QrPicture(url: String, modifier: Modifier = Modifier, side: Int = StepGrid.QR) {
    val px = with(LocalDensity.current) { side.dp.roundToPx() }
    val picture by produceState(QrPictures.kept(url, px), url, px) {
        value = QrPictures.kept(url, px) ?: withContext(Dispatchers.Default) { QrPictures.of(url, px) }
    }
    val shown by animateFloatAsState(if (picture != null) 1f else 0f, Motion.fade(), label = "qr")
    Spacer(modifier.size(side.dp).drawBehind {
        val r = QR_CORNER.dp.toPx()
        val ring = 1.dp.toPx()
        lift(Lift.E1, r)
        drawRoundRect(QR_RING, topLeft = Offset(-ring, -ring), size = Size(size.width + 2 * ring, size.height + 2 * ring),
            cornerRadius = CornerRadius(r + ring))
        drawRoundRect(Color.White, cornerRadius = CornerRadius(r))
        picture?.let { drawImage(it, Offset.Zero, alpha = shown) }
    })
}

/** [QrPicture]'s pictures, the last few kept: a step come back to finds its own. */
private object QrPictures {
    private val made = LruCache<String, ImageBitmap>(4)

    fun kept(url: String, side: Int): ImageBitmap? = made.get("$side $url")

    /** The picture of [url], [side] pixels across; null where it is too long to write. */
    fun of(url: String, side: Int): ImageBitmap? = kept(url, side)
        ?: runCatching { paint(Qr.matrix(url, QR_LEVEL), side) }.getOrNull()?.also { made.put("$side $url", it) }

    private fun paint(modules: Array<BooleanArray>, side: Int): ImageBitmap {
        val n = modules.size
        val quiet = side * QR_QUIET / StepGrid.QR.toFloat()
        val cell = (side - 2 * quiet) / n
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = QR_INK.toArgb() }
        val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }

        /** A square [across] modules wide from module ([x], [y]), its corners [round] modules. */
        fun square(x: Float, y: Float, across: Float, round: Float, paint: Paint) {
            val left = quiet + x * cell
            val top = quiet + y * cell
            canvas.drawRoundRect(left, top, left + across * cell, top + across * cell, round * cell, round * cell, paint)
        }

        fun disc(x: Float, y: Float, r: Float, paint: Paint) = canvas.drawCircle(quiet + x * cell, quiet + y * cell, r * cell, paint)

        // The mark's tile is as large on every code, however many modules its address takes: they give way to it whole
        val tile = QR_TILE * side / StepGrid.QR / cell
        val under = ceil(tile + 1).toInt().let { if (it % 2 == 0) it + 1 else it }
        val covered = (n - under) / 2 until (n + under) / 2
        for (y in 0 until n) for (x in 0 until n) {
            val finder = x < 8 && y < 8 || x > n - 9 && y < 8 || x < 8 && y > n - 9
            if (!modules[y][x] || finder || x in covered && y in covered) continue
            square(x.toFloat(), y.toFloat(), .92f, .3f, ink)
        }
        for ((x, y) in listOf(0 to 0, n - 7 to 0, 0 to n - 7)) {
            square(x.toFloat(), y.toFloat(), 7f, 1.6f, ink)
            square(x + 1f, y + 1f, 5f, 1.1f, paper)
            square(x + 2f, y + 2f, 3f, .8f, ink)
        }
        // The brand's crescent, one colour (BrandMark's geometry), on its tile
        square((n - tile) / 2, (n - tile) / 2, tile, tile / 4, ink)
        val across = tile * QR_CRESCENT
        val k = across / BrandMark.BOX
        val from = (n - across) / 2
        disc(from + (BrandMark.LIGHT_X - BrandMark.BOX_X) * k, from + (BrandMark.LIGHT_Y - BrandMark.BOX_Y) * k, BrandMark.LIGHT_R * k, paper)
        disc(from + (BrandMark.NIGHT_X - BrandMark.BOX_X) * k, from + (BrandMark.NIGHT_Y - BrandMark.BOX_Y) * k, BrandMark.NIGHT_R * k, ink)
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }
}

/** How much of the code may be covered or lost and still be read: a quarter (Q). */
private const val QR_LEVEL = 'Q'
private const val QR_CORNER = 18
/** The white round the modules, at [StepGrid.QR] across. */
private const val QR_QUIET = 18
/** The mark's tile in the middle, at [StepGrid.QR] across, and how much of it the mark takes. */
private const val QR_TILE = 54.6f
private const val QR_CRESCENT = .7f
private val QR_INK = Color(0xFF0E1318)
private val QR_RING = Color(0x14101828)

/**
 * What a phone's camera reads, in its card: the picture ([QrPicture]), what it is for ([name]) and how ([note]). Where the
 * page asks for a code too (a phone that opened it by hand), the [code] under them, board 14's, over the life it has [left]
 * and [life]'s words.
 */
@Composable
fun QrCard(url: String, name: String, note: String, modifier: Modifier = Modifier, code: String? = null, left: (() -> Float)? = null,
           life: String? = null) {
    val look = LocalLook.current
    StepCard(modifier) {
        QrPicture(url)
        Spacer(Modifier.height(Space.S28.dp))
        BasicText(name, style = Type.cardName.middle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        BasicText(note, Modifier.padding(top = CARD_NOTE_GAP.dp), style = Type.note.middle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (code != null) {
            val style = remember(look) { inter(36, 770, look.text, line = 40, tracking = .06f, tabular = true) }
            BasicText(codeHalves(code), Modifier.padding(top = Space.S16.dp).lineBox(style), style = style, maxLines = 1)
        }
        if (left != null) LifeBar(left, Modifier.padding(top = Space.S16.dp), CARD_LIFE_W)
        if (life != null) SmallNote(life, Modifier.padding(top = CODE_GAP.dp))
    }
}

private const val CARD_NOTE_GAP = 6
private const val CARD_LIFE_W = 240

private fun TextStyle.middle() = copy(textAlign = TextAlign.Center)

/** Where [QrCard] would stand when there is no page to open: its [sign] and why, in the same card. */
@Composable
fun NoQrCard(sign: ImageVector, words: String, modifier: Modifier = Modifier) = StepCard(modifier) {
    StateTile(sign)
    BasicText(words, Modifier.padding(top = Space.S24.dp), style = Type.note.middle())
}
