package com.mawja.player.transcript

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToLong

internal const val TRANSCRIPT_RATE = 16_000
internal const val TRANSCRIPT_MAX_MS = 2 * 60 * 60 * 1000L

// Decode audio only. The consumer receives bounded mono chunks and their media offsets.
internal suspend fun transcribeAudio(
    extractor: MediaExtractor,
    onChunk: (FloatArray, Long) -> Unit,
) {
    val index = (0 until extractor.trackCount).firstOrNull {
        extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
    } ?: error("No audio track")
    val format = extractor.getTrackFormat(index)
    if (format.containsKey(MediaFormat.KEY_DURATION)) {
        require(format.getLong(MediaFormat.KEY_DURATION) / 1000 <= TRANSCRIPT_MAX_MS)
    }
    val mime = checkNotNull(format.getString(MediaFormat.KEY_MIME))
    extractor.selectTrack(index)
    val chunks = PcmChunks(onChunk)
    chunks.configure(format)
    if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
        val buffer = ByteBuffer.allocate(1024 * 1024)
        while (true) {
            currentCoroutineContext().ensureActive()
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            buffer.limit(size)
            chunks.write(buffer, extractor.sampleTime)
            extractor.advance()
        }
    } else {
        decodeCompressed(extractor, mime, format, chunks)
    }
    chunks.finish()
}

private suspend fun decodeCompressed(
    extractor: MediaExtractor,
    mime: String,
    format: MediaFormat,
    chunks: PcmChunks,
) {
    val codec = MediaCodec.createDecoderByType(mime)
    try {
        codec.configure(format, null, null, 0)
        codec.start()
        val info = MediaCodec.BufferInfo()
        var inputEnded = false
        var lastOutput = SystemClock.elapsedRealtime()
        while (true) {
            currentCoroutineContext().ensureActive()
            if (!inputEnded) {
                val input = codec.dequeueInputBuffer(10_000)
                if (input >= 0) {
                    val buffer = checkNotNull(codec.getInputBuffer(input)).apply { clear() }
                    val size = extractor.readSampleData(buffer, 0)
                    inputEnded = size < 0
                    if (inputEnded) {
                        codec.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    } else {
                        codec.queueInputBuffer(input, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            when (val output = codec.dequeueOutputBuffer(info, 10_000)) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> chunks.configure(codec.outputFormat)
                MediaCodec.INFO_TRY_AGAIN_LATER -> check(SystemClock.elapsedRealtime() - lastOutput < 20_000)
                MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                else -> if (output >= 0) {
                    try {
                        if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                            val buffer = checkNotNull(codec.getOutputBuffer(output))
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            chunks.write(buffer, info.presentationTimeUs)
                        }
                    } finally {
                        codec.releaseOutputBuffer(output, false)
                    }
                    lastOutput = SystemClock.elapsedRealtime()
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    } finally {
        codec.release()
    }
}

private class PcmChunks(private val emit: (FloatArray, Long) -> Unit) {
    private val samples = FloatArray(25 * TRANSCRIPT_RATE)
    private var size = 0
    private var emitted = 0L
    private var originMs: Long? = null
    private var phase = 0
    private var sampleRate = 0
    private var channels = 0
    private var encoding = AudioFormat.ENCODING_PCM_16BIT
    private var sum = 0f
    private var frames = 0

    fun configure(format: MediaFormat) {
        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            format.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else AudioFormat.ENCODING_PCM_16BIT
        require(sampleRate in 8_000..384_000 && channels in 1..32)
        phase = 0
        sum = 0f
        frames = 0
    }

    fun write(buffer: ByteBuffer, ptsUs: Long) {
        val bytesPerSample = when (encoding) {
            AudioFormat.ENCODING_PCM_8BIT -> 1
            AudioFormat.ENCODING_PCM_16BIT -> 2
            AudioFormat.ENCODING_PCM_FLOAT -> 4
            else -> error("Unsupported PCM encoding")
        }
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        if (originMs == null) originMs = (ptsUs / 1000).coerceAtLeast(0)
        while (buffer.remaining() >= channels * bytesPerSample) {
            var mono = 0f
            repeat(channels) {
                mono += when (encoding) {
                    AudioFormat.ENCODING_PCM_8BIT -> ((buffer.get().toInt() and 255) - 128) / 128f
                    AudioFormat.ENCODING_PCM_FLOAT -> buffer.float.coerceIn(-1f, 1f)
                    else -> buffer.short / 32768f
                }
            }
            sum += mono / channels
            frames++
            phase += TRANSCRIPT_RATE
            if (phase >= sampleRate) {
                val sample = sum / frames
                while (phase >= sampleRate) {
                    check(emitted + size < TRANSCRIPT_MAX_MS * TRANSCRIPT_RATE / 1000)
                    samples[size++] = sample
                    if (size == samples.size) flush(samples)
                    phase -= sampleRate
                }
                sum = 0f
                frames = 0
            }
        }
    }

    fun finish() {
        if (size > 0) flush(samples.copyOf(size))
    }

    private fun flush(chunk: FloatArray) {
        emit(chunk, checkNotNull(originMs) + (emitted * 1000.0 / TRANSCRIPT_RATE).roundToLong())
        emitted += size
        size = 0
    }
}
