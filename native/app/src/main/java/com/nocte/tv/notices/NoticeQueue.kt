package com.nocte.tv.notices

import com.nocte.tv.jellyfin.Fresh
import com.nocte.tv.jellyfin.FreshSeries
import com.nocte.tv.live.EpisodeReminder
import com.nocte.tv.live.ProgrammeReminder
import com.nocte.tv.live.Reminder
import com.nocte.tv.quick.Device
import com.nocte.tv.quick.DeviceKind

/** What a notice tells, in the order they are told when several wait: what cannot wait first. */
enum class NoticeKind {
    /** A programme with Avísame begins now. */
    NOW,
    /** It begins in a few minutes. */
    SOON,
    /** The app that was open closed by itself (system/AppFalls.kt). */
    FELL,
    /** A pad's or some headphones' battery is low. */
    BATTERY,
    /** Some headphones have just connected. */
    CONNECTED,
    /** An episode with Avísame has come. */
    ARRIVED,
    /** A new episode of a series the household follows, or its new season. */
    EPISODE,
    SEASON,
    /** What Próximamente has for today: an episode, a season, a premiere. */
    TODAY,
    TODAY_SEASON,
    TODAY_PREMIERE,
    /** A new Nocte is ready to install. */
    UPDATE,
    /** The keys sent from home are in (update/Deliveries.kt). */
    KEYS,
}

/** Where OK on a notice goes. */
sealed interface NoticeGoes {
    data class Channel(val key: String) : NoticeGoes
    data class Series(val id: String, val name: String) : NoticeGoes
    data object Updates : NoticeGoes
    data class App(val name: String) : NoticeGoes
}

/**
 * One notice of the status corner: its [kind], the [name] it tells (a series, a programme, a device, Nocte's version) and
 * the [number] its words need (a programme's start, a battery's percentage). It is true until [until] (epoch seconds) and
 * then dropped, told or not. [key] and [stamp] tell it from what was told before: told once, one of the same key is told
 * again only when its [stamp] comes more than [again] seconds after. [goes] is where OK leads; none, and it takes no focus.
 */
data class CornerNotice(val key: String, val kind: NoticeKind, val name: String, val until: Long, val stamp: Long,
                        val number: Long = 0L, val again: Long = 0L, val goes: NoticeGoes? = null,
                        val device: DeviceKind? = null)

/** The notices that wait, and when each was last told ([told], epoch seconds, kept over the starts). Pure, tested. */
data class NoticeQueue(val waiting: List<CornerNotice> = emptyList(), val told: Map<String, Long> = emptyMap()) {
    /** [notice] waits its turn, in the place of one of its key; not one told already, or no longer true. */
    fun offer(notice: CornerNotice, now: Long): NoticeQueue {
        val before = told[notice.key]
        if (now >= notice.until || before != null && notice.stamp <= before + notice.again) return this
        return copy(waiting = (waiting.filter { it.key != notice.key } + notice).sortedBy { it.kind.ordinal }.take(MOST))
    }

    /** The next to tell: the first still true. */
    fun next(now: Long): CornerNotice? = waiting.firstOrNull { now < it.until }

    fun has(notice: CornerNotice): Boolean = waiting.any { it.key == notice.key }

    fun told(notice: CornerNotice, now: Long): NoticeQueue =
        NoticeQueue(waiting.filter { it.key != notice.key }, told.filterValues { now - it < KEEP_S } + (notice.key to now))

    /** What is no longer true leaves the queue untold. */
    fun without(gone: (CornerNotice) -> Boolean): NoticeQueue = if (waiting.any(gone)) copy(waiting = waiting.filterNot(gone)) else this

    companion object {
        /** So many wait at once: past them the least pressing is left out. */
        const val MOST = 4
        /** What was told is remembered this long. */
        const val KEEP_S = 60 * 86_400L

        fun write(told: Map<String, Long>): String = told.entries.joinToString("\n") { "${it.value} ${it.key}" }

        fun read(text: String?): Map<String, Long> = text.orEmpty().lineSequence().mapNotNull { line ->
            val at = line.substringBefore(' ').toLongOrNull() ?: return@mapNotNull null
            line.substringAfter(' ', "").takeIf { it.isNotEmpty() }?.let { it to at }
        }.toMap()
    }
}

/** What the status corner tells, from what Nocte already knows: pure, tested. */
object NoticeRules {
    private const val MINUTE = 60L
    private const val HOUR = 3_600L
    /** A programme is told this long before it begins, and again as it begins (told then for up to [NOW_S]). */
    const val SOON_S = 5 * MINUTE
    const val NOW_S = 10 * MINUTE
    /** An episode is news for two days, and only the three newest series are told: never a list of them, one after another. */
    const val FRESH_S = 48 * HOUR
    const val FRESH_MOST = 3
    /** A battery under this is low, as Panel rápido paints it (BatteryMark); told again only half a day later. */
    const val LOW = 20
    private const val BATTERY_AGAIN_S = 12 * HOUR
    /** «Conectados» is news for a minute; a link that comes and goes is told once. */
    private const val CONNECTED_S = MINUTE
    private const val CONNECTED_AGAIN_S = 30 * MINUTE

    /** The programmes with Avísame that begin within [SOON_S]. */
    fun soon(reminders: List<Reminder>, now: Long): List<CornerNotice> = reminders.filterIsInstance<ProgrammeReminder>()
        .filter { it.start - SOON_S <= now && now < it.start }
        .map { CornerNotice("soon:${it.id}", NoticeKind.SOON, it.title, until = it.start, stamp = 0L, number = it.start,
            again = Long.MAX_VALUE / 2, goes = NoticeGoes.Channel(it.channel)) }

    /** The minutes to a programme's [start], as they are said: never none while it is still to come. */
    fun minutesTo(start: Long, now: Long): Int = ((start - now + MINUTE / 2) / MINUTE).toInt().coerceAtLeast(1)

    /** When [soon] has something new to say; null with no programme ahead. */
    fun nextSoon(reminders: List<Reminder>, now: Long): Long? = reminders.filterIsInstance<ProgrammeReminder>()
        .map { it.start - SOON_S }.filter { it > now }.minOrNull()

    /** A reminder due now, told in the corner where it needs no window over what plays (ui/Reminder.kt's ReminderHost). */
    fun due(reminder: Reminder, now: Long): CornerNotice = when (reminder) {
        is ProgrammeReminder -> CornerNotice("now:${reminder.id}", NoticeKind.NOW, reminder.title,
            until = minOf(maxOf(now, reminder.start) + NOW_S, reminder.stop), stamp = 0L, number = reminder.start,
            again = Long.MAX_VALUE / 2, goes = NoticeGoes.Channel(reminder.channel))
        is EpisodeReminder -> CornerNotice(episodeKey(reminder.series), NoticeKind.ARRIVED, reminder.name, until = now + 12 * HOUR,
            stamp = now, again = 12 * HOUR, goes = NoticeGoes.Series(reminder.series, reminder.name))
    }

    /** What came lately to the series the household follows, the newest first. */
    fun fresh(series: List<FreshSeries>, now: Long): List<CornerNotice> = series
        .filter { now - it.arrived < FRESH_S }.sortedByDescending { it.arrived }.take(FRESH_MOST)
        .map { CornerNotice(episodeKey(it.id.toString()), if (it.fresh == Fresh.SEASON) NoticeKind.SEASON else NoticeKind.EPISODE,
            it.name, until = it.arrived + FRESH_S, stamp = it.arrived, goes = NoticeGoes.Series(it.id.toString(), it.name)) }

    private fun episodeKey(series: String) = "episode:$series"

    /** [series]'s news was told elsewhere: neither its arrival nor today's episode is told again. */
    fun said(queue: NoticeQueue, series: String, now: Long): NoticeQueue = queue
        .without { it.key == episodeKey(series) || it.key == "today:$series" }
        .let { it.copy(told = it.told + (episodeKey(series) to now) + ("today:$series" to now)) }

    /** What of Próximamente comes today, until the day ends ([midnight]). */
    fun today(id: String, name: String, season: Int, opensSeason: Boolean, now: Long, midnight: Long) = CornerNotice("today:$id",
        when {
            season <= 0 || season == 1 && opensSeason -> NoticeKind.TODAY_PREMIERE
            opensSeason -> NoticeKind.TODAY_SEASON
            else -> NoticeKind.TODAY
        }, name, until = midnight, stamp = now, again = 6 * HOUR, goes = NoticeGoes.Series(id, name))

    /** The low batteries of the pads and headphones connected [now]. */
    fun batteries(devices: List<Device>, now: Long): List<CornerNotice> = devices.filter(::told)
        .filter { it.connected && (it.battery ?: 100) < LOW }
        .map { CornerNotice("battery:${mark(it)}", NoticeKind.BATTERY, it.name, until = now + HOUR, stamp = now,
            number = (it.battery ?: 0).toLong(), again = BATTERY_AGAIN_S, device = it.kind) }

    /** The headphones connected since the last reading ([before]; null, the first one, which tells none). */
    fun connected(before: List<Device>?, devices: List<Device>, now: Long): List<CornerNotice> {
        val there = before?.filter { it.connected }?.map(::mark)?.toSet() ?: return emptyList()
        return devices.filter { it.kind == DeviceKind.HEADPHONES && it.connected && mark(it) !in there }
            .map { CornerNotice("connected:${mark(it)}", NoticeKind.CONNECTED, it.name, until = now + CONNECTED_S, stamp = now,
                again = CONNECTED_AGAIN_S, device = it.kind) }
    }

    /** Whether a waiting notice of a device is no longer true with these [devices]: it went, or it was charged. */
    fun gone(notice: CornerNotice, devices: List<Device>): Boolean = when (notice.kind) {
        NoticeKind.BATTERY -> batteries(devices, 0L).none { it.key == notice.key }
        NoticeKind.CONNECTED -> devices.none { it.connected && "connected:${mark(it)}" == notice.key }
        else -> false
    }

    private fun told(device: Device) = device.kind == DeviceKind.PAD || device.kind == DeviceKind.HEADPHONES

    /** A device told from the others without keeping its name or its address. */
    private fun mark(device: Device): String = Integer.toHexString((device.address ?: device.name).hashCode())

    /** [app], named [label], closed by itself: news for a minute. */
    fun fell(app: String, label: String, now: Long) = CornerNotice("fell:$app", NoticeKind.FELL, label, until = now + MINUTE, stamp = now,
        again = MINUTE, goes = NoticeGoes.App(app))

    /** The keys that came [at], told once within [until]. */
    fun keys(at: Long, until: Long) = CornerNotice("keys:$at", NoticeKind.KEYS, "", until = until, stamp = 0L, again = Long.MAX_VALUE / 2)

    fun update(version: String) = CornerNotice("update:$version", NoticeKind.UPDATE, version, until = Long.MAX_VALUE, stamp = 0L,
        again = Long.MAX_VALUE / 2, goes = NoticeGoes.Updates)
}
