package com.auralis.offlineplayer.core.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.auralis.offlineplayer.core.model.EqState
import com.auralis.offlineplayer.core.model.ReplayGainMode
import java.nio.ByteBuffer
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

data class DspRuntimeConfig(
    val preampDb: Float = 0f,
    val balance: Float = 0f,
    val monoAudio: Boolean = false,
    val replayGainDb: Float = 0f,
    val limiterEnabled: Boolean = true,
) {
    val isBypass: Boolean
        get() = preampDb == 0f && balance == 0f && !monoAudio && replayGainDb == 0f

    companion object {
        fun from(
            eq: EqState,
            trackReplayGainDb: Float? = null,
            albumReplayGainDb: Float? = null,
        ): DspRuntimeConfig {
            val rgRaw = when (eq.replayGainMode) {
                ReplayGainMode.OFF -> 0f
                ReplayGainMode.TRACK -> (trackReplayGainDb ?: 0f) + eq.replayGainPreampDb
                ReplayGainMode.ALBUM -> (albumReplayGainDb ?: trackReplayGainDb ?: 0f) + eq.replayGainPreampDb
            }
            return DspRuntimeConfig(
                preampDb = eq.preampDb.coerceIn(-12f, 12f),
                balance = eq.balance.coerceIn(-1f, 1f),
                monoAudio = eq.monoAudio,
                replayGainDb = rgRaw.coerceIn(-18f, 12f),
                limiterEnabled = eq.limiterEnabled,
            )
        }
    }
}

object PcmSampleKernel {
    fun dbToLinear(db: Float): Float = 10.0.pow((db / 20.0)).toFloat()

    fun softLimit(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample.coerceIn(-1f, 1f)
        val absVal = if (sample < 0f) -sample else sample
        if (absVal <= 0.92f) return sample
        return tanh(sample.toDouble()).toFloat().coerceIn(-1f, 1f)
    }

    fun processStereoFrame(
        left: Float,
        right: Float,
        config: DspRuntimeConfig,
    ): Pair<Float, Float> {
        if (config.isBypass) return left to right
        val gain = dbToLinear(config.preampDb + config.replayGainDb)
        var l = left * gain
        var r = right * gain
        if (config.monoAudio) {
            val mid = (l + r) * 0.5f
            l = mid
            r = mid
        }
        val b = config.balance.coerceIn(-1f, 1f)
        val leftGain = if (b > 0f) 1f - b else 1f
        val rightGain = if (b < 0f) 1f + b else 1f
        l = softLimit(l * leftGain, config.limiterEnabled)
        r = softLimit(r * rightGain, config.limiterEnabled)
        return l to r
    }
}

@UnstableApi
class AuralisDspAudioProcessor : BaseAudioProcessor() {
    @Volatile
    private var config: DspRuntimeConfig = DspRuntimeConfig()

    fun updateConfig(next: DspRuntimeConfig) {
        config = next
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun isActive(): Boolean = super.isActive() && !config.isBypass

    override fun queueInput(inputBuffer: ByteBuffer) {
        val cfg = config
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return
        val out = replaceOutputBuffer(remaining)

        if (inputAudioFormat.channelCount == 2) {
            while (inputBuffer.remaining() >= 4) {
                val l = inputBuffer.short / 32768f
                val r = inputBuffer.short / 32768f
                val (pl, pr) = PcmSampleKernel.processStereoFrame(l, r, cfg)
                out.putShort((pl * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
                out.putShort((pr * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        } else {
            val gain = PcmSampleKernel.dbToLinear(cfg.preampDb + cfg.replayGainDb)
            while (inputBuffer.remaining() >= 2) {
                val s = PcmSampleKernel.softLimit((inputBuffer.short / 32768f) * gain, cfg.limiterEnabled)
                out.putShort((s * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        }
        out.flip()
    }
}
