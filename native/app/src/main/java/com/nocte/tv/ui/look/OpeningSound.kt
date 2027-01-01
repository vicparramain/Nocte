package com.nocte.tv.ui.look

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.R
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * What Nocte's opening ([Opening]) sounds like (the household, 31 December 2026), made by native/tools/sounds.py as the interface's are.
 * - It goes with the picture and only with it: no opening, no sound. It begins in as much silence as the picture waits before its light,
 *   and what a start takes to read it comes off that silence, so the two stay together.
 * - Never over what plays, another app's music included.
 * - Ajustes › Inicio has its switch, on until somebody touches it; switched on, it is heard.
 */
object OpeningSound {
    private const val RATE = 48_000
    /** A WAV's own words before its sound (native/tools/sounds.py writes no others). */
    private const val HEAD = 44
    private const val FRAME = 4
    /** The night before the light, in the picture and in the sound (marca.html's "opening": "wait"). */
    private const val SILENCE_MS = 200L
    /** Later than this behind its picture it would only sound out of place. */
    private const val LATE_MS = 600L

    var on by mutableStateOf(true)
        internal set

    @Volatile private var playing: AudioTrack? = null

    /** Heard as it is switched on; it stops as it is switched off. */
    internal fun changed(context: Context) {
        if (on) read(context).offer(SystemClock.uptimeMillis()) else runCatching { playing?.pause() }
    }

    /** Reads it on a thread of its own, and sounds once it is told when its picture came. */
    internal fun read(context: Context): LinkedBlockingQueue<Long> {
        val picture = LinkedBlockingQueue<Long>(1)
        if (Quiet.playing) return picture
        val app = context.applicationContext
        Thread({ runCatching { sound(app, picture) }.onFailure { Out.w("opening: no sound (${it.javaClass.simpleName})") } }, "nocte-opening").start()
        return picture
    }

    private fun sound(app: Context, picture: LinkedBlockingQueue<Long>) {
        if (app.getSystemService(AudioManager::class.java)?.isMusicActive == true) return
        val wav = app.resources.openRawResource(R.raw.sound_opening).use { it.readBytes() }
        val track = AudioTrack.Builder().setAudioAttributes(Sounds.INTERFACE).setTransferMode(AudioTrack.MODE_STATIC)
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(wav.size - HEAD).build()
        try {
            track.write(wav, HEAD, wav.size - HEAD)
            val from = from(SystemClock.uptimeMillis() - (picture.poll(LATE_MS * 4, TimeUnit.MILLISECONDS) ?: return)) ?: return
            track.setPlaybackHeadPosition(from)
            playing = track
            track.play()
            Thread.sleep((wav.size - HEAD) / FRAME * 1_000L / RATE)
        } finally {
            playing = null
            track.release()
        }
    }

    /** The frame it sounds from, [late] ms after its picture came: null where it comes too late to go with it. */
    internal fun from(late: Long): Int? = if (late > LATE_MS) null else (late.coerceIn(0L, SILENCE_MS) * RATE / 1_000).toInt()
}
