package com.nocte.tv.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nocte.tv.R
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.apps.AppTile
import com.nocte.tv.ui.look.CARD_RADIUS
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Edge
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.ROW_HEADING_H
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.edgeLine
import com.nocte.tv.ui.look.focusEdge
import com.nocte.tv.ui.look.focusGlow
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.pressed
import com.nocte.tv.ui.look.restDepth
import com.nocte.tv.ui.look.tileFinish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The apps' banners on Inicio (the sketches' .app): 16:9 rectangles, their corners Nocte's, [AppsRow.GAP] apart. */
internal object AppsRow {
    /** The premium sketch's tiles: 300 by 168, the kit's cards' gap apart ([Gaps.CARDS]: no focused banner reaches the next). */
    const val W = 300
    const val H = 168
    const val GAP = Gaps.CARDS
    /** The row from its heading's top to its banners' foot. */
    const val HEIGHT = ROW_HEADING_H + 12 + H
}

/**
 * «Tus apps», Inicio's row under the hero (Nocte, in place of Vesper Home's dock): the household's [apps] as their TV
 * banners, rectangles in their own order, and Todas at the end ([onApps]: Todas las apps, where they are ordered, pinned
 * and hidden). Each lifts and glows with the focus. Under it, the name of the first row below ([below]: Down opens the
 * rows, [onDown]); while an app is carried along ([moving], Mover from its menu) the heading says so ([movingLine]) and
 * the app carries the light line along its foot. Up goes to the hero ([onUp]); the row's ends keep the focus with a nudge.
 * OK on an app opens it; OK held opens its menu ([onLongClick]: Mover, Quitar, Ordenar). [first] the first app; [focus]
 * keeps where the row was left; [home] brings it back to its start; [shown] false while the rows are open, when nothing
 * in it takes the focus (read where the focus asks).
 */
@Composable
internal fun Dock(apps: List<AppTile>, below: List<String>, first: FocusRequester, focus: RowFocus, moving: String?,
                  movingLine: String?, home: Int, shown: () -> Boolean, onFocused: () -> Unit, onApps: () -> Unit,
                  onLongClick: (Int, AppTile) -> Unit, onUp: () -> Boolean, onDown: () -> Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val rowState = rememberLazyListState()
    HomeReset(home, rowState)
    val count = apps.size + 1
    val keys = Modifier.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionUp -> onUp()
            Key.DirectionDown -> onDown()
            else -> false
        }
    }
    Column(modifier.fillMaxWidth()) {
        RowHeading(movingLine ?: stringResource(R.string.row_your_apps), Modifier.padding(start = Cinema.EDGE.dp))
        Spacer(Modifier.height(Space.S12.dp))
        // Scrolling on for Compose's beyond-bounds layout: an app past the screen's edge can take the focus; the row still
        // scrolls only to bring the focused banner into view
        LightRow(state = rowState, userScrollEnabled = true,
            modifier = Modifier.fillMaxWidth().height((AppsRow.H + 2 * BANNER_ROOM).dp).then(focus.row(list = rowState)).then(keys),
            contentPadding = PaddingValues(horizontal = Cinema.EDGE.dp, vertical = BANNER_ROOM.dp),
            horizontalArrangement = Arrangement.spacedBy(AppsRow.GAP.dp), verticalAlignment = Alignment.CenterVertically) {
            itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                val lifted = moving == app.packageName
                val into = remember { BringIntoViewRequester() }
                // Carried past the screen's edge, the app scrolls into view
                if (lifted) LaunchedEffect(index) { runCatching { into.bringIntoView() } }
                AppBanner(app.label, lifted, onClick = { AppCatalog.launch(context, app.packageName) },
                    modifier = focus.card(index, count)
                        .focusProperties { canFocus = shown() }
                        .bringIntoViewRequester(into)
                        .nudge(first = index == 0, last = false)
                        .then(if (index == 0) Modifier.focusRequester(first) else Modifier),
                    onLongClick = { onLongClick(index, app) },
                    onFocused = { if (it) onFocused() }) {
                    BannerArt(app)
                }
            }
            item(key = "apps") {
                AppBanner(stringResource(R.string.all_apps_title), false, onClick = onApps,
                    modifier = focus.card(count - 1, count)
                        .focusProperties { canFocus = shown() }
                        .nudge(first = apps.isEmpty(), last = true)
                        .then(if (apps.isEmpty()) Modifier.focusRequester(first) else Modifier),
                    glassy = true, onFocused = { if (it) onFocused() }) {
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.grid, Look.Dark.text, 32.dp)
                        Spacer(Modifier.width(Space.S12.dp))
                        BasicText(stringResource(R.string.apps_all_tile), style = ALL_WORD, maxLines = 1)
                    }
                }
            }
        }
        // The first row under it, its name peeking at the screen's foot: Down opens the rows
        below.firstOrNull()?.let { name ->
            RowHeading(name, Modifier.padding(start = Cinema.EDGE.dp, top = BELOW_GAP.dp))
        }
    }
}

/** Room round the banners for their lift, zoom and glow, inside the row's clip. */
private const val BANNER_ROOM = 18
/** The line under an app being moved (Mover): white, never the light, which is the focus's alone. */
private val MOVING_LINE = Ink.mid
/** From the banners' foot to the name of the row under them. */
private const val BELOW_GAP = 30
private val ALL_WORD = Type.allApps

/**
 * An app's banner: [art] in a rounded rectangle on the theme's surface ([glassy]: Todas, on glass); focused, it lifts, 6 %
 * larger, the light glowing beneath it; [lifted] while Mover carries it, the light line along its foot.
 */
@Composable
private fun AppBanner(label: String, lifted: Boolean, onClick: () -> Unit, modifier: Modifier, onLongClick: (() -> Unit)? = null,
                      glassy: Boolean = false, onFocused: (Boolean) -> Unit, art: @Composable BoxScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    val look = LocalLook.current
    Box(modifier
        .semantics { contentDescription = label }
        .pressed(onClick, onLongClick) { focused = it; onFocused(it) }
        .zIndex(if (focused) 1f else 0f)
        .size(AppsRow.W.dp, AppsRow.H.dp)
        .graphicsLayer { focusRise(p.value, Grow.CARD) }
        .drawBehind {
            if (!glassy) restDepth(CARD_RADIUS.dp.toPx())
            focusGlow(look.accent, p.value, radius = CARD_RADIUS.dp.toPx())
        }
        .then(if (glassy) Modifier.glass(CARD_RADIUS.dp) else Modifier.clip(RoundedCornerShape(CARD_RADIUS.dp)).background(look.surface))
        .drawWithContent {
            drawContent()
            val r = CARD_RADIUS.dp.toPx()
            if (!glassy) tileFinish(r)
            if (lifted) edgeLine(r, Edge.BOTTOM, MOVING_LINE)
            focusEdge(p.value, r, light = look.accent)
        }, content = art)
}

/**
 * An app's picture on its banner: its TV banner whole (16:9, as the row's), else its icon in the middle of its own colour
 * with its name beside it, else its name. A picture still being made leaves the surface alone, then fades in.
 */
@Composable
private fun BoxScope.BannerArt(app: AppTile) {
    val banner = app.banner
    if (banner != null) {
        val surface = LocalLook.current.surface
        val edge = remember(banner, surface) { edgeOf(banner, surface) }
        Image(banner, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().background(edge))
        return
    }
    val context = LocalContext.current
    val side = with(LocalDensity.current) { ICON_SIDE.dp.roundToPx() }
    val made by produceState(if (DockIcons.has(app.packageName)) Made(DockIcons.known(app.packageName)) else null,
        app.packageName, side) {
        if (value == null) value = Made(withContext(Dispatchers.IO) { DockIcons.of(context, app.packageName, side) })
    }
    val shown = remember(app.packageName) { Animatable(if (made != null) 1f else 0f) }
    LaunchedEffect(made != null) { if (made != null && shown.value < 1f) shown.animateTo(1f, Motion.fade()) }
    val icon = made?.icon
    Row(Modifier.align(Alignment.Center).padding(horizontal = Space.S16.dp).graphicsLayer { alpha = if (made == null) 1f else shown.value },
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Image(icon, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(ICON_SIDE.dp).clip(RoundedCornerShape(GLASS_RADIUS.dp)))
            Spacer(Modifier.width(Space.S16.dp))
        }
        BasicText(app.label, style = Type.appName, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** An app's icon on its tile where it has no banner, its name beside it. */
private const val ICON_SIDE = 64

/** An app's icon as made: [icon] null where the app has none of its own. */
private class Made(val icon: ImageBitmap?)

/**
 * A banner's own colour at its left edge, for the room above and below it in a square tile; [fallback] (the tile's
 * surface) where its pixels cannot be read.
 */
private fun edgeOf(banner: ImageBitmap, fallback: Color): Color = runCatching {
    val bitmap = banner.asAndroidBitmap()
    if (bitmap.config == Bitmap.Config.HARDWARE) return@runCatching fallback
    Color(bitmap.getPixel(0, bitmap.height / 2)).copy(alpha = 1f)
}.getOrDefault(fallback)

/** The apps' icons as the dock draws them, made once each (none for an app with only Android's default icon). */
private object DockIcons {
    private val made = HashMap<String, ImageBitmap?>()

    @Synchronized
    fun has(name: String): Boolean = name in made

    @Synchronized
    fun known(name: String): ImageBitmap? = made[name]

    fun of(context: Context, name: String, side: Int): ImageBitmap? {
        val icon = runCatching { draw(context, name, side) }.getOrNull()
        synchronized(this) { made[name] = icon }
        return icon
    }

    private fun draw(context: Context, name: String, side: Int): ImageBitmap? =
        AppCatalog.squareIcon(context, name, side)?.asImageBitmap()
}
