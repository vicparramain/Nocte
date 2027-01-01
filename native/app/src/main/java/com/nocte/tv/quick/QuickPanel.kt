package com.nocte.tv.quick

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key as composeKey
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.sonos.Eq
import com.nocte.tv.sonos.SoundbarState
import com.nocte.tv.ui.AjustesOpening
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.BatteryMark
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.ControlGrid
import com.nocte.tv.ui.look.ControlRow
import com.nocte.tv.ui.look.ControlTile
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyCaps
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PanelHeadKeys
import com.nocte.tv.ui.look.PillGrid
import com.nocte.tv.ui.look.RowChevron
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.SliderRow
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoPanel
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelSection
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.panelShade
import com.nocte.tv.ui.look.rememberSettling
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.android.awaitFrame

/** What the panel's pieces do: Android's work in QuickActivity, nothing in the shots. */
internal interface QuickActions {
    fun stepVolume(up: Boolean)
    fun toggleMute()
    /** One of the household's Sonos soundbar's two, flipped. */
    fun flip(eq: Eq)
    /** Android's Red e Internet: no app but Android's may join a Wi-Fi. */
    fun network()
    /** Hears the networks near while their page shows. */
    fun hear(on: Boolean)
    fun forget(network: Network)
    /** Android's own page of one paired device (Conectar, Desconectar, Olvidar), else its pairing. */
    fun device(device: Device)
    /** Looks for what is near while Bluetooth's list shows, asking Android's leave first where it is not given. */
    fun look(on: Boolean)
    fun pair(near: Near)
    /** Android's own pairing of a remote or an accessory. */
    fun pairing()
    /** Android's question to turn Bluetooth on. */
    fun bluetoothOn()
    /** Android's question for the nearby devices, where the computer has not granted it. */
    fun allowBluetooth()
    /** Android's Pantalla y sonido. */
    fun picture()
    fun sleep(pick: SleepPick)
    /** One of the foot's buttons, the panel closing. */
    fun key(button: PanelKey)
}

/** What plays behind the panel. */
internal enum class Behind { NOTHING, FILM, EPISODE, CHANNEL }

/** The panel's pages: its own, and those its tiles open in its place, the hours in the Temporizador's. */
internal enum class QuickPage { MAIN, NETWORK, BLUETOOTH, SLEEP, HOURS }

/**
 * Panel rápido, the TV's control centre (native/docs/brisa/sistema.py, approved on 30 December 2026): the player's own panel
 * ([VideoPanel]) at the right over whatever shows, a film, another app or Nocte's pages. At its head its name, the day, the
 * weather and the time, and under them Ajustes, with the focus as it opens, Reposo and Apagar ([keys]: the household, 31 December
 * 2026); then the sound (the volume, which has the focus over a video, where Ajustes is not, and the Sonos soundbar's two
 * switches), the TV's things as tiles, their box in the accent while they work (Red, Bluetooth, Temporizador, Imagen), and what is
 * connected with its battery. Red ([networks]; null, it opens Android's page),
 * Bluetooth and the Temporizador open in the panel's place; Back comes back from them, to their tile, and closes the panel from its own page. It comes over the screen as every
 * panel does ([com.nocte.tv.ui.look.Settles]), which dims under it. [page]: the shots open it on another.
 */
@Composable
internal fun QuickPanel(state: QuickState, sleep: SleepState?, soundbar: Soundbar?, sonos: SoundbarState?, near: NearState, networks: NetworksState?,
                        actions: QuickActions, open: Boolean, behind: Behind, keys: List<PanelKey>, now: LocalDateTime, weather: String?,
                        onBack: () -> Unit, onClosed: () -> Unit, page: QuickPage = QuickPage.MAIN) {
    val settling = rememberSettling(open, onClosed)
    var at by remember { mutableStateOf(page) }
    // Back from a tile's page: the focus comes back to the tile, not to the volume
    var from by remember { mutableStateOf<Tile?>(null) }
    fun main(tile: Tile) {
        from = tile
        at = QuickPage.MAIN
    }
    BackHandler(enabled = open) {
        when (at) {
            QuickPage.MAIN -> onBack()
            QuickPage.NETWORK -> main(Tile.NETWORK)
            QuickPage.BLUETOOTH -> main(Tile.BLUETOOTH)
            QuickPage.SLEEP -> main(Tile.SLEEP)
            QuickPage.HOURS -> at = QuickPage.SLEEP
        }
    }
    // Over a video its side alone darkens, as under the player's own panels; over a page or another app the whole of it
    val whole = behind == Behind.NOTHING
    Box(Modifier.fillMaxSize().then(if (whole) Modifier else Modifier.panelShade { settling.shown })) {
        VideoPanel(Modifier.align(Alignment.CenterEnd), width = ControlGrid.PANEL_W, settling = settling, dims = whole) {
            when (at) {
                QuickPage.MAIN -> Controls(state, sleep, soundbar, sonos, networks != null, actions, keys, now, weather, from) { at = it }
                QuickPage.NETWORK -> NetworkPage(state.net, networks ?: NetworksState(), actions, now)
                QuickPage.BLUETOOTH -> BluetoothPage(state.bluetooth, near, actions, now)
                QuickPage.SLEEP -> if (sleep != null) SleepPage(sleep, behind, now, onHours = { at = QuickPage.HOURS }) {
                    actions.sleep(it)
                    main(Tile.SLEEP)
                } else LaunchedEffect(Unit) { main(Tile.SLEEP) }
                QuickPage.HOURS -> HoursPage(sleep, now) {
                    actions.sleep(it)
                    main(Tile.SLEEP)
                }
            }
        }
    }
}

/** The head every page of the panel has: its name, a line under it, and the time. */
@Composable
private fun Head(title: String, note: String, now: LocalDateTime) =
    VideoPanelTitle(title, note = note, aside = { BasicText("%02d:%02d".format(now.hour, now.minute), style = CLOCK, maxLines = 1) })

/** The panel's own page; the focus on Ajustes as it shows, on the volume where that is not, or on the tile it comes back [from]. */
@Composable
private fun ColumnScope.Controls(state: QuickState, sleep: SleepState?, soundbar: Soundbar?, sonos: SoundbarState?, networks: Boolean, actions: QuickActions,
                                 keys: List<PanelKey>, now: LocalDateTime, weather: String?, from: Tile?, onPage: (QuickPage) -> Unit) {
    val volume = remember { FocusRequester() }
    val back = remember { FocusRequester() }
    val foremost = remember { FocusRequester() }
    val locale = LocalConfiguration.current.locales[0]
    // The screensaver's date line: "Lunes, 7 de diciembre · 14°"
    val day = DateTimeFormatter.ofPattern(stringResource(R.string.dream_date), locale).format(now).replaceFirstChar { it.titlecase(locale) }
    Head(stringResource(R.string.quick_title), if (weather != null) stringResource(R.string.quick_pair, day, weather) else day, now)
    if (keys.isNotEmpty()) PanelHeadKeys(foremost, keys.map { button ->
        GroupButton(when (button) {
            PanelKey.SETTINGS -> Icons.gear
            PanelKey.REST -> Icons.moon
            PanelKey.OFF -> Icons.power
        }, stringResource(when (button) {
            PanelKey.SETTINGS -> R.string.place_settings
            PanelKey.REST -> R.string.quick_rest
            PanelKey.OFF -> R.string.quick_off
        }), if (button == keys.first()) Modifier.focusRequester(foremost) else Modifier, key = button) { actions.key(button) }
    }) { index, on ->
        // Ajustes composes itself ahead while the focus rests on its button (look.md 13)
        if (keys.getOrNull(index) == PanelKey.SETTINGS) AjustesOpening.near = on
    }
    VideoPanelList {
        VideoPanelSection(if (soundbar != null) stringResource(R.string.quick_sound_named, soundbar.name)
            else stringResource(R.string.quick_sound), first = true)
        VolumeRow(state.sound, soundbar, actions, Modifier.focusRequester(volume))
        if (sonos != null) ControlRow {
            for (eq in Eq.entries) {
                val on = sonos.value(eq)
                ControlTile(if (eq == Eq.NIGHT) Icons.moon else Icons.users,
                    stringResource(if (eq == Eq.NIGHT) R.string.sound_night else R.string.quick_speech),
                    stringResource(when {
                        sonos.refused?.eq == eq -> R.string.quick_sonos_refused
                        on == true -> R.string.quick_sonos_on
                        on == false -> R.string.quick_sonos_off
                        else -> R.string.quick_sonos
                    }), { actions.flip(eq) }, Modifier.weight(1f), on = on == true)
            }
        }
        VideoPanelSection(stringResource(R.string.quick_tv))
        for (line in tiles(sleep != null, state.bluetooth.present)) ControlRow {
            for (tile in line) {
                val place = Modifier.weight(1f).then(if (tile == from) Modifier.focusRequester(back) else Modifier)
                when (tile) {
                    Tile.NETWORK -> ControlTile(Icons.wifi, stringResource(R.string.quick_network), netWords(netLine(state.net)),
                        { if (networks) onPage(QuickPage.NETWORK) else actions.network() }, place)
                    Tile.BLUETOOTH -> {
                        val said = btLine(state.bluetooth)
                        ControlTile(Icons.bluetooth, stringResource(R.string.quick_bluetooth), btWords(said), {
                            when (said) {
                                BtLine.NotAllowed -> actions.allowBluetooth()
                                BtLine.Off -> actions.bluetoothOn()
                                else -> onPage(QuickPage.BLUETOOTH)
                            }
                        }, place)
                    }
                    Tile.SLEEP -> if (sleep != null) ControlTile(Icons.clock, stringResource(R.string.sleep_title), sleepWords(sleep),
                        { onPage(QuickPage.SLEEP) }, place, on = sleep.pick != SleepPick.Off)
                    Tile.PICTURE -> ControlTile(Icons.sun, stringResource(R.string.quick_picture), pictureWords(state.picture),
                        { actions.picture() }, place)
                }
            }
        }
        val devices = connected(state.bluetooth.devices)
        if (devices.isNotEmpty()) {
            VideoPanelSection(stringResource(R.string.quick_bt_connected))
            for (device in devices) VideoPanelRow(device.name, { actions.device(device) }, icon = kindIcon(device.kind)) { DeviceEnd(device, it) }
        }
    }
    DisposableEffect(Unit) { onDispose { AjustesOpening.near = false } }
    TakeFocus(if (from != null) back else if (PanelKey.SETTINGS in keys) foremost else volume)
}

/** The page's first focus, once it is laid out. */
@Composable
private fun TakeFocus(asked: FocusRequester) = LaunchedEffect(Unit) {
    awaitFrame()
    runCatching { asked.requestFocus() }
}

/** The keys at a page's foot, in the words' line. */
@Composable
private fun Foothold(hint: Int = R.string.quick_page_hint) = KeyCaps(stringResource(hint),
    Modifier.fillMaxWidth().padding(start = VideoGrid.PANEL_WORDS.dp, top = Space.S12.dp, end = VideoGrid.PANEL_WORDS.dp, bottom = Space.S28.dp))

/** The time at the panel's head, the corner's own (on the panel, no shadow). */
private val CLOCK get() = Type.cornerTime.copy(shadow = null)

/**
 * The volume: the slider where the level is known, else a row that says where it shows (over HDMI-CEC the TV or the soundbar
 * keeps it and shows its own bar) or that it is fixed here. Left and Right change it and OK mutes it either way, as the
 * remote's own keys would.
 */
@Composable
private fun VolumeRow(sound: Sound, soundbar: Soundbar?, actions: QuickActions, modifier: Modifier) {
    val step: (Boolean) -> Unit = { up -> if (soundbar != null) soundbar.step(up) else actions.stepVolume(up) }
    val mute = { if (soundbar != null) soundbar.toggleMute() else actions.toggleMute() }
    val level = if (soundbar != null) soundbar.volume else sound.percent.takeIf { sound.known }
    if (level != null) {
        val muted = soundbar?.muted ?: sound.muted
        val at = animateFloatAsState(level.coerceIn(0, 100) / 100f, Motion.fade(Cinema.FOCUS_MS), label = "volume")
        SliderRow(if (soundbar != null) Icons.soundbar else Icons.volume, { at.value },
            if (muted) stringResource(R.string.quick_sound_muted) else "$level", step, mute, modifier) {}
    } else VideoPanelRow(stringResource(if (sound.fixed) R.string.quick_sound_fixed else R.string.quick_sound_tv), mute,
        modifier.onKeyEvent { event ->
            val up = when (event.key) {
                Key.DirectionLeft -> false
                Key.DirectionRight -> true
                else -> return@onKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) step(up)
            true
        }, line = stringResource(if (sound.fixed) R.string.quick_sound_fixed_note else R.string.quick_sound_tv_note),
        icon = Icons.volume)
}

/**
 * Bluetooth, in the panel's place: theirs, the connected first with their battery, whose OK opens Android's own page of each
 * (Conectar, Desconectar, Olvidar: no app but Android's may do those); and what is near, which OK pairs, looked for while the
 * page shows. Android asks to confirm a pairing in its own window. Last, Android's own pairing, for what Nocte does not find
 * (before Android 12 the only one: NearState.possible).
 */
@Composable
private fun ColumnScope.BluetoothPage(bluetooth: Bluetooth, near: NearState, actions: QuickActions, now: LocalDateTime) {
    val first = remember { FocusRequester() }
    val devices = ordered(bluetooth.devices)
    DisposableEffect(Unit) {
        actions.look(true)
        onDispose { actions.look(false) }
    }
    Head(stringResource(R.string.quick_bluetooth), stringResource(R.string.quick_bt_page_note), now)
    VideoPanelList {
        if (devices.isNotEmpty()) VideoPanelSection(stringResource(R.string.quick_bt_yours), first = true)
        devices.forEachIndexed { index, device ->
            VideoPanelRow(device.name, { actions.device(device) }, if (index == 0) Modifier.focusRequester(first) else Modifier,
                line = stringResource(if (device.connected) R.string.quick_bt_row_connected else R.string.quick_bt_row_paired),
                icon = kindIcon(device.kind)) { DeviceEnd(device, it) }
        }
        if (near.possible) VideoPanelSection(stringResource(R.string.quick_bt_near), first = devices.isEmpty())
        for (one in near.found) composeKey(one.address) {
            VideoPanelRow(one.name, { actions.pair(one) }, line = stringResource(when (one.address) {
                near.pairing -> R.string.quick_bt_pairing
                near.failed -> R.string.quick_bt_failed
                else -> R.string.quick_bt_pair
            }), icon = kindIcon(one.kind)) { RowChevron(it) }
        }
        // One row for the looking and for looking again, so that the focus on it stays as the looking ends
        if (near.possible) VideoPanelRow(stringResource(if (near.looking) R.string.quick_bt_looking else R.string.quick_bt_again),
            { if (!near.looking) actions.look(true) }, if (devices.isEmpty()) Modifier.focusRequester(first) else Modifier,
            line = stringResource(R.string.quick_bt_looking_note), icon = if (near.looking) Icons.bluetooth else Icons.sync) {
            LoadingMark(near.looking, size = MarkSize.SMALL)
        }
        VideoPanelRow(stringResource(R.string.quick_bt_android), { actions.pairing() },
            if (devices.isEmpty() && !near.possible) Modifier.focusRequester(first) else Modifier, icon = Icons.gear) { RowChevron(it) }
    }
    Foothold()
    TakeFocus(first)
}

/**
 * The Wi-Fi's networks, in the panel's place (NocteOS): the one in use with how well it comes; the ones the TV keeps, whose OK
 * offers to forget them, in red, and a second OK does; and those near, whose OK opens Android's page, as the last row does: only
 * Android's own may join one. Heard while the page shows.
 */
@Composable
private fun ColumnScope.NetworkPage(net: Net, networks: NetworksState, actions: QuickActions, now: LocalDateTime) {
    val first = remember { FocusRequester() }
    DisposableEffect(Unit) {
        actions.hear(true)
        onDispose { actions.hear(false) }
    }
    // The one whose next OK forgets it; another row's focus lets it be
    var leaving by remember { mutableStateOf<String?>(null) }
    val here = networks.found.firstOrNull { it.here }
    val kept = networks.found.filter { it.kept.isNotEmpty() && !it.here }
    val others = networks.found.filter { it.kept.isEmpty() && !it.here }
    Head(stringResource(R.string.quick_network), stringResource(R.string.quick_net_page_note), now)
    VideoPanelList {
        VideoPanelSection(stringResource(R.string.quick_net_now), first = true)
        VideoPanelRow(netWords(netLine(net)), { actions.network() }, Modifier.focusRequester(first),
            line = if (net.kind == NetKind.WIFI) signalWords(net.signal ?: here?.signal, open = false) else null,
            icon = if (net.kind == NetKind.ETHERNET) Icons.input else Icons.wifi, current = net.kind != NetKind.NONE) { RowChevron(it) }
        if (kept.isNotEmpty()) VideoPanelSection(stringResource(R.string.quick_net_kept))
        for (one in kept) composeKey(one.name) {
            val asks = leaving == one.name
            VideoPanelRow(if (asks) stringResource(R.string.quick_net_forget, one.name) else one.name, {
                if (asks) actions.forget(one)
                leaving = if (asks) null else one.name
            }, line = stringResource(R.string.quick_net_forget_ask).takeIf { asks } ?: one.signal?.let { signalWords(it, open = false) }
                ?: stringResource(R.string.quick_net_far),
                icon = if (asks) Icons.trash else Icons.wifi, danger = asks, onFocused = { if (!it && leaving == one.name) leaving = null })
        }
        if (others.isNotEmpty()) VideoPanelSection(stringResource(R.string.quick_bt_near))
        for (one in others.take(NEAR_MOST)) composeKey(one.name) {
            VideoPanelRow(one.name, { actions.network() }, line = signalWords(one.signal, one.open), icon = Icons.wifi) { RowChevron(it) }
        }
        VideoPanelRow(stringResource(if (networks.looking) R.string.quick_net_looking else R.string.quick_bt_again),
            { if (!networks.looking) actions.hear(true) }, icon = if (networks.looking) Icons.wifi else Icons.sync) {
            LoadingMark(networks.looking, size = MarkSize.SMALL)
        }
        VideoPanelRow(stringResource(R.string.quick_net_android), { actions.network() }, icon = Icons.gear) { RowChevron(it) }
    }
    Foothold()
    TakeFocus(first)
}

/** A street's worth of networks is no list: the strongest. */
private const val NEAR_MOST = 8

/** «Señal excelente», and that anyone may join it. */
@Composable
private fun signalWords(signal: Signal?, open: Boolean): String {
    val words = stringResource(when (signal) {
        null, Signal.WEAK -> R.string.quick_signal_weak
        Signal.FAIR -> R.string.quick_signal_fair
        Signal.GOOD -> R.string.quick_signal_good
        Signal.EXCELLENT -> R.string.quick_signal_excellent
    })
    return if (open) stringResource(R.string.quick_net_open, words) else words
}

/** A device's row's end: its battery where it tells it, else that it opens. */
@Composable
private fun RowScope.DeviceEnd(device: Device, p: () -> Float) {
    val battery = device.battery
    if (battery != null) BatteryMark(battery, stringResource(R.string.quick_battery, battery)) else RowChevron(p)
}

/**
 * The Temporizador, in the panel's place: in some minutes, at the end of what plays where it has one, or at an hour; and what
 * takes it off, while it is set. In NocteOS the TV goes off whatever is on (quick/TvSleep.kt); in the shared Nocte the video stops.
 */
@Composable
private fun ColumnScope.SleepPage(sleep: SleepState, behind: Behind, now: LocalDateTime, onHours: () -> Unit, onPick: (SleepPick) -> Unit) {
    val first = remember { FocusRequester() }
    val pick = sleep.pick
    val chosen = SLEEP_MINUTES.indexOf((pick as? SleepPick.Minutes)?.minutes).coerceAtLeast(0)
    Head(stringResource(R.string.sleep_title), stringResource(R.string.quick_sleep_note), now)
    VideoPanelList {
        VideoPanelSection(stringResource(R.string.quick_sleep_in), first = true)
        PillGrid(SLEEP_MINUTES.mapIndexed { index, minutes ->
            { place -> SelectChip(minutesWords(minutes), pick == SleepPick.Minutes(minutes), { onPick(SleepPick.Minutes(minutes)) },
                if (index == chosen) place.focusRequester(first) else place) }
        }, Modifier.padding(start = VideoGrid.PANEL_INSET.dp, top = Space.S8.dp, end = VideoGrid.PANEL_INSET.dp))
        VideoPanelSection(stringResource(R.string.quick_sleep_or), Modifier.padding(top = Space.S12.dp))
        val end = sleep.end
        if (end != null) VideoPanelRow(stringResource(if (behind == Behind.EPISODE) R.string.sleep_end_episode else R.string.sleep_end_film),
            { onPick(SleepPick.AtEnd) }, line = stringResource(R.string.quick_sleep_at, clockWords(end)), icon = Icons.film, chosen = pick == SleepPick.AtEnd)
        val hour = (pick as? SleepPick.Hour)?.at
        VideoPanelRow(stringResource(R.string.quick_sleep_hour), onHours,
            line = if (hour != null) stringResource(R.string.quick_sleep_at, clockWords(hour)) else stringResource(R.string.quick_sleep_hour_note),
            icon = Icons.clock) { RowChevron(it) }
        if (pick != SleepPick.Off) VideoPanelRow(stringResource(R.string.quick_sleep_clear), { onPick(SleepPick.Off) },
            line = sleep.at?.let { stringResource(R.string.quick_sleep_set, clockWords(it)) }, icon = Icons.close)
    }
    Foothold()
    TakeFocus(first)
}

/** «A una hora»: the half hours to come, the one set chosen. */
@Composable
private fun ColumnScope.HoursPage(sleep: SleepState?, now: LocalDateTime, onPick: (SleepPick) -> Unit) {
    val first = remember { FocusRequester() }
    // The hours as the page opened: none goes from under the focus as a minute passes
    val hours = remember { sleepHours(now).map { it.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() } }
    val set = (sleep?.pick as? SleepPick.Hour)?.at
    val focused = hours.indexOf(set).coerceAtLeast(0)
    Head(stringResource(R.string.quick_sleep_hours), stringResource(R.string.quick_sleep_note), now)
    VideoPanelList {
        hours.forEachIndexed { index, at ->
            VideoPanelRow(clockWords(at), { onPick(SleepPick.Hour(at)) }, if (index == focused) Modifier.focusRequester(first) else Modifier,
                icon = Icons.clock, chosen = at == set)
        }
    }
    Foothold(R.string.quick_hours_hint)
    TakeFocus(first)
}

/** An hour of the wall clock's, as the corner says it. */
private fun clockWords(at: Long): String =
    DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))

/** «45 min», «1 hora», «1 h 30 min», «2 horas». */
@Composable
private fun minutesWords(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.quick_minutes, minutes)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.quick_hours, minutes / 60, minutes / 60)
    else -> stringResource(R.string.quick_hours_minutes, minutes / 60, minutes % 60)
}

private fun kindIcon(kind: DeviceKind): ImageVector = when (kind) {
    DeviceKind.PAD -> Icons.game
    DeviceKind.HEADPHONES -> Icons.headphones
    DeviceKind.SPEAKER -> Icons.volume
    DeviceKind.KEYBOARD -> Icons.keyboard
    DeviceKind.REMOTE -> Icons.tv
    DeviceKind.OTHER -> Icons.bluetooth
}

// ----- the tiles' lines --------------------------------------------------------------------------------------------

@Composable
private fun netWords(line: NetLine): String = when (line) {
    NetLine.None -> stringResource(R.string.quick_net_none)
    is NetLine.Cable -> stringResource(if (line.internet) R.string.quick_cable else R.string.quick_no_internet)
    is NetLine.Other -> stringResource(if (line.internet) R.string.quick_net_other else R.string.quick_no_internet)
    is NetLine.Wifi -> if (line.internet) line.name ?: stringResource(R.string.quick_wifi) else stringResource(R.string.quick_no_internet)
}

@Composable
private fun btWords(line: BtLine): String = when (line) {
    BtLine.Off -> stringResource(R.string.quick_bt_off)
    BtLine.NotAllowed -> stringResource(R.string.quick_bt_ask)
    BtLine.NonePaired -> stringResource(R.string.quick_bt_none)
    is BtLine.NoneConnected -> stringResource(R.string.quick_bt_none_connected)
    is BtLine.Connected -> pluralStringResource(R.plurals.quick_bt_count, line.others + 1, line.others + 1)
}

/** The picture's mode, «4K · Dolby Vision»; else what Android's page is. */
@Composable
private fun pictureWords(picture: Picture): String =
    listOfNotNull(resolution(picture.height), picture.hdr?.let { hdrName(it) }).joinToString(" · ")
        .ifEmpty { stringResource(R.string.android_display_sound) }

private fun hdrName(hdr: Hdr): String = when (hdr) {
    Hdr.DOLBY_VISION -> "Dolby Vision"
    Hdr.HDR10_PLUS -> "HDR10+"
    Hdr.HDR10 -> "HDR10"
    Hdr.HLG -> "HLG"
}

@Composable
private fun sleepWords(sleep: SleepState): String {
    val at = sleep.at
    return when {
        sleep.pick == SleepPick.Off -> stringResource(R.string.quick_sleep_off)
        sleep.pick == SleepPick.AtEnd || at == null -> stringResource(R.string.sleep_at_end)
        else -> stringResource(R.string.quick_sleep_at, clockWords(at))
    }
}
