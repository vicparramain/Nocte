package com.nocte.tv.ui

import com.nocte.tv.music.Separators
import com.nocte.tv.ui.look.IconAction
import com.nocte.tv.ui.look.Monogram
import com.nocte.tv.live.LiveCatalog
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.decode.DataSource
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfade
import coil3.size.Scale
import coil3.toBitmap
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.music.AccountName
import com.nocte.tv.music.AccountWords
import com.nocte.tv.music.Artist
import com.nocte.tv.music.Collection
import com.nocte.tv.music.CollectionKind
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.MusicParse
import com.nocte.tv.music.MusicSaved
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.PodcastEpisode
import com.nocte.tv.music.PodcastStore
import com.nocte.tv.music.Shelf
import com.nocte.tv.music.Song
import com.nocte.tv.music.Station
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.CARD_RADIUS
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Frost
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.GlassPill
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.MadeCoverArt
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PlayingBars
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.Shelf as PageShelf
import com.nocte.tv.ui.look.ShelfCard
import com.nocte.tv.ui.look.SoftLight
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.bumps
import com.nocte.tv.ui.look.chosenFrame
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.cinemaSurface
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberRowPivot
import com.nocte.tv.ui.look.shelfHeight
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

// Música's places, in board pixels: the scaffold's (PageGrid), its rows the kit's shelves (Shelf, ShelfCard)
/** A square cover on a row (the card set's, CardShape.MUSIC), and the gap between them. */
internal const val MUSIC_CARD = 240
internal const val MUSIC_GAP = Gaps.CARDS
/** From a heading of Inicio's height (38) to its covers: Mi lista's music rows'. */
internal const val MUSIC_TITLE_TO_CARDS = 62
/** A row from its heading to the next one's: a shelf of covers with their words ([shelfHeight]) and the shelves' gap. */
internal val MUSIC_ROW_H = shelfHeight(CardShape.MUSIC) + PageGrid.SHELF_GAP

/** How much of a cover's light the canvas shows over the page's ground ([Ambient]). */
private const val AMBIENT_ALPHA = .6f

/**
 * A list's line (a song's, a station's, an episode's): its height, its padding, its small cover and its column (a song's
 * number's narrower), and the gap between its parts.
 */
internal const val LIST_LINE_H = 80
internal const val LIST_LINE_PAD = Space.S20
internal const val LIST_COVER = 56
internal const val LIST_COVER_ROOM = LIST_COVER + Space.S16
internal const val LIST_NUMBER_ROOM = Space.S48
internal const val LIST_LINE_GAP = Gaps.PIECES
/** A line's cover is asked at this size, and what plays marked by bars this tall. */
internal const val LIST_COVER_ASK = 120
internal const val LIST_BARS = Space.S24
/**
 * A list's line's words (a song's, a station's, an episode's), the kit's roles: its name a card's, its line a note, and
 * its figures (a track's number, a length) a note's in figures of one width.
 */
internal val LINE_NAME = Type.cardName
internal val LINE_WORDS = Type.note
internal val LINE_FIGURES = Type.note.copy(fontFeatureSettings = "tnum")
/** A page's large picture's corners (an album's cover, what plays): a large piece's, as a panel's. */
internal const val MUSIC_COVER_RADIUS = PANEL_RADIUS

/**
 * A list's line's face (a song's, a station's, an episode's), the kit's row: focused ([p]), it grows a row's few pixels
 * in the lit frame, softer as a list's rows stand close; the one that plays ([current]) in the kit's chosen frame at rest,
 * as a list's chosen row. Read as it draws.
 */
internal fun Modifier.musicLine(p: State<Float>, current: Boolean): Modifier = this
    .graphicsLayer { focusRise(p.value, Grow.ROW) }
    .drawBehind {
        val r = GLASS_RADIUS.dp.toPx()
        val q = p.value
        if (current) chosenFrame(r, 1f - q)
        cinemaSurface(r, q)
    }

/**
 * Música's own icons, the kit's set (Icons.kt): Phosphor's fill weight, each the glyph closest in meaning (MIT licence:
 * assets/licenses/Phosphor-MIT.txt), on its 256 grid; drawn white and tinted where they show. Only what plays, three
 * bars, is drawn here (ui/look/PlayingBars.kt's still mark).
 */
internal object MusicIcons {
    /** A note, Música's mark on the rail and a cover's sign where it has none (Phosphor's music-notes). */
    val note = fill("M212.92,17.71a7.89,7.89,0,0,0-6.86-1.46l-128,32A8,8,0,0,0,72,56V166.1A36,36,0,1,0,88,196V102.25l112-28V134.1A36,36,0,1,0,216,164V24A8,8,0,0,0,212.92,17.71Z")
    val shuffle = fill("M237.66,178.34a8,8,0,0,1,0,11.32l-24,24A8,8,0,0,1,200,208V192a72.15,72.15,0,0,1-57.65-30.14l-41.72-58.4A56.1,56.1,0,0,0,55.06,80H32a8,8,0,0,1,0-16H55.06a72.12,72.12,0,0,1,58.59,30.15l41.72,58.4A56.08,56.08,0,0,0,200,176V160a8,8,0,0,1,13.66-5.66ZM143,107a8,8,0,0,0,11.16-1.86l1.2-1.67A56.08,56.08,0,0,1,200,80V96a8,8,0,0,0,13.66,5.66l24-24a8,8,0,0,0,0-11.32l-24-24A8,8,0,0,0,200,48V64a72.15,72.15,0,0,0-57.65,30.14l-1.2,1.67A8,8,0,0,0,143,107Zm-30,42a8,8,0,0,0-11.16,1.86l-1.2,1.67A56.1,56.1,0,0,1,55.06,176H32a8,8,0,0,0,0,16H55.06a72.12,72.12,0,0,0,58.59-30.15l1.2-1.67A8,8,0,0,0,113,149Z")
    /** Anterior (Phosphor's skip-back); Siguiente is the kit's [Icons.skip]. */
    val previous = fill("M208,47.88V208.12a16,16,0,0,1-24.43,13.43L64,146.77V216a8,8,0,0,1-16,0V40a8,8,0,0,1,16,0v69.23L183.57,34.45A15.95,15.95,0,0,1,208,47.88Z")
    /** Detener: a square, as every player's stop. */
    val stop = fill("M216,56V200a16,16,0,0,1-16,16H56a16,16,0,0,1-16-16V56A16,16,0,0,1,56,40H200A16,16,0,0,1,216,56Z")
    val radio = fill("M216,64H86.51L194.3,31.67a8,8,0,0,0-4.6-15.33l-160,48h0A8,8,0,0,0,24,72V192a16,16,0,0,0,16,16H216a16,16,0,0,0,16-16V80A16,16,0,0,0,216,64ZM104,176H64a8,8,0,0,1,0-16h40a8,8,0,0,1,0,16Zm0-32H64a8,8,0,0,1,0-16h40a8,8,0,0,1,0,16Zm0-32H64a8,8,0,0,1,0-16h40a8,8,0,0,1,0,16Zm64,56a32,32,0,1,1,32-32A32,32,0,0,1,168,168Z")
    /** Sonando ahora's Letra (Phosphor's quotes). */
    val lyrics = fill("M116,72v88a48.05,48.05,0,0,1-48,48,8,8,0,0,1,0-16,32,32,0,0,0,32-32v-8H40a16,16,0,0,1-16-16V72A16,16,0,0,1,40,56h60A16,16,0,0,1,116,72ZM216,56H156a16,16,0,0,0-16,16v64a16,16,0,0,0,16,16h60v8a32,32,0,0,1-32,32,8,8,0,0,0,0,16,48.05,48.05,0,0,0,48-48V72A16,16,0,0,0,216,56Z")
    /** A pódcast's 15 s back and 30 s on (Phosphor's clock-counter-clockwise and clock-clockwise). */
    val skipBack = fill("M224,128A96,96,0,0,1,62.11,197.82a8,8,0,1,1,11-11.64A80,80,0,1,0,71.43,71.43C67.9,75,64.58,78.51,61.35,82L77.66,98.34A8,8,0,0,1,72,112H32a8,8,0,0,1-8-8V64a8,8,0,0,1,13.66-5.66L50,70.7c3.22-3.49,6.54-7,10.06-10.55A96,96,0,0,1,224,128ZM128,72a8,8,0,0,0-8,8v48a8,8,0,0,0,3.88,6.86l40,24a8,8,0,1,0,8.24-13.72L136,123.47V80A8,8,0,0,0,128,72Z")
    val skipForward = fill("M136,80v43.47l36.12,21.67a8,8,0,0,1-8.24,13.72l-40-24A8,8,0,0,1,120,128V80a8,8,0,0,1,16,0Zm91.06-23.39a8,8,0,0,0-8.72,1.73L206,70.71c-3.23-3.51-6.56-7-10.1-10.59a96,96,0,1,0-2,137.7,8,8,0,0,0-11-11.64A80,80,0,1,1,184.54,71.4c3.54,3.58,6.87,7.1,10.11,10.63L178.34,98.34A8,8,0,0,0,184,112h40a8,8,0,0,0,8-8V64A8,8,0,0,0,227.06,56.61Z")
    /** Three bars, the mark of what plays (still: nothing moves by itself). */
    val playing = solid("M4.5,10H6.5A1,1 0 0 1 7.5,11V19A1,1 0 0 1 6.5,20H4.5A1,1 0 0 1 3.5,19V11A1,1 0 0 1 4.5,10Z",
        "M11,4H13A1,1 0 0 1 14,5V19A1,1 0 0 1 13,20H11A1,1 0 0 1 10,19V5A1,1 0 0 1 11,4Z",
        "M17.5,8H19.5A1,1 0 0 1 20.5,9V19A1,1 0 0 1 19.5,20H17.5A1,1 0 0 1 16.5,19V9A1,1 0 0 1 17.5,8Z")

    private fun fill(vararg paths: String) = vector(paths, 256f)

    private fun solid(vararg paths: String) = vector(paths, 24f)

    private fun vector(paths: Array<out String>, grid: Float): ImageVector {
        val builder = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = grid, viewportHeight = grid)
        for (data in paths) builder.addPath(PathParser().parsePathString(data).toNodes(), fill = SolidColor(Ink.full))
        return builder.build()
    }
}

/**
 * A cover at the size a card draws it (YouTube Music serves any size asked), fading in over its place (the page's surface)
 * as it comes, at once where Coil's memory has it. A radio station's logo is drawn whole ([fit]) on the surface. A podcast's
 * artwork comes through the outside client ([outside]; Guard.OutsideReads). One with no picture, or whose picture does
 * not come, is the kit's own cover with its [fallback] sign ([MadeMusicCover], its tone by [seed], the item's key), or
 * what its caller draws in its place ([missing]: a station's monogram, [StationCover]).
 */
@Composable
internal fun MusicCover(url: String?, side: Int, modifier: Modifier, fit: Boolean = false, fallback: ImageVector = MusicIcons.note,
                        outside: Boolean = false, seed: String? = null, missing: (@Composable (Modifier) -> Unit)? = null) {
    val context = LocalPlatformContext.current
    val look = LocalLook.current
    val sized = remember(url, side) { MusicParse.sized(url, side) }
    var failed by remember(sized) { mutableStateOf(false) }
    if (sized == null || failed) {
        if (missing != null) missing(modifier) else MadeMusicCover(seed ?: url.orEmpty(), fallback, side / 4, modifier)
        return
    }
    val request = remember(sized, outside) { coverRequest(context, sized, side, outside) }
    // A logo, or a podcast's artwork (a feed's own host), that does not come gives way to its sign
    FadingPicture(request, if (fit) ContentScale.Fit else ContentScale.Crop, modifier.background(look.surface),
        onError = { if (fit || outside) failed = true })
}

/**
 * A picture fading in where its place already stands ([modifier], its placeholder drawn before the fade's layer), one
 * fade ([Motion.fade]): its requests leave out Coil's own crossfade, which ran with it and drew the picture's first half
 * twice as slowly. One Coil's memory already holds shows at once (Inicio's ShelfPicture).
 */
@Composable
private fun FadingPicture(request: ImageRequest, scale: ContentScale, modifier: Modifier, onError: () -> Unit) {
    val shown = remember(request) { mutableFloatStateOf(0f) }
    var fading by remember(request) { mutableStateOf(false) }
    AsyncImage(model = request, contentDescription = null, contentScale = scale,
        modifier = modifier.graphicsLayer { alpha = shown.floatValue },
        onSuccess = { state -> if (state.result.dataSource == DataSource.MEMORY_CACHE) shown.floatValue = 1f else fading = true },
        onError = { onError() })
    if (fading) LaunchedEffect(request) {
        animate(shown.floatValue, 1f, animationSpec = Motion.fade()) { value, _ -> shown.floatValue = value }
    }
}

/**
 * A cover's request at [side] (Coil's memory finds it again by its address and size: the preload's, the card's); a
 * podcast's ([outside]) through the outside client, as everything about the pódcasts goes. Its card fades it in itself.
 */
internal fun coverRequest(context: PlatformContext, url: String, side: Int, outside: Boolean): ImageRequest =
    ImageRequest.Builder(context).data(url).size(side, side).scale(Scale.FILL).crossfade(false)
        .apply { if (outside) fetcherFactory(NocteApp.of(context).outsideImages, coil3.Uri::class) }
        .build()

/** A cover's soft light, asked small ([SoftLight]); a podcast's ([outside]) through the outside client. */
internal fun softLight(context: PlatformContext, url: String?, outside: Boolean): ImageRequest {
    val request = SoftLight.request(context, MusicParse.sized(url, SoftLight.SIDE))
    return if (outside) request.newBuilder().fetcherFactory(NocteApp.of(context).outsideImages, coil3.Uri::class).build()
    else request
}

/**
 * Whether an item's pictures come through the outside client: an Apple podcast's. YouTube's shows and episodes come as
 * Música's covers do, from YouTube's own hosts.
 */
internal val MusicItem.outside: Boolean get() = when (this) {
    is Podcast -> !onYouTube
    is PodcastEpisode -> !podcast.onYouTube
    else -> false
}

/** An episode's picture as a row's card asks it (427 wide, at the lift and the zoom), and as Buscar's (533). */
internal const val EPISODE_PICTURE = 464
internal const val EPISODE_SEARCH_PICTURE = 576

/**
 * A YouTube episode's picture, its video's whole (16:9), cropped to [modifier]'s box at [width] (the request the card, the
 * page and the preload share), fading in as a cover does; one that does not come is the kit's own cover with the pódcasts'
 * sign ([MadeMusicCover], its tone by [seed]).
 */
@Composable
internal fun EpisodePicture(url: String?, width: Int, modifier: Modifier, seed: String? = null) {
    val context = LocalPlatformContext.current
    val look = LocalLook.current
    var failed by remember(url) { mutableStateOf(false) }
    if (url == null || failed) {
        MadeMusicCover(seed ?: url.orEmpty(), Icons.mic, width / 8, modifier)
        return
    }
    val request = remember(url, width) { wideRequest(context, url, width) }
    FadingPicture(request, ContentScale.Crop, modifier.background(look.surface), onError = { failed = true })
}

/**
 * A picture Música has not got (a station without a logo, a pódcast's artwork that did not come), drawn as every picture
 * Nocte invents (look.md): the kit's own cover in one of the night's tones ([MadeCoverArt], picked by [seed], so an item
 * keeps its tone wherever it shows), its name left to the card, and its [sign] over it, white and nothing glowing.
 */
@Composable
private fun MadeMusicCover(seed: String, sign: ImageVector, signSize: Int, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        MadeCoverArt(remember(seed) { MadeCover(null, null, seed) }, Modifier.matchParentSize())
        Icon(sign, Ink.high, size = signSize.dp)
    }
}

/**
 * A radio station's logo, whole on the page's surface ([MusicCover]); one with none, or whose logo does not come, its
 * monogram as a TV channel without a logo has it (the kit's [Monogram]: its own few letters, LiveCatalog's, on the
 * night's ground, the kit's rounded square of [corner]), one language for both (the household, 28 December 2026).
 */
@Composable
internal fun StationCover(station: Station, side: Int, modifier: Modifier, corner: Dp) {
    MusicCover(station.cover, side, modifier, fit = true, seed = station.key, missing = { place ->
        Monogram(station.title, place, round = false, corner = corner, letters = remember(station.title) { LiveCatalog.letters(station.title) })
    })
}

/** A 16:9 picture's request at [width] (Coil's memory finds it again by its address and size), faded in by its card. */
internal fun wideRequest(context: PlatformContext, url: String, width: Int): ImageRequest =
    ImageRequest.Builder(context).data(url).size(width, width * 9 / 16).scale(Scale.FILL).crossfade(false).build()

/** Whether this episode is the one that plays. */
internal fun PodcastEpisode.plays(): Boolean =
    MusicHub.episode?.let { it.podcast.id == podcast.id && it.episode.id == episode.id } == true

/** How far an episode was heard or watched (0 to 1): Nocte's place, else YouTube's; null for one not begun. */
internal fun PodcastEpisode.progress(): Float? {
    val heard = PodcastStore.shown(podcast.id, episode)
    val fraction = when {
        heard == null -> episode.watched ?: 0f
        heard.heard -> 1f
        else -> heard.fraction
    }
    return fraction.takeIf { it >= .02f }
}

/**
 * The line under an item's name: an album's "Álbum · ROSALÍA · 2025", a song's artists, an artist's listeners; never the
 * signed-in account's own name (AccountWords: a list of theirs says "29 canciones", the year's recap "Creado para ti"),
 * and the kit's separator between its parts, one kept before YouTube Music's «•» became it too ([Separators]).
 */
internal fun MusicItem.line(): String = Separators.kit(AccountWords.line(when (this) {
    is Song -> byline
    is Collection -> subtitle
    is Artist -> subtitle
    // Its kind or region comes from the strings ([shownLine])
    is Station -> region.orEmpty()
    is Podcast -> listOfNotNull(author.takeIf { it.isNotEmpty() }, genre).joinToString(" · ")
    // Its day and length come from the strings ([shownLine])
    is PodcastEpisode -> podcast.title
}, AccountName.current))

/**
 * The light behind Música: the focused cover, asked small, blurred and drawn large ([SoftLight]), each fading over the
 * last; a podcast's ([outside]) through the outside client.
 */
@Composable
internal fun Ambient(cover: String?, modifier: Modifier, outside: Boolean = false) {
    val context = LocalPlatformContext.current
    FadeSwap(cover) { url ->
        val request = remember(url) { softLight(context, url, outside) }
        AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = modifier.graphicsLayer { alpha = AMBIENT_ALPHA })
    }
}

/**
 * Música's canvas (Inicio's page with a cover's light for its artwork): [cover]'s light full screen over the page's ground
 * (as [Ambient] draws it, baked over the ground once a cover), and the glass's frost made from that same light
 * ([LocalFrost]), so the top bar's capsules and a page's panels frost what lies under them. The light and the frost come
 * in one fade, frame for frame: apart, the light came as it loaded and the glass a moment later, as if drawn again (the
 * household, 13 December 2026). With no cover, the bare ground and no frost: the glass is its tint alone. Not [frosted],
 * the light alone: a picture over it gives the glass its frost (an artist's banner, HeroBackdrop's).
 */
@Composable
internal fun MusicLight(cover: String?, outside: Boolean = false, frosted: Boolean = true) {
    val context = LocalPlatformContext.current
    val look = LocalLook.current
    val frost = LocalFrost.current
    var under by remember { mutableStateOf<ImageBitmap?>(null) }
    var over by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(frost, cover, outside, look.ground, frosted) {
        // With no light, none comes, and the glass leaves the frost the page opened on (Inicio's) for its tint
        val making = async { cover?.let { lightFrost(context, it, outside, look.ground) } }
        // A fade the last change left halfway ends while the next light is made, never cut, the glass's with it
        if (fade.value < 1f) fade.animateTo(1f, tween(((1f - fade.value) * LIGHT_FADE_MS).toInt()))
        under = null
        frost?.settle()
        val made = making.await()
        fade.snapTo(0f)
        if (frosted) frost?.follow(made?.frost, made?.light) { fade.value }
        under = over
        over = made?.light
        fade.animateTo(1f, tween(LIGHT_FADE_MS))
        under = null
        frost?.settle()
    }
    DisposableEffect(frost) { onDispose { frost?.settle() } }
    Box(Modifier.fillMaxSize()) {
        // The last light stays whole under the next as it comes; with none next, it fades away itself
        under?.let { light ->
            Image(light, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha = if (over == null) 1f - fade.value else 1f
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                })
        }
        over?.let { light ->
            Image(light, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha = fade.value
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                })
        }
    }
}

/** How long a cover's light takes to come over the last, the glass's frost with it: Inicio's canvas's. */
private const val LIGHT_FADE_MS = 300

/** A cover's light as the canvas draws it ([light], for the sheets that lie over it: ArtUnder), and its colour ([frost]). */
private class MadeLight(val frost: Color?, val light: ImageBitmap)

/** [url]'s soft light over [ground] as [Ambient] draws it, and its colour (Frost.toneOf); null where it does not come. */
private suspend fun lightFrost(context: PlatformContext, url: String, outside: Boolean, ground: Color): MadeLight? {
    val result = SingletonImageLoader.get(context).execute(softLight(context, url, outside)) as? SuccessResult ?: return null
    val light = result.image.toBitmap()
    if (light.config == Bitmap.Config.HARDWARE) return null
    return withContext(Dispatchers.Default) {
        val mixed = Bitmap.createBitmap(light.width, light.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(mixed)
        canvas.drawColor(ground.toArgb())
        canvas.drawBitmap(light, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = (AMBIENT_ALPHA * 255).roundToInt() })
        MadeLight(Frost.toneOf(mixed), mixed.asImageBitmap())
    }
}

/** A card's shape: an artist round, an episode's picture wide, else a square cover; Buscar's ([search]) larger. */
private fun musicShape(item: MusicItem, search: Boolean): CardShape = when (item) {
    is Artist -> if (search) CardShape.MUSIC_SEARCH_ARTIST else CardShape.MUSIC_ARTIST
    is PodcastEpisode -> if (search) CardShape.MUSIC_SEARCH_EPISODE else CardShape.MUSIC_EPISODE
    else -> if (search) CardShape.MUSIC_SEARCH else CardShape.MUSIC
}

/** Whether [item] is what plays: the song, the station, the podcast or its episode. */
private fun playsNow(item: MusicItem): Boolean =
    (item is Song && MusicHub.current?.id == item.id) || (item is Station && MusicHub.station?.id == item.id) ||
        (item is Podcast && MusicHub.episode?.podcast?.id == item.id) || (item is PodcastEpisode && item.plays())

/**
 * A card of a row (an album, a playlist, a mix, an artist round, a song, a radio station's logo whole, a pódcast's episode
 * wide with how far it was heard): the kit's card with its words under it ([ShelfCard]: its cover with the focus's lift and
 * light, its name and its line); the light's bars on what plays. Buscar's ([search]) larger. OK held ([onLongClick]) opens
 * its menu, where it has one.
 */
@Composable
internal fun MusicCard(item: MusicItem, focus: Modifier, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit,
                       onLongClick: (() -> Unit)? = null, search: Boolean = false) {
    val shape = musicShape(item, search)
    ShelfCard(shape, item.title, item.shownLine(), onClick = onClick, modifier = modifier, card = focus, onLongClick = onLongClick,
        onFocused = { if (it) onFocused() }) {
        MusicCardArt(item, shape, search)
    }
}

/** A card's picture: its cover (a station's logo whole, an episode's picture wide, a person where an artist has none). */
@Composable
private fun BoxScope.MusicCardArt(item: MusicItem, shape: CardShape, search: Boolean) {
    val side = if (search) shape.h + COVER_ASK_MORE else COVER_ASK
    val fill = Modifier.matchParentSize()
    when (item) {
        is Station -> StationCover(item, side, fill, shape.radius.dp)
        is Podcast -> MusicCover(item.cover, side, fill, fallback = Icons.mic, outside = item.outside, seed = item.key)
        is PodcastEpisode -> EpisodePicture(item.cover, if (search) EPISODE_SEARCH_PICTURE else EPISODE_PICTURE, fill, seed = item.key)
        // An artist with no photo (one opened from a song's name) shows a person, not a note
        else -> MusicCover(item.cover, side, fill, fallback = if (item is Artist) Icons.user else MusicIcons.note, seed = item.key)
    }
    // How far it was heard or watched: Nocte's place, else YouTube's (Seguir viendo's bar)
    if (item is PodcastEpisode) item.progress()?.let { CardBar(it) }
    if (playsNow(item)) {
        GlassPill(Modifier.align(Alignment.BottomStart).padding(Gaps.KEYS.dp)) {
            PlayingBars(LIST_BARS.dp, Ink.full, moving = MusicHub.playing)
        }
    }
}

/** A row's cover is asked at this size (the preload's too); Buscar's at its side and this much more. */
internal const val COVER_ASK = 260
private const val COVER_ASK_MORE = 20

/**
 * A row's heading from [start] (every screen's, [RowHeading]): its name, then its note (YouTube Music's strapline, never
 * the account's own name) and, while the row has the focus ([focused]), where it stands ("3 de 7"), read here alone so a
 * move along the row composes nothing else again.
 */
@Composable
internal fun MusicRowHeading(title: String, note: String?, focus: RowFocus?, focused: Boolean, count: Int,
                             modifier: Modifier = Modifier, start: Int = GUTTER) {
    RowHeading(title, modifier.padding(start = start.dp, end = GUTTER.dp), note = note, at = { focus?.current?.takeIf { focused } },
        of = count)
}

/**
 * A row of Música (Para ti's, the library's, an artist's), the kit's shelf ([Shelf]): its heading at the gutter (its name,
 * its note: YouTube Music's strapline, never the account's own name; while it has the focus where it stands, «3 de 7»),
 * then its covers from the page's edge, the focused one settling at the gutter as Inicio's rows do ([pivot]: RowPivot),
 * those before it fading as they slide past; Left on the first and Right on the last keep the focus with a nudge.
 * [rowState] is kept by the page, so a row that leaves the composition (Para ti composes the rows round the focus) comes
 * back where it was left. OK held on a card Mi lista can hold ([onLongClick]) opens its menu; on a song it is OK, as before.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MusicRowView(shelf: Shelf, pivot: BringIntoViewSpec, focus: RowFocus, focused: Boolean, onFocused: (Int, MusicItem) -> Unit,
                          onClick: (Int, MusicItem) -> Unit, rowState: LazyListState = rememberLazyListState(),
                          onLongClick: ((Int, MusicItem) -> Unit)? = null) {
    val note = AccountWords.note(shelf.subtitle, AccountName.current)?.lowercase()?.replaceFirstChar { it.uppercase() }
    // The row's focus handling (RowFocus): the focus coming in goes on to the card it left
    val row = focus.row(list = rowState)
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        PageShelf(shelf.title.ifEmpty { " " }, CardShape.MUSIC, state = rowState, row = row, note = note,
            at = { focus.current.takeIf { focused } }, of = shelf.items.size) {
            itemsIndexed(shelf.items, key = { index, item -> "${item.key}#$index" }) { index, item ->
                MusicCard(item, focus.card(index, shelf.items.size).nudge(first = index == 0, last = index == shelf.items.lastIndex),
                    Modifier.leavingFade(rowState, index, MUSIC_GAP.dp),
                    onFocused = { onFocused(index, item) }, onClick = { onClick(index, item) },
                    onLongClick = onLongClick?.takeIf { MusicSaved.savable(item) }?.let { held -> { held(index, item) } })
            }
        }
    }
}

/** Where a row's focused card settles: at the page's edge, as every row's ([RowPivot]). */
@Composable
internal fun rememberRowPivot(): BringIntoViewSpec = rememberRowPivot(GUTTER.dp)

/**
 * A song of a list (an album's, a playlist's, what comes next): its number or cover, its name at 24 and its artists and
 * album at 20, its length; focused, a list's line's lift and light ([musicLine]); the one that plays with the light's
 * line down its left and the light's moving bars.
 */
@Composable
internal fun SongLine(song: Song, number: Int?, modifier: Modifier, showCover: Boolean = false, onFocused: () -> Unit = {},
                      onClick: () -> Unit) {
    val look = LocalLook.current
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    val playing = MusicHub.current?.id == song.id
    Row(modifier
        .fillMaxWidth()
        .height(LIST_LINE_H.dp)
        .bumps()
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) onFocused()
        }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        .musicLine(p, playing)
        .padding(horizontal = LIST_LINE_PAD.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width((if (showCover) LIST_COVER_ROOM else LIST_NUMBER_ROOM).dp), contentAlignment = Alignment.CenterStart) {
            when {
                showCover -> MusicCover(song.cover, LIST_COVER_ASK, Modifier.size(LIST_COVER.dp).clip(RoundedCornerShape(CARD_RADIUS.dp)),
                    seed = song.key)
                playing -> PlayingBars(LIST_BARS.dp, Ink.full, moving = MusicHub.playing)
                number != null -> BasicText(number.toString(), style = LINE_FIGURES, maxLines = 1)
            }
        }
        Spacer(Modifier.width(Gaps.KEYS.dp))
        Column(Modifier.weight(1f)) {
            BasicText(song.title, style = LINE_NAME, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val line = AccountWords.line(listOfNotNull(song.byline.takeIf { it.isNotEmpty() }, song.album?.name).joinToString(" · "),
                AccountName.current)
            if (line.isNotEmpty()) {
                BasicText(line, style = LINE_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (playing && showCover) {
            Spacer(Modifier.width(LIST_LINE_GAP.dp))
            PlayingBars(LIST_BARS.dp, Ink.full, moving = MusicHub.playing)
        }
        song.seconds?.let { seconds ->
            Spacer(Modifier.width(LIST_LINE_GAP.dp))
            BasicText("%d:%02d".format(seconds / 60, seconds % 60), style = LINE_FIGURES, maxLines = 1)
        }
    }
}

/**
 * Mi lista's button on a page of Música (an album's, a playlist's, an artist's, a podcast's, a station's), as the ficha's:
 * its word and its heart, filled while [item] is in Mi lista (so its width never changes); OK adds it or takes it out at
 * once, on the device alone (music/MusicSaved.kt). Last in its row of buttons, so nothing before it moves.
 */
@Composable
internal fun MyListHeart(item: MusicItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { MusicSaved.load(context) }
    val saved = MusicSaved.has(item)
    ActionPill(stringResource(R.string.mark_my_list), if (saved) Icons.heartFull else Icons.heart, onClick = { MusicSaved.save(context, item, !saved) }, modifier = modifier,
        on = saved)
}

/**
 * Mi lista's heart among Sonando ahora's buttons (a station's, a pódcast's): [MyListHeart] as a music control, the kit's
 * icon button, its word under it as it is focused, filled while [item] is in Mi lista.
 */
@Composable
internal fun MyListIcon(item: MusicItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { MusicSaved.load(context) }
    val saved = MusicSaved.has(item)
    IconAction(stringResource(R.string.mark_my_list), if (saved) Icons.heartFull else Icons.heart,
        onClick = { MusicSaved.save(context, item, !saved) }, modifier = modifier, on = saved)
}

/** A collection's kind in a word, for a page's eyebrow ("ÁLBUM", "LISTA", "MIX"). */
@Composable
internal fun kindWord(kind: CollectionKind): String = stringResource(when (kind) {
    CollectionKind.ALBUM -> R.string.music_album
    CollectionKind.SINGLE -> R.string.music_single
    CollectionKind.MIX -> R.string.music_mix
    CollectionKind.PLAYLIST, CollectionKind.PODCAST -> R.string.music_playlist
})

/** What an item is, in a word: the spotlight's eyebrow. */
@Composable
internal fun musicKind(item: MusicItem): String = when (item) {
    is Song -> stringResource(R.string.music_song)
    is Collection -> kindWord(item.kind)
    is Artist -> stringResource(R.string.music_artist)
    is Station -> stringResource(R.string.radio_station)
    is Podcast -> stringResource(R.string.podcast_kind)
    is PodcastEpisode -> stringResource(R.string.podcast_episode)
}

/** What the spotlight says of a card of music, as Inicio's tells a title: its kind, its name, its line, what OK does. */
@Composable
internal fun musicSpotText(item: MusicItem): SpotText {
    val ok = stringResource(when (item) {
        is Song -> R.string.music_hint_song
        is Station -> R.string.radio_hint
        is PodcastEpisode -> R.string.podcast_hint_episode
        else -> R.string.music_hint_open
    })
    return SpotText(item.key, item.title, eyebrow = musicKind(item), line = item.shownLine(), note = ok)
}

// A page of Música (an album's, a podcast's, Sonando ahora's, an artist's): the scaffold's head at the grid's places (its
// kind, its name, its line: MusicPageHead), then its column at the gutter and its list on a panel of glass at the right,
// from under the head down to the page's foot
/** Under the head, where the column and the panel start: the grid's content under a head of a first line and a line. */
internal const val MUSIC_PAGE_TOP = PageGrid.TOP + PageGrid.EYEBROW_H + PageGrid.FIRST_GAP + PageGrid.TITLE_H +
    PageGrid.LINE_GAP + PageGrid.LINE_H + PageGrid.HEAD_GAP
// The column, its cover and the grid of its actions under it (PillGrid) one width, so the grid's edges stand where the
// cover's do (the household, 28 December 2026); the panel where it always was
internal const val MUSIC_PAGE_COLUMN = 460
internal const val MUSIC_PAGE_COVER = MUSIC_PAGE_COLUMN
/** A page's large picture (an album's cover, what plays) is asked at this size. */
internal const val PAGE_COVER_ASK = 544
internal const val MUSIC_PANEL_GAP = Space.S64
internal const val MUSIC_PANEL_X = GUTTER + MUSIC_PAGE_COLUMN + MUSIC_PANEL_GAP
internal const val MUSIC_PANEL_H = PageGrid.H - PageGrid.BOTTOM - MUSIC_PAGE_TOP
internal const val MUSIC_PANEL_RADIUS = PANEL_RADIUS
/** A panel's list's lines from its edges: room for the focused line's 2.5 %. */
internal const val MUSIC_LIST_PAD = Space.S16
/** A panel's heading from its edges and its top; its content from its sides and the heading, and its foot. */
private const val PANEL_HEAD_X = Space.S40
private const val PANEL_HEAD_TOP = Space.S24
private const val PANEL_BODY_X = Space.S24
private const val PANEL_BODY_TOP = Space.S12
private const val PANEL_FOOT = Space.S16
private const val PANEL_HUG_FOOT = Space.S28

/**
 * A page's panel of glass at the right (from [x], [MUSIC_PANEL_X] unless the column is wider, to the page's right margin): its
 * [heading] at the top, then [content] to its foot, where a list scrolls inside it alone. [hug]: as tall as its words
 * (an episode's notes), up to the page's foot, never a tall empty pane round a line or two.
 */
@Composable
internal fun PagePanel(heading: @Composable () -> Unit, modifier: Modifier = Modifier, x: Int = MUSIC_PANEL_X, hug: Boolean = false,
                       content: @Composable BoxScope.() -> Unit) {
    val width = (PageGrid.W - GUTTER - x).dp
    Column(modifier
        .offset(x.dp, MUSIC_PAGE_TOP.dp)
        .then(if (hug) Modifier.width(width).heightIn(max = MUSIC_PANEL_H.dp) else Modifier.size(width, MUSIC_PANEL_H.dp))
        .glass(MUSIC_PANEL_RADIUS.dp)) {
        Box(Modifier.padding(start = PANEL_HEAD_X.dp, top = PANEL_HEAD_TOP.dp, end = PANEL_HEAD_X.dp)) { heading() }
        Box((if (hug) Modifier else Modifier.weight(1f)).fillMaxWidth()
            .padding(start = PANEL_BODY_X.dp, top = PANEL_BODY_TOP.dp, end = PANEL_BODY_X.dp,
                bottom = (if (hug) PANEL_HUG_FOOT else PANEL_FOOT).dp), content = content)
    }
}

/**
 * A page of Música's head (an album's, a podcast's, an artist's, what plays): the scaffold's ([PageHead]) at the grid's
 * places, [kind] its first line ([PageEyebrow], after the live dot where [live]), its [title], and its [line]; [links] in
 * the line's place where its names open pages (Sonando ahora's artists and album, an episode's podcast). Its column and
 * its panel start under it, at [MUSIC_PAGE_TOP], whatever it holds.
 */
@Composable
internal fun MusicPageHead(kind: String, title: String, line: String?, live: Boolean = false, links: (@Composable () -> Unit)? = null) {
    Column {
        PageHead(Separators.kit(title), first = {
            if (live) {
                LiveDot()
                Spacer(Modifier.width(LIVE_DOT_GAP.dp))
            }
            PageEyebrow(kind)
        }, line = line?.let(Separators::kit)?.takeIf { links == null && it.isNotEmpty() })
        if (links != null) {
            Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
            Box(Modifier.padding(start = PageGrid.GUTTER.dp).widthIn(max = PageGrid.HEAD_W.dp).height(PageGrid.LINE_H.dp),
                contentAlignment = Alignment.CenterStart) { links() }
        }
    }
}

/**
 * A panel's list fading into the panel's glass at an end where more of it lies past (the player's cards the same): a
 * line the panel's edge cuts reads as more to come, never as the list's end. The list keeps
 * its lines [MUSIC_LIST_PAD] from its sides, so the focused one's growth stays inside the layer; it is drawn again only as
 * the list moves or a line takes the focus, and its fades are thin bands.
 */
internal fun Modifier.panelFade(state: ScrollableState): Modifier = fadingEdges(state, PANEL_FADE.dp)

/** How far a panel's list fades into its edge. */
private const val PANEL_FADE = Space.S40

