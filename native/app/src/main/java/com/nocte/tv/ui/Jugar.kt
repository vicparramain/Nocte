package com.nocte.tv.ui

import androidx.compose.animation.ExitTransition
import com.nocte.tv.ui.look.panelComes
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PixelCopy
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.games.GameMode
import com.nocte.tv.games.Launch
import com.nocte.tv.games.PadInput
import com.nocte.tv.games.Pads
import com.nocte.tv.games.Saves
import com.nocte.tv.games.StartFrom
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.GameArt
import com.nocte.tv.ui.look.HINT_H
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.RowPicture
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Tag
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoLine
import com.nocte.tv.ui.look.VideoPanel
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoTitle
import com.nocte.tv.ui.look.panelShade
import com.nocte.tv.ui.look.screenNight
import com.nocte.tv.ui.look.videoShade
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the activity's keys and a pad's sticks reach while a game plays (MainActivity.dispatchKeyEvent and
 * dispatchGenericMotionEvent ask it first): the game's, while it runs; nothing while its pause is open, where
 * Compose's focus takes the keys as on any screen.
 */
object GameKeys {
    @Volatile
    internal var run: GameRun? = null

    fun key(event: KeyEvent): Boolean = run?.key(event) ?: false

    fun motion(event: MotionEvent): Boolean = run?.motion(event) ?: false

    /** Home pressed while a game plays: where it was is written, then the game closes. */
    fun leave() {
        run?.onLeaveRequest?.invoke()
    }
}

/**
 * One game in LibretroDroid: its GLRetroView, driven by a lifecycle of its own so the pause stops the emulation and
 * its sound (ON_PAUSE) without the activity pausing, and leaving frees the core (ON_DESTROY). The core is loaded as
 * the view is made (ON_CREATE), the game once its surface is (LibretroDroid's GL thread), its cartridge memory with it.
 */
internal class GameRun(context: Context, val launch: Launch) : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    val view: GLRetroView
    /** The pause is open (the emulation stopped, the frozen picture under it). */
    var paused by mutableStateOf(false)
    /** The first frame was drawn (the state to go on from is loaded then). */
    var started by mutableStateOf(false)
    /** LibretroDroid's error, when the core or the game could not start. */
    var failed by mutableStateOf<Int?>(null)
    /** The moment the pause froze, full size (shown under the pause), and its picture for a save. */
    var frozen by mutableStateOf<ImageBitmap?>(null)
    var picture: ByteArray? = null

    init {
        val files = context.filesDir
        val data = GLRetroViewData(context).apply {
            coreFilePath = launch.core.absolutePath
            gameFilePath = launch.rom.absolutePath
            systemDirectory = File(files, "games/system").apply { mkdirs() }.absolutePath
            savesDirectory = File(files, "games/coresaves").apply { mkdirs() }.absolutePath
            saveRAMState = launch.sram
            // Pixel art kept sharp at the TV's scale, without a CRT's or an LCD's look
            shader = ShaderConfig.Sharp
            preferLowLatencyAudio = true
            rumbleEventsEnabled = false
        }
        view = GLRetroView(context, data)
        view.isFocusable = false
        registry.addObserver(view)
        registry.currentState = Lifecycle.State.RESUMED
    }

    private var deviceIds = IntArray(0)
    private var players = emptyMap<Int, Int>()

    /**
     * The game's player [device] is (PadInput.player): the real pads (Pads.isPad) in the order of Android's numbers, read
     * again when a device comes or goes; 0 for the remote, a keyboard and the phone's virtual remotes.
     */
    private fun player(device: InputDevice?): Int {
        device ?: return 0
        val ids = InputDevice.getDeviceIds()
        if (!ids.contentEquals(deviceIds)) {
            deviceIds = ids
            val pads = ids.asList().mapNotNull { InputDevice.getDevice(it) }
                .filter { Pads.isPad(it.name, it.sources, it.controllerNumber, it.isVirtual) }
            val numbers = pads.map { it.controllerNumber }
            players = pads.associate { it.id to PadInput.player(it.controllerNumber, numbers) }
        }
        return players[device.id] ?: 0
    }

    fun key(event: KeyEvent): Boolean {
        if (paused || failed != null) return false
        return when (val routed = PadInput.route(event.keyCode, event.action == KeyEvent.ACTION_DOWN, player(event.device))) {
            PadInput.Routed.Pass -> false
            PadInput.Routed.Swallow -> true
            PadInput.Routed.Pause -> {
                if (event.repeatCount == 0) onPause?.invoke()
                true
            }
            is PadInput.Routed.Core -> {
                if (event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP) {
                    view.sendKeyEvent(if (routed.down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, routed.keyCode, routed.port)
                }
                true
            }
        }
    }

    fun motion(event: MotionEvent): Boolean {
        if (paused || failed != null || !event.isFromSource(InputDevice.SOURCE_JOYSTICK)) return false
        val port = (player(event.device) - 1).coerceIn(0, 3)
        val (x, y) = PadInput.dpad(event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y),
            event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y))
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, x, y, port)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, event.getAxisValue(MotionEvent.AXIS_X),
            event.getAxisValue(MotionEvent.AXIS_Y), port)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, event.getAxisValue(MotionEvent.AXIS_Z),
            event.getAxisValue(MotionEvent.AXIS_RZ), port)
        return true
    }

    /** What a pause key asks for: the screen opens the pause ([JugarScreen]). */
    var onPause: (() -> Unit)? = null
    /** What Home asks for: the screen saves and leaves. */
    var onLeaveRequest: (() -> Unit)? = null

    fun stopEmulation() {
        if (registry.currentState.isAtLeast(Lifecycle.State.STARTED)) registry.currentState = Lifecycle.State.STARTED
    }

    fun startEmulation() {
        if (registry.currentState.isAtLeast(Lifecycle.State.CREATED)) registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        if (registry.currentState != Lifecycle.State.DESTROYED && registry.currentState != Lifecycle.State.INITIALIZED) {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }

    /** The game's moment and its cartridge memory, written where Continuar finds them (off the main thread). */
    fun saveLeaving() {
        val state = runCatching { view.serializeState() }.getOrNull()
        if (state != null && state.isNotEmpty()) Saves.writeAuto(launch.saves, state, picture)
        saveSram()
    }

    fun saveSram() {
        runCatching { view.serializeSRAM() }.getOrNull()?.let { Saves.writeSram(launch.saves, it) }
    }
}

/** A key's or a choice's word for each of the pause's states. */
private enum class PauseView { MENU, LOAD }

/**
 * A game playing (Kodyfin's retro study: the household's games played inside Nocte): the game full screen, its picture
 * LibretroDroid's; the PS button or Back opens Nocte's pause over the frozen picture, the player's own
 * pieces (board 22): Continuar, Guardar partida, Cargar partida, Reiniciar, Salir. Leaving writes
 * where it was left and the cartridge's memory; the TV going to sleep or another app coming in front does too.
 */
@Composable
fun JugarScreen(launch: Launch, onLeave: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val run = remember(launch) { GameRun(context, launch) }
    var view by remember { mutableStateOf(PauseView.MENU) }
    var note by remember { mutableStateOf<String?>(null) }
    var leaving by remember { mutableStateOf(false) }
    var slots by remember { mutableStateOf<List<Saves.Slot>>(emptyList()) }
    val pauseFocus = remember { FocusRequester() }
    val savedWord = stringResource(R.string.game_saved_now)

    fun pause(then: () -> Unit = {}) {
        if (run.paused || leaving) return then()
        // The moment first, then the emulation stops under it
        freeze(run) {
            run.stopEmulation()
            run.paused = true
            view = PauseView.MENU
            note = null
            scope.launch { slots = withContext(Dispatchers.IO) { Saves.slots(launch.saves) } }
            then()
        }
    }

    fun resume() {
        if (!run.paused || leaving) return
        run.paused = false
        run.frozen = null
        run.startEmulation()
    }

    fun leave() {
        if (leaving) return
        leaving = true
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { run.saveLeaving() }.onFailure { Out.failure("games: not saved", it) } }
            Out.i("games: left ${launch.system.key}")
            onLeave()
        }
    }

    DisposableEffect(run) {
        GameKeys.run = run
        run.onPause = { pause() }
        run.onLeaveRequest = { leave() }
        Out.i("games: ${launch.system.key} starts (${if (launch.state != null) "from a state" else "afresh"})")
        onDispose {
            if (GameKeys.run === run) GameKeys.run = null
            run.onPause = null
            run.onLeaveRequest = null
            run.destroy()
        }
    }
    // The TV's game mode, and the pads' lights in the household's accent, while the game is on the screen (games/GameMode.kt)
    val accent = LocalLook.current.accentNight.toArgb()
    DisposableEffect(run) {
        val mode = GameMode(context, (context as? Activity)?.window)
        mode.begin(accent)
        onDispose { mode.end() }
    }
    // Nocte paused (the TV asleep, another app or the Assistant in front): the game pauses as Lemuroid's does, where it
    // was is written, and the pause waits for the return
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, run) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !leaving && run.failed == null) {
                pause {
                    scope.launch { withContext(Dispatchers.IO) { runCatching { run.saveLeaving() } } }
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(run) {
        run.view.getGLRetroErrors().collect { code ->
            Out.i("games: LibretroDroid error $code (${launch.system.key})")
            run.failed = code
        }
    }
    // The first frame: the moment to go on from is loaded over it
    LaunchedEffect(run) {
        run.view.getGLRetroEvents().filterIsInstance<GLRetroView.GLRetroEvents.FrameRendered>().first()
        val state = launch.state
        if (state != null) {
            val loaded = withContext(Dispatchers.IO) { runCatching { run.view.unserializeState(state) }.getOrDefault(false) }
            if (!loaded) Out.i("games: the state did not load (${launch.system.key})")
        }
        run.started = true
    }
    // The cartridge's memory every minute while it plays: a game saved in it is never lost to a power cut
    LaunchedEffect(run) {
        while (true) {
            delay(60_000)
            if (!run.paused && run.started && run.failed == null) withContext(Dispatchers.IO) { runCatching { run.saveSram() } }
        }
    }
    LaunchedEffect(run.paused, view) {
        if (run.paused) {
            awaitFrame()
            runCatching { pauseFocus.requestFocus() }
        }
    }

    Box(Modifier.fillMaxSize().screenNight()) {
        AndroidView(factory = { run.view }, modifier = Modifier.fillMaxSize())
        Board {
            // The game's name until its first frame, fading out as the game comes
            AnimatedVisibility(!run.started && run.failed == null && !run.paused, enter = EnterTransition.None,
                exit = fadeOut(Motion.fade())) { Opening(launch) }
            // The pause brings its own shade and panel in; going on, it fades out over the game playing again
            AnimatedVisibility(run.paused && run.failed == null, enter = EnterTransition.None, exit = fadeOut(Motion.fade())) {
                PauseScreen(launch.game.title, launch.system.name, run.frozen, view, slots, note, pauseFocus,
                    onContinue = { resume() },
                    onSave = {
                        scope.launch {
                            val slot = withContext(Dispatchers.IO) {
                                runCatching {
                                    run.view.serializeState().takeIf { it.isNotEmpty() }?.let { Saves.writeManual(launch.saves, it, run.picture) }
                                }.getOrNull()
                            }
                            if (slot != null) {
                                note = savedWord
                                slots = withContext(Dispatchers.IO) { Saves.slots(launch.saves) }
                            }
                        }
                    },
                    onLoadList = { view = PauseView.LOAD },
                    onLoad = { slot ->
                        scope.launch {
                            val loaded = withContext(Dispatchers.IO) {
                                runCatching { run.view.unserializeState(slot.state.readBytes()) }.getOrDefault(false)
                            }
                            if (loaded) resume() else view = PauseView.MENU
                        }
                    },
                    onRestart = {
                        scope.launch {
                            // Where it was is kept first: Partidas has it as the automatic one
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    run.view.serializeState().takeIf { it.isNotEmpty() }?.let { Saves.writeAuto(launch.saves, it, run.picture) }
                                    run.view.reset()
                                }
                            }
                            resume()
                        }
                    },
                    onQuit = { leave() },
                    onBack = { if (view == PauseView.LOAD) view = PauseView.MENU else resume() })
            }
            run.failed?.let { GameFailed(launch, it, onLeave) }
        }
    }
}

/** The moment the pause stops on: the game's surface copied (PixelCopy reads a SurfaceView's own buffer), then [then]. */
private fun freeze(run: GameRun, then: () -> Unit) {
    val view = run.view
    if (view.width <= 0 || view.height <= 0 || !run.started) {
        then()
        return
    }
    val bitmap = runCatching { Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888) }.getOrNull()
    if (bitmap == null) {
        then()
        return
    }
    runCatching {
        PixelCopy.request(view, bitmap, { result ->
            if (result == PixelCopy.SUCCESS) {
                run.frozen = bitmap.asImageBitmap()
                run.picture = runCatching { savePicture(bitmap) }.getOrNull()
            }
            then()
        }, Handler(Looper.getMainLooper()))
    }.onFailure { then() }
}

/** A save's picture: the game's own frame, the black bars round it cut off, at most 640 wide. */
private fun savePicture(frame: Bitmap): ByteArray {
    val (left, top, right, bottom) = GameFrames.content(frame.width, frame.height) { x, y -> frame.getPixel(x, y) }
    val cropped = Bitmap.createBitmap(frame, left, top, right - left, bottom - top)
    val scale = minOf(1f, 640f / cropped.width)
    val small = if (scale < 1f) Bitmap.createScaledBitmap(cropped, (cropped.width * scale).toInt().coerceAtLeast(1),
        (cropped.height * scale).toInt().coerceAtLeast(1), true) else cropped
    val out = ByteArrayOutputStream()
    small.compress(Bitmap.CompressFormat.PNG, 100, out)
    if (small !== cropped) small.recycle()
    if (cropped !== frame) cropped.recycle()
    return out.toByteArray()
}

/** Where a game's picture lies in its frame, the letterbox's black bars aside. */
object GameFrames {
    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /** The frame's content: whole columns and rows of near black at its edges cut, never more than a third a side. */
    fun content(width: Int, height: Int, pixel: (Int, Int) -> Int): Box {
        fun dark(color: Int) = (color shr 16 and 0xFF) < 12 && (color shr 8 and 0xFF) < 12 && (color and 0xFF) < 12
        val samplesY = (1..9).map { it * height / 10 }
        val samplesX = (1..9).map { it * width / 10 }
        fun column(x: Int) = samplesY.all { dark(pixel(x, it.coerceIn(0, height - 1))) }
        fun row(y: Int) = samplesX.all { dark(pixel(it.coerceIn(0, width - 1), y)) }
        var left = 0
        while (left < width / 3 && column(left)) left++
        var right = width
        while (right > width - width / 3 && column(right - 1)) right--
        var top = 0
        while (top < height / 3 && row(top)) top++
        var bottom = height
        while (bottom > height - height / 3 && row(bottom - 1)) bottom--
        return Box(left, top, right, bottom)
    }
}

/**
 * A game's words over its picture or the night it comes out of (board 23, the player's places): its console at the top left;
 * at the foot what it is doing ([line], with [icon]), its name, and the keys it takes ([hint]). [clear]: what a panel at the
 * right takes of the screen.
 */
@Composable
private fun GameWords(title: String, systemName: String, line: String, modifier: Modifier = Modifier, icon: ImageVector? = null,
                      hint: String? = null, clear: Int = 0) {
    Box(modifier.fillMaxSize()) {
        Tag(systemName, Modifier.offset(VideoGrid.SIDE.dp, VideoGrid.TAG_TOP.dp), icon = Icons.game, onArt = true)
        Column(Modifier.align(Alignment.BottomStart)
            .padding(start = VideoGrid.SIDE.dp, end = (clear + VideoGrid.SIDE).dp, bottom = VideoGrid.FOOT.dp)) {
            VideoLine(line, Modifier.padding(bottom = VideoGrid.FACTS_GAP.dp), icon = icon)
            VideoTitle(title)
            Spacer(Modifier.height(VideoGrid.GROUP_GAP.dp))
            Box(Modifier.height(HINT_H.dp), contentAlignment = Alignment.CenterStart) { hint?.let { KeyHint(it) } }
        }
    }
}

/** The game's words on the night while its core and its first frame come, and Nocte's wait should they take their time. */
@Composable
private fun Opening(launch: Launch) {
    OpeningFace(launch.game.title, launch.system.name, fresh = launch.from == StartFrom.Beginning)
}

@Composable
internal fun OpeningFace(title: String, systemName: String, fresh: Boolean) {
    Box(Modifier.fillMaxSize().screenNight()) {
        GameWords(title, systemName, stringResource(if (fresh) R.string.game_opening_fresh else R.string.game_opening))
        LoadingMark(true, Modifier.fillMaxSize(), MarkSize.LARGE, night = true)
    }
}

/** The core or the game would not start (board 28), on the page's ground: said plainly, and the way back to Juegos. */
@Composable
private fun GameFailed(launch: Launch, code: Int, onLeave: () -> Unit) {
    val why = when (code) {
        GLRetroView.ERROR_LOAD_LIBRARY -> stringResource(R.string.game_failed_core, launch.system.name)
        GLRetroView.ERROR_LOAD_GAME -> stringResource(R.string.game_failed_game, launch.game.title)
        GLRetroView.ERROR_GL_NOT_COMPATIBLE -> stringResource(R.string.game_failed_gl, launch.system.name)
        else -> stringResource(R.string.game_failed_other, launch.game.title)
    }
    GameFailedFace(launch.game.title, why, onLeave)
}

@Composable
internal fun GameFailedFace(title: String, why: String, onLeave: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { focus.requestFocus() }
    }
    Box(Modifier.fillMaxSize()
        .onPreviewKeyEvent { event ->
            // Back's release too: Juegos under it would take it as its own Back once this is gone
            if (event.key != Key.Back && event.key != Key.Escape) return@onPreviewKeyEvent false
            if (event.type == KeyEventType.KeyUp) onLeave()
            true
        }) {
        BrisaGround()
        WayOut(title, why, Icons.game, stringResource(R.string.game_failed_back), Icons.arrowLeft, onLeave,
            Modifier.align(Alignment.Center), Modifier.focusRequester(focus))
    }
}

/**
 * The pause (board 22, the panel over a picture): the frozen frame whole under the video's own shades, the game and that it
 * waits in the player's places, their words white over it, and at the right the one panel with its menu, or Cargar partida's
 * moments.
 */
@Composable
private fun PauseScreen(title: String, systemName: String, frozen: ImageBitmap?, view: PauseView, slots: List<Saves.Slot>,
                        note: String?, focus: FocusRequester, onContinue: () -> Unit, onSave: () -> Unit, onLoadList: () -> Unit,
                        onLoad: (Saves.Slot) -> Unit, onRestart: () -> Unit, onQuit: () -> Unit, onBack: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, Motion.fade()) }
    val panel = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(Modifier.fillMaxSize()
        .onPreviewKeyEvent { event ->
            val pauseKey = event.key == Key.Back || event.key == Key.Escape || event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BUTTON_MODE
            if (!pauseKey) return@onPreviewKeyEvent false
            if (event.type == KeyEventType.KeyDown) onBack()
            true
        }) {
        frozen?.let { Image(it, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
        val shade = remember { { appear.value } }
        Spacer(Modifier.fillMaxSize().videoShade(shade).panelShade(alpha = shade))
        GameWords(title, systemName, stringResource(R.string.game_paused_note), Modifier.graphicsLayer {
            alpha = appear.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }, Icons.pause, stringResource(R.string.game_pause_hint), VideoGrid.PANEL_SPAN)
        AnimatedVisibility(panel, Modifier.align(Alignment.CenterEnd), enter = EnterTransition.None, exit = ExitTransition.None) {
            VideoPanel(panelComes().focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }) {
                when (view) {
                    PauseView.MENU -> PauseMenu(slots, note, focus, onContinue, onSave, onLoadList, onRestart, onQuit)
                    PauseView.LOAD -> LoadList(slots, focus, onLoad)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PauseMenu(slots: List<Saves.Slot>, note: String?, focus: FocusRequester, onContinue: () -> Unit,
                                  onSave: () -> Unit, onLoadList: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit) {
    VideoPanelTitle(stringResource(R.string.game_pause_title), Modifier.padding(bottom = Space.S8.dp))
    VideoPanelList(Modifier.focusGroup()) {
        // The first row's own growth, clear of the list's edge
        Spacer(Modifier.height(Space.S8.dp))
        VideoPanelRow(stringResource(R.string.game_continue), onContinue, Modifier.focusRequester(focus), icon = Icons.play)
        VideoPanelRow(stringResource(R.string.game_save), onSave, line = note ?: stringResource(R.string.game_save_note), icon = Icons.save)
        val count = slots.size
        VideoPanelRow(stringResource(R.string.game_load), { if (count > 0) onLoadList() },
            line = if (count == 0) stringResource(R.string.game_no_saves) else pluralStringResource(R.plurals.game_saves_count, count, count),
            icon = Icons.layers)
        VideoPanelRow(stringResource(R.string.game_restart), onRestart, line = stringResource(R.string.game_restart_note), icon = Icons.restart,
            lines = 2)
        VideoPanelRow(stringResource(R.string.game_quit), onQuit, line = stringResource(R.string.game_quit_note), icon = Icons.exit)
    }
}

/** Cargar partida: the game's saved moments, the newest first, each with its picture whole ([GameArt]). */
@Composable
private fun ColumnScope.LoadList(slots: List<Saves.Slot>, focus: FocusRequester, onLoad: (Saves.Slot) -> Unit) {
    val context = LocalContext.current
    VideoPanelTitle(stringResource(R.string.game_load), Modifier.padding(bottom = Space.S8.dp), note = stringResource(R.string.game_load_head))
    VideoPanelList(Modifier.focusGroup()) {
        Spacer(Modifier.height(Space.S8.dp))
        slots.take(8).forEachIndexed { index, slot ->
            VideoPanelRow(slotName(context, slot), { onLoad(slot) }, if (index == 0) Modifier.focusRequester(focus) else Modifier,
                line = spokenWhen(context, slot.at), leading = {
                    RowPicture {
                        GameArt(slot.picture?.let { fileAddress(it) + "?v=" + slot.at }, slot.state.path, VideoGrid.STILL_W, VideoGrid.STILL_H,
                            Modifier.matchParentSize(), Icons.save)
                    }
                })
        }
    }
}

/** A saved moment's words: automatic (the newest, or one before), or saved by hand. */
internal fun slotName(context: Context, slot: Saves.Slot): String = when {
    !slot.auto -> context.getString(R.string.game_slot_manual)
    slot.name == Saves.AUTO -> context.getString(R.string.game_slot_auto)
    else -> context.getString(R.string.game_slot_auto_before)
}

/**
 * The pause as the shots draw it (docs/pc-shots.md): over a painted frame, its menu, then Cargar partida with
 * [slots] (their files need not be there: a moment with no picture shows Nocte's own cover).
 */
@Composable
internal fun PauseShot(game: com.nocte.tv.games.Game, frame: Bitmap, slots: List<Saves.Slot> = emptyList()) {
    val focus = remember { FocusRequester() }
    var view by remember { mutableStateOf(PauseView.MENU) }
    LaunchedEffect(view) {
        awaitFrame()
        runCatching { focus.requestFocus() }
    }
    val frozen = remember(frame) { frame.asImageBitmap() }
    Box(Modifier.fillMaxSize().screenNight()) {
        PauseScreen(game.title, com.nocte.tv.games.Systems.BY_KEY[game.system]?.name.orEmpty(), frozen, view, slots, null, focus,
            onContinue = {}, onSave = {}, onLoadList = { view = PauseView.LOAD }, onLoad = {}, onRestart = {}, onQuit = {},
            onBack = { view = PauseView.MENU })
    }
}
