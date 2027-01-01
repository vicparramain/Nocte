package com.nocte.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type

/**
 * What the desktop says where it has nothing to go on with: without Jellyfin ([WITHOUT]), with
 * Directo off in Ajustes › Fuentes ([LIVE_OFF]), its channels still coming as a first start makes them ([LIVE_COMING]) or
 * none to be had ([LIVE_NONE]); or a Jellyfin that has not answered yet (InicioWait), with a network or
 * none.
 */
internal enum class Alone(val title: Int, val note: Int) {
    WITHOUT(R.string.alone_live_coming_title, R.string.alone_live_coming_note),
    LIVE_OFF(R.string.alone_live_off_title, R.string.alone_live_off_note),
    LIVE_COMING(R.string.alone_live_coming_title, R.string.alone_live_coming_note),
    LIVE_NONE(R.string.alone_live_none_title, R.string.alone_live_none_note),
    NO_JELLYFIN(R.string.away_jellyfin_title, R.string.away_jellyfin_note),
    NO_NETWORK(R.string.away_network_title, R.string.away_network_note),
}

/**
 * Those words, where the plates would be, or what waits: what this Inicio has, and why ([why]), in the words of every
 * screen's sentence where there is nothing (Type's emptyTitle and emptyLine). No wordmark: Inicio never shows it (the
 * household, 28 December 2026: «no aporta nada»). Quiet, no button. A new why crossfades in.
 */
@Composable
internal fun AloneWelcome(why: Alone, modifier: Modifier = Modifier, width: Int = ALONE_W) {
    Column(modifier.padding(start = Cinema.EDGE.dp).width(width.dp)) {
        Crossfade(why, animationSpec = Motion.fade(), label = "why") { told ->
            Column {
                BasicText(stringResource(told.title), style = Type.emptyTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Space.S12.dp))
                BasicText(stringResource(told.note), style = Type.emptyLine, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.width(minOf(width, ALONE_NOTE_W).dp))
            }
        }
    }
}

/** Inicio alone's words: their column, and its note's lines. */
internal const val ALONE_W = 1100
private const val ALONE_NOTE_W = 980
