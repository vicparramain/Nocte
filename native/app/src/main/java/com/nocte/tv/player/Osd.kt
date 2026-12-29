package com.nocte.tv.player

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nocte.tv.Out
import com.nocte.tv.Edition
import com.nocte.tv.R
import com.nocte.tv.anime.Filler
import com.nocte.tv.NocteApp
import com.nocte.tv.ai.AiSubsWhy
import com.nocte.tv.ai.SubtitleText
import com.nocte.tv.ai.Xray
import com.nocte.tv.ai.CatchUpView
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.NowPlaying
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.jellyfin.spokenRating
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.BegunBar
import com.nocte.tv.ui.look.ButtonGroup
import com.nocte.tv.ui.look.CARD_BAR_IN
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.ListRow
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MetaLine
import com.nocte.tv.ui.look.PlayerStyles
import com.nocte.tv.ui.look.CARD_BAR
import com.nocte.tv.ui.look.CARD_RADIUS
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.RatingStar
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.appendRating
import com.nocte.tv.ui.look.chosenFrame
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.pillBar
import java.text.DecimalFormatSymbols
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.bumps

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
private const val OSD_MS = Motion.FADE_MS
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
internal fun PlayerControls(playback: Playback, rest: FocusRequester, covered: Boolean = false,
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
    val raised by animateFloatAsState(if (controls.shown && playback.started && foot > 0f) 1f else 0f, tween(OSD_MS),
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
        if (covered) return@LaunchedEffect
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
            show(bar)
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
        Box(Modifier.size(PlayerGrid.SINK.dp).focusRequester(rest).onFocusChanged { onRest = it.isFocused }.focusable())
        AnimatedVisibility(controls.shown && playback.started, enter = fadeIn(tween(OSD_MS)), exit = fadeOut(tween(OSD_MS))) {
            Osd(controls, playback, bar, OsdPills(playPill, audioPill, episodesPill, chaptersPill,
                missedPill.takeIf { canAskMissed }, castPill.takeIf { onPerson != null }, infoPill,
                xrayPill.takeIf { canXray }, scenesPill.takeIf { canFindScenes }),
                skipInOsd, lastSkip, rise,
                onBar = { onBar = it }, onPanel = { openPanel(it) },
                onSkip = { segment ->
                    runCatching { bar.requestFocus() }
                    controls.skipPast(segment)
                },
                onFoot = { foot = it })
        }
        AnimatedVisibility(skipAlone, enter = fadeIn(tween(RISE_MS, easing = SOFT)), exit = fadeOut(tween(160))) {
            Box(Modifier.fillMaxSize()) {
                (controls.skip ?: lastSkip[0])?.let { segment ->
                    SkipButton(segment, controls.position, skipAloneButton, Modifier.align(Alignment.TopEnd)
                        .padding(top = PlayerGrid.OVER_BAR.dp, end = EDGE.dp)
                        .animateEnterExit(enter = slideInVertically(tween(RISE_MS, easing = SOFT)) { rise }, exit = ExitTransition.None),
                        onSkip = { controls.skipPast(segment) })
                }
            }
        }
        // After a skip by itself: Intro saltada and Ver la intro, where Saltar intro shows
        AnimatedVisibility(undoAlone, enter = fadeIn(tween(RISE_MS, easing = SOFT)), exit = fadeOut(tween(160))) {
            Box(Modifier.fillMaxSize()) {
                (controls.undo ?: lastUndo[0])?.let { part ->
                    TakeBackButton(part, undoButton, Modifier.align(Alignment.TopEnd)
                        .padding(top = PlayerGrid.OVER_BAR.dp, end = EDGE.dp)
                        .animateEnterExit(enter = slideInVertically(tween(RISE_MS, easing = SOFT)) { rise }, exit = ExitTransition.None),
                        onTakeBack = { controls.takeBack() })
                }
            }
        }
        // Ponme al día's offer, bottom left in Saltar intro's look, where nothing else of the player sits
        AnimatedVisibility(offerAlone, enter = fadeIn(tween(RISE_MS, easing = SOFT)), exit = fadeOut(tween(160))) {
            Box(Modifier.fillMaxSize()) {
                playback.catchUpOffer?.let { view ->
                    CatchUpOffer(view, offerButton, Modifier.align(Alignment.TopStart)
                        .padding(top = PlayerGrid.OVER_BAR.dp, start = EDGE.dp)
                        .animateEnterExit(enter = slideInVertically(tween(RISE_MS, easing = SOFT)) { rise }, exit = ExitTransition.None),
                        onOpen = {
                            Out.i("player: ponme al día from its offer")
                            offering = false
                            openPanel(PanelKind.CATCH_UP)
                        })
                }
            }
        }
        AnimatedVisibility(cardShown, enter = fadeIn(tween(RISE_MS, easing = SOFT)), exit = fadeOut(tween(160))) {
            NextCard(controls, playback, asking, cardFirst, rise,
                onNow = { playback.playNext(auto = false) },
                onCredits = { controls.cardAway = true },
                onLeave = { playback.stop("left") })
        }
        AnimatedVisibility(endShown, enter = fadeIn(tween(RISE_MS, easing = SOFT)), exit = fadeOut(tween(160))) {
            // A card's OK: playback stops (Jellyfin hears where) and its page opens where the film was started from
            EndPanel(end, playback, rise, onOpen?.let { open ->
                { title ->
                    Out.i("end: a card opened")
                    playback.stop("opened")
                    open(title)
                }
            })
        }
        AnimatedVisibility(controls.pauseScreen, enter = fadeIn(tween(300)), exit = fadeOut(tween(200))) {
            PauseScreen(controls, playback)
        }
        AnimatedVisibility(controls.panel == PanelKind.TRACKS, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            TracksPanel(controls, playback)
        }
        AnimatedVisibility(controls.panel == PanelKind.EPISODES, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            EpisodesPanel(controls, playback, onPick = { pickEpisode(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.CHAPTERS, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            ChaptersPanel(controls, playback, onPick = { row, of -> pickChapter(row, of) })
        }
        AnimatedVisibility(controls.panel == PanelKind.INFO, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            InfoPanel(controls, playback, onTracks = { openPanel(PanelKind.TRACKS) }, onCopy = { pickCopy(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.CAST, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            CastPanel(playback, covered, onPerson = { openPerson(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.MISSED, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            // Where the video was paused as it opened: what it tells ends there
            val at = remember { controls.position }
            MissedScreen(playback, at, onResume = { resumeFromMissed() })
        }
        // The recap the offer made, over the video it paused: Seguir viendo and Back play it again
        AnimatedVisibility(controls.panel == PanelKind.CATCH_UP, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            val now = playback.nowPlaying
            val view = playback.catchUpOffer
            if (now != null && view != null) OfferedCatchUp(now.title, now.seriesId == null, view, onResume = { resumeFromMissed() })
        }
        AnimatedVisibility(controls.panel == PanelKind.XRAY, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            XrayPanel(controls, playback, covered, PausedPills(canXray, canFindScenes), onPerson = { openPerson(it) })
        }
        AnimatedVisibility(controls.panel == PanelKind.SCENES, enter = fadeIn(tween(PANEL_MS, easing = SOFT)),
            exit = fadeOut(tween(FADE_MS))) {
            ScenesPanel(controls, playback, PausedPills(canXray, canFindScenes), onJump = { jumpTo(it) })
        }
        // The subtitles over the dims and the panels: while the controls show, paused or playing, just above their foot
        // (the user, 8 December 2026: «No me gusta que desaparezcan los subtítulos al pausar y navegar por las opciones de
        // reproducción»; they had faded out under the controls, and before that risen 340 px to the picture's middle, «en
        // pausa, los subtítulos se ven en el centro»); beside a side panel at their own height, left of it, so a choice
        // made there can be judged, and left of the next episode's card, which they crossed (an anime's ending sings its
        // lines over the credits); away while a screen covers the picture (the pause screen, ¿Qué me he perdido?), under
        // the end panel and under Episodios' row along the foot, where they stood
        val covering = controls.panel == PanelKind.MISSED || controls.panel == PanelKind.CATCH_UP || controls.panel == PanelKind.EPISODES
        val sidePanel = controls.panel != null && !covering
        Subtitles(playback, aside = when {
            sidePanel -> PANEL_ASIDE
            cardShown -> CARD_ASIDE
            else -> 0f
        }, hidden = controls.pauseScreen || covering || endShown, raised = raised, above = above)
        // The Temporizador's last minute (Kodyfin's toast): over whatever shows, until a key or the end; at the top's
        // middle, level with the controls' status, where nothing of theirs is
        AnimatedVisibility(playback.sleepWarning, Modifier.align(Alignment.TopCenter).padding(top = CAPSULE_TOP.dp),
            enter = fadeIn(tween(RISE_MS, easing = SOFT)), exit = fadeOut(tween(160))) {
            SleepWarning()
        }
        // Its end: the picture fades to black, slowly on purpose, before playback stops
        val night by animateFloatAsState(if (playback.sleeping) 1f else 0f,
            tween(if (playback.sleeping) SLEEP_FADE_MS.toInt() else 200, easing = LinearEasing), label = "night")
        if (night > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = night }.background(Look.Player.night))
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
 * The controls (docs/redesign: Reproductor): at the top, how it plays and when it ends, and under how it plays what
 * plays (its logo and an episode's line) with, while the video waits paused, ¿Quién es este? and Buscar una escena; at
 * the foot only what must be there: an opening's skip, the bar with the parts the chapters name, the times and the
 * pills. What plays left the foot (8 December 2026, as Netflix and Disney+ keep it at the top) so the subtitles keep
 * their place just over it: [onFoot] gets the foot's top as it lays out, in the root's pixels.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun Osd(controls: Controls, playback: Playback, bar: FocusRequester, pills: OsdPills, skipButton: FocusRequester,
                lastSkip: Array<Segment?>, rise: Int, onBar: (Boolean) -> Unit, onPanel: (PanelKind) -> Unit, onSkip: (Segment) -> Unit,
                onFoot: (Float) -> Unit) {
    val now = playback.nowPlaying
    val position = controls.target ?: controls.position
    val duration = controls.duration
    val skip = controls.skip
    // ¿Quién es este? and Buscar una escena wait under what plays while the video waits paused (QuienEsEste): Up from the bar
    val pausedFirst = if (playback.paused) pills.xray ?: pills.scenes else null
    val xrayShown = pausedFirst != null
    var xrayFocused by remember { mutableStateOf(false) }
    LaunchedEffect(xrayShown) {
        if (!xrayShown && xrayFocused) runCatching { bar.requestFocus() }
    }
    Box(Modifier.fillMaxSize()) {
        VideoShades(top = TOP_SHADE)
        Column(Modifier.offset(EDGE.dp, PlayerGrid.TOP.dp)) {
            // How it plays (no name: Inicio dropped it too, the household, 28 December 2026: «no aporta nada»)
            Row(Modifier.height(TOP_LINE.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(listOfNotNull(stringResource(R.string.player_direct), now?.video).joinToString(" · "),
                    style = PlayerStyles.status.copy(shadow = Cinema.shadow), maxLines = 1)
            }
            if (now != null) {
                PlayingLogo(now, 320, 80, Modifier.padding(top = PlayerGrid.WORDS.dp))
                episodeLine(now)?.let { line ->
                    BasicText(line, style = PlayerStyles.episode, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = PlayerGrid.NEAR.dp).width(PlayerGrid.WORDS_W.dp))
                }
            }
            AnimatedVisibility(xrayShown, Modifier.padding(top = PlayerGrid.BLOCK.dp), enter = fadeIn(tween(FADE_MS)), exit = fadeOut(tween(FADE_MS))) {
                Row(Modifier.onFocusChanged { xrayFocused = it.hasFocus }.focusProperties {
                    up = FocusRequester.Cancel
                    down = bar
                }, horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                    pills.xray?.let { xray ->
                        // Iconos' ¿Quién es este? (someone, and a lens on someone else), not IA's spark: nothing of it goes to Gemini
                        OsdPill(stringResource(R.string.xray_title), Icons.who, onClick = { onPanel(PanelKind.XRAY) },
                            Modifier.focusRequester(xray).focusProperties {
                                left = FocusRequester.Cancel
                                if (pills.scenes == null) right = FocusRequester.Cancel
                            })
                    }
                    pills.scenes?.let { scenes ->
                        OsdPill(stringResource(R.string.scenes_title), Icons.search, onClick = { onPanel(PanelKind.SCENES) },
                            Modifier.focusRequester(scenes).focusProperties {
                                if (pills.xray == null) left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            })
                    }
                }
            }
        }
        // Top right, as Inicio's status: when this one ends ("y se apaga" with the Temporizador at its end, Kodyfin's) and
        // the clock, brighter; while the Temporizador is set, its moon and minutes left after a dot
        val sleep = playback.sleep
        if (duration > 0 || sleep != null) {
            ClockCapsule(Modifier.align(Alignment.TopEnd)) {
                if (duration > 0) {
                    val ends = stringResource(if (playback.sleepsAfter(now?.title?.id)) R.string.player_ends_at_sleep
                        else R.string.player_ends_at, PlayerTime.endsAt(controls.clock, position, duration))
                    val clock = PlayerTime.clock(controls.clock)
                    val line = stringResource(R.string.player_status, ends, clock)
                    BasicText(remember(line, clock) { brighter(line, clock) }, style = STATUS, maxLines = 1)
                }
                if (sleep != null) {
                    if (duration > 0) CapsuleRule()
                    Icon(Icons.moon, Look.Dark.body, size = 22.dp)
                    BasicText(sleepLeft(sleep, controls.clock), style = STATUS, maxLines = 1)
                }
            }
        }
        // The foot, laid out from the bottom up (the pills at 940, the times at 888, the bar at 850 under its parts' names
        // at 828, the skip 14 over them): its top is where the subtitles keep above
        val segments = playback.plan.segments
        val named = duration > 0 && segments.any { it.kind == SegmentKind.INTRO || it.kind == SegmentKind.OUTRO }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(bottom = FOOT_BOTTOM.dp)
            .onGloballyPositioned { onFoot(it.positionInRoot().y) }) {
            // An opening that begins while the controls show brings its skip in as it would alone
            AnimatedVisibility(skip != null, Modifier.align(Alignment.End).padding(end = EDGE.dp, bottom = PlayerGrid.NEAR.dp),
                enter = fadeIn(tween(RISE_MS, easing = SOFT)), exit = fadeOut(tween(160))) {
                (skip ?: lastSkip[0])?.let { segment ->
                    SkipButton(segment, controls.position, skipButton,
                        Modifier.animateEnterExit(enter = slideInVertically(tween(RISE_MS, easing = SOFT)) { rise }, exit = ExitTransition.None),
                        onSkip = { onSkip(segment) }, below = bar)
                }
            }
            // The chapters Capítulos lists: its pill, and the name of the one under the knob while the bar has the focus
            val chapterRows = remember(now?.chapters, duration) { Chapters.rows(now?.chapters.orEmpty(), duration) }
            var barFocused by remember { mutableStateOf(false) }
            Box {
                if (named) SegmentLabels(segments, duration, Modifier.padding(start = EDGE.dp))
                SeekBar(position, controls.buffered, duration, now?.chapters.orEmpty(), segments, bar, if (skip != null) skipButton else pausedFirst,
                    pills.play, { focused ->
                        barFocused = focused
                        onBar(focused)
                    }, Modifier.padding(start = (EDGE - KNOB_ROOM).dp, top = if (named) PlayerGrid.WORDS.dp else 0.dp))
            }
            Box(Modifier.fillMaxWidth().padding(start = EDGE.dp, end = EDGE.dp, top = PlayerGrid.TIGHT.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(PlayerTime.of(position), style = PlayerStyles.time)
                    ChapterName(Chapters.nameAt(chapterRows, position), barFocused)
                }
                BasicText(PlayerTime.left(position, duration), style = PlayerStyles.timeLeft, modifier = Modifier.align(Alignment.TopEnd))
            }
            // One strip that never moves (the household, 28 December 2026: «son muy grandes, hay muchos y hay que hacer mucho
            // scroll»): the kit's connected group (Material 3 Expressive's, at Nocte's restraint), every button as an icon on
            // one glass, the focused one showing its word. No Más since 29 December (the household: no longer needed): what
            // its panel held is a button each, in the order they are reached for, Play, Audio y subtítulos, Episodios,
            // Siguiente, Capítulos, ¿Qué me he perdido?, Reparto and Información (with Versión and Detalles técnicos). Each
            // that opens a panel takes the focus back as it closes ([OsdPills]). Right from the last would find the skip, up
            // at the right: it goes nowhere
            val hasNext = playback.next != null
            val episodes = now?.seriesId != null
            // A film's or an episode's two chapters or more (never a channel's, a song's, a trailer's or a game's)
            val chaptersShown = chapterRows.isNotEmpty() && (now?.title?.kind == Kind.MOVIE || now?.title?.kind == Kind.EPISODE)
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
                if (episodes) GroupButton(Icons.list, stringResource(R.string.player_buttons_episodes), key = "episodes",
                    onClick = { onPanel(PanelKind.EPISODES) }, modifier = Modifier.focusRequester(pills.episodes)) else null,
                if (hasNext) GroupButton(Icons.skip, stringResource(R.string.player_next_episode), key = "next",
                    onClick = { playback.playNext(auto = false) })
                else null,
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
            ButtonGroup(buttons, Modifier.padding(start = EDGE.dp, end = EDGE.dp, top = PlayerGrid.BLOCK.dp)
                .focusProperties { down = FocusRequester.Cancel })
        }
    }
}

/** The shade under the top's lines (Reproductor's .osdt, 240 high), reaching down past what plays now it is there too. */
private const val TOP_SHADE = 380
/** The status top right, the clock brighter in it. */
private val STATUS = PlayerStyles.clock.copy(shadow = Cinema.shadow)

/** [line] with its [part] (the clock, at its end) brighter and bolder, as Inicio's time beside its weather. */
private fun brighter(line: String, part: String): AnnotatedString = buildAnnotatedString {
    append(line)
    val at = line.lastIndexOf(part)
    if (at >= 0 && part.isNotEmpty()) addStyle(SpanStyle(color = Look.Dark.text, fontWeight = PlayerStyles.time.fontWeight), at, at + part.length)
}
/** The foot's last line, the pills, ends this far over the screen's foot. */
private const val FOOT_BOTTOM = 72
/** The bar's track between the margins, and the room the knob takes past each of its ends. */
private const val TRACK_W = 1920 - 2 * EDGE
private const val KNOB_ROOM = 12

/**
 * Beside the time while the bar has the focus, the name of the chapter under the knob (Capítulos'), following it as the
 * steps add up: only a name of the file's own, never «Capítulo 4». It comes and goes with the bar's focus ([FADE_MS]),
 * the name it had staying as it fades out.
 */
@Composable
private fun ChapterName(name: String?, shown: Boolean) {
    val fade by animateFloatAsState(if (shown && name != null) 1f else 0f, tween(FADE_MS), label = "chapter")
    val kept = remember { arrayOfNulls<String>(1) }
    if (name != null) kept[0] = name
    val text = kept[0] ?: return
    BasicText("· $text", style = PlayerStyles.timeLeft, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = PlayerGrid.TIGHT.dp).widthIn(max = CHAPTER_NAME_W.dp).graphicsLayer { alpha = fade })
}

/** The chapter's name keeps clear of the time left at the bar's right end. */
private const val CHAPTER_NAME_W = 1100

/** Over the bar, the names of the parts it marks (docs/redesign: Reproductor's Intro and Créditos). */
@Composable
private fun SegmentLabels(segments: List<Segment>, duration: Long, modifier: Modifier) {
    Box(modifier.width(TRACK_W.dp).height(CHAPTER_LINE_H.dp)) {
        for (segment in segments) {
            val label = when (segment.kind) {
                SegmentKind.INTRO -> R.string.player_segment_intro
                SegmentKind.OUTRO -> R.string.player_segment_credits
                else -> null
            } ?: continue
            val start = (TRACK_W.toFloat() * segment.startMs / duration).roundToInt()
            val end = (TRACK_W.toFloat() * segment.endMs.coerceAtMost(duration) / duration).roundToInt()
            // Sentence case, as every label of Nocte's
            val text = stringResource(label)
            // The opening's name starts where it starts, the credits' ends where they end (over the part each names)
            if (segment.kind == SegmentKind.OUTRO) {
                BasicText(text, style = SEGMENT_LABEL, maxLines = 1,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = (TRACK_W - end).coerceAtLeast(0).dp))
            } else {
                BasicText(text, style = SEGMENT_LABEL, maxLines = 1, modifier = Modifier.offset(x = start.dp))
            }
        }
    }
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

/**
 * The seek bar (docs/redesign: .seek), white at its levels ([BAR_PLAYED]): the track, what has loaded, the parts the
 * chapters name (.seg) under what has played, the other chapters' ticks and the dot, which grows while the bar has the
 * focus. 12 px of room each side for the dot at the ends. Up goes to the skip when it shows; Down to the first pill,
 * play and pause: left to Compose's search, the long bar's centre found the last pill nearest (on the TV a stray OK then
 * opened ¿Qué me he perdido? and spent a Gemini request).
 */
@Composable
private fun SeekBar(position: Long, buffered: Long, duration: Long, chapters: List<Chapter>, segments: List<Segment>,
                    bar: FocusRequester, skip: FocusRequester?, firstPill: FocusRequester, onBar: (Boolean) -> Unit,
                    modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (focused) 1f else 0f, tween(FADE_MS), label = "knob")
    // A part's own edges need no tick
    val edges = remember(segments) { segments.flatMap { listOf(it.startMs, it.endMs) }.toSet() }
    Box(modifier.width((TRACK_W + 2 * KNOB_ROOM).dp).height(PlayerGrid.BAR_BOX.dp)
        .focusRequester(bar)
        .bumps()
        .onFocusChanged {
            focused = it.isFocused
            onBar(it.isFocused)
        }
        .focusProperties {
            up = skip ?: FocusRequester.Cancel
            down = firstPill
        }
        .focusable()
        .drawBehind {
            val unit = 1.dp.toPx()
            val left = KNOB_ROOM * unit
            val width = TRACK_W * unit
            // Nocte's bar: a pill (every bar that runs is one, the household, 29 December 2026), thicker while it has
            // the focus, its middle the box's
            val height = (TRACK_REST + (TRACK_FOCUSED - TRACK_REST) * grow) * unit
            val middle = size.height / 2
            val top = middle - height / 2
            val corner = CornerRadius(height / 2)
            // White at three levels: the rest, what has loaded, what has played (never the theme's light)
            drawRoundRect(BAR_TRACK, Offset(left, top), Size(width, height), corner)
            val loaded = if (duration > 0) (buffered.toFloat() / duration).coerceIn(0f, 1f) else 0f
            if (loaded > 0f) drawRoundRect(BAR_LOADED, Offset(left, top), Size(maxOf(height, width * loaded), height), corner)
            if (duration > 0) for (segment in segments) {
                if (segment.kind != SegmentKind.INTRO && segment.kind != SegmentKind.RECAP && segment.kind != SegmentKind.OUTRO) continue
                val from = left + width * (segment.startMs.toFloat() / duration).coerceIn(0f, 1f)
                val to = left + width * (segment.endMs.toFloat() / duration).coerceIn(0f, 1f)
                if (to - from < unit) continue
                // Each part its own pill inside the track, at least as long as the track is high (the household, 29
                // December 2026: «las barras de progreso ... cuadrangular en los bordes»)
                val long = maxOf(height, to - from)
                drawRoundRect(Look.Player.segment, Offset(minOf(from, left + width - long), top), Size(long, height), corner)
            }
            val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
            if (fraction > 0f) drawRoundRect(BAR_PLAYED, Offset(left, top), Size(maxOf(height, width * fraction), height), corner)
            if (duration > 0) for (chapter in chapters) {
                if (chapter.startMs <= 0L || chapter.startMs in edges) continue
                val x = left + width * (chapter.startMs.toFloat() / duration)
                if (x < left + width - 2 * unit) {
                    drawRoundRect(BAR_TICK, Offset(x - unit, middle - 7 * unit), Size(2 * unit, 14 * unit), CornerRadius(unit))
                }
            }
            playhead(left + width * fraction, middle, grow)
        })
}

/** The bar's thickness at rest and focused, in board pixels. */
private const val TRACK_REST = PlayerGrid.BAR
private const val TRACK_FOCUSED = 10

/** The names over the bar of the parts it marks: Intro and Créditos, sentence case. */
private val SEGMENT_LABEL = PlayerStyles.segmentLabel.copy(shadow = Cinema.shadow)

/**
 * Saltar intro (docs/redesign: Reproductor): how long the part has left, and the button, focused as it
 * comes. It rises 16 px as it fades in (Movimiento: Saltar intro, siguiente episodio).
 */
@Composable
private fun SkipButton(segment: Segment, position: Long, focus: FocusRequester, modifier: Modifier, onSkip: () -> Unit,
                       below: FocusRequester? = null) {
    val intro = segment.kind == SegmentKind.INTRO
    val remaining = PlayerTime.of((segment.endMs - position).coerceAtLeast(0L))
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        BasicText(stringResource(if (intro) R.string.player_intro_ends else R.string.player_recap_ends, remaining),
            style = PlayerStyles.skipNote.copy(shadow = Cinema.shadow), maxLines = 1)
        // Alone it keeps the focus; over the controls Down goes to the bar
        // The one thing the moment asks: the primary, filled with the theme's light
        PlayerButton(stringResource(if (intro) R.string.player_skip_intro else R.string.player_skip_recap), Icons.skip,
            primary = true, onClick = onSkip, modifier = Modifier.focusRequester(focus).focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
                up = FocusRequester.Cancel
                down = below ?: FocusRequester.Cancel
            })
    }
}

/**
 * After a part skipped by itself (Kodyfin's): "Intro saltada" and Ver la intro, focused as it comes, in Saltar
 * intro's place and look.
 */
@Composable
private fun TakeBackButton(part: Segment, focus: FocusRequester, modifier: Modifier, onTakeBack: () -> Unit) {
    val intro = part.kind == SegmentKind.INTRO
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        BasicText(stringResource(if (intro) R.string.player_intro_skipped else R.string.player_recap_skipped),
            style = PlayerStyles.skipNote.copy(shadow = Cinema.shadow), maxLines = 1)
        PlayerButton(stringResource(if (intro) R.string.player_watch_intro else R.string.player_watch_recap), Icons.restart,
            onClick = onTakeBack, modifier = Modifier.focusRequester(focus).focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
                up = FocusRequester.Cancel
                down = FocusRequester.Cancel
            })
    }
}

/**
 * Ponme al día's offer at playback (Kodyfin's): Ponme al día and "Lo dejaste hace 12 días", focused as it comes, in
 * Saltar intro's look mirrored at the foot's left, where nothing else of the player sits.
 */
@Composable
private fun CatchUpOffer(view: CatchUpView, focus: FocusRequester, modifier: Modifier, onOpen: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        PlayerButton(stringResource(R.string.catch_up), Icons.spark, onClick = onOpen,
            modifier = Modifier.focusRequester(focus).focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
                up = FocusRequester.Cancel
                down = FocusRequester.Cancel
            })
        leftAgo(view.lastPlayed)?.let { ago ->
            BasicText(ago.replaceFirstChar { it.uppercaseChar() }, style = PlayerStyles.skipNote.copy(shadow = Cinema.shadow), maxLines = 1)
        }
    }
}

/** The next episode's card grows by this line past a run of filler (Kodyfin's 240 px card). */
private const val SKIPPED_LINE = 32
/**
 * The card: 800 by 224, its right edge at the right margin and its foot 96 over the screen's, a panel's corners
 * ([PANEL_RADIUS]); its words start [NEXT_TEXT] in, right of the still, and keep [NEXT_TEXT_W].
 */
private const val NEXT_W = 800
internal const val NEXT_H = 224
internal const val NEXT_X = 1920 - EDGE - NEXT_W
internal const val NEXT_Y = 1080 - 96 - NEXT_H
private const val NEXT_RADIUS = PANEL_RADIUS
private const val NEXT_TEXT = 356
private const val NEXT_TEXT_W = NEXT_W - NEXT_TEXT - 28

/**
 * The next episode's card (docs/redesign: ReproductorSiguiente) as the credits begin: its still, a count
 * of the seconds left, its name and number, Ver ahora and Ver créditos, and a line that grows a second at a
 * time (a pause holds it). The third episode in a row with no key, or an hour and a half with none, asks
 * ¿Sigues ahí? instead ([StillThere]): no count, Seguir viendo and Salir.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun AnimatedVisibilityScope.NextCard(controls: Controls, playback: Playback, asking: Boolean, first: FocusRequester,
                                             rise: Int, onNow: () -> Unit, onCredits: () -> Unit, onLeave: () -> Unit) {
    val episode = playback.next ?: return
    val now = playback.nowPlaying
    // Past a run of filler (Saltar episodios de relleno) the card grows by a quiet line, its foot where it was
    val skipped = playback.nextSkips
    val grow = if (skipped != null) SKIPPED_LINE else 0
    val context = LocalPlatformContext.current
    Box(Modifier.fillMaxSize()) {
        now?.let { playing ->
            val numbers = playing.title.season?.let { season ->
                playing.title.episode?.let { number -> stringResource(R.string.season_episode, season, number) }
            }
            val credits = numbers ?: playing.title.episodeName
            if (credits != null) {
                VideoEyebrow(stringResource(R.string.player_credits_of, credits), Modifier.offset(EDGE.dp, PlayerGrid.TOP.dp),
                    color = Look.Dark.body)
            }
        }
        // It rises 16 px as it fades in (Movimiento: Saltar intro, siguiente episodio)
        Box(Modifier.offset(NEXT_X.dp, (NEXT_Y - grow).dp)
            .animateEnterExit(enter = slideInVertically(tween(RISE_MS, easing = SOFT)) { rise }, exit = ExitTransition.None)) {
            Box(Modifier.size(NEXT_W.dp, (NEXT_H + grow).dp)
                .videoGlass(NEXT_RADIUS.dp)
                .clip(RoundedCornerShape(NEXT_RADIUS.dp))) {
                val request = remember(episode.still) {
                    episode.still?.let {
                        ImageRequest.Builder(context).data(it).size(Server.LANDSCAPE_W, Server.LANDSCAPE_H).build()
                    }
                }
                Box(Modifier.offset(NEXT_PIC_X.dp, NEXT_PIC_Y.dp).size(NEXT_PIC_W.dp, NEXT_PIC_H.dp).clip(RoundedCornerShape(CARD_RADIUS.dp)).background(Look.Dark.chip)) {
                    if (request != null) {
                        AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize())
                    }
                }
                val eyebrow = when {
                    asking -> stringResource(R.string.player_still_there)
                    // Sin cuenta atrás, or credits that may have a scene after them: the card only says what comes
                    !controls.counting -> stringResource(R.string.player_next_episode)
                    else -> stringResource(R.string.player_next_in, controls.countdown)
                }
                // ¿Sigues ahí? asks, so it reads as the card's words do; the countdown is a quieter label
                Caps(eyebrow, EYEBROW, if (asking) Look.Dark.text else Look.Dark.body, Modifier.offset(NEXT_TEXT.dp, NEXT_EYEBROW_Y.dp).width(NEXT_TEXT_W.dp))
                val name = listOfNotNull(episode.number?.toString(), episode.name).joinToString(" · ")
                BasicText(name, style = PlayerStyles.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.offset(NEXT_TEXT.dp, NEXT_TITLE_Y.dp).width(NEXT_TEXT_W.dp))
                val numbers = if (episode.season != null && episode.number != null) {
                    stringResource(R.string.season_episode, episode.season, episode.number)
                } else null
                val meta = listOfNotNull(numbers, episode.minutes?.let { spokenMinutes(it) }).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    BasicText(meta, style = PlayerStyles.cardMeta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.offset(NEXT_TEXT.dp, NEXT_LINE_Y.dp).width(NEXT_TEXT_W.dp))
                }
                if (skipped != null) {
                    val words = LocalContext.current
                    val span = Filler.span(skipped, { words.getString(R.string.filler_episode, it) },
                        { season, number -> words.getString(R.string.filler_episode_ref, season, number) })
                    BasicText(stringResource(if (skipped.recap) R.string.recap_skipped else R.string.filler_skipped, span),
                        style = PlayerStyles.cardMeta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.offset(NEXT_TEXT.dp, NEXT_COUNT_Y.dp).width(NEXT_TEXT_W.dp))
                }
                Row(Modifier.offset(NEXT_TEXT.dp, (130 + grow).dp).focusProperties {
                    up = FocusRequester.Cancel
                    down = FocusRequester.Cancel
                }, horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                    // What the card offers first, filled with the theme's light; the other on the card's glass
                    ActionPill(stringResource(if (asking) R.string.player_keep_watching else R.string.player_watch_now), Icons.play,
                        onClick = onNow, primary = true,
                        modifier = Modifier.focusRequester(first).focusProperties { left = FocusRequester.Cancel })
                    ActionPill(stringResource(if (asking) R.string.player_leave else R.string.player_watch_credits), null,
                        onClick = if (asking) onLeave else onCredits,
                        modifier = Modifier.focusProperties { right = FocusRequester.Cancel })
                }
                if (!asking && controls.counting) {
                    // A second at a time, as the count goes (only scale: Motion)
                    val total = controls.countdownTotal
                    val done by animateFloatAsState((total - controls.countdown).toFloat() / total, tween(300),
                        label = "count")
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .padding(start = NEXT_PIC_X.dp, end = NEXT_PIC_X.dp, bottom = CARD_BAR_IN.dp)
                        .height(CARD_BAR.dp)
                        .drawBehind { pillBar(done, BAR_TRACK, BAR_PLAYED) })
                }
            }
        }
    }
}

/**
 * The player's button: the kit's ([ActionPill]), its icon and its word; [primary], the one thing a moment asks (Saltar
 * intro, Seguir viendo), filled with the theme's light. Its glass the tint over the video (PlayerScreen gives no frost).
 */
@Composable
internal fun PlayerButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier,
                         primary: Boolean = false) {
    ActionPill(label, icon, onClick, modifier, primary = primary)
}

/**
 * The controls' pill: the kit's compact one ([SelectChip], 56 high), its icon and its word, the player's size, lower than
 * the kit's buttons so a row of them sits under the bar. [on]: the one whose panel is open (QuienEsEste), the kit's
 * selected look.
 */
@Composable
internal fun OsdPill(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = false) {
    SelectChip(label, on, onClick, modifier, icon = icon)
}

/**
 * The pause screen (docs/redesign: ReproductorPausa), as Netflix's: the paused frame dimmed, more on the
 * left, and what plays: its logo, the facts, the plot in four lines, where it is and when it would end.
 */
@Composable
private fun PauseScreen(controls: Controls, playback: Playback) {
    val now = playback.nowPlaying ?: return
    val title = now.title
    val duration = controls.duration
    Box(Modifier.fillMaxSize().bakedShade(vertical = false, PAUSE_DIM)) {
        Column(Modifier.offset(EDGE.dp, PAUSE_TOP.dp).width(PAUSE_W.dp)) {
            VideoEyebrow(stringResource(R.string.player_watching))
            PlayingLogo(now, 560, 96, Modifier.padding(top = PlayerGrid.WORDS.dp))
            episodeLine(now)?.let { line ->
                BasicText(line, style = PlayerStyles.episode, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = PlayerGrid.PART.dp))
            }
            PauseFacts(now, Modifier.padding(top = PlayerGrid.BLOCK.dp))
            title.overview?.let { plot ->
                BasicText(plot, style = PlayerStyles.plot, maxLines = 4, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = PlayerGrid.PART.dp))
            }
            if (duration > 0) {
                Row(Modifier.padding(top = PlayerGrid.SECTION.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    val fraction = (controls.position.toFloat() / duration).coerceIn(0f, 1f)
                    // The kit's bar of a begun title, as on its page, wider
                    BegunBar(fraction, Modifier.width(PAUSE_BAR_W.dp))
                    BasicText(stringResource(R.string.player_progress_of, PlayerTime.of(controls.position), PlayerTime.of(duration)),
                        style = PlayerStyles.progress)
                }
                BasicText(stringResource(R.string.player_if_now, PlayerTime.endsAt(controls.clock, controls.position, duration)),
                    style = PlayerStyles.ends, modifier = Modifier.padding(top = PlayerGrid.NEAR.dp))
            }
        }
        // The kit's pill, its glass a tint over the video: Inicio's frost under the player is not this picture
        CompositionLocalProvider(LocalFrost provides null) {
            KeyHint(stringResource(when (title.kind) {
                Kind.EPISODE -> R.string.player_paused_episode
                Kind.MOVIE -> R.string.player_paused_film
                else -> R.string.player_paused_video
            }), Modifier.align(Alignment.BottomStart).padding(start = EDGE.dp, bottom = PlayerGrid.FOOT.dp), icon = Icons.pause)
        }
    }
}

/** The pause screen's dim, from the left (.86, .74, .40, .30), baked ([bakedShade]). */
private val PAUSE_DIM = Look.Player.pause.let { dim -> listOf(0f to dim[0], .38f to dim[1], .70f to dim[2], 1f to dim[3]) }

/** The pause screen's facts (.meta): the rating with its star, the year, how long, the genres. */
@Composable
private fun PauseFacts(now: NowPlaying, modifier: Modifier) {
    val title = now.title
    val parts = buildList<@Composable () -> Unit> {
        title.rating?.let { rating -> add { FactsRating(rating) } }
        title.year?.let { year -> add { BasicText(year.toString(), style = PlayerStyles.meta) } }
        title.minutes?.let { minutes -> add { BasicText(spokenMinutes(minutes), style = PlayerStyles.meta) } }
        if (title.genres.isNotEmpty()) add { BasicText(title.genres.joinToString(" · "), style = PlayerStyles.meta, maxLines = 1) }
    }
    if (parts.isEmpty()) return
    MetaLine(parts, PlayerStyles.meta, modifier)
}

/** A rating among a title's facts over the video, as every screen writes one: the kit's star, then the number. */
@Composable
internal fun FactsRating(rating: Float) {
    BasicText(buildAnnotatedString { appendRating(spokenRating(rating)) }, style = PlayerStyles.metaStrong, maxLines = 1,
        inlineContent = RatingStar)
}

/**
 * Audio y subtítulos (docs/redesign: ReproductorAudio): one list at the right over the paused video, the
 * audio tracks and then the subtitles with Desactivados; a pick plays at once and the panel stays, so both
 * can change before Back. It opens on the audio track playing.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun AnimatedVisibilityScope.TracksPanel(controls: Controls, playback: Playback) {
    // Más › Temporizador lists its choices in the panel's place (as Episodios its seasons), Back going back
    var timer by remember { mutableStateOf(false) }
    // The way back from them focuses the Temporizador's row, not the audio playing
    var backFromTimer by remember { mutableStateOf(false) }
    val timerRow = remember { FocusRequester() }
    // Más › Sincronización too, with the video playing meanwhile; back in the list it waits again
    var sync by remember { mutableStateOf(false) }
    var backFromSync by remember { mutableStateOf(false) }
    val syncRow = remember { FocusRequester() }
    // Buscar subtítulos (subs/): OpenSubtitles' files in the panel's place, Back going back to its row
    var searching by remember { mutableStateOf(false) }
    var backFromSearch by remember { mutableStateOf(false) }
    val searchRow = remember { FocusRequester() }
    val playedForSync = remember { booleanArrayOf(false) }
    LaunchedEffect(sync) {
        if (sync && playback.paused) {
            controls.play()
            playedForSync[0] = true
        } else if (!sync && playedForSync[0]) {
            playedForSync[0] = false
            if (!playback.paused) controls.pause()
        }
    }
    DisposableEffect(Unit) {
        val back = {
            if (timer) {
                backFromTimer = true
                timer = false
                true
            } else if (sync) {
                backFromSync = true
                sync = false
                true
            } else if (searching) {
                backFromSearch = true
                searching = false
                true
            } else false
        }
        controls.panelBack = back
        onDispose { if (controls.panelBack === back) controls.panelBack = null }
    }
    val locale = LocalConfiguration.current.locales[0]
    val first = remember { FocusRequester() }
    SidePanel(playback, paused = !sync, clear = sync) {
        if (timer) {
            SleepChoices(playback, onPicked = {
                backFromTimer = true
                timer = false
            })
            return@SidePanel
        }
        if (sync) {
            SyncChoices(playback)
            return@SidePanel
        }
        if (searching) {
            SubtitleSearchPage(playback)
            return@SidePanel
        }
        // Three groups, each under its heading (PanelGroup): the sounds, the subtitles with the translation, and Más
        PanelColumn {
            PanelTitle(stringResource(R.string.player_audio_subtitles), rows = false)
            TrackGroups(playback, first, onSearch = { searching = true }, searchRow = searchRow)
            // Más (ReproductorAudio): Sincronización and the Temporizador, with what each is set to
            PanelGroup(stringResource(R.string.player_more)) {
                val decimal = remember(locale) { DecimalFormatSymbols.getInstance(locale).decimalSeparator }
                PanelRow(stringResource(R.string.player_sync), null, false, onClick = { sync = true },
                    modifier = Modifier.focusRequester(syncRow), icon = Icons.sliders,
                    value = Delays.spoken(playback.audioDelayMs, decimal) + " · " + Delays.spoken(playback.subtitleDelayMs, decimal))
                PanelRow(stringResource(R.string.sleep_title), null, false, onClick = { timer = true },
                    modifier = Modifier.focusRequester(timerRow).focusProperties { down = FocusRequester.Cancel },
                    icon = Icons.moon, value = sleepValue(playback.sleep, controls.clock))
            }
        }
        // As the list shows: on the audio playing, or back on the row of the page left
        LaunchedEffect(Unit) {
            awaitFrame()
            runCatching {
                when {
                    backFromSearch -> searchRow
                    backFromTimer -> timerRow
                    backFromSync -> syncRow
                    else -> first
                }.requestFocus()
            }
            backFromSearch = false
        }
    }
}

/**
 * Audio y subtítulos' sounds and subtitles, each group under its heading: the audio tracks, then the subtitles with
 * Desactivados and the translation. [first] is the row the panel opens on: the audio playing, or, with no sound to
 * choose, the subtitles on (Desactivados while none). Over a channel ([live], En directo's panel) there is no
 * translation and the list ends at Desactivados; a channel with one sound opens on its subtitles.
 */
@Composable
internal fun ColumnScope.TrackGroups(playback: Playback, first: FocusRequester, live: Boolean = false,
                                     onSearch: (() -> Unit)? = null, searchRow: FocusRequester? = null) {
    val changes = playback.trackChanges
    val audios = remember(changes) { playback.trackChoices(C.TRACK_TYPE_AUDIO) }
    val texts = remember(changes) { playback.trackChoices(C.TRACK_TYPE_TEXT) }
    val subtitlesOn = remember(changes) { playback.subtitlesOn() }
    val locale = LocalConfiguration.current.locales[0]
    val words = trackWords()
    val onSubtitles = audios.isEmpty() || live && audios.size < 2
    val startAudio = audios.indexOfFirst { it.selected }.takeIf { it >= 0 } ?: 0
    if (audios.isNotEmpty()) {
        PanelGroup(stringResource(R.string.player_audio), first = true) {
            audios.forEachIndexed { index, choice ->
                val name = TrackRules.audioName(choice.info, locale, words)
                PanelRow(name.name, name.note, choice.selected, onClick = { playback.choose(choice) },
                    modifier = (if (!onSubtitles && index == startAudio) Modifier.focusRequester(first) else Modifier)
                        .then(if (index == 0) Modifier.focusProperties { up = FocusRequester.Cancel } else Modifier))
            }
        }
        // Barra de sonido (ReproductorAudio; sonos/): Modo noche and Mejora de diálogos while a Sonos soundbar answers;
        // the household's alone (Edition.SOUNDBAR)
        if (Edition.SOUNDBAR) SoundbarGroup()
    }
    PanelGroup(stringResource(R.string.player_subtitles), first = audios.isEmpty()) {
        val infos = texts.map { it.info }
        // The translation on screen is the subtitles: no other row is checked then
        val ai = playback.aiSubs.row
        val aiOn = !live && ai.on
        val startText = if (onSubtitles && !aiOn) texts.indexOfFirst { it.selected } else -1
        texts.forEachIndexed { index, choice ->
            val name = TrackRules.subtitleName(choice.info, infos, locale, words)
            PanelRow(name.name, name.note, choice.selected && !aiOn, onClick = { playback.choose(choice) },
                modifier = (if (index == startText) Modifier.focusRequester(first) else Modifier)
                    .then(if (index == 0 && audios.isEmpty()) Modifier.focusProperties { up = FocusRequester.Cancel } else Modifier))
        }
        PanelRow(stringResource(R.string.player_subtitles_off), null, !subtitlesOn && !aiOn, onClick = { playback.subtitlesOff() },
            modifier = (if (onSubtitles && startText < 0) Modifier.focusRequester(first) else Modifier)
                .then(if (live) Modifier.focusProperties { down = FocusRequester.Cancel } else Modifier))
        // Español · traducidos con IA (ReproductorAudio), with what the translation is doing under it; its spark after
        // its name keeps the names of the group in one column
        if (!live && ai.offered) {
            PanelRow(stringResource(R.string.ai_subs_row), aiSubsNote(ai, locale), ai.on, onClick = { playback.aiSubtitlesOn() },
                icon = Icons.spark, iconAfter = true)
        }
        // Buscar subtítulos (subs/): OpenSubtitles' files for what plays, with the household's key alone
        if (!live && onSearch != null && playback.openSubs.offered) {
            PanelRow(stringResource(R.string.opensubs_row), stringResource(R.string.opensubs_row_note), false, onClick = onSearch,
                modifier = searchRow?.let { Modifier.focusRequester(it) } ?: Modifier, icon = Icons.search, iconAfter = true)
        }
    }
}

/**
 * The Temporizador's choices (Kodyfin's): off, at the end of what plays, or in 15, 30, 60 or 90 minutes; the
 * one set is ticked. A pick sets it and goes back to the tracks.
 */
@Composable
private fun SleepChoices(playback: Playback, onPicked: () -> Unit) {
    val now = playback.nowPlaying ?: return
    val sleep = playback.sleep
    // The focus starts on the choice set (Desactivado while off)
    val first = remember { FocusRequester() }
    PanelColumn {
        PanelTitle(stringResource(R.string.sleep_title), stringResource(R.string.sleep_note))
        PanelGroup(null) {
            PanelRow(stringResource(R.string.sleep_off), null, sleep == null, onClick = {
                playback.setSleepTimer(null)
                onPicked()
            }, modifier = Modifier.focusProperties { up = FocusRequester.Cancel }.then(if (sleep == null) Modifier.focusRequester(first) else Modifier))
            val atEnd = sleep is Sleep.AtEnd
            PanelRow(stringResource(if (now.title.kind == Kind.EPISODE) R.string.sleep_end_episode else R.string.sleep_end_film), null, atEnd,
                onClick = {
                    playback.setSleepTimer(Sleep.AtEnd(now.title.id))
                    onPicked()
                }, modifier = if (atEnd) Modifier.focusRequester(first) else Modifier)
            SLEEP_MINUTES.forEachIndexed { index, minutes ->
                val set = (sleep as? Sleep.At)?.minutes == minutes
                PanelRow(pluralStringResource(R.plurals.sleep_minutes, minutes, minutes), null, set, onClick = {
                    playback.setSleepTimer(Sleep.At(SystemClock.elapsedRealtime() + minutes * 60_000L, minutes))
                    onPicked()
                }, modifier = (if (set) Modifier.focusRequester(first) else Modifier)
                    .then(if (index == SLEEP_MINUTES.lastIndex) Modifier.focusProperties { down = FocusRequester.Cancel } else Modifier))
            }
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/**
 * Sincronización (Kodyfin's): Retraso del audio and Retraso de los subtítulos, Left and Right moving each in
 * Kodi's steps while the video plays, OK putting it back to 0; under each, "OK vuelve a 0" or "Sin retraso".
 * ASS moves too (libass's renderer takes the same delay, NocteRenderers). As it closes, the delays are kept
 * for the series.
 */
@Composable
private fun SyncChoices(playback: Playback) {
    val locale = LocalConfiguration.current.locales[0]
    val decimal = remember(locale) { DecimalFormatSymbols.getInstance(locale).decimalSeparator }
    val first = remember { FocusRequester() }
    Column(Modifier.fillMaxWidth().padding(top = PANEL_TOP.dp, bottom = PANEL_BOTTOM.dp)) {
        PanelTitle(stringResource(R.string.player_sync), stringResource(R.string.sync_note))
        PanelGroup(null) {
            DelayRow(stringResource(R.string.sync_audio), playback.audioDelayMs, Delays.AUDIO_STEP_MS, decimal, null,
                Modifier.focusRequester(first).focusProperties { up = FocusRequester.Cancel }) { playback.setAudioDelay(it) }
            DelayRow(stringResource(R.string.sync_subtitles), playback.subtitleDelayMs, Delays.SUBTITLE_STEP_MS, decimal, null,
                Modifier.focusProperties { down = FocusRequester.Cancel }) { playback.setSubtitleDelay(it) }
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    DisposableEffect(Unit) { onDispose { playback.delaysSettled() } }
}

/** A delay's row: its name, what OK does under it (or [note]), and its value; Left and Right step it. */
@Composable
private fun DelayRow(name: String, ms: Int, step: Int, decimal: Char, note: String?, modifier: Modifier, onChange: (Int) -> Unit) {
    PanelRow(name, note ?: stringResource(if (ms != 0) R.string.sync_reset else R.string.sync_none), false,
        onClick = { onChange(0) }, value = Delays.spoken(ms, decimal),
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionLeft -> {
                    onChange(Delays.step(ms, -step))
                    true
                }
                Key.DirectionRight -> {
                    onChange(Delays.step(ms, step))
                    true
                }
                else -> false
            }
        })
}

/**
 * The translation's line under its row (Kodyfin's): where it comes from while idle or done, "Preparando la
 * traducción…", "Se van traduciendo mientras ves", "Ya estaban en español", or why it is paused.
 */
@Composable
private fun aiSubsNote(row: AiSubsRow, locale: java.util.Locale): String = when (row.phase) {
    AiPhase.PREPARING -> stringResource(R.string.ai_subs_preparing)
    AiPhase.TRANSLATING -> stringResource(R.string.ai_subs_going)
    AiPhase.ORIGINAL -> stringResource(R.string.ai_subs_original)
    AiPhase.PAUSED -> stringResource(R.string.ai_subs_paused, stringResource(when (row.why) {
        AiSubsWhy.BUSY -> R.string.ai_subs_why_busy
        AiSubsWhy.NETWORK -> R.string.ai_subs_why_network
        AiSubsWhy.QUOTA -> R.string.ai_subs_why_quota
        AiSubsWhy.DAILY -> R.string.ai_subs_why_daily
        AiSubsWhy.KEY -> R.string.ai_subs_why_key
        AiSubsWhy.REGION -> R.string.ai_subs_why_region
        AiSubsWhy.SOURCE -> R.string.ai_subs_why_source
        AiSubsWhy.THIN -> R.string.ai_subs_why_thin
        AiSubsWhy.REFUSED, null -> R.string.ai_subs_why_refused
    }))
    AiPhase.IDLE, AiPhase.DONE -> row.source?.let { code ->
        java.util.Locale.forLanguageTag(code).getDisplayLanguage(locale).takeIf { it.isNotEmpty() && it != code }
    }?.let { stringResource(R.string.ai_subs_from, it) } ?: stringResource(R.string.ai_subs_from_unknown)
}

/** The Temporizador's minutes to choose from (Kodyfin's). */
private val SLEEP_MINUTES = listOf(15, 30, 60, 90)

/** Minutes left of the Temporizador, rounded up: 1 in its last minute. */
private fun sleepMinutesLeft(sleep: Sleep.At): Int =
    ((sleep.atMs - SystemClock.elapsedRealtime() + 59_999L) / 60_000L).toInt().coerceAtLeast(1)

/** What Más says of the Temporizador: Desactivado, Al terminar, Quedan 25 min. [tick] recomposes it. */
@Composable
private fun sleepValue(sleep: Sleep?, @Suppress("UNUSED_PARAMETER") tick: Long): String = when (sleep) {
    null -> stringResource(R.string.sleep_off)
    is Sleep.AtEnd -> stringResource(R.string.sleep_at_end)
    is Sleep.At -> stringResource(R.string.sleep_left, sleepMinutesLeft(sleep))
}

/** The controls' line under the end time: "25 min", "al terminar". [tick] recomposes it. */
@Composable
private fun sleepLeft(sleep: Sleep, @Suppress("UNUSED_PARAMETER") tick: Long): String = when (sleep) {
    is Sleep.AtEnd -> stringResource(R.string.sleep_osd_end)
    is Sleep.At -> stringResource(R.string.sleep_osd_left, sleepMinutesLeft(sleep))
}

/** The Temporizador's last minute (Kodyfin's toast), the kit's pill of words ([KeyHint]): any key keeps watching. */
@Composable
private fun SleepWarning() {
    // Its glass the tint over the video: Inicio's frost under the player is not this picture
    CompositionLocalProvider(LocalFrost provides null) {
        KeyHint(stringResource(R.string.sleep_warning), icon = Icons.moon)
    }
}

/**
 * A panel's heading: Audio, Subtítulos, as the sketches' groups in Ajustes' side panel: sentence case, semibold, in the
 * quiet tone, at the sofa's 20 (look.md); [top] over it.
 */
@Composable
internal fun PanelHead(text: String, top: Int = 16) {
    Caps(text, HEAD, Look.Dark.meta, Modifier.padding(start = VideoSheet.INSET.dp, top = top.dp, bottom = PlayerGrid.TIGHT.dp))
}

/** A panel's heading's size. */
private const val HEAD = 20

/**
 * A group of a panel's rows (ReproductorAudio's .phead over its .rowx): its heading in quiet capitals, then its rows, so
 * a long list reads as its groups (the user, 8 December 2026: «no hay secciones bien definidas, con muchas opciones es
 * difícil leer a qué pertenece cada cosa»). Groups are told apart by their headings and the room over them ([GROUP_GAP]);
 * the [first] sits close under the panel's title. For an evening each group lay on a faint card of its own, the choice in
 * use under a veil: the focused row grew past the card's edges and its light fill lay over the veil (the user: «una caja
 * extraña que se acopla mal al efecto de selección»). With no [title], the rows alone: a page of one kind of choice
 * (Temporizador, Sincronización, Versión).
 */
@Composable
internal fun PanelGroup(title: String?, first: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    if (title != null) PanelHead(title, top = if (first) GROUP_FIRST else GROUP_GAP)
    Column(Modifier.fillMaxWidth(), content = content)
}

/** The room above a group's heading, and the first group's under the panel's title. */
private const val GROUP_GAP = 28
private const val GROUP_FIRST = 16

/**
 * A side panel's row as it takes the focus, as Ajustes' rows do: it lifts a little in the kit's lit frame ([rowFocus]); at
 * rest nothing is behind it, and its words stay light. [chosen], the choice in use: a quiet rounded border on a faint
 * fill. [radius]: its corners.
 */
internal fun Modifier.panelFocus(lift: State<Float>, radius: Dp = ROW_RADIUS.dp, chosen: Boolean = false): Modifier =
    rowFocus(lift, radius, chosen, inset = ROW_INSET.dp)

/**
 * A panel's row over the video: the kit's row ([ListRow]) on the panel's own glass (glass false), its title and the line
 * under it, [leading] and [trailing] drawn with its focus; [ROW_ROOM] over and under it, so a row's light never touches the
 * next one's. The one in use ([chosen]) in the kit's quiet chosen frame ([chosenFrame]), which gives way to the focus's
 * light as the focus comes to it.
 */
@Composable
internal fun PanelListRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, line: String? = null,
                          chosen: Boolean = false, onFocused: (Boolean) -> Unit = {},
                          leading: (@Composable RowScope.() -> Unit)? = null,
                          trailing: (@Composable RowScope.(Float) -> Unit)? = null) {
    var focused by remember { mutableStateOf(false) }
    val lift = cinemaFocus(focused)
    ListRow(title, onClick, modifier
        .padding(vertical = ROW_ROOM.dp)
        .drawBehind { if (chosen) chosenFrame(GLASS_RADIUS.dp.toPx(), 1f - lift.value) },
        line = line, onFocused = {
            focused = it
            onFocused(it)
        }, glass = false, leading = leading, trailing = trailing)
}

/**
 * A panel's row, as Ajustes' rows ([PanelListRow]): its name, a line under it when it has one, its value at its right. The
 * one in use ([checked]) carries the selection. [icon] leads the row, or with [iconAfter] follows its words at the row's
 * end, so the row's name keeps its group's column (the translation's spark).
 */
@Composable
internal fun PanelRow(name: String, note: String?, checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
                      icon: ImageVector? = null, value: String? = null, iconTint: Color? = null, iconAfter: Boolean = false) {
    val mark: (@Composable RowScope.() -> Unit)? = icon?.let { { Icon(it, iconTint ?: Look.Dark.text, size = ROW_ICON.dp) } }
    PanelListRow(name, onClick, modifier, line = note, chosen = checked, leading = mark.takeIf { !iconAfter },
        trailing = if (value != null || (mark != null && iconAfter)) { p ->
            if (iconAfter) mark?.invoke(this)
            if (value != null) RowValue(value, p)
        } else null)
}

/** Room over and under a panel's row ([PanelListRow]): the kit's gap between pieces, half each side. */
internal const val ROW_ROOM = Gaps.PIECES / 2
/** A row's leading icon. */
internal const val ROW_ICON = 24

/** The chapter's name's line over the bar. */
private const val CHAPTER_LINE_H = 28
/** The next episode's card: its picture's place and size (16:9), its words' lines from the card's top. */
private const val NEXT_PIC_X = 24
private const val NEXT_PIC_Y = 26
private const val NEXT_PIC_W = 304
private const val NEXT_PIC_H = 171
private const val NEXT_EYEBROW_Y = 24
private const val NEXT_TITLE_Y = 54
private const val NEXT_LINE_Y = 90
private const val NEXT_COUNT_Y = 120
/** The pause screen's block: its top, its width, and its begun bar's. */
private const val PAUSE_TOP = 250
private const val PAUSE_W = 860
private const val PAUSE_BAR_W = 420
