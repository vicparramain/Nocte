package com.nocte.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.services.Services
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.TAG_H
import com.nocte.tv.ui.look.TAG_RADIUS
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.picture

/**
 * How far a mark on a card stands in from the card's corner: the watched tick ([seenMark]), a service's logo, 4K, what is
 * new, the saga's «Estás aquí», a song playing; one inset on every card (Inicio's posters' 12).
 */
const val CARD_MARK_IN = Space.S12

/** A tag's height (board 12's), square, and its corners. */
private const val MARK = TAG_H

/**
 * A service's logo on a card's picture, where every card's mark of where it is goes: its top right, [CARD_MARK_IN] in
 * (a tag goes at its top left, the watched mark at its top right where no service is).
 */
@Composable
fun BoxScope.CardServiceMark(logo: String?, name: String) =
    ServiceMark(logo, name, Modifier.align(Alignment.TopEnd).padding(top = CARD_MARK_IN.dp, end = CARD_MARK_IN.dp))

/**
 * A service's official logo on a poster, where the library's V went: a tag's square (board 12: 34, corners 8) on the theme's
 * surface, with no ring nor shadow of its own; the service's initial until the logo is in. TMDb's logo ([logo], its path),
 * as JustWatch's data lists it.
 */
@Composable
fun ServiceMark(logo: String?, name: String, modifier: Modifier = Modifier) {
    Box(modifier.size(MARK.dp).picture(TAG_RADIUS.dp), contentAlignment = Alignment.Center) {
        BasicText(name.take(1).uppercase(), style = Type.chip, maxLines = 1)
        if (logo != null) {
            val context = LocalPlatformContext.current
            val request = remember(logo) {
                ImageRequest.Builder(context).data(Services.logoUrl(logo)).size(MARK * 2, MARK * 2).scale(Scale.FILL).build()
            }
            AsyncImage(model = request, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
