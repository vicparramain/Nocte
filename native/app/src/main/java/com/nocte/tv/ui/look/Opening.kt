package com.nocte.tv.ui.look

import android.app.Activity
import android.content.Context
import android.graphics.drawable.Animatable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.R

/**
 * Nocte's opening (docs/brand/marca.html, «Arranque»; the household, 31 December 2026): on the night's ground, the night moves aside, the
 * light comes out at its edge and the name rises under it, while Inicio is made behind; then it gives way to the desktop. Android's
 * splash would draw the mark, and Google TV draws every app's without it, so Nocte draws its own over its window.
 * - Once for each time Nocte starts (the TV's boot, an update, the app opened after a while), never as Home comes back to it.
 * - It makes nobody wait: what it covers is being read meanwhile, and once that is there it goes as soon as its light is out
 *   ([RISE_MS]). Meanwhile its halo breathes: the desktop comes whole under it, never a piece at a time. Only a start that takes far too
 *   long shows, past [patience], what it waits for (EntryCover); with no network, much sooner.
 * - Android's own thread draws it (an animated vector), so the work of a start does not make it stumble.
 * - It has its sound ([OpeningSound]), and each its switch in Ajustes › Inicio. Switched off, and with Menos animaciones, the night alone
 *   stands there, silent, until the desktop is whole: it never comes a piece at a time.
 */
object Opening {
    /** The light out and the name whole (brand.py's opening.xml). */
    const val RISE_MS = 1_050L
    /** How long a start may hold it before it tells what it waits for (the household's takes from 5 to 8 s). */
    private const val LONG_MS = 9_000L
    /** The same with no network to wait for. */
    private const val ALONE_MS = 4_000L
    /** The same with nothing to look at but the night. */
    private const val BARE_MS = 700L
    /** Nothing asked it to go by then: it goes by itself. */
    private const val LAST_MS = 13_000L

    private const val FILE = "opening"
    private const val PICTURE = "picture"
    private const val SOUND = "sound"

    /** Whether Nocte starts with it: Ajustes' switch. */
    var on by mutableStateOf(true)
        private set

    private var shown = false
    private var cover: View? = null
    private var since = 0L
    /** The night alone, without its light. */
    private var bare = false

    /** How long it stands over a start that takes long, with a network ([online]) or without. */
    fun patience(online: Boolean): Long = if (bare) BARE_MS else if (online) LONG_MS else ALONE_MS

    /** It still covers the screen: what stands under it need not come in by itself. */
    var covers by mutableStateOf(false)
        private set

    fun load(context: Context) {
        val kept = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        on = kept.getBoolean(PICTURE, true)
        OpeningSound.on = kept.getBoolean(SOUND, true)
    }

    fun set(context: Context, on: Boolean) {
        this.on = on
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(PICTURE, on).apply()
    }

    fun setSound(context: Context, on: Boolean) {
        OpeningSound.on = on
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(SOUND, on).apply()
        OpeningSound.changed(context)
    }

    /** Over [activity]'s window, before its content is made. */
    fun begin(activity: Activity) {
        if (shown) return
        shown = true
        bare = !on || Motion.less
        val view = FrameLayout(activity)
        view.setBackgroundResource(R.color.brand_night)
        view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        (activity.window.decorView as? ViewGroup)?.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)) ?: return
        cover = view
        covers = true
        if (!bare) light(activity, view)
        view.postDelayed(::leave, LAST_MS)
    }

    /** The light and the name on [view], and their sound. */
    private fun light(activity: Activity, view: FrameLayout) {
        val mark = ImageView(activity)
        mark.setImageResource(R.drawable.opening)
        view.addView(mark, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        since = SystemClock.uptimeMillis()
        (mark.drawable as? Animatable)?.start()
        if (OpeningSound.on) {
            val picture = OpeningSound.read(activity)
            view.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    view.viewTreeObserver.removeOnPreDrawListener(this)
                    picture.offer(SystemClock.uptimeMillis())
                    return true
                }
            })
        }
    }

    /** Makes the window's [content]: at once, or once the opening has drawn its first frame, so that it is on the screen from the start. */
    fun before(content: () -> Unit) {
        cover?.post(content) ?: content()
    }

    /** Android drew the mark itself on its splash (no TV of Google's does): its light is out already. */
    fun whole() {
        (((cover as? ViewGroup)?.getChildAt(0) as? ImageView)?.drawable as? Animatable)?.stop()
        since = 0L
    }

    /** What it covers is there: it fades off it once its light is out. */
    fun leave() {
        val view = cover ?: return
        cover = null
        view.animate().alpha(0f).setStartDelay((since + RISE_MS - SystemClock.uptimeMillis()).coerceAtLeast(0L)).setDuration(Motion.ART_MS.toLong())
            .withStartAction { view.setLayerType(View.LAYER_TYPE_HARDWARE, null) }
            .withEndAction {
                (view.parent as? ViewGroup)?.removeView(view)
                covers = false
            }.start()
    }

    /** [activity]'s window goes, and what covered it with it. */
    fun drop(activity: Activity) {
        if (cover?.context !== activity) return
        cover = null
        covers = false
    }
}
