package com.sadacaption.app.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

object AudioExtractor {

    private const val TARGET_SAMPLE_RATE = 16_000

    /**
     * Tries zero-transcode AAC remuxing into .m4a (takes milliseconds and tiny upload size).
     * Falls back to 16kHz mono WAV if the source audio isn't AAC/MP4-muxable.
     */
    suspend fun extractFastForCloud(
        context: Context,
        uri: Uri,
        cacheDir: File,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val m4aFile = File(cacheDir, "audio_upload_${System.currentTimeMillis()}.m4a")
        val remuxed = runCatching { remuxAacToM4a(context, uri, m4aFile) }.getOrDefault(false)
        if (remuxed && m4aFile.exists() && m4aFile.length() > 1024L) {
            onProgress(1f)
            return@withContext m4aFile
        }
        m4aFile.delete()
        val wavFile = File(cacheDir, "audio_upload_${System.currentTimeMillis()}.wav")
        extractPcm16kWav(context, uri, wavFile, onProgress)
        wavFile
    }

    private fun remuxAacToM4a(context: Context, uri: Uri, outFile: File): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(context, uri, null)
            val audioTrackIndex = findAudioTrack(extractor)
            if (audioTrackIndex < 0) return false
            val format = extractor.getTrackFormat(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return false
            if (mime != MediaFormat.MIMETYPE_AUDIO_AAC) return false

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outTrackIndex = muxer.addTrack(format)
            muxer.start()

            val bufferSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(64 * 1024)
            } else {
                256 * 1024
            }
            val buffer = ByteBuffer.allocate(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }
            true
        } catch (_: Throwable) {
            outFile.delete()
            false
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Decodes any audio track from video/audio URI and writes a 16kHz mono 16-bit PCM WAV file.
     */
    suspend fun extractPcm16kWav(
        context: Context,
        uri: Uri,
        outFile: File,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val fos = FileOutputStream(outFile)
        var totalSamplesWritten = 0L

        try {
            // Reserve 44-byte WAV header
            fos.write(ByteArray(44))

            extractor.setDataSource(context, uri, null)
            val audioTrackIndex = findAudioTrack(extractor)
            if (audioTrackIndex < 0) {
                throw IllegalStateException("هذا الفيديو لا يحتوي على مسار صوتي")
            }

            val inputFormat = extractor.getTrackFormat(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("صيغة الصوت غير مدعومة")
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else 1L

            extractor.selectTrack(audioTrackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var srcSampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44_100
            var srcChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            var outByteBuf = ByteArray(16 * 1024)
            var resamplePhase = 0.0
            var lastMonoSample = 0f

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = codec.outputFormat
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val sampleCount = shortBuf.remaining()
                            val frameCount = sampleCount / srcChannels.coerceAtLeast(1)

                            if (frameCount > 0) {
                                val mono = FloatArray(frameCount)
                                for (i in 0 until frameCount) {
                                    var sum = 0f
                                    for (ch in 0 until srcChannels) {
                                        sum += shortBuf.get(i * srcChannels + ch).toFloat()
                                    }
                                    mono[i] = sum / srcChannels
                                }

                                val step = srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
                                var pos = resamplePhase
                                var writtenBytes = 0

                                while (pos < frameCount) {
                                    val i0 = pos.toInt()
                                    val frac = (pos - i0).toFloat()
                                    val s0 = if (i0 == 0 && pos < 1.0 && resamplePhase < 0.0) lastMonoSample else mono[i0]
                                    val s1 = if (i0 + 1 < frameCount) mono[i0 + 1] else mono[i0]
                                    val interp = (s0 + (s1 - s0) * frac).toInt().coerceIn(-32768, 32767).toShort()
                                    if (writtenBytes + 2 > outByteBuf.size) {
                                        outByteBuf = outByteBuf.copyOf(outByteBuf.size * 2)
                                    }
                                    outByteBuf[writtenBytes++] = (interp.toInt() and 0xFF).toByte()
                                    outByteBuf[writtenBytes++] = ((interp.toInt() ushr 8) and 0xFF).toByte()
                                    pos += step
                                }
                                resamplePhase = pos - frameCount
                                lastMonoSample = mono.last()

                                if (writtenBytes > 0) {
                                    fos.write(outByteBuf, 0, writtenBytes)
                                    totalSamplesWritten += writtenBytes / 2
                                }
                            }

                            if (durationUs > 1L) {
                                onProgress((bufferInfo.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 0.99f))
                            }
                        }

                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            fos.flush()
            fos.close()

            writeWavHeader(outFile, totalSamplesWritten * 2L, TARGET_SAMPLE_RATE, 1, 16)
            onProgress(1f)
            outFile
        } catch (t: Throwable) {
            runCatching { fos.close() }
            outFile.delete()
            throw t
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    fun getVideoDurationMs(context: Context, uri: Uri): Long {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                    return fmt.getLong(MediaFormat.KEY_DURATION) / 1000L
                }
            }
            0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }

    private fun writeWavHeader(
        file: File,
        dataSize: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt((36L + dataSize).toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize.toInt())
        }.array()

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0L)
            raf.write(header)
        }
    }
}
