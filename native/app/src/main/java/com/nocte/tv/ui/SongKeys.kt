package com.nocte.tv.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.nocte.tv.R
import com.nocte.tv.music.MusicHub
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.WidgetGrid

/*
 * The music widget's controls (the household, 31 December 2026: «incluso sin abrirlo me gustaría poder pulsar los botones que ahora
 * están de adorno»). The widget is one thing to focus, as every other; the arrows go on into it, to its keys, and OK presses the one
 * they are on. Its focus never moves inside it, so nothing is lost as a key comes or goes with what sounds.
 */

/** One of the music widget's controls, Sonando ahora's and in its order. */
internal enum class SongKey {
    STOP, PREVIOUS, PLAY, NEXT;

    @get:StringRes
    val words: Int get() = when (this) {
        STOP -> R.string.music_stop
        PREVIOUS -> R.string.music_previous
        PLAY -> if (songOn()) R.string.music_pause else R.string.music_play
        NEXT -> R.string.music_next
    }

    val icon: ImageVector get() = when (this) {
        STOP -> MusicIcons.stop
        PREVIOUS -> MusicIcons.previous
        PLAY -> if (songOn()) Icons.pause else Icons.play
        NEXT -> Icons.skip
    }

    companion object {
        /**
         * Those of a widget of [size]: all with songs in a queue ([tracks]); its stop and its pause for a station or an episode; and
         * Reproducir alone for what is only kept from last time (nothing [sounds]). None where it has no room: its menu has them.
         */
        fun of(size: WidgetSize, sounds: Boolean, tracks: Boolean): List<SongKey> = if (WidgetGrid.songKeys(size.w, size.h)) of(sounds, tracks) else emptyList()

        /** The same with all the room there is (Música's mini app). */
        fun of(sounds: Boolean, tracks: Boolean): List<SongKey> = when {
            !sounds -> listOf(PLAY)
            tracks -> entries
            else -> listOf(STOP, PLAY)
        }

        /** The one the arrows are on, of [keys], where [last] was: Pausa where that one has gone; null on the widget itself. */
        fun on(keys: List<SongKey>, last: SongKey?): SongKey? = if (last == null || keys.isEmpty()) null else last.takeIf { it in keys } ?: PLAY

        /** The one a press [way] comes in by, from another widget or from under them: the keys at its foot are met first. */
        fun entry(size: WidgetSize, keys: List<SongKey>, way: Way): SongKey? = PLAY.takeIf { keys.isNotEmpty() && way == Way.UP && size.h > 1 }

        /**
         * Where a press [way] goes inside a widget of [size] from the key at [on] (null: the widget itself): its keys are at its foot, or
         * at its end in one a line high. Null: out of the widget.
         */
        fun step(size: WidgetSize, keys: List<SongKey>, on: SongKey?, way: Way): SongStep? {
            val line = size.h == 1
            val at = keys.indexOf(on)
            return when {
                keys.isEmpty() -> null
                on == null -> if (line) SongStep(keys.first()).takeIf { way == Way.RIGHT } else SongStep(PLAY).takeIf { way == Way.DOWN }
                way.dx != 0 -> keys.getOrNull(at + way.dx)?.let { SongStep(it) } ?: SongStep(null).takeIf { line && way == Way.LEFT }
                else -> SongStep(null).takeIf { !line && way == Way.UP }
            }
        }
    }
}

/** A step inside the music widget: on to one of its keys, or to the widget itself (null). */
internal data class SongStep(val key: SongKey?)

/** Something sounds, or is paused: a song, an episode, a station. */
internal fun songSounds(): Boolean = MusicHub.active || MusicHub.episode != null || MusicHub.station != null

/** Its button is Pausa: it sounds, or is about to ([MusicHub.on]). */
private fun songOn(): Boolean = songSounds() && MusicHub.on

/** What was asked for is on its way: its cover waits. */
internal fun songComing(): Boolean = MusicHub.loading && MusicHub.wantsPlay

/** A queue of songs sounds: there is one before and one after. */
internal fun songTracks(): Boolean = MusicHub.episode == null && MusicHub.station == null

/** What sounds, or stands paused: its [name], its [line] and its [cover], a station's logo on its [plate], an episode's from [outside]. */
internal class SongNow(val name: String, val line: String?, val cover: String?, val plate: Boolean = false, val outside: Boolean = false)

/** What stands in a song's line while it cannot be heard; null while it can. */
@Composable
internal fun songFailure(): String? = if (MusicHub.songFailed) stringResource(R.string.music_failed) else null

@Composable
internal fun songNow(): SongNow? {
    MusicHub.station?.let { return SongNow(it.title, MusicHub.onAir ?: stringResource(R.string.place_live), it.cover, plate = true) }
    MusicHub.episode?.let { return SongNow(it.episode.title, it.podcast.title, it.episode.cover ?: it.podcast.cover, outside = true) }
    return MusicHub.current?.let { SongNow(it.title, songFailure() ?: it.byline, it.cover) }
}

/** The keys the widget [spot] draws now, of [data]; none on any but the music's, nor with nothing to play. */
internal fun songKeys(spot: WidgetSpot, data: WidgetData): List<SongKey> {
    if (spot.kind != WidgetKind.MUSIC || !songSounds() && data.listening == null) return emptyList()
    return SongKey.of(spot.size, songSounds(), songTracks())
}
