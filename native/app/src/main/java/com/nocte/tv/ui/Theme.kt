package com.nocte.tv.ui

import androidx.compose.runtime.Composable
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.nocte.tv.ui.look.Look

/**
 * The default theme's tones (ui/look/Look.kt) for androidx.tv's own widgets under [NocteTheme], and for the benches (the
 * glass bench, Glass.kt; the bench player, player/PlayerScreen.kt). Every screen of the household's draws with the kit's.
 */
object Palette {
    private val look = Look()
    val ground = look.ground
    val surface = look.surface
    val text = look.text
    val accent = look.accent
}

/** The bench player's words (player/PlayerScreen.kt), on the kit's roles. */
object Type {
}

@Composable
fun NocteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Palette.ground,
            surface = Palette.surface,
            onSurface = Palette.text,
            primary = Palette.accent,
            border = Palette.text,
        ),
        content = content,
    )
}
