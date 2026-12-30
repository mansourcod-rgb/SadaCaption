package com.sadacaption.app.engine

import com.sadacaption.app.data.CaptionSegment
import com.sadacaption.app.data.CaptionWord
import com.sadacaption.app.data.buildWordTimingsFallback
import com.sadacaption.app.data.regroupWordsIntoSegments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

data class TranscriptionResult(
    val segments: List<CaptionSegment>,
    val processingTimeMs: Long,
    val detectedLanguage: String? = null
)

object GroqWhisperEngine {

    private const val ENDPOINT = "https://api.groq.com/openai/v1/audio/transcriptions"
    private const val MODELS_ENDPOINT = "https://api.groq.com/openai/v1/models"
    private const val MAX_FILE_BYTES = 25L * 1024L * 1024L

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

        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", audioFile.name, audioFile.asRequestBody(mimeType))
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart("timestamp_granularities[]", "word")
            .addFormDataPart("timestamp_granularities[]", "segment")
            .addFormDataPart("temperature", "0")

        if (languageCode != "auto" && languageCode.isNotBlank()) {
            bodyBuilder.addFormDataPart("language", languageCode)
        }

        val request = Request.Builder()
            .url(ENDPOINT)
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
