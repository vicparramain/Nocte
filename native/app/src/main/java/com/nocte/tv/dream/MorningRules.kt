package com.nocte.tv.dream

import com.nocte.tv.jellyfin.Fresh
import com.nocte.tv.jellyfin.FreshSeries
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.SkyHour
import com.nocte.tv.weather.SkyKind
import com.nocte.tv.weather.Weather
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** What the sky is like, in one word. */
internal enum class SkyWord { FAIR, CLOUDS, FOG, RAIN, SNOW, STORM }

/** How long the morning's sky lasts as it is. */
internal enum class SkyReach { NOW, MORNING, DAY }

/** The sky of the day ahead: the [degrees] and the [word] now with its own [code], how far it [reach]es, and what comes [then] at an hour. */
internal data class MorningSky(val degrees: Double, val code: Int, val word: SkyWord, val reach: SkyReach, val then: Pair<SkyWord, Int>?)

/** Something of the day that the greeting tells. */
internal sealed interface MorningItem {
    val name: String

    /** An episode, or a season, that has come to a series the household follows. */
    data class Arrived(override val name: String, val season: Boolean) : MorningItem
    /** An episode of one of them comes today. */
    data class Today(override val name: String, val season: Boolean) : MorningItem
    /** A programme with Avísame, today at [start]. */
    data class Marked(override val name: String, val start: Long) : MorningItem
    /** A title that has come to Jellyfin today. */
    data class Added(override val name: String) : MorningItem
}

/** When Buenos días is said and what of: pure, tested (MorningTest). */
internal object MorningRules {
    private val HOURS = 5 until 12
    /** Nobody used Nocte for this long: a night's rest. */
    const val RESTED_S = 4 * 3_600L
    /** With the TV on for longer than this, the day has begun already, in another app. */
    const val JUST_ON_S = 15 * 60L
    /** An arrival of the last day is the morning's news. */
    private const val ARRIVED_S = 24 * 3_600L
    /** The greeting's lines, the sky's among them. */
    const val LINES = 3
    /** The day ends for the sky's words, and the morning. */
    private const val EVENING_H = 22
    private const val WHOLE_DAY_H = 20
    private const val NOON_H = 13

    /**
     * Whether it is said at [now] (epoch seconds): in the morning, once a day ([greeted], the last one's day), after a rest
     * since Nocte was last [used] (never, a first start: no), and with the TV just turned on ([screenOn], where it is known).
     */
    fun due(now: Long, used: Long?, greeted: Long?, screenOn: Long?, zone: ZoneId): Boolean {
        val at = Instant.ofEpochSecond(now).atZone(zone)
        return at.hour in HOURS && at.toLocalDate().toEpochDay() != greeted && used != null && now - used >= RESTED_S &&
            (screenOn == null || now - screenOn <= JUST_ON_S)
    }

    fun word(code: Int): SkyWord = when (Weather.kindOf(code)) {
        SkyKind.CLEAR, SkyKind.PARTLY_CLOUDY -> SkyWord.FAIR
        SkyKind.CLOUDY -> SkyWord.CLOUDS
        SkyKind.FOG -> SkyWord.FOG
        SkyKind.DRIZZLE, SkyKind.RAIN, SkyKind.HEAVY_RAIN -> SkyWord.RAIN
        SkyKind.SNOW -> SkyWord.SNOW
        SkyKind.THUNDERSTORM -> SkyWord.STORM
    }

    /**
     * The day's sky from the last forecast kept: what it is now ([shown], the one heard lately, else the hour under way of the
     * night's, [kept]) and the first change that lasts two hours. Null where neither tells this hour.
     */
    fun sky(shown: Sky?, kept: Sky?, now: Long, zone: ZoneId): MorningSky? {
        val hours = kept?.hours.orEmpty()
        val under = hours.lastOrNull { it.at <= now }?.takeIf { now - it.at < 3_600 }
        val (degrees, code) = shown?.let { it.temperature to it.code } ?: under?.let { it.temperature to it.code } ?: return null
        val word = word(code)
        fun at(hour: SkyHour) = Instant.ofEpochSecond(hour.at).atZone(zone)
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val ahead = hours.filter { it.at > now && at(it).toLocalDate() == today && at(it).hour < EVENING_H }
        val change = ahead.withIndex().firstOrNull { (index, hour) ->
            word(hour.code) != word && ahead.getOrNull(index + 1).let { it == null || word(it.code) == word(hour.code) }
        }?.value
        val last = ahead.lastOrNull()?.let { at(it).hour } ?: 0
        val reach = when {
            change == null && last >= WHOLE_DAY_H -> SkyReach.DAY
            (change?.let { at(it).hour } ?: (last + 1)) >= NOON_H -> SkyReach.MORNING
            else -> SkyReach.NOW
        }
        return MorningSky(degrees, code, word, reach, change?.let { word(it.code) to at(it).hour })
    }

    /** What else is known, [room] at most: the newest arrival of the night, tonight's programme, then what is left of today's. */
    fun items(arrived: List<FreshSeries>, today: List<MorningItem>, now: Long, room: Int): List<MorningItem> {
        val came = arrived.filter { now - it.arrived < ARRIVED_S }.sortedByDescending { it.arrived }
            .map { MorningItem.Arrived(it.name, it.fresh == Fresh.SEASON) }
        val news = (came + today.filter { it !is MorningItem.Marked }).distinctBy { it.name }
        val marked = today.filterIsInstance<MorningItem.Marked>()
        val first = news.take(1) + marked.take(1)
        return (first + (news.drop(1) + marked.drop(1)).take((room - first.size).coerceAtLeast(0))).take(room)
    }
}

/** The greeting on show: when it came, the sky and what else, as they were then. */
internal data class MorningTold(val at: LocalDateTime, val sky: MorningSky?, val items: List<MorningItem>)
