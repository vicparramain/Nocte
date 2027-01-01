package com.nocte.tv.daily

import com.nocte.tv.jellyfin.Coming
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.services.Service
import com.nocte.tv.services.Services
import com.nocte.tv.tmdb.CareerCredit
import com.nocte.tv.tmdb.SeriesLook
import com.nocte.tv.tmdb.TmdbRef
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/** Something that begins on a service of theirs: its card with its day, and its id in the [library] where that has it too. */
data class Premiere(val coming: ComingCard, val library: UUID? = null)

/** The day's Próximos estrenos as kept, made for [keys] (the household's services): what begins on them, and the films to come to the cinemas. */
data class PremieresList(val day: Long, val keys: Set<String>, val services: List<Premiere>, val cinema: List<CareerCredit>)

/** They as the desktop's widget shows them, by day. */
data class PremieresShown(val services: List<Title> = emptyList(), val cinema: List<CareerCredit> = emptyList())

/**
 * Próximos estrenos (the household, 31 December 2026: a widget «que muestre próximos estrenos con fecha», as the library is not always
 * up to date): the seasons that begin on the household's services and the films that come to them, with their day, and the films that
 * come to the cinemas in Spain, [AHEAD_DAYS] ahead. Made once a day by [DailyKeeper] from TMDb, never as Inicio loads. Pure.
 *
 * A day is told only where it is the service's own: TMDb dates a series by the network it is made for, so a season of another
 * network's, which a service of theirs brings weeks later, says nothing.
 */
object Premieres {
    const val AHEAD_DAYS = 90L
    /** Pages of twenty series asked, the best known first; each one's next episode is asked apart. */
    const val PAGES = 3
    /** Films coming to a service asked for the service their release names. */
    const val FILMS = 20
    const val CINEMA = 24
    /** A list made this many days ago still shows while today's is not made yet. */
    const val KEEP_DAYS = 3L

    /** TMDb's networks that are a service itself: its series come out on it the day they come out. */
    val NETWORKS = mapOf(213 to "netflix", 1024 to "prime", 2739 to "disney", 49 to "max", 3186 to "max", 6783 to "max", 8304 to "max",
        2552 to "appletv", 4330 to "skyshowtime")
    /** Of those, the ones whose series another may have in Spain: only where TMDb says the service has them. */
    private val ONLY_SAID = setOf("skyshowtime")
    /** Services with a series as it airs in its country, whatever its network: the anime. */
    val AS_IT_AIRS = setOf("crunchyroll")

    /** What [look] says begins of a series, with the service of [keys] it does on; null where nothing does, or not on a day known. */
    fun of(ref: TmdbRef, look: SeriesLook, keys: Set<String>, today: Long): ComingCard? {
        val details = look.found.details
        if (details.name.isEmpty() || details.poster == null || details.overview.isEmpty() || details.adult) return null
        val coming = Upcoming.next(look.next, today)?.takeIf { it.opensSeason && it.day != null && it.day - today in 0..AHEAD_DAYS } ?: return null
        val offered = look.found.offers.mapNotNullTo(HashSet()) { (kind, provider) -> Services.serviceOf[provider]?.key?.takeIf { kind != "rent" && kind != "buy" } }
        val service = look.networks.mapNotNull(NETWORKS::get).firstOrNull { it in keys && if (it in ONLY_SAID) it in offered else offered.isEmpty() || it in offered }
            ?: AS_IT_AIRS.firstOrNull { it in keys && it in offered } ?: return null
        return ComingCard(OutsideCard(ref, details.name, details.year, details.poster, details.backdrop, details.overview,
            details.genres.distinct().take(2), null, details.seasons, details.rating, service, rental = false), coming)
    }

    /** A film of discover's on the service its Spanish release names ([release]). */
    fun of(film: CareerCredit, release: FilmComing): ComingCard? {
        val poster = film.poster ?: return null
        return ComingCard(OutsideCard(film.ref, film.name, film.date.take(4).toIntOrNull(), poster, film.backdrop, film.overview, emptyList(), null, null,
            null, release.service, rental = false), Coming(0, 0, release.day), noted = true)
    }

    /** Whether a film is worth a place: a poster and a plot in Spanish, and a day from [today] on. */
    fun usable(film: CareerCredit, today: Long): Boolean =
        film.poster != null && film.overview.isNotEmpty() && !film.adult && (Upcoming.dayOf(film.date) ?: -1L) >= today

    /** Whether they are to be made again: another day's, or for other services. */
    fun due(kept: PremieresList?, today: Long, keys: Set<String>): Boolean = kept == null || kept.day != today || kept.keys != keys

    /** What shows of [kept] as the household's services are now, by day; what they put aside, never. A title the library has is the library's. */
    fun shown(kept: PremieresList?, today: Long, chosen: List<Service>, logos: Map<Int, String>, notForMe: Set<TmdbRef>): PremieresShown {
        if (kept == null || today - kept.day !in 0..KEEP_DAYS) return PremieresShown()
        val library = kept.services.mapNotNull { premiere -> premiere.library?.let { premiere.coming.card.ref to it } }.toMap()
        val services = Upcoming.shown(kept.services.map { it.coming }.filter { (it.coming.day ?: -1L) >= today }, chosen, rentals = false, logos, emptySet(), notForMe)
            .map { title -> title.elsewhere?.ref?.let(library::get)?.let { title.copy(id = it, elsewhere = null) } ?: title }
        return PremieresShown(services.sortedBy { it.coming?.day }, kept.cinema.filter { it.ref !in notForMe && usable(it, today) }.sortedBy { it.date })
    }

    fun write(list: PremieresList): String = JSONObject().put("day", list.day).put("keys", JSONArray(list.keys.sorted()))
        .put("services", JSONArray(list.services.map { (theirs, library) ->
            Outside.writeCard(theirs.card).put("season", theirs.coming.season).put("episode", theirs.coming.episode).put("day", theirs.coming.day ?: -1L)
                .put("noted", theirs.noted).put("library", library?.toString().orEmpty())
        }))
        .put("cinema", JSONArray(list.cinema.map { film ->
            JSONObject().put("id", film.ref.id).put("name", film.name).put("date", film.date).put("poster", film.poster.orEmpty())
                .put("backdrop", film.backdrop.orEmpty()).put("overview", film.overview).put("popularity", film.popularity)
        })).toString()

    fun read(text: String): PremieresList? = try {
        val data = JSONObject(text)
        fun all(name: String) = data.optJSONArray(name).let { list -> (0 until (list?.length() ?: 0)).mapNotNull { list!!.optJSONObject(it) } }
        val keys = data.optJSONArray("keys").let { list -> (0 until (list?.length() ?: 0)).mapTo(HashSet()) { list!!.getString(it) } }
        PremieresList(data.getLong("day"), keys, all("services").mapNotNull { json ->
            val card = Outside.cards(JSONArray().put(json)).firstOrNull() ?: return@mapNotNull null
            val day = json.optLong("day", -1L).takeIf { it >= 0 } ?: return@mapNotNull null
            Premiere(ComingCard(card, Coming(json.optInt("season"), json.optInt("episode"), day), json.optBoolean("noted")),
                json.optString("library").takeIf { it.isNotEmpty() }?.let { runCatching { UUID.fromString(it) }.getOrNull() })
        }, all("cinema").mapNotNull { json ->
            val id = json.optInt("id").takeIf { it > 0 } ?: return@mapNotNull null
            CareerCredit(TmdbRef(Kind.MOVIE, id), json.getString("name"), json.getString("date"), json.optString("poster").takeIf { it.isNotEmpty() }, null,
                json.optDouble("popularity", 0.0), json.optString("overview"), backdrop = json.optString("backdrop").takeIf { it.isNotEmpty() })
        })
    } catch (_: JSONException) {
        null
    }

    /** "2027-01-16", as TMDb is asked for a day. */
    fun date(day: Long): String = LocalDate.ofEpochDay(day).toString()
}
