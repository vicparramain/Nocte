package com.nocte.tv.player

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.subs.SubsError
import com.nocte.tv.subs.SubsPhase
import com.nocte.tv.subs.SubsRow
import com.nocte.tv.subs.SubsWhy
import com.nocte.tv.subs.SubtitleSearch
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelSection
import com.nocte.tv.ui.look.VideoPanelTitle
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.android.awaitFrame

/**
 * Buscar subtítulos in the panel's place (Audio y subtítulos' row): OpenSubtitles' files in Spanish and then English, each
 * language under its name, the files on the device first, then the most downloaded; each row the release's name and under it
 * how many downloaded it and what it is: for the deaf, only the parts in another language, machine-translated, translated
 * with AI, or on the TV already. OK downloads one and puts it on (its row chosen, «En pantalla»), and the page stays, so
 * another can be tried; Back goes back to the list, where it is among the subtitles. The video waits paused meanwhile.
 */
@Composable
internal fun ColumnScope.SubtitleSearchPage(playback: Playback) {
    val search = playback.openSubs
    val locale = LocalConfiguration.current.locales[0]
    val words = trackWords()
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { search.search() }
    VideoPanelTitle(stringResource(R.string.opensubs_title), note = subsNote(search, locale))
    val again = @Composable { modifier: Modifier ->
        VideoPanelRow(stringResource(R.string.opensubs_again), { search.search(again = true) }, modifier, icon = Icons.restart)
    }
    when (search.phase) {
        // Without a row to stand on the focus rests, and Back still goes back to the list
        SubsPhase.IDLE, SubsPhase.SEARCHING -> PanelWait(stringResource(R.string.opensubs_searching))
        SubsPhase.NONE -> PanelEmpty(stringResource(R.string.opensubs_none), stringResource(R.string.opensubs_none_note), Icons.subs)
        // Why is the page's line; under it, the way out
        SubsPhase.FAILED -> VideoPanelList { again(Modifier.focusRequester(first)) }
        SubsPhase.FOUND -> VideoPanelList {
            val rows = search.rows
            val byLanguage = rows.groupBy { it.result.language }
            var top = true
            for (language in SubtitleSearch.LANGUAGES) {
                val group = byLanguage[language] ?: continue
                VideoPanelSection(TrackRules.languageName(language, locale, words), first = top)
                top = false
                group.forEach { row ->
                    VideoPanelRow(row.result.release.ifEmpty { stringResource(R.string.opensubs_no_release) }, { search.pick(row) },
                        if (row === rows.first()) Modifier.focusRequester(first) else Modifier, line = rowNote(row, search, locale),
                        chosen = row.result.fileId == search.onScreen)
                }
            }
            // A search that failed shows the files on the device alone, and Buscar otra vez after them
            if (search.problem != null && search.problem?.why != SubsWhy.QUOTA) again(Modifier.padding(top = Space.S16.dp))
        }
    }
    // On the first row of what shows as it comes
    LaunchedEffect(search.phase) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/** The line under the page's title: why the last step failed, what is left of the day's downloads, or what the page does. */
@Composable
private fun subsNote(search: SubtitleSearch, locale: Locale): String {
    search.problem?.let { return subsWhy(it, locale) }
    search.remaining?.takeIf { it >= 0 }?.let { return pluralStringResource(R.plurals.opensubs_left, it, it) }
    return stringResource(R.string.opensubs_note)
}

/** Why OpenSubtitles did not give a list or a file, in the household's words. */
@Composable
private fun subsWhy(error: SubsError, locale: Locale): String = when (error.why) {
    SubsWhy.NETWORK -> stringResource(R.string.opensubs_why_network)
    SubsWhy.KEY -> stringResource(R.string.opensubs_why_key)
    SubsWhy.ACCOUNT -> stringResource(R.string.opensubs_why_account)
    SubsWhy.QUOTA -> error.resetUtc?.let { reset ->
        stringResource(R.string.opensubs_why_quota_until,
            DateTimeFormatter.ofPattern("HH:mm", locale).withZone(ZoneId.systemDefault()).format(reset))
    } ?: stringResource(R.string.opensubs_why_quota)
    SubsWhy.BUSY -> stringResource(R.string.opensubs_why_busy)
    SubsWhy.NOT_SENT -> stringResource(R.string.opensubs_why_dry_run)
    SubsWhy.FILE -> stringResource(R.string.opensubs_why_file)
    SubsWhy.NO_IDS -> stringResource(R.string.opensubs_why_ids)
    SubsWhy.REFUSED -> stringResource(R.string.opensubs_why_refused)
}

/** A file's line: what it is doing, or on the TV, how many downloaded it, and what it is; null when nothing says. */
@Composable
private fun rowNote(row: SubsRow, search: SubtitleSearch, locale: Locale): String? {
    val result = row.result
    if (search.fetching == result.fileId) return stringResource(R.string.opensubs_fetching)
    val parts = ArrayList<String>()
    when {
        result.fileId == search.onScreen -> parts += stringResource(R.string.opensubs_on_screen)
        row.kept -> parts += stringResource(R.string.opensubs_kept)
    }
    if (result.downloads > 0) {
        val count = result.downloads.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        parts += pluralStringResource(R.plurals.opensubs_downloads, count, NumberFormat.getIntegerInstance(locale).format(result.downloads))
    }
    if (result.hearingImpaired) parts += stringResource(R.string.opensubs_impaired)
    if (result.foreignPartsOnly) parts += stringResource(R.string.opensubs_foreign)
    if (result.machineTranslated) parts += stringResource(R.string.opensubs_machine)
    if (result.aiTranslated) parts += stringResource(R.string.opensubs_ai)
    return parts.joinToString(" · ").ifEmpty { null }
}
