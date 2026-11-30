package com.dentarune.player.service

import android.util.LruCache
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.dentarune.player.data.model.VolumeNormalizationPreset
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

object VolumeNormalizationController {
    @Volatile
    var isEnabled: Boolean = false

    @Volatile
    var preset: VolumeNormalizationPreset = VolumeNormalizationPreset.NORMAL

    @Volatile
    var currentTrackId: Long = 0L

    @Volatile
    var currentTrackReplayGainDb: Float? = null

    private val trackResetGenerationCounter = AtomicLong(0L)
    val trackResetGeneration: Long
        get() = trackResetGenerationCounter.get()

    private val replayGainCache = LruCache<Long, Float>(256)
    private val replayGainRegex = Regex("""([+-]?\d+(?:[.,]\d+)?)""")

    fun parseReplayGainDbFromRawText(rawGain: String?): Float? {
        val text = rawGain?.trim().orEmpty()
        if (text.isEmpty()) return null
        val match = replayGainRegex.find(text) ?: return null
        val parsed = match.groupValues[1].replace(',', '.').toFloatOrNull() ?: return null
        return parsed.coerceIn(-18.0f, 15.0f)
    }

    fun cacheTrackReplayGain(trackId: Long, replayGainDb: Float) {
        if (trackId != 0L && replayGainDb.isFinite()) {
            val clamped = replayGainDb.coerceIn(-18.0f, 15.0f)
            synchronized(replayGainCache) {
                replayGainCache.put(trackId, clamped)
            }
            if (trackId == currentTrackId) {
                currentTrackReplayGainDb = clamped
            }
        }
    }

    fun onTrackChanged(trackId: Long) {
        currentTrackId = trackId
        currentTrackReplayGainDb = if (trackId != 0L) {
            synchronized(replayGainCache) { replayGainCache.get(trackId) }
        } else {
            null
        }
        trackResetGenerationCounter.incrementAndGet()
    }
}

@UnstableApi
class LoudnessNormalizingAudioProcessor : BaseAudioProcessor() {

    private var lastResetGeneration: Long = -1L
    private var runningRmsSquared: Double = 0.04
    private var currentLinearGain: Float = 1.0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        syncResetIfNeeded()
    }

    override fun onReset() {
        runningRmsSquared = 0.04
        currentLinearGain = 1.0f
        lastResetGeneration = VolumeNormalizationController.trackResetGeneration
    }

    private fun syncResetIfNeeded() {
        val gen = VolumeNormalizationController.trackResetGeneration
        if (gen != lastResetGeneration) {
            lastResetGeneration = gen
            runningRmsSquared = 0.04
            currentLinearGain = 1.0f
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        syncResetIfNeeded()

        val outputBuffer = replaceOutputBuffer(remaining)
        if (!VolumeNormalizationController.isEnabled) {
            runningRmsSquared = 0.04
            currentLinearGain = 1.0f
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val activePreset = VolumeNormalizationController.preset
        val replayGainDb = VolumeNormalizationController.currentTrackReplayGainDb
        val encoding = inputAudioFormat.encoding

        if (encoding == C.ENCODING_PCM_16BIT) {
            processPcm16(inputBuffer, outputBuffer, remaining, activePreset, replayGainDb)
        } else if (encoding == C.ENCODING_PCM_FLOAT) {
            processPcmFloat(inputBuffer, outputBuffer, remaining, activePreset, replayGainDb)
        } else {
            outputBuffer.put(inputBuffer)
        }

        outputBuffer.flip()
    }

    private fun processPcm16(
        inputBuffer: ByteBuffer,
        outputBuffer: ByteBuffer,
        remainingBytes: Int,
        preset: VolumeNormalizationPreset,
        replayGainDb: Float?
    ) {
        val sampleCount = remainingBytes / 2
        if (sampleCount <= 0) {
            outputBuffer.put(inputBuffer)
            return
        }

        val startPos = inputBuffer.position()
        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val s = inputBuffer.getShort(startPos + i * 2) / 32768.0
            sumSq += s * s
        }
        val blockMeanSq = sumSq / sampleCount.toDouble()
        val targetLinearGain = computeTargetLinearGain(blockMeanSq, preset, replayGainDb)

        val alpha = if (targetLinearGain < currentLinearGain) 0.045f else 0.008f
        currentLinearGain += (targetLinearGain - currentLinearGain) * alpha
        val gain = currentLinearGain

        for (i in 0 until sampleCount) {
            val rawShort = inputBuffer.getShort()
            val normalized = rawShort / 32768.0f
            val limited = applySoftKneeLimiter(normalized * gain)
            val outSample = (limited * 32767.0f).toInt().coerceIn(-32768, 32767).toShort()
            outputBuffer.putShort(outSample)
        }
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
    }

    private fun processPcmFloat(
        inputBuffer: ByteBuffer,
        outputBuffer: ByteBuffer,
        remainingBytes: Int,
        preset: VolumeNormalizationPreset,
        replayGainDb: Float?
    ) {
        val sampleCount = remainingBytes / 4
        if (sampleCount <= 0) {
            outputBuffer.put(inputBuffer)
            return
        }

        val startPos = inputBuffer.position()
        var sumSq = 0.0
        var validSamples = 0
        for (i in 0 until sampleCount) {
            val s = inputBuffer.getFloat(startPos + i * 4).toDouble()
            if (s.isFinite()) {
                sumSq += s * s
                validSamples++
            }
        }
        val blockMeanSq = if (validSamples > 0) sumSq / validSamples.toDouble() else 0.0
        val targetLinearGain = computeTargetLinearGain(blockMeanSq, preset, replayGainDb)

        val alpha = if (targetLinearGain < currentLinearGain) 0.045f else 0.008f
        if (!currentLinearGain.isFinite()) currentLinearGain = 1.0f
        currentLinearGain += (targetLinearGain - currentLinearGain) * alpha
        val gain = if (currentLinearGain.isFinite()) currentLinearGain else 1.0f

        for (i in 0 until sampleCount) {
            val raw = inputBuffer.getFloat()
            val safe = if (raw.isFinite()) raw else 0f
            outputBuffer.putFloat(applySoftKneeLimiter(safe * gain))
        }
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
    }

    private fun computeTargetLinearGain(
        blockMeanSq: Double,
        preset: VolumeNormalizationPreset,
        replayGainDb: Float?
    ): Float {
        if (replayGainDb != null) {
            val adjustedDb = (replayGainDb + (preset.targetLufs - (-18.0f)) * 0.65f)
                .coerceIn(-18.0f, preset.maxBoostDb)
            return 10.0.pow((adjustedDb / 20.0f).toDouble()).toFloat()
        }

        if (blockMeanSq > 3.16e-6) {
            runningRmsSquared = runningRmsSquared * 0.94 + blockMeanSq * 0.06
        }
        val estimatedLufs = (10.0 * log10(runningRmsSquared.coerceAtLeast(1e-7)) - 0.691).toFloat()
        val neededDb = (preset.targetLufs - estimatedLufs).coerceIn(-15.0f, preset.maxBoostDb)
        return 10.0.pow((neededDb / 20.0f).toDouble()).toFloat()
    }

    private fun applySoftKneeLimiter(sample: Float): Float {
        val absVal = abs(sample)
        if (absVal <= 0.88f) return sample
        val sign = if (sample >= 0f) 1f else -1f
        val excess = absVal - 0.88f
        val compressed = 0.88f + 0.11f * (excess / (excess + 0.11f))
        return sign * compressed.coerceAtMost(0.99f)
    }
}
