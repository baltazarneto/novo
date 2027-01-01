package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BlueprintBeat
import com.example.data.model.CamelBlueprintData
import com.example.ui.components.StudioMetaChip
import com.example.ui.theme.CheckEmerald
import com.example.ui.theme.CyanCutaway
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViralAmber

@Composable
fun BlueprintScreen(
    onCloneCamelBlueprint: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Análise Frame a Frame",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Raio-X do vídeo \"How a Camel Infiltrated a Desert Base\" (00:00–01:25 • 9:16 60FPS).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Retention curve chart drawn natively on Canvas
        item {
            RetentionCurveCard(beats = CamelBlueprintData.beats)
        }

        // Clone CTA
        item {
            Button(
                onClick = onCloneCamelBlueprint,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("blueprint_clone_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ViralAmber, contentColor = ObsidianBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_clone_blueprint), style = MaterialTheme.typography.labelLarge)
            }
        }

        // Summary playbook
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill(label = "Legenda", value = "1 Palavra", accent = ViralAmber, modifier = Modifier.weight(1f))
                MetricPill(label = "Cortes", value = "1–3 seg", accent = CheckEmerald, modifier = Modifier.weight(1f))
                MetricPill(label = "Reviravoltas", value = "10+ Beats", accent = CyanCutaway, modifier = Modifier.weight(1f))
            }
        }

        item {
            Text(
                text = "Linha do tempo completa",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(CamelBlueprintData.beats) { beat ->
            BlueprintBeatCard(beat = beat)
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun MetricPill(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ElevatedCard)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun RetentionCurveCard(beats: List<BlueprintBeat>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SlateSurface)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = CheckEmerald)
            Text(
                text = "Curva de Retenção Estimada (MAS → ENTÃO)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            if (beats.size < 2) return@Canvas
            val w = size.width
            val h = size.height
            val stepX = w / (beats.size - 1)

            // Subtle baseline grid
            for (i in 0..2) {
                val gy = h * (0.2f + i * 0.3f)
                drawLine(OutlineSubtle.copy(alpha = 0.5f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1.5f)
            }

            val linePath = Path()
            val fillPath = Path()
            beats.forEachIndexed { idx, beat ->
                val x = idx * stepX
                val normalized = ((beat.retentionLevel - 0.72f) / 0.32f).coerceIn(0.08f, 0.96f)
                val y = h * (1f - normalized)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                fillPath,
                brush = Brush.verticalGradient(
                    listOf(ViralAmber.copy(alpha = 0.30f), Color.Transparent)
                )
            )
            drawPath(
                linePath,
                color = ViralAmber,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
            beats.forEachIndexed { idx, beat ->
                val x = idx * stepX
                val normalized = ((beat.retentionLevel - 0.72f) / 0.32f).coerceIn(0.08f, 0.96f)
                val y = h * (1f - normalized)
                drawCircle(color = Color(beat.beatType.badgeHex), radius = 4.5.dp.toPx(), center = Offset(x, y))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("00:00 Gancho", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text("00:46 Clímax", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text("01:25 Loop", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun BlueprintBeatCard(beat: BlueprintBeat) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ElevatedCard)
            .border(1.dp, Color(beat.beatType.badgeHex).copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioMetaChip(
                    text = beat.timestampRange,
                    accent = Color(beat.beatType.badgeHex),
                    textColor = Color(beat.beatType.badgeHex)
                )
                Text(
                    text = beat.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = beat.beatType.label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(beat.beatType.badgeHex)
            )
        }
        Text(
            text = beat.visualCue,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f)
        )
        Text(
            text = "Regra: ${beat.scriptTip}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}
