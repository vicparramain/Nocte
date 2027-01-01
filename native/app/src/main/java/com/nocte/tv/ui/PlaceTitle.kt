package com.nocte.tv.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nocte.tv.ui.look.PageHead

/**
 * A place's name at its page's top (Películas, Mi lista, Juegos): the scaffold's head ([PageHead]), as every page has it.
 * Loading, empty or without Jellyfin, a place reads as itself from its top, its state where its content comes, never its
 * name alone in the middle of the screen. [after] follows it on its line (a grid's count).
 */
@Composable
internal fun PlaceTitle(name: String, modifier: Modifier = Modifier, after: (@Composable RowScope.() -> Unit)? = null) =
    PageHead(name, modifier, after = after)
