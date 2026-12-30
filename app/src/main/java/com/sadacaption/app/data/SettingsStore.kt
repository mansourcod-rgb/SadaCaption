package com.sadacaption.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("sada_caption_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val modeName = prefs.getString("engine_mode", AiEngineMode.GROQ_CLOUD.name)
        val mode = runCatching { AiEngineMode.valueOf(modeName ?: "") }
            .getOrDefault(AiEngineMode.GROQ_CLOUD)
        return AppSettings(
            engineMode = mode,
            groqApiKey = prefs.getString("groq_api_key", "") ?: "",
            groqModel = prefs.getString("groq_model", "whisper-large-v3-turbo") ?: "whisper-large-v3-turbo",
            localModelId = prefs.getString("local_model_id", WhisperModelSpec.BASE.id) ?: WhisperModelSpec.BASE.id,
            languageCode = prefs.getString("language_code", LanguageOption.AUTO.code) ?: LanguageOption.AUTO.code,
            translationTargetCode = prefs.getString("translation_target_code", TranslationTarget.NONE.code)
                ?: TranslationTarget.NONE.code,
            maxWordsPerCaption = prefs.getInt("max_words", 4).coerceIn(2, 10)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString("engine_mode", next.engineMode.name)
            .putString("groq_api_key", next.groqApiKey.trim())
            .putString("groq_model", next.groqModel)
            .putString("local_model_id", next.localModelId)
            .putString("language_code", next.languageCode)
            .putString("translation_target_code", next.translationTargetCode)
            .putInt("max_words", next.maxWordsPerCaption)
            .apply()
    }
}
