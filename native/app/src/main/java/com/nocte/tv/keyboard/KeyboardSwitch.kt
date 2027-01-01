package com.nocte.tv.keyboard

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.apps.SecureSettings
import com.nocte.tv.system.TvShell

/**
 * Whether the TV writes with Nocte's keyboard (Ajustes › Ajustes de Android). Android's shell switches it on ([TvShell]): since
 * Android 14 no app may read the list of the keyboards a TV has on (a SecurityException), and written without reading it the
 * others would go from it. The one before is kept, and comes back with the switch off, in Android's own setting. NocteOS's
 * alone, where it may do both: elsewhere the switch is not there. Closed by force (the computer's install, never an update alone:
 * the TV, 31 December 2026), Nocte loses its keyboard's place to another; [keep] gives it back where an update came with it.
 */
object KeyboardSwitch {
    private const val FILE = "keyboard"
    private const val BEFORE = "before"
    /** When Nocte was last updated, as its keyboard was last seen on. */
    private const val SEEN = "seen"

    private fun own(context: Context): String = ComponentName(context, NocteKeyboard::class.java).flattenToShortString()

    fun may(context: Context): Boolean = Edition.HOME && SecureSettings.mayWrite(context) && TvShell.ready(context)

    private fun used(context: Context): String? =
        runCatching { Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) }.getOrNull()

    fun on(context: Context): Boolean = used(context)?.let { SecureSettings.normal(it) == SecureSettings.normal(own(context)) } ?: false

    /** Switches it; what is so after. */
    suspend fun set(context: Context, on: Boolean): Boolean {
        if (!may(context) || on == on(context)) return on(context)
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val own = own(context)
        if (on) {
            prefs.edit().putString(BEFORE, used(context)).putLong(SEEN, updated(context)).apply()
            TvShell.does(context, "Nocte's keyboard", "ime enable $own && ime set $own")
        } else {
            prefs.edit().remove(SEEN).apply()
            val before = prefs.getString(BEFORE, null)
            val there = runCatching { context.getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.id } }.getOrDefault(emptyList())
            // No other keyboard on the TV: Nocte's stays, or nothing could be written at all
            val back = other(there, own, before) ?: before
            if (back != null) runCatching { Settings.Secure.putString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, back) }
                .onFailure { Out.w("keyboard: not switched (${it.javaClass.simpleName})") }
        }
        return on(context).also { Out.i("keyboard: ${if (it) "Nocte's" else "the TV's own"}") }
    }

    private fun updated(context: Context): Long = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)

    /** Nocte's keyboard is the TV's, whoever chose it (Android's settings too): what the next update takes, [keep] gives back. */
    fun seen(context: Context) {
        if (Edition.HOME && on(context)) context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putLong(SEEN, updated(context)).apply()
    }

    /** As Nocte starts: its keyboard on again where an update took it. */
    suspend fun keep(context: Context) {
        if (!may(context)) return
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val updated = updated(context)
        val seen = prefs.getLong(SEEN, 0L)
        when {
            on(context) -> if (seen != updated) seen(context)
            lost(seen, updated) -> set(context, true)
            seen != 0L -> prefs.edit().remove(SEEN).apply()
        }
    }

    /** Off now, last [seen] on: whether an update since then took it, and not the household, in Android's settings. Pure, tested. */
    fun lost(seen: Long, updated: Long): Boolean = seen != 0L && seen != updated

    /**
     * The keyboard to go back to among the [enabled] ones: the one [before], while it is still there, else the first that is not
     * [own]. Pure, tested.
     */
    fun other(enabled: List<String>, own: String, before: String?): String? {
        val there = enabled.filter { SecureSettings.normal(it) != SecureSettings.normal(own) }
        return there.firstOrNull { before != null && SecureSettings.normal(it) == SecureSettings.normal(before) } ?: there.firstOrNull()
    }
}
