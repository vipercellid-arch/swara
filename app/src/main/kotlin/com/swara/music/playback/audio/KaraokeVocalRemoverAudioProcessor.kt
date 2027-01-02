package com.swara.music.playback.audio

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
 * Studio-Grade Stereo-Preserving Karaoke Vocal Remover v3 for ExoPlayer (16-bit Stereo PCM).
 *
 * Uses 3-band Mid-Side frequency-selective vocal attenuation:
 * - Low Mid (< 240 Hz): preserved 100% so kick & bass stay warm and centered
 * - Vocal Mid (240 Hz - 4200 Hz): smoothly attenuated on Mid channel only
 * - High Air Mid (> 4200 Hz): partially preserved so cymbals/hi-hats stay crisp
 * - Stereo Side (L - R): preserved cleanly with gentle stereo width (+18%) without 180-deg mono collapse
 */
@UnstableApi
class KaraokeVocalRemoverAudioProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100

    // 2nd-order Butterworth Low-Pass at 240 Hz (separates bass from vocals)
    private var lpLowB0 = 0f; private var lpLowB1 = 0f; private var lpLowB2 = 0f
    private var lpLowA1 = 0f; private var lpLowA2 = 0f
    private var lowX1 = 0f; private var lowX2 = 0f; private var lowY1 = 0f; private var lowY2 = 0f

    // 2nd-order Butterworth Low-Pass at 4200 Hz (separates vocals from upper air/cymbals)
    private var lpHighB0 = 0f; private var lpHighB1 = 0f; private var lpHighB2 = 0f
    private var lpHighA1 = 0f; private var lpHighA2 = 0f
    private var highX1 = 0f; private var highX2 = 0f; private var highY1 = 0f; private var highY2 = 0f

    private var smoothMix = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val low = computeButterworthLowPass(sampleRate.toDouble(), 240.0)
        lpLowB0 = low[0]; lpLowB1 = low[1]; lpLowB2 = low[2]; lpLowA1 = low[3]; lpLowA2 = low[4]
        val high = computeButterworthLowPass(sampleRate.toDouble(), 4200.0)
        lpHighB0 = high[0]; lpHighB1 = high[1]; lpHighB2 = high[2]; lpHighA1 = high[3]; lpHighA2 = high[4]
        resetFilterState()
        return inputAudioFormat
    }

    private fun computeButterworthLowPass(fs: Double, cutoffHz: Double): FloatArray {
        val safeCutoff = cutoffHz.coerceAtMost(fs * 0.45)
        val q = 1.0 / sqrt(2.0)
        val w0 = 2.0 * PI * safeCutoff / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        return floatArrayOf(
            (((1.0 - cosW0) / 2.0) / a0).toFloat(),
            ((1.0 - cosW0) / a0).toFloat(),
            (((1.0 - cosW0) / 2.0) / a0).toFloat(),
            ((-2.0 * cosW0) / a0).toFloat(),
            ((1.0 - alpha) / a0).toFloat(),
        )
    }

    private fun resetFilterState() {
        lowX1 = 0f; lowX2 = 0f; lowY1 = 0f; lowY2 = 0f
        highX1 = 0f; highX2 = 0f; highY1 = 0f; highY2 = 0f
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

            // Band 1: Sub-bass & warm low-end (< 240 Hz)
            val lowMid = lpLowB0 * mid + lpLowB1 * lowX1 + lpLowB2 * lowX2 - lpLowA1 * lowY1 - lpLowA2 * lowY2
            lowX2 = lowX1; lowX1 = mid
            lowY2 = lowY1; lowY1 = lowMid

            // Band 1+2: Up to 4200 Hz
            val below4200 = lpHighB0 * mid + lpHighB1 * highX1 + lpHighB2 * highX2 - lpHighA1 * highY1 - lpHighA2 * highY2
            highX2 = highX1; highX1 = mid
            highY2 = highY1; highY1 = below4200

            val vocalBand = below4200 - lowMid
            val airBand = mid - below4200

            // Attenuate center vocal band only; keep stereo bass & natural air so earphones stay rich stereo
            val karaokeMid = lowMid + vocalBand * (1f - smoothMix * 0.90f) + airBand * (1f - smoothMix * 0.42f)
            val karaokeSide = side * (1f + smoothMix * 0.18f)

            val wetL = karaokeMid + karaokeSide
            val wetR = karaokeMid - karaokeSide

            val finalL = tanh((l * (1f - smoothMix) + wetL * smoothMix).toDouble()).toFloat()
            val finalR = tanh((r * (1f - smoothMix) + wetR * smoothMix).toDouble()).toFloat()

            out.putShort((finalL * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            out.putShort((finalR * 32767f).toInt().coerceIn(-32768, 32767).toShort())
        }
        out.flip()
    }
}
