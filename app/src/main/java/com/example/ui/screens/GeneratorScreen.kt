package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CaptionMode
import com.example.data.model.CaptionStyle
import com.example.data.model.NicheCategory
import com.example.ui.components.LiveGeminiNoticeBanner
import com.example.ui.components.LocalAiNoticeBanner
import com.example.ui.theme.CheckEmerald
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.ElevatedCardHigh
import com.example.ui.theme.FailCrimson
import com.example.ui.theme.FailCrimsonContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViralAmber
import com.example.viewmodel.GeneratorFormState

private val quickIdeas = listOf(
    "Soldado escondido dentro de um camelo",
    "Como fugir de uma ilha usando sucata",
    "O cavalo de madeira que enganou uma cidade",
    "Por que submarinos implodem no fundo do mar"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(
    form: GeneratorFormState,
    isLiveAiConnected: Boolean,
    isTtsReady: Boolean,
    onUpdateForm: ((GeneratorFormState) -> GeneratorFormState) -> Unit,
    onTestVoice: () -> Unit,
    onGenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Gerador Automático",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Estrutura viral com gancho no segundo 0, cadeia MAS → ENTÃO, voz e legendas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            if (isLiveAiConnected) {
                LiveGeminiNoticeBanner()
            } else {
                LocalAiNoticeBanner()
            }
        }

        // Topic input
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ideia ou tema do Short",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = form.topic,
                    onValueChange = { txt -> onUpdateForm { it.copy(topic = txt) } },
                    placeholder = { Text("Ex.: ${form.niche.sampleTopic}") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generator_topic_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ViralAmber,
                        unfocusedBorderColor = OutlineSubtle,
                        focusedContainerColor = SlateSurface,
                        unfocusedContainerColor = SlateSurface
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickIdeas.forEach { idea ->
                        FilterChip(
                            selected = form.topic == idea,
                            onClick = { onUpdateForm { it.copy(topic = idea) } },
                            label = { Text(idea, style = MaterialTheme.typography.bodySmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ViralAmber.copy(alpha = 0.2f),
                                selectedLabelColor = ViralAmber
                            )
                        )
                    }
                }
            }
        }

        // Niche Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Estilo do roteiro",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                NicheCategory.entries.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { niche ->
                            val selected = form.niche == niche
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) ViralAmber.copy(alpha = 0.14f) else ElevatedCard)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) ViralAmber else OutlineSubtle,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onUpdateForm { it.copy(niche = niche) } }
                                    .padding(12.dp)
                                    .testTag("niche_${niche.name.lowercase()}"),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = niche.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) ViralAmber else MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = niche.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Duration selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Duração alvo",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30 to "30s Rápido", 60 to "60s Viral", 85 to "85s Camelo").forEach { (sec, label) ->
                        val selected = form.targetDurationSec == sec
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateForm { it.copy(targetDurationSec = sec) } },
                            label = { Text(label) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("duration_$sec"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ViralAmber,
                                selectedLabelColor = ObsidianBg
                            )
                        )
                    }
                }
            }
        }

        // Caption Style & Mode
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SlateSurface)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Legendas dinâmicas",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = form.captionMode == mode,
                            onClick = { onUpdateForm { it.copy(captionMode = mode) } },
                            label = { Text(mode.label, style = MaterialTheme.typography.bodySmall) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CheckEmerald.copy(alpha = 0.22f),
                                selectedLabelColor = CheckEmerald
                            )
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptionStyle.entries.forEach { style ->
                        val selected = form.captionStyle == style
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ElevatedCardHigh else ElevatedCard)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) Color(style.textColorHex) else OutlineSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onUpdateForm { it.copy(captionStyle = style) } }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(style.textColorHex))
                                    .border(1.dp, Color.Black, CircleShape)
                            )
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }

        // Voice tuning
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SlateSurface)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Narração por voz (TTS)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isTtsReady) "Voz ativa" else "Inicializando",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTtsReady) CheckEmerald else ViralAmber
                    )
                }
                Text(
                    text = "Velocidade: ${String.format("%.2fx", form.speechRate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = form.speechRate,
                    onValueChange = { v -> onUpdateForm { it.copy(speechRate = v) } },
                    valueRange = 0.85f..1.45f,
                    colors = SliderDefaults.colors(thumbColor = ViralAmber, activeTrackColor = ViralAmber)
                )
                Text(
                    text = "Tom da voz: ${String.format("%.2f", form.speechPitch)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = form.speechPitch,
                    onValueChange = { v -> onUpdateForm { it.copy(speechPitch = v) } },
                    valueRange = 0.80f..1.30f,
                    colors = SliderDefaults.colors(thumbColor = CheckEmerald, activeTrackColor = CheckEmerald)
                )
                OutlinedButton(
                    onClick = onTestVoice,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("test_voice_button")
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ouvir Teste de Voz")
                }
            }
        }

        // Generate error display
        if (!form.errorMessage.isNullOrBlank()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(FailCrimsonContainer)
                        .border(1.dp, FailCrimson.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = FailCrimson
                    )
                }
            }
        }

        // Generate CTA
        item {
            Button(
                onClick = onGenerate,
                enabled = !form.isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("generate_script_cta"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ViralAmber,
                    contentColor = ObsidianBg
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (form.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = ObsidianBg,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Montando roteiro e cenas...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_generate_script), style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
