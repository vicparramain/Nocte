package com.nocte.tv.quick

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.Out
import com.nocte.tv.games.Pads

/** Something near that may be paired. [address] is for Android alone: never shown, logged or kept. */
data class Near(val name: String, val kind: DeviceKind, val address: String)

/**
 * What the pairing knows: whether it looks, what it has found, the one being paired, and the one that would not; and whether
 * Nocte may look at all on this Android ([NearbySearch]).
 */
data class NearState(val looking: Boolean = false, val found: List<Near> = emptyList(), val pairing: String? = null,
                     val failed: String? = null, val possible: Boolean = true)

/**
 * Android's leave to see the devices paired with the TV: «Dispositivos cercanos» from Android 12 on, asked of the household;
 * before, Bluetooth's own, which every app has as it installs (the shared Nocte's manifest).
 */
internal val SEE_DEVICES: String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else Manifest.permission.BLUETOOTH

/** What is found, each once, a pad first; what is no remote, pad, sound or keyboard (a neighbour's phone) is left out. */
fun nearby(found: List<Near>, more: Near): List<Near> =
    if (more.kind == DeviceKind.OTHER) found
    else (found.filterNot { it.address == more.address } + more).sortedWith(compareBy({ it.kind.ordinal }, { it.name.lowercase() }))

/**
 * Pairing from Panel rápido, as any app may: Android's discovery while Bluetooth's list shows ([ROUNDS] of its twelve seconds),
 * and its bond with the one chosen, which Android asks the household to confirm in a window of its own. Android connects a pad
 * or headphones once paired; no app but its own may ask for that. States and counts reach the log, never a name.
 *
 * From Android 12 on alone ([POSSIBLE]): before, Android tells what is near only to an app that may know where the TV is, which
 * Nocte never asks. There the page lists the paired devices and leaves pairing to Android's own.
 */
internal class NearbySearch(private val context: Context) {
    var state by mutableStateOf(NearState(possible = POSSIBLE))
        private set

    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var rounds = 0
    private var listening = false

    /** Whether Nocte may look and pair («Dispositivos cercanos», which Android asks once for all). */
    fun allowed(): Boolean = NEEDED.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    @SuppressLint("MissingPermission") // allowed() first
    fun start() {
        val adapter = adapter ?: return
        if (!POSSIBLE || !allowed() || !adapter.isEnabled) return
        if (!listening) {
            val filter = IntentFilter(BluetoothDevice.ACTION_FOUND).apply {
                addAction(BluetoothDevice.ACTION_NAME_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            // Bluetooth's own process sends these, which Android does not count as the system: exported, though none else may send them
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(heard, filter, Context.RECEIVER_EXPORTED)
            else @Suppress("UnspecifiedRegisterReceiverFlag") context.registerReceiver(heard, filter)
            listening = true
        }
        rounds = 1
        state = NearState(looking = runCatching { adapter.startDiscovery() }.getOrDefault(false))
        Out.i("quick: ${if (state.looking) "looking for what is near" else "Android would not look"}")
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        if (!listening) return
        listening = false
        runCatching { context.unregisterReceiver(heard) }
        runCatching { adapter?.cancelDiscovery() }
        Out.i("quick: ${state.found.size} near")
        state = NearState()
    }

    @SuppressLint("MissingPermission")
    fun pair(near: Near) {
        val adapter = adapter ?: return
        if (state.pairing != null) return
        // A discovery under way makes a bond slow or fail (Android's own note)
        rounds = ROUNDS
        runCatching { adapter.cancelDiscovery() }
        val asked = runCatching { adapter.getRemoteDevice(near.address).createBond() }.getOrDefault(false)
        state = state.copy(looking = false, pairing = near.address.takeIf { asked }, failed = near.address.takeIf { !asked })
        Out.i("quick: pairing a ${near.kind.name.lowercase()} ${if (asked) "asked" else "refused"}")
    }

    private val heard = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            val device = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND, BluetoothDevice.ACTION_NAME_CHANGED -> runCatching {
                    if (device == null || device.bondState != BluetoothDevice.BOND_NONE) return
                    val name = Pads.shortName(intent.getStringExtra(BluetoothDevice.EXTRA_NAME) ?: device.name ?: return)
                    val type = device.bluetoothClass
                    val kind = kindOf(type?.majorDeviceClass ?: 0, type?.deviceClass ?: 0, name, emptySet())
                    state = state.copy(found = nearby(state.found, Near(name, kind, device.address)))
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    val again = rounds < ROUNDS && state.pairing == null && runCatching { adapter?.startDiscovery() }.getOrNull() == true
                    if (again) rounds++ else state = state.copy(looking = false)
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    if (device == null || device.address != state.pairing) return
                    when (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)) {
                        BluetoothDevice.BOND_BONDED -> {
                            Out.i("quick: paired")
                            state = state.copy(found = state.found.filterNot { it.address == device.address }, pairing = null)
                        }
                        BluetoothDevice.BOND_NONE -> {
                            Out.i("quick: not paired")
                            state = state.copy(pairing = null, failed = device.address)
                        }
                    }
                }
            }
        }
    }

    companion object {
        val POSSIBLE: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        @SuppressLint("InlinedApi") // asked only where POSSIBLE
        val NEEDED = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        private const val ROUNDS = 3
    }
}
