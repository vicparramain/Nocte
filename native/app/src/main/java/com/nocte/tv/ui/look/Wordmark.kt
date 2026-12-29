package com.nocte.tv.ui.look

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nocte.tv.R
import java.util.Locale

/**
 * Nocte's lockup as its brand sets it (native/docs/brand/marca.html, A · Eclipse, the user's choice of 28 December
 * 2026: «Acerca de, el asistente»): the mark, the dark disc with its crescent of warm light
 * (res/drawable/brand_mark.xml, drawn by native/tools/brand.py), and the wordmark, the name in lowercase («nocte») in
 * Plus Jakarta Sans 800 tracked at -0.05 em, white, in a line box of line-height 1 ([size] the wordmark's); centred on
 * each other, the mark as the board sets it beside the wordmark at 44 (56, 18 apart), in proportion. It reads as the
 * name ([R.string.brand_name]). Where it shows: Ajustes › Acerca de; never on Inicio (the household, 28 December 2026:
 * «no aporta nada»).
 */
@Composable
fun Wordmark(size: Int, modifier: Modifier = Modifier) {
    val name = stringResource(R.string.brand_name)
    val style = remember(size) {
        TextStyle(fontFamily = Fonts.family(WORD_WEIGHT, size), fontWeight = FontWeight(WORD_WEIGHT),
            fontSize = size.sp, lineHeight = size.sp, letterSpacing = TRACKING.em, color = Look.Brand.word,
            // CSS puts a line's leading half above and half below the text
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            textMotion = MOVING)
    }
    Row(modifier.clearAndSetSemantics { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.brand_mark), contentDescription = null,
            modifier = Modifier.size((size * MARK / WORD).dp))
        Spacer(Modifier.width((size * GAP / WORD).dp))
        BasicText(name.lowercase(Locale.ROOT), style = style, maxLines = 1)
    }
}

/** The board's lockup: the wordmark at 44, the mark 56 wide beside it, 18 apart. */
private const val WORD = 44f
private const val MARK = 56f
private const val GAP = 18f

/** The wordmark's weight and tracking (em). */
private const val WORD_WEIGHT = 800
private const val TRACKING = -0.05f
