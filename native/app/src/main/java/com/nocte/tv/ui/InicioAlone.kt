package com.nocte.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.Wallpaper

/**
 * Inicio with the apps alone (the wizard's Ahora no, setup/AppsOnly): the theme's wallpaper in the hero's place, under the
 * hero's scrims, while the focus is at the top, fading (Motion's) as the focus leaves it for a row and comes back; a row's
 * card tells its own hero below it, as on any Inicio.
 */
@Composable
internal fun AloneSky(shown: Boolean) {
    val look = LocalLook.current
    val sky = remember(look.theme) { Wallpaper.of(look.theme) }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, Motion.fade(), label = "sky")
    Image(sky, contentDescription = null, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Low,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            this.alpha = alpha
            compositingStrategy = CompositingStrategy.ModulateAlpha
        })
}

/**
 * What the apps-alone top says: the wizard's Ahora no (where Jellyfin is connected), or a Jellyfin that has not
 * answered yet (InicioWait), with a network or none.
 */
internal enum class Alone(val title: Int, val note: Int) {
    AHORA_NO(R.string.ahora_alone_title, R.string.ahora_alone_note),
    NO_JELLYFIN(R.string.away_jellyfin_title, R.string.away_jellyfin_note),
    NO_NETWORK(R.string.away_network_title, R.string.away_network_note),
}

/**
 * The apps-alone top's words, where a pick's logo would be: what this Inicio has, and why ([why]), in the words of every
 * screen's sentence where there is nothing (Type's emptyTitle and emptyLine). No wordmark: Inicio never shows it (the
 * household, 28 December 2026: «no aporta nada»). Quiet, no button: the focus starts on the apps. A new why crossfades
 * in.
 */
@Composable
internal fun AloneWelcome(shown: Boolean, why: Alone = Alone.AHORA_NO, modifier: Modifier = Modifier) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, Motion.fade(), label = "words")
    // Where the spotlight's words would be, over the dock (Vesper Home's left edge)
    Column(modifier.padding(start = com.nocte.tv.ui.look.Cinema.EDGE.dp).width(ALONE_W.dp).graphicsLayer {
        this.alpha = alpha
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }) {
        Crossfade(why, animationSpec = Motion.fade(), label = "why") { told ->
            Column {
                BasicText(stringResource(told.title), style = Type.emptyTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Space.S12.dp))
                BasicText(stringResource(told.note), style = Type.emptyLine, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.width(ALONE_NOTE_W.dp))
            }
        }
    }
}

/** Inicio alone's words: their column, and its note's lines. */
private const val ALONE_W = 1100
private const val ALONE_NOTE_W = 980
