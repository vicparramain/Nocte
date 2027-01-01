package com.nocte.tv.ui

import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.SystemClock
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.nocte.tv.keyboard.KeyboardSwitch
import com.nocte.tv.keys.HomeSwitch
import com.nocte.tv.keys.MicSwitch
import com.nocte.tv.system.TvShell
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android's own pages the household reaches for, by the actions this TV's settings answer. As Android's home
 * Nocte stands in for Google TV's settings panel (hold Home), which only launcherx answers (docs/launcher.md); in
 * the shared Nocte, beside Google TV's own, they reach the TV's settings without leaving Nocte (Energía among them: when the
 * TV sleeps, which the shared Nocte may not write itself).
 * The Streamer answers no standard action for Bluetooth, the display alone or the screensaver (checked on the
 * TV, 8 December 2026): the remotes' pairing and Energía take Google TV's own, and Pantalla y sonido is one page
 * there. A page this device does not answer is left out, and the remotes' pairing on a TV with no Bluetooth. Each opens in Nocte's own task, so Back there comes
 * back here: in a task of its own it joined Android's settings as they were last left (Back from Red e
 * Internet went to Todas las aplicaciones, on the TV), and as Android's home, Home clears it.
 */
internal object SystemPages {
    /** Google TV's pairing of a remote or an accessory (its settings' AddAccessoryActivity). */
    const val CONNECT_INPUT = "com.google.android.intent.action.CONNECT_INPUT"
    /** Google TV's Energía: when the TV goes to sleep. */
    const val ENERGY_MODES = "com.google.android.tv.settings.energymodes"

    /** [bluetooth]: a page of nothing else, which a TV without it does not have ready (Android 9's closes as it opens). */
    class Page(val label: Int, val actions: List<String>, val bluetooth: Boolean = false)

    val PAGES = listOf(
        Page(R.string.android_network, listOf(Settings.ACTION_WIFI_SETTINGS)),
        Page(R.string.android_display_sound, listOf(Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_DISPLAY_SETTINGS)),
        Page(R.string.android_remotes, listOf(CONNECT_INPUT, Settings.ACTION_BLUETOOTH_SETTINGS), bluetooth = true),
        Page(R.string.android_energy, listOf(ENERGY_MODES)),
        Page(R.string.android_apps, listOf(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)),
        Page(R.string.android_date, listOf(Settings.ACTION_DATE_SETTINGS)),
        Page(R.string.android_about, listOf(Settings.ACTION_DEVICE_INFO_SETTINGS)),
        Page(R.string.android_all, listOf(Settings.ACTION_SETTINGS)),
    )

    /** The page's first action this device answers, else null. */
    fun intent(context: Context, page: Page): Intent? =
        if (page.bluetooth && context.getSystemService(BluetoothManager::class.java)?.adapter == null) null
        else page.actions.asSequence()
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
    /** Where the TV switches on what its Home button opens ([HomeSwitch]): the shared Nocte's. */
    var homeButton: Intent? = null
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
        PagesKept.homeButton = HomeSwitch.page(app)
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
 * (Edition.HOME): its pages alone. Last Esta tele: what it is, its room, and in NocteOS Reiniciar la tele, asked once more.
 */
@Composable
internal fun AndroidPanel(first: FocusRequester, onAsk: (Asking) -> Unit) {
    val context = LocalContext.current
    val pages = PagesKept.pages.orEmpty()
    // Cast's keeper as it stands, read at once (the record and the packages), then followed
    if (Edition.HOME) remember { CastKeeper.peek(context) }
    val cast = if (Edition.HOME) CastKeeper.view.collectAsState().value else null
    val castShown = cast != null && cast.phase != CastWatch.Phase.HIDDEN
    PaneList {
        if (cast != null && castShown) CastSettings(cast, first)
        val writes = Edition.HOME && remember { KeyboardSwitch.may(context) }
        val hears = Edition.HOME && remember { MicSwitch.may(context) }
        if (writes) {
            var own by remember { mutableStateOf(KeyboardSwitch.on(context)) }
            val scope = rememberCoroutineScope()
            PaneSection(stringResource(R.string.settings_keyboard), first = !castShown)
            SwitchSetting(stringResource(R.string.keyboard_own), own, stringResource(R.string.keyboard_own_note),
                if (!castShown) Modifier.focusRequester(first) else Modifier) {
                // As asked at once, and as Android left it a moment after
                own = !own
                scope.launch { own = withContext(Dispatchers.IO) { KeyboardSwitch.set(context, own) } }
            }
        }
        if (hears) {
            var own by remember { mutableStateOf(MicSwitch.on(context)) }
            val scope = rememberCoroutineScope()
            PaneSection(stringResource(R.string.settings_mic), first = !castShown && !writes)
            SwitchSetting(stringResource(R.string.mic_own), own, stringResource(R.string.mic_own_note),
                if (!castShown && !writes) Modifier.focusRequester(first) else Modifier) {
                own = !own
                scope.launch { own = withContext(Dispatchers.IO) { MicSwitch.set(context, own) } }
            }
        }
        val homeButton = if (Edition.HOME_BUTTON) PagesKept.homeButton else null
        if (homeButton != null) {
            val own by HomeSwitch.on.collectAsState()
            PaneSection(stringResource(R.string.settings_mic), first = true)
            SwitchSetting(stringResource(R.string.home_button), own,
                stringResource(if (own) R.string.home_button_held else R.string.home_button_how), Modifier.focusRequester(first)) {
                // Android alone switches it on: its page, whose Back comes back here
                if (own) HomeSwitch.leave()
                else runCatching { SystemPages.open(context, homeButton) }
                    .onFailure { Out.i("ajustes: Accesibilidad did not open (${it.javaClass.simpleName})") }
            }
        }
        val top = !castShown && !writes && !hears && homeButton == null
        PaneSection(stringResource(R.string.settings_android_pages), first = top)
        pages.forEachIndexed { index, (page, intent) ->
            ValueSetting(stringResource(page.label), null, null,
                if (index == 0 && top) Modifier.focusRequester(first) else Modifier, chevron = true) {
                runCatching { SystemPages.open(context, intent) }
                    .onFailure { Out.i("ajustes: Android's page did not open (${it.javaClass.simpleName})") }
            }
        }
        ThisTv(onAsk)
    }
}

/** Esta tele: its model with its Android, the room left in it, and its restart where Nocte may ([TvShell]). */
@Composable
private fun ThisTv(onAsk: (Asking) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    PaneSection(stringResource(R.string.settings_this_tv))
    ValueSetting(Build.MODEL, stringResource(R.string.tv_android, Build.VERSION.RELEASE), null)
    val room by produceState<Pair<Long, Long>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { StatFs(Environment.getDataDirectory().path).run { availableBytes to totalBytes } }.getOrNull() }
    }
    ValueSetting(stringResource(R.string.tv_room), room?.let { (left, whole) ->
        stringResource(R.string.tv_room_of, Formatter.formatShortFileSize(context, left), Formatter.formatShortFileSize(context, whole))
    }, null)
    if (remember { TvShell.ready(context) }) {
        val from = remember { FocusRequester() }
        ValueSetting(stringResource(R.string.tv_restart), null, stringResource(R.string.tv_restart_note), Modifier.focusRequester(from), danger = true) {
            onAsk(Asking(context.getString(R.string.tv_restart), context.getString(R.string.tv_restart_ask), null,
                listOf(context.getString(R.string.tv_restart_now), context.getString(R.string.tv_restart_not)), chosen = -1,
                pick = { if (it == 0) scope.launch { TvShell.restart(context) } }, from = from, takesAway = 0))
        }
    }
}
