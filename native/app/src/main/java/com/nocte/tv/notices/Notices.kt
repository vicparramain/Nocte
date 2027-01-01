package com.nocte.tv.notices

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.games.Pads
import com.nocte.tv.live.Reminders
import com.nocte.tv.quick.Device
import com.nocte.tv.quick.DeviceKind
import com.nocte.tv.quick.QuickReader
import com.nocte.tv.quick.SEE_DEVICES
import com.nocte.tv.ui.Freshness
import com.nocte.tv.update.Deliveries
import com.nocte.tv.update.Phase
import com.nocte.tv.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The status corner's notices (native/docs/spike.md: Notices): one more piece at the corner's left end that comes and goes by
 * itself, one at a time ([NoticeQueue]). [run] tells them while the corner is free (ui/StatusCorner.kt says when: never over a
 * video, a game, the wizard, the screensaver or Panel rápido); meanwhile they wait, and go untold once no longer true.
 */
object Notices {
    private const val FILE = "notices"
    private const val TOLD = "told"
    /** Before the first and between two, how long each holds (a programme beginning longer), and how long is seen. */
    private const val BEFORE_MS = 1_200L
    private const val HOLD_MS = 8_000L
    private const val HOLD_NOW_MS = 20_000L
    private const val SEEN_MS = 2_500L
    private const val STEP_MS = 250L

    /** What the corner shows now. */
    var shown by mutableStateOf<CornerNotice?>(null)
        private set

    private val lock = Any()
    @Volatile private var queue = NoticeQueue()
    @Volatile private var app: Context? = null
    /** One more at each change of [queue]. */
    private var turn by mutableIntStateOf(0)
    private var standing = false

    private fun now() = System.currentTimeMillis() / 1000

    fun load(context: Context) {
        synchronized(lock) {
            if (app != null) return
            app = context.applicationContext
            queue = queue.copy(told = NoticeQueue.read(prefs(context).getString(TOLD, null)) + queue.told)
        }
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun change(block: (NoticeQueue) -> NoticeQueue) {
        synchronized(lock) {
            val before = queue
            queue = block(before)
            if (queue === before) return
            turn++
            if (queue.told != before.told) app?.let { prefs(it).edit().putString(TOLD, NoticeQueue.write(queue.told)).apply() }
        }
    }

    fun offer(context: Context, notice: CornerNotice) {
        load(context)
        change { it.offer(notice, now()) }
    }

    fun withdraw(gone: (CornerNotice) -> Boolean) = change { it.without(gone) }

    /** OK on it: told, and gone. */
    fun taken(notice: CornerNotice) = change { it.told(notice, now()) }

    /** What comes to these series was said elsewhere (Buenos días): not again. */
    fun said(series: Collection<java.util.UUID>) = change { queue -> series.fold(queue) { all, id -> NoticeRules.said(all, id.toString(), now()) } }

    /** Tells what waits, one after another; [held] while the focus is in the corner, which keeps the one on show there. */
    suspend fun run(held: () -> Boolean) {
        if (standing) return
        while (true) {
            snapshotFlow { turn }.first { queue.next(now()) != null }
            delay(BEFORE_MS)
            val notice = queue.next(now()) ?: continue
            val since = SystemClock.uptimeMillis()
            shown = notice
            Out.i("notices: ${notice.kind.name.lowercase()} told")
            try {
                var left = if (notice.kind == NoticeKind.NOW) HOLD_NOW_MS else HOLD_MS
                while (left > 0 && queue.has(notice) && now() < notice.until) {
                    delay(STEP_MS)
                    if (!held()) left -= STEP_MS
                }
            } finally {
                // Covered before anyone could read it, it waits again
                if (SystemClock.uptimeMillis() - since >= SEEN_MS && queue.has(notice)) change { it.told(notice, now()) }
                shown = null
            }
        }
    }

    /** The shots' notice, on show without its queue; null, none. */
    internal fun standIn(notice: CornerNotice?) {
        standing = true
        shown = notice
    }
}

/** Where the notices come from: only what Nocte already reads for itself, no server asked for them. */
object NoticeKeeper {
    /** The batteries are read this often while nothing plays, and as a device comes or goes (once it has settled). */
    private const val DEVICES_EVERY_MS = 5 * 60_000L
    private const val SETTLE_MS = 2_000L

    suspend fun run(context: Context) = coroutineScope {
        val app = context.applicationContext
        Notices.load(app)
        // What came to the series the household follows, as the cards' chips hear it (ui/FreshChip.kt)
        launch {
            snapshotFlow { Freshness.heardOf }.collect { list ->
                NoticeRules.fresh(list, System.currentTimeMillis() / 1000).forEach { Notices.offer(app, it) }
            }
        }
        // The programmes with Avísame, five minutes ahead
        launch {
            withContext(Dispatchers.IO) { Reminders.load(app) }
            snapshotFlow { Reminders.current }.collectLatest { list ->
                val ids = list.map { "soon:${it.id}" }.toSet()
                Notices.withdraw { it.kind == NoticeKind.SOON && it.key !in ids }
                while (true) {
                    val now = System.currentTimeMillis() / 1000
                    NoticeRules.soon(list, now).forEach { Notices.offer(app, it) }
                    val next = NoticeRules.nextSoon(list, now) ?: break
                    delay((next - now) * 1000)
                }
            }
        }
        launch {
            Updater.view.collect { view ->
                val version = view.version.takeIf { view.phase == Phase.READY }
                Notices.withdraw { it.kind == NoticeKind.UPDATE && it.name != version }
                if (version != null) Notices.offer(app, NoticeRules.update(version))
            }
        }
        if (Edition.DELIVERIES) launch {
            Deliveries.news.collect { at -> if (at != null) Notices.offer(app, NoticeRules.keys(at, Deliveries.until(at))) }
        }
        launch { devices(app) }
    }

    /** The pads' and the headphones' comings and batteries: the paired ones only where Android already lets Nocte see them. */
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private suspend fun devices(app: Context) {
        val reader = QuickReader(app)
        val moved = Channel<Unit>(Channel.CONFLATED)
        val heard = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                moved.trySend(Unit)
            }
        }
        val pads = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(id: Int) { moved.trySend(Unit) }
            override fun onInputDeviceRemoved(id: Int) { moved.trySend(Unit) }
            override fun onInputDeviceChanged(id: Int) = Unit
        }
        val input = app.getSystemService(InputManager::class.java)
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        // Bluetooth's own process sends these (quick/Nearby.kt), and only to an app that may see the devices
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(heard, filter, SEE_DEVICES, null, Context.RECEIVER_EXPORTED)
        else app.registerReceiver(heard, filter, SEE_DEVICES, null)
        input?.registerInputDeviceListener(pads, Handler(Looper.getMainLooper()))
        try {
            var before: List<Device>? = null
            while (true) {
                val read = withContext(Dispatchers.IO) { runCatching { read(app, reader) }.getOrNull() }
                if (read != null) {
                    val now = System.currentTimeMillis() / 1000
                    Notices.withdraw { NoticeRules.gone(it, read) }
                    (NoticeRules.batteries(read, now) + NoticeRules.connected(before, read, now)).forEach { Notices.offer(app, it) }
                    before = read
                }
                do {
                    val change = withTimeoutOrNull(DEVICES_EVERY_MS) { moved.receive() }
                } while (change == null && Quiet.playing)
                delay(SETTLE_MS)
            }
        } finally {
            runCatching { app.unregisterReceiver(heard) }
            runCatching { input?.unregisterInputDeviceListener(pads) }
        }
    }

    private fun read(app: Context, reader: QuickReader): List<Device> {
        val paired = if (reader.bluetoothAllowed())
            reader.bluetooth().devices else emptyList()
        val names = paired.map { it.name }.toSet()
        return paired + Pads.connected(app).filter { it.name !in names }.map { Device(it.name, DeviceKind.PAD, connected = true, battery = it.battery) }
    }
}
