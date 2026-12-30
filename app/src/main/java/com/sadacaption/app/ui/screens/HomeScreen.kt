package com.sadacaption.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sadacaption.app.data.AiEngineMode
import com.sadacaption.app.data.AppSettings
import com.sadacaption.app.ui.ModelState
import com.sadacaption.app.ui.theme.AccentAmber
import com.sadacaption.app.ui.theme.AccentCyan
import com.sadacaption.app.ui.theme.AccentGreen
import com.sadacaption.app.ui.theme.AccentIndigo
import com.sadacaption.app.ui.theme.AccentIndigoBright
import com.sadacaption.app.ui.theme.BgDeep
import com.sadacaption.app.ui.theme.BorderSubtle
import com.sadacaption.app.ui.theme.SurfaceDark
import com.sadacaption.app.ui.theme.SurfaceElevated
import com.sadacaption.app.ui.theme.TextPrimary
import com.sadacaption.app.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    settings: AppSettings,
    modelState: ModelState,
    onPickVideo: () -> Unit,
    onSelectEngine: (AiEngineMode) -> Unit,
    onOpenSettings: () -> Unit
) {
    val isReady = when (settings.engineMode) {
        AiEngineMode.GROQ_CLOUD -> settings.groqApiKey.isNotBlank()
        AiEngineMode.LOCAL_WHISPER -> modelState.installedIds.contains(settings.localModelId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(AccentIndigo, AccentCyan)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ClosedCaption,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "صدى كابشن",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "ترجمة تلقائية سريعة ومجانية",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = SurfaceElevated,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "الإعدادات",
                        tint = TextPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Engine Status Pill
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenSettings() },
            shape = RoundedCornerShape(16.dp),
            color = if (isReady) AccentGreen.copy(alpha = 0.12f) else AccentAmber.copy(alpha = 0.12f),
            border = BorderStroke(
                1.dp,
                if (isReady) AccentGreen.copy(alpha = 0.4f) else AccentAmber.copy(alpha = 0.45f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (isReady) AccentGreen else AccentAmber,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isReady) {
                            when (settings.engineMode) {
                                AiEngineMode.GROQ_CLOUD -> "المحرك السريع جاهز (Groq Whisper)"
                                AiEngineMode.LOCAL_WHISPER -> "المحرك المحلي جاهز بدون إنترنت"
                            }
                        } else {
                            when (settings.engineMode) {
                                AiEngineMode.GROQ_CLOUD -> "اضغط لإضافة مفتاح Groq المجاني (خطوة واحدة)"
                                AiEngineMode.LOCAL_WHISPER -> "اضغط لتنزيل نموذج Whisper المحلي"
                            }
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = if (isReady) "اضغط لتغيير الإعدادات أو المحرك" else "العملية مجانية 100% ولا تستغرق دقيقة",
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Hero Video Picker Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1F2752),
                            Color(0xFF141C34)
                        )
                    )
                )
                .clickable { onPickVideo() }
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(AccentIndigo.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(AccentIndigo, AccentIndigoBright))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "أضف كابشن احترافي لفيديوك",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    color = TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "اختر فيديو من المعرض ليحوّله الذكاء الاصطناعي إلى ترجمة متزامنة بتصاميم ريلز وتيك توك في ثوانٍ",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = TextSecondary
                )

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = onPickVideo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentIndigo,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "اختر فيديو للبدء",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Quick Engine Selector
        Text(
            text = "اختر محرك الذكاء الاصطناعي المجاني",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(12.dp))

        EngineChoiceCard(
            title = "سحابي فائق السرعة — Groq",
            badge = "الأسرع",
            badgeColor = AccentAmber,
            description = "Whisper Large V3 Turbo • يحوّل دقيقة فيديو في ~2 ثانية مع دقة عالية للعربية وتوقيت كل كلمة. يحتاج مفتاح API مجاني.",
            icon = Icons.Rounded.CloudDone,
            selected = settings.engineMode == AiEngineMode.GROQ_CLOUD,
            onClick = { onSelectEngine(AiEngineMode.GROQ_CLOUD) }
        )
        Spacer(Modifier.height(10.dp))
        EngineChoiceCard(
            title = "محلي بدون إنترنت — Whisper.cpp",
            badge = "بدون مفتاح",
            badgeColor = AccentGreen,
            description = "مجاني 100% ويعمل داخل الهاتف دون حساب أو إنترنت بعد تنزيل النموذج مرة واحدة (75 أو 142 MB).",
            icon = Icons.Rounded.OfflinePin,
            selected = settings.engineMode == AiEngineMode.LOCAL_WHISPER,
            onClick = { onSelectEngine(AiEngineMode.LOCAL_WHISPER) }
        )

        Spacer(Modifier.height(24.dp))

        // Highlights Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureMiniCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Bolt,
                iconTint = AccentAmber,
                title = "سرعة فائقة",
                subtitle = "ثوانٍ معدودة"
            )
            FeatureMiniCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Translate,
                iconTint = AccentCyan,
                title = "عربي ممتاز",
                subtitle = "+99 لغة"
            )
            FeatureMiniCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.ClosedCaption,
                iconTint = AccentIndigoBright,
                title = "تصدير جاهز",
                subtitle = "MP4 و SRT"
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun EngineChoiceCard(
    title: String,
    badge: String,
    badgeColor: Color,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) AccentIndigo.copy(alpha = 0.14f) else SurfaceDark,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AccentIndigoBright else BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) AccentIndigo.copy(alpha = 0.25f) else SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) AccentIndigoBright else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = badge,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun FeatureMiniCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
