package com.sadacaption.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.sadacaption.app.data.AiEngineMode
import com.sadacaption.app.data.AppSettings
import com.sadacaption.app.data.CaptionSegment
import com.sadacaption.app.data.CaptionStylePreset
import com.sadacaption.app.data.LanguageOption
import com.sadacaption.app.data.TimeFormatters
import com.sadacaption.app.data.TranslationTarget
import androidx.compose.material.icons.rounded.Translate
import com.sadacaption.app.ui.MainViewModel
import com.sadacaption.app.ui.StudioState
import com.sadacaption.app.ui.WorkPhase
import com.sadacaption.app.ui.components.CaptionPreviewOverlay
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
import kotlinx.coroutines.delay

private enum class StudioTab(val titleAr: String, val icon: ImageVector) {
    CAPTIONS("الكابشن", Icons.Rounded.Subtitles),
    STYLE("التصميم", Icons.Rounded.Style),
    EXPORT("التصدير", Icons.Rounded.Upload)
}

@Composable
fun StudioScreen(
    studio: StudioState,
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var activeTab by remember { mutableStateOf(StudioTab.CAPTIONS) }
    var editingSegment by remember { mutableStateOf<CaptionSegment?>(null) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(studio.videoDurationMs.coerceAtLeast(1L)) }

    LaunchedEffect(studio.videoUri) {
        studio.videoUri?.let { uri ->
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = false
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (exoPlayer.duration > 0L) {
                    totalDurationMs = exoPlayer.duration
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L) totalDurationMs = exoPlayer.duration
            delay(65L)
        }
    }

    val activeSegment = remember(studio.segments, currentPosMs) {
        studio.segments.firstOrNull { currentPosMs in it.startMs..it.endMs }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "رجوع",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = studio.videoName.ifBlank { "استوديو الكابشن" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TextPrimary
                )
                Text(
                    text = if (settings.engineMode == AiEngineMode.GROQ_CLOUD) {
                        "Groq Whisper V3 Turbo"
                    } else {
                        "Whisper.cpp المحلي"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentCyan
                )
            }
            if (studio.segments.isNotEmpty() && studio.phase == WorkPhase.IDLE) {
                IconButton(onClick = { viewModel.generateCaptions() }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "إعادة التوليد",
                        tint = TextPrimary
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "الإعدادات",
                    tint = TextPrimary
                )
            }
        }

        // Video Preview Box with live caption overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(255.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
                .clickable {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                    }
                },
                update = { pv -> pv.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )

            // Live WYSIWYG caption overlay
            CaptionPreviewOverlay(
                segment = activeSegment ?: studio.segments.firstOrNull()?.takeIf { currentPosMs == 0L && studio.segments.isNotEmpty() },
                positionMs = if (activeSegment != null) currentPosMs else studio.segments.firstOrNull()?.startMs ?: 0L,
                style = studio.style
            )

            // Subtle play icon when paused
            if (!isPlaying && studio.phase == WorkPhase.IDLE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "تشغيل",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Working overlay
            if (studio.phase != WorkPhase.IDLE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BgDeep.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        CircularProgressIndicator(
                            color = AccentIndigoBright,
                            strokeWidth = 3.5.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = studio.statusMessage,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        if (studio.phase == WorkPhase.EXPORTING || studio.phase == WorkPhase.EXTRACTING || studio.phase == WorkPhase.TRANSLATING) {
                            LinearProgressIndicator(
                                progress = { studio.progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = AccentIndigoBright,
                                trackColor = SurfaceElevated
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${(studio.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentCyan
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { viewModel.cancelWork() }) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = AccentRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إلغاء", color = AccentRed)
                        }
                    }
                }
            }
        }

        // Compact Playback Scrubber
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = TextPrimary
                )
            }
            Text(
                text = TimeFormatters.formatShort(currentPosMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Slider(
                value = if (totalDurationMs > 0L) (currentPosMs.toFloat() / totalDurationMs).coerceIn(0f, 1f) else 0f,
                onValueChange = { frac ->
                    val target = (frac * totalDurationMs).toLong()
                    exoPlayer.seekTo(target)
                    currentPosMs = target
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                colors = SliderDefaults.colors(
                    thumbColor = AccentIndigoBright,
                    activeTrackColor = AccentIndigo,
                    inactiveTrackColor = SurfaceElevated
                )
            )
            Text(
                text = TimeFormatters.formatShort(totalDurationMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        // Studio Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceDark)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StudioTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable { activeTab = tab },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) AccentIndigo else Color.Transparent
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (selected) Color.White else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tab.titleAr,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else TextSecondary
                        )
                    }
                }
            }
        }

        // Tab Body
        Box(modifier = Modifier.weight(1f)) {
            when (activeTab) {
                StudioTab.CAPTIONS -> CaptionsTabContent(
                    studio = studio,
                    settings = settings,
                    activeSegmentId = activeSegment?.id,
                    onGenerate = {
                        if (!viewModel.isCurrentEngineReady()) {
                            onOpenSettings()
                        } else {
                            viewModel.generateCaptions()
                        }
                    },
                    onSelectLanguage = { code -> viewModel.updateSettings { it.copy(languageCode = code) } },
                    onSelectTranslationTarget = { code -> viewModel.updateSettings { it.copy(translationTargetCode = code) } },
                    onTranslateExisting = { target -> viewModel.translateExistingCaptions(target) },
                    onRegroupWords = { count -> viewModel.regroupCaptions(count) },
                    onSeekTo = { ms ->
                        exoPlayer.seekTo(ms)
                        currentPosMs = ms
                    },
                    onEditSegment = { seg -> editingSegment = seg },
                    onDeleteSegment = { id -> viewModel.deleteSegment(id) },
                    onNudgeSegment = { id, startD, endD -> viewModel.nudgeSegmentTime(id, startD, endD) },
                    onAddSegment = { viewModel.addSegmentAt(currentPosMs) }
                )

                StudioTab.STYLE -> StyleTabContent(
                    studio = studio,
                    viewModel = viewModel
                )

                StudioTab.EXPORT -> ExportTabContent(
                    studio = studio,
                    onExportMp4 = { viewModel.exportVideoMp4() },
                    onShareVideo = { uri ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة الفيديو"))
                    },
                    onSaveSrt = {
                        viewModel.saveSrt().onFailure { onToast(it.message ?: "فشل حفظ SRT") }
                    },
                    onShareSrt = {
                        runCatching {
                            val uri = viewModel.createShareSrtUri()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة ملف SRT"))
                        }.onFailure { onToast(it.message ?: "فشل المشاركة") }
                    },
                    onSaveVtt = {
                        viewModel.saveVtt().onFailure { onToast(it.message ?: "فشل حفظ VTT") }
                    },
                    onCopyText = {
                        val txt = viewModel.fullTranscriptText()
                        if (txt.isNotBlank()) {
                            clipboard.setText(AnnotatedString(txt))
                            onToast("تم نسخ النص الكامل ✓")
                        }
                    }
                )
            }
        }
    }

    // Edit Caption Dialog
    editingSegment?.let { seg ->
        var text by remember(seg.id) { mutableStateOf(seg.text) }
        AlertDialog(
            onDismissRequest = { editingSegment = null },
            containerColor = SurfaceDark,
            title = { Text("تعديل نص الكابشن", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("النص") },
                        minLines = 2
                    )
                    Text(
                        text = "${TimeFormatters.formatShort(seg.startMs)} → ${TimeFormatters.formatShort(seg.endMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AccentCyan
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateSegmentText(seg.id, text.trim())
                        editingSegment = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentIndigo)
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSegment = null }) {
                    Text("إلغاء", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CaptionsTabContent(
    studio: StudioState,
    settings: AppSettings,
    activeSegmentId: String?,
    onGenerate: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectTranslationTarget: (String) -> Unit,
    onTranslateExisting: (TranslationTarget) -> Unit,
    onRegroupWords: (Int) -> Unit,
    onSeekTo: (Long) -> Unit,
    onEditSegment: (CaptionSegment) -> Unit,
    onDeleteSegment: (String) -> Unit,
    onNudgeSegment: (String, Long, Long) -> Unit,
    onAddSegment: () -> Unit
) {
    if (studio.segments.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "لغة الكلام في الفيديو",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LanguageOption.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.languageCode == lang.code,
                        onClick = { onSelectLanguage(lang.code) },
                        label = { Text(lang.labelAr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentIndigo,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Text(
                text = "ترجمة الكابشن إلى (اختياري)",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TranslationTarget.entries.forEach { target ->
                    FilterChip(
                        selected = settings.translationTargetCode == target.code,
                        onClick = { onSelectTranslationTarget(target.code) },
                        label = { Text(target.labelAr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCyan.copy(alpha = 0.25f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }
            }

            val selectedTarget = TranslationTarget.fromCode(settings.translationTargetCode)
            if (selectedTarget != TranslationTarget.NONE && selectedTarget != TranslationTarget.EN) {
                Text(
                    text = "تتم الترجمة إلى ${selectedTarget.labelAr} مجاناً عبر مفتاح Groq مع الحفاظ على التوقيت الدقيق.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.sp,
                    color = AccentCyan
                )
            } else if (selectedTarget == TranslationTarget.EN) {
                Text(
                    text = "يدعم الترجمة المباشرة إلى الإنجليزية عبر Groq أو محلياً بدون إنترنت (Whisper.cpp).",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.sp,
                    color = AccentGreen
                )
            }

            Text(
                text = "عدد الكلمات في كل سطر: ${settings.maxWordsPerCaption} كلمات",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Slider(
                value = settings.maxWordsPerCaption.toFloat(),
                onValueChange = { onRegroupWords(it.toInt()) },
                valueRange = 2f..8f,
                steps = 5,
                colors = SliderDefaults.colors(
                    thumbColor = AccentAmber,
                    activeTrackColor = AccentAmber
                )
            )

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onGenerate,
                enabled = studio.phase == WorkPhase.IDLE,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentIndigo)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (selectedTarget != TranslationTarget.NONE) {
                        "توليد وترجمة إلى ${selectedTarget.labelAr}"
                    } else {
                        "توليد الكابشن تلقائياً"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    } else {
        val listState = rememberLazyListState()
        Column(modifier = Modifier.fillMaxSize()) {
            // Controls row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${studio.segments.size} سطر" + (studio.lastProcessingTimeMs?.let {
                        " • ${String.format("%.1f", it / 1000f)}ث"
                    } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentCyan
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 4, 6).forEach { count ->
                        val sel = settings.maxWordsPerCaption == count
                        Surface(
                            modifier = Modifier.clickable { onRegroupWords(count) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (sel) AccentIndigo else SurfaceElevated
                        ) {
                            Text(
                                text = "$count كلمات",
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) Color.White else TextSecondary
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.clickable { onAddSegment() },
                        shape = RoundedCornerShape(8.dp),
                        color = AccentGreen.copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(14.dp))
                            Text("إضافة", style = MaterialTheme.typography.labelSmall, color = AccentGreen)
                        }
                    }
                }
            }

            // One-tap translate bar for existing captions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "ترجمة فورية:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                listOf(
                    TranslationTarget.AR,
                    TranslationTarget.EN,
                    TranslationTarget.FR,
                    TranslationTarget.ES
                ).forEach { target ->
                    Surface(
                        modifier = Modifier.clickable(enabled = studio.phase == WorkPhase.IDLE) {
                            onTranslateExisting(target)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = target.labelAr,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCyan
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(studio.segments, key = { it.id }) { seg ->
                    val isActive = seg.id == activeSegmentId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSeekTo(seg.startMs) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isActive) AccentIndigo.copy(alpha = 0.2f) else SurfaceDark,
                        border = BorderStroke(1.dp, if (isActive) AccentIndigoBright else BorderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${TimeFormatters.formatShort(seg.startMs)} - ${TimeFormatters.formatShort(seg.endMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActive) AccentAmber else AccentCyan
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "-0.1",
                                        modifier = Modifier
                                            .clickable { onNudgeSegment(seg.id, -100L, -100L) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "+0.1",
                                        modifier = Modifier
                                            .clickable { onNudgeSegment(seg.id, 100L, 100L) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    IconButton(
                                        onClick = { onEditSegment(seg) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "تعديل", tint = TextPrimary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteSegment(seg.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = AccentRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = seg.text,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleTabContent(
    studio: StudioState,
    viewModel: MainViewModel
) {
    val style = studio.style
    val colorSwatches = listOf(
        0xFFFFFFFFL,
        0xFFFBBF24L,
        0xFF22D3EEL,
        0xFF10B981L,
        0xFFF472B6L,
        0xFF818CF8L
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("قوالب جاهزة", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CaptionStylePreset.entries.forEach { preset ->
                val selected = style.presetId == preset.id
                Surface(
                    modifier = Modifier.clickable { viewModel.applyPreset(preset) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) AccentIndigo else SurfaceDark,
                    border = BorderStroke(1.dp, if (selected) AccentIndigoBright else BorderSubtle)
                ) {
                    Text(
                        text = preset.titleAr,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else TextPrimary
                    )
                }
            }
        }

        // Size Slider
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("حجم الخط", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text("${style.fontSizeSp.toInt()}", style = MaterialTheme.typography.labelMedium, color = AccentCyan)
            }
            Slider(
                value = style.fontSizeSp,
                onValueChange = { v -> viewModel.updateStyle { it.copy(fontSizeSp = v) } },
                valueRange = 16f..40f,
                colors = SliderDefaults.colors(thumbColor = AccentIndigoBright, activeTrackColor = AccentIndigo)
            )
        }

        // Position Slider
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("موضع الكابشن عمودياً", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text(
                    text = when {
                        style.verticalPosition < 0.35f -> "أعلى"
                        style.verticalPosition < 0.65f -> "وسط"
                        else -> "أسفل"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentCyan
                )
            }
            Slider(
                value = style.verticalPosition,
                onValueChange = { v -> viewModel.updateStyle { it.copy(verticalPosition = v) } },
                valueRange = 0.16f..0.88f,
                colors = SliderDefaults.colors(thumbColor = AccentIndigoBright, activeTrackColor = AccentIndigo)
            )
        }

        // Box Opacity
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("شفافية الخلفية", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text("${(style.boxAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = AccentCyan)
            }
            Slider(
                value = style.boxAlpha,
                onValueChange = { v -> viewModel.updateStyle { it.copy(boxAlpha = v) } },
                valueRange = 0f..0.95f,
                colors = SliderDefaults.colors(thumbColor = AccentIndigoBright, activeTrackColor = AccentIndigo)
            )
        }

        // Highlight Color Swatches
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("لون تمييز الكلمة النشطة", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                colorSwatches.forEach { argb ->
                    val selected = style.highlightColor == argb
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) Color.White else BorderSubtle,
                                shape = CircleShape
                            )
                            .clickable { viewModel.updateStyle { it.copy(highlightColor = argb) } }
                    )
                }
            }
        }

        // Toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("تظليل الكلمة أثناء النطق", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Switch(
                checked = style.wordHighlightEnabled,
                onCheckedChange = { v -> viewModel.updateStyle { it.copy(wordHighlightEnabled = v) } },
                colors = SwitchDefaults.colors(checkedTrackColor = AccentIndigo)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("شريط ملون خلف الكلمة النشطة", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Switch(
                checked = style.activeWordPill,
                onCheckedChange = { v -> viewModel.updateStyle { it.copy(activeWordPill = v) } },
                colors = SwitchDefaults.colors(checkedTrackColor = AccentIndigo)
            )
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ExportTabContent(
    studio: StudioState,
    onExportMp4: () -> Unit,
    onShareVideo: (android.net.Uri) -> Unit,
    onSaveSrt: () -> Unit,
    onShareSrt: () -> Unit,
    onSaveVtt: () -> Unit,
    onCopyText: () -> Unit
) {
    val hasCaptions = studio.segments.isNotEmpty()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = AccentIndigoBright)
                    Spacer(Modifier.width(8.dp))
                    Text("تصدير فيديو MP4 مع الكابشن", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(
                    text = "يدمج الكابشن المصمم مباشرة داخل الفيديو بجودة عالية ويحفظه في المعرض.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Button(
                    onClick = onExportMp4,
                    enabled = hasCaptions && studio.phase == WorkPhase.IDLE,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentIndigo)
                ) {
                    Text("تصدير الفيديو للمعرض", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }

                studio.exportedVideoUri?.let { uri ->
                    OutlinedButton(
                        onClick = { onShareVideo(uri) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = AccentGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("مشاركة الفيديو المصدّر", color = AccentGreen)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSaveSrt,
                enabled = hasCaptions,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("حفظ SRT")
            }
            OutlinedButton(
                onClick = onSaveVtt,
                enabled = hasCaptions,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("حفظ VTT")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onShareSrt,
                enabled = hasCaptions,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("مشاركة SRT")
            }
            OutlinedButton(
                onClick = onCopyText,
                enabled = hasCaptions,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("نسخ النص")
            }
        }
    }
}
