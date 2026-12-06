package com.mochyy.mochymusic.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Global real-time Karaoke state observed by both the DSP AudioProcessor and PlayerActionMenu UI.
 * - enabled: toggles real-time vocal removal without interrupting playback
 * - vocalLevel: 0.0f = maximum vocal removal (pure instrumental), 1.0f = original vocals
 */
object SwaraKaraokeState {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _vocalLevel = MutableStateFlow(0f)
    val vocalLevel: StateFlow<Float> = _vocalLevel.asStateFlow()

    fun setEnabled(on: Boolean) {
        _enabled.value = on
    }

    fun setVocalLevel(level: Float) {
        _vocalLevel.value = level.coerceIn(0f, 1f)
    }
}

/**
 * Studio-Grade Real-Time Karaoke Vocal Remover v2 for ExoPlayer (16-bit Stereo PCM).
 *
 * Uses a Cascaded 4th-Order (24 dB/oct) Linkwitz-Riley Low-Pass filter at 135 Hz on the Mid channel:
 * - Preserves deep bass & kick drum (< 135 Hz) cleanly so the instrumental stays warm and punchy
 * - Completely cancels center-panned vocals AND sibilance (135 Hz - 20 kHz) on the Mid channel
 * - Applies adaptive Stereo Side makeup boost (+55%) with smooth tanh soft-limiting so the music
 *   remains full, wide, loud, and distortion-free.
 */
@UnstableApi
class KaraokeVocalRemoverAudioProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100

    // Cascaded 4th-order Low-Pass (~135 Hz, two 2nd-order Butterworth stages = 24 dB/oct steep cut)
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f
    private var a1 = 0f; private var a2 = 0f

    // Stage 1 filter state
    private var s1x1 = 0f; private var s1x2 = 0f; private var s1y1 = 0f; private var s1y2 = 0f
    // Stage 2 filter state
    private var s2x1 = 0f; private var s2x2 = 0f; private var s2y1 = 0f; private var s2y2 = 0f

    // Click-free crossfade mix ramp
    private var smoothMix = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        computeLowPass(sampleRate.toDouble(), cutoffHz = 135.0)
        resetFilterState()
        return inputAudioFormat
    }

    private fun computeLowPass(fs: Double, cutoffHz: Double) {
        val q = 1.0 / sqrt(2.0)
        val w0 = 2.0 * PI * cutoffHz / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = (((1.0 - cosW0) / 2.0) / a0).toFloat()
        b1 = ((1.0 - cosW0) / a0).toFloat()
        b2 = (((1.0 - cosW0) / 2.0) / a0).toFloat()
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    private fun resetFilterState() {
        s1x1 = 0f; s1x2 = 0f; s1y1 = 0f; s1y2 = 0f
        s2x1 = 0f; s2x2 = 0f; s2y1 = 0f; s2y2 = 0f
    }

    override fun onFlush() = resetFilterState()

    override fun onReset() {
        resetFilterState()
        smoothMix = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val targetMix = if (SwaraKaraokeState.enabled.value) {
            (1f - SwaraKaraokeState.vocalLevel.value).coerceIn(0f, 1f)
        } else {
            0f
        }

        if (targetMix <= 0.0001f && smoothMix <= 0.0001f) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        val frameCount = remaining / 4
        val rampStep = 1f / (sampleRate * 0.03f).coerceAtLeast(64f)

        for (i in 0 until frameCount) {
            val l = inputBuffer.short.toFloat() / 32768f
            val r = inputBuffer.short.toFloat() / 32768f

            if (smoothMix < targetMix) {
                smoothMix = (smoothMix + rampStep).coerceAtMost(targetMix)
            } else if (smoothMix > targetMix) {
                smoothMix = (smoothMix - rampStep).coerceAtLeast(targetMix)
            }

            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f

            // 4th-order steep 24 dB/oct Low-Pass at 135 Hz: keeps pure sub-bass/kick, strips ALL vocals & sibilance
            val y1 = b0 * mid + b1 * s1x1 + b2 * s1x2 - a1 * s1y1 - a2 * s1y2
            s1x2 = s1x1; s1x1 = mid
            s1y2 = s1y1; s1y1 = y1

            val subBass = b0 * y1 + b1 * s2x1 + b2 * s2x2 - a1 * s2y1 - a2 * s2y2
            s2x2 = s2x1; s2x1 = y1
            s2y2 = s2y1; s2y1 = subBass

            // Pure bass-only Mid + lush boosted Stereo Side instrumental
            val karaokeMid = subBass * 0.92f
            val karaokeSide = side * (1f + 0.58f * smoothMix)

            val newMid = mid + (karaokeMid - mid) * smoothMix
            // Soft tanh limiter prevents clipping while keeping instrumental energetic
            val outL = tanh(((newMid + karaokeSide) * (1f + 0.14f * smoothMix)).toDouble()).toFloat().coerceIn(-0.999f, 0.999f)
            val outR = tanh(((newMid - karaokeSide) * (1f + 0.14f * smoothMix)).toDouble()).toFloat().coerceIn(-0.999f, 0.999f)

            out.putShort((outL * 32767f).toInt().toShort())
            out.putShort((outR * 32767f).toInt().toShort())
        }
        out.flip()
    }
}
