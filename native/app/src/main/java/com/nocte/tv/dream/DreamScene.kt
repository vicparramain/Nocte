package com.nocte.tv.dream

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The screensaver's scenes (Ajustes › Reposo › Escena): the desktop at rest (the default), or Galería, Inicio's picks dimmed. */
internal enum class RestScene { DESK, COVERS }

/**
 * The scene the screensaver shows, in the app's own settings ("dream_scene"; "dream", the old scenes' file, is cleared once
 * by [DreamStore.forgetOldScenes]). Read again as the screensaver or Ajustes › Reposo opens; the screensaver runs in
 * Nocte's process, so a choice reaches it at once. What was chosen before the desktop was one of them (until 30 December 2026)
 * says nothing of it: it is asked by a key of its own.
 */
internal object DreamScene {
    private const val FILE = "dream_scene"
    private const val SCENE = "rest"

    var scene by mutableStateOf(RestScene.DESK)
        private set

    fun load(context: Context) {
        scene = RestScene.entries.firstOrNull { it.name.lowercase() == prefs(context).getString(SCENE, null) } ?: RestScene.DESK
    }

    fun choose(context: Context, chosen: RestScene) {
        scene = chosen
        prefs(context).edit().putString(SCENE, chosen.name.lowercase()).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
