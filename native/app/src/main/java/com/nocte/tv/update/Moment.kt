package com.nocte.tv.update

import android.content.Context
import android.media.AudioManager
import android.os.PowerManager
import com.nocte.tv.Quiet
import com.nocte.tv.music.MusicAwake
import java.time.Duration
import java.time.LocalDateTime

/**
 * When an update installs (native/docs/roadmap.md, step 2): only while nobody uses the TV, its screen asleep and nothing
 * playing, never mid-film; best at night, in [NIGHT_FROM] to [NIGHT_TO] on the TV's own clock. An update ready for
 * [ANY_MOMENT_AFTER_MS] takes any such moment, so a TV never asleep at night still gets it. The policy is pure
 * ([plan], UpdaterTest); [nobody] asks the device.
 */
object Moment {
    /** The night's window, from 02:00 to before 06:00: the household watches until past midnight. */
    const val NIGHT_FROM = 2
    const val NIGHT_TO = 6
    /** An update ready this long takes any moment nobody uses the TV, not only the night's. */
    const val ANY_MOMENT_AFTER_MS = 36 * 3_600_000L
    /** A moment found busy: looked at again this much later. */
    const val AGAIN_MS = 20 * 60_000L

    /** Whether to install now, else how long until the next look. */
    class Plan(val now: Boolean, val laterMs: Long)

    /**
     * At [now], for an update ready [readyMs] ago, with [nobody] using the TV: now, in the night or once it has waited
     * long enough ([anyHour]: the computer's test, which asks for no night); else at the next night, or, the TV busy, a
     * little later.
     */
    fun plan(now: LocalDateTime, readyMs: Long, nobody: Boolean, anyHour: Boolean = false): Plan {
        val its = anyHour || night(now) || readyMs >= ANY_MOMENT_AFTER_MS
        return when {
            its && nobody -> Plan(true, 0L)
            its -> Plan(false, AGAIN_MS)
            else -> Plan(false, untilNight(now))
        }
    }

    fun night(now: LocalDateTime): Boolean = now.hour in NIGHT_FROM until NIGHT_TO

    /** How long until the next night's start: today's when it is still to come, else tomorrow's. */
    fun untilNight(now: LocalDateTime): Long {
        var start = now.toLocalDate().atTime(NIGHT_FROM, 0)
        if (!start.isAfter(now)) start = start.plusDays(1)
        return Duration.between(now, start).toMillis()
    }

    /**
     * Whether nobody uses the TV, as this app can tell: its screen asleep (a screensaver counts as awake), and nothing
     * playing: Nocte's own player and games ([Quiet.playing]), its music ([MusicAwake.held]), any app's sound (Android's
     * music stream active). NocteOS asks its shell too, before it installs ([playingByShell]).
     */
    fun nobody(context: Context): Boolean {
        if (context.getSystemService(PowerManager::class.java)?.isInteractive != false) return false
        if (Quiet.playing || MusicAwake.held) return false
        return context.getSystemService(AudioManager::class.java)?.isMusicActive != true
    }

    /** What NocteOS's shell reads to tell whether anything plays: the media sessions, then the audio players' lines. */
    const val SESSIONS = "dumpsys media_session"
    const val PLAYERS = "dumpsys audio | grep 'AudioPlaybackConfiguration piid'"

    /**
     * Whether something plays by what the shell read (tvsession.py's media_playing and audio_playing, the PC's own check
     * before an install): a media session PLAYING (PlaybackState 3), or an app's player of a film, a song or a game
     * started (Nocte's own player has no media session: the audio players see it). A click's sound is no play.
     */
    fun playingByShell(sessions: String, players: String): Boolean =
        SESSION_PLAYING.containsMatchIn(sessions) || PLAYER_STARTED.containsMatchIn(players)

    private val SESSION_PLAYING = Regex("""PlaybackState \{state=(?:3\b|PLAYING)""")
    private val PLAYER_STARTED = Regex("""AudioPlaybackConfiguration piid:\d+[^\n]*\bstate:started\b[^\n]*\busage=USAGE_(?:MEDIA|GAME)\b""")
}
