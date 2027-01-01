package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.data.model.BeatType
import com.example.data.model.CameraMotion
import com.example.data.model.CaptionMode
import com.example.data.model.CaptionStyle
import com.example.data.model.NicheCategory
import com.example.data.model.OverlayType
import com.example.data.model.SceneMood
import com.example.data.model.ShortsProject
import com.example.data.model.ShortsScene
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "GeminiShortsAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiShortsAiRepository(
    context: Context
) : ShortsAiRepository {

    private val appContext = context.applicationContext
    private val showcaseHelper = TemplateShortsAiRepository()

    override val isLiveAiConnected: Boolean = true

    private val scriptSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Título curto e chamativo para YouTube Shorts em português (máx 48 caracteres)"),
                "scenes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "beatType" to Schema.enumeration(
                                values = BeatType.entries.map { it.name },
                                description = "Tipo narrativo da cena na fórmula viral"
                            ),
                            "narration" to Schema.string(
                                description = "Narração falada em português natural, rápida e envolvente (12 a 28 palavras por cena)"
                            ),
                            "visualPrompt" to Schema.string(
                                description = "Descrição visual cinematográfica em estilo 3D mid-poly cômico-tático 9:16 para a cena"
                            ),
                            "mood" to Schema.enumeration(
                                values = SceneMood.entries.map { it.name },
                                description = "Paleta de iluminação e cenário"
                            ),
                            "cameraMotion" to Schema.enumeration(
                                values = CameraMotion.entries.map { it.name },
                                description = "Movimento de câmera dinâmico"
                            ),
                            "overlayType" to Schema.enumeration(
                                values = OverlayType.entries.map { it.name },
                                description = "Overlay gráfico viral para retenção visual"
                            ),
                            "highlightWord" to Schema.string(
                                description = "Uma única palavra-chave em MAIÚSCULAS presente na narração para destacar na legenda"
                            ),
                            "bannerText" to Schema.string(
                                description = "Texto curto opcional no topo apenas se overlayType for EXPLOSION_CONFETTI (ex: CONGRATULATIONS)"
                            )
                        ),
                        optionalProperties = listOf("bannerText")
                    ),
                    description = "Lista sequencial de cenas de alta retenção"
                )
            )
        )
    }

    private val systemPrompt by lazy {
        content {
            text(
                """
                Você é um roteirista especialista em YouTube Shorts virais 9:16 no estilo "How a Camel Infiltrated a Desert Base".
                Regras obrigatórias de retenção:
                1. Comece SEMPRE com beatType=HOOK revelando algo absurdo/secreto no segundo 0 (use overlayType=YELLOW_CIRCLE).
                2. Alterne incessantemente entre PROBLEMA → SOLUÇÃO → MAS → ENTÃO a cada cena (reviravoltas rápidas, humor físico, gambiarras engenhosas misturadas com fatos reais).
                3. Alterne os cenários (mood) ao longo do vídeo: comece claro (DESERT_DAY/WORKSHOP), mude dramaticamente para NIGHT_STEALTH na sabotagem/virada e termine em EXPLOSION_CLIMAX.
                4. Use variedade de overlays: YELLOW_CIRCLE, BINOCULARS, GREEN_CHECK (acerto), RED_X (falha), XRAY_CUTAWAY (explicação por dentro), HEARTS (humor), e termine com EXPLOSION_CONFETTI.
                5. Escreva TODA narração e títulos em português do Brasil natural, direto e magnético, sem emojis e sem markdown.
                6. O último beat deve ser LOOP fechando a piada com conexão visual com o início.
                """.trimIndent()
            )
        }
    }

    private fun buildScriptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scriptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryScriptModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildScriptConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackScriptModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildScriptConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val imageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.PORTRAIT_9x16)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun generateShortProject(
        topic: String,
        niche: NicheCategory,
        targetDurationSec: Int,
        captionStyle: CaptionStyle,
        captionMode: CaptionMode,
        speechRate: Float,
        speechPitch: Float
    ): ShortsProject {
        val cleanTopic = topic.trim().ifBlank { niche.sampleTopic }
        val sceneCount = when {
            targetDurationSec <= 35 -> 6
            targetDurationSec <= 65 -> 8
            else -> 11
        }
        val userPrompt = """
            Crie um roteiro viral de YouTube Short com EXATAMENTE $sceneCount cenas sobre:
            "$cleanTopic"
            Nicho/Estilo: ${niche.label} (${niche.subtitle}).
            Duração alvo: cerca de $targetDurationSec segundos.
            Cada cena precisa ser visualmente distinta, engraçada ou surpreendente e com ritmo rápido para prender atenção até o final.
        """.trimIndent()

        val jsonText = runWithFallback(primaryScriptModel, fallbackScriptModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("A IA retornou uma resposta vazia. Tente novamente.")
        }

        val root = JSONObject(jsonText)
        val title = root.optString("title", cleanTopic.take(42)).trim().ifBlank { cleanTopic.take(42) }
        val scenesJson = root.getJSONArray("scenes")
        val scenes = mutableListOf<ShortsScene>()

        for (i in 0 until scenesJson.length()) {
            val obj = scenesJson.getJSONObject(i)
            val narration = obj.optString("narration").trim()
            if (narration.isBlank()) continue
            val beatType = enumOrDefault(obj.optString("beatType"), if (i == 0) BeatType.HOOK else BeatType.PROBLEM)
            val mood = enumOrDefault(obj.optString("mood"), SceneMood.DESERT_DAY)
            val motion = enumOrDefault(obj.optString("cameraMotion"), CameraMotion.ZOOM_IN)
            val overlay = enumOrDefault(obj.optString("overlayType"), OverlayType.NONE)
            val highlight = obj.optString("highlightWord").trim()
            val banner = obj.optString("bannerText").trim()
            scenes.add(
                ShortsScene(
                    index = scenes.size,
                    beatType = beatType,
                    narration = narration,
                    visualPrompt = obj.optString("visualPrompt").trim(),
                    mood = mood,
                    cameraMotion = motion,
                    overlayType = overlay,
                    highlightWord = highlight,
                    durationSec = ShortsScene.estimateDurationSeconds(narration, speechRate),
                    bannerText = banner
                )
            )
        }

        if (scenes.isEmpty()) {
            throw IllegalStateException("Nenhuma cena válida foi gerada pelo Gemini.")
        }

        return ShortsProject(
            title = title,
            topic = cleanTopic,
            niche = niche,
            captionStyle = captionStyle,
            captionMode = captionMode,
            speechRate = speechRate,
            speechPitch = speechPitch,
            scenes = scenes,
            isTemplateGenerated = false
        )
    }

    override suspend fun generateSceneImage(
        visualPrompt: String,
        narration: String,
        moodName: String
    ): String? {
        val fullPrompt = """
            Stylized 3D mid-poly game-engine vertical 9:16 scene, comic-tactical animation style with crisp lighting,
            vibrant colors, clean open lower third area suitable for bold video captions, NO text, NO letters, NO watermark.
            Mood/Lighting: $moodName.
            Scene visual description: ${visualPrompt.ifBlank { narration }}.
        """.trimIndent()

        val bitmap: Bitmap? = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(fullPrompt)
            response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }

        if (bitmap == null) {
            throw IllegalStateException("O modelo de imagem não retornou arte para esta cena.")
        }

        return withContext(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "scene_images").apply { mkdirs() }
            val outFile = File(dir, "ai_scene_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            }
            bitmap.recycle()
            Uri.fromFile(outFile).toString()
        }
    }

    override fun buildCamelShowcaseProject(): ShortsProject {
        return showcaseHelper.buildCamelShowcaseProject()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }
}
