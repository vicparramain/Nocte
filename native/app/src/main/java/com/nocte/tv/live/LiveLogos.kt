package com.nocte.tv.live

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.URLEncoder

/**
 * Each channel's own logo (docs/live-tv.md §7; the household, 29 December 2026: «Apenas ningún canal lleva logo»).
 * - **Where from.** The catalog's channels (the broadcasters', the apps', La Séptima's) from dobleM's picons on GitHub, the
 *   icons dobleM's guide names for them (Directo reads that guide already, and GitHub serves Samsung's mirror too); Mediaset
 *   Infinity's own channels from Mediaset's image service, where dobleM's guide takes theirs. Pluto's, Samsung's and
 *   Rakuten's come in their own line-ups. TDTChannels' guide names no logo; its list names Facebook's and Twitter's
 *   profile pictures, one for several channels: never asked for.
 * - **When.** The live keeper's pass fetches each new logo once, through Coil (its disk cache keeps it for the marks),
 *   eight at a time, at once while Directo or the guide is open, and measures it ([LogoMeasure]); the lineup's file keeps
 *   what it measured ([LogoPlate]). A mark draws a logo only once it is measured, so no mark asks for one as it is drawn;
 *   one that cannot be had leaves the channel its monogram, and is asked for again at the next lineup.
 */
object LiveLogos {
    /** dobleM's picons (github.com/davidmuma/picons_dobleM, its icon folder), by their names there. */
    private const val PICONS = "https://raw.githubusercontent.com/davidmuma/picons_dobleM/master/icon/"
    /** Mediaset's image service, at the size its pages ask (174 across), by the asset dobleM's guide names. */
    private const val MEDIASET = "https://img-prod-api2.mediasetplay.mediaset.it/api/images/by/v5/esp/"

    /** A picon's address by its name in dobleM's set ("La 1", "Cuéntame"). */
    fun picon(name: String): String = PICONS + URLEncoder.encode(name, "UTF-8").replace("+", "%20") + ".png"

    private fun mediaset(asset: String): String = "$MEDIASET$asset/single/87/87@2"

    /**
     * The catalog's channels' logos, by key (LiveCatalog's). None for 3Cat Anime (no picon has it: its monogram) nor for
     * Plex's door (its app's own icon is its mark). Cuéntame's picon is the set's own: the one dobleM's guide names for
     * it is missing there (29 December 2026).
     */
    val CATALOG: Map<String, String> = mapOf(
        "tdt:la1" to picon("La 1"), "tdt:la2" to picon("La 2"), "tdt:trece" to picon("TRECE"), "tdt:24h" to picon("24 Horas"),
        "tdt:3catinfo" to picon("3CatInfo"), "tdt:tv3" to picon("TV3"), "tdt:33" to picon("El 33 Catalunya"),
        "tdt:apunt" to picon("À Punt"), "tdt:canalsur" to picon("Canal Sur Andalucía"), "tdt:etb1" to picon("etb1"),
        "tdt:etb2" to picon("etb2"), "tdt:tvg" to picon("TVG"), "tdt:tvg2" to picon("TVG2"), "tdt:clan" to picon("Clan"),
        "tdt:sx3" to picon("SX3"), "tdt:teledeporte" to picon("Teledeporte"), "tdt:esport3" to picon("Esport 3"),
        "tdt:cuentame" to picon("Cuéntame"), "tdt:lapromesa" to picon("La Promesa"), "tdt:somoscine" to picon("Somos Cine"),
        "tdt:rtvecocina" to picon("Cocina"), "tdt:larevuelta" to picon("La Revuelta"),
        "tdt:conciertosr3" to picon("Los Conciertos de Radio 3"),
        "app:antena3" to picon("Antena 3"), "app:telecinco" to picon("Telecinco"), "app:lasexta" to picon("La Sexta"),
        "app:cuatro" to picon("Cuatro"), "app:telemadrid" to picon("Telemadrid"), "app:aragontv" to picon("Aragón TV"),
        "app:neox" to picon("Neox"), "app:nova" to picon("Nova"), "app:atreseries" to picon("Atreseries"),
        "app:fdf" to picon("Factoría de Ficción"), "app:boing" to picon("Boing"), "app:mega" to picon("Mega"),
        "app:divinity" to picon("Divinity"), "app:energy" to picon("Energy"), "app:bemad" to picon("Be Mad"),
        "app:infinitycomedia" to mediaset("bym%3A6aa2c244aa532a25%2Foriginal%2FChannel-logo_Infinity-Comedia.png"),
        "app:infinitycalle" to mediaset("bym%3A106dc47ba6d58327%2Foriginal%2FChannel-logo_Infinity-En-la-calle.png"),
        "app:infinityseries" to mediaset("bym%3A2a6a0b463b28a4e%2Foriginal%2FChannel-logo_Infinity-Top-Series.png"),
        "app:infinityviajes" to mediaset("bym%3A15c1e25baf8d6180%2Foriginal%2FChannel-logo_Infinity-Viajes.png"),
        "app:mtmad" to mediaset("bym%3A75919f702d9f6789%2Foriginal%2FChannel_logo-Mtmad.png"),
        "yt:laseptima" to picon("La Séptima"),
    )

    /** How many logos the pass fetches between two quiet moments: each is a few kilobytes. */
    private const val BATCH = 8

    /**
     * [channel] with its logo and what was measured of it: its source's logo, else the catalog's ([logos], by its key); its
     * plate where [plates] has one for that logo (none yet: no logo is drawn, the monogram is).
     */
    fun stamp(channel: Channel, plates: Map<String, LogoPlate>, logos: Map<String, String> = CATALOG): Channel {
        val logo = channel.logo ?: logos[channel.key]
        val plate = logo?.let { plates[it] }
        return if (logo == channel.logo && plate == channel.plate) channel else channel.copy(logo = logo, plate = plate)
    }

    /** Every logo a lineup's channels and the catalog's want measured. */
    fun wanted(lineup: Lineup, logos: Map<String, String> = CATALOG): Set<String> =
        (lineup.channels.mapNotNull { it.logo } + logos.values).toSet()

    /**
     * Of [urls], those Coil's disk cache no longer holds (emptied, or let go for newer pictures): a mark reads its logo
     * there alone (ui/ChannelLogo.kt), so the pass fetches these again. Reads the cache's files: off the main thread.
     */
    fun uncached(context: Context, urls: Collection<String>): Set<String> {
        val cache = SingletonImageLoader.get(context).diskCache ?: return emptySet()
        return urls.filterTo(HashSet()) { url ->
            val snapshot = cache.openSnapshot(url)
            snapshot?.close()
            snapshot == null
        }
    }

    /**
     * [urls] fetched through Coil, [BATCH] at a time and all of a batch at once, after [between] (the keeper's quiet
     * moment, none while a live screen waits for them), and measured: what each measured to, those that could not be had or
     * drew nothing left out; each batch handed to [measured] as it is done, so its marks draw then. Its disk cache keeps each
     * for the marks. (Until 29 December 2026 one after another, a quiet moment before each batch: a fresh install's 44 logos
     * took five minutes while the household watched.)
     */
    suspend fun measure(context: Context, urls: Collection<String>, between: suspend () -> Unit,
                        measured: (Map<String, LogoPlate>) -> Unit = {}): Map<String, LogoPlate> = coroutineScope {
        val loader = SingletonImageLoader.get(context)
        val out = HashMap<String, LogoPlate>()
        for (batch in urls.chunked(BATCH)) {
            between()
            val plates = batch.map { url -> async { url to plateOf(context, loader, url) } }.awaitAll()
                .mapNotNull { (url, plate) -> plate?.let { url to it } }.toMap()
            out.putAll(plates)
            if (plates.isNotEmpty()) measured(plates)
        }
        out
    }

    /** One logo fetched and measured; none where it cannot be had or draws nothing (its channel keeps its monogram). */
    private suspend fun plateOf(context: Context, loader: ImageLoader, url: String): LogoPlate? = try {
        // Small and in memory's place, its pixels read: the marks ask for theirs at their own size
        val request = ImageRequest.Builder(context).data(url).size(LogoMeasure.SIZE).allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED).build()
        (loader.execute(request) as? SuccessResult)?.image?.toBitmap()?.let { bitmap ->
            withContext(Dispatchers.Default) {
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                LogoMeasure.plate(pixels, bitmap.width, bitmap.height)
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
