package com.nocte.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.services.Services
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.LocalStyles

/**
 * How far a mark on a card stands in from the card's corner: the watched tick ([seenMark]), a service's logo, 4K, what is
 * new, the saga's «Estás aquí», a song playing; one inset on every card (Inicio's posters' 12).
 */
const val CARD_MARK_IN = Space.S12

private const val MARK = 34
private const val MARK_RADIUS = 9

/**
 * A service's official logo on a poster, where the library's V went (docs/redesign: .slogo): 34 square, corners 9, on the
 * theme's surface, with no ring nor shadow of its own; the service's initial until the logo is in. TMDb's logo ([logo],
 * its path), as JustWatch's data lists it.
 */
@Composable
fun ServiceMark(logo: String?, name: String, modifier: Modifier = Modifier) {
    val styles = LocalStyles.current
    val look = LocalLook.current
    val shape = remember { RoundedCornerShape(MARK_RADIUS.dp) }
    Box(modifier
        .size(MARK.dp)
        .clip(shape)
        .background(look.surface), contentAlignment = Alignment.Center) {
        BasicText(name.take(1).uppercase(), style = styles.chip, maxLines = 1)
        if (logo != null) {
            val context = LocalPlatformContext.current
            val request = remember(logo) {
                ImageRequest.Builder(context).data(Services.logoUrl(logo)).size(MARK * 2, MARK * 2).scale(Scale.FILL).build()
            }
            AsyncImage(model = request, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
