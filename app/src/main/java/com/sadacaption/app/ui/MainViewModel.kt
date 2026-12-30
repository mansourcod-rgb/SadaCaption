package com.sadacaption.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sadacaption.app.data.AiEngineMode
import com.sadacaption.app.data.AppSettings
import com.sadacaption.app.data.CaptionSegment
import com.sadacaption.app.data.CaptionStyle
import com.sadacaption.app.data.CaptionStylePreset
import com.sadacaption.app.data.SettingsStore
import com.sadacaption.app.data.SubtitleExporter
import com.sadacaption.app.data.WhisperModelSpec
import com.sadacaption.app.data.buildWordTimingsFallback
import com.sadacaption.app.data.regroupWordsIntoSegments
import com.sadacaption.app.engine.DownloadProgress
import com.sadacaption.app.engine.GroqWhisperEngine
import com.sadacaption.app.engine.LocalWhisperEngine
import com.sadacaption.app.engine.WhisperModelManager
import com.sadacaption.app.media.AudioExtractor
import com.sadacaption.app.media.VideoCaptionExporter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class WorkPhase {
    IDLE,
    EXTRACTING,
    TRANSCRIBING,
    TRANSLATING,
    EXPORTING
}

data class StudioState(
    val videoUri: Uri? = null,
    val videoName: String = "",
    val videoDurationMs: Long = 0L,
    val segments: List<CaptionSegment> = emptyList(),
    val style: CaptionStyle = CaptionStyle.fromPreset(CaptionStylePreset.CAPCUT_BOLD),
    val phase: WorkPhase = WorkPhase.IDLE,
    val progress: Float = 0f,
    val statusMessage: String = "",
    val lastProcessingTimeMs: Long? = null,
    val lastDetectedLanguage: String? = null,
    val exportedVideoUri: Uri? = null,
    val errorMessage: String? = null,
    val snackMessage: String? = null
)

data class ModelState(
    val installedIds: Set<String> = emptySet(),
    val activeDownload: DownloadProgress? = null,
    val isArm64Supported: Boolean = true,
    val keyTestResult: String? = null,
    val isTestingKey: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context get() = getApplication<Application>().applicationContext
    private val settingsStore = SettingsStore(context)
    val modelManager = WhisperModelManager(context)
    private val localEngine = LocalWhisperEngine(context)

    val settings: StateFlow<AppSettings> = settingsStore.settings

    private val _studio = MutableStateFlow(StudioState())
    val studio: StateFlow<StudioState> = _studio.asStateFlow()

    private val _models = MutableStateFlow(
        ModelState(
            installedIds = modelManager.installedModelIds(),
            isArm64Supported = localEngine.isDeviceSupported()
        )
    )
    val models: StateFlow<ModelState> = _models.asStateFlow()

    private var activeJob: Job? = null
    private var downloadJob: Job? = null

    fun selectVideo(uri: Uri) {
        val name = queryDisplayName(uri) ?: "فيديو جديد"
        val durationMs = AudioExtractor.getVideoDurationMs(context, uri)
        _studio.value = StudioState(
            videoUri = uri,
            videoName = name,
            videoDurationMs = durationMs,
            style = _studio.value.style
        )
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsStore.update(transform)
    }

    fun generateCaptions() {
        val uri = _studio.value.videoUri ?: return
        if (_studio.value.phase != WorkPhase.IDLE) return

        val currentSettings = settings.value
        val target = com.sadacaption.app.data.TranslationTarget.fromCode(currentSettings.translationTargetCode)
        activeJob = viewModelScope.launch {
            var tempAudio: File? = null
            try {
                _studio.update {
                    it.copy(
                        phase = WorkPhase.EXTRACTING,
                        progress = 0.08f,
                        errorMessage = null,
                        exportedVideoUri = null,
                        statusMessage = "جاري استخراج الصوت بسرعة..."
                    )
                }

                val startAllMs = System.currentTimeMillis()
                val rawResult = when (currentSettings.engineMode) {
                    AiEngineMode.GROQ_CLOUD -> {
                        if (currentSettings.groqApiKey.isBlank()) {
                            throw IllegalArgumentException(
                                "أضف مفتاح Groq API المجاني من الإعدادات أولاً، أو بدّل إلى الوضع المحلي بدون مفتاح."
                            )
                        }
                        tempAudio = AudioExtractor.extractFastForCloud(
                            context = context,
                            uri = uri,
                            cacheDir = context.cacheDir
                        ) { p ->
                            _studio.update { it.copy(progress = 0.05f + p * 0.25f) }
                        }
                        if (target == com.sadacaption.app.data.TranslationTarget.EN &&
                            currentSettings.languageCode != "en"
                        ) {
                            _studio.update {
                                it.copy(
                                    phase = WorkPhase.TRANSLATING,
                                    progress = 0.50f,
                                    statusMessage = "جاري التفريغ والترجمة المباشرة إلى الإنجليزية..."
                                )
                            }
                            GroqWhisperEngine.translateAudioToEnglish(
                                audioFile = tempAudio,
                                apiKey = currentSettings.groqApiKey,
                                maxWordsPerCaption = currentSettings.maxWordsPerCaption
                            )
                        } else {
                            _studio.update {
                                it.copy(
                                    phase = WorkPhase.TRANSCRIBING,
                                    progress = 0.45f,
                                    statusMessage = "الذكاء الاصطناعي يحوّل الكلام إلى كابشن..."
                                )
                            }
                            GroqWhisperEngine.transcribe(
                                audioFile = tempAudio,
                                apiKey = currentSettings.groqApiKey,
                                model = currentSettings.groqModel,
                                languageCode = currentSettings.languageCode,
                                maxWordsPerCaption = currentSettings.maxWordsPerCaption
                            )
                        }
                    }

                    AiEngineMode.LOCAL_WHISPER -> {
                        val spec = modelManager.findSpec(currentSettings.localModelId)
                        if (!modelManager.isModelInstalled(spec)) {
                            throw IllegalStateException(
                                "نموذج ${spec.titleAr} غير محمّل بعد. افتح الإعدادات لتنزيله مرة واحدة."
                            )
                        }
                        val wavFile = File(context.cacheDir, "whisper_in_${System.currentTimeMillis()}.wav")
                        tempAudio = wavFile
                        AudioExtractor.extractPcm16kWav(context, uri, wavFile) { p ->
                            _studio.update { it.copy(progress = 0.05f + p * 0.30f) }
                        }
                        val localToEnglish = target == com.sadacaption.app.data.TranslationTarget.EN &&
                            currentSettings.languageCode != "en"
                        _studio.update {
                            it.copy(
                                phase = if (localToEnglish) WorkPhase.TRANSLATING else WorkPhase.TRANSCRIBING,
                                progress = 0.45f,
                                statusMessage = if (localToEnglish) {
                                    "يفرّغ ويترجم محلياً إلى الإنجليزية بدون إنترنت..."
                                } else {
                                    "يعمل Whisper داخل الهاتف بدون إنترنت..."
                                }
                            )
                        }
                        localEngine.transcribe(
                            wavFile = wavFile,
                            modelFile = modelManager.modelFile(spec),
                            modelSpec = spec,
                            languageCode = currentSettings.languageCode,
                            maxWordsPerCaption = currentSettings.maxWordsPerCaption,
                            translateToEnglish = localToEnglish
                        )
                    }
                }

                var finalSegments = rawResult.segments
                var translated = false

                val needsLlmTranslation = finalSegments.isNotEmpty() &&
                    target != com.sadacaption.app.data.TranslationTarget.NONE &&
                    target != com.sadacaption.app.data.TranslationTarget.EN &&
                    target.code != currentSettings.languageCode

                if (needsLlmTranslation) {
                    if (currentSettings.groqApiKey.isBlank()) {
                        _studio.update {
                            it.copy(
                                phase = WorkPhase.IDLE,
                                progress = 1f,
                                segments = finalSegments,
                                lastProcessingTimeMs = System.currentTimeMillis() - startAllMs,
                                lastDetectedLanguage = rawResult.detectedLanguage,
                                statusMessage = "",
                                snackMessage = "تم التفريغ بنجاح • للترجمة إلى ${target.labelAr} أضف مفتاح Groq المجاني في الإعدادات"
                            )
                        }
                        return@launch
                    }
                    _studio.update {
                        it.copy(
                            phase = WorkPhase.TRANSLATING,
                            progress = 0.70f,
                            statusMessage = "جاري ترجمة الكابشن إلى ${target.labelAr}..."
                        )
                    }
                    finalSegments = GroqWhisperEngine.translateSegments(
                        segments = finalSegments,
                        target = target,
                        apiKey = currentSettings.groqApiKey
                    ) { p ->
                        _studio.update { it.copy(progress = 0.70f + p * 0.28f) }
                    }
                    translated = true
                }

                val elapsedMs = System.currentTimeMillis() - startAllMs
                _studio.update {
                    it.copy(
                        phase = WorkPhase.IDLE,
                        progress = 1f,
                        segments = finalSegments,
                        lastProcessingTimeMs = elapsedMs,
                        lastDetectedLanguage = rawResult.detectedLanguage,
                        statusMessage = "",
                        snackMessage = if (finalSegments.isEmpty()) {
                            "لم يتم اكتشاف كلام واضح في الفيديو"
                        } else {
                            val secs = String.format("%.1f", elapsedMs / 1000f)
                            if (translated || (target == com.sadacaption.app.data.TranslationTarget.EN && currentSettings.languageCode != "en")) {
                                "تم توليد وترجمة ${finalSegments.size} سطر إلى ${target.labelAr} في $secs ثانية ✓"
                            } else {
                                "تم توليد ${finalSegments.size} سطر كابشن في $secs ثانية ✓"
                            }
                        }
                    )
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) {
                    _studio.update { it.copy(phase = WorkPhase.IDLE, progress = 0f, statusMessage = "") }
                } else {
                    _studio.update {
                        it.copy(
                            phase = WorkPhase.IDLE,
                            progress = 0f,
                            statusMessage = "",
                            errorMessage = t.message ?: "حدث خطأ أثناء توليد الكابشن"
                        )
                    }
                }
            } finally {
                tempAudio?.delete()
            }
        }
    }

    fun translateExistingCaptions(target: com.sadacaption.app.data.TranslationTarget) {
        if (target == com.sadacaption.app.data.TranslationTarget.NONE) return
        val currentSegments = _studio.value.segments
        if (currentSegments.isEmpty() || _studio.value.phase != WorkPhase.IDLE) return

        val apiKey = settings.value.groqApiKey
        if (apiKey.isBlank()) {
            _studio.update {
                it.copy(
                    errorMessage = "لترجمة الكابشن إلى ${target.labelAr}، أضف مفتاح Groq المجاني من الإعدادات."
                )
            }
            return
        }

        activeJob = viewModelScope.launch {
            try {
                val startMs = System.currentTimeMillis()
                _studio.update {
                    it.copy(
                        phase = WorkPhase.TRANSLATING,
                        progress = 0.1f,
                        errorMessage = null,
                        statusMessage = "جاري ترجمة الكابشن إلى ${target.labelAr}..."
                    )
                }
                val translated = GroqWhisperEngine.translateSegments(
                    segments = currentSegments,
                    target = target,
                    apiKey = apiKey
                ) { p ->
                    _studio.update { it.copy(progress = p.coerceIn(0.05f, 0.99f)) }
                }
                val secs = String.format("%.1f", (System.currentTimeMillis() - startMs) / 1000f)
                _studio.update {
                    it.copy(
                        phase = WorkPhase.IDLE,
                        progress = 1f,
                        segments = translated,
                        statusMessage = "",
                        snackMessage = "تمت ترجمة ${translated.size} سطر إلى ${target.labelAr} في $secs ثانية ✓"
                    )
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) {
                    _studio.update { it.copy(phase = WorkPhase.IDLE, progress = 0f, statusMessage = "") }
                } else {
                    _studio.update {
                        it.copy(
                            phase = WorkPhase.IDLE,
                            progress = 0f,
                            statusMessage = "",
                            errorMessage = t.message ?: "فشلت الترجمة"
                        )
                    }
                }
            }
        }
    }

    fun cancelWork() {
        activeJob?.cancel()
        activeJob = null
        _studio.update { it.copy(phase = WorkPhase.IDLE, progress = 0f, statusMessage = "") }
    }

    fun updateSegmentText(id: String, newText: String) {
        _studio.update { state ->
            val updated = state.segments.map { seg ->
                if (seg.id == id) {
                    seg.copy(
                        text = newText,
                        words = buildWordTimingsFallback(newText, seg.startMs, seg.endMs)
                    )
                } else seg
            }
            state.copy(segments = updated)
        }
    }

    fun nudgeSegmentTime(id: String, startDeltaMs: Long, endDeltaMs: Long) {
        _studio.update { state ->
            val updated = state.segments.map { seg ->
                if (seg.id == id) {
                    val newStart = (seg.startMs + startDeltaMs).coerceAtLeast(0L)
                    val newEnd = (seg.endMs + endDeltaMs).coerceAtLeast(newStart + 250L)
                    seg.copy(
                        startMs = newStart,
                        endMs = newEnd,
                        words = buildWordTimingsFallback(seg.text, newStart, newEnd)
                    )
                } else seg
            }.sortedBy { it.startMs }
            state.copy(segments = updated)
        }
    }

    fun deleteSegment(id: String) {
        _studio.update { it.copy(segments = it.segments.filterNot { s -> s.id == id }) }
    }

    fun addSegmentAt(positionMs: Long) {
        val start = positionMs.coerceAtLeast(0L)
        val end = start + 2_000L
        val seg = CaptionSegment(
            startMs = start,
            endMs = end,
            text = "نص جديد",
            words = buildWordTimingsFallback("نص جديد", start, end)
        )
        _studio.update { state ->
            state.copy(segments = (state.segments + seg).sortedBy { it.startMs })
        }
    }

    fun regroupCaptions(maxWords: Int) {
        updateSettings { it.copy(maxWordsPerCaption = maxWords) }
        val allWords = _studio.value.segments.flatMap { seg ->
            if (seg.words.isNotEmpty()) seg.words
            else buildWordTimingsFallback(seg.text, seg.startMs, seg.endMs)
        }
        if (allWords.isNotEmpty()) {
            _studio.update {
                it.copy(segments = regroupWordsIntoSegments(allWords, maxWordsPerCaption = maxWords))
            }
        }
    }

    fun applyPreset(preset: CaptionStylePreset) {
        val cur = _studio.value.style
        _studio.update {
            it.copy(
                style = CaptionStyle.fromPreset(preset).copy(
                    verticalPosition = cur.verticalPosition
                )
            )
        }
    }

    fun updateStyle(transform: (CaptionStyle) -> CaptionStyle) {
        _studio.update { it.copy(style = transform(it.style)) }
    }

    fun exportVideoMp4() {
        val state = _studio.value
        val uri = state.videoUri ?: return
        if (state.segments.isEmpty()) {
            _studio.update { it.copy(errorMessage = "ولّد الكابشن أولاً قبل التصدير") }
            return
        }
        if (state.phase != WorkPhase.IDLE) return

        activeJob = viewModelScope.launch {
            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val tempOut = File(outDir, "sada_export_${System.currentTimeMillis()}.mp4")
            try {
                _studio.update {
                    it.copy(
                        phase = WorkPhase.EXPORTING,
                        progress = 0f,
                        errorMessage = null,
                        statusMessage = "جاري دمج الكابشن في الفيديو..."
                    )
                }
                VideoCaptionExporter.exportBurnedMp4(
                    context = context,
                    inputUri = uri,
                    outputFile = tempOut,
                    segments = state.segments,
                    style = state.style
                ) { p ->
                    _studio.update { it.copy(progress = p) }
                }

                val displayName = "SadaCaption_${System.currentTimeMillis()}.mp4"
                val galleryUri = SubtitleExporter.saveVideoToGallery(context, tempOut, displayName)
                    .getOrThrow()

                tempOut.delete()
                _studio.update {
                    it.copy(
                        phase = WorkPhase.IDLE,
                        progress = 1f,
                        statusMessage = "",
                        exportedVideoUri = galleryUri,
                        snackMessage = "تم حفظ الفيديو في المعرض (Movies/SadaCaption) ✓"
                    )
                }
            } catch (t: Throwable) {
                tempOut.delete()
                if (t is kotlinx.coroutines.CancellationException) {
                    _studio.update { it.copy(phase = WorkPhase.IDLE, progress = 0f, statusMessage = "") }
                } else {
                    _studio.update {
                        it.copy(
                            phase = WorkPhase.IDLE,
                            progress = 0f,
                            statusMessage = "",
                            errorMessage = "تعذّر تصدير الفيديو: ${t.message}"
                        )
                    }
                }
            }
        }
    }

    fun saveSrt(): Result<Uri> {
        val content = SubtitleExporter.toSrt(_studio.value.segments)
        val name = "SadaCaption_${System.currentTimeMillis()}.srt"
        return SubtitleExporter.saveTextFileToDownloads(context, name, content, "application/x-subrip")
            .onSuccess {
                _studio.update { s -> s.copy(snackMessage = "تم حفظ ملف SRT في Downloads/SadaCaption ✓") }
            }
    }

    fun saveVtt(): Result<Uri> {
        val content = SubtitleExporter.toVtt(_studio.value.segments)
        val name = "SadaCaption_${System.currentTimeMillis()}.vtt"
        return SubtitleExporter.saveTextFileToDownloads(context, name, content, "text/vtt")
            .onSuccess {
                _studio.update { s -> s.copy(snackMessage = "تم حفظ ملف VTT في Downloads/SadaCaption ✓") }
            }
    }

    fun createShareSrtUri(): Uri {
        val content = SubtitleExporter.toSrt(_studio.value.segments)
        return SubtitleExporter.createShareableTextFile(context, "SadaCaption.srt", content)
    }

    fun fullTranscriptText(): String = SubtitleExporter.toPlainText(_studio.value.segments)

    fun clearError() {
        _studio.update { it.copy(errorMessage = null) }
    }

    fun clearSnack() {
        _studio.update { it.copy(snackMessage = null) }
    }

    fun showMessage(message: String) {
        _studio.update { it.copy(snackMessage = message) }
    }

    fun testGroqKey(key: String) {
        viewModelScope.launch {
            _models.update { it.copy(isTestingKey = true, keyTestResult = null) }
            val result = GroqWhisperEngine.testApiKey(key)
            _models.update {
                it.copy(
                    isTestingKey = false,
                    keyTestResult = result.fold(
                        onSuccess = { msg -> "OK:$msg" },
                        onFailure = { err -> "ERR:${err.message}" }
                    )
                )
            }
        }
    }

    fun clearKeyTest() {
        _models.update { it.copy(keyTestResult = null) }
    }

    fun downloadModel(spec: WhisperModelSpec) {
        if (downloadJob?.isActive == true) return
        downloadJob = viewModelScope.launch {
            _models.update {
                it.copy(activeDownload = DownloadProgress(spec.id, 0L, spec.approxBytes))
            }
            val result = modelManager.downloadModel(spec) { prog ->
                _models.update { it.copy(activeDownload = prog) }
            }
            _models.update {
                it.copy(
                    activeDownload = null,
                    installedIds = modelManager.installedModelIds()
                )
            }
            result.onSuccess {
                updateSettings { s -> s.copy(localModelId = spec.id) }
                _studio.update { s -> s.copy(snackMessage = "تم تنزيل نموذج ${spec.titleAr} بنجاح ✓") }
            }.onFailure { err ->
                if (!err.message.orEmpty().contains("إلغاء")) {
                    _studio.update { s -> s.copy(errorMessage = err.message ?: "فشل تنزيل النموذج") }
                }
            }
        }
    }

    fun cancelDownload() {
        modelManager.cancelDownload()
        downloadJob?.cancel()
        downloadJob = null
        _models.update { it.copy(activeDownload = null) }
    }

    fun deleteModel(spec: WhisperModelSpec) {
        modelManager.deleteModel(spec)
        _models.update { it.copy(installedIds = modelManager.installedModelIds()) }
    }

    fun isCurrentEngineReady(): Boolean {
        val s = settings.value
        return when (s.engineMode) {
            AiEngineMode.GROQ_CLOUD -> s.groqApiKey.isNotBlank()
            AiEngineMode.LOCAL_WHISPER -> _models.value.installedIds.contains(s.localModelId)
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    override fun onCleared() {
        super.onCleared()
        localEngine.release()
    }
}
