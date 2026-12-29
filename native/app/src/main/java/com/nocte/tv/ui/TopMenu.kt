package com.nocte.tv.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.player.Sleep
import com.nocte.tv.setup.AppsOnly
import com.nocte.tv.ui.look.Baked
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.FOCUS_FILL
import com.nocte.tv.ui.look.FocusLight
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.Pane
import com.nocte.tv.ui.look.RAIL_SHEEN
import com.nocte.tv.ui.look.ROW_GLOW
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.StillMoment
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.chosenFrame
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.focusEdge
import com.nocte.tv.ui.look.focusGlow
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.grain
import com.nocte.tv.ui.look.pressed
import com.nocte.tv.ui.look.stillDim
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Nocte's rail (the household's word, 28 December 2026: «un doc vertical de punta a punta a la izquierda y reloj y tiempo
 * en vertical arriba a la derecha», then «que ocupe todo como si fuera una sección, no como dock sino como paginador»): a
 * column flush with the screen's left edge from its top to its foot, the same on every screen that has it. While the
 * focus is elsewhere, its icons alone over a soft shade at the screen's left, inside the screens' gutter: no glass and no
 * rim (the household, 29 December 2026: the slab always there was «un poco intrusivo»). With the focus it opens over the
 * screen as smoked glass, its words beside its icons and a soft scrim over what lies under it, which never moves. In it:
 * Buscar alone at the top, a rule under it; Inicio and this edition's places together, in the middle of the room left;
 * at its foot a rule, the moon while a sleep timer runs, Apps where Inicio does without its row of apps, Mi lista and
 * Ajustes. The music left it for the status corner (the household, 29 December 2026: «no me gusta» in the rail). The
 * place the screen is carries a quiet rounded border; the focus is the lit frame.
 *
 * Its keys: Left at a screen's left edge comes in, on the marked place ([RailState.focus], through the screens' root:
 * Bump.kt's LocalLeftEdge); so does Back on a screen reached from the rail (MainActivity). Up and Down go along it and
 * never leave it; Right goes back to the piece the focus came from ([RailState.leave]); OK opens a place as it opens cold,
 * the rail folding at once and the place's screen taking the focus on its own first element, the place on show too
 * ([RailState.fold]); Back is the activity's (NocteOS stays, the shared Nocte leaves). Neither Up nor Down
 * from a screen ever reaches it: its items take the focus only once it is let in.
 *
 * The time over the weather, the music and Inicio's ¿Qué vemos? stand at the top right, on the status corner's strip
 * ([StatusCornerLayer]). Both are drawn once, over the screens (MainActivity's root, the shots' stage), so neither fades
 * nor moves as a page comes or goes. Each screen still says where it is and how its focus comes back from the rail
 * through [TopButtons], where it always had its menu.
 */

/** The rail's measures (the household's sketch, nocte-riel.html: .rail, .ri). */
internal object Rail {
    /** Its width with its icons alone, inside the screens' gutter (Cinema.EDGE). */
    const val W = 112
    /** Its inside's margins: top, sides and foot. */
    const val PAD_TOP = 40
    const val PAD_SIDE = 24
    const val PAD_FOOT = 36
    /** An item: its height, its corners, the gap between two, its room each side, its icon. */
    const val ITEM_H = 60
    const val ITEM_RADIUS = 16
    const val GAP = 6
    const val ITEM_PAD = 17
    const val ICON = 30
    const val ICON_GAP = 18
    /**
     * The room over and under each rule (under Buscar, over the foot's items), and how far in from the rail's edges a rule
     * stands, the same at both, folded or open: it never reaches an edge (the household, 29 December 2026: «como cortado»).
     */
    const val RULE_GAP = 8
    const val RULE_IN = PAD_SIDE + 12
    /**
     * Open, as wide as its longest words ([openWidth]): they start [WORDS_LEFT] from its left edge, past the icons, and
     * the longest ends [WORDS_RIGHT] from its right, as far as the icons stand from its left; never under [OPEN_MIN] nor
     * past [OPEN_MAX], where longer words end in an ellipsis.
     */
    const val WORDS_LEFT = PAD_SIDE + ITEM_PAD + ICON + ICON_GAP
    const val WORDS_RIGHT = ITEM_PAD + PAD_SIDE
    const val OPEN_MIN = 280
    const val OPEN_MAX = 340

    /** The open rail's width for its longest words, [widest] wide. */
    fun openWidth(widest: Int): Int = (WORDS_LEFT + widest + WORDS_RIGHT).coerceIn(OPEN_MIN, OPEN_MAX)
}

/**
 * The time and the weather at the top right (the household's sketch's .corner): their margins, and the box at the screen's
 * top right that every page keeps clear of its own pieces, this wide from the right edge and this high from the top.
 */
internal object TimeCorner {
    const val RIGHT = PageGrid.RIGHT
    const val TOP = PageGrid.CLOCK_TOP
    const val CLEAR_W = PageGrid.CLOCK_W
    const val CLEAR_H = PageGrid.CLOCK_H
}

/** The places the rail holds, in order: Inicio first, then this edition's (with the apps alone, those that work so). */
internal fun menuPlaces(appsOnly: Boolean = false): List<Place> =
    AppsOnly.places(Place.entries, AppsOnly.on || appsOnly).filter { it.group == 1 }

/**
 * A layer's part in the rail (MainActivity's: Inicio's, and each page's): whether its screen says where it is (it calls
 * [TopButtons]), the place it marks, its places, when the rail may take the focus over it, what its OK on a place does,
 * how its focus comes back from the rail when the piece it came from is gone, and the frost the rail's glass shows.
 * [wanted]: the rail shows over the layer even where its screen says nothing (every screen but Tu resumen); [tucked]: it
 * waits past the screen's left edge until Left from the screen's own left brings it in (Ajustes).
 */
@Stable
internal class BarSlot(val wanted: Boolean = true, val tucked: Boolean = false) {
    var shown by mutableStateOf(false)
        private set
    var current by mutableStateOf<Place?>(null)
        private set
    var places by mutableStateOf<List<Place>>(emptyList())
        private set
    var canFocus: () -> Boolean = { true }
        private set
    var onPlace: ((Place) -> Unit)? = null
        private set
    var onReturn: (() -> Boolean)? = null
        private set
    private var owner: Any? = null

    fun take(owner: Any, current: Place?, places: List<Place>, canFocus: () -> Boolean, onPlace: (Place) -> Unit,
             onReturn: () -> Boolean) {
        this.owner = owner
        shown = true
        this.current = current
        this.places = places
        this.canFocus = canFocus
        this.onPlace = onPlace
        this.onReturn = onReturn
    }

    fun drop(owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        shown = false
        canFocus = { true }
        onPlace = null
        onReturn = null
    }
}

/** The layer a screen is composed in (MainActivity's root and the shots' stage give it); none: no rail over it. */
internal val LocalBarSlot = staticCompositionLocalOf<BarSlot?> { null }

/** Todas las apps, for the rail's Apps (MainActivity gives it; nothing where none is given, as in the shots). */
internal val LocalAllApps = staticCompositionLocalOf<() -> Unit> { {} }

/** Panel rápido's Temporizador on the rail while one runs: the player's (QuickHooks), else the shots' [standIn]. */
internal object BarSleep {
    var standIn by mutableStateOf<Sleep?>(null)
}

/**
 * The rail's state (MainActivity's, the shots' stage's): whether the focus may come in, whether it is in, the piece it goes
 * back to, and its items' requesters by key.
 */
@Stable
internal class RailState {
    /** The focus may come in: let in by [focus], and only so, so that no search of Up or Down (nor Android's own, from the top left) finds the rail. */
    var reachable by mutableStateOf(false)
        internal set
    /** The focus is in it: it stands open, its words showing. */
    var open by mutableStateOf(false)
        internal set
    /** OK has opened a place: the rail folds at once and keeps the keys until the place's screen takes the focus ([fold]). */
    var folding by mutableStateOf(false)
        internal set
    /**
     * Whether the rail keeps the focus from the screens: open, and not folding. A screen takes the focus on its own first
     * element as it opens, and back where it was as it shows again, only while the rail does not.
     */
    val holds: Boolean get() = open && !folding
    /** The piece the focus came from (the kit's pieces' own handle, Bump.kt), for Right. */
    internal var back: FocusRequesterModifierNode? = null
    private val requesters = HashMap<String, FocusRequester>()
    /** The marked place's item, where the focus comes in. */
    internal var marked: String = SEARCH
    /** The item the focus last came in on: the words come in from it outwards as the rail opens ([RailMotion]). */
    internal var entry: String = SEARCH
    /** Whether the rail shows and may take the focus now (its layer's say, [BarSlot.canFocus]). */
    internal var available: () -> Boolean = { false }
    /** Back to the screen, as Right does. */
    internal var leave: () -> Boolean = { false }

    internal fun requester(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    /**
     * Into the rail on [key] (the marked place if none), the focused piece kept for Right; false where it cannot, and where
     * the focus is in it already: Left there bumps, and Back is the page's own (it closes the page).
     */
    fun focus(key: String? = null): Boolean {
        if (open || !available()) return false
        back = EdgeBump.focused
        entry = key ?: marked
        reachable = true
        val done = runCatching { requester(key ?: marked).requestFocus() }.getOrDefault(false)
        if (!done && !open) reachable = false
        return done
    }

    /**
     * OK on an item that opens a screen (a place, Apps): the rail folds at once, and the screen opened takes the
     * focus on its own first element as it opens (the household, 29 December 2026: the focus left in the open rail «es
     * totalmente erróneo»). Until it does, the rail keeps the keys; it lets them go as the focus leaves it.
     */
    fun fold() {
        if (open) folding = true
    }

    companion object {
        const val SEARCH = "search"
        const val MY_LIST = "mylist"
        const val SETTINGS = "settings"
    }
}

/** The rail of the screens' root (MainActivity's, the shots' stage's): none elsewhere. */
internal val LocalRail = staticCompositionLocalOf<RailState?> { null }

/**
 * The rail drawn over the screens: [slot]'s (the screen on top's), still as screens change, only its marked place's border
 * going to the new one. [current] marked where the screen says nothing; a place opens with [onPlace] where it says
 * nothing either. [onRight]: back to the screen on top where neither the piece the focus came from nor the screen's own
 * way back ([BarSlot.onReturn]) can take it. It fades out where the screen on top has none (Ajustes) or something covers
 * the screens ([hidden]: the player, a game, a trailer, the wizard). [onChosen] opens a place chosen with OK ([open], the
 * screen's way or [onPlace]) as it opens cold, the place on show too: MainActivity's, anew where it was open.
 */
@Composable
internal fun RailLayer(rail: RailState, slot: BarSlot, hidden: Boolean, current: Place?, onPlace: (Place) -> Unit,
                       onRight: () -> Boolean, onChosen: (Place, open: () -> Unit) -> Unit = { _, open -> open() }) {
    val context = LocalContext.current
    val on = (slot.shown || slot.wanted) && !hidden
    val shown = animateFloatAsState(if (on) 1f else 0f, Motion.fade(), label = "rail")
    val motion = remember { RailMotion() }
    // Folding as OK opens a screen: shut at once, while the screen takes the focus
    val target = rail.open && on && !rail.folding
    LaunchedEffect(target) {
        motion.from = motion.keys.indexOf(rail.entry).coerceAtLeast(0)
        motion.go(target)
    }
    val fresh = remember { booleanArrayOf(true) }
    LaunchedEffect(slot.tucked) {
        val to = if (slot.tucked) 1f else 0f
        if (fresh[0] || Motion.less) motion.tuck.snapTo(to)
        else motion.tuck.animateTo(to, if (slot.tucked) tween(TUCK_OUT_MS, easing = EMPHASIZED_ACCELERATE)
            else tween(TUCK_IN_MS, easing = EMPHASIZED_DECELERATE))
        fresh[0] = false
    }
    val places = if (slot.shown) slot.places else menuPlaces()
    val marked = marked(if (slot.shown) slot.current else current, places)
    val slotNow by rememberUpdatedState(slot)
    val onNow by rememberUpdatedState(on)
    val onPlaceNow by rememberUpdatedState(onPlace)
    val onRightNow by rememberUpdatedState(onRight)
    val onChosenNow by rememberUpdatedState(onChosen)
    SideEffect {
        rail.marked = marked?.let(::keyOf) ?: RailState.SEARCH
        rail.available = { onNow && slotNow.canFocus() }
        rail.leave = {
            val back = rail.back
            rail.back = null
            (back != null && back.node.isAttached && runCatching { back.requestFocus() }.getOrDefault(false)) ||
                slotNow.onReturn?.invoke() == true || onRightNow()
        }
    }
    // Folded with nothing opened to take the focus (a place no screen could show): back where the focus came from, as Right
    LaunchedEffect(rail.folding) {
        if (!rail.folding) return@LaunchedEffect
        delay(FOLD_WAIT_MS)
        if (rail.open && rail.folding) rail.leave()
    }
    if (!on && shown.value <= .01f) return
    // OK on a place: the rail folds and the place opens as it does cold, its screen taking the focus on its first element
    val pick: (Place) -> Unit = { place ->
        rail.fold()
        onChosenNow(place) { (slotNow.onPlace ?: onPlaceNow)(place) }
    }
    val canFocus = { rail.reachable && onNow && slotNow.canFocus() }
    val gear = remember { booleanArrayOf(false) }
    DisposableEffect(Unit) {
        onDispose { if (gear[0]) AjustesOpening.near = false }
    }
    // Inicio without its row of apps (Ajustes › Inicio): Apps here, Todas las apps (the TV's home keeps them in reach)
    val appsHere = !InicioPrefs.appsRow(context)
    val playback = com.nocte.tv.quick.QuickHooks.playback()
    val sleep = playback?.sleep ?: BarSleep.standIn
    val scale = LocalDensity.current.density
    motion.less = Motion.less
    // Open, as wide as its longest words (the household, 28 December 2026: «tiene mucho espacio derecho muerto»), in
    // whichever language they are: the places', Buscar's, Mi lista's, Ajustes', Apps' and the moon's
    val sleepSaid = sleep?.let { sleepWords(it) }
    val labels = buildList {
        add(stringResource(R.string.place_search))
        places.forEach { add(stringResource(it.label)) }
        if (sleepSaid != null) add(sleepSaid)
        if (appsHere) add(stringResource(R.string.all_apps_title))
        add(stringResource(Place.MY_LIST.label))
        add(stringResource(Place.SETTINGS.label))
    }
    val measurer = rememberTextMeasurer()
    val openW = remember(labels, scale) {
        val widest = labels.maxOf { measurer.measure(it, WORD, softWrap = false, maxLines = 1).size.width }
        Rail.openWidth(ceil(widest / scale).toInt())
    }
    motion.keys = buildList {
        add(RailState.SEARCH)
        places.forEach { add(keyOf(it)) }
        if (sleep != null) add("sleep")
        if (appsHere) add("apps")
        add(RailState.MY_LIST)
        add(RailState.SETTINGS)
    }
    // Open, a still moment (cristal honesto, the household, 29 December 2026): the kit's one glass over the screen dimmed
    // evenly, as every menu's
    StillMoment {
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = shown.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }) {
            // Folded, a soft shade at the screen's left under its icons alone (baked, one row of pixels stretched down), so they
            // read over any artwork; open, the screen behind dimmed evenly as it widens
            Spacer(Modifier.fillMaxSize().drawBehind { railShade(scale, motion) }.stillDim { motion.width.value })
            // The glass, open only (the household, 29 December 2026): it comes round the icons as the rail widens, its rim
            // and its shadow with it, and goes as it folds
            Spacer(Modifier
                .fillMaxHeight()
                .width(openW.dp)
                .drawBehind { railShadow(scale, motion) }
                .drawWithContent { clipRect(right = motion.edge(Rail.W.dp.toPx(), size.width)) { this@drawWithContent.drawContent() } }
                .glass(0.dp, pane = Pane.RAIL, shown = { motion.slab() })
                .drawBehind { railFinish(motion) })
            Column(Modifier
                .fillMaxHeight()
                // Laid out open, always: its motion is only drawn (its width a clip, its words a layer), never laid out
                .width(openW.dp)
                .drawWithContent { railClip(motion) }
                // Neither Up, Down nor Left ever leaves it: only Right and OK (Back is the activity's)
                .focusProperties {
                    onExit = {
                        when (requestedFocusDirection) {
                            FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right -> cancelFocusChange()
                            else -> Unit
                        }
                    }
                }
                .onFocusChanged {
                    rail.open = it.hasFocus
                    if (!it.hasFocus) {
                        rail.reachable = false
                        rail.folding = false
                    }
                }
                // Folding as a screen opens: the keys wait for it, which takes the focus. Tucked away (Ajustes): Back closes
                // it, back on the piece the focus came from, as Right does
                .onPreviewKeyEvent { event ->
                    if (rail.folding) return@onPreviewKeyEvent true
                    if (!slotNow.tucked || event.key != Key.Back) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) rail.leave()
                    true
                }
                .focusGroup()
                .padding(start = Rail.PAD_SIDE.dp, end = Rail.PAD_SIDE.dp, top = Rail.PAD_TOP.dp, bottom = Rail.PAD_FOOT.dp),
                verticalArrangement = Arrangement.spacedBy(Rail.GAP.dp)) {
                // Buscar alone at the top (the household, 29 December 2026), a rule under it
                RailItem(rail, RailState.SEARCH, motion, marked == Place.SEARCH, canFocus, stringResource(R.string.place_search),
                    onClick = { pick(Place.SEARCH) }, icon = Icons.search)
                RailRule(motion)
                // The places together, in the middle of the room between the two rules
                Spacer(Modifier.weight(1f))
                for (place in places) {
                    RailItem(rail, place.name, motion, marked == place, canFocus, stringResource(place.label),
                        onClick = { pick(place) }, icon = place.icon)
                }
                Spacer(Modifier.weight(1f))
                // The foot, under a rule: the moon, Apps, Mi lista and Ajustes
                RailRule(motion)
                // While a sleep timer runs: the moon and when it ends; OK, its menu
                if (sleep != null && sleepSaid != null) SleepItem(rail, sleep, sleepSaid, playback, motion, canFocus)
                if (appsHere) {
                    val allApps = LocalAllApps.current
                    RailItem(rail, "apps", motion, false, canFocus, stringResource(R.string.all_apps_title), onClick = {
                        rail.fold()
                        allApps()
                    }, icon = Icons.grid)
                }
                RailItem(rail, RailState.MY_LIST, motion, marked == Place.MY_LIST, canFocus, stringResource(Place.MY_LIST.label),
                    onClick = { pick(Place.MY_LIST) }, icon = Place.MY_LIST.icon)
                // Ajustes is composed ahead while the focus rests on it (AjustesOpening.near, look.md 13)
                RailItem(rail, RailState.SETTINGS, motion, marked == Place.SETTINGS, canFocus,
                    stringResource(Place.SETTINGS.label), onClick = { pick(Place.SETTINGS) }, icon = Place.SETTINGS.icon,
                    onFocus = { now ->
                        gear[0] = now
                        AjustesOpening.near = now
                    })
            }
        }
    }
}

/** The place the rail marks: [current] where the rail holds it. */
private fun marked(current: Place?, places: List<Place>): Place? =
    current?.takeIf { it in places || it == Place.MY_LIST || it == Place.SETTINGS || it == Place.SEARCH }

/** An item's key: the place's name, or what it is. */
private fun keyOf(place: Place): String = when (place) {
    Place.SEARCH -> RailState.SEARCH
    Place.MY_LIST -> RailState.MY_LIST
    Place.SETTINGS -> RailState.SETTINGS
    else -> place.name
}

/** One of the rail's items with an [icon] and its [name] as its words. */
@Composable
private fun ColumnScope.RailItem(rail: RailState, key: String, motion: RailMotion, chosen: Boolean, canFocus: () -> Boolean,
                                 name: String, onClick: () -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector,
                                 onFocus: (Boolean) -> Unit = {}) =
    RailItem(rail, key, motion, chosen, canFocus, name, onClick, onFocus = onFocus,
        art = { ink -> Icon(icon, ink, Rail.ICON.dp) }) { ink ->
        BasicText(name, style = WORD, maxLines = 1, overflow = TextOverflow.Ellipsis, color = { ink() })
    }

/**
 * One of the rail's items, [key] its own: [art] (its icon) at the same place whether the rail is open or not, its words
 * ([words]) beside it as it opens ([open]). [chosen], the place the screen is: a quiet rounded border, its icon and words
 * white. Focused, the lit frame; Right goes back to the screen ([RailState.leave]). [canFocus]: only while let in.
 */
@Composable
private fun ColumnScope.RailItem(rail: RailState, key: String, motion: RailMotion, chosen: Boolean, canFocus: () -> Boolean,
                                 name: String, onClick: () -> Unit, height: Int = Rail.ITEM_H, onFocus: (Boolean) -> Unit = {},
                                 art: @Composable (ink: () -> Color) -> Unit, words: @Composable (ink: () -> Color) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    // Its icon's and words' tone, read as they draw: the focus's glide composes neither
    val ink = { if (chosen) Look.Dark.text else lerp(REST_INK, Look.Dark.text, p.value) }
    Row(Modifier
        .fillMaxWidth()
        .height(height.dp)
        .focusRequester(rail.requester(key))
        .focusProperties { this.canFocus = canFocus() }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionRight) return@onPreviewKeyEvent false
            rail.leave()
            true
        }
        .semantics { contentDescription = name }
        .pressed(onClick, null) { now ->
            focused = now
            onFocus(now)
        }
        .drawBehind {
            // Its frames as wide as the panel is now, the focus's growing with it; crossfaded with Menos animaciones
            val f = p.value
            val shut = (Rail.W - 2 * Rail.PAD_SIDE).dp.toPx()
            val a = motion.width.value
            if (motion.less) {
                itemFrames(shut, 1f - a, f, chosen)
                itemFrames(size.width, a, f, chosen)
            } else itemFrames(shut + (size.width - shut) * a, 1f, f, chosen)
        }
        .padding(horizontal = Rail.ITEM_PAD.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Rail.ICON.dp), contentAlignment = Alignment.Center) { art(ink) }
        Spacer(Modifier.width(Rail.ICON_GAP.dp))
        // Its words come in after the panel starts, from the item the focus came in on outwards (RailMotion)
        Box(Modifier.weight(1f).clipToBounds().graphicsLayer {
            val w = motion.words(key)
            alpha = w
            translationX = -WORDS_SLIDE.dp.toPx() * (1f - w) * Motion.moves
        }) { words(ink) }
    }
}

/**
 * A thin rule across the rail (under Buscar, over its foot), as wide as the rail is now less [Rail.RULE_IN] at each side:
 * in its middle folded and open alike, never reaching an edge (the household, 29 December 2026: it ran into the rim,
 * «como cortado»); with Menos animaciones, the folded one's and the open one's crossfaded.
 */
@Composable
private fun RailRule(motion: RailMotion) {
    Spacer(Modifier
        .padding(vertical = Rail.RULE_GAP.dp)
        .fillMaxWidth()
        .height(Space.HAIRLINE.dp)
        .drawBehind {
            // Drawn inside the column's room at the sides: the rail's own left is that far out
            val pad = Rail.PAD_SIDE.dp.toPx()
            val inset = Rail.RULE_IN.dp.toPx()
            val open = size.width + 2 * pad
            fun rule(width: Float, alpha: Float) {
                val length = width - 2 * inset
                if (alpha > .01f && length > 0f) {
                    drawRect(RULE_INK, topLeft = Offset(inset - pad, 0f), size = androidx.compose.ui.geometry.Size(length, size.height),
                        alpha = alpha)
                }
            }
            val shut = motion.shut(Rail.W.dp.toPx())
            val a = motion.width.value
            if (motion.less) {
                rule(shut, 1f - a)
                rule(open, a)
            } else rule(shut + (open - shut) * a, 1f)
        })
}

/** What the moon says while a sleep timer runs ([sleep]): when it ends. */
@Composable
private fun sleepWords(sleep: Sleep): String = when (sleep) {
    is Sleep.At -> {
        val ends = Instant.ofEpochMilli(System.currentTimeMillis() + sleep.atMs - SystemClock.elapsedRealtime())
            .atZone(ZoneId.systemDefault())
        pluralStringResource(R.plurals.sleep_until, ends.hour, "%d:%02d".format(ends.hour, ends.minute))
    }
    is Sleep.AtEnd -> stringResource(R.string.sleep_at_end)
}

/**
 * Panel rápido's Temporizador while one runs ([sleep]), as Vesper Home's moon chip: the moon and when it ends ([said]).
 * Its menu adds a quarter or half an hour, or cancels it.
 */
@Composable
private fun ColumnScope.SleepItem(rail: RailState, sleep: Sleep, said: String, playback: com.nocte.tv.player.Playback?,
                                  motion: RailMotion, canFocus: () -> Boolean) {
    val context = LocalContext.current
    val menus = LocalCardMenus.current
    fun set(value: Sleep?) {
        if (playback != null) playback.setSleepTimer(value) else BarSleep.standIn = value
    }
    fun later(minutes: Int) {
        val now = SystemClock.elapsedRealtime()
        val running = sleep as? Sleep.At
        set(Sleep.At(maxOf(now, running?.atMs ?: now) + minutes * 60_000L, (running?.minutes ?: 0) + minutes))
    }
    RailItem(rail, "sleep", motion, false, canFocus, said, onClick = {
        // The menu's host reads its lines' words alone: a line's choice only tags it
        menus.show(CardMenu(context.getString(R.string.sleep_title), said, listOf(
            MenuItem(Choice.OPEN_APP, context.getString(R.string.sleep_add, 15), icon = Icons.clock) { later(15) },
            MenuItem(Choice.OPEN_APP, context.getString(R.string.sleep_add, 30), icon = Icons.clock) { later(30) },
            MenuItem(Choice.OPEN_APP, context.getString(R.string.sleep_cancel), icon = Icons.close) { set(null) },
        ), focusBack = { rail.focus("sleep") }))
    }, icon = Icons.moon)
}

/**
 * Whether the corner's clock is on show in Nocte's window ([StatusCornerLayer] says so as it composes): Panel rápido shows a
 * clock of its own exactly where it is not (QuickHooks.pagesBehind): under a film, a game, a trailer, an episode's
 * video, the wizard and Tu resumen.
 */
object CornerClockState {
    var shown by mutableStateOf(false)
        internal set
}

/**
 * Where a screen says it is, where it always had its menu: [current] marked on the rail (with [places], Inicio's own),
 * [onPlace] for OK on a place, [onDown] its focus's way back from the rail where the piece it came from is gone, and
 * [canFocus] when the rail may take the focus over it (read where the focus asks). Under MainActivity's root (and the
 * shots' stage) it draws nothing: the rail drawn over the screens ([RailLayer]) shows it. [requesters], [onFocused],
 * [onLeft], [onRight] and [ask] are kept for the screens that still pass them: the rail takes the focus itself now,
 * through Left at a screen's edge and Back, never Up (the household, 28 December 2026).
 */
@Composable
internal fun TopButtons(@Suppress("UNUSED_PARAMETER") modifier: Modifier,
                        @Suppress("UNUSED_PARAMETER") requesters: List<FocusRequester>, canFocus: () -> Boolean,
                        onPlace: (Place) -> Unit, @Suppress("UNUSED_PARAMETER") onFocused: (Int) -> Unit,
                        @Suppress("UNUSED_PARAMETER") onLeft: () -> Boolean = { false }, onDown: () -> Boolean,
                        @Suppress("UNUSED_PARAMETER") onRight: () -> Boolean = { false }, current: Place? = null,
                        @Suppress("UNUSED_PARAMETER") ask: AskPart? = null, places: List<Place> = menuPlaces()) {
    val slot = LocalBarSlot.current ?: return
    val owner = remember { Any() }
    val canNow by rememberUpdatedState(canFocus)
    val placeNow by rememberUpdatedState(onPlace)
    val downNow by rememberUpdatedState(onDown)
    SideEffect { slot.take(owner, current, places, { canNow() }, { placeNow(it) }, { downNow() }) }
    DisposableEffect(slot) { onDispose { slot.drop(owner) } }
}

/**
 * The folded rail's shade at the screen's left ([Baked.railShade]), under its icons alone: gone with the rail tucked away
 * past the edge (Ajustes).
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.railShade(scale: Float, motion: RailMotion) {
    val alpha = 1f - motion.tuck.value
    if (alpha <= .01f) return
    val picture = Baked.railShade(scale)
    drawImage(picture, dstSize = IntSize(picture.width, size.height.roundToInt()), alpha = alpha)
}

/**
 * The open rail's soft shadow thrown right (the ambient depth's level, [Baked.railShadow]): baked, drawn past the glass's
 * edge where it is now, coming and going with it.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.railShadow(scale: Float, motion: RailMotion) {
    val glass = motion.slab()
    if (glass <= .01f) return
    val picture = Baked.railShadow(scale)
    drawImage(picture, dstOffset = IntOffset(motion.edge(Rail.W.dp.toPx(), size.width).roundToInt(), 0),
        dstSize = IntSize(picture.width, size.height.roundToInt()), alpha = glass)
}

/**
 * The panel drawn as wide as it is now (laid out open, clipped): no frame lays it out again. With Menos animaciones, its
 * collapsed part whole and the rest faded in over it, nothing moving.
 */
private fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.railClip(motion: RailMotion) {
    val shut = motion.shut(Rail.W.dp.toPx())
    val a = motion.width.value
    if (!motion.less) {
        clipRect(right = shut + (size.width - shut) * a) { this@railClip.drawContent() }
        return
    }
    clipRect(right = shut) { this@railClip.drawContent() }
    if (a <= .01f) return
    motion.paint.alpha = a
    drawIntoCanvas { canvas ->
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(shut, 0f, size.width, size.height), motion.paint)
        clipRect(left = shut) { this@railClip.drawContent() }
        canvas.restore()
    }
}

/** An item's chosen border and its focus, [width] wide from its left, at [alpha]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.itemFrames(width: Float, alpha: Float, f: Float, chosen: Boolean) {
    if (alpha <= .01f) return
    val r = Rail.ITEM_RADIUS.dp.toPx()
    inset(0f, 0f, (size.width - width).coerceAtLeast(0f), 0f) {
        if (chosen) chosenFrame(r, alpha * (1f - f))
        if (f > .01f) {
            // Its glow soft, as a list's rows': the rail's items stand close
            focusGlow(FocusLight.color, f * alpha, ROW_GLOW, radius = r)
            drawRoundRect(FOCUS_FILL, cornerRadius = CornerRadius(r), alpha = f * alpha)
            focusEdge(f * alpha, r)
        }
    }
}

/**
 * The open rail's finish over its tint (the sketch's .rail.glass): a breath of white across it, 5 % at its left to 2 % at
 * its right, a hairline down its right edge (white 10 %) and the faint grain; no light from above, which is the panels'.
 * It comes and goes with the glass.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.railFinish(motion: RailMotion) {
    val glass = motion.slab()
    if (glass <= .01f) return
    val edge = motion.edge(Rail.W.dp.toPx(), size.width)
    drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(RAIL_SHEEN, endX = edge),
        size = androidx.compose.ui.geometry.Size(edge, size.height), alpha = glass)
    val hair = 1.dp.toPx()
    drawRect(RAIL_EDGE, topLeft = Offset(edge - hair, 0f), size = androidx.compose.ui.geometry.Size(hair, size.height),
        alpha = glass)
    grain(0f, glass)
}

/**
 * The rail's motion (the household, 28 December 2026: «que el riel se pliegue y despliegue con un efecto bonito y
 * moderno»), read only where it is drawn, so no frame of it composes or lays anything out again:
 * - opening, the panel widens in [OPEN_MS], decelerating hard (Material's emphasized curve), the scrim with it; the
 *   icons stay where they are; the words come in [WORDS_DELAY] after it starts, [STAGGER] apart from the item the
 *   focus came in on outwards, each fading in over [WORDS_MS] as it slides [WORDS_SLIDE] from the left;
 * - closing, quicker: the words go first ([WORDS_OUT_MS]), the width follows and eases into place, all in [CLOSE_MS];
 * - with Menos animaciones, a [LESS_MS] crossfade, nothing moving.
 */
@Stable
internal class RailMotion {
    /** The panel's width: 0 collapsed, 1 open (with Menos animaciones, the open one's share of the crossfade). */
    val width = Animatable(0f)
    /** How far the collapsed panel has gone out past the screen's left edge: 0 in, 1 tucked away (Ajustes). */
    val tuck = Animatable(0f)

    /** The collapsed panel's width now, [collapsed] its whole: none once tucked away. */
    fun shut(collapsed: Float): Float = collapsed * (1f - tuck.value)

    /**
     * How much of the glass shows: none folded, whole once the rail has gone [SLAB_IN] of its way open, and going in the
     * last of it as it folds; with Menos animaciones, the crossfade's.
     */
    fun slab(): Float = if (less) width.value else (width.value / SLAB_IN).coerceAtMost(1f)

    /** Where the glass's right edge stands now, from [collapsed] to [open] as it opens; with Menos animaciones, open. */
    fun edge(collapsed: Float, open: Float): Float = if (less) open else shut(collapsed) + (open - shut(collapsed)) * width.value
    /** The words' clock, in ms since the opening began; still while they leave. */
    private val clock = Animatable(0f)
    /** How much of the words stays: 1, going to 0 first as the rail closes. */
    private val keep = Animatable(1f)
    var less = false
    /** The items' keys in their order, and the one the focus came in on. */
    var keys: List<String> = emptyList()
    var from = 0
    /** The crossfade's layer's paint. */
    val paint = androidx.compose.ui.graphics.Paint()

    /** How far [key]'s words have come in: 0 to 1. */
    fun words(key: String): Float {
        if (less) return width.value
        val steps = minOf(abs(keys.indexOf(key) - from), STAGGER_MAX)
        val t = ((clock.value - WORDS_DELAY - steps * STAGGER) / WORDS_MS).coerceIn(0f, 1f)
        return Motion.Decelerate.transform(t) * keep.value
    }

    /** Open or close, from wherever it stands. */
    suspend fun go(open: Boolean) {
        coroutineScope {
            if (less) {
                keep.snapTo(1f)
                clock.snapTo(WORDS_END)
                width.animateTo(if (open) 1f else 0f, tween(LESS_MS, easing = LinearEasing))
            } else if (open) {
                // A fresh opening: the words' clock from its start
                if (width.value <= .001f) {
                    clock.snapTo(0f)
                    keep.snapTo(1f)
                }
                launch { keep.animateTo(1f, tween(WORDS_OUT_MS)) }
                launch {
                    clock.animateTo(WORDS_END, tween((WORDS_END - clock.value).roundToInt().coerceAtLeast(1), easing = LinearEasing))
                }
                width.animateTo(1f, tween(OPEN_MS, easing = EMPHASIZED_DECELERATE))
            } else {
                launch { keep.animateTo(0f, tween(WORDS_OUT_MS, easing = EMPHASIZED_ACCELERATE)) }
                width.animateTo(0f, tween(CLOSE_MS - CLOSE_DELAY, CLOSE_DELAY, STANDARD))
                clock.snapTo(0f)
            }
        }
    }
}

private const val OPEN_MS = 280
private const val CLOSE_MS = 200
/** The collapsed rail going out past the screen's left edge as Ajustes comes (accelerating away), and coming back. */
private const val TUCK_OUT_MS = 200
private const val TUCK_IN_MS = 280
/** Closing, how long the width waits for the words to start going. */
private const val CLOSE_DELAY = 40
private const val WORDS_DELAY = 40f
private const val WORDS_MS = 180f
private const val WORDS_OUT_MS = 100
private const val STAGGER = 20f
/** The farthest an item's words wait: eight items' stagger. */
private const val STAGGER_MAX = 8
private const val WORDS_END = WORDS_DELAY + STAGGER * STAGGER_MAX + WORDS_MS
private const val LESS_MS = 120
private const val WORDS_SLIDE = 12
/** How far open the rail is when its glass shows whole. */
private const val SLAB_IN = .5f
/** The longest the folding rail waits for the screen opened to take the focus, before it gives it back as Right does. */
private const val FOLD_WAIT_MS = 1_500L
/** Material's emphasized curves: a fast start easing long into place, and its mirror for leaving. */
private val EMPHASIZED_DECELERATE = CubicBezierEasing(.05f, .7f, .1f, 1f)
private val EMPHASIZED_ACCELERATE = CubicBezierEasing(.3f, 0f, .8f, .15f)
/** Material's standard curve: the folding width, which stays on screen, so it eases into place rather than leaving fast. */
private val STANDARD = CubicBezierEasing(.2f, 0f, 0f, 1f)
/** The items' words (Type's rail role). */
private val WORD = Type.railWord
/** An item at rest: white at 60 %, one of the light rule's whites (Ink), its rule and its edge hairlines of white. */
private val REST_INK = Ink.mid
private val RULE_INK = Ink.rule
private val RAIL_EDGE = Ink.edge
