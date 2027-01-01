package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R
import java.util.UUID

enum class BeatType(val label: String, val badgeHex: Long) {
    HOOK("GANCHO", 0xFFFFB703),
    PROBLEM("PROBLEMA", 0xFFFF4D5A),
    RULE("REGRA", 0xFF38BDF8),
    SOLUTION("SOLUÇÃO", 0xFF00D4AA),
    ESCALATION("ESCALAÇÃO", 0xFFFF8C42),
    TWIST("VIRADA", 0xFFA855F7),
    CLIMAX("CLÍMAX", 0xFFFF4D5A),
    LOOP("LOOP FINAL", 0xFFFFB703)
}

enum class OverlayType(val label: String) {
    NONE("Nenhum"),
    YELLOW_CIRCLE("Círculo Amarelo"),
    GREEN_CHECK("Check Verde ✓"),
    RED_X("X Vermelho ✕"),
    BINOCULARS("Binóculo POV"),
    XRAY_CUTAWAY("Raio-X Cutaway"),
    HEARTS("Corações"),
    EXPLOSION_CONFETTI("Parabéns + Confete")
}

enum class CameraMotion(val label: String) {
    ZOOM_IN("Zoom Lento"),
    ZOOM_OUT("Afastar"),
    PAN_RIGHT("Panorâmica →"),
    WHIP_PAN("Whip-Pan Blur"),
    SHAKE("Tremor Explosão"),
    STATIC("Estática")
}

enum class SceneMood(
    val label: String,
    val startColorHex: Long,
    val endColorHex: Long,
    @DrawableRes val defaultDrawableRes: Int
) {
    DESERT_DAY(
        label = "Deserto Sol",
        startColorHex = 0xFF1565C0,
        endColorHex = 0xFFD9983A,
        defaultDrawableRes = R.drawable.img_scene_desert_day_1798769729897
    ),
    WORKSHOP(
        label = "Oficina Tática",
        startColorHex = 0xFF2E4D3E,
        endColorHex = 0xFFB07F3E,
        defaultDrawableRes = R.drawable.img_scene_workshop_1798769730706
    ),
    NIGHT_STEALTH(
        label = "Noite Furtiva",
        startColorHex = 0xFF0A1433,
        endColorHex = 0xFF2A2418,
        defaultDrawableRes = R.drawable.img_scene_night_stealth_1798769730937
    ),
    EXPLOSION_CLIMAX(
        label = "Explosão Clímax",
        startColorHex = 0xFF1C2342,
        endColorHex = 0xFFE85D04,
        defaultDrawableRes = R.drawable.img_scene_explosion_1798769731366
    )
}

enum class CaptionStyle(
    val label: String,
    val textColorHex: Long,
    val accentColorHex: Long
) {
    CAMEL_WHITE("Camelo Branco", 0xFFFFFFFF, 0xFFFFE14D),
    VIRAL_GOLD("Amarelo Impacto", 0xFFFFE14D, 0xFFFFFFFF),
    NEON_EMERALD("Verde Neon", 0xFF3BFF9E, 0xFFFFFFFF),
    ALERT_RED("Alerta Vermelho", 0xFFFF5566, 0xFFFFE14D)
}

enum class CaptionMode(val label: String, val wordsPerChunk: Int) {
    ONE_WORD("1 Palavra", 1),
    TWO_WORDS("2 Palavras", 2),
    SHORT_PHRASE("3 Palavras", 3)
}

enum class NicheCategory(val label: String, val subtitle: String, val sampleTopic: String) {
    INFILTRATION("Infiltração & Plano", "Estilo Camelo no Deserto", "Como um soldado se infiltrou em uma base dentro de um camelo"),
    HISTORY("História Insana", "Fatos reais absurdos", "O cavalo de madeira que enganou uma cidade inteira"),
    SCIENCE("Engenharia Improvável", "Gambiarras geniais", "Como construir um submarino secreto usando sucata"),
    CURIOSITY("Curiosidade Viral", "Ciência com humor", "Por que ninguém consegue sobreviver dentro de um cofre submerso")
}

data class ShortsScene(
    val id: String = UUID.randomUUID().toString(),
    val index: Int,
    val beatType: BeatType,
    val narration: String,
    val visualPrompt: String,
    val mood: SceneMood,
    val cameraMotion: CameraMotion,
    val overlayType: OverlayType,
    val highlightWord: String = "",
    val durationSec: Float = 4.5f,
    val customImageUri: String? = null,
    val bannerText: String = ""
) {
    val wordCount: Int
        get() = narration.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    companion object {
        fun estimateDurationSeconds(narration: String, speechRate: Float = 1.12f): Float {
            val words = narration.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            if (words == 0) return 2.5f
            val baseWordsPerSec = 2.6f * speechRate.coerceIn(0.75f, 1.6f)
            return (words / baseWordsPerSec + 0.55f).coerceIn(2.0f, 16.0f)
        }
    }
}

data class ShortsProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val topic: String,
    val niche: NicheCategory = NicheCategory.INFILTRATION,
    val captionStyle: CaptionStyle = CaptionStyle.CAMEL_WHITE,
    val captionMode: CaptionMode = CaptionMode.ONE_WORD,
    val speechRate: Float = 1.12f,
    val speechPitch: Float = 1.02f,
    val captionYFraction: Float = 0.72f,
    val scenes: List<ShortsScene>,
    val isTemplateGenerated: Boolean = true,
    val lastExportPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val totalDurationSec: Float
        get() = scenes.sumOf { it.durationSec.toDouble() }.toFloat()

    val totalWords: Int
        get() = scenes.sumOf { it.wordCount }

    val retentionScore: Int
        get() {
            if (scenes.isEmpty()) return 0
            var score = 58
            if (scenes.firstOrNull()?.beatType == BeatType.HOOK) score += 12
            val overlayVariety = scenes.map { it.overlayType }.filter { it != OverlayType.NONE }.toSet().size
            score += (overlayVariety * 4).coerceAtMost(16)
            val moodSwitches = scenes.zipWithNext().count { it.first.mood != it.second.mood }
            score += (moodSwitches * 3).coerceAtMost(9)
            if (scenes.any { it.beatType == BeatType.LOOP || it.beatType == BeatType.CLIMAX }) score += 5
            return score.coerceIn(45, 99)
        }
}

data class BlueprintBeat(
    val timestampRange: String,
    val label: String,
    val beatType: BeatType,
    val retentionLevel: Float,
    val visualCue: String,
    val scriptTip: String,
    val overlayType: OverlayType,
    val mood: SceneMood
)

object CamelBlueprintData {
    val beats: List<BlueprintBeat> = listOf(
        BlueprintBeat("00:00–00:02", "Gancho Instantâneo", BeatType.HOOK, 1.0f, "Close do camelo → Raio-X + círculo amarelo revelando o soldado", "Mostre o segredo visual no segundo 0.", OverlayType.YELLOW_CIRCLE, SceneMood.DESERT_DAY),
        BlueprintBeat("00:03–00:06", "O Problema", BeatType.PROBLEM, 0.90f, "Whip-pan na muralha + máscara de binóculo dos guardas", "Mostre por que o caminho normal falha.", OverlayType.BINOCULARS, SceneMood.DESERT_DAY),
        BlueprintBeat("00:07–00:09", "Regra do Mundo", BeatType.RULE, 0.84f, "Camelos de carga atravessando o portão livremente", "Estabeleça a brecha que o herói vai explorar.", OverlayType.NONE, SceneMood.DESERT_DAY),
        BlueprintBeat("00:10–00:13", "Construção", BeatType.SOLUTION, 0.88f, "Oficina sob rede camuflada, costelas de aço + lã real", "Valide o primeiro acerto com check verde.", OverlayType.GREEN_CHECK, SceneMood.WORKSHOP),
        BlueprintBeat("00:14–00:20", "Falha 1: Rodinhas", BeatType.PROBLEM, 0.92f, "Skate sob as patas traseiras deixando trilhos na areia", "Toda solução gera um problema mais engraçado.", OverlayType.RED_X, SceneMood.DESERT_DAY),
        BlueprintBeat("00:21–00:31", "Escalação: Dupla", BeatType.ESCALATION, 0.95f, "Namorada irritada entra atrás; sincroniza passo lateral", "Fato real (andar de camelo) + humor de casal.", OverlayType.GREEN_CHECK, SceneMood.WORKSHOP),
        BlueprintBeat("00:32–00:37", "Falha 2: 50°C", BeatType.PROBLEM, 0.87f, "Cutaway no calor + tanque azul de água fria na corcova", "Alterne tensão e engenharia improvisada.", OverlayType.XRAY_CUTAWAY, SceneMood.WORKSHOP),
        BlueprintBeat("00:38–00:45", "Falha 3: Caravana", BeatType.ESCALATION, 0.89f, "Camelo sozinho gera suspeita → entram na fila", "Aumente o risco conforme chegam ao portão.", OverlayType.BINOCULARS, SceneMood.DESERT_DAY),
        BlueprintBeat("00:46–00:56", "Clímax Cômico", BeatType.CLIMAX, 0.98f, "Corrente de bicicleta na mandíbula + cuspe no olho do guarda", "Recompense o espectador com gag física.", OverlayType.XRAY_CUTAWAY, SceneMood.DESERT_DAY),
        BlueprintBeat("00:57–01:02", "Virada: General", BeatType.TWIST, 0.96f, "General acaricia (corações) e leva direto ao combustível", "Transforme a falha quase fatal em vantagem.", OverlayType.HEARTS, SceneMood.DESERT_DAY),
        BlueprintBeat("01:03–01:16", "Ato Noturno", BeatType.ESCALATION, 0.97f, "Noite estrelada + rastro de combustível pela base inteira", "Mude a paleta de cor para renovar atenção.", OverlayType.NONE, SceneMood.NIGHT_STEALTH),
        BlueprintBeat("01:17–01:25", "Explosão & Loop", BeatType.LOOP, 1.0f, "Fósforo → CONGRATULATIONS + confetes → volta ao dia", "Feche retomando o enquadramento do início.", OverlayType.EXPLOSION_CONFETTI, SceneMood.EXPLOSION_CLIMAX)
    )
}
