package com.nocte.tv.ui.look

import android.content.Context
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.pow

/**
 * Menos animaciones (Ajustes › Inicio, Kodyfin's): the moves that only decorate become plain fades. No zoom or rise on
 * focus (cards, buttons, keys, rows of Ajustes, faces), a card's focus then drawn as a ring, dialogs and Leer más without
 * their scale, and the player's Saltar intro, next episode and end panel without their rise. Inicio's shelves go to their
 * place at once, from row to row and along a row (look.md, rule 9: moves become fades or instant); other pages still
 * scroll, and the player's side panels still slide with its work. Inicio's atmosphere (AtmosphereLayer) goes off, whatever
 * Ajustes › Pantalla y aspecto's Ambiente says.
 */
object Motion {
    private const val FILE = "motion"
    private const val LESS = "less"

    /** Menos animaciones is on. Read where it is drawn (a layer's block), so a change shows at once. */
    var less by mutableStateOf(false)
        private set

    fun load(context: Context) {
        less = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(LESS, false)
    }

    fun set(context: Context, on: Boolean) {
        less = on
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(LESS, on).apply()
    }

    /** A focus zoom of [by] (.08 a card's), none with Menos animaciones. */
    fun zoom(by: Float): Float = if (less) 0f else by

    /** A move that only decorates (a card's rise, its picture's parallax): 1, or 0 with Menos animaciones. */
    val moves: Float get() = if (less) 0f else 1f

    /**
     * The app's one set of motions (look.md, rule 9), so the same kind of change feels the same on every screen:
     * - a focus, 160 ms ([Cinema.FOCUS_MS]), and a fade, [FADE_MS], both decelerating ([Decelerate], Vesper Home's);
     * - what opens, a page or a panel, a fade of [PAGE_IN_MS] over what showed, coming from [NEAR] nearer the room and landing
     *   in its place in [LAND_MS]; going, [PAGE_OUT_MS], it lifts off again ([Arrival], [Settling]); a part come late fades in
     *   where it stands ([appear]);
     * - a move of the screen (a page down to its next part, a grid to a letter), [GLIDE_MS] along [Glide], at once with
     *   Menos animaciones ([glide]);
     * - a list, a row, a grid or Inicio's shelves following the focus, a spring settled in about [FOLLOW_MS] that each
     *   press takes on ([follow]).
     * The zooms with the focus (the premium sketch's): a card or a round pill [ZOOM_CARD], a button, chip or key
     * [ZOOM_PILL], a row [ZOOM_ROW].
     */
    const val FADE_MS = 240
    const val PAGE_IN_MS = 220
    const val PAGE_OUT_MS = 140
    /** The desktop giving way to its rows, and back ([DeskPass]). */
    const val SCENE_MS = 320
    /**
     * What opens out of a piece of the screen, a widget's card ([CardWay]) or an app ([Opens]), and what goes back into it: one curve
     * for both ([Grow]), long enough to be followed and never felt as a jump.
     */
    const val GROW_MS = 440
    const val DRAW_IN_MS = 360
    /** A piece carried to its next place, and those in its way making room ([Carries]). */
    const val MOVE_MS = 180
    const val GLIDE_MS = 260
    /** The artwork changing under a screen (HeroBackdrop): a crossfade a little longer than a fade, the glass following. */
    const val ART_MS = 300
    /** How much larger what opens is as it starts to come, and how long it takes to land: its fade is whole before. */
    const val NEAR = .03f
    const val LAND_MS = 320

    /** Android's DecelerateInterpolator: a focus and a fade. */
    val Decelerate = Easing { 1f - (1f - it) * (1f - it) }

    /** A move's ease: fast away, settling softly (Inicio's shelves). */
    val Glide = Easing { 1f - (1f - it).pow(3) }

    /** From a piece to nearly the whole screen, and back: it sets off softly, and most of its time is its landing. */
    val Grow: Easing = CubicBezierEasing(.3f, 0f, .1f, 1f)

    /** A fade in or out: [FADE_MS], decelerating. Fades stay with Menos animaciones. */
    fun <T> fade(ms: Int = FADE_MS): FiniteAnimationSpec<T> = tween(ms, easing = Decelerate)

    /** A move of the screen: [GLIDE_MS] along [Glide]; at once with Menos animaciones. */
    fun <T> glide(ms: Int = GLIDE_MS): FiniteAnimationSpec<T> = if (less) snap() else tween(ms, easing = Glide)

    /**
     * What moves by itself with the music (the lyrics' next line): slower than a press's move, starting as softly as it
     * settles, since no key asked for it; at once with Menos animaciones.
     */
    const val TURN_MS = 480
    fun <T> turn(): FiniteAnimationSpec<T> = if (less) snap() else tween(TURN_MS, easing = Turn)
    private val Turn = CubicBezierEasing(.4f, 0f, .2f, 1f)

    /**
     * Material 3 Expressive's spring without bounce (the roadmap's, 28 December 2026), critically damped and settled in
     * about [ms]: a focus that turns back halfway keeps its speed, and nothing overshoots.
     */
    fun <T> settle(ms: Int): SpringSpec<T> {
        val pace = SETTLE_SPAN * 1000f / ms
        return spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = pace * pace)
    }

    /**
     * Every list, row and grid following the focus (Follow.kt's pivots; the household's «saltitos» and «por trozos», 29
     * December 2026): a spring without bounce settled in about [FOLLOW_MS] ([FollowSpring]), which a press while it moves
     * takes on from where it is, at its speed, never faster than it can stop at the new place from, so a key pressed
     * quickly or held glides evenly, never overshoots and never stops dead. At once with Menos animaciones.
     */
    fun follow(): AnimationSpec<Float> = if (less) snap() else FOLLOW

    /**
     * How long a follow takes to settle: a press's alone a little longer than a move of the screen, its tail soft. Measured
     * on the bench (sim and trace, 29 December 2026): at 360 a key held towards a row's start left the focus behind the
     * screen's edge; at 260 and under each press set off as a kick again; 300 keeps a held key's glide within twice its
     * slowest along a press, the focus in sight.
     */
    const val FOLLOW_MS = 300

    private val FOLLOW = FollowSpring(SETTLE_SPAN * 1000f / FOLLOW_MS)

    /** How many of its own time units a critically damped spring takes to come within 1 % ((1 + x) e^-x = .01). */
    private const val SETTLE_SPAN = 6.64f
}
