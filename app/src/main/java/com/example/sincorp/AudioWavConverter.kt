package com.example.sincorp

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class ConvertedAudioResult(
    val wavFile: File,
    val displayName: String,
    val sampleRateHz: Int,
    val durationMs: Long,
)

class AudioWavConverter(
    private val context: Context,
) {
    suspend fun convertToMonoWav(
        sourceUri: Uri,
        targetSampleRateHz: Int = 16000,
    ): Result<ConvertedAudioResult> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = queryDisplayName(sourceUri) ?: "sincorp_audio"
            val cacheDir = File(context.filesDir, "sincorp_cache").apply { mkdirs() }
            val tempFile = File(cacheDir, "sincorp_uplink.tmp.wav")
            val finalFile = File(cacheDir, "sincorp_uplink.wav")

            val decoded = decodeUriToPcm(sourceUri)
            val monoSamples = downmixToMono(decoded.samples, decoded.channelCount)
            val resampled = resampleLinear(monoSamples, decoded.sampleRateHz, targetSampleRateHz)
            val normalized = normalizePeak(resampled)

            writeWav16BitMono(tempFile, normalized, targetSampleRateHz)
            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val durationMs = if (targetSampleRateHz > 0) {
                (normalized.size.toLong() * 1000L) / targetSampleRateHz
            } else {
                0L
            }

            ConvertedAudioResult(
                wavFile = finalFile,
                displayName = displayName,
                sampleRateHz = targetSampleRateHz,
                durationMs = durationMs,
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private data class DecodedPcm(
        val samples: ShortArray,
        val sampleRateHz: Int,
        val channelCount: Int,
    )

    private fun decodeUriToPcm(uri: Uri): DecodedPcm {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) {
                error("Selected file has no supported audio track")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            var sampleRate = trackFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44100)
            var channelCount = trackFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1)

            if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                val rawOut = ByteArrayOutputStream()
                val buf = ByteBuffer.allocate(64 * 1024)
                while (true) {
                    val read = extractor.readSampleData(buf, 0)
                    if (read < 0) break
                    val bytes = ByteArray(read)
                    buf.position(0)
                    buf.get(bytes)
                    rawOut.write(bytes)
                    buf.clear()
                    extractor.advance()
                }
                val rawBytes = rawOut.toByteArray()
                val shorts = bytesToShortArray(rawBytes, AudioFormat.ENCODING_PCM_16BIT)
                return DecodedPcm(shorts, sampleRate, channelCount)
            }

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(trackFormat, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                val pcmBytesOut = ByteArrayOutputStream()
                var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
                var inputDone = false
                var outputDone = false
                val timeoutUs = 10_000L

                while (!outputDone) {
                    if (!inputDone) {
                        val inputIndex = codec.dequeueInputBuffer(timeoutUs)
                        if (inputIndex >= 0) {
                            val inputBuffer = codec.getInputBuffer(inputIndex)
                            if (inputBuffer != null) {
                                val sampleSize = extractor.readSampleData(inputBuffer, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        0,
                                        0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                    )
                                    inputDone = true
                                } else {
                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        sampleSize,
                                        extractor.sampleTime,
                                        0,
                                    )
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    when {
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFormat = codec.outputFormat
                            sampleRate = outFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                            channelCount = outFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount)
                            pcmEncoding = outFormat.getIntegerOrDefault(
                                MediaFormat.KEY_PCM_ENCODING,
                                AudioFormat.ENCODING_PCM_16BIT,
                            )
                        }
                        outputIndex >= 0 -> {
                            val outputBuffer = codec.getOutputBuffer(outputIndex)
                            if (outputBuffer != null && bufferInfo.size > 0) {
                                outputBuffer.position(bufferInfo.offset)
                                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                val chunk = ByteArray(bufferInfo.size)
                                outputBuffer.get(chunk)
                                pcmBytesOut.write(chunk)
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }

                val samples = bytesToShortArray(pcmBytesOut.toByteArray(), pcmEncoding)
                if (samples.isEmpty()) {
                    error("Decoded audio stream was empty")
                }
                return DecodedPcm(samples, sampleRate, channelCount)
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun bytesToShortArray(bytes: ByteArray, pcmEncoding: Int): ShortArray {
        return when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatCount = bytes.size / 4
                val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                ShortArray(floatCount) {
                    val sample = buffer.get().coerceIn(-1f, 1f)
                    (sample * Short.MAX_VALUE).roundToInt().toShort()
                }
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                ShortArray(bytes.size) { idx ->
                    val unsigned = bytes[idx].toInt() and 0xFF
                    ((unsigned - 128) shl 8).toShort()
                }
            }
            else -> {
                val shortCount = bytes.size / 2
                val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                ShortArray(shortCount) { buffer.get() }
            }
        }
    }

    private fun downmixToMono(samples: ShortArray, channelCount: Int): ShortArray {
        if (channelCount <= 1) return samples
        val frameCount = samples.size / channelCount
        return ShortArray(frameCount) { frame ->
            var sum = 0L
            val base = frame * channelCount
            for (ch in 0 until channelCount) {
                sum += samples[base + ch]
            }
            (sum / channelCount).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun resampleLinear(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (input.isEmpty() || fromRate <= 0 || fromRate == toRate) return input
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outLength = max(1, (input.size / ratio).roundToInt())
        return ShortArray(outLength) { i ->
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            val interpolated = input[idx0] * (1.0 - frac) + input[idx1] * frac
            interpolated.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun normalizePeak(samples: ShortArray): ShortArray {
        if (samples.isEmpty()) return samples
        var maxPeak = 0
        for (sample in samples) {
            val magnitude = abs(sample.toInt())
            if (magnitude > maxPeak) maxPeak = magnitude
        }
        if (maxPeak == 0) return samples
        val targetPeak = (Short.MAX_VALUE * 0.88).toDouble()
        val gain = targetPeak / maxPeak.toDouble()
        if (gain >= 0.95 && gain <= 1.05) return samples
        return ShortArray(samples.size) { i ->
            (samples[i] * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun writeWav16BitMono(file: File, samples: ShortArray, sampleRateHz: Int) {
        val dataByteCount = samples.size * 2
        val riffChunkSize = 36 + dataByteCount
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(riffChunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1) // AudioFormat = 1 (PCM)
            putShort(1) // NumChannels = 1 (Mono)
            putInt(sampleRateHz)
            putInt(sampleRateHz * 2) // ByteRate = SampleRate * NumChannels * BitsPerSample/8
            putShort(2) // BlockAlign = NumChannels * BitsPerSample/8
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataByteCount)
        }.array()

        val pcmBuffer = ByteBuffer.allocate(dataByteCount).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in samples) {
            pcmBuffer.putShort(sample)
        }

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBuffer.array())
            out.flush()
        }
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
        return if (containsKey(key)) getInteger(key) else default
    }
}
