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
import kotlin.math.abs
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
 * Swara v2.7.5 Studio-Grade Real-Time Vocal Remover v4 (16-bit Stereo PCM, zero-latency).
 *
 * Combines:
 * 1. Linkwitz-Riley 4th-order cascaded Mid-Side separation (200 Hz low-bass preservation & 5400 Hz upper air)
 * 2. Center-Dominance Adaptive Spectral Attenuation (cancels centered lead vocals + mono reverb tails)
 * 3. Dual Vocal Formant Band-Reject Notches (1150 Hz & 2850 Hz) on residual Mid energy so vocals drop
 *    dramatically at 0% while keeping kick, bass, and stereo instruments punchy and natural.
 */
@UnstableApi
class KaraokeVocalRemoverAudioProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100

    // Cascaded 2x2nd-order Butterworth Low-Pass at 200 Hz (4th-order Linkwitz-Riley bass split)
    private var lpLow = FloatArray(5)
    private var low1X1 = 0f; private var low1X2 = 0f; private var low1Y1 = 0f; private var low1Y2 = 0f
    private var low2X1 = 0f; private var low2X2 = 0f; private var low2Y1 = 0f; private var low2Y2 = 0f

    // Cascaded 2x2nd-order Butterworth Low-Pass at 5400 Hz (upper air split)
    private var lpHigh = FloatArray(5)
    private var high1X1 = 0f; private var high1X2 = 0f; private var high1Y1 = 0f; private var high1Y2 = 0f
    private var high2X1 = 0f; private var high2X2 = 0f; private var high2Y1 = 0f; private var high2Y2 = 0f

    // Dual Vocal Formant Band-Stop Notches (1150 Hz & 2850 Hz) for residual center-vocal suppression
    private var notch1 = FloatArray(5)
    private var n1X1 = 0f; private var n1X2 = 0f; private var n1Y1 = 0f; private var n1Y2 = 0f
    private var notch2 = FloatArray(5)
    private var n2X1 = 0f; private var n2X2 = 0f; private var n2Y1 = 0f; private var n2Y2 = 0f

    // Fast RMS envelope trackers for adaptive center-dominance cancellation
    private var midEnv = 1e-5f
    private var sideEnv = 1e-5f
    private var smoothMix = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        lpLow = computeButterworthLowPass(sampleRate.toDouble(), 200.0)
        lpHigh = computeButterworthLowPass(sampleRate.toDouble(), 5400.0)
        notch1 = computeNotch(sampleRate.toDouble(), 1150.0, 1.4)
        notch2 = computeNotch(sampleRate.toDouble(), 2850.0, 1.6)
        resetFilterState()
        return inputAudioFormat
    }

    private fun computeButterworthLowPass(fs: Double, cutoffHz: Double): FloatArray {
        val safeCutoff = cutoffHz.coerceAtMost(fs * 0.45)
        val q = 1.0 / sqrt(2.0)
        val w0 = 2.0 * PI * safeCutoff / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val b0 = (1.0 - cosW0) / 2.0
        val b1 = 1.0 - cosW0
        val b2 = (1.0 - cosW0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return floatArrayOf(
            (b0 / a0).toFloat(),
            (b1 / a0).toFloat(),
            (b2 / a0).toFloat(),
            (a1 / a0).toFloat(),
            (a2 / a0).toFloat(),
        )
    }

    private fun computeNotch(fs: Double, freqHz: Double, q: Double): FloatArray {
        val safeFreq = freqHz.coerceAtMost(fs * 0.45)
        val w0 = 2.0 * PI * safeFreq / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        return floatArrayOf(
            (1.0 / a0).toFloat(),
            ((-2.0 * cosW0) / a0).toFloat(),
            (1.0 / a0).toFloat(),
            ((-2.0 * cosW0) / a0).toFloat(),
            ((1.0 - alpha) / a0).toFloat(),
        )
    }

    private fun resetFilterState() {
        low1X1 = 0f; low1X2 = 0f; low1Y1 = 0f; low1Y2 = 0f
        low2X1 = 0f; low2X2 = 0f; low2Y1 = 0f; low2Y2 = 0f
        high1X1 = 0f; high1X2 = 0f; high1Y1 = 0f; high1Y2 = 0f
        high2X1 = 0f; high2X2 = 0f; high2Y1 = 0f; high2Y2 = 0f
        n1X1 = 0f; n1X2 = 0f; n1Y1 = 0f; n1Y2 = 0f
        n2X1 = 0f; n2X2 = 0f; n2Y1 = 0f; n2Y2 = 0f
        midEnv = 1e-5f
        sideEnv = 1e-5f
    }

    override fun onFlush() {
        resetFilterState()
    }

    override fun onReset() {
        resetFilterState()
        smoothMix = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val enabled = SwaraKaraokeState.enabled.value
        val vocalLevel = SwaraKaraokeState.vocalLevel.value.coerceIn(0f, 1f)
        val targetMix = if (enabled) (1f - vocalLevel) else 0f

        val outputBuffer = replaceOutputBuffer(remaining)
        if (!enabled && smoothMix < 0.0005f) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val scale = 1f / 32768f
        val envAlpha = 0.015f

        while (inputBuffer.remaining() >= 4) {
            smoothMix += (targetMix - smoothMix) * 0.003f

            val left = inputBuffer.short.toFloat() * scale
            val right = inputBuffer.short.toFloat() * scale

            val mid = (left + right) * 0.5f
            val side = (left - right) * 0.5f

            // 4th-order low-pass at 200 Hz -> preserves kick & sub-bass completely
            val l1 = lpLow[0] * mid + lpLow[1] * low1X1 + lpLow[2] * low1X2 - lpLow[3] * low1Y1 - lpLow[4] * low1Y2
            low1X2 = low1X1; low1X1 = mid; low1Y2 = low1Y1; low1Y1 = l1
            val midLow = lpLow[0] * l1 + lpLow[1] * low2X1 + lpLow[2] * low2X2 - lpLow[3] * low2Y1 - lpLow[4] * low2Y2
            low2X2 = low2X1; low2X1 = l1; low2Y2 = low2Y1; low2Y1 = midLow

            // 4th-order low-pass at 5400 Hz -> isolates vocal band from upper air/cymbals
            val h1 = lpHigh[0] * mid + lpHigh[1] * high1X1 + lpHigh[2] * high1X2 - lpHigh[3] * high1Y1 - lpHigh[4] * high1Y2
            high1X2 = high1X1; high1X1 = mid; high1Y2 = high1Y1; high1Y1 = h1
            val midUpToAir = lpHigh[0] * h1 + lpHigh[1] * high2X1 + lpHigh[2] * high2X2 - lpHigh[3] * high2Y1 - lpHigh[4] * high2Y2
            high2X2 = high2X1; high2X1 = h1; high2Y2 = high2Y1; high2Y1 = midUpToAir

            val midVocalBand = midUpToAir - midLow
            val midAirBand = mid - midUpToAir

            // Adaptive center-dominance ratio: when centered vocal dominates over side, attenuate deeper
            midEnv += (abs(midVocalBand) - midEnv) * envAlpha
            sideEnv += (abs(side) - sideEnv) * envAlpha
            val centerRatio = (midEnv / (midEnv + sideEnv + 1e-5f)).coerceIn(0f, 1f)
            val adaptiveCancel = (smoothMix * (0.86f + 0.14f * centerRatio)).coerceIn(0f, 0.995f)

            // Apply dual vocal formant notch filters to residual mid vocal energy
            val nf1 = notch1[0] * midVocalBand + notch1[1] * n1X1 + notch1[2] * n1X2 - notch1[3] * n1Y1 - notch1[4] * n1Y2
            n1X2 = n1X1; n1X1 = midVocalBand; n1Y2 = n1Y1; n1Y1 = nf1
            val notchedVocal = notch2[0] * nf1 + notch2[1] * n2X1 + notch2[2] * n2X2 - notch2[3] * n2Y1 - notch2[4] * n2Y2
            n2X2 = n2X1; n2X1 = nf1; n2Y2 = n2Y1; n2Y1 = notchedVocal

            val vocalResidual = notchedVocal * (1f - adaptiveCancel)
            val airGain = 1f - smoothMix * 0.58f
            val processedMid = midLow * (1f + smoothMix * 0.10f) + vocalResidual + midAirBand * airGain

            // Gently widen stereo side so instruments stay rich without vocal bleed
            val processedSide = side * (1f + smoothMix * 0.24f)

            val outL = tanh((processedMid + processedSide).toDouble()).toFloat()
            val outR = tanh((processedMid - processedSide).toDouble()).toFloat()

            outputBuffer.putShort((outL * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            outputBuffer.putShort((outR * 32767f).toInt().coerceIn(-32768, 32767).toShort())
        }

        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }
}
