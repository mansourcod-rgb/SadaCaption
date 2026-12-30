package com.sadacaption.app.engine

import android.content.Context
import android.os.Build
import com.sadacaption.app.data.WhisperModelSpec
import com.sadacaption.app.data.buildWordTimingsFallback
import com.sadacaption.app.data.regroupWordsIntoSegments
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import dev.ffmpegkit.whisper.WhisperModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class LocalWhisperEngine(private val context: Context) {

    private val mutex = Mutex()
    private var loadedModelPath: String? = null
    private var loadedModel: WhisperModel? = null

    fun isDeviceSupported(): Boolean = Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }

    suspend fun transcribe(
        wavFile: File,
        modelFile: File,
        modelSpec: WhisperModelSpec,
        languageCode: String = "auto",
        maxWordsPerCaption: Int = 4,
        translateToEnglish: Boolean = false
    ): TranscriptionResult = withContext(Dispatchers.IO) {
        if (!isDeviceSupported()) {
            throw UnsupportedOperationException(
                "الوضع المحلي يدعم معالجات arm64-v8a فقط. يمكنك استخدام الوضع السحابي السريع (Groq)."
            )
        }
        if (!modelFile.exists()) {
            throw IllegalStateException("النموذج ${modelSpec.titleAr} غير محمّل بعد. نزّله من الإعدادات أولاً.")
        }

        mutex.withLock {
            val model = ensureModelLoaded(modelFile.absolutePath)
            val cpuCores = Runtime.getRuntime().availableProcessors()
            val optimalThreads = (cpuCores - 1).coerceIn(2, 6)
            val lang = if (languageCode == "auto" || languageCode.isBlank()) "auto" else languageCode

            val config = WhisperConfig(
                language = lang,
                translate = translateToEnglish,
                threads = optimalThreads,
                maxSegmentLength = (maxWordsPerCaption * 9).coerceIn(18, 60),
                printTimestamps = true
            )

            val result = Whisper.transcribe(model, wavFile.absolutePath, config)
            val allWords = result.segments.flatMap { seg ->
                val clean = seg.text.trim()
                if (clean.isEmpty()) emptyList()
                else buildWordTimingsFallback(clean, seg.startMs.coerceAtLeast(0L), seg.endMs.coerceAtLeast(seg.startMs + 250L))
            }

            val segments = regroupWordsIntoSegments(allWords, maxWordsPerCaption = maxWordsPerCaption)
            TranscriptionResult(
                segments = segments,
                processingTimeMs = result.processingTimeMs,
                detectedLanguage = lang.takeIf { it != "auto" }
            )
        }
    }

    private suspend fun ensureModelLoaded(path: String): WhisperModel {
        val existing = loadedModel
        if (existing != null && loadedModelPath == path) {
            return existing
        }
        release()
        val model = Whisper.loadModel(context.applicationContext, path)
        loadedModel = model
        loadedModelPath = path
        return model
    }

    fun release() {
        loadedModel?.let { runCatching { Whisper.releaseModel(it) } }
        loadedModel = null
        loadedModelPath = null
    }
}
