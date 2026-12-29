package com.nocte.tv.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.apps.InstalledApp
import com.nocte.tv.services.MyServices
import com.nocte.tv.services.ProviderLogos
import com.nocte.tv.services.Service
import com.nocte.tv.services.Services
import com.nocte.tv.tmdb.Tmdb
import com.nocte.tv.ui.look.BOARD_WIDTH
import com.nocte.tv.ui.look.ListRow
import com.nocte.tv.ui.look.PaneList
import com.nocte.tv.ui.look.PaneSection
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Toggle
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.helps
import com.nocte.tv.ui.look.night
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** An app installed this recently is "nueva". */
private const val NEW_FOR_MS = 7 * 86_400_000L
/** A service's logo, square, in its row (Vesper Home's row height, 66). */
private const val LOGO = 40
/** A logo's corners: an app's mark's, at its size. */
private const val LOGO_RADIUS = 10

/**
 * A service as its row shows it, read off the main thread with the TV's apps ([readServices]): the package of its app on the
 * TV, its own or one named as the service ([Services.packageOnTv]; none where it has none), that app, its logo's path in
 * TMDb's list and its picture, and its app's own icon where TMDb lists no provider of it (Mediaset Infinity).
 */
private class ServiceLine(val service: Service, val pkg: String?, val app: InstalledApp?, val logo: String?,
                          val picture: ImageBitmap?, val icon: ImageBitmap?) {
    /** What the row shows, its pictures' pixels aside: two readings alike show the same. */
    val shows: List<Any?> = listOf(service.key, pkg, app, logo, picture != null, icon != null)
}

/** What Mis servicios shows, read off the main thread: each service's line, those with their app on the TV first, and the logos kept. */
private class ServicesData(val lines: List<ServiceLine>, val logos: Map<Int, String>) {
    val shows: List<List<Any?>> = lines.map { it.shows }
}

/**
 * What Mis servicios read last, its logos' pictures with it: Ajustes reads it as it opens ([prefetchServices]) and shows the
 * section only once it is there, so its rows and logos come in the first frame, however often the focus passes it, in an
 * order that holds for the visit (the TV, 8 December 2026: «Mis servicios se sigue cargando mal, como un trozo de pantalla
 * hasta que está el resto»: the heading came at once, the rows after reading the TV's apps and their own fade, and each
 * logo as it loaded).
 */
private object ServicesKept {
    var data by mutableStateOf<ServicesData?>(null)
    /** How many are on, for the rail's count: counted as Ajustes opens and as a switch flips. */
    var on by mutableStateOf<Int?>(null)
}

/** How many services are on: their app on the TV and not switched off, or switched on. */
private fun countOn(data: ServicesData, choices: Map<String, Boolean>): Int =
    data.lines.count { line -> choices[line.service.key] ?: (line.pkg != null) }

/** The services on, for Ajustes' rail, once read. */
internal fun servicesOn(): Int? = ServicesKept.on

/**
 * Reads the TV's apps and each service's line, off the main thread: which app on the TV is the service's (by its name too,
 * matched here once: matched as the pane composed, twice over, every service by every app's name, it was the one piece of
 * the pane that could not be paused, 3 ms on the PC with 40 apps, about 100 ms on the TV, as the focus reached the section),
 * the logos' pictures ([kept]'s where the path is the same, so nothing is read again), and Mediaset Infinity's icon.
 * [logos]: TMDb's list as asked again; the one kept on the device when null.
 */
private suspend fun readServices(context: Context, logos: Map<Int, String>?, kept: ServicesData?): ServicesData =
    withContext(Dispatchers.IO) {
        val installed = AppCatalog.installed(context)
        val labels = installed.mapValues { it.value.label }
        val paths = logos ?: ProviderLogos.kept(context)
        val known = kept?.lines.orEmpty()
        val pictures = logoPictures(context, Services.ALL.mapNotNull { Services.logoOf(it, paths) }.distinct(),
            known.mapNotNull { line -> line.logo?.let { path -> line.picture?.let { path to it } } }.toMap())
        val lines = Services.ALL.map { service ->
            val pkg = Services.packageOnTv(service, labels)
            val logo = Services.logoOf(service, paths)
            // Its app's own mark where TMDb lists no provider of it: the one kept while its app is the same
            val icon = if (service.providers.isNotEmpty() || pkg == null) null else
                known.firstOrNull { it.service.key == service.key && it.pkg == pkg }?.icon ?: AppCatalog.icon(context, pkg, ICON_PX)
            ServiceLine(service, pkg, pkg?.let { installed[it] }, logo, logo?.let { pictures[it] }, icon)
        }
        // The services with their app on the TV first, each part in Nocte's own order
        ServicesData(lines.filter { it.pkg != null } + lines.filter { it.pkg == null }, paths)
    }

/** An app's icon as a service's mark: 48 board pixels, twice that for a 4K picture. */
private const val ICON_PX = 96

/**
 * The services' logos as pictures by their [paths], [known]'s as they are, the others from Coil's caches (TMDb's the first
 * time), all asked at once.
 */
private suspend fun logoPictures(context: Context, paths: List<String>, known: Map<String, ImageBitmap>): Map<String, ImageBitmap> =
    coroutineScope {
        val loader = SingletonImageLoader.get(context)
        // Twice the size they are drawn at on the TV's 1080p, so the focused row's growth keeps them sharp
        val side = (2 * LOGO * context.resources.displayMetrics.widthPixels / BOARD_WIDTH).roundToInt()
        paths.map { path ->
            async {
                known[path]?.let { return@async path to it }
                val request = ImageRequest.Builder(context).data(Services.logoUrl(path)).size(side).build()
                (loader.execute(request) as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()?.let { path to it }
            }
        }.awaitAll().filterNotNull().toMap()
    }

/**
 * Mis servicios read ahead, as Ajustes opens: the TV's apps and the logos' pictures; then TMDb's logos, asked again only once
 * those kept are a month old, their pictures read before they show.
 */
internal suspend fun prefetchServices(context: Context) {
    keep(context, readServices(context, null, ServicesKept.data))
    val app = NocteApp.of(context)
    val tmdb = app.server()?.config?.tmdbKey?.let { Tmdb(app.http, it) }
    val logos = ProviderLogos.fresh(context, tmdb)
    val kept = ServicesKept.data ?: return
    if (kept.logos != logos) keep(context, readServices(context, logos, kept))
}

/**
 * [read] kept for Ajustes, unless it shows what the one kept shows. Kept anew at each opening, as it was until 29 December
 * 2026, a pane composed with the one before was composed again whole, in one frame (its 532 composables: 2.5 to 5 ms on the
 * PC, about 85 to 170 ms on the TV), stopping what moved as Ajustes opened on Mis servicios, now and then.
 */
private fun keep(context: Context, read: ServicesData) {
    val kept = ServicesKept.data
    val data = if (kept != null && kept.shows == read.shows) kept else read
    ServicesKept.data = data
    ServicesKept.on = countOn(data, MyServices(context).choices())
}

/** Whether Mis servicios has what it shows: Ajustes shows the section only then, whole. */
internal fun servicesReady(): Boolean = ServicesKept.data != null

/**
 * The words every row of Mis servicios shares, read once for its pane: where its app is, and the keys. Equal words are
 * equal, so a pane composed again (a switch flipped) composes again only the rows that changed.
 */
private data class ServiceWords(val app: String, val appNew: String, val noApp: String, val hint: String)

/**
 * Mis servicios as Vesper Home's pane: every service Nocte knows, each a row with TMDb's logo, its name, whether its app is
 * on the TV and its switch, on by itself while its app is there; Mostrar alquiler y compra; JustWatch credited at the
 * list's foot. OK flips a switch, and the device keeps it ([MyServices]). The services with their app on the TV come first,
 * the order fixed for the visit so nothing moves under the focus. [first] takes the focus as the section is entered. All
 * it shows was read with the TV's apps ([readServices]): composing it, it only lays its rows down.
 */
@Composable
fun ServicesPanel(first: FocusRequester) {
    val context = LocalContext.current
    val my = remember { MyServices(context) }
    // Read as Ajustes opened ([prefetchServices]): Ajustes shows the section once it is there
    val shown = ServicesKept.data ?: return
    // The switches as the device keeps them, read as the section shows (a switch flipped last time stays flipped)
    var choices by remember { mutableStateOf(my.choices()) }
    var rentals by remember { mutableStateOf(my.rentals) }
    val now = remember { System.currentTimeMillis() }
    val on = countOn(shown, choices)
    LaunchedEffect(on) { ServicesKept.on = on }
    val words = ServiceWords(stringResource(R.string.service_app), stringResource(R.string.service_app_new),
        stringResource(R.string.service_no_app), stringResource(R.string.settings_hint_switch))
    val source = stringResource(R.string.services_source)
    PaneList {
        PaneSection(stringResource(R.string.settings_services_heading), pluralStringResource(R.plurals.settings_services_on, on, on),
            first = true)
        shown.lines.forEachIndexed { index, line ->
            val chosen = choices[line.service.key] ?: (line.pkg != null)
            ServiceRow(line, chosen, fresh = line.app != null && now - line.app.installedAt in 0 until NEW_FOR_MS, words,
                modifier = if (index == 0) Modifier.focusRequester(first) else Modifier) {
                my.choose(line.service.key, !chosen)
                choices = choices + (line.service.key to !chosen)
            }
        }
        PaneSection(stringResource(R.string.settings_rentals_heading))
        SwitchSetting(stringResource(R.string.services_rentals), rentals, helpOf(stringResource(R.string.services_rentals_note), source)) {
            rentals = !rentals
            my.rentals = rentals
        }
        // Where each title is, credited where the list ends (CLAUDE.md: JustWatch credited)
        BasicText(source, Modifier.padding(start = Space.S16.dp, top = Space.S20.dp), style = Type.note,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A service on the kit's row ([ListRow]): its logo and its name; at its right whether its app is on the TV, and its
 * switch ([Toggle]).
 * One TMDb lists no provider of (its app's own mark) says that only its live channels come to Nocte.
 */
@Composable
private fun ServiceRow(line: ServiceLine, on: Boolean, fresh: Boolean, words: ServiceWords, modifier: Modifier, onClick: () -> Unit) {
    val service = line.service
    val where = when {
        line.app == null -> words.noApp
        fresh -> words.appNew
        else -> words.app
    }.let { if (service.providers.isEmpty()) stringResource(R.string.service_channels_only, it) else it }
    // Off, with titles to find: what OK does, in the bar
    val help = if (!on && service.providers.isNotEmpty()) stringResource(R.string.service_turn_on, where) else null
    // Where its app is, then its switch (the household, 29 December 2026: «me gustaba tener switches visuales»)
    ListRow(service.name, onClick, modifier.helps(help, words.hint), leading = { ServiceLogo(service, line.picture, line.icon) }) { p ->
        RowValue(where, p)
        Toggle(on)
    }
}

/**
 * The service's mark from TMDb (40, rounded, a hairline round it), its picture read with the section's data so it shows in
 * the row's first frame; its app's own icon where TMDb has no logo of it (Mediaset Infinity); its initial where neither
 * could be had.
 */
@Composable
private fun ServiceLogo(service: Service, logo: ImageBitmap?, icon: ImageBitmap? = null) {
    val shape = RoundedCornerShape(LOGO_RADIUS.dp)
    Box(Modifier.size(LOGO.dp).clip(shape).night(round = false, corner = LOGO_RADIUS.dp),
        contentAlignment = Alignment.Center) {
        if (logo != null) {
            Image(logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(LOGO.dp))
        } else if (icon != null) {
            Image(icon, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(LOGO.dp))
        } else {
            BasicText(service.name.take(1).uppercase(), style = Type.initials(20).copy(textAlign = TextAlign.Center))
        }
    }
}
