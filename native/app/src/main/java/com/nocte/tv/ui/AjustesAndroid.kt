package com.nocte.tv.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.SystemClock
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.apps.CastKeeper
import com.nocte.tv.apps.CastWatch
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android's own pages the household reaches for, by the actions this TV's settings answer. As Android's home
 * Nocte stands in for Google TV's settings panel (hold Home), which only launcherx answers (docs/launcher.md); in
 * the shared Nocte, beside Google TV's own, they reach the TV's settings without leaving Nocte (Energía among them: when the
 * TV sleeps, which the shared Nocte may not write itself).
 * The Streamer answers no standard action for Bluetooth, the display alone or the screensaver (checked on the
 * TV, 8 December 2026): the remotes' pairing and Energía take Google TV's own, and Pantalla y sonido is one page
 * there. A page this device does not answer is left out. Each opens in Nocte's own task, so Back there comes
 * back here: in a task of its own it joined Android's settings as they were last left (Back from Red e
 * Internet went to Todas las aplicaciones, on the TV), and as Android's home, Home clears it.
 */
internal object SystemPages {
    /** Google TV's pairing of a remote or an accessory (its settings' AddAccessoryActivity). */
    const val CONNECT_INPUT = "com.google.android.intent.action.CONNECT_INPUT"
    /** Google TV's Energía: when the TV goes to sleep. */
    const val ENERGY_MODES = "com.google.android.tv.settings.energymodes"

    class Page(val label: Int, val actions: List<String>)

    val PAGES = listOf(
        Page(R.string.android_network, listOf(Settings.ACTION_WIFI_SETTINGS)),
        Page(R.string.android_display_sound, listOf(Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_DISPLAY_SETTINGS)),
        Page(R.string.android_remotes, listOf(CONNECT_INPUT, Settings.ACTION_BLUETOOTH_SETTINGS)),
        Page(R.string.android_energy, listOf(ENERGY_MODES)),
        Page(R.string.android_apps, listOf(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)),
        Page(R.string.android_date, listOf(Settings.ACTION_DATE_SETTINGS)),
        Page(R.string.android_about, listOf(Settings.ACTION_DEVICE_INFO_SETTINGS)),
        Page(R.string.android_all, listOf(Settings.ACTION_SETTINGS)),
    )

    /** The page's first action this device answers, else null. */
    fun intent(context: Context, page: Page): Intent? = page.actions.asSequence()
        .map { Intent(it) }
        .firstOrNull { context.packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) != null }

    /** Opens [intent] over Nocte, in its task when [context] leads to the activity (a task of its own else). */
    fun open(context: Context, intent: Intent) {
        var at: Context? = context
        while (at is ContextWrapper && at !is Activity) at = at.baseContext
        if (at is Activity) at.startActivity(intent)
        else context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Android's pages this TV answers, read once as Ajustes first opens: they stay as they are while Nocte runs. */
private object PagesKept {
    var pages by mutableStateOf<List<Pair<SystemPages.Page, Intent>>?>(null)
}

/**
 * Reads which of Android's pages this TV answers, off the main thread: each page asks Android's package manager, and asked
 * as the pane was composed they stopped the TV, a pane composed ahead a piece at a time (AheadHost) cannot pause inside them.
 */
internal suspend fun prefetchAndroidPages(context: Context) {
    if (PagesKept.pages != null) return
    val app = context.applicationContext
    PagesKept.pages = withContext(Dispatchers.IO) {
        val started = SystemClock.uptimeMillis()
        SystemPages.PAGES.mapNotNull { page -> SystemPages.intent(app, page)?.let { page to it } }.also {
            Out.i("ajustes: ${it.size} of Android's ${SystemPages.PAGES.size} pages answer (${SystemClock.uptimeMillis() - started} ms)")
        }
    }
}

/** Whether Ajustes de Android has what it shows: Ajustes shows the section only then, whole. */
internal fun androidReady(): Boolean = PagesKept.pages != null

/**
 * Ajustes de Android as Vesper Home's pane: Chromecast first while Nocte is Android's home (AjustesCast.kt), then a row for
 * each of Android's pages, which OK opens; Back there comes back here. The shared Nocte, never the TV's home, has no Cast's keeper
 * (Edition.HOME): its pages alone.
 */
@Composable
internal fun AndroidPanel(first: FocusRequester) {
    val context = LocalContext.current
    val pages = PagesKept.pages.orEmpty()
    // Cast's keeper as it stands, read at once (the record and the packages), then followed
    if (Edition.HOME) remember { CastKeeper.peek(context) }
    val cast = if (Edition.HOME) CastKeeper.view.collectAsState().value else null
    val castShown = cast != null && cast.phase != CastWatch.Phase.HIDDEN
    PaneList {
        if (cast != null && castShown) CastSettings(cast, first)
        PaneSection(stringResource(R.string.settings_android_pages), first = !castShown)
        pages.forEachIndexed { index, (page, intent) ->
            ValueSetting(stringResource(page.label), null, null,
                if (index == 0 && !castShown) Modifier.focusRequester(first) else Modifier, chevron = true) {
                runCatching { SystemPages.open(context, intent) }
                    .onFailure { Out.i("ajustes: Android's page did not open (${it.javaClass.simpleName})") }
            }
        }
    }
}
