package com.nocte.tv.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.ai.Moment
import com.nocte.tv.ai.NoText
import com.nocte.tv.ai.SceneState
import com.nocte.tv.ai.Scenes
import com.nocte.tv.ui.VoiceInput
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VoiceBars
import com.nocte.tv.ui.rememberEar
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

/**
 * Buscar una escena (Kodyfin's), from the paused video: the TV's recogniser hears what is looked for (a line, or the scene
 * in the viewer's words) as the panel opens, and the panel offers up to five moments, each with its time and its own
 * subtitle line (and «más adelante» past the moment it waits at). OK plays from just before it; Buscar otra listens again.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.ScenesPanel(controls: Controls, playback: Playback, onJump: (Moment) -> Unit) {
    val now = playback.nowPlaying ?: return
    val app = NocteApp.of(LocalContext.current)
    val scope = rememberCoroutineScope()
    val at = remember { controls.position / 1000.0 }
    var state by remember { mutableStateOf<SceneState>(SceneState.Listening) }
    var search by remember { mutableStateOf<Job?>(null) }
    val again = remember { FocusRequester() }
    // The recogniser may cover the app whole: the paused frame is drawn again as it goes
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val stopped = remember { booleanArrayOf(false) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) stopped[0] = true }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun find(request: String) {
        search?.cancel()
        search = scope.launch { app.recaps.findScene(now, request, at) { state = it } }
    }
    /** Back from Google's window (where Nocte cannot listen itself), the paused frame drawn again. */
    fun redraw() {
        if (stopped[0]) {
            stopped[0] = false
            playback.player?.let { it.seekTo(it.currentPosition) }
        }
    }
    // Nocte's own listening (ui/VoiceInput.kt): the words in the panel as they come
    val ear = rememberEar(onHeard = { heard ->
        redraw()
        find(heard)
    }, onNothing = {
        redraw()
        if (state is SceneState.Listening) state = SceneState.Empty(null, NoText.NOT_HEARD)
    })
    val prompt = stringResource(R.string.scenes_prompt)
    fun speak() {
        // Asked again while the last one was being looked for: that one goes
        search?.cancel()
        state = SceneState.Listening
        if (!ear.listen(prompt)) {
            Out.i("escena: no voice recogniser")
            state = SceneState.Empty(null, NoText.NO_VOICE)
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        speak()
    }
    val moments = (state as? SceneState.Ready)?.moments.orEmpty()
    val rows = remember(moments) { moments.map { FocusRequester() } }
    val noVoice = (state as? SceneState.Empty)?.why == NoText.NO_VOICE
    SidePanel(playback) {
        val request = when (val shown = state) {
            is SceneState.Working -> shown.request
            is SceneState.Ready -> shown.request
            is SceneState.Empty -> shown.request
            SceneState.Listening -> null
        }
        VideoPanelTitle(stringResource(R.string.scenes_title))
        // Listening, Nocte's own: the voice's bars before the line, and the words in it as they come
        val said = ear.words.takeIf { ear.on && it.isNotEmpty() } ?: request
        Row(Modifier.padding(start = PANEL_WORDS.dp, top = Space.S8.dp, end = PANEL_WORDS.dp), verticalAlignment = Alignment.CenterVertically) {
            if (ear.on) {
                VoiceBars(VOICE.dp, Brisa.look.text, { ear.level }, still = VoiceInput.standIn != null)
                Spacer(Modifier.width(Space.S12.dp))
            }
            BasicText(if (said != null) stringResource(R.string.scenes_request, said) else stringResource(R.string.scenes_listen),
                style = Type.emptyLine, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        when (val shown = state) {
            is SceneState.Ready -> VideoPanelList(fill = false) {
                shown.moments.forEachIndexed { index, moment ->
                    val time = PlayerTime.of((moment.start * 1000).toLong() + (Scenes.LEAD * 1000).toLong())
                    VideoPanelRow(if (moment.ahead) "$time · ${stringResource(R.string.scenes_ahead)}" else time, { onJump(moment) },
                        Modifier.focusRequester(rows[index]), line = stringResource(R.string.scenes_line, moment.line), lines = 2)
                }
                PanelNote(stringResource(R.string.scenes_note))
            }
            is SceneState.Working -> PanelWait(stringResource(when {
                shown.reading -> R.string.recap_reading
                shown.asking -> R.string.scenes_asking
                else -> R.string.scenes_working
            }))
            is SceneState.Empty -> when (shown.why) {
                NoText.NOT_FOUND -> PanelEmpty(stringResource(R.string.scenes_not_found), icon = Icons.search)
                NoText.NOT_HEARD -> PanelEmpty(stringResource(R.string.scenes_not_heard), icon = Icons.mic)
                NoText.NO_VOICE -> PanelEmpty(stringResource(R.string.scenes_no_voice), icon = Icons.mic)
                NoText.NO_SUBTITLES -> PanelEmpty(stringResource(R.string.recap_no_subtitles), icon = Icons.subs)
                NoText.QUOTA -> PanelEmpty(stringResource(R.string.recap_quota), icon = Icons.spark)
                NoText.KEY -> PanelEmpty(stringResource(R.string.recap_key), icon = Icons.spark)
                else -> PanelFailed(stringResource(R.string.panel_failed))
            }
            SceneState.Listening -> Unit
        }
        // Buscar otra: the recogniser again, while it looks too, so the focus always has its place (none on the TV: nothing
        // to offer). Listening, Parar takes what was said so far
        if (!noVoice) {
            ActionPill(stringResource(when {
                ear.on -> R.string.voice_stop
                state is SceneState.Listening -> R.string.scenes_speak
                else -> R.string.scenes_again
            }), Icons.mic, onClick = { if (ear.on) ear.stop() else speak() },
                modifier = Modifier.padding(start = PANEL_WORDS.dp, top = Space.S24.dp, bottom = Space.S32.dp).focusRequester(again))
        }
    }
    // The first moment takes the focus as the moments come; else the button, once Nocte listens or has an answer
    val placed = ear.on || (state !is SceneState.Listening && !noVoice)
    LaunchedEffect(rows, placed) {
        if (!placed) return@LaunchedEffect
        awaitFrame()
        runCatching { (rows.firstOrNull() ?: again).requestFocus() }
    }
}

/** The voice's bars beside what is heard: as high as the line's words. */
private const val VOICE = 30
