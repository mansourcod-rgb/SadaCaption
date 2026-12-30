package com.sadacaption.app.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class CaptionWord(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

@Serializable
data class CaptionSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<CaptionWord> = emptyList()
)

enum class AiEngineMode(val titleAr: String, val subtitleAr: String) {
    GROQ_CLOUD(
        titleAr = "سحابي فائق السرعة (Groq)",
        subtitleAr = "Whisper Large V3 Turbo • دقة ممتازة للعربية • يحتاج مفتاح مجاني"
    ),
    LOCAL_WHISPER(
        titleAr = "محلي بدون إنترنت (Whisper.cpp)",
        subtitleAr = "مجاني 100% بدون مفتاح أو حساب • يعمل داخل الهاتف"
    )
}

enum class WhisperModelSpec(
    val id: String,
    val fileName: String,
    val titleAr: String,
    val sizeLabel: String,
    val approxBytes: Long,
    val speedLabel: String,
    val downloadUrl: String,
    val recommended: Boolean = false
) {
    TINY(
        id = "tiny",
        fileName = "ggml-tiny.bin",
        titleAr = "Tiny — الأسرع",
        sizeLabel = "75 MB",
        approxBytes = 77_691_713L,
        speedLabel = "سريع جداً ⚡⚡⚡",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin"
    ),
    BASE(
        id = "base",
        fileName = "ggml-base.bin",
        titleAr = "Base — متوازن وموصى به",
        sizeLabel = "142 MB",
        approxBytes = 147_951_465L,
        speedLabel = "سريع ودقيق ⚡⚡",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
        recommended = true
    ),
    SMALL(
        id = "small",
        fileName = "ggml-small.bin",
        titleAr = "Small — أعلى دقة",
        sizeLabel = "466 MB",
        approxBytes = 487_601_967L,
        speedLabel = "أبطأ • دقة عالية 🎯",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin"
    )
}

enum class LanguageOption(val code: String, val labelAr: String) {
    AUTO("auto", "تلقائي"),
    AR("ar", "العربية"),
    JA("ja", "اليابانية"),
    EN("en", "الإنجليزية"),
    FR("fr", "الفرنسية"),
    KO("ko", "الكورية"),
    ZH("zh", "الصينية"),
    ES("es", "الإسبانية"),
    TR("tr", "التركية"),
    DE("de", "الألمانية")
}

enum class TranslationTarget(val code: String, val labelAr: String, val promptLangName: String) {
    NONE("none", "بدون ترجمة", ""),
    AR("ar", "العربية", "Arabic (natural, clear Modern Standard Arabic suitable for short video subtitles)"),
    EN("en", "الإنجليزية", "English"),
    FR("fr", "الفرنسية", "French"),
    ES("es", "الإسبانية", "Spanish");

    companion object {
        fun fromCode(code: String): TranslationTarget =
            entries.find { it.code == code } ?: NONE
    }
}

enum class CaptionStylePreset(val id: String, val titleAr: String) {
    CAPCUT_BOLD("capcut", "كاب كات"),
    GLASS_BOX("glass", "صندوق داكن"),
    TIKTOK_NEON("neon", "نيون"),
    CLASSIC_YELLOW("yellow", "أصفر كلاسيكي"),
    CLEAN_MINIMAL("minimal", "بسيط")
}

@Serializable
data class CaptionStyle(
    val presetId: String = CaptionStylePreset.CAPCUT_BOLD.id,
    val fontSizeSp: Float = 26f,
    val verticalPosition: Float = 0.78f, // 0.15 (top) to 0.90 (bottom)
    val textColor: Long = 0xFFFFFFFFL,
    val highlightColor: Long = 0xFFFBBF24L,
    val outlineColor: Long = 0xFF000000L,
    val outlineWidth: Float = 6f,
    val boxColor: Long = 0xFF0B0F19L,
    val boxAlpha: Float = 0.0f,
    val wordHighlightEnabled: Boolean = true,
    val activeWordPill: Boolean = false,
    val shadowEnabled: Boolean = true
) {
    companion object {
        fun fromPreset(preset: CaptionStylePreset): CaptionStyle = when (preset) {
            CaptionStylePreset.CAPCUT_BOLD -> CaptionStyle(
                presetId = preset.id,
                fontSizeSp = 26f,
                verticalPosition = 0.78f,
                textColor = 0xFFFFFFFFL,
                highlightColor = 0xFFFBBF24L,
                outlineColor = 0xFF000000L,
                outlineWidth = 7f,
                boxColor = 0xFF000000L,
                boxAlpha = 0f,
                wordHighlightEnabled = true,
                activeWordPill = false,
                shadowEnabled = true
            )
            CaptionStylePreset.GLASS_BOX -> CaptionStyle(
                presetId = preset.id,
                fontSizeSp = 23f,
                verticalPosition = 0.80f,
                textColor = 0xFFFFFFFFL,
                highlightColor = 0xFF818CF8L,
                outlineColor = 0xFF000000L,
                outlineWidth = 0f,
                boxColor = 0xFF0B0F19L,
                boxAlpha = 0.76f,
                wordHighlightEnabled = true,
                activeWordPill = true,
                shadowEnabled = false
            )
            CaptionStylePreset.TIKTOK_NEON -> CaptionStyle(
                presetId = preset.id,
                fontSizeSp = 27f,
                verticalPosition = 0.76f,
                textColor = 0xFFFFFFFFL,
                highlightColor = 0xFF22D3EEL,
                outlineColor = 0xFF1E1B4BL,
                outlineWidth = 7f,
                boxColor = 0xFF000000L,
                boxAlpha = 0f,
                wordHighlightEnabled = true,
                activeWordPill = true,
                shadowEnabled = true
            )
            CaptionStylePreset.CLASSIC_YELLOW -> CaptionStyle(
                presetId = preset.id,
                fontSizeSp = 24f,
                verticalPosition = 0.82f,
                textColor = 0xFFFDE047L,
                highlightColor = 0xFFFFFFFFL,
                outlineColor = 0xFF000000L,
                outlineWidth = 5f,
                boxColor = 0xFF000000L,
                boxAlpha = 0f,
                wordHighlightEnabled = false,
                activeWordPill = false,
                shadowEnabled = true
            )
            CaptionStylePreset.CLEAN_MINIMAL -> CaptionStyle(
                presetId = preset.id,
                fontSizeSp = 22f,
                verticalPosition = 0.82f,
                textColor = 0xFFFFFFFFL,
                highlightColor = 0xFFFFFFFFL,
                outlineColor = 0xFF000000L,
                outlineWidth = 2f,
                boxColor = 0xFF000000L,
                boxAlpha = 0.35f,
                wordHighlightEnabled = false,
                activeWordPill = false,
                shadowEnabled = true
            )
        }
    }
}

@Serializable
data class AppSettings(
    val engineMode: AiEngineMode = AiEngineMode.GROQ_CLOUD,
    val groqApiKey: String = "",
    val groqModel: String = "whisper-large-v3-turbo",
    val localModelId: String = WhisperModelSpec.BASE.id,
    val languageCode: String = LanguageOption.AUTO.code,
    val translationTargetCode: String = TranslationTarget.NONE.code,
    val maxWordsPerCaption: Int = 4
)

object TimeFormatters {
    fun formatSrt(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format("%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun formatVtt(ms: Long): String = formatSrt(ms).replace(',', '.')

    fun formatShort(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val minutes = safe / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val tenths = (safe % 1_000L) / 100L
        return String.format("%02d:%02d.%d", minutes, seconds, tenths)
    }
}

fun buildWordTimingsFallback(text: String, startMs: Long, endMs: Long): List<CaptionWord> {
    val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return emptyList()
    val duration = (endMs - startMs).coerceAtLeast(300L)
    val totalChars = tokens.sumOf { it.length.coerceAtLeast(1) }.toDouble()
    var cursor = startMs.toDouble()
    return tokens.mapIndexed { index, token ->
        val weight = token.length.coerceAtLeast(1) / totalChars
        val wStart = cursor.toLong()
        val wEnd = if (index == tokens.lastIndex) endMs else (cursor + duration * weight).toLong()
        cursor += duration * weight
        CaptionWord(token, wStart, wEnd.coerceAtLeast(wStart + 40L))
    }
}

fun regroupWordsIntoSegments(
    words: List<CaptionWord>,
    maxWordsPerCaption: Int,
    maxGapMs: Long = 850L
): List<CaptionSegment> {
    if (words.isEmpty()) return emptyList()
    val limit = maxWordsPerCaption.coerceIn(1, 14)
    val result = mutableListOf<CaptionSegment>()
    val current = mutableListOf<CaptionWord>()

    fun flush() {
        if (current.isEmpty()) return
        val text = current.joinToString(" ") { it.word.trim() }.trim()
        if (text.isNotEmpty()) {
            result.add(
                CaptionSegment(
                    startMs = current.first().startMs,
                    endMs = current.last().endMs.coerceAtLeast(current.first().startMs + 250L),
                    text = text,
                    words = current.toList()
                )
            )
        }
        current.clear()
    }

    words.forEach { word ->
        val prev = current.lastOrNull()
        if (prev != null && (word.startMs - prev.endMs) > maxGapMs) {
            flush()
        }
        current.add(word)
        val endsPunct = word.word.trim().let {
            it.endsWith(".") || it.endsWith("؟") || it.endsWith("?") ||
                it.endsWith("!") || it.endsWith("،") && current.size >= (limit - 1).coerceAtLeast(2)
        }
        if (current.size >= limit || endsPunct) {
            flush()
        }
    }
    flush()
    return result
}
