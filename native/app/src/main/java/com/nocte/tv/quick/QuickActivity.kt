package com.nocte.tv.quick

import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.collectAsState
import com.nocte.tv.Edition
import com.nocte.tv.apps.AdbShell
import com.nocte.tv.system.TvShell
import com.nocte.tv.NocteApp
import com.nocte.tv.Older
import com.nocte.tv.keys.KeyService
import com.nocte.tv.sonos.Eq
import com.nocte.tv.MainActivity
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.player.Playback
import com.nocte.tv.player.Sleep
import com.nocte.tv.ui.AjustesOpening
import com.nocte.tv.ui.SystemPages
import com.nocte.tv.ui.NocteTheme
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.look.WarmLight
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import com.nocte.tv.ui.look.edgeBumps
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Panel rápido's own window: see-through, in a task of its own, over whatever shows (Nocte, its player, another app),
 * so what plays behind goes on (Nocte's player only pauses at its stop, and this leaves it started). Opened by Home
 * held (KeyService, [HomeHold]) and by Inicio's clock ([QuickLaunch]); Home held again, Back or Home close it, and so does
 * anything that takes the screen from it but a page of Android's it opened, whose Back comes back to it.
 */
class QuickActivity : ComponentActivity() {
    private lateinit var reader: QuickReader
    private var open by mutableStateOf(true)
    private var net by mutableStateOf(Net(NetKind.NONE))
    private var bluetooth by mutableStateOf(Bluetooth(present = true, on = false, allowed = true, devices = emptyList()))
    private var sound by mutableStateOf(Sound(level = 0, max = 0, muted = false, fixed = true))
    private var picture by mutableStateOf(Picture(height = null, hdr = null, matches = false))
    private var playback by mutableStateOf<Playback?>(null)
    private var sleep by mutableStateOf<SleepState?>(null)
    private lateinit var near: NearbySearch
    /** The Wi-Fi's networks, while their page shows (NocteOS, [TvShell]); null where the tile opens Android's own page. */
    private var networks by mutableStateOf<NetworksState?>(null)
    private var hearing: Job? = null
    /** A page of Android's opened from the panel: the stop it brings is not a leave. */
    private var away = false
    /** Bluetooth's list shows: what is near is looked for, once Android lets Nocte. */
    private var looking = false
    /** Reposo or Ajustes was chosen: asked of Nocte once the panel is gone. */
    private var next: String? = null
    /** On the screen since its last start: a second open then closes it. */
    private var visible = false
    private var stopNetwork: () -> Unit = {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quietly()
        reader = QuickReader(this)
        if (WeatherKeeper.sky == null) WeatherKeeper.load(applicationContext)
        net = reader.network()
        bluetooth = reader.bluetooth()
        sound = reader.sound()
        picture = reader.picture(Older.display(this))
        playback = QuickHooks.playback()
        sleep = sleepNow()
        near = NearbySearch(this)
        networks = if (TvShell.ready(this)) NetworksState() else null
        // The household's Sonos soundbar's two, where one answers as the panel opens: a tile never comes or goes under the focus
        val soundbar = if (Edition.SOUNDBAR) NocteApp.of(this).soundbar else null
        val sonos = soundbar?.state?.value?.takeIf { it.known && it.answers }?.let { soundbar.state }
        if (sonos != null) lifecycleScope.launch { soundbar.refresh() }
        Out.i("quick: opened by ${intent.getStringExtra(QuickLaunch.EXTRA_FROM) ?: "?"} ${summary()}")
        val look = Looks.load(this)
        setContent {
            NocteTheme {
                CompositionLocalProvider(LocalLook provides look) {
                    Board {
                        var now by remember { mutableStateOf(LocalDateTime.now()) }
                        LaunchedEffect(Unit) {
                            while (true) {
                                delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
                                now = LocalDateTime.now()
                            }
                        }
                        val epoch = System.currentTimeMillis() / 1000
                        val weather = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch)?.let { Weather.degrees(it.temperature) }
                        val shown = playback
                        // Its own window: its own root bumps at the panel's edges (ui/look/Bump.kt)
                        Box(Modifier.edgeBumps()) {
                            QuickPanel(QuickState(net, bluetooth, sound, picture), sleep, QuickHooks.soundbar,
                                sonos?.collectAsState()?.value, near.state, networks, actions, open, behindOf(shown),
                                panelKeys(shown != null, mayTurnOff = Edition.HOME && KeyService.current != null), now, weather,
                                onBack = ::close, onClosed = ::leave)
                            // Its own pixels alone: what plays behind it is never touched
                            WarmLight(free = shown == null)
                        }
                    }
                }
            }
        }
        // While it shows: the devices, the volume and what plays, once a second (the network tells its changes itself)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(1_000)
                    bluetooth = withContext(Dispatchers.Default) { reader.bluetooth() }
                    sound = reader.sound()
                    playback = QuickHooks.playback()
                    sleep = sleepNow()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        stopNetwork = reader.watchNetwork { net = it }
    }

    override fun onResume() {
        super.onResume()
        visible = true
        if (away) {
            // Back from Android's page: what it changed shows at once
            away = false
            bluetooth = reader.bluetooth()
            sound = reader.sound()
            picture = reader.picture(Older.display(this))
        }
    }

    override fun onStop() {
        near.stop()
        stopNetwork()
        stopNetwork = {}
        visible = false
        super.onStop()
        // Home, another app, the TV asleep: the panel goes; a page of Android's it opened keeps it under it
        if (!away && !isChangingConfigurations && !isFinishing) {
            Out.i("quick: left")
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val from = intent.getStringExtra(QuickLaunch.EXTRA_FROM) ?: "?"
        if (intent.getBooleanExtra(QuickLaunch.EXTRA_TOGGLE, false) && visible && open) {
            Out.i("quick: closed by $from")
            open = false
        } else {
            Out.i("quick: opened again by $from")
            next = null
            open = true
        }
    }

    /** Every key: the background work waits for a moment without any, as in MainActivity. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        Quiet.touch()
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) com.nocte.tv.ui.look.Moves.key()
        com.nocte.tv.ui.look.Sounds.key(event)
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Android's own answer to requestPermissions")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != ASK_BLUETOOTH) return
        val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        Out.i("quick: nearby devices ${if (granted) "granted" else "refused"}")
        bluetooth = reader.bluetooth()
        if (looking) near.start()
    }

    /** Back: the panel is lifted off, then the window. */
    private fun close() {
        Out.i("quick: closed")
        open = false
    }

    private fun leave() {
        if (isFinishing) return
        next?.let(::nocte)
        next = null
        finish()
        if (Build.VERSION.SDK_INT < 34) {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    /** No move of Android's own, coming or going: the panel comes and goes by itself (QuickPanel). */
    private fun quietly() {
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun summary(): String = QuickState(net, bluetooth, sound, picture).summary() +
        if (playback != null) " over a video" else ""

    private fun refreshSoon() {
        lifecycleScope.launch {
            delay(SOUND_SETTLE_MS)
            sound = reader.sound()
        }
    }

    /** The networks as Android last heard them, at once, then as it hears them now. */
    private suspend fun hearNetworks() {
        val read = { shell: AdbShell ->
            val near = Networks.near(shell.run(Networks.NEAR).out)
            val kept = Networks.kept(shell.run(Networks.KEPT).out)
            Networks.list(near, kept, net.name, reader::signal)
        }
        networks = networks?.copy(looking = true)
        val first = TvShell.use(this, "the networks") { shell -> read(shell).also { shell.run(Networks.SCAN) } }
        networks = NetworksState(looking = first != null, found = first ?: networks?.found.orEmpty())
        if (first == null) return
        delay(HEAR_MS)
        val found = TvShell.use(this, "the networks again", read)
        networks = NetworksState(looking = false, found = found ?: first)
        Out.i("quick: ${networks?.found?.size} networks, ${networks?.found?.count { it.kept.isNotEmpty() }} of them kept")
    }

    /** One of Android's pages (ui/AjustesAndroid.kt's), over the panel: Back comes back here. */
    private fun page(label: Int, what: String) {
        val intent = SystemPages.PAGES.firstOrNull { it.label == label }?.let { SystemPages.intent(this, it) }
        if (intent == null) {
            Out.i("quick: no page for $what on this TV")
            return
        }
        away = true
        runCatching { SystemPages.open(this, intent) }
            .onSuccess { Out.i("quick: Android's $what page") }
            .onFailure {
                away = false
                Out.w("quick: Android's $what page did not open (${it.javaClass.simpleName})")
            }
    }

    private val actions = object : QuickActions {
        override fun stepVolume(up: Boolean) {
            reader.step(up)
            refreshSoon()
        }

        override fun toggleMute() {
            reader.toggleMute()
            Out.i("quick: mute toggled (${QuickState(sound = sound).summary().substringAfter("sound=")})")
            refreshSoon()
        }

        override fun flip(eq: Eq) {
            if (Edition.SOUNDBAR) NocteApp.of(this@QuickActivity).soundbar.flip(eq)
        }

        override fun network() = page(R.string.android_network, "network")

        override fun hear(on: Boolean) {
            hearing?.cancel()
            hearing = if (on) lifecycleScope.launch { hearNetworks() } else null
        }

        override fun forget(network: Network) {
            hearing?.cancel()
            hearing = lifecycleScope.launch {
                TvShell.use(this@QuickActivity, "a network forgotten") { shell -> network.kept.forEach { shell.run(Networks.forget(it)) } }
                hearNetworks()
            }
        }

        override fun device(device: Device) = openDevice(device)

        override fun look(on: Boolean) {
            looking = on
            when {
                !NearbySearch.POSSIBLE -> Unit
                !on -> near.stop()
                near.allowed() -> near.start()
                else -> {
                    away = true
                    requestPermissions(NearbySearch.NEEDED, ASK_BLUETOOTH)
                }
            }
        }

        // Android asks to confirm it in a window of its own, over the panel
        override fun pair(near: Near) {
            away = true
            this@QuickActivity.near.pair(near)
        }

        override fun pairing() = page(R.string.android_remotes, "pairing")

        override fun bluetoothOn() {
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            if (packageManager.resolveActivity(intent, 0) == null) return page(R.string.android_remotes, "pairing")
            away = true
            runCatching { startActivity(intent) }
                .onSuccess { Out.i("quick: Android asked to turn Bluetooth on") }
                .onFailure {
                    away = false
                    Out.w("quick: Bluetooth's question did not open (${it.javaClass.simpleName})")
                }
        }

        override fun allowBluetooth() {
            Out.i("quick: asking for the nearby devices")
            away = true
            requestPermissions(NearbySearch.NEEDED, ASK_BLUETOOTH)
        }

        override fun picture() = page(R.string.android_display_sound, "display")

        override fun sleep(pick: SleepPick) {
            val shown = playback
            val now = System.currentTimeMillis()
            if (shown != null) {
                val title = shown.nowPlaying?.title
                shown.setSleepTimer(when (pick) {
                    SleepPick.Off -> null
                    SleepPick.AtEnd -> title?.let { Sleep.AtEnd(it.id) }
                    is SleepPick.Minutes -> Sleep.At(SystemClock.elapsedRealtime() + pick.minutes * 60_000L, pick.minutes)
                    is SleepPick.Hour -> Sleep.At(SystemClock.elapsedRealtime() + pick.at - now, 0)
                })
            } else if (Edition.HOME) when (pick) {
                SleepPick.Off, SleepPick.AtEnd -> TvSleep.clear(this@QuickActivity)
                is SleepPick.Minutes -> TvSleep.arm(this@QuickActivity, TvSleep.Set(now + pick.minutes * 60_000L, pick.minutes))
                is SleepPick.Hour -> TvSleep.arm(this@QuickActivity, TvSleep.Set(pick.at, null))
            }
            sleep = sleepNow()
        }

        override fun key(button: PanelKey) {
            Out.i("quick: ${button.name.lowercase()}")
            when (button) {
                PanelKey.SETTINGS -> after(QuickLaunch.OPEN_SETTINGS)
                PanelKey.REST -> after(QuickLaunch.OPEN_REST)
                PanelKey.OFF -> {
                    if (!KeyService.sleepTv()) Out.w("quick: the TV would not turn off")
                    leave()
                }
            }
        }
    }

    /**
     * Nocte asked for [what] once the panel is lifted off, as Back lifts it. Gone in the frame the other came in, it cut the one
     * into the other (the household, 30 December 2026: «la ventana salta raro», «inicia un poco extraño»). Ajustes, where Nocte
     * is what shows, comes in under the panel as it goes ([AjustesOpening.underPanel]).
     */
    private fun after(what: String) {
        if (!open) return
        next = what.takeUnless { it == QuickLaunch.OPEN_SETTINGS && AjustesOpening.underPanel?.invoke() == true }
        open = false
    }

    /** Nocte in front, on what the panel asks of it. */
    private fun nocte(what: String) {
        runCatching {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(QuickLaunch.EXTRA_OPEN, what))
        }
    }

    /** The Temporizador now: the video's while one plays, else the TV's own hour (NocteOS); null where nothing may go off. */
    private fun sleepNow(): SleepState? = playback?.let { sleepOf(it) } ?: if (!Edition.HOME) null else when (val set = TvSleep.set) {
        null -> SleepState(SleepPick.Off)
        else -> SleepState(set.minutes?.let { SleepPick.Minutes(it) } ?: SleepPick.Hour(set.at), set.at)
    }

    /**
     * A device's own page of Android's settings (TvSettings' BluetoothAccessoryActivity: Conectar, Desconectar, Cambiar
     * nombre, Olvidar), named by its address as Android's own list opens it, with one of its icons by name (its Cambiar
     * nombre and Olvidar draw it, and 0 would end them). Where this TV has no such page, the pairing.
     */
    private fun openDevice(device: Device) {
        val address = device.address
        val icon = runCatching {
            @Suppress("DiscouragedApi")
            packageManager.getResourcesForApplication(TV_SETTINGS).getIdentifier(DEVICE_ICON, "drawable", TV_SETTINGS)
        }.getOrDefault(0)
        val intent = Intent().setComponent(ComponentName(TV_SETTINGS, DEVICE_PAGE))
            .putExtra("accessory_address", address)
            .putExtra("accessory_name", device.name)
            .putExtra("accessory_icon_res", icon)
        if (address == null || icon == 0 || packageManager.resolveActivity(intent, 0) == null) {
            Out.i("quick: no device page on this TV")
            return page(R.string.android_remotes, "pairing")
        }
        away = true
        runCatching { startActivity(intent) }
            .onSuccess { Out.i("quick: Android's page of a ${device.kind.name.lowercase()} (${if (device.connected) "connected" else "paired"})") }
            .onFailure {
                away = false
                Out.w("quick: the device page did not open (${it.javaClass.simpleName})")
                page(R.string.android_remotes, "pairing")
            }
    }

    private companion object {
        const val ASK_BLUETOOTH = 41
        /** What a step's volume takes to reach Android before it is read again. */
        const val SOUND_SETTLE_MS = 150L
        /** What Android takes to hear every channel. */
        const val HEAR_MS = 4_000L
        const val TV_SETTINGS = "com.android.tv.settings"
        const val DEVICE_PAGE = "com.android.tv.settings.accessories.BluetoothAccessoryActivity"
        const val DEVICE_ICON = "ic_qs_bluetooth_not_connected"

        /** The Temporizador of what plays, on the wall's clock, and when it ends. */
        fun sleepOf(playback: Playback): SleepState {
            val now = System.currentTimeMillis()
            val player = playback.player?.takeIf { !playback.args.live && playback.nowPlaying != null }
            val end = player?.duration?.takeIf { it > 0 }?.let { now + it - player.currentPosition }
            return when (val sleep = playback.sleep) {
                null -> SleepState(SleepPick.Off, end = end)
                is Sleep.AtEnd -> SleepState(SleepPick.AtEnd, end = end)
                is Sleep.At -> {
                    // To the minute: an hour chosen is one again, whatever the clocks' milliseconds
                    val at = (now + sleep.atMs - SystemClock.elapsedRealtime() + 30_000L) / 60_000L * 60_000L
                    SleepState(if (sleep.minutes > 0) SleepPick.Minutes(sleep.minutes) else SleepPick.Hour(at), at, end)
                }
            }
        }

        fun behindOf(playback: Playback?): Behind = when {
            playback == null -> Behind.NOTHING
            playback.args.live -> Behind.CHANNEL
            playback.nowPlaying?.title?.kind == Kind.EPISODE -> Behind.EPISODE
            else -> Behind.FILM
        }
    }
}
