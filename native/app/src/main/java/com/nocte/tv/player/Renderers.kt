package com.nocte.tv.player

import android.content.Context
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import com.nocte.tv.Out
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.render.AssRenderer
import org.json.JSONObject
import java.nio.ByteBuffer
import java.util.Locale

/**
 * How Dolby Vision profile 8 plays (PlayerArgs.dv). On a display without Dolby Vision (the household's
 * Frame: HDR10 and HDR10+) Media3 picks the HEVC decoder for the HDR10 base layer but still configures it
 * with the Dolby profile (MediaFormat "profile" 256, MediaCodecVideoRenderer.getMediaFormat in 1.11.1);
 * Kodi plays such a file as plain HEVC.
 */
enum class DvPlay {
    /** The HDR10 base layer on the HEVC decoder, configured as a plain HEVC file is: no Dolby profile (Kodi's way). */
    HEVC,
    /** Media3's own: the HEVC decoder where the display lacks Dolby Vision, told the Dolby profile all the same. */
    MEDIA3,
    /** The device's Dolby Vision decoder, whatever the display takes. */
    DOLBY;

    companion object {
        /** The switch's value; "auto" is Kodi's way where the display lacks Dolby Vision, Media3's where it has it. */
        fun of(value: String, displayDolbyVision: Boolean): DvPlay = when (value) {
            "hevc" -> HEVC
            "media3" -> MEDIA3
            "dolby" -> DOLBY
            else -> if (displayDolbyVision) MEDIA3 else HEVC
        }
    }
}

/**
 * The platform's decoders first (and passthrough, which Media3 decides from the HDMI sink's capabilities),
 * then FFmpeg for what neither takes: DTS for a soundbar without DTS. Named here, not found by reflection,
 * so R8 keeps it. [dv]: how Dolby Vision plays; [pcmOnly]: the sound always decoded in the device (the
 * PlayerArgs.audio switch); [ass]: libass's renderer, which the subtitles' delay moves as it moves the
 * other lines; [fixTiming]: an H.264 header's absurd frame rate mended to [frameRate], the rate the display was
 * switched to (VideoTiming, the PlayerArgs.vui switch).
 */
@OptIn(UnstableApi::class)
class NocteRenderers(
    context: Context,
    private val dv: DvPlay = DvPlay.HEVC,
    private val pcmOnly: Boolean = false,
    private val ass: AssHandler? = null,
    private val fixTiming: Boolean = true,
    private val frameRate: () -> Float = { 0f },
) : DefaultRenderersFactory(context) {
    /** Retraso del audio (Sincronización), in µs: positive, the sound comes later than the picture. */
    @Volatile
    var audioDelayUs = 0L
    /** Retraso de los subtítulos, in µs: positive, the lines come later. */
    @Volatile
    var subtitleDelayUs = 0L
    /** What the video decoder puts out (its colours, HDR metadata) once it says: the report's video_output. */
    @Volatile
    var videoOutput: JSONObject? = null
        private set

    // Media3's own video renderer (DefaultRenderersFactory's settings: its codec adapter, 50 drops to tell),
    // with Dolby Vision as [dv] says
    override fun buildVideoRenderers(
        context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean, eventHandler: Handler, eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long, out: ArrayList<Renderer>,
    ) {
        val builder = MediaCodecVideoRenderer.Builder(context)
            .setCodecAdapterFactory(getCodecAdapterFactory())
            .setMediaCodecSelector(mediaCodecSelector)
            .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
            .setEnableDecoderFallback(enableDecoderFallback)
            .setEventHandler(eventHandler)
            .setEventListener(eventListener)
            .setMaxDroppedFramesToNotify(MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
        out.add(VideoRenderer(builder, context.applicationContext, dv, fixTiming, frameRate) { videoOutput = it })
    }

    // The player's clock is the sound's: told the sound is further on than it is, the picture goes ahead of it
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink? =
        super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)?.let { DelayedSink(it, pcmOnly) { audioDelayUs } }

    // The lines are worked out at a moment earlier or later than the picture's
    override fun buildTextRenderers(context: Context, output: TextOutput, outputLooper: Looper, extensionRendererMode: Int,
                                    out: ArrayList<Renderer>) {
        val built = ArrayList<Renderer>()
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, built)
        built.mapTo(out) { DelayedText(it) { subtitleDelayUs } }
    }

    // libass draws its lines at the moment its renderer is given (AssRenderer: the playback's): the same delay moves it
    override fun buildMiscellaneousRenderers(context: Context, eventHandler: Handler, extensionRendererMode: Int,
                                             out: ArrayList<Renderer>) {
        super.buildMiscellaneousRenderers(context, eventHandler, extensionRendererMode, out)
        ass?.let { handler -> out.add(DelayedText(AssRenderer(handler)) { subtitleDelayUs }) }
    }

    override fun buildAudioRenderers(
        context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean, audioSink: AudioSink, eventHandler: Handler,
        eventListener: AudioRendererEventListener, out: ArrayList<Renderer>,
    ) {
        super.buildAudioRenderers(context, EXTENSION_RENDERER_MODE_OFF, mediaCodecSelector, enableDecoderFallback,
            audioSink, eventHandler, eventListener, out)
        out.add(FfmpegAudioRenderer(eventHandler, eventListener, audioSink))
    }
}

/**
 * Media3's video renderer with Dolby Vision as [dv] says, telling what the decoder puts out: whether the
 * picture leaves it as HDR10 (BT.2020, PQ) is what the TV's HDR turns on.
 */
@OptIn(UnstableApi::class)
private class VideoRenderer(
    builder: MediaCodecVideoRenderer.Builder,
    private val appContext: Context,
    private val dv: DvPlay,
    private val fixTiming: Boolean,
    private val frameRate: () -> Float,
    private val onOutput: (JSONObject) -> Unit,
) : MediaCodecVideoRenderer(builder) {

    // An H.264 header stating an absurd frame rate made the Streamer's chip keep 2 frames in 5 (VideoTiming): the
    // decoder is given one stating the rate the display was switched to, and that rate as the format's
    override fun onInputFormatChanged(formatHolder: FormatHolder): DecoderReuseEvaluation? {
        formatHolder.format?.let { format -> timed(format)?.let { formatHolder.format = it } }
        return super.onInputFormatChanged(formatHolder)
    }

    private fun timed(format: Format): Format? {
        if (!fixTiming || format.sampleMimeType != MimeTypes.VIDEO_H264) return null
        val fps = frameRate().takeIf { it > 0f } ?: format.frameRate.takeIf { it > 0f } ?: return null
        var stated: Double? = null
        val data = format.initializationData.map { csd ->
            VideoTiming.corrected(csd, fps)?.also { stated = VideoTiming.declaredFps(csd) } ?: csd
        }
        val was = stated ?: return null
        Out.i("player: the video's header states ${String.format(Locale.ROOT, "%.3f", was)} fps; the decoder is told $fps")
        return format.buildUpon().setInitializationData(data)
            .apply { if (format.frameRate <= 0f) setFrameRate(fps) }
            .build()
    }

    override fun getDecoderInfos(mediaCodecSelector: MediaCodecSelector, format: Format, requiresSecureDecoder: Boolean): List<MediaCodecInfo> {
        if (dv == DvPlay.DOLBY && format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION) {
            val own = MediaCodecUtil.getDecoderInfosSoftMatch(mediaCodecSelector, format, requiresSecureDecoder, configuration.tunneling)
            if (own.isNotEmpty()) return MediaCodecUtil.getDecoderInfosSortedByFormatSupport(appContext, own, format)
        }
        return super.getDecoderInfos(mediaCodecSelector, format, requiresSecureDecoder)
    }

    override fun getMediaFormat(format: Format, codecMimeType: String, codecMaxValues: CodecMaxValues, codecOperatingRate: Float,
                                deviceNeedsNoPostProcessWorkaround: Boolean, tunnelingAudioSessionId: Int): MediaFormat {
        // The HEVC decoder reads the base layer's own profile (Main 10) from the stream, as for any HEVC file
        val base = dv == DvPlay.HEVC && format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION && codecMimeType != MimeTypes.VIDEO_DOLBY_VISION
        // Before Android 10 a key once set stays: Media3 is not told Dolby Vision's codecs, whose profile it would set
        val told = if (base && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) format.buildUpon().setCodecs(null).build() else format
        val mediaFormat = super.getMediaFormat(told, codecMimeType, codecMaxValues, codecOperatingRate,
            deviceNeedsNoPostProcessWorkaround, tunnelingAudioSessionId)
        if (base && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mediaFormat.removeKey(MediaFormat.KEY_PROFILE)
            mediaFormat.removeKey(MediaFormat.KEY_LEVEL)
        }
        return mediaFormat
    }

    override fun onOutputFormatChanged(format: Format, mediaFormat: MediaFormat?) {
        super.onOutputFormatChanged(format, mediaFormat)
        if (mediaFormat != null) runCatching { onOutput(outputJson(mediaFormat).put("dv", dv.name.lowercase())) }
    }

    private fun outputJson(media: MediaFormat): JSONObject {
        fun int(key: String) = if (media.containsKey(key)) runCatching { media.getInteger(key) }.getOrDefault(-1) else -1
        return JSONObject()
            .put("mime", media.getString(MediaFormat.KEY_MIME) ?: "")
            .put("size", "${int(MediaFormat.KEY_WIDTH)}x${int(MediaFormat.KEY_HEIGHT)}")
            .put("color_format", int(MediaFormat.KEY_COLOR_FORMAT))
            // 1 BT.709, 6 BT.2020; 3 SDR, 6 PQ (ST 2084), 7 HLG; 1 full, 2 limited
            .put("standard", int(MediaFormat.KEY_COLOR_STANDARD))
            .put("transfer", int(MediaFormat.KEY_COLOR_TRANSFER))
            .put("range", int(MediaFormat.KEY_COLOR_RANGE))
            .put("hdr_static_info", media.containsKey(MediaFormat.KEY_HDR_STATIC_INFO))
            .put("hdr10_plus_info", media.containsKey(MediaFormat.KEY_HDR10_PLUS_INFO))
    }
}

/**
 * The sound's delay (Sincronización) and what reaches the soundbar. Not tunneled, Media3 shows each frame
 * at the sound's position, so a position told [delayUs] further on puts the picture that much ahead of the
 * sound. Tunneled, the SoC shows each frame as the sound's own timestamps reach it and the position moves
 * nothing: the delay goes into the timestamps instead (the AV-sync header DefaultAudioSink writes each
 * buffer's with), so a sample of moment t plays with the frame of t + delay. [pcmOnly]: no encoded format
 * passes through, so everything is decoded in the device.
 */
@OptIn(UnstableApi::class)
private class DelayedSink(sink: AudioSink, private val pcmOnly: Boolean, private val delayUs: () -> Long) : ForwardingAudioSink(sink) {
    @Volatile
    private var tunneling = false

    override fun enableTunnelingV21() {
        super.enableTunnelingV21()
        tunneling = true
    }

    override fun disableTunneling() {
        super.disableTunneling()
        tunneling = false
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean =
        super.handleBuffer(buffer, if (tunneling) presentationTimeUs + delayUs() else presentationTimeUs, encodedAccessUnitCount)

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val position = super.getCurrentPositionUs(sourceEnded)
        val delay = delayUs()
        return if (tunneling || position == AudioSink.CURRENT_POSITION_NOT_SET || delay == 0L) position
        else (position + delay).coerceAtLeast(0L)
    }

    override fun supportsFormat(format: Format): Boolean = (!pcmOnly || isPcm(format)) && super.supportsFormat(format)

    override fun getFormatSupport(format: Format): Int =
        if (pcmOnly && !isPcm(format)) AudioSink.SINK_FORMAT_UNSUPPORTED else super.getFormatSupport(format)

    private fun isPcm(format: Format) = format.sampleMimeType == MimeTypes.AUDIO_RAW
}

/** A subtitle renderer working out its lines [delayUs] before playback's moment: positive, they come later. */
@OptIn(UnstableApi::class)
private class DelayedText(renderer: Renderer, private val delayUs: () -> Long) : ForwardingRenderer(renderer) {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) = super.render(positionUs - delayUs(), elapsedRealtimeUs)

    override fun getDurationToProgressUs(positionUs: Long, elapsedRealtimeUs: Long): Long =
        super.getDurationToProgressUs(positionUs - delayUs(), elapsedRealtimeUs)
}
