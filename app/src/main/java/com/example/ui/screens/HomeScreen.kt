package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ShortsProject
import com.example.ui.components.LiveGeminiNoticeBanner
import com.example.ui.components.LocalAiNoticeBanner
import com.example.ui.components.RetentionScoreBadge
import com.example.ui.components.StudioMetaChip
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

@Composable
fun HomeScreen(
    projects: List<ShortsProject>,
    isLiveAiConnected: Boolean,
    onCreateNew: () -> Unit,
    onOpenProject: (ShortsProject, Boolean) -> Unit,
    onDuplicateProject: (ShortsProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onCloneCamelTemplate: () -> Unit,
    onOpenBlueprint: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ViralAmber),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Estúdio automático de Shorts 9:16 com voz e legendas",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                StudioMetaChip(text = "9:16 • MP4", accent = ViralAmber, textColor = ViralAmber)
            }
        }

        item {
            if (isLiveAiConnected) {
                LiveGeminiNoticeBanner()
            } else {
                LocalAiNoticeBanner()
            }
        }

        // Featured Hero Card echoing the analyzed viral video
        item {
            HeroViralTemplateCard(
                onCreateNew = onCreateNew,
                onCloneCamel = onCloneCamelTemplate,
                onOpenBlueprint = onOpenBlueprint
            )
        }

        // Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Seus Projetos (${projects.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = onCreateNew,
                    modifier = Modifier.testTag("home_new_short_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Novo", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (projects.isEmpty()) {
            item {
                EmptyProjectsCard(onCreateNew = onCreateNew)
            }
        } else {
            items(projects, key = { it.id }) { project ->
                ProjectCard(
                    project = project,
                    onPlay = { onOpenProject(project, true) },
                    onEdit = { onOpenProject(project, false) },
                    onDuplicate = { onDuplicateProject(project) },
                    onDelete = { onDeleteProject(project.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun HeroViralTemplateCard(
    onCreateNew: () -> Unit,
    onCloneCamel: () -> Unit,
    onOpenBlueprint: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_scene_desert_day_1798769729897)
    } else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SlateSurface)
            .border(1.dp, ViralAmber.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_scene_desert_day_1798769729897,
            contentDescription = "Modelo viral no deserto",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBg.copy(alpha = 0.96f),
                            0.62f to ObsidianBg.copy(alpha = 0.80f),
                            1.0f to Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RetentionScoreBadge(score = 98)
                StudioMetaChip(
                    text = "GANCHO • MAS → ENTÃO",
                    accent = CheckEmerald,
                    textColor = CheckEmerald
                )
            }
            Text(
                text = "Fórmula do Camelo\nPronta pra Usar",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White
            )
            Text(
                text = "11 cenas dinâmicas, raio-X, check/X animados, narração em voz alta e legendas palavra por palavra.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 2
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onCreateNew,
                    modifier = Modifier.testTag("hero_generate_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ViralAmber,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Criar Short", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onCloneCamel,
                    modifier = Modifier.testTag("hero_clone_camel_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text("Clonar", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
                OutlinedButton(
                    onClick = onOpenBlueprint,
                    modifier = Modifier.testTag("hero_blueprint_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Text("Análise", style = MaterialTheme.typography.labelMedium, color = ViralAmber)
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: ShortsProject,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbRes = project.scenes.firstOrNull()?.mood?.defaultDrawableRes
        ?: R.drawable.img_scene_desert_day_1798769729897
    val thumbModel: Any = project.scenes.firstOrNull()?.customImageUri?.takeIf { it.isNotBlank() } ?: thumbRes
    val previewPainter = if (LocalInspectionMode.current) painterResource(thumbRes) else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
            .clickable { onEdit() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ElevatedCard)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElevatedCardHigh)
                    .clickable { onPlay() }
            ) {
                AsyncImage(
                    model = thumbModel,
                    contentDescription = project.title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RetentionScoreBadge(score = project.retentionScore)
                    Text(
                        text = "${project.scenes.size} cenas • ${formatDuration(project.totalDurationSec)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Subtitles,
                        contentDescription = null,
                        tint = ViralAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${project.captionMode.label} • ${project.captionStyle.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("duplicate_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_duplicate_project),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_project),
                        tint = FailCrimson.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyProjectsCard(onCreateNew: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SlateSurface)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.VideoLibrary,
            contentDescription = null,
            tint = ViralAmber,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = stringResource(R.string.empty_projects_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.empty_projects_desc),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Button(
            onClick = onCreateNew,
            colors = ButtonDefaults.buttonColors(containerColor = ViralAmber, contentColor = ObsidianBg),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(R.string.action_new_short))
        }
    }
}
