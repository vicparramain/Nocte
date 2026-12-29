package com.nocte.tv.ui

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.nocte.tv.R
import com.nocte.tv.Tuning
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.live.Channel
import com.nocte.tv.live.LibraryArt
import com.nocte.tv.live.LiveCatalog
import com.nocte.tv.live.Origin
import com.nocte.tv.live.PlutoGuide
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Rakuten
import com.nocte.tv.live.Samsung
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.Baked
import com.nocte.tv.ui.look.BegunBar
import com.nocte.tv.ui.look.Frost
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.HouseMark
import com.nocte.tv.ui.look.Monogram
import com.nocte.tv.ui.look.CARD_RADIUS
import androidx.compose.ui.unit.Dp
import com.nocte.tv.ui.look.night
import com.nocte.tv.ui.look.pillBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import com.nocte.tv.ui.look.Motion

/**
 * The apps on the TV as En directo needs them: every TV app's name by package (an app channel shows only while its
 * broadcaster's app is there, LiveCatalog.appOnTv), and the icons of the apps its channels open, their own mark.
 */
class LiveApps(val labels: Map<String, String>, val icons: Map<String, ImageBitmap>) {
    companion object {
        val NONE = LiveApps(emptyMap(), emptyMap())

        /** The icons' size in pixels: the marks are drawn at 56 board pixels, twice that for a 4K picture. */
        private const val ICON_PX = 112

        /** What was read last: Directo, the guide and the player's list show it at once while they read again. */
        @Volatile
        var last: LiveApps? = null
            private set

        /** Read off the main thread: the package manager's answers and the icons drawn. */
        fun read(context: Context): LiveApps {
            val labels = AppCatalog.installed(context).mapValues { it.value.label }
            val packages = LiveCatalog.APPS.mapNotNull { LiveCatalog.appOnTv(it, labels) }.toSet()
            val icons = packages.mapNotNull { pkg -> AppCatalog.icon(context, pkg, ICON_PX)?.let { pkg to it } }.toMap()
            return LiveApps(labels, icons).also { last = it }
        }
    }
}

/** The time as En directo reads it, in seconds since the epoch: again at every half minute, for "quedan" and the bars. */
@Composable
internal fun rememberLiveNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L - System.currentTimeMillis() % 30_000L + 50L)
            now = System.currentTimeMillis() / 1000
        }
    }
    return now
}

/**
 * A channel's name where the room is short (the guide's column): a library channel's without the brand its mark already
 * shows ("Nocte Documentales" is "Documentales"), any other's as it is.
 */
internal fun shortName(channel: Channel): String =
    if (channel.origin == Origin.LIBRARY) channel.name.substringAfter(' ').ifEmpty { channel.name } else channel.name

/** "21:30": a moment on the TV's clock. */
internal fun clockOf(epoch: Long): String {
    val time = Instant.ofEpochSecond(epoch).atZone(ZoneId.systemDefault())
    return "%d:%02d".format(time.hour, time.minute)
}

/** "21:30 – 22:30": when a programme is on. */
internal fun timesOf(programme: Programme): String = clockOf(programme.start) + " – " + clockOf(programme.stop)

/** What a programme is called where the guide gives its episode's name too: "Planeta Tierra II · Islas". */
internal fun fullTitle(programme: Programme): String =
    programme.subtitle?.let { "${programme.title} · $it" } ?: programme.title

/** Where a channel comes from, said under its name: its group (a broadcaster's), its service, or the app it opens in. */
@Composable
internal fun sourceOf(channel: Channel, apps: LiveApps): String = when (channel.origin) {
    Origin.PLUTO -> PlutoGuide.NAME
    Origin.SAMSUNG -> Samsung.NAME
    Origin.RAKUTEN -> Rakuten.NAME
    Origin.YOUTUBE -> "YouTube"
    Origin.APP -> channel.app?.let { apps.labels[it] } ?: stringResource(channel.group.label)
    Origin.BROADCASTER, Origin.LIBRARY -> stringResource(channel.group.label)
}

/**
 * A programme's picture asked for at the size it is drawn: Pluto's image service makes it so, and Jellyfin's for a
 * library channel's (its fill size in the address); Samsung's come as they are.
 */
internal fun artAt(url: String, width: Int, height: Int): String =
    if (url.contains("fillWidth=")) LibraryArt.sized(url, width, height) else PlutoGuide.sized(url, width, height)

/** The red dot's side, in board pixels. */
internal const val LIVE_DOT = Space.S8

/** The red dot with its glow, [LIVE_DOT] board pixels; the glow spills round it without taking room. */
@Composable
internal fun LiveDot(dot: ImageBitmap = Baked.liveDot(LocalDensity.current.density)) {
    val scale = LocalDensity.current.density
    Spacer(Modifier.size(LIVE_DOT.dp).drawBehind {
        val pad = (Baked.LIVE_DOT_PAD * scale).roundToInt()
        drawImage(dot, dstOffset = IntOffset(-pad, -pad), dstSize = IntSize(dot.width, dot.height))
    })
}


/**
 * En directo's and its guide's head, the scaffold's ([PageHead]) over the canvas at the grid's places: the live dot while
 * it is on and [eyebrow] (the channel and where it comes from) on its first line; [title], what is on; under it its [line]
 * (when, what kind) after how far along it is ([progress]) and before the bell that says the household will be told
 * ([told]); then [more] (what comes after, or its plot) on a line of its own, its place kept where there is none, so the
 * actions under the head stand still as the focus moves ([LIVE_ACTIONS_TOP]).
 */
@Composable
internal fun LiveHead(eyebrow: String, live: Boolean, title: String, line: String?, progress: Float?, told: Boolean, more: String?) {
    val words = Modifier.padding(start = PageGrid.GUTTER.dp).widthIn(max = PageGrid.HEAD_W.dp).height(PageGrid.LINE_H.dp)
    Column {
        PageHead(title, first = {
            if (live) {
                LiveDot()
                Spacer(Modifier.width(LIVE_DOT_GAP.dp))
            }
            PageEyebrow(eyebrow)
        })
        Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
        Row(words, verticalAlignment = Alignment.CenterVertically) {
            if (progress != null) {
                BegunBar(progress)
                Spacer(Modifier.width(LIVE_BAR_GAP.dp))
            }
            if (line != null) {
                BasicText(line, Modifier.weight(1f, fill = false), style = Type.pageLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (told) {
                Spacer(Modifier.width(LIVE_BELL_GAP.dp))
                Icon(Icons.bell, Ink.high, LIVE_BELL.dp)
                Spacer(Modifier.width(PageGrid.LINE_GAP.dp))
                BasicText(stringResource(R.string.live_reminded), style = Type.pageLine, maxLines = 1)
            }
        }
        Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
        Box(words, contentAlignment = Alignment.CenterStart) {
            if (more != null) BasicText(more, style = Type.pageLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Under [LiveHead], its actions (Ver ahora, Guía or Avísame, the heart): the pills' line under a head of two lines. */
internal const val LIVE_ACTIONS_TOP = PageGrid.TOP + PageGrid.EYEBROW_H + PageGrid.FIRST_GAP + PageGrid.TITLE_H +
    2 * (PageGrid.LINE_GAP + PageGrid.LINE_H) + PageGrid.HEAD_GAP
/** And what comes under the actions: the groups' chips, the guide's sheet. */
internal const val LIVE_CONTENT_TOP = LIVE_ACTIONS_TOP + BUTTON_H + PageGrid.CONTENT_GAP

/** The head's line: the live dot and the eyebrow, how far along and the words, the words and the bell. */
internal const val LIVE_DOT_GAP = Space.S12
private const val LIVE_BAR_GAP = Space.S16
private const val LIVE_BELL_GAP = Space.S20
private const val LIVE_BELL = Space.S24

/**
 * A channel's mark (docs/redesign: Guia's and DirectoReproductor's .lg): its own logo once the daily pass has measured it
 * ([ChannelLogo], docs/live-tv.md §7: on the night, on a light tile or whole on its own colour, every one of one weight),
 * an app's channel's with its app's icon small in the corner; else its app's icon, else its monogram, the kit's
 * ([Monogram]: its own letters on the night's ground, the kit's rounded square), as every channel without a logo or whose
 * logo cannot be had; Nocte's own channels (Tu biblioteca) where the mark is too small for letters, the library's own
 * mark, the kit's ([HouseMark]: a house on smoked glass). [letters] is no longer read: the monogram sizes its letters by the
 * mark (a third of it); kept for its callers.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun ChannelMark(channel: Channel, apps: LiveApps, side: Int, radius: Int, letters: Int = 0, modifier: Modifier = Modifier) {
    val shape = remember(radius) { RoundedCornerShape(radius.dp) }
    // An app's channel takes its app's icon; La Séptima, played in Nocte, its monogram (YouTube's app only its fallback)
    val icon = channel.app?.takeIf { channel.origin == Origin.APP }?.let { apps.icons[it] }
    // Its logo once measured: never one fetched as a screen opens (ChannelLogo reads Coil's disk cache alone)
    val logo = channel.logo?.takeIf { channel.origin != Origin.LIBRARY && Tuning.on("pictures") }
    val plate = channel.plate
    Box(modifier.size(side.dp).clip(shape), contentAlignment = Alignment.Center) {
        // The mark without its logo: its app's icon, the library's house, its monogram
        val bare: @Composable () -> Unit = {
            when {
                icon != null -> Image(icon, contentDescription = channel.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                // Its house as the player's top line draws it (20 across on 30)
                channel.origin == Origin.LIBRARY && side < LIBRARY_MARK_UNDER -> HouseMark(side = side, letter = side * 2 / 3)
                else -> Monogram(channel.name, Modifier.fillMaxSize(), round = false, corner = radius.dp, letters = lettersOf(channel))
            }
        }
        if (logo != null && plate != null) {
            ChannelLogo(logo, plate, side, Modifier.fillMaxSize(), channel.name, badge = icon, missing = bare)
        } else bare()
    }
}

/**
 * What a channel's monogram shows: its own few letters as they are (its short, LiveCatalog's: «24h», «La 2», where the
 * initials took «2» and «L2»); a library channel (Tu biblioteca's) its name's initials, as ever.
 */
private fun lettersOf(channel: Channel): String? = channel.short.takeIf { channel.origin != Origin.LIBRARY }

/** A library channel's mark smaller than this shows the library's house ([HouseMark]); this or larger, its monogram. */
private const val LIBRARY_MARK_UNDER = 44

/**
 * What a channel's card shows (docs/redesign: Directo's .card.land): what is on, where the guide has its picture
 * (Pluto's, Samsung's, Rakuten's), with the channel's mark in its corner where [apps] is given; else, on the night's
 * ground, the channel's own mark (its app's icon, its logo) where it has one, else its monogram, the kit's ([Monogram]),
 * as every channel without one. [corner], the card's.
 */
@Composable
internal fun ChannelArt(channel: Channel, programme: Programme?, width: Int, height: Int, modifier: Modifier,
                        corner: Dp = CARD_RADIUS.dp, apps: LiveApps? = null) {
    val art = programme?.art?.takeIf { Tuning.on("pictures") }
    Box(modifier) {
        when {
            art != null -> {
                Picture(artAt(art, width, height), width, height, Modifier.fillMaxSize())
                if (apps != null) {
                    ChannelMark(channel, apps, side = CORNER_MARK, radius = CORNER_MARK_RADIUS,
                        modifier = Modifier.align(Alignment.TopStart).padding(CORNER_MARK_INSET.dp))
                }
            }
            apps != null && ownMark(channel, apps) -> Box(Modifier.fillMaxSize().night(round = false, corner = corner),
                contentAlignment = Alignment.Center) {
                ChannelMark(channel, apps, side = MIDDLE_MARK, radius = MIDDLE_MARK_RADIUS)
            }
            else -> Monogram(channel.name, Modifier.fillMaxSize(), round = false, corner = corner, letters = lettersOf(channel))
        }
    }
}

/** Whether [channel] has a mark of its own to show ([ChannelMark]): its app's icon, or its measured logo; a library channel none. */
private fun ownMark(channel: Channel, apps: LiveApps): Boolean =
    (channel.origin == Origin.APP && channel.app?.let { apps.icons[it] } != null) ||
        (channel.origin != Origin.LIBRARY && channel.logo != null && channel.plate != null && Tuning.on("pictures"))

/** A channel's mark on its card: in the corner of what is on (and how far in), or in the middle of the night. */
private const val CORNER_MARK = Space.S40
private const val CORNER_MARK_RADIUS = 10
private const val CORNER_MARK_INSET = Space.S12
private const val MIDDLE_MARK = 60
private const val MIDDLE_MARK_RADIUS = 14

/**
 * The canvas of En directo, its guide and Inicio's Ahora en directo: what is on, faded in over the last one once it has
 * loaded, else the channel's tone, 1920 x [height]. Each layer's alpha goes to its own draw (ModulateAlpha), as Inicio's
 * HeroBackdrop; and as it, the page's glass takes its frost from the same picture ([LocalFrost]), the tone's own where
 * there is none. [start], the picture on the screen as the page opened: the first one fades in over it, never over the
 * bare ground (look.md: HeroBackdrop's start).
 */
@Composable
internal fun LiveBackdrop(art: String?, tone: Int, height: Int, start: ImageBitmap? = null) {
    val context = LocalPlatformContext.current
    val scale = LocalDensity.current.density
    val frost = LocalFrost.current
    var under by remember { mutableStateOf<ImageBitmap?>(null) }
    var over by remember { mutableStateOf(start) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(art, tone) {
        val url = art?.takeIf { Tuning.on("pictures") }?.let { artAt(it, 1920, 1080) }
        val loaded = url?.let {
            val request = ImageRequest.Builder(context).data(it).size(1920, 1080).build()
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()?.let { bitmap ->
                bitmap.prepareToDraw()
                bitmap.asImageBitmap()
            }
        }
        val next = loaded ?: withContext(Dispatchers.Default) { Baked.liveTone(tone, 1920, height, scale) }
        if (next === over) return@LaunchedEffect
        // The glass's frost follows the canvas: a small copy of the same picture from Coil's cache, else the tone's, made
        // before the fade, which the glass then rides frame for frame (made apart, it came a moment after the picture)
        val frosted = when {
            frost == null -> null
            loaded != null && url != null -> Frost.of(context, url)
            else -> Frost.of(next)
        }
        if (fade.value < 1f) fade.snapTo(1f)
        frost?.settle()
        fade.snapTo(0f)
        frost?.follow(frosted, loaded) { fade.value }
        under = over
        over = next
        fade.animateTo(1f, tween(Motion.ART_MS))
        under = null
        frost?.settle()
    }
    DisposableEffect(frost) { onDispose { frost?.settle() } }
    Box(Modifier.fillMaxSize()) {
        under?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        over?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha = fade.value
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                })
        }
    }
}

/**
 * A thin bar of how much of what is on has gone by (docs/redesign: Directo's hero line, 300 x 6 on the line's colour):
 * a pill, as every bar that runs ([pillBar]).
 */
@Composable
internal fun LiveProgress(progress: Float, width: Int, height: Int, track: Color, fill: Color, modifier: Modifier = Modifier) {
    Spacer(modifier.size(width.dp, height.dp).drawBehind { pillBar(progress, track, fill) })
}

/**
 * OK on a channel of a broadcaster's app (the user's rule: what Nocte cannot play openly opens in its official app): the
 * app on the channel where its link is known (LiveCatalog's link), else at its TV entry. False when it did not open.
 */
internal fun openApp(context: Context, channel: Channel): Boolean {
    val app = channel.app ?: return channel.storeLink?.let { openStore(context, it) } ?: false
    return AppCatalog.open(context, app, channel.link)
}

/** The Play Store on an app's page, for a channel whose app is not on the TV. */
private fun openStore(context: Context, link: String): Boolean = runCatching {
    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}.getOrDefault(false)

/** An app channel's line: where it opens, or what to install while its app is not on the TV. */
@Composable
internal fun inAppLine(channel: Channel, apps: LiveApps): String = channel.storeName?.takeIf { channel.app == null }
    ?.let { stringResource(R.string.live_install_app, it) } ?: stringResource(R.string.live_in_app, sourceOf(channel, apps))
