package com.nocte.tv.player

import com.nocte.tv.ui.look.pageFade
import com.nocte.tv.ui.look.Fades
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.ai.SubtitleText
import com.nocte.tv.ai.Xray
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.NowPlaying
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.ui.look.ButtonGroup
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Tag
import com.nocte.tv.ui.look.VideoClock
import com.nocte.tv.ui.look.VideoFacts
import com.nocte.tv.ui.look.restPoint
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoLine
import com.nocte.tv.ui.look.FootNote
import com.nocte.tv.ui.look.VideoPart
import com.nocte.tv.ui.look.VideoPartLabel
import com.nocte.tv.ui.look.VideoTimeline
import com.nocte.tv.ui.look.VideoTimes
import com.nocte.tv.ui.look.bumps
import com.nocte.tv.ui.look.rememberFocusGlide
import com.nocte.tv.ui.look.videoGround
import com.nocte.tv.ui.look.videoShade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The controls go 5 s after the last key (Kodyfin's OSD); paused, the pause screen comes as they go. */
private const val IDLE_MS = 5_000L
/** One press of Left or Right: 10 s, the presses adding up, a held key too (the user's choice). */
private const val STEP_MS = 10_000L
/** The knob runs ahead while the keys come; playback goes there this long after the last one. */
private const val SETTLE_MS = 650L
/**
 * Movement, the kit's one set ([Motion]): the controls fade in as everything fades; Saltar intro, the next episode, the
 * end panel and a side panel come as everything glides, with its ease-out.
 */
internal const val RISE_MS = Motion.GLIDE_MS
internal const val PANEL_MS = Motion.GLIDE_MS
internal const val FADE_MS = Motion.FADE_MS
/** The kit's ease-out ([Motion.Glide]): it arrives quickly and settles. */
internal val SOFT: Easing = Motion.Glide

/**
 * Whether [part] is one of these parts: the same kind over the same stretch, as a look-up that answers meanwhile may
 * move a mark's edges or its trust (Playback.plan), and a part put away or skipped must stay so.
 */
private fun Set<Segment>.holds(part: Segment) = any { it.kind == part.kind && it.startMs < part.endMs && part.startMs < it.endMs }

/**
 * What the controls know of the playback, read from Media3 on the main thread: where it is (followed all
 * along, so an opening's skip and the next episode's card come in time), and where Left and Right have
 * taken the knob ahead of playback.
 */
@Stable
internal class Controls(val playback: Playback, private val scope: CoroutineScope) {
    var shown by mutableStateOf(false)
    var pauseScreen by mutableStateOf(false)
    /** The side panel open over the video, if any. */
    var panel by mutableStateOf<PanelKind?>(null)
    /** The open panel's own Back (Episodios' seasons back to its episodes): true when it took it. */
    var panelBack: (() -> Boolean)? = null
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    /** How far playback has loaded ahead: the bar's lighter part. */
    var buffered by mutableLongStateOf(0L)
    /** Where the knob is while steps add up, ahead of playback; null while it follows playback. */
    var target by mutableStateOf<Long?>(null)
    /** Where the knob is: where the steps have taken it, else where playback is. */
    val at: Long get() = target ?: position
    var clock by mutableLongStateOf(System.currentTimeMillis())
    /** The last key's time: each one keeps the controls a while longer. */
    var touched by mutableLongStateOf(0L)
    /** The panel paused the video as it opened: closing it plays it again (What pauses plays again). */
    var pausedByPanel = false
    /** The opening or recap playback is in, while its skip may show; null otherwise. */
    var skip by mutableStateOf<Segment?>(null)
    /** The next episode's card is due: the credits have begun. */
    var cardDue by mutableStateOf(false)
    /** Back or Ver créditos put the card away for this episode. */
    var cardAway by mutableStateOf(false)
    /** The card's seconds (Ajustes' Siguiente episodio: 0 is Sin cuenta atrás), and those left. */
    var countdownTotal by mutableIntStateOf(playback.settings.countdown.seconds)
    var countdown by mutableIntStateOf(countdownTotal)
    /**
     * The card counts down: a countdown set, and at credits no earlier than 5 minutes before the end a sure mark, or a
     * probable one with no room for a scene after it (SkipPlans.counts); otherwise it only says what comes, and the next
     * episode follows at the end.
     */
    var counting by mutableStateOf(false)
    /** ¿Sigues ahí? for this episode: decided as its card first comes due ([follow]), answered by a key ([touch]). */
    val still = StillQuestion()
    /** A part just skipped by itself: "Intro saltada" offers it back for 5 s of playback. */
    var undo by mutableStateOf<Segment?>(null)
    private var undoUntil = 0L
    /** The skips Back put away, in this episode (Ver la intro's part too: no button for it). */
    private val putAway = mutableSetOf<Segment>()
    /** The parts skipped by themselves in this episode: a seek back into one offers only its button. */
    private val skippedAlone = mutableSetOf<Segment>()
    /** Saltar intro, pressed with the binge rule: a seek back into it within 30 s takes the binge back. */
    private var pressed: Pair<Segment, Long>? = null
    /** The episode's end was noted for the next one's recap. */
    private var endedNoted = false
    private var settle: Job? = null

    /** How far along what plays [ms] is, from 0 to 1. */
    fun share(ms: Long): Float = if (duration > 0) (ms.toFloat() / duration).coerceIn(0f, 1f) else 0f

    fun read() {
        val player = playback.player ?: return
        position = player.currentPosition.coerceAtLeast(0L)
        duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        buffered = player.bufferedPosition.coerceAtLeast(0L)
        clock = System.currentTimeMillis()
    }

    /**
     * Where playback is: the skips and the card follow it, by the skips' plan (Playback.plan: the chapters' marks, then
     * the segment databases' as they answer). A part reached as it plays is skipped by itself where Ajustes' Saltos say
     * so (the binge rule, the recap right after the episode before) and its mark is sure, else offers its button; one
     * reached by a seek only offers it.
     */
    fun follow() {
        read()
        val now = playback.nowPlaying ?: return
        val plan = playback.plan
        val series = now.seriesId?.toString()
        val clockNow = System.currentTimeMillis()
        // A seek back into the intro just skipped: a slip, and the series' intros keep asking
        pressed?.let { (part, at) ->
            if (clockNow - at >= SkipRules.REGRET_MS) pressed = null
            else if (position >= part.startMs && position < SkipPlans.landing(part, duration) && series != null) {
                playback.skips.endBinge(series)
                pressed = null
            }
        }
        undo?.let { if (position >= undoUntil || position < it.startMs) undo = null }
        val part = SkipPlans.skippable(plan.segments, position, duration)
        skip = if (part == null || putAway.holds(part)) null else when (wayOf(part, now, series, clockNow)) {
            SkipWay.NONE -> null
            SkipWay.ALONE -> if (!skippedAlone.holds(part) && position - part.startMs <= SkipRules.REACHED_MS) {
                skipAlone(part, plan.segments, now, series, clockNow)
                null
            } else part
            SkipWay.ASK -> part
        }
        val card = SkipPlans.cardAt(plan, duration)
        cardDue = now.title.kind == Kind.EPISODE && playback.next != null && duration > 0 && card != null &&
            position >= card && !playback.sleepsAfter(now.title.id)
        counting = countdownTotal > 0 && SkipPlans.counts(plan, duration)
        // ¿Sigues ahí? is decided as the card first comes due, once an episode (StillQuestion)
        if (cardDue && still.asks == null) still.decide(stillAsks())
        // The episode reached its credits or 90 %: the next one's recap may skip by itself
        if (!endedNoted && now.title.kind == Kind.EPISODE && series != null && duration > 0 &&
            ((card != null && position >= card) || position >= duration / 10 * 9)) {
            endedNoted = true
            val season = now.title.season
            val number = now.title.episode
            if (season != null && number != null) playback.skips.ended(series, EndedEpisode(season, number, clockNow))
        }
    }

    private fun wayOf(part: Segment, now: NowPlaying, series: String?, clockNow: Long): SkipWay {
        val settings = playback.settings
        val binge = part.kind == SegmentKind.INTRO && series != null && SkipRules.binge(playback.skips.bingeSince(series), clockNow)
        val afterRecent = part.kind == SegmentKind.RECAP && series != null &&
            SkipRules.afterRecent(playback.skips.lastEnded(series), now.title.season, now.title.episode, clockNow,
                overRun = playback.cameOverRun)
        // Saltar intro pressed on a mark of this source: its probable intros skip too while the binge lasts
        val confirmed = binge && series != null && playback.skips.bingeSource(series) == part.source.name
        return SkipRules.way(part.kind, settings.intro, settings.recap, binge, afterRecent, part.sure, confirmed)
    }

    /**
     * [part] skipped by itself, with what follows it at once and would too; "Intro saltada" offers it back. The jump lands
     * on the last part's end, or a second before it for a probable mark (SkipPlans.landing).
     */
    private fun skipAlone(part: Segment, segments: List<Segment>, now: NowPlaying, series: String?, clockNow: Long) {
        val parts = SkipRules.chain(part, segments) { !putAway.holds(it) && wayOf(it, now, series, clockNow) == SkipWay.ALONE }
        skippedAlone += parts
        val end = SkipPlans.landing(parts.last(), duration, position)
        settle?.cancel()
        settle = null
        target = null
        playback.player?.seekTo(end)
        position = end
        undo = part
        undoUntil = end + SkipRules.UNDO_MS
        Out.i("player: ${parts.joinToString("+") { it.kind.name.lowercase() }} skipped by itself")
    }

    /** Ver la intro: back to the part's start, with no button for it; the series' intros ask again. */
    fun takeBack() {
        val part = undo ?: return
        undo = null
        putAway += part
        if (part.kind == SegmentKind.INTRO) playback.nowPlaying?.seriesId?.let { playback.skips.endBinge(it.toString()) }
        jump(part.startMs)
    }

    /** A key: the controls stay a while longer, and someone is there (¿Sigues ahí? starts again, or has its answer). */
    fun touch() {
        touched = SystemClock.uptimeMillis()
        playback.present()
        still.key()
    }

    /**
     * ¿Sigues ahí?'s rule as it stands ([StillThere]): the episodes in a row and the time with no key, counted to this
     * episode's end, where the next one would start. Said in the log either way, so the TV shows why it asked or not.
     */
    fun stillAsks(): Boolean {
        val idle = playback.idleMs()
        val asks = StillThere.asks(playback.settings.stillThere, follows = countdownTotal > 0, chain = playback.chain,
            idleMs = idle, leftMs = duration - position)
        Out.i("player: still there? ${if (asks) "asked" else "not asked"}, ${playback.chain} in a row, " +
            "${idle / 60_000} min with no key")
        return asks
    }

    fun step(by: Long) {
        read()
        if (duration <= 0) return
        target = ((target ?: position) + by).coerceIn(0L, (duration - 1_000L).coerceAtLeast(0L))
        settle?.cancel()
        settle = scope.launch {
            delay(SETTLE_MS)
            commit()
        }
    }

    /** Playback goes where the knob is. */
    fun commit() {
        settle?.cancel()
        settle = null
        val to = target ?: return
        target = null
        playback.player?.seekTo(to)
        position = to
    }

    /** Past an opening or a recap, to where it ends (a second before, for a probable mark: SkipPlans.landing). */
    fun skipPast(segment: Segment) {
        settle?.cancel()
        target = null
        val to = SkipPlans.landing(segment, duration, position)
        playback.player?.seekTo(to)
        position = to
        putAway += segment
        skip = null
        // Saltar intro pressed: the series' intros skip by themselves for six hours (the binge rule), a probable one
        // too when it comes from this mark's source
        if (segment.kind == SegmentKind.INTRO && playback.settings.intro == IntroMode.BINGE) {
            playback.nowPlaying?.seriesId?.let { series ->
                val at = System.currentTimeMillis()
                playback.skips.binge(series.toString(), at, segment.source.name)
                pressed = segment to at
            }
        }
    }

    fun putSkipAway() {
        skip?.let { putAway += it }
        skip = null
    }

    /** Straight to [ms] (a scene found): the steps that were adding up go. */
    fun jump(ms: Long) {
        settle?.cancel()
        settle = null
        target = null
        playback.player?.seekTo(ms)
        position = ms
    }

    /**
     * Straight to a chapter's start, picked in Capítulos: an opening or a recap that starts there was chosen, so it is
     * reached as by a seek, offering only its button, never skipped by itself, whichever source marks it (the skips'
     * plan: a file's chapters may name no part where a segment database marks one). A doubled mark is one row at its
     * first start ([Chapters.rows]), so the part its second mark names may begin a moment after it.
     */
    fun toChapter(ms: Long) {
        jump(ms)
        if (playback.nowPlaying == null) return
        val segments = playback.plan.segments
        listOf(ms, ms + Chapters.NEAR_MS).firstNotNullOfOrNull { SkipPlans.skippable(segments, it, duration) }
            ?.let { skippedAlone += it }
    }

    /** A new episode in the same player: nothing put away yet. */
    fun newEpisode() {
        putAway.clear()
        skippedAlone.clear()
        pressed = null
        undo = null
        endedNoted = false
        skip = null
        cardDue = false
        cardAway = false
        countdownTotal = playback.settings.countdown.seconds
        countdown = countdownTotal
        counting = false
        still.reset()
        target = null
    }

    fun toggle() {
        val player = playback.player ?: return
        commit()
        if (player.playWhenReady) player.pause() else player.play()
    }

    fun play() {
        playback.player?.play()
    }

    fun pause() {
        playback.player?.pause()
    }
}

/**
 * The player's controls over the video (docs/redesign: Reproductor, ReproductorPausa, ReproductorAudio,
 * ReproductorSiguiente), as Netflix's and Kodyfin's: with nothing on screen, Left and Right step 10 s and
 * show the bar, OK pauses or plays, Up and Down show the controls, Back leaves; the controls go 5 s after
 * the last key, and a pause left 5 s becomes the pause screen, which any key closes (doing nothing else).
 * Audio y subtítulos pauses while its panel is open and plays again as it closes. An opening or a recap
 * offers its skip by itself, and an episode's credits the next episode's card, which plays it after 10 s
 * of playback; the third in a row with no key, or an hour and a half with none, asks ¿Sigues ahí? instead
 * ([StillThere]), and stops at the end unanswered. A
 * film's credits, and those of a series' last episode, bring the end panel ([EndPanel]), whose cards open a
 * title's page in place of the player ([onOpen]). [rest] holds the focus while nothing shows.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun PlayerControls(playback: Playback, rest: FocusRequester, covered: Boolean = false, waits: Boolean = false,
                            onPerson: ((com.nocte.tv.jellyfin.Person) -> Unit)? = null,
                            onOpen: ((com.nocte.tv.jellyfin.Title) -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    val controls = remember(playback) { Controls(playback, scope) }
    val end = rememberEndState(playback, scope)
    val bar = remember { FocusRequester() }
    val playPill = remember { FocusRequester() }
    val audioPill = remember { FocusRequester() }
    val episodesPill = remember { FocusRequester() }
    val chaptersPill = remember { FocusRequester() }
    val missedPill = remember { FocusRequester() }
    val castPill = remember { FocusRequester() }
    val infoPill = remember { FocusRequester() }
    val xrayPill = remember { FocusRequester() }
    val scenesPill = remember { FocusRequester() }
    val skipInOsd = remember { FocusRequester() }
    val skipAloneButton = remember { FocusRequester() }
    val offerButton = remember { FocusRequester() }
    // Ponme al día's offer at playback (its recap on the playback): whether it may be up
    var offering by remember { mutableStateOf(false) }
    val undoButton = remember { FocusRequester() }
    val cardFirst = remember { FocusRequester() }
    var onBar by remember { mutableStateOf(false) }
    var onRest by remember { mutableStateOf(false) }
    var wanted by remember { mutableStateOf<FocusRequester?>(null) }
    // A key whose press did something here: its release goes nowhere else
    val swallow = remember { intArrayOf(-1) }
    // What shows with no controls up: an opening's skip, the next episode's card
    val bare = playback.started && !controls.shown && controls.panel == null && !controls.pauseScreen
    val cardShown = bare && controls.cardDue && !controls.cardAway
    // The end panel over a film's credits (Al acabar una película); the card is an episode's with one after it
    val endShown = bare && end.due && !cardShown
    val undoAlone = bare && !cardShown && !endShown && controls.undo != null
    val skipAlone = bare && !cardShown && !endShown && !undoAlone && controls.skip != null
    // Ponme al día's offer, only with nothing else on screen (Kodyfin's)
    val offerAlone = bare && !cardShown && !endShown && !undoAlone && !skipAlone && offering
    val offerUp by rememberUpdatedState(offerAlone)
    // ¿Sigues ahí? (Ajustes, StillThere) is asked as the card comes while this episode's question stands: decided as the
    // card came due, and no key since. What the card says stays while it shows and as it fades out: the card the next
    // episode's start took away turned into the question for a moment, as the count of episodes grew
    val askedLast = remember { booleanArrayOf(false) }
    val asking = remember(cardShown, controls.still.asks) { if (cardShown) controls.still.asking else askedLast[0] }
    askedLast[0] = asking
    // The last skip shown, so it can fade out once playback has left its part (not state: read as it fades)
    val lastSkip = remember { arrayOfNulls<Segment>(1) }
    controls.skip?.let { lastSkip[0] = it }
    val lastUndo = remember { arrayOfNulls<Segment>(1) }
    controls.undo?.let { lastUndo[0] = it }
    // Menos animaciones: they fade in where they stay (Motion)
    val rise = if (Motion.less) 0 else with(LocalDensity.current) { 16.dp.roundToPx() }
    // The controls' foot (the skip, the bar and its times, the pills), its top measured as it lays out (the root's pixels):
    // while the controls show, paused or playing, the subtitles keep just above it, coming up and down with the controls'
    // fade, and following it as the skip comes or goes; the first measure is taken as it is
    var foot by remember { mutableFloatStateOf(0f) }
    val raised by animateFloatAsState(if (controls.shown && playback.started && foot > 0f) 1f else 0f, Motion.fade(),
        label = "raised")
    val above by animateFloatAsState(foot, if (raised == 0f) snap<Float>() else tween(RISE_MS, easing = SOFT), label = "above")

    fun show(at: FocusRequester? = null) {
        controls.read()
        controls.shown = true
        wanted = at ?: if (controls.skip != null) skipInOsd else bar
    }

    fun hide() {
        controls.commit()
        controls.shown = false
        runCatching { rest.requestFocus() }
    }

    fun openPanel(kind: PanelKind) {
        controls.commit()
        if (kind.pauses && !playback.paused) {
            controls.pause()
            controls.pausedByPanel = true
        }
        controls.shown = false
        controls.panel = kind
        // The focus rests until the panel's rows can take it (Episodios waits for the server): a key meanwhile
        // still reaches the controls, and Back closes the panel rather than leaving the player
        runCatching { rest.requestFocus() }
    }

    // Back to the controls, on the pill that opened it; what the panel paused plays again
    fun closePanel() {
        val kind = controls.panel
        controls.panel = null
        if (controls.pausedByPanel && playback.paused) controls.play()
        controls.pausedByPanel = false
        // Ponme al día from its offer: straight back to the video, as it came
        if (kind == PanelKind.CATCH_UP) return hide()
        show(when (kind) {
            PanelKind.EPISODES -> episodesPill
            PanelKind.CHAPTERS -> chaptersPill
            // Each on its own button since Más left the strip (29 December 2026)
            PanelKind.MISSED -> missedPill
            PanelKind.CAST -> castPill
            PanelKind.INFO -> infoPill
            // Its pill shows only while the video waits paused
            PanelKind.XRAY -> if (playback.paused) xrayPill else bar
            PanelKind.SCENES -> if (playback.paused) scenesPill else bar
            else -> audioPill
        })
    }

    // ¿Qué me he perdido?'s Seguir viendo: straight back to the video, which plays again (the screen paused it)
    fun resumeFromMissed() {
        controls.panel = null
        if (controls.pausedByPanel && playback.paused) controls.play()
        controls.pausedByPanel = false
        hide()
    }

    // A chapter picked in Capítulos: playback goes to its start and the bar shows where, as after a seek from the remote;
    // what the panel paused plays again, a video paused before waits there (What pauses plays again)
    fun pickChapter(row: Chapters.Row, of: Int) {
        Out.i("player: a chapter picked, ${row.number} of $of")
        controls.panel = null
        controls.toChapter(row.startMs)
        if (controls.pausedByPanel && playback.paused) controls.play()
        controls.pausedByPanel = false
        show(bar)
    }

    // A moment picked in Buscar una escena: playback goes there and plays, the bar focused (Kodyfin's)
    fun jumpTo(moment: com.nocte.tv.ai.Moment) {
        controls.panel = null
        controls.pausedByPanel = false
        controls.jump((moment.start * 1000).toLong())
        controls.play()
        show(bar)
    }

    // An episode picked in Episodios plays in this player; the one playing just goes on
    // Another copy of the film, picked in Info's Versión: it goes on from where the video is, the panel gone
    fun pickCopy(id: java.util.UUID) {
        if (id == playback.nowPlaying?.title?.id) {
            closePanel()
            return
        }
        controls.panel = null
        controls.pausedByPanel = false
        playback.playCopy(id)
    }

    fun pickEpisode(episode: com.nocte.tv.jellyfin.Episode) {
        if (episode.id == playback.nowPlaying?.title?.id) {
            closePanel()
            return
        }
        controls.panel = null
        controls.pausedByPanel = false
        playback.playEpisode(episode)
    }

    // The control asked for takes the focus once the controls are drawn
    LaunchedEffect(wanted, controls.shown) {
        val target = wanted ?: return@LaunchedEffect
        if (!controls.shown) return@LaunchedEffect
        awaitFrame()
        runCatching { target.requestFocus() }
        wanted = null
    }
    // A new episode in the same player starts clean
    LaunchedEffect(playback.nowPlaying) { controls.newEpisode() }
    // Its logo is read as it starts, so the controls show it, or the name for a dark one, at once (PlayerLogo)
    val context = LocalContext.current
    LaunchedEffect(playback.nowPlaying) {
        playback.nowPlaying?.title?.logo?.let { readLogoTone(context, it) }
    }
    // ¿Qué me he perdido? reads the dialogue: with a Gemini key and a text track, read ahead 45 s into it
    // (Kodyfin's PREFETCH), so the question is asked at once; the server's first reading of a file is slow
    val app = NocteApp.of(LocalContext.current)
    val canAskMissed = remember(playback.nowPlaying) {
        playback.nowPlaying?.let { now -> app.recaps.key() != null && now.texts.any { !it.forced } } == true
    }
    // ¿Quién es este? reads the same dialogue, on a press only: shown with a text track and a cast with characters
    // (an episode's series has its regulars)
    val canXray = remember(playback.nowPlaying) {
        playback.nowPlaying?.let { now ->
            now.sourceId != null && SubtitleText.ranked(now.texts).isNotEmpty() &&
                (now.seriesId != null || Xray.cast(now.characters).isNotEmpty())
        } == true
    }
    // Buscar una escena looks in the same dialogue, with a text track: by phrase alone without a Gemini key
    val canFindScenes = remember(playback.nowPlaying) {
        playback.nowPlaying?.let { now -> now.sourceId != null && SubtitleText.ranked(now.texts).isNotEmpty() } == true
    }
    LaunchedEffect(playback.nowPlaying, canAskMissed) {
        val now = playback.nowPlaying ?: return@LaunchedEffect
        if (!canAskMissed) return@LaunchedEffect
        snapshotFlow { controls.position }.first { it >= PREFETCH_MS }
        app.recaps.prefetch(now.title.id, now.sourceId, now.texts, now.runtimeSeconds / 60.0)
    }
    // Ponme al día's offer at playback (Kodyfin's): what starts was last played a week ago or more and goes on where it
    // was left (resumed within a minute of it, or the next episode from its start). Its recap is made as playback starts,
    // from what Jellyfin said before it began, and the offer shows for 10 s of playback with nothing else on screen,
    // within two minutes of the start or not at all; its OK opens the recap made, never asked again
    val fits = rememberRecapFits()
    LaunchedEffect(playback.nowPlaying) {
        val now = playback.nowPlaying ?: return@LaunchedEffect
        if (playback.catchUpOffer != null || now.before == null || app.recaps.key() == null) return@LaunchedEffect
        snapshotFlow { playback.started }.first { it }
        val made = withTimeoutOrNull(OFFER_WITHIN_MS) { app.recaps.offer(now, controls.position / 1000.0, fits) }
            ?: return@LaunchedEffect
        if (playback.nowPlaying === now) playback.catchUpOffer = made
    }
    // Up once nothing else shows, within two minutes of being ready or not at all, for 10 s of playback; Back or OK
    // ends it
    LaunchedEffect(playback.catchUpOffer) {
        offering = false
        if (playback.catchUpOffer == null) return@LaunchedEffect
        offering = true
        val up = withTimeoutOrNull(OFFER_WITHIN_MS) { snapshotFlow { offerUp }.first { it } }
        var shown = 0L
        while (up != null && offering && shown < OFFER_SHOWN_MS) {
            delay(250)
            if (offerUp && !playback.paused) shown += 250
        }
        offering = false
    }
    // Someone's page over the video paused it (What pauses plays again): it plays again as the page closes
    val pausedForPerson = remember { booleanArrayOf(false) }
    fun openPerson(person: com.nocte.tv.jellyfin.Person) {
        if (!playback.paused) {
            controls.pause()
            pausedForPerson[0] = true
        }
        onPerson?.invoke(person)
    }
    LaunchedEffect(covered) {
        if (covered) {
            // Buscar listening over it (the remote's microphone) needs the room quiet
            if (waits && !playback.paused) {
                controls.pause()
                pausedForPerson[0] = true
            }
            return@LaunchedEffect
        }
        if (pausedForPerson[0] && playback.paused) controls.play()
        pausedForPerson[0] = false
    }
    // Until a picture shows (the next episode loading too) nothing of the controls is up: the pill that
    // asked for the next one goes with them, and the focus rests rather than being lost with it
    LaunchedEffect(playback.started) {
        if (playback.started) return@LaunchedEffect
        controls.commit()
        controls.shown = false
        controls.pauseScreen = false
        controls.panel = null
        controls.pausedByPanel = false
        runCatching { rest.requestFocus() }
    }
    // Where playback is, all along: the skip, the card and the end panel follow it; the times and the clock while
    // they show
    LaunchedEffect(playback) {
        while (true) {
            if (playback.started) {
                controls.follow()
                end.follow(controls.position, controls.duration)
            }
            delay(250)
        }
    }
    // The skip, the card and the end panel take the focus as they come; as everything goes, the focus rests
    LaunchedEffect(cardShown, skipAlone, undoAlone, offerAlone, bare, endShown) {
        when {
            cardShown -> {
                awaitFrame()
                runCatching { cardFirst.requestFocus() }
            }
            endShown -> {
                // Where it was left, once its rows are drawn (its row of cards lays out a frame later)
                val shown = end.marks?.rating.orEmpty()
                repeat(3) {
                    awaitFrame()
                    if (end.focus.restore(shown)) return@LaunchedEffect
                }
            }
            undoAlone -> {
                awaitFrame()
                runCatching { undoButton.requestFocus() }
            }
            skipAlone -> {
                awaitFrame()
                runCatching { skipAloneButton.requestFocus() }
            }
            offerAlone -> {
                awaitFrame()
                runCatching { offerButton.requestFocus() }
            }
            bare -> runCatching { rest.requestFocus() }
        }
    }
    // 5 s after the last key the controls go; paused, the pause screen comes
    LaunchedEffect(controls.shown, controls.panel, controls.pauseScreen, playback.paused, playback.started, controls.touched,
        controls.target) {
        if (!playback.started || controls.panel != null || controls.pauseScreen || controls.target != null) return@LaunchedEffect
        if (!controls.shown && !playback.paused) return@LaunchedEffect
        delay(IDLE_MS)
        if (controls.shown) hide()
        if (playback.paused) controls.pauseScreen = true
    }
    // The card counts its seconds of playback down (a pause holds it), then the next episode plays; Sin cuenta
    // atrás (Ajustes) waits for a choice, and credits that may have a scene after them let the episode end first
    // (Controls.counting)
    LaunchedEffect(cardShown, asking, controls.counting) {
        if (!cardShown || asking || !controls.counting) return@LaunchedEffect
        controls.countdown = controls.countdownTotal
        while (controls.countdown > 0) {
            delay(1000)
            if (!playback.paused) controls.countdown--
        }
        playback.playNext(auto = true)
    }
    // The end of an episode with one after it: the next one, unless ¿Sigues ahí? had no answer (what its card decided;
    // with no card, decided now) or Ajustes says Sin cuenta atrás (nothing starts by itself)
    LaunchedEffect(playback.ended) {
        if (!playback.ended) return@LaunchedEffect
        when {
            controls.countdownTotal <= 0 -> playback.stop("ended")
            controls.still.stops { controls.stillAsks() } -> playback.stop("still there")
            else -> playback.playNext(auto = true)
        }
    }

    Box(Modifier.fillMaxSize().onPreviewKeyEvent { event ->
        val code = event.nativeKeyEvent.keyCode
        if (event.type != KeyEventType.KeyDown) {
            if (event.type == KeyEventType.KeyUp && swallow[0] == code) {
                swallow[0] = -1
                return@onPreviewKeyEvent true
            }
            return@onPreviewKeyEvent false
        }
        controls.touch()
        if (playback.sleepWarning || playback.sleeping) {
            playback.keepWatching()
            swallow[0] = code
            return@onPreviewKeyEvent true
        }
        val first = event.nativeKeyEvent.repeatCount == 0
        // With nothing on screen Back leaves the player (its BackHandler)
        if (code == KeyEvent.KEYCODE_BACK && !controls.shown && controls.panel == null && !controls.pauseScreen && !cardShown &&
            !endShown && !skipAlone && !undoAlone && !offerAlone) {
            return@onPreviewKeyEvent false
        }
        if (!playback.started) return@onPreviewKeyEvent true
        if (controls.pauseScreen) {
            // Any key only closes it: the player as it was, paused, with its seek bar
            controls.pauseScreen = false
            // Up goes straight to what a paused video offers, as the pause's hint says
            show((if (canXray) xrayPill else if (canFindScenes) scenesPill else null)
                ?.takeIf { code == KeyEvent.KEYCODE_DPAD_UP && controls.skip == null } ?: bar)
            swallow[0] = code
            return@onPreviewKeyEvent true
        }
        when (code) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (first) when (code) {
                    KeyEvent.KEYCODE_MEDIA_PLAY -> controls.play()
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> controls.pause()
                    else -> controls.toggle()
                }
                if (!controls.shown && controls.panel == null) show(bar)
                swallow[0] = code
                return@onPreviewKeyEvent true
            }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (controls.panel == null) {
                    if (!controls.shown) show(bar)
                    controls.step(if (code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) STEP_MS else -STEP_MS)
                }
                return@onPreviewKeyEvent true
            }
        }
        if (controls.panel != null) {
            if (code != KeyEvent.KEYCODE_BACK) return@onPreviewKeyEvent false
            if (controls.panelBack?.invoke() != true) closePanel()
            swallow[0] = code
            return@onPreviewKeyEvent true
        }
        val alone = !controls.shown
        when (code) {
            KeyEvent.KEYCODE_BACK -> {
                when {
                    controls.shown -> hide()
                    cardShown -> controls.cardAway = true
                    // The credits run on without it
                    endShown -> end.hide()
                    undoAlone -> controls.undo = null
                    skipAlone -> controls.putSkipAway()
                    offerAlone -> offering = false
                }
                swallow[0] = code
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> if ((alone && !cardShown && !endShown) || onBar || onRest) {
                if (!controls.shown) show(bar)
                controls.step(if (code == KeyEvent.KEYCODE_DPAD_RIGHT) STEP_MS else -STEP_MS)
                true
            } else false
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER ->
                if ((alone && !cardShown && !endShown && !skipAlone && !undoAlone && !offerAlone) || onBar || onRest) {
                    if (first) {
                        controls.toggle()
                        if (!controls.shown) show(bar)
                    }
                    swallow[0] = code
                    true
                } else false
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> if (alone || onRest) {
                if (!controls.shown) show() else runCatching { bar.requestFocus() }
                swallow[0] = code
                true
            } else false
            else -> false
        }
    }) {
        // Where the focus rests while nothing shows; the controls' edges cancel the moves that would reach it
        Box(Modifier.restPoint().focusRequester(rest).onFocusChanged { onRest = it.isFocused }.focusable())
        val fade = fadeIn(Motion.fade())
        val gone = fadeOut(Motion.fade())
        AnimatedVisibility(controls.shown && playback.started, enter = fade, exit = gone) {
            Osd(controls, playback, bar, OsdPills(playPill, audioPill, episodesPill, chaptersPill,
                missedPill.takeIf { canAskMissed }, castPill.takeIf { onPerson != null }, infoPill,
                xrayPill.takeIf { canXray }, scenesPill.takeIf { canFindScenes }),
                skipInOsd, lastSkip,
                onBar = { onBar = it }, onPanel = { openPanel(it) },
                onSkip = { segment ->
                    runCatching { bar.requestFocus() }
                    controls.skipPast(segment)
                },
                onFoot = { foot = it })
        }
        // What a moment offers with nothing else on screen comes where the controls have it (Offers.kt)
        AnimatedVisibility(skipAlone, enter = fade, exit = gone) {
            OfferLine(rise) {
                (controls.skip ?: lastSkip[0])?.let { segment ->
                    SkipOffer(segment, controls, alone = true, Modifier.offered(skipAloneButton)) { controls.skipPast(segment) }
                }
            }
        }
        // After a skip by itself: Intro saltada and Ver la intro, where Saltar intro shows
        AnimatedVisibility(undoAlone, enter = fade, exit = gone) {
            OfferLine(rise) {
                (controls.undo ?: lastUndo[0])?.let { part ->
                    TakeBackOffer(part, Modifier.offered(undoButton)) { controls.takeBack() }
                }
            }
        }
        // Ponme al día's offer on the same line, at the left, where nothing else of the player sits
        AnimatedVisibility(offerAlone, enter = fade, exit = gone) {
            OfferLine(rise, Alignment.BottomStart) {
                playback.catchUpOffer?.let { view ->
                    CatchUpOffer(view, Modifier.offered(offerButton)) {
                        Out.i("player: ponme al día from its offer")
                        offering = false
                        openPanel(PanelKind.CATCH_UP)
                    }
                }
            }
        }
        AnimatedVisibility(cardShown, enter = fade, exit = gone) {
            NextNotice(controls, playback, asking, cardFirst, rise,
                onNow = { playback.playNext(auto = false) },
                onCredits = { controls.cardAway = true },
                onLeave = { playback.stop("left") })
        }
        AnimatedVisibility(endShown, enter = fade, exit = gone) {
            // A card's OK: playback stops (Jellyfin hears where) and its page opens where the film was started from
            EndPanel(end, playback, onOpen?.let { open ->
                { title ->
                    Out.i("end: a card opened")
                    playback.stop("opened")
                    open(title)
                }
            })
        }
        AnimatedVisibility(controls.pauseScreen, enter = fade, exit = gone) {
            PauseScreen(controls, playback, xray = canXray, scenes = canFindScenes)
        }
        // The panels (board 22): each comes and goes by itself, its shade fading and the panel sliding a little (SidePanel)
        val still = EnterTransition.None
        val off = ExitTransition.None
        AnimatedVisibility(controls.panel == PanelKind.TRACKS, enter = still, exit = off) {
            TracksPanel(controls, playback)
        }
        AnimatedVisibility(controls.panel == PanelKind.EPISODES, enter = still, exit = off) {
            EpisodesPanel(controls, playback, onPick = { pickEpisode(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.CHAPTERS, enter = still, exit = off) {
            ChaptersPanel(controls, playback, onPick = { row, of -> pickChapter(row, of) })
        }
        AnimatedVisibility(controls.panel == PanelKind.INFO, enter = still, exit = off) {
            InfoPanel(controls, playback, onTracks = { openPanel(PanelKind.TRACKS) }, onCopy = { pickCopy(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.CAST, enter = still, exit = off) {
            CastPanel(playback, covered, onPerson = { openPerson(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.MISSED, enter = still, exit = off) {
            // Where the video was paused as it opened: what it tells ends there
            val at = remember { controls.position }
            MissedPanel(playback, at, onResume = { resumeFromMissed() })
        }
        // The recap the offer made, over the video it paused: Seguir viendo and Back play it again
        AnimatedVisibility(controls.panel == PanelKind.CATCH_UP, enter = still, exit = off) {
            val now = playback.nowPlaying
            val view = playback.catchUpOffer
            if (now != null && view != null) CatchUpPanel(playback, now, view, onResume = { resumeFromMissed() })
        }
        AnimatedVisibility(controls.panel == PanelKind.XRAY, enter = still, exit = off) {
            XrayPanel(controls, playback, covered, onPerson = { openPerson(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.SCENES, enter = still, exit = off) {
            ScenesPanel(controls, playback, onJump = { jumpTo(it) })
        }
        // The subtitles over the shades and the panels: while the controls show, paused or playing, just above their foot
        // (the user, 8 December 2026: «No me gusta que desaparezcan los subtítulos al pausar y navegar por las opciones de
        // reproducción»; they had faded out under the controls, and before that risen 340 px to the picture's middle, «en
        // pausa, los subtítulos se ven en el centro»); beside a side panel at their own height, left of it, so a choice
        // made there can be judged, and left of the next episode's notice, which they crossed (an anime's ending sings its
        // lines over the credits); away where something else stands in their place: the pause's plot, the end's picture,
        // Episodios' row along the foot
        val covering = controls.panel == PanelKind.EPISODES
        val sidePanel = controls.panel != null && !covering
        Subtitles(playback, aside = when {
            sidePanel -> PANEL_ASIDE
            cardShown -> CARD_ASIDE
            else -> 0f
        }, hidden = controls.pauseScreen || covering || endShown, raised = raised, above = above)
        // The Temporizador's last minute (Kodyfin's toast): over whatever shows, until a key or the end; at the top's
        // middle, where nothing of the controls is
        Fades(playback.sleepWarning, Modifier.align(Alignment.TopCenter).padding(top = VideoGrid.PANEL_OUT.dp)) {
            FootNote(stringResource(R.string.sleep_warning), icon = Icons.moon, keys = stringResource(R.string.sleep_warning_key))
        }
        // Its end: the picture fades to black, slowly on purpose, before playback stops
        val night by animateFloatAsState(if (playback.sleeping) 1f else 0f,
            tween(if (playback.sleeping) SLEEP_FADE_MS.toInt() else Motion.FADE_MS, easing = LinearEasing), label = "night")
        if (night > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = night }.videoGround())
    }
}

/** How far into a title the dialogue is read ahead for ¿Qué me he perdido? (Kodyfin's recaps.PREFETCH). */
private const val PREFETCH_MS = 45_000L

/** Ponme al día's offer shows within this long of the start, or not at all (Kodyfin's two minutes). */
private const val OFFER_WITHIN_MS = 120_000L
/** And for this long of playback once up (Kodyfin's 10 s). */
private const val OFFER_SHOWN_MS = 10_000L

/**
 * The buttons a closing panel gives the focus back to, and the first one, which Down from the bar takes: ¿Qué me he
 * perdido? where it is offered ([missed]) and Reparto where someone's page can open ([cast]), null where they are not.
 */
internal class OsdPills(val play: FocusRequester, val audio: FocusRequester, val episodes: FocusRequester, val chapters: FocusRequester,
                        val missed: FocusRequester?, val cast: FocusRequester?, val info: FocusRequester,
                        val xray: FocusRequester?, val scenes: FocusRequester?)

/**
 * The controls (board 23), over the video's shade: at the top what plays it ([VideoTop]); at the foot, from the bottom up,
 * the controls as one group, the bar with its parts and its times, and what plays. At the right, level with its name, an
 * opening's skip and, while the video waits paused, ¿Quién es este? and Buscar una escena (Up from the bar). [onFoot] gets
 * the foot's top as it lays out, in the root's pixels: the subtitles keep just above it.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun Osd(controls: Controls, playback: Playback, bar: FocusRequester, pills: OsdPills, skipButton: FocusRequester,
                lastSkip: Array<Segment?>, onBar: (Boolean) -> Unit, onPanel: (PanelKind) -> Unit, onSkip: (Segment) -> Unit,
                onFoot: (Float) -> Unit) {
    val now = playback.nowPlaying
    val skip = controls.skip
    // Up from the bar: the skip where there is one, else the first of what a paused video offers
    val pausedFirst = if (playback.paused) pills.xray ?: pills.scenes else null
    var onPaused by remember { mutableStateOf(false) }
    LaunchedEffect(pausedFirst != null) {
        if (pausedFirst == null && onPaused) runCatching { bar.requestFocus() }
    }
    val chapters = remember(now?.chapters, controls.duration) { Chapters.rows(now?.chapters.orEmpty(), controls.duration) }
    // How much of its line the buttons at the right take: what plays ends before them (read as it is laid out)
    var offers by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().videoShade()) {
        VideoTop(controls, playback)
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = VideoGrid.SIDE.dp)
            .onGloballyPositioned { onFoot(it.positionInRoot().y) }) {
            Column(Modifier.align(Alignment.BottomStart).padding(bottom = VideoGrid.FOOT.dp)) {
                if (now != null) PlayingWords(now) { offers }
                OsdBar(controls, playback, chapters, bar, up = if (skip != null) skipButton else pausedFirst, down = pills.play, onBar)
                OsdButtons(controls, playback, chapters, pills, onPanel)
            }
            Row(Modifier.align(Alignment.BottomEnd).padding(bottom = VideoGrid.OFFER_FOOT.dp).onSizeChanged { offers = it.width }
                .focusProperties {
                    up = FocusRequester.Cancel
                    down = bar
                }, horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                Fades(pausedFirst != null) {
                    // What the paused picture offers, one strip
                    ButtonGroup(listOfNotNull(
                        pills.xray?.let { xray ->
                            // Iconos' ¿Quién es este? (someone, and a lens on someone else), not IA's spark: nothing of it goes to Gemini
                            GroupButton(Icons.who, stringResource(R.string.xray_title), Modifier.focusRequester(xray).focusProperties {
                                left = FocusRequester.Cancel
                                if (pills.scenes == null && skip == null) right = FocusRequester.Cancel
                            }, key = PanelKind.XRAY) { onPanel(PanelKind.XRAY) }
                        },
                        pills.scenes?.let { scenes ->
                            GroupButton(Icons.search, stringResource(R.string.scenes_title), Modifier.focusRequester(scenes).focusProperties {
                                if (pills.xray == null) left = FocusRequester.Cancel
                                if (skip == null) right = FocusRequester.Cancel
                            }, key = PanelKind.SCENES) { onPanel(PanelKind.SCENES) }
                        },
                    ), Modifier.onFocusChanged { onPaused = it.hasFocus })
                }
                // An opening that begins while the controls show brings its skip in as it would alone
                Fades(skip != null) {
                    (skip ?: lastSkip[0])?.let { segment ->
                        SkipOffer(segment, controls, alone = false, Modifier.focusRequester(skipButton).focusProperties {
                            if (pausedFirst == null) left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                        }) { onSkip(segment) }
                    }
                }
            }
        }
    }
}

/**
 * The top over a video (board 23): how it is («4K · HDR») on a tag at its left; at its right the time and, under it, when
 * it ends ([ends]: «Acaba a las 22:44», «y se apaga» with the Temporizador at its end), its moon and minutes before the
 * time while it is set. The words compose as they change, a minute at a time.
 */
@Composable
internal fun BoxScope.VideoTop(controls: Controls, playback: Playback, ends: Int = R.string.player_ends_at) {
    val now = playback.nowPlaying
    now?.video?.let { Tag(it, Modifier.padding(start = VideoGrid.SIDE.dp, top = VideoGrid.TAG_TOP.dp), onArt = true) }
    val time by remember(controls) { derivedStateOf { PlayerTime.clock(controls.clock) } }
    val until by remember(controls) {
        derivedStateOf { if (controls.duration > 0) PlayerTime.endsAt(controls.clock, controls.at, controls.duration) else null }
    }
    val asleep = playback.sleepsAfter(now?.title?.id)
    VideoClock(time, until?.let { stringResource(if (asleep) R.string.player_ends_at_sleep else ends, it) },
        sleep = playback.sleep?.let { sleepLeft(it, controls) })
}

/**
 * What plays at the foot (board 23): its logo where it has one, else its name, and under it the episode, or a film's
 * facts. [aside]: how much of its line its right end holds already, in pixels; the name ends before that.
 */
@Composable
internal fun PlayingWords(now: NowPlaying, modifier: Modifier = Modifier, aside: () -> Int = { 0 }) {
    Column(modifier) {
        PlayingLogo(now, PLAYING_LOGO_W, PLAYING_LOGO_H, Modifier.layout { measurable, constraints ->
            val held = aside().let { if (it > 0) it + Space.S32.dp.roundToPx() else 0 }
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = maxOf(0, constraints.maxWidth - held)))
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        })
        playingFacts(now)?.let { VideoFacts(it, Modifier.padding(top = VideoGrid.FACTS_GAP.dp)) }
    }
}

/** What plays' logo over the video, whole inside this; its name in a line where it has none. */
private const val PLAYING_LOGO_W = 420
private const val PLAYING_LOGO_H = 80

/** What plays in one line: an episode's, or a film's year, genres and length. */
@Composable
internal fun playingFacts(now: NowPlaying): String? {
    episodeLine(now)?.let { return it }
    val title = now.title
    return listOfNotNull(title.year?.toString(), title.genres.take(2).joinToString(" · ").ifEmpty { null },
        title.minutes?.let { spokenMinutes(it) }).joinToString(" · ").ifEmpty { null }
}

/**
 * The bar and its times (boards 23 and 16): the film moves it as it draws, and nothing composes. Up goes [up], to what the
 * right offers; [down], to the first button: left to Compose's search, the long bar's centre found the last one nearest
 * (on the TV a stray OK then opened ¿Qué me he perdido? and spent a Gemini request).
 */
@Composable
private fun OsdBar(controls: Controls, playback: Playback, chapters: List<Chapters.Row>, bar: FocusRequester, up: FocusRequester?,
                   down: FocusRequester, onBar: (Boolean) -> Unit) {
    val own = playback.nowPlaying?.chapters
    val duration = controls.duration
    val segments = playback.plan.segments
    val glide = rememberFocusGlide()
    var focused by remember { mutableStateOf(false) }
    val parts = remember(segments, duration) {
        segments.filter { it.kind == SegmentKind.INTRO || it.kind == SegmentKind.RECAP || it.kind == SegmentKind.OUTRO }
            .mapNotNull { it.part(duration) }
    }
    // The other chapters cut the bar; a part's own edges need no cut
    val marks = remember(own, segments, duration) {
        val edges = segments.flatMap { listOf(it.startMs, it.endMs) }.toSet()
        if (duration <= 0) emptyList() else own.orEmpty().filter { it.startMs > 0L && it.startMs !in edges }
            .map { it.startMs.toFloat() / duration }
    }
    Box(Modifier.padding(top = VideoGrid.BAR_GAP.dp)) {
        VideoTimeline({ controls.share(controls.at) }, Modifier
            .focusRequester(bar)
            .bumps()
            .onFocusChanged {
                focused = it.isFocused
                glide.focus(it.isFocused)
                onBar(it.isFocused)
            }
            .focusProperties {
                this.up = up ?: FocusRequester.Cancel
                this.down = down
            }
            .focusable(),
            loaded = { controls.share(controls.buffered) }, focus = { glide.value }, parts = parts, marks = marks)
        for (segment in segments) PartName(segment, controls)
    }
    VideoTimes({ PlayerTime.of(controls.at) }, { PlayerTime.left(controls.at, controls.duration) },
        Modifier.padding(top = VideoGrid.TIMES_GAP.dp)) { ChapterName(chapters, controls, focused) }
}

/** This part on the bar of something [duration] long, or none where it has no length there. */
private fun Segment.part(duration: Long): VideoPart? {
    if (duration <= 0) return null
    val from = (startMs.toFloat() / duration).coerceIn(0f, 1f)
    val to = (endMs.toFloat() / duration).coerceIn(0f, 1f)
    return if (to > from) VideoPart(from, to) else null
}

/** Over the bar, the names of the parts it marks (board 16): «Intro», and «Créditos en 1:12» until they come. */
@Composable
private fun PartName(segment: Segment, controls: Controls) {
    val part = segment.part(controls.duration) ?: return
    when (segment.kind) {
        SegmentKind.INTRO -> VideoPartLabel(stringResource(R.string.player_segment_intro), part)
        SegmentKind.OUTRO -> {
            val until by remember(segment, controls) {
                derivedStateOf { (segment.startMs - controls.at).takeIf { it > 0 }?.let { PlayerTime.of(it) } }
            }
            VideoPartLabel(until?.let { stringResource(R.string.player_credits_in, it) } ?: stringResource(R.string.player_segment_credits),
                part, end = true)
        }
        else -> Unit
    }
}

/**
 * Beside the time while the bar has the focus, the name of the chapter under the knob (Capítulos'), following it as the
 * steps add up: only a name of the file's own, never «Capítulo 4». It fades in and out with the bar's focus, the name it
 * had staying as it goes.
 */
@Composable
private fun ChapterName(rows: List<Chapters.Row>, controls: Controls, shown: Boolean) {
    val name by remember(rows, controls) { derivedStateOf { Chapters.nameAt(rows, controls.at) } }
    val fade by animateFloatAsState(if (shown && name != null) 1f else 0f, Motion.fade(), label = "chapter")
    val kept = remember { arrayOfNulls<String>(1) }
    name?.let { kept[0] = it }
    kept[0]?.let { VideoLine(it, Modifier.graphicsLayer {
        alpha = fade
        compositingStrategy = pageFade
    }) }
}

/**
 * The controls themselves (board 23), one group that never moves (the household, 28 December 2026: «son muy grandes, hay
 * muchos y hay que hacer mucho scroll»): every one an icon, the focused one with its word. No Más since 29 December (the
 * household: no longer needed): what its panel held is a button each, in the order they are reached for, Pausa, Audio y
 * subtítulos, Episodios, Siguiente, Capítulos, ¿Qué me he perdido?, Reparto and Información (with Versión and Detalles
 * técnicos). Each that opens a panel takes the focus back as it closes ([OsdPills]).
 */
@Composable
private fun OsdButtons(controls: Controls, playback: Playback, chapters: List<Chapters.Row>, pills: OsdPills, onPanel: (PanelKind) -> Unit) {
    val now = playback.nowPlaying
    // A film's or an episode's two chapters or more (never a channel's, a song's, a trailer's or a game's)
    val chaptersShown = chapters.isNotEmpty() && (now?.title?.kind == Kind.MOVIE || now?.title?.kind == Kind.EPISODE)
    // Each button keyed by what it is: Episodios, Capítulos and Siguiente come and go as what plays changes, and a
    // button's focus and light stay its own as they do (keyed by place, the next one took them)
    val buttons = listOfNotNull(
        GroupButton(if (playback.paused) Icons.play else Icons.pause,
            stringResource(if (playback.paused) R.string.resume else R.string.player_pause), key = "play",
            onClick = { controls.toggle() },
            modifier = Modifier.focusRequester(pills.play).focusProperties { left = FocusRequester.Cancel }),
        GroupButton(Icons.subs, stringResource(R.string.player_audio_subtitles), key = "tracks",
            onClick = { onPanel(PanelKind.TRACKS) }, modifier = Modifier.focusRequester(pills.audio)),
        // Beside Audio y subtítulos what plays has, its episodes and the next one, then its chapters
        if (now?.seriesId != null) GroupButton(Icons.rows, stringResource(R.string.player_buttons_episodes), key = "episodes",
            onClick = { onPanel(PanelKind.EPISODES) }, modifier = Modifier.focusRequester(pills.episodes)) else null,
        if (playback.next != null) GroupButton(Icons.skip, stringResource(R.string.player_next_episode), key = "next",
            onClick = { playback.playNext(auto = false) }) else null,
        if (chaptersShown) GroupButton(Icons.chapters, stringResource(R.string.player_chapters), key = "chapters",
            onClick = { onPanel(PanelKind.CHAPTERS) }, modifier = Modifier.focusRequester(pills.chapters)) else null,
        pills.missed?.let { missed ->
            GroupButton(Icons.spark, stringResource(R.string.player_missed), key = "missed",
                onClick = { onPanel(PanelKind.MISSED) }, modifier = Modifier.focusRequester(missed))
        },
        pills.cast?.takeIf { now?.cast.orEmpty().isNotEmpty() }?.let { cast ->
            GroupButton(Icons.users, stringResource(R.string.row_cast), key = "cast",
                onClick = { onPanel(PanelKind.CAST) }, modifier = Modifier.focusRequester(cast))
        },
        GroupButton(Icons.info, stringResource(R.string.player_buttons_info), key = "info", onClick = { onPanel(PanelKind.INFO) },
            modifier = Modifier.focusRequester(pills.info).focusProperties { right = FocusRequester.Cancel }),
    )
    ButtonGroup(buttons, Modifier.padding(top = VideoGrid.GROUP_GAP.dp).focusProperties { down = FocusRequester.Cancel })
}

/** "T1 · E5 · Espectros de los difuntos" for an episode; nothing for a film. */
@Composable
internal fun episodeLine(now: NowPlaying): String? {
    val title = now.title
    if (title.kind != Kind.EPISODE) return null
    val numbers = if (title.season != null && title.episode != null) {
        stringResource(R.string.season_episode, title.season, title.episode)
    } else null
    return listOfNotNull(numbers, title.episodeName).joinToString(" · ").ifEmpty { null }
}

/** The title's logo kept whole from the left within [width]x[height]; its name where it has none, or a dark one. */
@Composable
internal fun PlayingLogo(now: NowPlaying, width: Int, height: Int, modifier: Modifier) =
    PlayerLogo(now.title.logo, now.title.name, width, height, modifier)
