package com.axomiya.tinyasr.asr

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import java.nio.ByteOrder
import kotlin.math.floor

/**
 * Decodes local or shared audio files (WhatsApp `.opus`/`.ogg`, `.m4a`, `.mp3`, `.wav`, `.flac`, `.aac`)
 * into streaming 16 kHz mono float32 PCM chunks in `[-1, 1]` using Android's native `MediaExtractor` + `MediaCodec`.
 */
object AudioFileDecoder {
    const val TARGET_SAMPLE_RATE = 16_000
    private const val TIMEOUT_US = 10_000L

    fun decodeTo16kMono(
        context: Context,
        uri: Uri,
        onDurationKnown: (Long) -> Unit = {},
        onChunk: (samples: FloatArray, count: Int) -> Unit,
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)

            var trackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (trackIndex < 0 || inputFormat == null) {
                throw IllegalArgumentException("No audio track found in file")
            }

            extractor.selectTrack(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }
            if (durationUs > 0L) {
                onDurationKnown(durationUs / 1000L)
            }

            var sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                TARGET_SAMPLE_RATE
            }
            var channels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }
            var pcmEncoding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                inputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)
            ) {
                inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val resampler = LinearResampler(sampleRate, TARGET_SAMPLE_RATE)
            val outChunk = FloatArray(16_000) // ~1s per JNI push for fast throughput
            var outPos = 0

            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)!!
                        val read = extractor.readSampleData(inBuf, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(
                                inIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            resampler.updateInputRate(sampleRate)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                            outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outIndex >= 0 -> {
                        if (info.size > 0) {
                            val outBuf = codec.getOutputBuffer(outIndex)!!
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)

                            val mono = decodeBufferToMonoFloat(outBuf, info.size, channels, pcmEncoding)
                            if (mono.isNotEmpty()) {
                                resampler.process(mono) { sample ->
                                    outChunk[outPos++] = sample
                                    if (outPos == outChunk.size) {
                                        onChunk(outChunk, outPos)
                                        outPos = 0
                                    }
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (outPos > 0) {
                onChunk(outChunk, outPos)
            }
        } finally {
            try {
                codec?.stop()
            } catch (_: Throwable) {
            }
            try {
                codec?.release()
            } catch (_: Throwable) {
            }
            try {
                extractor.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun decodeBufferToMonoFloat(
        buffer: java.nio.ByteBuffer,
        sizeBytes: Int,
        channels: Int,
        encoding: Int,
    ): FloatArray {
        val ch = channels.coerceAtLeast(1)
        return when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val totalFloats = sizeBytes / 4
                val frames = totalFloats / ch
                val out = FloatArray(frames)
                val fb = buffer.asFloatBuffer()
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until ch) {
                        sum += fb.get(f * ch + c)
                    }
                    out[f] = (sum / ch).coerceIn(-1f, 1f)
                }
                out
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                val frames = sizeBytes / ch
                val out = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until ch) {
                        val b = buffer.get().toInt() and 0xFF
                        sum += (b - 128) / 128f
                    }
                    out[f] = (sum / ch).coerceIn(-1f, 1f)
                }
                out
            }
            else -> {
                // Default PCM 16-bit signed LE
                val totalShorts = sizeBytes / 2
                val frames = totalShorts / ch
                val out = FloatArray(frames)
                val sb = buffer.asShortBuffer()
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until ch) {
                        sum += sb.get(f * ch + c) / 32768f
                    }
                    out[f] = (sum / ch).coerceIn(-1f, 1f)
                }
                out
            }
        }
    }

    /** Streaming linear resampler preserving phase and last sample across buffer boundaries. */
    private class LinearResampler(inRate: Int, private val outRate: Int) {
        private var step = inRate.toDouble() / outRate.toDouble()
        private var pos = 0.0
        private var prevSample = 0f
        private var hasPrev = false

        fun updateInputRate(newRate: Int) {
            if (newRate > 0) {
                step = newRate.toDouble() / outRate.toDouble()
            }
        }

        inline fun process(input: FloatArray, emit: (Float) -> Unit) {
            if (input.isEmpty()) return
            if (step == 1.0) {
                for (s in input) emit(s)
                prevSample = input.last()
                hasPrev = true
                return
            }

            if (!hasPrev) {
                prevSample = input[0]
                hasPrev = true
            }

            val n = input.size
            while (pos < n) {
                val i0 = floor(pos).toInt()
                val frac = (pos - i0).toFloat()
                val s0 = if (i0 == 0) prevSample else input[i0 - 1]
                val s1 = input[i0]
                emit(s0 + (s1 - s0) * frac)
                pos += step
            }
            pos -= n
            prevSample = input[n - 1]
        }
    }
}
