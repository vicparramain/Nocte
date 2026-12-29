package com.nocte.tv.player

import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * An H.264 file whose own header states an absurd frame rate. The SPS's VUI says how many ticks make a second, a frame
 * two of them: one film of the household's says 90,000 frames a second (time_scale 180000, num_units_in_tick 1) where
 * its container and Jellyfin say 23.976. Tunneled, the Streamer's chip (MediaTek's avsync) believes the header: with the
 * display switched to 23.976 Hz it kept 2 frames in 5, as from 60 to 24 ("FRC dropVideo" 14.4 times a second), and the
 * film showed under 10 frames a second, «lenta y a trompicones» (19 December 2026). An episode whose header says 23.976
 * played the same way without one drop.
 *
 * The header the decoder is given (the format's csd) states the real rate instead: the VUI's 64 bits of timing are
 * rewritten where they stand, nothing else of it touched. A file that repeats its SPS among its frames keeps the old
 * one there (the film above does not).
 */
object VideoTiming {
    /** A stated rate this many times the real one, or less than its share, is mended. */
    private const val OFF_BY = 1.5

    /** The rate an SPS NAL unit states (a start code before it or not), or null: none stated, or not an SPS. */
    fun declaredFps(nal: ByteArray): Double? = parse(nal)?.fps

    /**
     * [nal] stating [fps] instead, its start code kept, or null when it needs nothing: not an SPS, no rate stated, or
     * one within [OFF_BY] times [fps] either way (a soft-telecined 29.97 is left as it is).
     */
    fun corrected(nal: ByteArray, fps: Float): ByteArray? {
        if (fps <= 0f) return null
        val sps = parse(nal) ?: return null
        val stated = sps.fps ?: return null
        if (stated < fps * OFF_BY && stated > fps / OFF_BY) return null
        val (units, scale) = timing(fps)
        val rbsp = sps.rbsp.copyOf()
        write(rbsp, sps.timingBit, units)
        write(rbsp, sps.timingBit + 32, scale)
        return nal.copyOfRange(0, sps.headerAt + 1) + escape(rbsp)
    }

    /** num_units_in_tick and time_scale for [fps], a frame being two ticks: 1001 and 48000 for 23.976, 1000 and 50000 for 25. */
    fun timing(fps: Float): Pair<Long, Long> {
        val ntsc = (fps * 1.001).roundToInt()
        return if (abs(fps * 1.001 - ntsc) < 0.012) 1001L to ntsc * 2000L else 1000L to (fps * 2000.0).roundToLong()
    }

    private class Sps(val rbsp: ByteArray, val headerAt: Int, val timingBit: Int, val fps: Double?)

    private class Bits(private val data: ByteArray) {
        var pos = 0

        fun u(n: Int): Long {
            var value = 0L
            repeat(n) {
                value = (value shl 1) or ((data[pos ushr 3].toInt() ushr (7 - (pos and 7))) and 1).toLong()
                pos++
            }
            return value
        }

        fun flag() = u(1) == 1L

        fun ue(): Long {
            var zeros = 0
            while (u(1) == 0L) require(++zeros <= 31)
            return (1L shl zeros) - 1 + if (zeros > 0) u(zeros) else 0L
        }

        fun se(): Long = ue().let { if (it and 1L == 1L) (it + 1) / 2 else -(it / 2) }
    }

    private val HIGH_PROFILES = setOf(100, 110, 122, 244, 44, 83, 86, 118, 128, 138, 139, 134, 135)

    private fun parse(nal: ByteArray): Sps? {
        val at = startCodeLength(nal)
        if (at >= nal.size || (nal[at].toInt() and 0x1f) != 7) return null
        val rbsp = unescape(nal, at + 1)
        return runCatching { read(rbsp, at) }.getOrNull()
    }

    /** Through the SPS (H.264 7.3.2.1.1) to the VUI's timing (E.1.1), where it is, if stated. */
    private fun read(rbsp: ByteArray, headerAt: Int): Sps {
        val r = Bits(rbsp)
        val profile = r.u(8).toInt()
        r.u(8); r.u(8); r.ue()
        if (profile in HIGH_PROFILES) {
            val chroma = r.ue()
            if (chroma == 3L) r.u(1)
            r.ue(); r.ue(); r.u(1)
            if (r.flag()) repeat(if (chroma != 3L) 8 else 12) { i -> if (r.flag()) scalingList(r, if (i < 6) 16 else 64) }
        }
        r.ue()
        when (r.ue()) {
            0L -> r.ue()
            1L -> {
                r.u(1); r.se(); r.se()
                val cycle = r.ue()
                require(cycle <= 255)
                repeat(cycle.toInt()) { r.se() }
            }
        }
        r.ue(); r.u(1); r.ue(); r.ue()
        if (!r.flag()) r.u(1)
        r.u(1)
        if (r.flag()) repeat(4) { r.ue() }
        if (!r.flag()) return Sps(rbsp, headerAt, -1, null)
        if (r.flag() && r.u(8) == 255L) { r.u(16); r.u(16) }
        if (r.flag()) r.u(1)
        if (r.flag()) {
            r.u(3); r.u(1)
            if (r.flag()) { r.u(8); r.u(8); r.u(8) }
        }
        if (r.flag()) { r.ue(); r.ue() }
        if (!r.flag()) return Sps(rbsp, headerAt, -1, null)
        val at = r.pos
        val units = r.u(32)
        val scale = r.u(32)
        return Sps(rbsp, headerAt, at, if (units > 0 && scale > 0) scale / (2.0 * units) else null)
    }

    private fun scalingList(r: Bits, size: Int) {
        var last = 8L
        var next = 8L
        repeat(size) {
            if (next != 0L) next = (last + r.se() + 256) % 256
            if (next != 0L) last = next
        }
    }

    private fun startCodeLength(nal: ByteArray): Int = when {
        nal.size > 4 && nal[0] == ZERO && nal[1] == ZERO && nal[2] == ZERO && nal[3] == ONE -> 4
        nal.size > 3 && nal[0] == ZERO && nal[1] == ZERO && nal[2] == ONE -> 3
        else -> 0
    }

    private const val ZERO: Byte = 0
    private const val ONE: Byte = 1

    /** The NAL unit's bytes from [from] without its emulation-prevention bytes (00 00 03). */
    private fun unescape(nal: ByteArray, from: Int): ByteArray {
        val out = ByteArrayOutputStream(nal.size)
        var zeros = 0
        for (i in from until nal.size) {
            val b = nal[i].toInt() and 0xff
            if (zeros >= 2 && b == 3) {
                zeros = 0
                continue
            }
            out.write(b)
            zeros = if (b == 0) zeros + 1 else 0
        }
        return out.toByteArray()
    }

    /** [rbsp] as a NAL unit's bytes: 03 after any two zeros that a byte up to 03 follows, and after a last zero. */
    private fun escape(rbsp: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(rbsp.size + 8)
        var zeros = 0
        for (byte in rbsp) {
            val b = byte.toInt() and 0xff
            if (zeros >= 2 && b <= 3) {
                out.write(3)
                zeros = 0
            }
            out.write(b)
            zeros = if (b == 0) zeros + 1 else 0
        }
        if (zeros > 0) out.write(3)
        return out.toByteArray()
    }

    /** [value]'s 32 bits into [data] from bit [bit] on. */
    private fun write(data: ByteArray, bit: Int, value: Long) {
        for (i in 0 until 32) {
            val at = bit + i
            val mask = 1 shl (7 - (at and 7))
            val old = data[at ushr 3].toInt()
            data[at ushr 3] = (if ((value ushr (31 - i)) and 1L == 1L) old or mask else old and mask.inv()).toByte()
        }
    }
}
