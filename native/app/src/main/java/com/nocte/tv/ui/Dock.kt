package com.nocte.tv.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.apps.AppTile
import com.nocte.tv.ui.look.DOCK_CELL
import com.nocte.tv.ui.look.DockLetter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An app's icon as the dock's own, its mark on its colour (apps/DockMark.kt), filling its cell of the dock or a plate's square in Buscar ([cell]); its
 * initial for one with only Android's default icon. */
@Composable
internal fun BoxScope.DockAppArt(app: AppTile, cell: Int = DOCK_CELL) {
    val context = LocalContext.current
    val side = with(LocalDensity.current) { cell.dp.roundToPx() }
    val made by produceState(if (DockIcons.has(app.packageName, side)) Made(DockIcons.known(app.packageName, side)) else null,
        app.packageName, side) {
        if (value == null) value = Made(withContext(Dispatchers.IO) { DockIcons.of(context, app.packageName, side) })
    }
    val icon = made?.icon
    when {
        icon != null -> Image(icon, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        made != null -> DockLetter(app.label)
    }
}

/** An app's icon as made: [icon] null where the app has none of its own. */
private class Made(val icon: ImageBitmap?)

/** The apps' icons as the dock draws them, made once each (none for an app with only Android's default icon). */
private object DockIcons {
    private val made = HashMap<String, ImageBitmap?>()

    @Synchronized
    fun has(name: String, side: Int): Boolean = "$name@$side" in made

    @Synchronized
    fun known(name: String, side: Int): ImageBitmap? = made["$name@$side"]

    fun of(context: Context, name: String, side: Int): ImageBitmap? {
        val icon = runCatching { draw(context, name, side) }.getOrNull()
        synchronized(this) { made["$name@$side"] = icon }
        return icon
    }

    private fun draw(context: Context, name: String, side: Int): ImageBitmap? =
        AppCatalog.dockIcon(context, name, side)?.asImageBitmap()
}
