package com.nocte.tv.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.nocte.tv.NocteApp
import com.nocte.tv.R
import com.nocte.tv.ai.NoText
import com.nocte.tv.ai.XrayState
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Person
import com.nocte.tv.jellyfin.Roles
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.RowFace
import com.nocte.tv.ui.look.VideoPanelLazyList
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelTitle
import kotlinx.coroutines.android.awaitFrame

/*
 * The player's panels of people (board 22's panel, a face at each row's start: [RowFace]): who is in what plays, and who the
 * dialogue has just named. OK opens someone's page over the video, and Back from it comes back to their row.
 */

/** Reparto, which leaves the video playing: who is in it, each with their role; under its name, what OK does. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.CastPanel(playback: Playback, covered: Boolean, onPerson: (Person) -> Unit) {
    val now = playback.nowPlaying ?: return
    val cast = now.cast
    val rows = remember(cast) { cast.map { FocusRequester() } }
    var last by remember { mutableIntStateOf(0) }
    SidePanel(playback) {
        VideoPanelTitle(stringResource(R.string.row_cast), note = stringResource(
            if (now.title.kind == Kind.EPISODE) R.string.player_cast_note_episode else R.string.player_cast_note_film))
        // Its faces are asked for as their rows come into the list: a cast may be sixty
        VideoPanelLazyList {
            itemsIndexed(cast) { index, person ->
                VideoPanelRow(person.name, {
                    last = index
                    onPerson(person)
                }, Modifier.focusRequester(rows[index]), line = Roles.characterName(person.role).ifEmpty { null },
                    leading = { Face(person) })
            }
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { rows.firstOrNull()?.requestFocus() }
    }
    BackToRow(covered) { rows.getOrNull(last) }
}

/** Asked as the title's page asks it (Server.PHOTO), so a face seen there comes from memory. */
@Composable
private fun Face(person: Person) = RowFace(person.photo, person.name, Server.PHOTO)

/**
 * ¿Quién es este?, from the paused video: the characters the dialogue names in the minutes before the moment (Kodyfin's
 * kodyfin.xray), each with the actor's photo and name and when the dialogue last named them. OK opens the actor's page over
 * the video, which stays paused. Only what was said before the moment counts.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.XrayPanel(controls: Controls, playback: Playback, covered: Boolean, onPerson: (Person) -> Unit) {
    val now = playback.nowPlaying ?: return
    val app = NocteApp.of(LocalContext.current)
    // Where the video waits: what the panel reads ends there
    val at = remember { controls.position / 1000.0 }
    var asked by remember { mutableIntStateOf(0) }
    var state by remember(now.title.id) { mutableStateOf<XrayState>(XrayState.Working()) }
    LaunchedEffect(now.title.id, asked) { app.recaps.whoIs(now, at) { state = it } }
    val named = (state as? XrayState.Ready)?.around?.named.orEmpty()
    val rows = remember(named) { named.map { FocusRequester() } }
    val retry = remember { FocusRequester() }
    var last by remember { mutableIntStateOf(0) }
    SidePanel(playback) {
        val minutes = (state as? XrayState.Ready)?.let { spokenWindow(minOf(it.around.window, at)) }
        VideoPanelTitle(stringResource(R.string.xray_title), note = minutes?.let { pluralStringResource(R.plurals.xray_window, it, it) })
        when (val shown = state) {
            is XrayState.Ready -> VideoPanelList {
                shown.around.named.forEachIndexed { index, found ->
                    VideoPanelRow(found.character, {
                        last = index
                        onPerson(found.person)
                    }, Modifier.focusRequester(rows[index]), line = "${found.person.name} · ${agoText(at - found.last)}",
                        leading = { Face(found.person) })
                }
                PanelNote(stringResource(R.string.xray_note))
            }
            is XrayState.Working -> PanelWait(stringResource(if (shown.reading) R.string.recap_reading else R.string.xray_working))
            is XrayState.Empty -> when (shown.why) {
                NoText.NOBODY -> spokenWindow(shown.window).let { PanelEmpty(pluralStringResource(R.plurals.xray_nobody, it, it), icon = Icons.who) }
                NoText.NO_SUBTITLES -> PanelEmpty(stringResource(R.string.recap_no_subtitles), icon = Icons.subs)
                else -> PanelFailed(stringResource(R.string.panel_failed), retry) {
                    state = XrayState.Working()
                    asked++
                }
            }
        }
    }
    // The rows take the focus as they come (the dialogue may still be read when the panel opens)
    LaunchedEffect(rows, state) {
        if (state is XrayState.Working) return@LaunchedEffect
        awaitFrame()
        runCatching { (rows.getOrNull(last) ?: rows.firstOrNull() ?: retry).requestFocus() }
    }
    BackToRow(covered) { rows.getOrNull(last) }
}

/** Back from someone's page, which [covered] the panel: the focus on the row that opened it. */
@Composable
private fun BackToRow(covered: Boolean, row: () -> FocusRequester?) {
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) {
            wasCovered = true
            return@LaunchedEffect
        }
        if (!wasCovered) return@LaunchedEffect
        wasCovered = false
        awaitFrame()
        runCatching { row()?.requestFocus() }
    }
}

/** The minutes a stretch of [seconds] is said as: rounded, one at least. */
private fun spokenWindow(seconds: Double): Int = ((seconds + 30) / 60).toInt().coerceAtLeast(1)

/** "ahora mismo", "hace 30 s", "hace 3 min": how long ago the dialogue last named someone. */
@Composable
private fun agoText(seconds: Double): String {
    val ago = seconds.coerceAtLeast(0.0)
    return when {
        ago < 10 -> stringResource(R.string.xray_ago_now)
        ago < 60 -> stringResource(R.string.xray_ago_seconds, (ago / 10).toInt() * 10)
        else -> stringResource(R.string.xray_ago_minutes, ((ago + 30) / 60).toInt())
    }
}
