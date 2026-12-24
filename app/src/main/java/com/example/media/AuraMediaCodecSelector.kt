package com.example.media

import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.data.model.DecoderMode

/**
 * Custom [MediaCodecSelector] enforcing separate or coupled [DecoderMode] policies
 * for video and audio streams:
 *  - [DecoderMode.HARDWARE]: Strictly prefers hardware-accelerated MediaCodec decoders.
 *  - [DecoderMode.HW_PLUS]: Prefers hardware acceleration with seamless adaptive software fallback.
 *  - [DecoderMode.SOFTWARE]: Prioritizes software decoders (`c2.android.*`, `OMX.google.*`) first,
 *    ideal for multi-language audio tracks, Hi10P, or tricky container streams.
 */
@UnstableApi
class AuraMediaCodecSelector(
    private val videoDecoderMode: DecoderMode,
    private val audioDecoderMode: DecoderMode,
    private val delegate: MediaCodecSelector = MediaCodecSelector.DEFAULT
) : MediaCodecSelector {

    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean
    ): MutableList<MediaCodecInfo> {
        val allInfos = delegate.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder
        )
        val mode = when {
            MimeTypes.isAudio(mimeType) -> audioDecoderMode
            MimeTypes.isVideo(mimeType) -> videoDecoderMode
            else -> videoDecoderMode
        }
        return reorderCodecs(allInfos, mode).toMutableList()
    }

    companion object {
        fun reorderCodecs(
            codecs: List<MediaCodecInfo>,
            mode: DecoderMode
        ): List<MediaCodecInfo> {
            if (codecs.isEmpty()) return emptyList()
            val (software, rawHardware) = codecs.partition { info ->
                info.softwareOnly || isSoftwareCodecName(info.name)
            }
            val hardware = rawHardware.sortedWith(
                compareByDescending<MediaCodecInfo> { it.hardwareAccelerated }
                    .thenByDescending { it.vendor }
            )
            return when (mode) {
                DecoderMode.HARDWARE -> hardware + software
                DecoderMode.HW_PLUS -> hardware + software
                DecoderMode.SOFTWARE -> software + hardware
            }
        }

        fun isSoftwareCodecName(codecName: String?): Boolean {
            if (codecName.isNullOrBlank()) return false
            val lower = codecName.lowercase()
            return lower.startsWith("c2.android.") ||
                lower.startsWith("omx.google.") ||
                lower.contains("ffmpeg") ||
                lower.contains(".sw.") ||
                lower.contains(".soft.") ||
                lower.endsWith(".sw")
        }

        fun formatDecoderDisplay(codecName: String?): String {
            if (codecName.isNullOrBlank()) return "Auto"
            val tag = if (isSoftwareCodecName(codecName)) "SW" else "HW"
            return "$codecName ($tag)"
        }
    }
}
