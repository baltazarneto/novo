package com.example.media

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

private const val TAG = "TtsVoiceEngine"

class TtsVoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var pendingDoneCallback: (() -> Unit)? = null
    private var pendingSynthesisContinuations = mutableMapOf<String, (Boolean) -> Unit>()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeLocaleLabel = MutableStateFlow("pt-BR")
    val activeLocaleLabel: StateFlow<String> = _activeLocaleLabel.asStateFlow()

    private val _spokenCharStart = MutableStateFlow(0)
    val spokenCharStart: StateFlow<Int> = _spokenCharStart.asStateFlow()

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        val ptBr = Locale.Builder().setLanguage("pt").setRegion("BR").build()
                        val res = engine.setLanguage(ptBr)
                        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                            val fallback = Locale.getDefault()
                            engine.setLanguage(fallback)
                            _activeLocaleLabel.value = fallback.toLanguageTag()
                        } else {
                            _activeLocaleLabel.value = "pt-BR"
                        }
                        attachListener(engine)
                        _isReady.value = true
                    }
                } else {
                    Log.w(TAG, "TTS init returned status=$status")
                    _isReady.value = false
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed to initialize TextToSpeech", it)
            _isReady.value = false
        }
    }

    private fun attachListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId?.startsWith("synth_") != true) {
                    _isSpeaking.value = true
                    _spokenCharStart.value = 0
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                if (utteranceId?.startsWith("synth_") != true) {
                    _spokenCharStart.value = start.coerceAtLeast(0)
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null && utteranceId.startsWith("synth_")) {
                    pendingSynthesisContinuations.remove(utteranceId)?.invoke(true)
                } else {
                    _isSpeaking.value = false
                    val cb = pendingDoneCallback
                    pendingDoneCallback = null
                    cb?.invoke()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleError(utteranceId)
            }

            private fun handleError(utteranceId: String?) {
                if (utteranceId != null && utteranceId.startsWith("synth_")) {
                    pendingSynthesisContinuations.remove(utteranceId)?.invoke(false)
                } else {
                    _isSpeaking.value = false
                    val cb = pendingDoneCallback
                    pendingDoneCallback = null
                    cb?.invoke()
                }
            }
        })
    }

    fun speak(
        text: String,
        speechRate: Float,
        pitch: Float,
        utteranceId: String = "preview_${System.currentTimeMillis()}",
        onComplete: () -> Unit = {}
    ): Boolean {
        val engine = tts
        if (!_isReady.value || engine == null || text.isBlank()) {
            return false
        }
        return try {
            engine.stop()
            engine.setSpeechRate(speechRate.coerceIn(0.75f, 1.6f))
            engine.setPitch(pitch.coerceIn(0.75f, 1.4f))
            pendingDoneCallback = onComplete
            _spokenCharStart.value = 0
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            if (result == TextToSpeech.SUCCESS) {
                _isSpeaking.value = true
                true
            } else {
                pendingDoneCallback = null
                _isSpeaking.value = false
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
            pendingDoneCallback = null
            _isSpeaking.value = false
            false
        }
    }

    fun stop() {
        pendingDoneCallback = null
        _isSpeaking.value = false
        runCatching { tts?.stop() }
    }

    suspend fun synthesizeToWav(
        text: String,
        speechRate: Float,
        pitch: Float,
        outputFile: File,
        timeoutMs: Long = 12_000L
    ): Boolean {
        val engine = tts ?: return false
        if (!_isReady.value || text.isBlank()) return false

        val utteranceId = "synth_${System.nanoTime()}"
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                pendingSynthesisContinuations[utteranceId] = { success ->
                    if (cont.isActive) {
                        cont.resume(success && outputFile.exists() && outputFile.length() > 44L)
                    }
                }
                cont.invokeOnCancellation {
                    pendingSynthesisContinuations.remove(utteranceId)
                }
                try {
                    engine.setSpeechRate(speechRate.coerceIn(0.75f, 1.6f))
                    engine.setPitch(pitch.coerceIn(0.75f, 1.4f))
                    val params = Bundle()
                    val code = engine.synthesizeToFile(text, params, outputFile, utteranceId)
                    if (code != TextToSpeech.SUCCESS) {
                        pendingSynthesisContinuations.remove(utteranceId)
                        if (cont.isActive) cont.resume(false)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "TTS synthesizeToFile failed", e)
                    pendingSynthesisContinuations.remove(utteranceId)
                    if (cont.isActive) cont.resume(false)
                }
            }
        } ?: false
    }

    fun release() {
        stop()
        pendingSynthesisContinuations.clear()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
