package com.nocte.tv.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.ui.look.CardText
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import com.nocte.tv.ui.look.SettingCard
import com.nocte.tv.update.Failure
import com.nocte.tv.update.Phase
import com.nocte.tv.update.UpdateView
import com.nocte.tv.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Ajustes › Actualizaciones, in Nocte's group (update/Updater.kt): a card with the version installed and where the next
 * one stands; Buscar ahora, with the last look at its right; Instalar ahora while a version waits; Novedades de esta
 * versión, its notes again ([onNotes], with the row that asked); and the shared Nocte's «Instalar apps desconocidas»,
 * allowed or not, with how to allow it once (OK opens the TV's own page where it answers).
 */
@Composable
internal fun UpdatesPanel(first: FocusRequester, onNotes: (FocusRequester) -> Unit) {
    val context = LocalContext.current
    val bar = LocalSettingsBar.current
    val covered = LocalCovered.current
    val view by Updater.view.collectAsState()
    // Read as the pane opens, and again as the TV's own page gives Nocte back («Instalar apps desconocidas»)
    var reads by remember { mutableIntStateOf(0) }
    var resumed by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        var away = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> away = true
                Lifecycle.Event.ON_RESUME -> if (away) {
                    away = false
                    resumed++
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(covered, resumed) {
        if (covered) return@LaunchedEffect
        withContext(Dispatchers.IO) { Updater.refresh(context) }
        reads++
    }
    val mayInstall = remember(reads, view) { Updater.mayInstall(context) }
    val unknownPage = remember { unknownSourcesPage(context) }
    val notesRow = remember { FocusRequester() }
    val version = view.version
    PaneList {
        PaneSection(stringResource(R.string.updates_heading), first = true)
        SettingCard {
            CardText(stringResource(R.string.updates_installed, stringResource(R.string.brand_name), view.installed), stateLine(view),
                Modifier.weight(1f))
        }
        ValueSetting(stringResource(R.string.updates_check_now), checkedLine(context, view.checkedAt),
            stringResource(R.string.updates_check_help), Modifier.focusRequester(first)) {
            if (view.phase == Phase.OFF || view.phase == Phase.CHECKING || view.phase == Phase.DOWNLOADING) return@ValueSetting
            Updater.checkNow(context)
            bar.say(context.getString(R.string.updates_said_checking))
        }
        // It stays while it installs: the focus is on it, and would be on nothing as Android's question closed without the install
        if (version != null && (view.waiting || view.phase == Phase.INSTALLING)) {
            ValueSetting(stringResource(R.string.updates_install_now), stringResource(R.string.updates_installed,
                stringResource(R.string.brand_name), version),
                stringResource(if (Edition.OS) R.string.updates_install_help_os else R.string.updates_install_help)) {
                if (view.phase == Phase.INSTALLING) return@ValueSetting
                Updater.installNow(context)
                bar.say(context.getString(R.string.updates_said_installing, version))
            }
        }
        ValueSetting(stringResource(R.string.updates_notes), null,
            if (view.notes) stringResource(R.string.updates_notes_help, view.installed) else stringResource(R.string.updates_notes_none),
            Modifier.focusRequester(notesRow), chevron = view.notes, onClick = if (view.notes) ({ onNotes(notesRow) }) else null)
        if (!Edition.OS) {
            PaneSection(stringResource(if (Updater.alone) R.string.updates_unknown_heading else R.string.updates_unknown_heading_asked))
            ValueSetting(stringResource(R.string.updates_unknown),
                stringResource(if (mayInstall) R.string.updates_unknown_on else R.string.updates_unknown_off),
                stringResource(if (Updater.alone) R.string.updates_unknown_help else R.string.updates_unknown_help_asked), chevron = unknownPage != null,
                onClick = unknownPage?.let { page ->
                    {
                        runCatching { SystemPages.open(context, page) }
                            .onFailure { Out.i("ajustes: the unknown apps' page did not open (${it.javaClass.simpleName})") }
                    }
                })
        }
    }
}

/** Where the next version stands, as the card's line under the version installed. */
@Composable
private fun stateLine(view: UpdateView): String {
    val next = view.version.orEmpty()
    val failure = view.failure
    return when (view.phase) {
        Phase.OFF -> stringResource(R.string.updates_state_off)
        Phase.NEVER -> stringResource(R.string.updates_state_never)
        Phase.CURRENT -> stringResource(R.string.updates_state_current)
        Phase.CHECKING -> stringResource(R.string.updates_state_checking)
        Phase.DOWNLOADING -> view.progress?.let { stringResource(R.string.updates_state_downloading_at, next, it) }
            ?: stringResource(R.string.updates_state_downloading, next)
        Phase.READY -> listOfNotNull(
            stringResource(if (Edition.OS) R.string.updates_state_ready_os else R.string.updates_state_ready, next),
            failure?.let { failureLine(it, next) }).joinToString(" ")
        Phase.ASKING -> stringResource(R.string.updates_state_asking, next)
        Phase.PERMISSION -> stringResource(R.string.updates_state_permission, next)
        Phase.INSTALLING -> stringResource(R.string.updates_state_installing, next)
        Phase.FAILED -> failureLine(failure ?: Failure.NETWORK, next)
    }
}

@Composable
private fun failureLine(failure: Failure, version: String): String = when (failure) {
    Failure.NETWORK -> stringResource(R.string.updates_failed_network)
    Failure.NO_APK -> stringResource(R.string.updates_failed_no_apk, version)
    Failure.NO_SUM -> stringResource(R.string.updates_failed_no_sum, version)
    Failure.SHA -> stringResource(R.string.updates_failed_sha, version)
    Failure.SIGNATURE -> stringResource(R.string.updates_failed_signature, version)
    Failure.PACKAGE -> stringResource(R.string.updates_failed_package, version)
    Failure.SPACE -> stringResource(R.string.updates_failed_space, version)
    Failure.NO_WAY -> stringResource(R.string.updates_failed_no_way)
    Failure.INSTALL -> stringResource(R.string.updates_failed_install, version)
}

/** The last look: Hoy, 09:41; Ayer, 22:10; else its day; Nunca. */
@Composable
private fun checkedLine(context: Context, at: Long): String {
    if (at <= 0L) return stringResource(R.string.updates_checked_never)
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(at).atZone(zone)
    val clock = time.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    val today = LocalDate.now(zone)
    return when (time.toLocalDate()) {
        today -> stringResource(R.string.updates_checked_today, clock)
        today.minusDays(1) -> stringResource(R.string.updates_checked_yesterday, clock)
        else -> time.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(context.resources.configuration.locales[0]))
    }
}

/** The TV's own page for «Instalar apps desconocidas» of this app, where this TV answers it; else null. */
private fun unknownSourcesPage(context: Context): Intent? {
    if (Edition.OS) return null
    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
    return intent.takeIf { context.packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) != null }
}
