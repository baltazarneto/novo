package com.example.data.ai

import com.example.data.model.BeatType
import com.example.data.model.CameraMotion
import com.example.data.model.CaptionMode
import com.example.data.model.CaptionStyle
import com.example.data.model.NicheCategory
import com.example.data.model.OverlayType
import com.example.data.model.SceneMood
import com.example.data.model.ShortsProject
import com.example.data.model.ShortsScene
import kotlinx.coroutines.delay

/**
 * Contract for script & storyboard generation.
 * Live cloud generation requires Firebase AI Logic (Gemini) to be provisioned.
 */
interface ShortsAiRepository {
    val isLiveAiConnected: Boolean

    suspend fun generateShortProject(
        topic: String,
        niche: NicheCategory,
        targetDurationSec: Int,
        captionStyle: CaptionStyle,
        captionMode: CaptionMode,
        speechRate: Float,
        speechPitch: Float
    ): ShortsProject

    suspend fun generateSceneImage(
        visualPrompt: String,
        narration: String,
        moodName: String
    ): String? = null

    fun buildCamelShowcaseProject(): ShortsProject
}

/**
 * Clearly labeled template-backed generator used when Firebase AI Logic is not yet enabled.
 * Generates high-retention Portuguese scripts following the exact HOOK -> BUT -> THEREFORE -> LOOP formula.
 */
class TemplateShortsAiRepository : ShortsAiRepository {
    override val isLiveAiConnected: Boolean = false

    override suspend fun generateShortProject(
        topic: String,
        niche: NicheCategory,
        targetDurationSec: Int,
        captionStyle: CaptionStyle,
        captionMode: CaptionMode,
        speechRate: Float,
        speechPitch: Float
    ): ShortsProject {
        delay(550L) // Brief studio feedback delay
        val cleanTopic = topic.trim().ifBlank { niche.sampleTopic }
        val lower = cleanTopic.lowercase()

        val rawScenes = when {
            lower.contains("camelo") || (niche == NicheCategory.INFILTRATION && lower.contains("base")) ->
                camelInfiltrationScenes(speechRate)
            niche == NicheCategory.HISTORY -> historyScriptScenes(cleanTopic, speechRate)
            niche == NicheCategory.SCIENCE -> scienceScriptScenes(cleanTopic, speechRate)
            niche == NicheCategory.CURIOSITY -> curiosityScriptScenes(cleanTopic, speechRate)
            else -> tacticalInfiltrationScenes(cleanTopic, speechRate)
        }

        val trimmedScenes = when {
            targetDurationSec <= 35 && rawScenes.size > 6 -> {
                listOf(
                    rawScenes.first(),
                    rawScenes[1],
                    rawScenes[3],
                    rawScenes[rawScenes.size / 2],
                    rawScenes[rawScenes.size - 2],
                    rawScenes.last()
                ).mapIndexed { idx, s -> s.copy(index = idx) }
            }
            targetDurationSec <= 65 && rawScenes.size > 8 -> {
                rawScenes.take(7).plus(rawScenes.last()).mapIndexed { idx, s -> s.copy(index = idx) }
            }
            else -> rawScenes
        }

        return ShortsProject(
            title = buildSmartTitle(cleanTopic),
            topic = cleanTopic,
            niche = niche,
            captionStyle = captionStyle,
            captionMode = captionMode,
            speechRate = speechRate,
            speechPitch = speechPitch,
            scenes = trimmedScenes,
            isTemplateGenerated = true
        )
    }

    override fun buildCamelShowcaseProject(): ShortsProject {
        return ShortsProject(
            id = "preset-camel-infiltration",
            title = "Infiltração do Camelo (Modelo Viral)",
            topic = "Como um soldado se infiltrou em uma base no deserto dentro de um camelo",
            niche = NicheCategory.INFILTRATION,
            captionStyle = CaptionStyle.CAMEL_WHITE,
            captionMode = CaptionMode.ONE_WORD,
            speechRate = 1.15f,
            speechPitch = 1.0f,
            scenes = camelInfiltrationScenes(1.15f),
            isTemplateGenerated = true
        )
    }

    private fun buildSmartTitle(topic: String): String {
        val trimmed = topic.trim()
        return if (trimmed.length <= 42) trimmed.replaceFirstChar { it.uppercase() }
        else trimmed.take(39).trimEnd() + "..."
    }

    private fun scene(
        index: Int,
        beat: BeatType,
        narration: String,
        visualPrompt: String,
        mood: SceneMood,
        camera: CameraMotion,
        overlay: OverlayType,
        highlight: String,
        rate: Float,
        banner: String = ""
    ) = ShortsScene(
        index = index,
        beatType = beat,
        narration = narration,
        visualPrompt = visualPrompt,
        mood = mood,
        cameraMotion = camera,
        overlayType = overlay,
        highlightWord = highlight,
        durationSec = ShortsScene.estimateDurationSeconds(narration, rate),
        bannerText = banner
    )

    private fun camelInfiltrationScenes(rate: Float): List<ShortsScene> = listOf(
        scene(
            0, BeatType.HOOK,
            "Tem um soldado escondido dentro desse camelo. Olha o porquê.",
            "Close frontal no camelo no deserto cortando instantaneamente para visão raio-X com círculo amarelo.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_IN, OverlayType.YELLOW_CIRCLE, "SOLDADO", rate
        ),
        scene(
            1, BeatType.PROBLEM,
            "Se você caminhar até uma base inimiga, os guardas te veem de longe pelos binóculos.",
            "Whip-pan na muralha de pedra e visão POV de binóculo localizando o soldado.",
            SceneMood.DESERT_DAY, CameraMotion.WHIP_PAN, OverlayType.BINOCULARS, "BINÓCULOS", rate
        ),
        scene(
            2, BeatType.RULE,
            "Mas ninguém para um camelo. Camelos carregam suprimentos o dia inteiro.",
            "Camelos de carga com mantas coloridas entrando tranquilos pelo portão principal.",
            SceneMood.DESERT_DAY, CameraMotion.PAN_RIGHT, OverlayType.NONE, "NINGUÉM", rate
        ),
        scene(
            3, BeatType.SOLUTION,
            "Então você constrói um. Costelas de aço, lã de verdade e você nas patas da frente.",
            "Oficina sob rede camuflada com barris vermelhos e check verde validando a carcaça.",
            SceneMood.WORKSHOP, CameraMotion.ZOOM_IN, OverlayType.GREEN_CHECK, "CONSTRÓI", rate
        ),
        scene(
            4, BeatType.PROBLEM,
            "Mas um camelo tem quatro patas. Você coloca rodinhas atrás, só que elas deixam rastro na areia.",
            "Patas traseiras sobre skate deixando trilhos fundos na areia com X vermelho.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_OUT, OverlayType.RED_X, "RASTRO", rate
        ),
        scene(
            5, BeatType.ESCALATION,
            "Então sua namorada entra atrás, nada feliz. Camelos movem as duas patas do mesmo lado juntas. Ela copia cada passo.",
            "Corte lateral sincronizado mostrando os dois andando em perfeita harmonia com check verde.",
            SceneMood.WORKSHOP, CameraMotion.PAN_RIGHT, OverlayType.GREEN_CHECK, "SINCRONIA", rate
        ),
        scene(
            6, BeatType.PROBLEM,
            "Só que o deserto bate cinquenta graus. Então você enche a corcova de água gelada com mangueira pros dois.",
            "Cutaway em raio-X revelando barril azul de água fria e mangueira dupla dentro do camelo.",
            SceneMood.WORKSHOP, CameraMotion.ZOOM_IN, OverlayType.XRAY_CUTAWAY, "50°C", rate
        ),
        scene(
            7, BeatType.CLIMAX,
            "Na inspeção, o guarda encara sua boca. Você puxa a corrente de bicicleta pra mastigar e cospe verde no olho dele!",
            "Close dramático no guarda sendo acertado pelo cuspe pressurizado enquanto os outros riem.",
            SceneMood.DESERT_DAY, CameraMotion.SHAKE, OverlayType.XRAY_CUTAWAY, "COSPE", rate
        ),
        scene(
            8, BeatType.TWIST,
            "O general inimigo se apaixona pelo camelo, monta em você e te leva direto pros tanques de combustível!",
            "General sorrindo com corações flutuantes acima do camelo indo em direção ao depósito.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_IN, OverlayType.HEARTS, "GENERAL", rate
        ),
        scene(
            9, BeatType.ESCALATION,
            "De noite, vocês enchem a corcova com gasolina e saem pingando um rastro inteiro pela base. Os guardas acham que é xixi.",
            "Noite estrelada com lanternas quentes mostrando o rastro escuro contornando os tanques até o portão.",
            SceneMood.NIGHT_STEALTH, CameraMotion.PAN_RIGHT, OverlayType.NONE, "RASTRO", rate
        ),
        scene(
            10, BeatType.LOOP,
            "Você risca um fósforo e bum! Parabéns, você explodiu a base e ainda sequestrou o general que acha que é um camelo real.",
            "Explosão épica atrás da muralha com tijolos voando, confetes e banner CONGRATULATIONS.",
            SceneMood.EXPLOSION_CLIMAX, CameraMotion.SHAKE, OverlayType.EXPLOSION_CONFETTI, "EXPLODIU", rate,
            banner = "CONGRATULATIONS"
        )
    )

    private fun tacticalInfiltrationScenes(topic: String, rate: Float): List<ShortsScene> = listOf(
        scene(
            0, BeatType.HOOK,
            "Ninguém acreditou quando esse plano maluco funcionou: $topic.",
            "Reveal dramático com círculo amarelo destacando o disfarce absurdo logo no primeiro segundo.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_IN, OverlayType.YELLOW_CIRCLE, "MALUCO", rate
        ),
        scene(
            1, BeatType.PROBLEM,
            "Se você entrar pela porta da frente, a segurança trava tudo em menos de três segundos.",
            "Visão POV de binóculo rastreando o perímetro fortemente vigiado.",
            SceneMood.DESERT_DAY, CameraMotion.WHIP_PAN, OverlayType.BINOCULARS, "SEGURANÇA", rate
        ),
        scene(
            2, BeatType.SOLUTION,
            "Então a gambiarra começa na oficina. Estrutura leve, camuflagem real e um truque invisível.",
            "Oficina tática improvisada com ferramentas, caixas de suprimento e check verde.",
            SceneMood.WORKSHOP, CameraMotion.ZOOM_IN, OverlayType.GREEN_CHECK, "GAMBIARRA", rate
        ),
        scene(
            3, BeatType.PROBLEM,
            "Mas na hora do teste, tudo sai do controle e o barulho quase entrega o plano inteiro.",
            "Corte rápido da falha mecânica com X vermelho enorme na tela.",
            SceneMood.DESERT_DAY, CameraMotion.SHAKE, OverlayType.RED_X, "ENTREGA", rate
        ),
        scene(
            4, BeatType.ESCALATION,
            "Então você dobra a aposta usando um detalhe simples que os guardas ignoram todo dia.",
            "Cutaway em raio-X revelando a engenharia engenhosa escondida por dentro.",
            SceneMood.WORKSHOP, CameraMotion.PAN_RIGHT, OverlayType.XRAY_CUTAWAY, "DETALHE", rate
        ),
        scene(
            5, BeatType.TWIST,
            "Quando o chefe aparece pra conferir, o plano vira sorte pura: ele aprova tudo e abre o portão principal!",
            "Chefe encantado com corações flutuantes liberando acesso direto ao alvo.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_IN, OverlayType.HEARTS, "APROVA", rate
        ),
        scene(
            6, BeatType.ESCALATION,
            "Quando cai a noite, cada peça se encaixa no silêncio absoluto atrás dos muros.",
            "Cenário noturno estrelado iluminado apenas por lanternas âmbar nos corredores.",
            SceneMood.NIGHT_STEALTH, CameraMotion.PAN_RIGHT, OverlayType.NONE, "NOITE", rate
        ),
        scene(
            7, BeatType.LOOP,
            "No segundo final, a missão explode em sucesso total e ninguém nunca descobriu o disfarce!",
            "Explosão cinematográfica ao fundo com chuva de confetes coloridos e banner de vitória.",
            SceneMood.EXPLOSION_CLIMAX, CameraMotion.SHAKE, OverlayType.EXPLOSION_CONFETTI, "SUCESSO", rate,
            banner = "CONGRATULATIONS"
        )
    )

    private fun historyScriptScenes(topic: String, rate: Float): List<ShortsScene> = listOf(
        scene(
            0, BeatType.HOOK,
            "Esse é o truque mais genial e absurdo da história: $topic.",
            "Círculo amarelo revelando o detalhe escondido dentro da construção histórica.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_IN, OverlayType.YELLOW_CIRCLE, "ABSURDO", rate
        ),
        scene(
            1, BeatType.PROBLEM,
            "Durante anos, nenhum exército conseguiu atravessar aquelas muralhas gigantes.",
            "Visão de binóculo examinando as defesas impenetráveis sob sol forte.",
            SceneMood.DESERT_DAY, CameraMotion.WHIP_PAN, OverlayType.BINOCULARS, "MURALHAS", rate
        ),
        scene(
            2, BeatType.RULE,
            "Mas todo mundo tinha um ponto fraco: o orgulho de aceitar um presente misterioso.",
            "Multidão abrindo o portão curioso sem checar o que havia dentro.",
            SceneMood.DESERT_DAY, CameraMotion.PAN_RIGHT, OverlayType.NONE, "PRESENTE", rate
        ),
        scene(
            3, BeatType.SOLUTION,
            "Então os engenheiros montaram uma estrutura oca em segredo com madeira e metal.",
            "Oficina cheia de peças e ferramentas validando o projeto com check verde.",
            SceneMood.WORKSHOP, CameraMotion.ZOOM_IN, OverlayType.GREEN_CHECK, "SEGREDO", rate
        ),
        scene(
            4, BeatType.PROBLEM,
            "O problema? Dentro fazia um calor insuportável e qualquer tosse arruinava tudo.",
            "Cutaway em raio-X mostrando os soldados apertados tentando não fazer barulho.",
            SceneMood.WORKSHOP, CameraMotion.SHAKE, OverlayType.XRAY_CUTAWAY, "SILÊNCIO", rate
        ),
        scene(
            5, BeatType.TWIST,
            "Quando o rei finalmente puxou o presente pra dentro, ele mesmo entregou a vitória.",
            "Rei comemorando com corações flutuantes sem imaginar a armadilha.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_IN, OverlayType.HEARTS, "VITÓRIA", rate
        ),
        scene(
            6, BeatType.ESCALATION,
            "A noite caiu, as lanternas apagaram e a comporta secreta se abriu devagar.",
            "Fortaleza sob céu estrelado com sombras se movendo em silêncio.",
            SceneMood.NIGHT_STEALTH, CameraMotion.PAN_RIGHT, OverlayType.NONE, "SECRETA", rate
        ),
        scene(
            7, BeatType.LOOP,
            "Antes do amanhecer, tudo já tinha acabado. Até hoje ninguém esquece essa emboscada!",
            "Grande clímax iluminado com confetes e banner épico de conclusão.",
            SceneMood.EXPLOSION_CLIMAX, CameraMotion.SHAKE, OverlayType.EXPLOSION_CONFETTI, "EMBOSCADA", rate,
            banner = "CONGRATULATIONS"
        )
    )

    private fun scienceScriptScenes(topic: String, rate: Float): List<ShortsScene> = listOf(
        scene(
            0, BeatType.HOOK,
            "Você nunca imaginou que a física deixaria isso acontecer: $topic.",
            "Círculo amarelo apontando o segredo de engenharia em close dramático.",
            SceneMood.WORKSHOP, CameraMotion.ZOOM_IN, OverlayType.YELLOW_CIRCLE, "FÍSICA", rate
        ),
        scene(
            1, BeatType.PROBLEM,
            "A maioria tenta do jeito óbvio, e a pressão destrói tudo em segundos.",
            "Teste inicial falhando com X vermelho grande e alerta visual.",
            SceneMood.DESERT_DAY, CameraMotion.SHAKE, OverlayType.RED_X, "DESTRÓI", rate
        ),
        scene(
            2, BeatType.SOLUTION,
            "Mas se você redistribuir a força usando um desenho em arco, o limite triplica.",
            "Esquema de oficina com costelas metálicas e check verde de aprovação.",
            SceneMood.WORKSHOP, CameraMotion.ZOOM_IN, OverlayType.GREEN_CHECK, "TRIPLICA", rate
        ),
        scene(
            3, BeatType.ESCALATION,
            "Agora olha por dentro: cada válvula controla o fluxo sem precisar de bateria.",
            "Cutaway em raio-X destacando o circuito mecânico interno.",
            SceneMood.WORKSHOP, CameraMotion.PAN_RIGHT, OverlayType.XRAY_CUTAWAY, "VÁLVULA", rate
        ),
        scene(
            4, BeatType.PROBLEM,
            "Só que tem um risco: se a temperatura subir demais, o sistema entra em colapso.",
            "Ambiente noturno de tensão com luzes âmbar iluminando os tanques.",
            SceneMood.NIGHT_STEALTH, CameraMotion.WHIP_PAN, OverlayType.BINOCULARS, "COLAPSO", rate
        ),
        scene(
            5, BeatType.LOOP,
            "No teste final, a pressão bateu o recorde e virou uma explosão científica memorável!",
            "Explosão controlada brilhante com confetes e banner de conquista.",
            SceneMood.EXPLOSION_CLIMAX, CameraMotion.SHAKE, OverlayType.EXPLOSION_CONFETTI, "RECORDE", rate,
            banner = "CONGRATULATIONS"
        )
    )

    private fun curiosityScriptScenes(topic: String, rate: Float): List<ShortsScene> = listOf(
        scene(
            0, BeatType.HOOK,
            "Tem um detalhe escondido aqui que quase ninguém percebe: $topic.",
            "Zoom frontal rápido destacando o mistério com círculo amarelo.",
            SceneMood.DESERT_DAY, CameraMotion.ZOOM_IN, OverlayType.YELLOW_CIRCLE, "MISTÉRIO", rate
        ),
        scene(
            1, BeatType.PROBLEM,
            "O primeiro instinto é achar que tudo funciona normalmente, mas isso é um erro.",
            "Alerta com X vermelho explicando o mito mais comum.",
            SceneMood.DESERT_DAY, CameraMotion.WHIP_PAN, OverlayType.RED_X, "ERRO", rate
        ),
        scene(
            2, BeatType.SOLUTION,
            "Quando você abre o sistema por dentro, a lógica real fica óbvia em dois segundos.",
            "Cutaway em raio-X revelando a mecânica por trás da curiosidade.",
            SceneMood.WORKSHOP, CameraMotion.ZOOM_IN, OverlayType.XRAY_CUTAWAY, "LÓGICA", rate
        ),
        scene(
            3, BeatType.TWIST,
            "E o mais bizarro é que a natureza já fazia isso milhões de anos antes de nós.",
            "Sinal verde validando o fato real com contraste visual.",
            SceneMood.WORKSHOP, CameraMotion.PAN_RIGHT, OverlayType.GREEN_CHECK, "NATUREZA", rate
        ),
        scene(
            4, BeatType.ESCALATION,
            "Em condições extremas à noite, o efeito fica dez vezes mais intenso.",
            "Transição dramática para noite estrelada com iluminação de destaque.",
            SceneMood.NIGHT_STEALTH, CameraMotion.ZOOM_IN, OverlayType.NONE, "INTENSO", rate
        ),
        scene(
            5, BeatType.LOOP,
            "Agora você nunca mais vai olhar pra isso do mesmo jeito. Compartilha com quem ia cair nessa!",
            "Fechamento enérgico com explosão visual, confetes e volta ao início.",
            SceneMood.EXPLOSION_CLIMAX, CameraMotion.SHAKE, OverlayType.EXPLOSION_CONFETTI, "NUNCA", rate,
            banner = "CONGRATULATIONS"
        )
    )
}
