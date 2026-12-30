package com.sadacaption.app.engine

import com.sadacaption.app.data.CaptionSegment
import com.sadacaption.app.data.CaptionWord
import com.sadacaption.app.data.TranslationTarget
import com.sadacaption.app.data.buildWordTimingsFallback
import com.sadacaption.app.data.regroupWordsIntoSegments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

data class TranscriptionResult(
    val segments: List<CaptionSegment>,
    val processingTimeMs: Long,
    val detectedLanguage: String? = null
)

object GroqWhisperEngine {

    private const val TRANSCRIPTIONS_ENDPOINT = "https://api.groq.com/openai/v1/audio/transcriptions"
    private const val TRANSLATIONS_ENDPOINT = "https://api.groq.com/openai/v1/audio/translations"
    private const val CHAT_ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
    private const val MODELS_ENDPOINT = "https://api.groq.com/openai/v1/models"
    private const val MAX_FILE_BYTES = 25L * 1024L * 1024L

    // Free-tier Groq chat models as of late 2026 (with dynamic discovery fallback)
    private val PREFERRED_TRANSLATION_MODELS = listOf(
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "qwen/qwen3.8-27b"
    )

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun testApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("أدخل مفتاح Groq API أولاً"))
        }
        runCatching {
            val request = Request.Builder()
                .url(MODELS_ENDPOINT)
                .header("Authorization", "Bearer $cleanKey")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val msg = when (resp.code) {
                        401 -> "المفتاح غير صالح أو منتهي الصلاحية"
                        429 -> "تم تجاوز الحد المؤقت، حاول بعد لحظات"
                        else -> "فشل الاتصال (رمز ${resp.code})"
                    }
                    error(msg)
                }
                "المفتاح يعمل وجاهز للاستخدام ✓"
            }
        }
    }

    suspend fun transcribe(
        audioFile: File,
        apiKey: String,
        model: String = "whisper-large-v3-turbo",
        languageCode: String = "auto",
        maxWordsPerCaption: Int = 4
    ): TranscriptionResult = callWhisperAudioEndpoint(
        endpoint = TRANSCRIPTIONS_ENDPOINT,
        audioFile = audioFile,
        apiKey = apiKey,
        model = model,
        languageCode = languageCode,
        maxWordsPerCaption = maxWordsPerCaption
    )

    /**
     * Direct Audio -> English translation via Groq Whisper (/v1/audio/translations).
     * Uses whisper-large-v3 (required for the translations endpoint).
     */
    suspend fun translateAudioToEnglish(
        audioFile: File,
        apiKey: String,
        maxWordsPerCaption: Int = 4
    ): TranscriptionResult = callWhisperAudioEndpoint(
        endpoint = TRANSLATIONS_ENDPOINT,
        audioFile = audioFile,
        apiKey = apiKey,
        model = "whisper-large-v3",
        languageCode = "auto",
        maxWordsPerCaption = maxWordsPerCaption
    )

    /**
     * Translates already-timestamped caption segments (e.g., Japanese -> Arabic)
     * using Groq's free chat models while preserving exact start/end timestamps.
     */
    suspend fun translateSegments(
        segments: List<CaptionSegment>,
        target: TranslationTarget,
        apiKey: String,
        onProgress: (Float) -> Unit = {}
    ): List<CaptionSegment> = withContext(Dispatchers.IO) {
        if (segments.isEmpty() || target == TranslationTarget.NONE) return@withContext segments
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalArgumentException(
                "لترجمة الكابشن إلى ${target.labelAr}، أضف مفتاح Groq المجاني في الإعدادات."
            )
        }

        val chatModel = resolveTranslationModel(cleanKey)
        val batchSize = 25
        val batches = segments.chunked(batchSize)
        val translatedAll = mutableListOf<CaptionSegment>()

        batches.forEachIndexed { batchIdx, batch ->
            val linesArray = buildJsonArray {
                batch.forEachIndexed { i, seg ->
                    add(
                        buildJsonObject {
                            put("i", i)
                            put("t", seg.text.trim())
                        }
                    )
                }
            }

            val systemPrompt = buildString {
                append("You are an expert video subtitle translator. ")
                append("Translate every subtitle entry accurately and naturally into ${target.promptLangName}. ")
                append("Keep each line concise and punchy for Reels/TikTok/YouTube subtitles. ")
                append("Respond ONLY with a valid JSON object of the form {\"items\":[{\"i\":0,\"t\":\"...\"},...]} ")
                append("preserving the exact count and indices \"i\". Do not add commentary or markdown fences.")
            }

            val payload = buildJsonObject {
                put("model", chatModel)
                put("temperature", 0.2)
                put("response_format", buildJsonObject { put("type", "json_object") })
                put(
                    "messages",
                    buildJsonArray {
                        add(buildJsonObject {
                            put("role", "system")
                            put("content", systemPrompt)
                        })
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", Json.encodeToString(linesArray))
                        })
                    }
                )
            }

            val request = Request.Builder()
                .url(CHAT_ENDPOINT)
                .header("Authorization", "Bearer $cleanKey")
                .header("Content-Type", "application/json")
                .post(Json.encodeToString(payload).toRequestBody("application/json".toMediaType()))
                .build()

            val responseText = client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val friendly = when (resp.code) {
                        401 -> "مفتاح Groq API غير صحيح."
                        429 -> "تم الوصول لحد الطلبات المؤقت على Groq. انتظر دقيقة وحاول مجدداً."
                        else -> "فشلت الترجمة (${resp.code}): ${extractApiError(raw)}"
                    }
                    throw IllegalStateException(friendly)
                }
                raw
            }

            val translatedMap = parseTranslationResponse(responseText)
            batch.forEachIndexed { i, seg ->
                val newText = translatedMap[i]?.trim().takeUnless { it.isNullOrEmpty() } ?: seg.text
                translatedAll.add(
                    seg.copy(
                        text = newText,
                        words = buildWordTimingsFallback(newText, seg.startMs, seg.endMs)
                    )
                )
            }

            onProgress(((batchIdx + 1).toFloat() / batches.size).coerceIn(0f, 1f))
        }

        translatedAll
    }

    private fun resolveTranslationModel(apiKey: String): String {
        val available = runCatching {
            val req = Request.Builder()
                .url(MODELS_ENDPOINT)
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList<String>()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                root["data"]?.jsonArray?.mapNotNull {
                    it.jsonObject["id"]?.jsonPrimitive?.content
                }.orEmpty()
            }
        }.getOrDefault(emptyList())

        if (available.isEmpty()) return PREFERRED_TRANSLATION_MODELS.first()
        PREFERRED_TRANSLATION_MODELS.firstOrNull { it in available }?.let { return it }

        // Fallback to any non-audio, non-guard active chat model
        val ignoredKeywords = listOf("whisper", "guard", "orpheus", "playai", "tts", "embed")
        return available.firstOrNull { id ->
            val lower = id.lowercase()
            ignoredKeywords.none { lower.contains(it) }
        } ?: PREFERRED_TRANSLATION_MODELS.first()
    }

    private fun parseTranslationResponse(rawBody: String): Map<Int, String> {
        val root = json.parseToJsonElement(rawBody).jsonObject
        val content = root["choices"]
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")
            ?.jsonObject?.get("content")
            ?.jsonPrimitive?.content
            ?.trim()
            .orEmpty()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        if (content.isEmpty()) return emptyMap()

        return runCatching {
            val parsed = json.parseToJsonElement(content)
            val arr = when (parsed) {
                is JsonObject -> parsed["items"] as? JsonArray
                    ?: parsed.values.firstOrNull { it is JsonArray } as? JsonArray
                is JsonArray -> parsed
                else -> null
            } ?: return@runCatching emptyMap()

            buildMap {
                arr.forEach { elem ->
                    val obj = elem as? JsonObject ?: return@forEach
                    val idx = obj["i"]?.jsonPrimitive?.content?.toIntOrNull() ?: return@forEach
                    val txt = (obj["t"] as? JsonPrimitive)?.content ?: return@forEach
                    put(idx, txt)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private suspend fun callWhisperAudioEndpoint(
        endpoint: String,
        audioFile: File,
        apiKey: String,
        model: String,
        languageCode: String,
        maxWordsPerCaption: Int
    ): TranscriptionResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalArgumentException(
                "لم يتم إضافة مفتاح Groq المجاني بعد. أضفه من الإعدادات أو استخدم الوضع المحلي بدون مفتاح."
            )
        }
        if (audioFile.length() > MAX_FILE_BYTES) {
            throw IllegalArgumentException(
                "حجم الصوت أكبر من حد 25 MB لخطة Groq المجانية. جرّب الوضع المحلي أو فيديو أقصر."
            )
        }

        val startTime = System.currentTimeMillis()
        val mimeType = when (audioFile.extension.lowercase()) {
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "ogg" -> "audio/ogg"
            "webm" -> "audio/webm"
            else -> "audio/wav"
        }.toMediaType()

        val isTranscription = endpoint == TRANSCRIPTIONS_ENDPOINT
        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", audioFile.name, audioFile.asRequestBody(mimeType))
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart("temperature", "0")

        if (isTranscription) {
            bodyBuilder
                .addFormDataPart("timestamp_granularities[]", "word")
                .addFormDataPart("timestamp_granularities[]", "segment")
            if (languageCode != "auto" && languageCode.isNotBlank()) {
                bodyBuilder.addFormDataPart("language", languageCode)
            }
        }

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $cleanKey")
            .post(bodyBuilder.build())
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val friendlyError = when (response.code) {
                    401 -> "مفتاح Groq API غير صحيح. تحقق منه في الإعدادات."
                    413 -> "حجم الملف يتجاوز حد 25 MB."
                    429 -> "تم الوصول لحد الطلبات المؤقت على Groq. انتظر دقيقة وأعد المحاولة."
                    else -> "خطأ من Groq (${response.code}): ${extractApiError(rawBody)}"
                }
                throw IllegalStateException(friendlyError)
            }

            val root = json.parseToJsonElement(rawBody).jsonObject
            val detectedLang = root["language"]?.jsonPrimitive?.content
            val wordsJson = root["words"] as? JsonArray
            val segmentsJson = root["segments"] as? JsonArray

            val parsedWords = parseWords(wordsJson)
            val segments = if (parsedWords.isNotEmpty()) {
                regroupWordsIntoSegments(parsedWords, maxWordsPerCaption = maxWordsPerCaption)
            } else {
                parseSegments(segmentsJson, maxWordsPerCaption)
            }

            val finalSegments = if (segments.isEmpty()) {
                val plainText = root["text"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (plainText.isNotEmpty()) {
                    listOf(
                        CaptionSegment(
                            startMs = 0L,
                            endMs = 3_000L,
                            text = plainText,
                            words = buildWordTimingsFallback(plainText, 0L, 3_000L)
                        )
                    )
                } else emptyList()
            } else segments

            TranscriptionResult(
                segments = finalSegments,
                processingTimeMs = System.currentTimeMillis() - startTime,
                detectedLanguage = detectedLang
            )
        }
    }

    private fun parseWords(wordsArray: JsonArray?): List<CaptionWord> {
        if (wordsArray == null) return emptyList()
        return wordsArray.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val word = obj["word"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (word.isEmpty()) return@mapNotNull null
            val startMs = ((obj["start"]?.jsonPrimitive?.doubleOrNull ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
            val endMs = ((obj["end"]?.jsonPrimitive?.doubleOrNull ?: (startMs / 1000.0 + 0.15)) * 1000.0)
                .toLong()
                .coerceAtLeast(startMs + 40L)
            CaptionWord(word = word, startMs = startMs, endMs = endMs)
        }
    }

    private fun parseSegments(segmentsArray: JsonArray?, maxWordsPerCaption: Int): List<CaptionSegment> {
        if (segmentsArray == null) return emptyList()
        val allWords = mutableListOf<CaptionWord>()
        segmentsArray.forEach { elem ->
            val obj = elem as? JsonObject ?: return@forEach
            val text = obj["text"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (text.isEmpty()) return@forEach
            val startMs = ((obj["start"]?.jsonPrimitive?.doubleOrNull ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
            val endMs = ((obj["end"]?.jsonPrimitive?.doubleOrNull ?: (startMs / 1000.0 + 1.5)) * 1000.0)
                .toLong()
                .coerceAtLeast(startMs + 250L)
            allWords.addAll(buildWordTimingsFallback(text, startMs, endMs))
        }
        return regroupWordsIntoSegments(allWords, maxWordsPerCaption)
    }

    private fun extractApiError(rawBody: String): String {
        return runCatching {
            json.parseToJsonElement(rawBody).jsonObject["error"]
                ?.jsonObject?.get("message")?.jsonPrimitive?.content
                ?: rawBody.take(120)
        }.getOrDefault(rawBody.take(120))
    }
}
