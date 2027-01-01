package com.nocte.tv.ui

import android.content.Context
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.nocte.tv.live.ChannelSet
import com.nocte.tv.live.Iptv
import com.nocte.tv.live.IptvLists
import com.nocte.tv.live.LibraryArt
import com.nocte.tv.live.LiveCatalog
import com.nocte.tv.live.Origin
import com.nocte.tv.live.PlutoGuide
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Rakuten
import com.nocte.tv.live.Samsung
import com.nocte.tv.live.Schedule
import com.nocte.tv.ui.look.ArtPiece
import com.nocte.tv.ui.look.plateGround
import com.nocte.tv.ui.look.Baked
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.CARD_RADIUS
import com.nocte.tv.ui.look.CardNumber
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Frost
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LineWays
import com.nocte.tv.ui.look.LiveTag
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.StillCard
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.corners
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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

/**
 * The time as En directo reads it, in seconds since the epoch: again at every half minute, for "quedan" and the bars. Read
 * where it is needed, never as a page composes, so the half minute composes only the words that say it.
 */
@Composable
internal fun rememberLiveClock(): () -> Long {
    val now = remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L - System.currentTimeMillis() % 30_000L + 50L)
            now.longValue = System.currentTimeMillis() / 1000
        }
    }
    return remember { { now.longValue } }
}

/** [rememberLiveClock] read here: what calls it composes again at every half minute. */
@Composable
internal fun rememberLiveNow(): Long = rememberLiveClock()()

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

/**
 * Where a channel comes from, said under its name: its group (a broadcaster's), its service, the app it opens in, or the
 * household's list it is in.
 */
@Composable
internal fun sourceOf(channel: Channel, apps: LiveApps): String = when (channel.origin) {
    Origin.PLUTO -> PlutoGuide.NAME
    Origin.SAMSUNG -> Samsung.NAME
    Origin.RAKUTEN -> Rakuten.NAME
    Origin.YOUTUBE -> "YouTube"
    Origin.APP -> channel.app?.let { apps.labels[it] } ?: stringResource(channel.group.label)
    Origin.BROADCASTER, Origin.LIBRARY -> stringResource(channel.group.label)
    // A channel of the household's lists: its list's name, as they called it
    Origin.IPTV -> Iptv.listOf(channel.key)?.let { IptvLists.find(it)?.name } ?: stringResource(R.string.live_group_lists)
}

/**
 * A programme's picture asked for at the size it is drawn: Pluto's image service makes it so, and Jellyfin's for a
 * library channel's (its fill size in the address); Samsung's come as they are.
 */
internal fun artAt(url: String, width: Int, height: Int): String =
    if (url.contains("fillWidth=")) LibraryArt.sized(url, width, height) else PlutoGuide.sized(url, width, height)


/**
 * The head of a page that tells a channel over its list (the guide), the scaffold's ([PageHead]) at the grid's places:
 * [eyebrow], the channel by its number and where it comes from, in a title's own (the accent's); [title], what is on; under
 * it the tag of what is on the air while it is ([live], the kit's [LiveTag]) and its [line] (how long is left, when, what
 * kind), the bell after it where the household will be told ([told]); then its [plot], its place kept where there is none,
 * so the actions under the head stand still as the focus moves. A denser guide leaves out the eyebrow (null: its line then
 * begins with the channel) and the plot's line ([plotLine]). It starts [LIVE_UP] over the grid's top, so the tag, taller
 * than its line, stands clear of the title's own feet.
 */
@Composable
internal fun LiveHead(eyebrow: String?, live: Boolean, title: String, line: String?, told: Boolean, plot: String?,
                      plotLine: Boolean = true) {
    val words = Modifier.padding(start = PageGrid.GUTTER.dp).widthIn(max = PageGrid.HEAD_W.dp).height(PageGrid.LINE_H.dp)
    Column {
        PageHead(title, Modifier.offset(y = -LIVE_UP.dp), first = eyebrow?.let { { PageEyebrow(it) } })
        Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
        Row(words, Arrangement.spacedBy(Space.S16.dp), Alignment.CenterVertically) {
            // A tag is a little taller than a line of words: it keeps its height over the line's
            if (live) LiveTag(stringResource(R.string.live_no_guide), Modifier.wrapContentHeight(unbounded = true))
            if (line != null) {
                BasicText(line, Modifier.weight(1f, fill = false), style = Type.pageLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (told) Row(Modifier, Arrangement.spacedBy(Space.S8.dp), Alignment.CenterVertically) {
                Icon(Icons.bell, { Brisa.accent }, Space.S24.dp)
                BasicText(stringResource(R.string.live_reminded), style = Type.pageLine, maxLines = 1)
            }
        }
        if (plotLine) {
            Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
            Box(words, contentAlignment = Alignment.CenterStart) {
                if (plot != null) BasicText(plot, style = Type.pageLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * What a set of channels is called: Favoritos, a group of the household's own by its name, or the catalog's; Todos for
 * none (Directo's rows, the guide's groups, the list over the channel).
 */
@Composable
internal fun setLabel(set: ChannelSet?): String = when {
    set == null -> stringResource(R.string.live_all)
    set.own != null -> set.own.name
    else -> set.group?.let { stringResource(it.label) } ?: stringResource(R.string.live_all)
}

/** How far over the grid's top [LiveHead]'s first lines stand. */
private const val LIVE_UP = Space.S12

/**
 * A channel small, beside words or in a picture's corner: the kit's plate ([ChannelOnPlate]) [side] high and 16:9, as
 * everywhere, its logo as large as the plate lets it or its name, never letters another channel could share. [radius], its
 * corners. [apps] and [letters] are no longer read (an app's channel says its app in words): kept for its callers.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun ChannelMark(channel: Channel, apps: LiveApps, side: Int, radius: Int, letters: Int = 0, modifier: Modifier = Modifier) =
    ChannelOnPlate(channel, side * 16 / 9, side, modifier, radius)

/**
 * A channel's card (Brisa's board 19), the kit's landscape one ([StillCard]): the picture of what is on, its channel's mark
 * at its top right, or the channel's own plate where it has none ([ChannelFace]); its number at the top left, how far along
 * at the foot; under it what is on and «7 · Norte · hasta las 22:30» ([liveWays]). A channel with no guide says its name,
 * and where it comes from or opens.
 */
@Composable
internal fun LiveCard(channel: Channel, number: Int?, programmes: List<Programme>, apps: LiveApps, now: () -> Long, onClick: () -> Unit,
                      modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    val moment = now()
    val on = Schedule.now(programmes, moment)
    val line = if (on != null) null else {
        val source = if (channel.origin == Origin.APP) inAppLine(channel, apps) else sourceOf(channel, apps)
        listOfNotNull(number?.toString(), source).joinToString(SEPARATOR)
    }
    StillCard(on?.let { fullTitle(it) } ?: channel.name, line, onClick = onClick, modifier = modifier,
        progress = on?.let { Schedule.progress(it, moment) } ?: 0f, ways = on?.let { liveWays(number, channel.name, it.stop) },
        onFocused = onFocused) {
        val art = on?.art?.takeIf { Tuning.on("pictures") }
        if (art != null) {
            Picture(artAt(art, Cinema.TILE_W, Cinema.TILE_H), Cinema.TILE_W, Cinema.TILE_H, Modifier.matchParentSize())
            ChannelMark(channel, apps, CORNER_MARK, CORNER_MARK_RADIUS,
                modifier = Modifier.align(Alignment.TopEnd).padding(CORNER_MARK_INSET.dp))
            if (number != null) CardNumber(number)
        } else ChannelFace(channel, apps, Cinema.TILE_W, Cinema.TILE_H, 0.dp, Modifier.matchParentSize(), number = number)
    }
}

/**
 * What a channel's card says under what is on: «12 · Océano · hasta las 22:30» (board 19). Where it does not fit, whole
 * parts go, never the hour: the number first (it is on the picture), then «hasta las»; last of all the channel's name ends
 * in an ellipsis.
 */
@Composable
internal fun liveWays(number: Int?, channel: String, stop: Long): LineWays {
    val hour = Instant.ofEpochSecond(stop).atZone(ZoneId.systemDefault()).hour
    val clock = clockOf(stop)
    val until = stringResource(if (hour == 1) R.string.live_until_one else R.string.live_until, clock)
    return remember(number, channel, until) {
        LineWays(listOfNotNull(number?.let { listOf(it.toString(), channel, until) }, listOf(channel, until), listOf(channel, clock)))
    }
}

/**
 * What a channel's card shows (docs/redesign: Directo's .card.land; the household, 29 December 2026: «los logos ya se ven
 * pero en la pantalla de en directo principal se ven muy pequeños»): what is on, where the guide has its picture (Pluto's,
 * Samsung's, Rakuten's), filling the card, with the channel's mark in its corner where [apps] is given; else the channel
 * itself ([ChannelFace]): its logo the card's subject, its monogram where it has none. [corner], the card's.
 */
@Composable
internal fun ChannelArt(channel: Channel, programme: Programme?, width: Int, height: Int, modifier: Modifier,
                        corner: Dp = CARD_RADIUS.dp, apps: LiveApps? = null) {
    val art = programme?.art?.takeIf { Tuning.on("pictures") }
    Box(modifier) {
        if (art != null) {
            Picture(artAt(art, width, height), width, height, Modifier.fillMaxSize())
            if (apps != null) {
                ChannelMark(channel, apps, side = CORNER_MARK, radius = CORNER_MARK_RADIUS,
                    modifier = Modifier.align(Alignment.TopEnd).padding(CORNER_MARK_INSET.dp))
            }
        } else ChannelFace(channel, apps, width, height, corner, Modifier.fillMaxSize())
    }
}

/**
 * A channel's card where no picture of what is on is drawn (Inicio's Ahora en directo, a reminder's card): the channel on the
 * kit's plate over the whole card ([ChannelOnPlate]), its logo the card's subject, or its name; an app's channel's icon in
 * the top right corner, in proportion ([FaceFit.badge]), so the card tells it opens in its app. [room], the height its logo
 * stands in from the card's top (a card with its name on its foot); [number], the channel's, at the plate's top left.
 */
@Composable
internal fun ChannelFace(channel: Channel, apps: LiveApps?, width: Int, height: Int, corner: Dp, modifier: Modifier = Modifier,
                         room: Int = height, number: Int? = null) {
    // An app's channel takes its app's icon in the corner; La Séptima, played in Nocte, none
    val icon = channel.app?.takeIf { channel.origin == Origin.APP }?.let { apps?.icons?.get(it) }
    Box(modifier) {
        ChannelOnPlate(channel, width, height, radius = corner.value.roundToInt(), room = room, badge = icon != null, number = number)
        if (icon != null) {
            val place = remember(width, height) { FaceFit.badge(width.toFloat(), height.toFloat()) }
            Image(icon, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.offset(place.x.dp, place.y.dp).size(place.width.dp).corners((place.width * LogoFit.ROUND).dp))
        }
    }
}

/** A channel's mark in the corner of what is on: a quarter of the card's height, so its logo reads from the sofa. */
private const val CORNER_MARK = Space.S48
private const val CORNER_MARK_RADIUS = 10
private const val CORNER_MARK_INSET = Space.S12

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
 * What a channel's window holds (Brisa's framed window: Inicio's spotlight on a channel, Inicio without Jellyfin's «Ahora en
 * directo», Directo's head): what is on, where the guide has its picture ([LiveBackdrop]); else the channel itself, its logo
 * or its name large on its tone, with no plate nor frame ([ChannelOnPlate]'s bare), never an empty tone. A channel or a picture told anew crossfades
 * in.
 */
@Composable
internal fun LiveWindow(channel: Channel, programme: Programme?, apps: LiveApps?) {
    val art = programme?.art?.takeIf { Tuning.on("pictures") }
    // The ground and the accent take their light from what the window holds: the plate's own tone while it holds one
    val frost = LocalFrost.current
    val day = LocalLook.current.light
    if (art == null) LaunchedEffect(channel.key, day) { frost?.show(headTone(channel, day).light, null) }
    Crossfade(WindowShows(channel, art), animationSpec = Motion.fade(), label = "window") { shows ->
        if (shows.art != null) LiveBackdrop(shows.art, shows.channel.tone, WINDOW_TONE_H)
        else Box(Modifier.fillMaxSize().plateGround(headTone(shows.channel, day)))
    }
    // The channel's own sign, large and with nothing round it, on the tone that dissolves into the ground as any art does
    if (art == null) ArtPiece(channel.key, 16f / 9f, card = false) {
        ChannelOnPlate(channel, PLATE_W, PLATE_W * 9 / 16, bare = true)
    }
}

/** The room a channel's sign has in a head ([ArtPiece]'s, 16:9). */
private const val PLATE_W = 626

/** What [LiveWindow] shows: [channel]'s plate, or [art], the picture of what is on. */
private data class WindowShows(val channel: Channel, val art: String?)

/** The tone a window's picture stands on while it loads: the canvas's, baked once at the screen's height. */
private const val WINDOW_TONE_H = 1080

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
