package com.sadacaption.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.sadacaption.app.R
import com.sadacaption.app.data.CaptionSegment
import com.sadacaption.app.data.CaptionStyle
import com.sadacaption.app.data.CaptionWord
import kotlin.math.max

/**
 * Renders styled Arabic/Latin captions onto a transparent Bitmap for Media3 MP4 burn-in export.
 * Automatically handles RTL word flow when Arabic script is present, active-word color highlight,
 * pill background behind active word, outer stroke outline, drop shadow, and translucent caption box.
 */
class CaptionCanvasRenderer(context: Context) {

    private val typeface: Typeface =
        ResourcesCompat.getFont(context, R.font.tajawal_extrabold) ?: Typeface.DEFAULT_BOLD

    private val arabicRegex = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]")

    fun containsArabic(text: String): Boolean = arabicRegex.containsMatchIn(text)

    fun activeWordIndex(segment: CaptionSegment, positionMs: Long): Int {
        if (segment.words.isEmpty()) return -1
        val exact = segment.words.indexOfFirst { positionMs in it.startMs..it.endMs }
        if (exact >= 0) return exact
        return segment.words.indexOfLast { positionMs >= it.startMs }.coerceAtLeast(0)
    }

    fun renderFrame(
        targetWidth: Int,
        targetHeight: Int,
        segment: CaptionSegment?,
        activeWordIdx: Int,
        style: CaptionStyle
    ): Bitmap {
        val safeW = targetWidth.coerceAtLeast(64)
        val safeH = targetHeight.coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        if (segment == null || segment.text.isBlank()) return bitmap

        val canvas = Canvas(bitmap)
        val scale = (minOf(safeW, safeH) / 720f).coerceIn(0.6f, 3.0f)
        val fontPx = (style.fontSizeSp * 1.95f * scale).coerceIn(24f, safeH * 0.14f)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = this@CaptionCanvasRenderer.typeface
            textSize = fontPx
            setStyle(Paint.Style.FILL)
            textAlign = Paint.Align.LEFT
            color = style.textColor.toInt()
            if (style.shadowEnabled) {
                setShadowLayer(fontPx * 0.14f, 0f, fontPx * 0.06f, Color.argb(190, 0, 0, 0))
            }
        }

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = this@CaptionCanvasRenderer.typeface
            textSize = fontPx
            setStyle(Paint.Style.STROKE)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            strokeWidth = (style.outlineWidth * 1.35f * scale).coerceAtLeast(0f)
            textAlign = Paint.Align.LEFT
            color = style.outlineColor.toInt()
        }

        val words: List<CaptionWord> = if (segment.words.isNotEmpty()) {
            segment.words
        } else {
            segment.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                .map { CaptionWord(it, segment.startMs, segment.endMs) }
        }
        if (words.isEmpty()) return bitmap

        val isRtl = containsArabic(segment.text)
        val maxLineWidth = safeW * 0.86f
        val spaceWidth = fillPaint.measureText(" ") * 1.15f

        data class IndexedWord(val index: Int, val text: String, val width: Float)
        val measured = words.mapIndexed { idx, w ->
            IndexedWord(idx, w.word.trim(), fillPaint.measureText(w.word.trim()))
        }.filter { it.text.isNotEmpty() }

        // Wrap words into lines
        val lines = mutableListOf<MutableList<IndexedWord>>()
        var currentLine = mutableListOf<IndexedWord>()
        var currentWidth = 0f
        measured.forEach { iw ->
            val candidate = if (currentLine.isEmpty()) iw.width else currentWidth + spaceWidth + iw.width
            if (currentLine.isNotEmpty() && candidate > maxLineWidth) {
                lines.add(currentLine)
                currentLine = mutableListOf(iw)
                currentWidth = iw.width
            } else {
                currentLine.add(iw)
                currentWidth = candidate
            }
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)

        val fm = fillPaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.24f
        val totalTextHeight = lines.size * lineHeight
        val maxMeasuredLine = lines.maxOfOrNull { line ->
            line.sumOf { it.width.toDouble() }.toFloat() + spaceWidth * max(0, line.size - 1)
        } ?: 0f

        val centerY = safeH * style.verticalPosition.coerceIn(0.12f, 0.90f)
        val topY = (centerY - totalTextHeight / 2f).coerceIn(fontPx * 0.4f, safeH - totalTextHeight - fontPx * 0.4f)

        // Optional translucent caption container box
        if (style.boxAlpha > 0.01f) {
            val padH = fontPx * 0.55f
            val padV = fontPx * 0.28f
            val boxRect = RectF(
                (safeW - maxMeasuredLine) / 2f - padH,
                topY - padV,
                (safeW + maxMeasuredLine) / 2f + padH,
                topY + totalTextHeight + padV - (lineHeight - (fm.descent - fm.ascent)) * 0.5f
            )
            val baseColor = style.boxColor.toInt()
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(
                    (style.boxAlpha.coerceIn(0f, 1f) * 255).toInt(),
                    Color.red(baseColor),
                    Color.green(baseColor),
                    Color.blue(baseColor)
                )
            }
            val radius = fontPx * 0.35f
            canvas.drawRoundRect(boxRect, radius, radius, boxPaint)
        }

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.highlightColor.toInt()
        }

        // Draw lines
        lines.forEachIndexed { lineIdx, lineWords ->
            val lineWidth = lineWords.sumOf { it.width.toDouble() }.toFloat() +
                spaceWidth * max(0, lineWords.size - 1)
            val lineTop = topY + lineIdx * lineHeight
            val baseline = lineTop - fm.ascent

            // For RTL Arabic, draw first logical word on the right and progress leftward
            var xCursor = if (isRtl) (safeW + lineWidth) / 2f else (safeW - lineWidth) / 2f

            lineWords.forEach { iw ->
                val drawX = if (isRtl) xCursor - iw.width else xCursor
                val isActive = style.wordHighlightEnabled && iw.index == activeWordIdx

                if (isActive && style.activeWordPill) {
                    val padX = fontPx * 0.18f
                    val padY = fontPx * 0.08f
                    val rect = RectF(
                        drawX - padX,
                        baseline + fm.ascent - padY,
                        drawX + iw.width + padX,
                        baseline + fm.descent + padY
                    )
                    canvas.drawRoundRect(rect, fontPx * 0.22f, fontPx * 0.22f, pillPaint)
                }

                if (strokePaint.strokeWidth > 0.5f && !(isActive && style.activeWordPill)) {
                    canvas.drawText(iw.text, drawX, baseline, strokePaint)
                }

                fillPaint.color = when {
                    isActive && style.activeWordPill -> contrastTextColor(style.highlightColor.toInt())
                    isActive -> style.highlightColor.toInt()
                    else -> style.textColor.toInt()
                }
                canvas.drawText(iw.text, drawX, baseline, fillPaint)

                xCursor = if (isRtl) drawX - spaceWidth else drawX + iw.width + spaceWidth
            }
        }

        return bitmap
    }

    private fun contrastTextColor(bgColor: Int): Int {
        val luminance = (0.299 * Color.red(bgColor) +
            0.587 * Color.green(bgColor) +
            0.114 * Color.blue(bgColor)) / 255.0
        return if (luminance > 0.55) Color.parseColor("#0B0F19") else Color.WHITE
    }
}
