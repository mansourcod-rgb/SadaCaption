package com.sadacaption.app.engine

import android.content.Context
import com.sadacaption.app.data.WhisperModelSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class DownloadProgress(
    val modelId: String,
    val downloadedBytes: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

class WhisperModelManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cancelled = false

    fun modelsDir(): File {
        val base = context.getExternalFilesDir("models") ?: File(context.filesDir, "models")
        if (!base.exists()) base.mkdirs()
        return base
    }

    fun modelFile(spec: WhisperModelSpec): File = File(modelsDir(), spec.fileName)

    fun isModelInstalled(spec: WhisperModelSpec): Boolean {
        val f = modelFile(spec)
        return f.exists() && f.length() > (spec.approxBytes * 0.85f).toLong()
    }

    fun findSpec(modelId: String): WhisperModelSpec =
        WhisperModelSpec.entries.find { it.id == modelId } ?: WhisperModelSpec.BASE

    fun installedModelIds(): Set<String> =
        WhisperModelSpec.entries.filter { isModelInstalled(it) }.map { it.id }.toSet()

    fun deleteModel(spec: WhisperModelSpec): Boolean {
        val file = modelFile(spec)
        val part = File(modelsDir(), "${spec.fileName}.part")
        part.delete()
        return !file.exists() || file.delete()
    }

    fun cancelDownload() {
        cancelled = true
    }

    suspend fun downloadModel(
        spec: WhisperModelSpec,
        onProgress: (DownloadProgress) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        cancelled = false
        val target = modelFile(spec)
        val partFile = File(modelsDir(), "${spec.fileName}.part")

        runCatching {
            val request = Request.Builder()
                .url(spec.downloadUrl)
                .header("User-Agent", "SadaCaption/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("تعذّر تنزيل النموذج (رمز ${response.code})")
                }
                val body = response.body ?: error("استجابة فارغة من الخادم")
                val total = if (body.contentLength() > 0L) body.contentLength() else spec.approxBytes

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        var lastReportMs = 0L

                        while (true) {
                            if (cancelled) {
                                error("تم إلغاء التنزيل")
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs > 120L) {
                                lastReportMs = now
                                onProgress(DownloadProgress(spec.id, downloaded, total))
                            }
                        }
                        output.flush()
                        onProgress(DownloadProgress(spec.id, downloaded, total))
                    }
                }
            }

            if (partFile.length() < (spec.approxBytes * 0.85f).toLong()) {
                partFile.delete()
                error("اكتمل التنزيل بشكل ناقص، حاول مرة أخرى")
            }
            if (target.exists()) target.delete()
            if (!partFile.renameTo(target)) {
                partFile.copyTo(target, overwrite = true)
                partFile.delete()
            }
            target
        }.onFailure {
            if (cancelled) partFile.delete()
        }
    }
}
