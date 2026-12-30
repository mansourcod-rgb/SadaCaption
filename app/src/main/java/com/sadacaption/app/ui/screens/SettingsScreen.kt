package com.sadacaption.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sadacaption.app.data.AiEngineMode
import com.sadacaption.app.data.AppSettings
import com.sadacaption.app.data.LanguageOption
import com.sadacaption.app.data.WhisperModelSpec
import com.sadacaption.app.ui.MainViewModel
import com.sadacaption.app.ui.ModelState
import com.sadacaption.app.ui.theme.AccentAmber
import com.sadacaption.app.ui.theme.AccentCyan
import com.sadacaption.app.ui.theme.AccentGreen
import com.sadacaption.app.ui.theme.AccentIndigo
import com.sadacaption.app.ui.theme.AccentIndigoBright
import com.sadacaption.app.ui.theme.AccentRed
import com.sadacaption.app.ui.theme.BgDeep
import com.sadacaption.app.ui.theme.BorderSubtle
import com.sadacaption.app.ui.theme.SurfaceDark
import com.sadacaption.app.ui.theme.SurfaceElevated
import com.sadacaption.app.ui.theme.TextPrimary
import com.sadacaption.app.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: AppSettings,
    modelState: ModelState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var apiKeyDraft by remember(settings.groqApiKey) { mutableStateOf(settings.groqApiKey) }
    var showKey by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "رجوع",
                    tint = TextPrimary
                )
            }
            Text(
                text = "إعدادات الذكاء الاصطناعي",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Engine Mode Toggle
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("المحرك الافتراضي", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    AiEngineMode.entries.forEach { mode ->
                        val selected = settings.engineMode == mode
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.updateSettings { it.copy(engineMode = mode) } },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) AccentIndigo.copy(alpha = 0.16f) else SurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) AccentIndigoBright else BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { viewModel.updateSettings { it.copy(engineMode = mode) } }
                                )
                                Column {
                                    Text(mode.titleAr, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text(mode.subtitleAr, style = MaterialTheme.typography.bodyMedium, fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Groq Cloud Settings
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = AccentAmber)
                        Spacer(Modifier.width(8.dp))
                        Text("إعداد Groq المجاني (الأسرع)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text(
                        text = "خطة مجانية بدون بطاقة بنكية • تفريغ سريع للعربية واليابانية وأكثر من 99 لغة مع ترجمة الكابشن إلى العربية أو الإنجليزية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("احصل على مفتاح Groq مجاني")
                    }

                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = {
                            apiKeyDraft = it
                            viewModel.clearKeyTest()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("مفتاح Groq API (gsk_...)") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.updateSettings { it.copy(groqApiKey = apiKeyDraft.trim()) }
                                viewModel.testGroqKey(apiKeyDraft)
                            },
                            enabled = !modelState.isTestingKey,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentIndigo)
                        ) {
                            if (modelState.isTestingKey) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text("حفظ وفحص المفتاح")
                            }
                        }
                    }

                    modelState.keyTestResult?.let { msg ->
                        val ok = msg.startsWith("OK:")
                        Text(
                            text = msg.removePrefix("OK:").removePrefix("ERR:"),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (ok) AccentGreen else AccentRed
                        )
                    }

                    Text("النموذج:", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.groqModel == "whisper-large-v3-turbo",
                            onClick = { viewModel.updateSettings { it.copy(groqModel = "whisper-large-v3-turbo") } },
                            label = { Text("V3 Turbo (أسرع)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentIndigo,
                                selectedLabelColor = Color.White
                            )
                        )
                        FilterChip(
                            selected = settings.groqModel == "whisper-large-v3",
                            onClick = { viewModel.updateSettings { it.copy(groqModel = "whisper-large-v3") } },
                            label = { Text("V3 (أعلى دقة)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentIndigo,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Offline Whisper Models
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = AccentGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("نماذج Whisper بدون إنترنت", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    if (!modelState.isArm64Supported) {
                        Text(
                            text = "ملاحظة: جهازك لا يدعم معمارية arm64-v8a المطلوبة للوضع المحلي.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AccentAmber
                        )
                    } else {
                        Text(
                            text = "نزّل النموذج مرة واحدة ليشتغل التطبيق بدون إنترنت وبدون أي مفتاح API.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    WhisperModelSpec.entries.forEach { spec ->
                        val installed = modelState.installedIds.contains(spec.id)
                        val isDownloading = modelState.activeDownload?.modelId == spec.id
                        val isSelected = settings.localModelId == spec.id

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = installed) {
                                    viewModel.updateSettings {
                                        it.copy(localModelId = spec.id, engineMode = AiEngineMode.LOCAL_WHISPER)
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected && installed) AccentGreen.copy(alpha = 0.14f) else SurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected && installed) AccentGreen else BorderSubtle
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(spec.titleAr, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                        Text(
                                            text = "${spec.sizeLabel} • ${spec.speedLabel}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 12.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    when {
                                        isDownloading -> {
                                            IconButton(onClick = { viewModel.cancelDownload() }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "إلغاء", tint = AccentRed)
                                            }
                                        }
                                        installed -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (isSelected) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(20.dp))
                                                }
                                                IconButton(onClick = { viewModel.deleteModel(spec) }) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = AccentRed, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                        else -> {
                                            Button(
                                                onClick = { viewModel.downloadModel(spec) },
                                                enabled = modelState.activeDownload == null && modelState.isArm64Supported,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AccentIndigo)
                                            ) {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("تنزيل", fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }

                                if (isDownloading) {
                                    val prog = modelState.activeDownload!!
                                    LinearProgressIndicator(
                                        progress = { prog.fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = AccentCyan,
                                        trackColor = BgDeep
                                    )
                                    val dlMb = prog.downloadedBytes / (1024f * 1024f)
                                    val totMb = prog.totalBytes / (1024f * 1024f)
                                    Text(
                                        text = "${(prog.fraction * 100).toInt()}% (${String.format("%.1f", dlMb)} / ${String.format("%.1f", totMb)} MB)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Default Language
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اللغة الافتراضية", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageOption.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.languageCode == lang.code,
                                onClick = { viewModel.updateSettings { it.copy(languageCode = lang.code) } },
                                label = { Text(lang.labelAr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentIndigo,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("الترجمة التلقائية الافتراضية", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.sadacaption.app.data.TranslationTarget.entries.forEach { target ->
                            FilterChip(
                                selected = settings.translationTargetCode == target.code,
                                onClick = { viewModel.updateSettings { it.copy(translationTargetCode = target.code) } },
                                label = { Text(target.labelAr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = AccentCyan
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
