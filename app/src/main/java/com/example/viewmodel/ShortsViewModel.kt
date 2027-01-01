package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiShortsAiRepository
import com.example.data.ai.ShortsAiRepository
import com.example.data.local.ShortsDatabase
import com.example.data.local.ShortsRepository
import com.example.data.model.BeatType
import com.example.data.model.CameraMotion
import com.example.data.model.CaptionMode
import com.example.data.model.CaptionStyle
import com.example.data.model.NicheCategory
import com.example.data.model.OverlayType
import com.example.data.model.SceneMood
import com.example.data.model.ShortsProject
import com.example.data.model.ShortsScene
import com.example.media.ExportProgress
import com.example.media.ExportResult
import com.example.media.ShortsMp4Exporter
import com.example.media.TtsVoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    CREATE,
    STUDIO,
    BLUEPRINT
}

data class GeneratorFormState(
    val topic: String = "",
    val niche: NicheCategory = NicheCategory.INFILTRATION,
    val targetDurationSec: Int = 85,
    val captionStyle: CaptionStyle = CaptionStyle.CAMEL_WHITE,
    val captionMode: CaptionMode = CaptionMode.ONE_WORD,
    val speechRate: Float = 1.12f,
    val speechPitch: Float = 1.0f,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null
)

data class PlaybackState(
    val isPlaying: Boolean = false,
    val sceneIndex: Int = 0,
    val sceneProgress: Float = 0f,
    val voiceEnabled: Boolean = true
)

data class ExportUiState(
    val showDialog: Boolean = false,
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val stageLabel: String = "",
    val result: ExportResult? = null
)

class ShortsViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ShortsDatabase.getInstance(application)
    private val repository = ShortsRepository(database.shortsDao())
    private val aiRepository: ShortsAiRepository = GeminiShortsAiRepository(application)
    val ttsEngine = TtsVoiceEngine(application)
    private val exporter = ShortsMp4Exporter(application, ttsEngine)

    val isLiveAiConnected: Boolean = aiRepository.isLiveAiConnected

    private val _generatingImageSceneId = MutableStateFlow<String?>(null)
    val generatingImageSceneId: StateFlow<String?> = _generatingImageSceneId.asStateFlow()

    private val _imageGenError = MutableStateFlow<String?>(null)
    val imageGenError: StateFlow<String?> = _imageGenError.asStateFlow()

    val projects: StateFlow<List<ShortsProject>> = repository.projects
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _activeProject = MutableStateFlow<ShortsProject?>(null)
    val activeProject: StateFlow<ShortsProject?> = _activeProject.asStateFlow()

    private val _formState = MutableStateFlow(GeneratorFormState())
    val formState: StateFlow<GeneratorFormState> = _formState.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _exportState = MutableStateFlow(ExportUiState())
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var playbackJob: Job? = null
    private var exportJob: Job? = null

    init {
        viewModelScope.launch {
            if (repository.getProjectCount() == 0) {
                val showcase = aiRepository.buildCamelShowcaseProject()
                repository.saveProject(showcase)
                _activeProject.value = showcase
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        if (screen != AppScreen.STUDIO) {
            pausePlayback()
        }
        _currentScreen.value = screen
    }

    fun openProject(project: ShortsProject, autoPlay: Boolean = false) {
        pausePlayback()
        _activeProject.value = project
        _playbackState.value = PlaybackState(isPlaying = false, sceneIndex = 0, sceneProgress = 0f, voiceEnabled = _playbackState.value.voiceEnabled)
        _currentScreen.value = AppScreen.STUDIO
        if (autoPlay) {
            startPlaybackFrom(0)
        }
    }

    fun cloneCamelBlueprint() {
        viewModelScope.launch {
            val base = aiRepository.buildCamelShowcaseProject().copy(
                id = java.util.UUID.randomUUID().toString(),
                title = "Novo Short (Estrutura Camelo)",
                updatedAt = System.currentTimeMillis()
            )
            repository.saveProject(base)
            openProject(base)
            showToast("Estrutura do Camelo clonada! Edite as cenas ou exporte.")
        }
    }

    fun duplicateProject(project: ShortsProject) {
        viewModelScope.launch {
            val copy = project.copy(
                id = java.util.UUID.randomUUID().toString(),
                title = "${project.title} (Cópia)",
                updatedAt = System.currentTimeMillis()
            )
            repository.saveProject(copy)
            showToast("Projeto duplicado!")
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            if (_activeProject.value?.id == projectId) {
                pausePlayback()
                _activeProject.value = null
            }
            repository.deleteProject(projectId)
            showToast("Projeto excluído.")
        }
    }

    fun updateForm(transform: (GeneratorFormState) -> GeneratorFormState) {
        _formState.update(transform)
    }

    fun generateScriptAndOpenStudio() {
        val form = _formState.value
        if (form.isGenerating) return
        viewModelScope.launch {
            _formState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val created = aiRepository.generateShortProject(
                    topic = form.topic,
                    niche = form.niche,
                    targetDurationSec = form.targetDurationSec,
                    captionStyle = form.captionStyle,
                    captionMode = form.captionMode,
                    speechRate = form.speechRate,
                    speechPitch = form.speechPitch
                )
                repository.saveProject(created)
                _formState.update { it.copy(isGenerating = false, errorMessage = null) }
                openProject(created, autoPlay = false)
            } catch (e: TimeoutCancellationException) {
                Log.e("ShortsViewModel", "Script generation timed out", e)
                _formState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "A geração pelo Gemini expirou. Tente novamente em instantes."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShortsViewModel", "Script generation failed", e)
                _formState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Falha ao gerar roteiro pelo Gemini."
                    )
                }
            }
        }
    }

    fun generateAiImageForScene(sceneId: String) {
        val project = _activeProject.value ?: return
        val scene = project.scenes.firstOrNull { it.id == sceneId } ?: return
        if (_generatingImageSceneId.value != null) return

        viewModelScope.launch {
            _generatingImageSceneId.value = sceneId
            _imageGenError.value = null
            try {
                val uriStr = aiRepository.generateSceneImage(
                    visualPrompt = scene.visualPrompt,
                    narration = scene.narration,
                    moodName = scene.mood.label
                )
                if (uriStr != null) {
                    updateScene(sceneId) { it.copy(customImageUri = uriStr) }
                    showToast("Arte 9:16 gerada pelo Gemini!")
                } else {
                    _imageGenError.value = "Nenhuma imagem retornada pelo modelo."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("ShortsViewModel", "Image generation timed out", e)
                _imageGenError.value = "A geração da arte excedeu 60s. Tente novamente."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShortsViewModel", "AI image generation failed", e)
                _imageGenError.value = e.localizedMessage
                    ?: "Falha ao gerar imagem IA (verifique cota ou plano Blaze)."
            } finally {
                _generatingImageSceneId.value = null
            }
        }
    }

    fun clearImageGenError() {
        _imageGenError.value = null
    }

    fun updateActiveProject(transform: (ShortsProject) -> ShortsProject) {
        val current = _activeProject.value ?: return
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _activeProject.value = updated
        viewModelScope.launch {
            repository.saveProject(updated)
        }
    }

    fun selectScene(index: Int) {
        val proj = _activeProject.value ?: return
        val clamped = index.coerceIn(0, (proj.scenes.size - 1).coerceAtLeast(0))
        val wasPlaying = _playbackState.value.isPlaying
        pausePlayback()
        _playbackState.update { it.copy(sceneIndex = clamped, sceneProgress = 0f) }
        if (wasPlaying) {
            startPlaybackFrom(clamped)
        }
    }

    fun updateScene(sceneId: String, transform: (ShortsScene) -> ShortsScene) {
        val rate = _activeProject.value?.speechRate ?: 1.12f
        updateActiveProject { project ->
            project.copy(
                scenes = project.scenes.map { sc ->
                    if (sc.id == sceneId) {
                        val next = transform(sc)
                        next.copy(durationSec = ShortsScene.estimateDurationSeconds(next.narration, rate))
                    } else {
                        sc
                    }
                }
            )
        }
    }

    fun addNewScene() {
        updateActiveProject { project ->
            val nextIdx = project.scenes.size
            val newScene = ShortsScene(
                index = nextIdx,
                beatType = BeatType.ESCALATION,
                narration = "Mas então surgiu um problema ainda maior e tudo mudou.",
                visualPrompt = "Close dramático com reação rápida e overlay visual.",
                mood = SceneMood.DESERT_DAY,
                cameraMotion = CameraMotion.ZOOM_IN,
                overlayType = OverlayType.YELLOW_CIRCLE,
                highlightWord = "PROBLEMA",
                durationSec = ShortsScene.estimateDurationSeconds("Mas então surgiu um problema ainda maior e tudo mudou.", project.speechRate)
            )
            project.copy(scenes = project.scenes + newScene)
        }
        _activeProject.value?.let { selectScene(it.scenes.lastIndex) }
    }

    fun removeScene(sceneId: String) {
        val current = _activeProject.value ?: return
        if (current.scenes.size <= 1) {
            showToast("O vídeo precisa de pelo menos 1 cena.")
            return
        }
        pausePlayback()
        updateActiveProject { project ->
            val filtered = project.scenes.filterNot { it.id == sceneId }
                .mapIndexed { idx, s -> s.copy(index = idx) }
            project.copy(scenes = filtered)
        }
        val newSize = _activeProject.value?.scenes?.size ?: 1
        _playbackState.update { it.copy(sceneIndex = it.sceneIndex.coerceIn(0, newSize - 1), sceneProgress = 0f) }
    }

    fun moveScene(fromIndex: Int, delta: Int) {
        val current = _activeProject.value ?: return
        val toIndex = fromIndex + delta
        if (toIndex !in current.scenes.indices) return
        val mutable = current.scenes.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        updateActiveProject { proj ->
            proj.copy(scenes = mutable.mapIndexed { idx, s -> s.copy(index = idx) })
        }
        _playbackState.update { it.copy(sceneIndex = toIndex, sceneProgress = 0f) }
    }

    fun toggleVoiceEnabled() {
        val next = !_playbackState.value.voiceEnabled
        _playbackState.update { it.copy(voiceEnabled = next) }
        if (!next) {
            ttsEngine.stop()
        }
    }

    fun togglePlayback() {
        if (_playbackState.value.isPlaying) {
            pausePlayback()
        } else {
            startPlaybackFrom(_playbackState.value.sceneIndex)
        }
    }

    fun restartPlayback() {
        pausePlayback()
        startPlaybackFrom(0)
    }

    fun pausePlayback() {
        playbackJob?.cancel()
        playbackJob = null
        ttsEngine.stop()
        _playbackState.update { it.copy(isPlaying = false) }
    }

    private fun startPlaybackFrom(startIndex: Int) {
        val project = _activeProject.value ?: return
        if (project.scenes.isEmpty()) return

        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            _playbackState.update { it.copy(isPlaying = true, sceneIndex = startIndex, sceneProgress = 0f) }
            val safeStart = startIndex.coerceIn(0, project.scenes.lastIndex)

            for (idx in safeStart until project.scenes.size) {
                if (!isActive) break
                val liveProject = _activeProject.value ?: break
                val scene = liveProject.scenes.getOrNull(idx) ?: break
                val durationMs = (scene.durationSec * 1000L).toLong().coerceAtLeast(1800L)

                var ttsFinished = false
                val useVoice = _playbackState.value.voiceEnabled && ttsEngine.isReady.value
                val startedTts = if (useVoice) {
                    ttsEngine.speak(
                        text = scene.narration,
                        speechRate = liveProject.speechRate,
                        pitch = liveProject.speechPitch,
                        utteranceId = "scene_${idx}_${System.nanoTime()}",
                        onComplete = { ttsFinished = true }
                    )
                } else {
                    false
                }

                val startTime = System.currentTimeMillis()
                while (isActive) {
                    val elapsed = System.currentTimeMillis() - startTime
                    val progress = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = true,
                        sceneIndex = idx,
                        sceneProgress = progress
                    )
                    if (startedTts && ttsFinished && elapsed >= 1200L) {
                        _playbackState.update { it.copy(sceneProgress = 1f) }
                        break
                    }
                    if (!startedTts && elapsed >= durationMs) break
                    if (startedTts && elapsed >= durationMs + 4000L) break
                    delay(40L)
                }
            }
            ttsEngine.stop()
            _playbackState.update { it.copy(isPlaying = false, sceneProgress = 0f, sceneIndex = 0) }
        }
    }

    fun startMp4Export() {
        val project = _activeProject.value ?: return
        if (_exportState.value.isExporting) return
        pausePlayback()

        _exportState.value = ExportUiState(
            showDialog = true,
            isExporting = true,
            progress = 0.02f,
            stageLabel = "Preparando renderizador 720×1280...",
            result = null
        )

        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            try {
                val result = exporter.exportToMp4(project) { p: ExportProgress ->
                    _exportState.update {
                        it.copy(progress = p.progress, stageLabel = p.stageLabel)
                    }
                }
                if (result.success) {
                    updateActiveProject { it.copy(lastExportPath = result.displayPath) }
                }
                _exportState.update {
                    it.copy(isExporting = false, progress = if (result.success) 1f else 0f, result = result)
                }
            } catch (e: CancellationException) {
                _exportState.update { ExportUiState(showDialog = false) }
                throw e
            } catch (e: Exception) {
                _exportState.update {
                    it.copy(
                        isExporting = false,
                        result = ExportResult(false, errorMessage = e.localizedMessage ?: "Erro inesperado na exportação.")
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _exportState.value = ExportUiState(showDialog = false)
    }

    fun dismissExportDialog() {
        if (!_exportState.value.isExporting) {
            _exportState.value = ExportUiState(showDialog = false)
        }
    }

    fun showToast(message: String) {
        _statusMessage.value = message
    }

    fun clearToast() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        pausePlayback()
        exportJob?.cancel()
        ttsEngine.release()
    }
}
