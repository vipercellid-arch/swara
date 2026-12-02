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

/**
 * Global real-time Karaoke state observed by both the DSP AudioProcessor and PlayerActionMenu UI.
 * - enabled: toggles real-time vocal removal without interrupting playback
 * - vocalLevel: 0.0f = full vocal removal (pure instrumental), 1.0f = original vocals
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
 * Real-Time Frequency-Selective Mid/Side Karaoke Vocal Remover for ExoPlayer (16-bit Stereo PCM).
 *
 * Preserves:
 * - Low frequencies (< 180 Hz) on the Mid channel so bass & kick drum remain punchy and full
 * - High frequencies (> 4500 Hz) sparkle so hi-hats & cymbals stay crisp
 * - All Stereo Side information (guitars, synths, pads, strings, backing instruments)
 *
 * Cancels:
 * - Center-panned vocal band (180 Hz - 4500 Hz) proportionally to (1 - vocalLevel) with smooth
 *   auto makeup gain so the instrumental never sounds quiet or thin.
 */
@UnstableApi
class KaraokeVocalRemoverAudioProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channels = 2

    // 2nd-order Butterworth Biquad Low-Pass (~180 Hz) for bass retention on Mid channel
    private var lpB0 = 0f; private var lpB1 = 0f; private var lpB2 = 0f
    private var lpA1 = 0f; private var lpA2 = 0f
    private var lpX1 = 0f; private var lpX2 = 0f
    private var lpY1 = 0f; private var lpY2 = 0f

    // 2nd-order Butterworth Biquad High-Pass (~4500 Hz) for cymbal/air retention on Mid channel
    private var hpB0 = 0f; private var hpB1 = 0f; private var hpB2 = 0f
    private var hpA1 = 0f; private var hpA2 = 0f
    private var hpX1 = 0f; private var hpX2 = 0f
    private var hpY1 = 0f; private var hpY2 = 0f

    // Smooth gain ramp to prevent clicks when toggling Karaoke mid-song
    private var smoothMix = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channels = inputAudioFormat.channelCount
        computeFilters(sampleRate.toDouble())
        resetFilterState()
        return inputAudioFormat
    }

    private fun computeFilters(fs: Double) {
        val q = 1.0 / sqrt(2.0)

        // Low-pass at 180 Hz
        val w0Lp = 2.0 * PI * 180.0 / fs
        val cosLp = cos(w0Lp)
        val alphaLp = sin(w0Lp) / (2.0 * q)
        val a0Lp = 1.0 + alphaLp
        lpB0 = (((1.0 - cosLp) / 2.0) / a0Lp).toFloat()
        lpB1 = ((1.0 - cosLp) / a0Lp).toFloat()
        lpB2 = (((1.0 - cosLp) / 2.0) / a0Lp).toFloat()
        lpA1 = ((-2.0 * cosLp) / a0Lp).toFloat()
        lpA2 = ((1.0 - alphaLp) / a0Lp).toFloat()

        // High-pass at 4500 Hz
        val w0Hp = 2.0 * PI * 4500.0 / fs
        val cosHp = cos(w0Hp)
        val alphaHp = sin(w0Hp) / (2.0 * q)
        val a0Hp = 1.0 + alphaHp
        hpB0 = (((1.0 + cosHp) / 2.0) / a0Hp).toFloat()
        hpB1 = ((-(1.0 + cosHp)) / a0Hp).toFloat()
        hpB2 = (((1.0 + cosHp) / 2.0) / a0Hp).toFloat()
        hpA1 = ((-2.0 * cosHp) / a0Hp).toFloat()
        hpA2 = ((1.0 - alphaHp) / a0Hp).toFloat()
    }

    private fun resetFilterState() {
        lpX1 = 0f; lpX2 = 0f; lpY1 = 0f; lpY2 = 0f
        hpX1 = 0f; hpX2 = 0f; hpY1 = 0f; hpY2 = 0f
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

        val targetMix = if (SwaraKaraokeState.enabled.value) {
            (1f - SwaraKaraokeState.vocalLevel.value).coerceIn(0f, 1f)
        } else {
            0f
        }

        // Fast-path passthrough when Karaoke is completely off and ramp settled
        if (targetMix <= 0.0001f && smoothMix <= 0.0001f) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        val frameCount = remaining / 4 // 2 channels * 2 bytes
        val rampStep = 1f / (sampleRate * 0.03f).coerceAtLeast(64f) // ~30ms click-free crossfade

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

            // Extract bass (< 180 Hz) from Mid
            val bass = lpB0 * mid + lpB1 * lpX1 + lpB2 * lpX2 - lpA1 * lpY1 - lpA2 * lpY2
            lpX2 = lpX1; lpX1 = mid
            lpY2 = lpY1; lpY1 = bass

            // Extract air/hi-hat (> 4500 Hz) from Mid
            val air = hpB0 * mid + hpB1 * hpX1 + hpB2 * hpX2 - hpA1 * hpY1 - hpA2 * hpY2
            hpX2 = hpX1; hpX1 = mid
            hpY2 = hpY1; hpY1 = air

            // Reconstruct vocal-removed Mid: keep punchy bass + subtle air, cancel center vocals
            val karaokeMid = bass * 0.96f + air * 0.42f
            // Auto makeup gain on Side to keep instrumental lush & loud
            val karaokeSide = side * (1f + 0.38f * smoothMix)

            val newMid = mid + (karaokeMid - mid) * smoothMix
            val outL = (newMid + karaokeSide).coerceIn(-0.999f, 0.999f)
            val outR = (newMid - karaokeSide).coerceIn(-0.999f, 0.999f)

            out.putShort((outL * 32767f).toInt().toShort())
            out.putShort((outR * 32767f).toInt().toShort())
        }
        out.flip()
    }
}
