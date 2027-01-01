package com.nocte.tv.resumen

import com.nocte.tv.resumen.Resumen.Play
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlin.math.round

/**
 * Tu perfil (roadmap.md, step 5): what the household watches, permanent, beside Tu resumen, which tells a month or a year.
 * Over the last 7 days, the last 30 or always: the hours, the films, series and episodes, what they rated, and what the
 * hours were of (films, series and anime; genres; decades; languages), the people they watch most, and milestones, sober
 * ones: what is reached and what comes next, never a level nor points.
 *
 * The plays are Tu resumen's ([Resumen.playsOf]: the TV's own log, then Jellyfin's dates), so both tell the same story;
 * nothing of it leaves the TV. Kept pure for the tests: [PerfilKeeper] reads the plays and writes [FILE].
 */
object Perfil {
    const val FILE = "perfil.json"
    const val VERSION = 1

    /** The parts of a whole a panel shows at most; the rest is left out, never an «otros». */
    const val SHARES = 4
    /** A person shows from this many titles of theirs watched: one alone says nothing of a taste. */
    const val PERSON_TITLES = 2
    const val PEOPLE = 16
    /** With fewer, no row of people. */
    const val PEOPLE_LEAST = 4
    /** Only the first billed of a title count: a crowd of extras is no one's taste. */
    const val BILLED = 6
    /** The titles «Uno como este» starts from, the likeliest first. */
    const val SEEDS = 8

    /** What a profile looks back on; [days] null: always. */
    enum class Span(val days: Int?) { WEEK(7), MONTH(30), ALWAYS(null) }

    /** Someone of a title's credits; [photo]: their picture's tag in Jellyfin. */
    data class Someone(val id: UUID, val name: String, val photo: String?, val director: Boolean = false)

    /** What the plays do not say of a film or a series: its original [language] (ISO 639) and its first billed [people]. */
    data class Facts(val language: String? = null, val people: List<Someone> = emptyList())

    enum class Watched { FILMS, SERIES, ANIME }

    /** A part of the hours: [name] is a genre, a decade («1990»), a language («es») or a [Watched]'s, [share] of a hundred. */
    data class Share(val name: String, val share: Int)
    data class Face(val someone: Someone, val titles: Int)
    /** A title «Uno como este» may start from. */
    data class Seed(val id: UUID, val name: String)

    /** One span's profile. */
    data class Profile(
        val minutes: Int,
        val films: Int,
        val series: Int,
        val episodes: Int,
        val liked: Int,
        val disliked: Int,
        val kinds: List<Share>,
        val genres: List<Share>,
        val decades: List<Share>,
        val languages: List<Share>,
        val people: List<Face>,
        val seeds: List<Seed>,
    ) {
        val hours: Int get() = round(minutes / 60.0).toInt()
        val empty: Boolean get() = minutes < 1
    }

    enum class Feat { HOURS, FILMS, EPISODES, STREAK, GENRES, LANGUAGES }

    /** A milestone: what is [reached] so far, the [mark] passed last (0: none yet) and the [next] one (null: the last is passed). */
    data class Milestone(val feat: Feat, val reached: Int, val mark: Int, val next: Int?) {
        /** How much of the next one is reached, 0 to 1: as its two numbers read (109 of 250 is near half, not near nothing). */
        val progress: Float get() = next?.let { (reached.toFloat() / it).coerceIn(0f, 1f) } ?: 1f
    }

    private val MARKS = mapOf(
        Feat.HOURS to listOf(10, 50, 100, 250, 500, 1000, 2000, 3000, 5000),
        Feat.FILMS to listOf(10, 25, 50, 100, 250, 500, 1000, 2000),
        Feat.EPISODES to listOf(25, 100, 250, 500, 1000, 2500, 5000),
        Feat.STREAK to listOf(3, 7, 14, 30, 60, 100),
        Feat.GENRES to listOf(3, 5, 10, 15, 20),
        Feat.LANGUAGES to listOf(2, 3, 5, 10, 15),
    )

    /** What is kept: when it was worked out (epoch seconds), each span's profile and the milestones. */
    data class Record(val at: Long, val spans: Map<Span, Profile>, val milestones: List<Milestone>)

    // ----- from the plays -----------------------------------------------------------------------------------------

    /** The record of all the [plays] ([Resumen.playsOf] from the first one) at [now] (epoch seconds), [facts] by title id. */
    fun record(plays: List<Play>, facts: Map<UUID, Facts>, now: Long, zone: ZoneId): Record {
        val spans = Span.entries.associateWith { span ->
            val from = span.days?.let { now - it * DAY_S } ?: Long.MIN_VALUE
            profile(plays.filter { it.at in from..now }, facts)
        }
        return Record(now, spans, milestones(plays, facts, zone))
    }

    fun profile(plays: List<Play>, facts: Map<UUID, Facts>): Profile {
        val whole = plays.filter { it.complete }
        val titles = plays.associate { it.title.key to it.title }
        val minutesOf = plays.groupBy { it.title.key }.mapValues { (_, all) -> all.sumOf { it.minutes } }
        fun parts(of: (Resumen.Title) -> List<String>): List<Share> {
            val sums = LinkedHashMap<String, Double>()
            for ((key, title) in titles) {
                val names = of(title)
                for (name in names) sums[name] = (sums[name] ?: 0.0) + minutesOf.getValue(key) / names.size
            }
            // Of the hours it is known of: a title without its language does not make the rest look smaller
            val all = sums.values.sum()
            if (all <= 0) return emptyList()
            return sums.entries.sortedWith(compareBy({ -it.value }, { it.key })).take(SHARES)
                .map { Share(it.key, round(100 * it.value / all).toInt()) }.filter { it.share > 0 }
        }
        return Profile(
            minutes = round(plays.sumOf { it.minutes }).toInt(),
            films = whole.filter { !it.title.series }.mapTo(HashSet()) { it.key }.size,
            series = whole.filter { it.title.series }.mapTo(HashSet()) { it.title.key }.size,
            episodes = whole.filter { it.title.series }.mapTo(HashSet()) { it.key }.size,
            liked = titles.values.count { it.liked == true },
            disliked = titles.values.count { it.liked == false },
            kinds = parts { title ->
                listOf(when {
                    title.anime -> Watched.ANIME
                    title.series -> Watched.SERIES
                    else -> Watched.FILMS
                }.name)
            },
            genres = parts { it.genres },
            decades = parts { title -> listOfNotNull(title.year?.takeIf { it > 1880 }?.let { "${it / 10 * 10}" }) },
            languages = parts { title -> listOfNotNull(languageOf(title, facts)) },
            people = people(titles.values, minutesOf, facts),
            seeds = seeds(whole),
        )
    }

    private fun languageOf(title: Resumen.Title, facts: Map<UUID, Facts>): String? =
        facts[title.id]?.language?.trim()?.lowercase(Locale.ROOT)?.take(2)?.takeIf { it.length == 2 }

    /** Those of most titles watched first, then of most minutes; a title counts once for each. */
    private fun people(titles: Collection<Resumen.Title>, minutesOf: Map<String, Double>, facts: Map<UUID, Facts>): List<Face> {
        class Count(val someone: Someone) {
            var titles = 0
            var minutes = 0.0
        }
        val counts = LinkedHashMap<UUID, Count>()
        for (title in titles) for (someone in facts[title.id]?.people.orEmpty().distinctBy { it.id }) {
            val count = counts.getOrPut(someone.id) { Count(someone) }
            count.titles++
            count.minutes += minutesOf.getValue(title.key)
        }
        val shown = counts.values.filter { it.titles >= PERSON_TITLES }
            .sortedWith(compareBy({ -it.titles }, { -it.minutes }, { it.someone.name })).take(PEOPLE)
        return if (shown.size < PEOPLE_LEAST) emptyList() else shown.map { Face(it.someone, it.titles) }
    }

    /** What they loved first, then liked, then the last watched whole; never one they did not like. */
    private fun seeds(whole: List<Play>): List<Seed> = whole.asSequence().filter { it.title.liked != false }
        .sortedWith(compareBy({ !it.title.loved }, { it.title.liked != true }, { -it.at }))
        .distinctBy { it.title.key }.take(SEEDS).map { Seed(it.title.id, it.title.name) }.toList()

    fun milestones(plays: List<Play>, facts: Map<UUID, Facts>, zone: ZoneId): List<Milestone> {
        val all = profile(plays, facts)
        val whole = plays.filter { it.complete }.distinctBy { it.title.key }.map { it.title }
        val reached = mapOf(
            Feat.HOURS to all.hours,
            Feat.FILMS to all.films,
            Feat.EPISODES to all.episodes,
            Feat.STREAK to longest(plays.mapTo(HashSet()) { Instant.ofEpochSecond(it.at).atZone(zone).toLocalDate() }),
            Feat.GENRES to whole.flatMapTo(HashSet()) { it.genres }.size,
            Feat.LANGUAGES to whole.mapNotNullTo(HashSet()) { languageOf(it, facts) }.size,
        )
        return Feat.entries.map { feat ->
            val marks = MARKS.getValue(feat)
            val at = reached.getValue(feat)
            Milestone(feat, at, marks.lastOrNull { it <= at } ?: 0, marks.firstOrNull { it > at })
        }
    }

    /** The longest run of days in a row. */
    private fun longest(days: Set<LocalDate>): Int {
        var best = 0
        for (day in days) {
            if (day.minusDays(1) in days) continue
            var run = 1
            while (day.plusDays(run.toLong()) in days) run++
            best = maxOf(best, run)
        }
        return best
    }

    // ----- the file -------------------------------------------------------------------------------------------------

    private fun <T> json(all: List<T>, of: (T) -> JSONObject) = JSONArray(all.map(of))
    private fun <T> JSONObject.each(name: String, of: (JSONObject) -> T): List<T> =
        getJSONArray(name).let { array -> (0 until array.length()).map { of(array.getJSONObject(it)) } }

    private fun shares(all: List<Share>) = json(all) { JSONObject().put("name", it.name).put("share", it.share) }
    private fun JSONObject.shares(name: String) = each(name) { Share(it.getString("name"), it.getInt("share")) }

    fun write(record: Record): String {
        val spans = JSONObject()
        for ((span, p) in record.spans) spans.put(span.name, JSONObject()
            .put("minutes", p.minutes).put("films", p.films).put("series", p.series).put("episodes", p.episodes)
            .put("liked", p.liked).put("disliked", p.disliked).put("kinds", shares(p.kinds)).put("genres", shares(p.genres))
            .put("decades", shares(p.decades)).put("languages", shares(p.languages))
            .put("people", json(p.people) {
                JSONObject().put("id", it.someone.id.toString()).put("name", it.someone.name).put("photo", it.someone.photo ?: "")
                    .put("director", it.someone.director).put("titles", it.titles)
            })
            .put("seeds", json(p.seeds) { JSONObject().put("id", it.id.toString()).put("name", it.name) }))
        return JSONObject().put("version", VERSION).put("at", record.at).put("spans", spans)
            .put("milestones", json(record.milestones) {
                JSONObject().put("feat", it.feat.name).put("reached", it.reached).put("mark", it.mark).put("next", it.next ?: 0)
            }).toString()
    }

    /** The record of [text]; null when there is none, it cannot be read or it is of another version. */
    fun read(text: String?): Record? = runCatching {
        val json = JSONObject(text!!)
        check(json.getInt("version") == VERSION)
        val spans = json.getJSONObject("spans")
        Record(json.getLong("at"), Span.entries.associateWith { span ->
            val p = spans.getJSONObject(span.name)
            Profile(p.getInt("minutes"), p.getInt("films"), p.getInt("series"), p.getInt("episodes"), p.getInt("liked"),
                p.getInt("disliked"), p.shares("kinds"), p.shares("genres"), p.shares("decades"), p.shares("languages"),
                p.each("people") {
                    Face(Someone(UUID.fromString(it.getString("id")), it.getString("name"), it.getString("photo").ifEmpty { null },
                        it.getBoolean("director")), it.getInt("titles"))
                },
                p.each("seeds") { Seed(UUID.fromString(it.getString("id")), it.getString("name")) })
        }, json.each("milestones") {
            Milestone(Feat.valueOf(it.getString("feat")), it.getInt("reached"), it.getInt("mark"), it.getInt("next").takeIf { n -> n > 0 })
        })
    }.getOrNull()

    private const val DAY_S = 86_400L
}
