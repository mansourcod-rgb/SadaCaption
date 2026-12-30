package com.sadacaption.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sadacaption.app.data.CaptionSegment
import com.sadacaption.app.data.CaptionStyle
import com.sadacaption.app.data.CaptionWord
import com.sadacaption.app.ui.theme.TajawalFontFamily

private val arabicRegex = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptionPreviewOverlay(
    segment: CaptionSegment?,
    positionMs: Long,
    style: CaptionStyle,
    modifier: Modifier = Modifier
) {
    if (segment == null || segment.text.isBlank()) return

    val words = if (segment.words.isNotEmpty()) {
        segment.words
    } else {
        segment.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .map { CaptionWord(it, segment.startMs, segment.endMs) }
    }
    if (words.isEmpty()) return

    val activeIdx = if (style.wordHighlightEnabled) {
        val exact = words.indexOfFirst { positionMs in it.startMs..it.endMs }
        if (exact >= 0) exact else words.indexOfLast { positionMs >= it.startMs }.coerceAtLeast(0)
    } else {
        -1
    }

    val isRtl = arabicRegex.containsMatchIn(segment.text)
    val verticalBias = (style.verticalPosition * 2f - 1f).coerceIn(-0.82f, 0.86f)
    val scaledSizeSp = (style.fontSizeSp * 0.72f).coerceIn(13f, 28f)
    val boxColor = Color(style.boxColor).copy(alpha = style.boxAlpha.coerceIn(0f, 1f))
    val highlightColor = Color(style.highlightColor)
    val textColor = Color(style.textColor)
    val outlineColor = Color(style.outlineColor)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = BiasAlignment(0f, verticalBias)
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(boxColor)
                    .padding(
                        horizontal = if (style.boxAlpha > 0.02f) 12.dp else 4.dp,
                        vertical = if (style.boxAlpha > 0.02f) 6.dp else 2.dp
                    )
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(0.96f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    words.forEachIndexed { idx, w ->
                        val isActive = idx == activeIdx
                        val showPill = isActive && style.activeWordPill
                        val fgColor = when {
                            showPill -> if (highlightColor.luminance() > 0.55f) Color(0xFF0B0F19) else Color.White
                            isActive -> highlightColor
                            else -> textColor
                        }
                        Box(
                            modifier = if (showPill) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(highlightColor)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            } else Modifier
                        ) {
                            if (style.outlineWidth > 0.5f && !showPill) {
                                Text(
                                    text = w.word,
                                    color = outlineColor,
                                    textAlign = TextAlign.Center,
                                    style = TextStyle(
                                        fontFamily = TajawalFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = scaledSizeSp.sp,
                                        drawStyle = Stroke(
                                            width = (style.outlineWidth * 1.15f).coerceIn(1f, 12f),
                                            join = StrokeJoin.Round
                                        )
                                    )
                                )
                            }
                            Text(
                                text = w.word,
                                color = fgColor,
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    fontFamily = TajawalFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = scaledSizeSp.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
