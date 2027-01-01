package com.nocte.tv.games

import android.content.Context
import android.hardware.input.InputManager
import android.hardware.lights.Light
import android.hardware.lights.LightState
import android.hardware.lights.LightsManager
import android.hardware.lights.LightsRequest
import android.os.Build
import android.view.InputDevice
import android.view.Window
import androidx.annotation.RequiresApi
import com.nocte.tv.Older
import com.nocte.tv.Out

/**
 * What the TV and the pads do while a game plays (roadmap.md, 7.5): the TV is asked to leave its picture's work, which adds
 * its delay to every button (HDMI's low latency, the TV's own game mode, where it has it and lets a source ask); the pads'
 * lights take the household's accent, and say which player each is. [end] gives everything back. Android lets an app ask the
 * TV from Android 11 on, and set a pad's lights from Android 12: before, the TV and the pads stay as they are.
 */
internal class GameMode(private val context: Context, private val window: Window?) {
    private var lights: List<AutoCloseable> = emptyList()

    fun begin(accent: Int) {
        val can = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Older.display(context)?.isMinimalPostProcessingSupported == true
        if (can) window?.setPreferMinimalPostProcessing(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) lights = pads().mapIndexedNotNull { index, pad -> runCatching { light(pad, index + 1, accent) }.getOrNull() }
        Out.i("games: game mode ${if (can) "asked of the TV" else "not on this TV"}, ${lights.size} pads lit")
    }

    fun end() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) window?.setPreferMinimalPostProcessing(false)
        lights.forEach { runCatching { it.close() } }
        lights = emptyList()
    }

    private fun pads(): List<InputDevice> {
        val input = context.getSystemService(InputManager::class.java) ?: return emptyList()
        return input.inputDeviceIds.toList().mapNotNull(input::getInputDevice)
            .filter { Pads.isPad(it.name, it.sources, it.controllerNumber, it.isVirtual) }
            .distinctBy { it.descriptor }.sortedBy { it.controllerNumber }
    }

    /** [pad]'s lights as its [player]'s, while the session is open; null when it has none Android may set. */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun light(pad: InputDevice, player: Int, accent: Int): LightsManager.LightsSession? {
        val manager = pad.lightsManager
        val states = manager.lights.mapNotNull { light -> state(light, player, accent)?.let { light to it } }
        if (states.isEmpty()) return null
        val request = LightsRequest.Builder().apply { states.forEach { (light, state) -> addLight(light, state) } }.build()
        return manager.openSession().also { it.requestLights(request) }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun state(light: Light, player: Int, accent: Int): LightState? = when {
        light.type == Light.LIGHT_TYPE_PLAYER_ID -> LightState.Builder().setPlayerId(player).build()
        light.hasRgbControl() -> LightState.Builder().setColor(accent or (0xFF shl 24)).build()
        else -> null
    }
}
