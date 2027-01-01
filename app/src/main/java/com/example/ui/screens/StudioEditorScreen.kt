package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CameraMotion
import com.example.data.model.CaptionMode
import com.example.data.model.CaptionStyle
import com.example.data.model.OverlayType
import com.example.data.model.SceneMood
import com.example.data.model.ShortsProject
import com.example.data.model.ShortsScene
import com.example.media.VideoShareHelper
import com.example.ui.components.RetentionScoreBadge
import com.example.ui.components.ShortsStageCanvas
import com.example.ui.components.formatDuration
import com.example.ui.theme.CheckEmerald
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.ElevatedCardHigh
import com.example.ui.theme.FailCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViralAmber
import com.example.viewmodel.ExportUiState
import com.example.viewmodel.PlaybackState

@Composable
fun StudioEditorScreen(
    project: ShortsProject,
    playback: PlaybackState,
    exportState: ExportUiState,
    onBack: () -> Unit,
    onSelectScene: (Int) -> Unit,
    onTogglePlayback: () -> Unit,
    onRestartPlayback: () -> Unit,
    onToggleVoice: () -> Unit,
    onUpdateProject: ((ShortsProject) -> ShortsProject) -> Unit,
    onUpdateScene: (String, (ShortsScene) -> ShortsScene) -> Unit,
    onAddScene: () -> Unit,
    onDeleteScene: (String) -> Unit,
    onMoveScene: (Int, Int) -> Unit,
    onTestVoice: () -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onDismissExportDialog: () -> Unit,
    generatingImageSceneId: String? = null,
    imageGenError: String? = null,
    onGenerateAiImage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    var imageTargetSceneId by remember { mutableStateOf<String?>(null) }

    BackHandler { onBack() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val sceneId = imageTargetSceneId
        if (uri != null && sceneId != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onUpdateScene(sceneId) { it.copy(customImageUri = uri.toString()) }
        }
        imageTargetSceneId = null
    }

    val safeIndex = playback.sceneIndex.coerceIn(0, (project.scenes.size - 1).coerceAtLeast(0))
    val currentScene = project.scenes.getOrNull(safeIndex)

    Column(modifier = modifier.fillMaxSize()) {
        // Studio Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SlateSurface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${project.scenes.size} cenas • ${formatDuration(project.totalDurationSec)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    RetentionScoreBadge(score = project.retentionScore)
                }
            }
            Button(
                onClick = onStartExport,
                modifier = Modifier.testTag("export_mp4_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ViralAmber, contentColor = ObsidianBg),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("MP4", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Scrollable Studio Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live 9:16 Stage Preview
            if (currentScene != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShortsStageCanvas(
                            scene = currentScene,
                            progress = playback.sceneProgress,
                            captionStyle = project.captionStyle,
                            captionMode = project.captionMode,
                            captionYFraction = project.captionYFraction,
                            modifier = Modifier.width(232.dp)
                        )

                        // Player Transport Bar
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ElevatedCard)
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = onRestartPlayback,
                                modifier = Modifier.testTag("player_restart_button")
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = stringResource(R.string.cd_restart), tint = TextSecondary)
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ViralAmber)
                                    .clickable { onTogglePlayback() }
                                    .testTag("player_play_pause_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            IconButton(
                                onClick = onToggleVoice,
                                modifier = Modifier.testTag("player_voice_toggle")
                            ) {
                                Icon(
                                    imageVector = if (playback.voiceEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = "Alternar voz",
                                    tint = if (playback.voiceEnabled) CheckEmerald else TextSecondary
                                )
                            }
                        }

                        // Beat Timeline Scrubber Strip
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            itemsIndexed(project.scenes) { idx, scene ->
                                val selected = idx == safeIndex
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Color(scene.beatType.badgeHex).copy(alpha = 0.22f) else ElevatedCard)
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) Color(scene.beatType.badgeHex) else OutlineSubtle,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectScene(idx) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("timeline_scene_$idx"),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${scene.beatType.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color(scene.beatType.badgeHex) else TextSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = formatDuration(scene.durationSec),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Editor Sub-tabs
            item {
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = SlateSurface,
                    contentColor = ViralAmber,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)),
                    indicator = { positions ->
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(positions[activeTab]),
                            color = ViralAmber
                        )
                    }
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier.testTag("studio_tab_scenes"),
                        text = { Text("Cenas (${project.scenes.size})") }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        modifier = Modifier.testTag("studio_tab_style"),
                        text = { Text("Voz & Legenda") }
                    )
                }
            }

            if (activeTab == 0 && currentScene != null) {
                item {
                    SelectedSceneEditorCard(
                        scene = currentScene,
                        totalScenes = project.scenes.size,
                        isGeneratingImage = generatingImageSceneId == currentScene.id,
                        imageGenError = imageGenError,
                        onUpdate = { transform -> onUpdateScene(currentScene.id, transform) },
                        onMoveUp = { onMoveScene(safeIndex, -1) },
                        onMoveDown = { onMoveScene(safeIndex, 1) },
                        onDelete = { onDeleteScene(currentScene.id) },
                        onGenerateAiImage = { onGenerateAiImage(currentScene.id) },
                        onPickPhoto = {
                            imageTargetSceneId = currentScene.id
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
                item {
                    OutlinedButton(
                        onClick = onAddScene,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("add_scene_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_scene))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Adicionar Nova Cena ao Short")
                    }
                }
            } else {
                item {
                    VoiceAndCaptionSettingsCard(
                        project = project,
                        onUpdateProject = onUpdateProject,
                        onTestVoice = onTestVoice
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (exportState.showDialog) {
        ExportProgressDialog(
            state = exportState,
            projectTitle = project.title,
            onCancel = onCancelExport,
            onDismiss = onDismissExportDialog,
            onShare = { uriString ->
                VideoShareHelper.shareVideo(context, uriString, project.title)
            }
        )
    }
}

@Composable
private fun SelectedSceneEditorCard(
    scene: ShortsScene,
    totalScenes: Int,
    isGeneratingImage: Boolean,
    imageGenError: String?,
    onUpdate: ((ShortsScene) -> ShortsScene) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onGenerateAiImage: () -> Unit,
    onPickPhoto: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SlateSurface)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Cena ${scene.index + 1} • ${scene.beatType.label}",
                style = MaterialTheme.typography.titleMedium,
                color = Color(scene.beatType.badgeHex),
                fontWeight = FontWeight.Bold
            )
            Row {
                IconButton(onClick = onMoveUp, enabled = scene.index > 0) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.cd_move_up), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMoveDown, enabled = scene.index < totalScenes - 1) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.cd_move_down), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, enabled = totalScenes > 1) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_scene), tint = FailCrimson, modifier = Modifier.size(18.dp))
                }
            }
        }

        OutlinedTextField(
            value = scene.narration,
            onValueChange = { txt -> onUpdate { it.copy(narration = txt) } },
            label = { Text("Narração falada (legendas sincronizadas)") },
            minLines = 2,
            maxLines = 5,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("scene_narration_input"),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ViralAmber,
                unfocusedBorderColor = OutlineSubtle
            )
        )

        OutlinedTextField(
            value = scene.highlightWord,
            onValueChange = { txt -> onUpdate { it.copy(highlightWord = txt) } },
            label = { Text("Palavra de destaque na legenda") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ViralAmber,
                unfocusedBorderColor = OutlineSubtle
            )
        )

        // Scene artwork & photo picker
        Text("Cenário 9:16", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SceneMood.entries.forEach { mood ->
                FilterChip(
                    selected = scene.mood == mood && scene.customImageUri == null,
                    onClick = { onUpdate { it.copy(mood = mood, customImageUri = null) } },
                    label = { Text(mood.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ViralAmber,
                        selectedLabelColor = ObsidianBg
                    )
                )
            }
            OutlinedButton(
                onClick = onPickPhoto,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("pick_scene_photo_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = stringResource(R.string.cd_pick_photo), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Minha Foto")
            }
        }

        // Runtime Gemini AI Image Generation button
        Button(
            onClick = onGenerateAiImage,
            enabled = !isGeneratingImage,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("generate_scene_ai_image_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = CheckEmerald.copy(alpha = 0.22f),
                contentColor = CheckEmerald
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (isGeneratingImage) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = CheckEmerald,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Gerando arte IA 9:16 (30–60s)...")
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_generate_ai_image))
            }
        }

        if (!imageGenError.isNullOrBlank()) {
            Text(
                text = imageGenError,
                style = MaterialTheme.typography.bodySmall,
                color = FailCrimson
            )
        }

        // Viral Overlays
        Text("Overlay visual (estilo Camelo)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OverlayType.entries.forEach { overlay ->
                FilterChip(
                    selected = scene.overlayType == overlay,
                    onClick = { onUpdate { it.copy(overlayType = overlay) } },
                    label = { Text(overlay.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CheckEmerald.copy(alpha = 0.24f),
                        selectedLabelColor = CheckEmerald
                    )
                )
            }
        }

        // Camera Motion
        Text("Movimento de câmera", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CameraMotion.entries.forEach { motion ->
                FilterChip(
                    selected = scene.cameraMotion == motion,
                    onClick = { onUpdate { it.copy(cameraMotion = motion) } },
                    label = { Text(motion.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElevatedCardHigh,
                        selectedLabelColor = ViralAmber
                    )
                )
            }
        }
    }
}

@Composable
private fun VoiceAndCaptionSettingsCard(
    project: ShortsProject,
    onUpdateProject: ((ShortsProject) -> ShortsProject) -> Unit,
    onTestVoice: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SlateSurface)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Ritmo das legendas", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            CaptionMode.entries.forEach { mode ->
                FilterChip(
                    selected = project.captionMode == mode,
                    onClick = { onUpdateProject { it.copy(captionMode = mode) } },
                    label = { Text(mode.label, style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ViralAmber,
                        selectedLabelColor = ObsidianBg
                    )
                )
            }
        }

        Text("Estilo de cor", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CaptionStyle.entries.forEach { style ->
                FilterChip(
                    selected = project.captionStyle == style,
                    onClick = { onUpdateProject { it.copy(captionStyle = style) } },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(style.textColorHex).copy(alpha = 0.2f),
                        selectedLabelColor = Color(style.textColorHex)
                    )
                )
            }
        }

        Text("Posição vertical da legenda: ${(project.captionYFraction * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Slider(
            value = project.captionYFraction,
            onValueChange = { v -> onUpdateProject { it.copy(captionYFraction = v) } },
            valueRange = 0.50f..0.84f,
            colors = SliderDefaults.colors(thumbColor = ViralAmber, activeTrackColor = ViralAmber)
        )

        Text("Velocidade da narração: ${String.format("%.2fx", project.speechRate)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Slider(
            value = project.speechRate,
            onValueChange = { v ->
                onUpdateProject { proj ->
                    proj.copy(
                        speechRate = v,
                        scenes = proj.scenes.map { sc ->
                            sc.copy(durationSec = ShortsScene.estimateDurationSeconds(sc.narration, v))
                        }
                    )
                }
            },
            valueRange = 0.85f..1.45f,
            colors = SliderDefaults.colors(thumbColor = CheckEmerald, activeTrackColor = CheckEmerald)
        )

        Text("Tom da voz: ${String.format("%.2f", project.speechPitch)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Slider(
            value = project.speechPitch,
            onValueChange = { v -> onUpdateProject { it.copy(speechPitch = v) } },
            valueRange = 0.80f..1.30f,
            colors = SliderDefaults.colors(thumbColor = CheckEmerald, activeTrackColor = CheckEmerald)
        )

        OutlinedButton(onClick = onTestVoice, shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Testar Voz Agora")
        }
    }
}

@Composable
private fun ExportProgressDialog(
    state: ExportUiState,
    projectTitle: String,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onShare: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!state.isExporting) onDismiss() },
        containerColor = SlateSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    state.isExporting -> Text("Exportando MP4 9:16")
                    state.result?.success == true -> {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CheckEmerald)
                        Text("Short Pronto!")
                    }
                    else -> {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = FailCrimson)
                        Text("Falha na Exportação")
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    state.isExporting -> {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ViralAmber,
                            trackColor = ElevatedCard
                        )
                        Text(
                            text = "${(state.progress * 100).toInt()}% • ${state.stageLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    state.result?.success == true -> {
                        Text(
                            text = "\"$projectTitle\" foi renderizado em 720×1280 H.264.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (state.result.audioEmbedded) {
                                "Áudio narrado embutido no MP4 (AAC)."
                            } else {
                                "Vídeo exportado sem trilha TTS (motor de voz indisponível para síntese em arquivo neste aparelho)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.result.audioEmbedded) CheckEmerald else ViralAmber
                        )
                        Text(
                            text = state.result.displayPath,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    else -> {
                        Text(
                            text = state.result?.errorMessage ?: "Erro desconhecido ao gerar MP4.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FailCrimson
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (state.isExporting) {
                TextButton(onClick = onCancel) {
                    Text("Cancelar", color = FailCrimson)
                }
            } else if (state.result?.success == true) {
                Button(
                    onClick = { onShare(state.result.shareUriString) },
                    colors = ButtonDefaults.buttonColors(containerColor = ViralAmber, contentColor = ObsidianBg),
                    modifier = Modifier.testTag("share_exported_video_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share_video))
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Fechar") }
            }
        },
        dismissButton = {
            if (!state.isExporting && state.result?.success == true) {
                TextButton(onClick = onDismiss) { Text("Voltar") }
            }
        }
    )
}
