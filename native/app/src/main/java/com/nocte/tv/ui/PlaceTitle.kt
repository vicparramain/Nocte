package com.nocte.tv.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead

/** A place's name's top: the scaffold's ([PageGrid.TOP]), where every page's head starts. */
internal const val PLACE_TITLE_TOP = PageGrid.TOP

/** Where a place's content starts under its name: its pills, or the sentence or the loader of a place with none ([PageGrid.CONTENT_TOP]). */
internal const val PLACE_CONTENT_TOP = PageGrid.CONTENT_TOP

/**
 * A place's name at its page's top (Películas, Mi lista, Juegos): the scaffold's head ([PageHead]), as every page has it.
 * Loading, empty or without Jellyfin, a place reads as itself from its top, its sentence where its content comes
 * ([PLACE_CONTENT_TOP]), never its name alone in the middle of the screen. [after] follows it on its line (a grid's count).
 */
@Composable
internal fun PlaceTitle(name: String, modifier: Modifier = Modifier, after: (@Composable RowScope.() -> Unit)? = null) =
    PageHead(name, modifier, after = after)

/**
 * A row's heading (RowHeading) on the line these pages' rows keep for theirs ([Home.HEADING_H]): its 52 px held to it, so
 * its words stay where the old headings' were and a row's cards where the row's height puts them.
 */
internal fun Modifier.headingLine(): Modifier = height(Home.HEADING_H.dp)
