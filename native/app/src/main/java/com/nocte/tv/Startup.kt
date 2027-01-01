package com.nocte.tv

import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.window.SplashScreenView
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import com.nocte.tv.ui.look.Opening

/**
 * Nocte's start. Android's splash screen (Android 12's SplashScreen, res/values/themes.xml) draws the night's ground
 * (res/values/colors.xml's brand_night, the kit's Look.Night.cover), with Nocte's mark on it where Android draws a splash's
 * icon, its night moving aside from its light in 0.7 s (res/drawable/splash_mark.xml, native/docs/brand/marca.html);
 * Google TV draws none (the emulator, 29 December 2026), and Nocte draws its own over its window as it is made
 * (ui/look/Opening.kt). Inicio's first listing draws the same ground under its own
 * cover (ui/EntryCover.kt), the kit's loader in its middle: once Nocte's first frame is drawn and any light is out,
 * the splash fades into it in [FADE_MS] (Movimiento's limit), unseen, and the cover holds until Inicio's rows come
 * (ui/InicioWait.kt) and fades into them. A start as the TV's home,
 * which Android gives no splash (the TV's boot, 9 December 2026: Jellyfin's error on a dark ground), shows the window's
 * own ground until that first frame: the night's (themes.xml), the page's ground from then on. So does every start before
 * Android 12, which has no splash screen of its own (the shared Nocte). A start a bench asked for
 * (its intent names a screen) takes the splash away at once, so the bench's frames hold none of its fade.
 */
object Startup {
    const val FADE_MS = 300L

    /** When Nocte's activity came (uptime): Inicio's cover waits for Jellyfin from it (InicioWait's grace). */
    @Volatile
    private var began = 0L

    @Volatile
    private var coverTaken = false

    /** How long since Nocte's activity came. */
    fun sinceStart(): Long = if (began == 0L) 0L else SystemClock.uptimeMillis() - began

    /** Whether Inicio's listing takes Nocte's cover: the first of each activity alone, and none for a bench's start. */
    fun takeCover(): Boolean {
        if (coverTaken) return false
        coverTaken = true
        return true
    }

    /** Called from the activity's onCreate, before its content. */
    fun begin(activity: ComponentActivity, quick: Boolean) {
        began = SystemClock.uptimeMillis()
        coverTaken = quick
        // Noche before the first frame (themes.xml), the page's ground under everything after it: the player's bars
        // and whatever leaves a part of the window clear stay as they were
        val content = activity.findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                content.viewTreeObserver.removeOnPreDrawListener(this)
                activity.window.setBackgroundDrawableResource(R.color.ground)
                return true
            }
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) leaveSplash(activity, quick)
        if (!quick) Opening.begin(activity)
    }

    /**
     * The splash comes into Nocte's window once its first frame is drawn, over it: once its light has risen whole, it fades
     * into the cover, and goes.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun leaveSplash(activity: ComponentActivity, quick: Boolean) {
        activity.splashScreen.setOnExitAnimationListener { view: SplashScreenView ->
            if (view.iconView != null) Opening.whole()
            if (quick) {
                view.remove()
            } else {
                view.animate().alpha(0f).setStartDelay(stillRising(view)).setDuration(FADE_MS)
                    .withEndAction { view.remove() }.start()
            }
        }
    }

    /** How long the splash's light has yet to rise: none when Android tells no animation, never more than it lasts. */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun stillRising(view: SplashScreenView): Long {
        val start = view.iconAnimationStart ?: return 0L
        val length = view.iconAnimationDuration?.toMillis() ?: return 0L
        return (start.toEpochMilli() + length - System.currentTimeMillis()).coerceIn(0L, length)
    }
}
