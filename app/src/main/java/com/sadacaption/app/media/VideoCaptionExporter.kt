package com.sadacaption.app.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.sadacaption.app.data.CaptionSegment
import com.sadacaption.app.data.CaptionStyle
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(UnstableApi::class)
object VideoCaptionExporter {

    private data class OverlayKey(val segmentId: String?, val wordIdx: Int)

    suspend fun exportBurnedMp4(
        context: Context,
        inputUri: Uri,
        outputFile: File,
        segments: List<CaptionSegment>,
        style: CaptionStyle,
        onProgress: (Float) -> Unit
    ): File {
        val (videoW, videoH) = readDisplayDimensions(context, inputUri)
        val renderer = CaptionCanvasRenderer(context)
        val mainHandler = Handler(Looper.getMainLooper())

        // Pre-allocate cached empty bitmap and update only when segment/active word changes
        val overlayBitmapHolder = object {
            var lastKey: OverlayKey? = null
            var bitmap: Bitmap = Bitmap.createBitmap(videoW, videoH, Bitmap.Config.ARGB_8888)
        }

        val bitmapOverlay = object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val posMs = presentationTimeUs / 1000L
                val seg = segments.firstOrNull { posMs in it.startMs..it.endMs }
                val wordIdx = if (seg != null && style.wordHighlightEnabled) {
                    renderer.activeWordIndex(seg, posMs)
                } else {
                    -1
                }
                val key = OverlayKey(seg?.id, wordIdx)
                if (key != overlayBitmapHolder.lastKey) {
                    overlayBitmapHolder.lastKey = key
                    overlayBitmapHolder.bitmap = renderer.renderFrame(
                        targetWidth = videoW,
                        targetHeight = videoH,
                        segment = seg,
                        activeWordIdx = wordIdx,
                        style = style
                    )
                }
                return overlayBitmapHolder.bitmap
            }

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings =
                OverlaySettings.Builder()
                    .setAlphaScale(1f)
                    .setScale(1f, 1f)
                    .setBackgroundFrameAnchor(0f, 0f)
                    .setOverlayFrameAnchor(0f, 0f)
                    .build()
        }

        val overlayEffect = OverlayEffect(listOf(bitmapOverlay))
        val effects = Effects(emptyList(), listOf<Effect>(overlayEffect))
        val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(inputUri))
            .setEffects(effects)
            .build()

        if (outputFile.exists()) outputFile.delete()

        return suspendCancellableCoroutine { cont ->
            mainHandler.post {
                var progressRunnable: Runnable? = null
                val progressHolder = ProgressHolder()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            progressRunnable?.let { mainHandler.removeCallbacks(it) }
                            onProgress(1f)
                            if (cont.isActive) cont.resume(outputFile)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            progressRunnable?.let { mainHandler.removeCallbacks(it) }
                            outputFile.delete()
                            if (cont.isActive) cont.resumeWithException(exportException)
                        }
                    })
                    .build()

                transformer.start(editedMediaItem, outputFile.absolutePath)

                val ticker = object : Runnable {
                    override fun run() {
                        if (!cont.isActive) return
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                        }
                        mainHandler.postDelayed(this, 180L)
                    }
                }
                progressRunnable = ticker
                mainHandler.postDelayed(ticker, 180L)

                cont.invokeOnCancellation {
                    mainHandler.post {
                        mainHandler.removeCallbacks(ticker)
                        runCatching { transformer.cancel() }
                        outputFile.delete()
                    }
                }
            }
        }
    }

    private fun readDisplayDimensions(context: Context, uri: Uri): Pair<Int, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 720
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1280
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (dispW, dispH) = if (rot == 90 || rot == 270) h to w else w to h
            // Keep overlay resolution fast & crisp (max 1080 on longest side)
            val maxSide = maxOf(dispW, dispH)
            if (maxSide > 1080) {
                val scale = 1080f / maxSide
                Pair((dispW * scale).toInt().coerceAtLeast(64), (dispH * scale).toInt().coerceAtLeast(64))
            } else {
                Pair(dispW.coerceAtLeast(64), dispH.coerceAtLeast(64))
            }
        } catch (_: Throwable) {
            Pair(720, 1280)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
