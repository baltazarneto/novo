package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CameraMotion
import com.example.data.model.OverlayType
import com.example.data.model.ShortsProject
import com.example.data.model.ShortsScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val TAG = "ShortsMp4Exporter"
private const val VIDEO_WIDTH = 720
private const val VIDEO_HEIGHT = 1280
private const val VIDEO_FPS = 24
private const val VIDEO_BITRATE = 4_500_000
private const val AUDIO_BITRATE = 96_000
private const val DEFAULT_AUDIO_SAMPLE_RATE = 22050

data class ExportProgress(
    val progress: Float,
    val stageLabel: String
)

data class ExportResult(
    val success: Boolean,
    val displayPath: String = "",
    val shareUriString: String = "",
    val audioEmbedded: Boolean = false,
    val errorMessage: String? = null
)

class ShortsMp4Exporter(
    private val context: Context,
    private val ttsEngine: TtsVoiceEngine
) {

    private val antonTypeface: Typeface by lazy {
        ResourcesCompat.getFont(context, R.font.anton) ?: Typeface.DEFAULT_BOLD
    }

    suspend fun exportToMp4(
        project: ShortsProject,
        onProgress: (ExportProgress) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        if (project.scenes.isEmpty()) {
            return@withContext ExportResult(false, errorMessage = "O projeto não possui cenas para exportar.")
        }

        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = project.title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "short" }
        val outFile = File(exportDir, "shortsforge_${safeName}_${System.currentTimeMillis()}.mp4")
        val tempWavDir = File(context.cacheDir, "tts_wav_${System.nanoTime()}").apply { mkdirs() }

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            // 1. Optional TTS WAV synthesis per scene so exported MP4 carries real narration
            onProgress(ExportProgress(0.05f, "Sintetizando narração por voz..."))
            val sceneAudioData = mutableListOf<WavPcm?>()
            var detectedSampleRate = DEFAULT_AUDIO_SAMPLE_RATE
            var anyAudio = false

            if (ttsEngine.isReady.value) {
                project.scenes.forEachIndexed { idx, scene ->
                    coroutineContext.ensureActive()
                    val wavFile = File(tempWavDir, "scene_$idx.wav")
                    val ok = ttsEngine.synthesizeToWav(
                        text = scene.narration,
                        speechRate = project.speechRate,
                        pitch = project.speechPitch,
                        outputFile = wavFile
                    )
                    val parsed = if (ok) readWavPcm(wavFile) else null
                    if (parsed != null && parsed.pcm16.isNotEmpty()) {
                        detectedSampleRate = parsed.sampleRate
                        anyAudio = true
                    }
                    sceneAudioData.add(parsed)
                    val audioPct = 0.05f + 0.17f * ((idx + 1).toFloat() / project.scenes.size)
                    onProgress(ExportProgress(audioPct, "Gerando voz da cena ${idx + 1}/${project.scenes.size}..."))
                }
            } else {
                repeat(project.scenes.size) { sceneAudioData.add(null) }
            }

            // Compute exact scene durations (matching audio when longer)
            val sceneDurationsSec = project.scenes.mapIndexed { idx, scene ->
                val audioSec = sceneAudioData[idx]?.durationSec ?: 0f
                max(scene.durationSec, if (audioSec > 0.3f) audioSec + 0.35f else 0f).coerceIn(2.0f, 18.0f)
            }

            // 2. Decode and preload scene bitmaps
            onProgress(ExportProgress(0.24f, "Carregando artes 9:16 das cenas..."))
            val sceneBitmaps = project.scenes.map { scene ->
                loadSceneBitmap(scene)
            }

            // 3. Configure video encoder (H.264 AVC with Surface input)
            val videoFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC, VIDEO_WIDTH, VIDEO_HEIGHT
            ).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            // 4. Configure AAC audio encoder if TTS audio was produced
            val fullPcm = if (anyAudio) {
                buildCombinedPcm(sceneAudioData, sceneDurationsSec, detectedSampleRate)
            } else {
                ShortArray(0)
            }

            if (anyAudio && fullPcm.isNotEmpty()) {
                val audioFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC, detectedSampleRate, 1
                ).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                }
                audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                audioEncoder.start()
            }

            val activeMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            val expectedTracks = if (audioEncoder != null) 2 else 1

            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()
            val pendingAudioSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
            val pendingVideoSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

            fun tryStartMuxer() {
                if (muxerStarted) return
                val ready = if (expectedTracks == 2) {
                    videoTrackIndex >= 0 && audioTrackIndex >= 0
                } else {
                    videoTrackIndex >= 0
                }
                if (ready) {
                    activeMuxer.start()
                    muxerStarted = true
                    pendingVideoSamples.forEach { (bytes, info) ->
                        activeMuxer.writeSampleData(videoTrackIndex, ByteBuffer.wrap(bytes), info)
                    }
                    pendingVideoSamples.clear()
                    pendingAudioSamples.forEach { (bytes, info) ->
                        activeMuxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(bytes), info)
                    }
                    pendingAudioSamples.clear()
                }
            }

            fun drainVideo(endOfStream: Boolean) {
                if (endOfStream) {
                    videoEncoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIndex = videoEncoder.dequeueOutputBuffer(videoBufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (videoTrackIndex < 0) {
                                videoTrackIndex = activeMuxer.addTrack(videoEncoder.outputFormat)
                                tryStartMuxer()
                            }
                        }
                        outIndex >= 0 -> {
                            val encoded = videoEncoder.getOutputBuffer(outIndex)
                            if (encoded != null && videoBufferInfo.size > 0 &&
                                (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                encoded.position(videoBufferInfo.offset)
                                encoded.limit(videoBufferInfo.offset + videoBufferInfo.size)
                                if (muxerStarted && videoTrackIndex >= 0) {
                                    activeMuxer.writeSampleData(videoTrackIndex, encoded, videoBufferInfo)
                                } else {
                                    val copy = ByteArray(videoBufferInfo.size)
                                    encoded.get(copy)
                                    val infoCopy = MediaCodec.BufferInfo().apply {
                                        set(0, copy.size, videoBufferInfo.presentationTimeUs, videoBufferInfo.flags)
                                    }
                                    pendingVideoSamples.add(copy to infoCopy)
                                }
                            }
                            videoEncoder.releaseOutputBuffer(outIndex, false)
                            if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            // 5. Render video frames via Surface Canvas
            val totalFrames = sceneDurationsSec.sumOf { (it * VIDEO_FPS).toInt().coerceAtLeast(1) }
            var globalFrame = 0
            val confettiParticles = createConfettiSeed(48)

            project.scenes.forEachIndexed { sceneIdx, scene ->
                val durSec = sceneDurationsSec[sceneIdx]
                val sceneFrames = (durSec * VIDEO_FPS).toInt().coerceAtLeast(1)
                val bitmap = sceneBitmaps[sceneIdx]
                val chunks = splitCaptionChunks(scene.narration, project.captionMode.wordsPerChunk)

                for (frameIdx in 0 until sceneFrames) {
                    coroutineContext.ensureActive()
                    val t = frameIdx.toFloat() / max(1, sceneFrames - 1)
                    val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        inputSurface.lockHardwareCanvas()
                    } else {
                        inputSurface.lockCanvas(null)
                    }
                    try {
                        drawShortFrame(
                            canvas = canvas,
                            scene = scene,
                            bitmap = bitmap,
                            progress = t,
                            globalFrame = globalFrame,
                            captionChunks = chunks,
                            project = project,
                            confettiParticles = confettiParticles
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainVideo(false)
                    globalFrame++
                    if (globalFrame % 6 == 0 || globalFrame == totalFrames) {
                        val renderPct = 0.25f + 0.58f * (globalFrame.toFloat() / totalFrames.coerceAtLeast(1))
                        onProgress(ExportProgress(renderPct, "Renderizando frame $globalFrame/$totalFrames (720×1280)..."))
                    }
                }
            }

            drainVideo(true)

            // 6. Encode & drain AAC audio track if present
            if (audioEncoder != null && fullPcm.isNotEmpty()) {
                onProgress(ExportProgress(0.87f, "Mixando áudio narrado AAC..."))
                var sampleOffset = 0
                var inputDone = false
                var outputDone = false
                val totalSamples = fullPcm.size

                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = audioEncoder.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = audioEncoder.getInputBuffer(inIdx)
                            inBuf?.clear()
                            val remaining = totalSamples - sampleOffset
                            if (remaining <= 0) {
                                val ptsUs = (sampleOffset.toLong() * 1_000_000L) / detectedSampleRate
                                audioEncoder.queueInputBuffer(
                                    inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val maxSamples = (inBuf?.capacity() ?: 4096) / 2
                                val toWrite = min(remaining, maxSamples)
                                inBuf?.order(ByteOrder.LITTLE_ENDIAN)
                                for (i in 0 until toWrite) {
                                    inBuf?.putShort(fullPcm[sampleOffset + i])
                                }
                                val ptsUs = (sampleOffset.toLong() * 1_000_000L) / detectedSampleRate
                                audioEncoder.queueInputBuffer(inIdx, 0, toWrite * 2, ptsUs, 0)
                                sampleOffset += toWrite
                            }
                        }
                    }
                    val outIdx = audioEncoder.dequeueOutputBuffer(audioBufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (audioTrackIndex < 0) {
                                audioTrackIndex = muxer.addTrack(audioEncoder.outputFormat)
                                tryStartMuxer()
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = audioEncoder.getOutputBuffer(outIdx)
                            if (outBuf != null && audioBufferInfo.size > 0 &&
                                (audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                outBuf.position(audioBufferInfo.offset)
                                outBuf.limit(audioBufferInfo.offset + audioBufferInfo.size)
                                if (muxerStarted && audioTrackIndex >= 0) {
                                    muxer.writeSampleData(audioTrackIndex, outBuf, audioBufferInfo)
                                } else {
                                    val copy = ByteArray(audioBufferInfo.size)
                                    outBuf.get(copy)
                                    val infoCopy = MediaCodec.BufferInfo().apply {
                                        set(0, copy.size, audioBufferInfo.presentationTimeUs, audioBufferInfo.flags)
                                    }
                                    pendingAudioSamples.add(copy to infoCopy)
                                }
                            }
                            audioEncoder.releaseOutputBuffer(outIdx, false)
                            if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }

            onProgress(ExportProgress(0.95f, "Salvando MP4 na galeria..."))
            if (muxerStarted) {
                muxer.stop()
            }
            muxer.release()
            muxer = null

            // Recycle bitmaps
            sceneBitmaps.forEach { it?.recycle() }

            val galleryUri = saveToGalleryMediaStore(outFile)
            val shareUri = VideoShareHelper.getShareUri(context, outFile)

            onProgress(ExportProgress(1.0f, "Concluído!"))
            ExportResult(
                success = true,
                displayPath = if (galleryUri != null) "Movies/ShortsForge/${outFile.name}" else outFile.absolutePath,
                shareUriString = (galleryUri ?: shareUri).toString(),
                audioEmbedded = anyAudio && fullPcm.isNotEmpty()
            )
        } catch (e: Exception) {
            Log.e(TAG, "MP4 export failed", e)
            ExportResult(
                success = false,
                errorMessage = e.localizedMessage ?: "Falha ao renderizar o vídeo MP4."
            )
        } finally {
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { tempWavDir.deleteRecursively() }
        }
    }

    private fun saveToGalleryMediaStore(file: File): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ShortsForge")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }.onFailure {
            Log.w(TAG, "MediaStore save skipped", it)
        }.getOrNull()
    }

    private fun loadSceneBitmap(scene: ShortsScene): Bitmap? {
        if (!scene.customImageUri.isNullOrBlank()) {
            runCatching {
                val uri = Uri.parse(scene.customImageUri)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    return BitmapFactory.decodeStream(stream)
                }
            }
        }
        return runCatching {
            BitmapFactory.decodeResource(context.resources, scene.mood.defaultDrawableRes)
        }.getOrNull()
    }

    private data class ConfettiPiece(
        val xNorm: Float,
        val startOffset: Float,
        val speed: Float,
        val width: Float,
        val height: Float,
        val color: Int
    )

    private fun createConfettiSeed(count: Int): List<ConfettiPiece> {
        val colors = intArrayOf(
            Color.rgb(255, 183, 3),
            Color.rgb(0, 212, 170),
            Color.rgb(255, 77, 90),
            Color.rgb(56, 189, 248),
            Color.rgb(255, 255, 255),
            Color.rgb(168, 85, 247)
        )
        return (0 until count).map { i ->
            val seed = (i * 2654435761L) and 0xFFFFFFL
            ConfettiPiece(
                xNorm = ((seed % 1000) / 1000f),
                startOffset = ((i * 37) % 100) / 100f,
                speed = 0.65f + ((i * 19) % 55) / 100f,
                width = 10f + (i % 4) * 3f,
                height = 18f + (i % 3) * 5f,
                color = colors[i % colors.size]
            )
        }
    }

    private fun drawShortFrame(
        canvas: Canvas,
        scene: ShortsScene,
        bitmap: Bitmap?,
        progress: Float,
        globalFrame: Int,
        captionChunks: List<String>,
        project: ShortsProject,
        confettiParticles: List<ConfettiPiece>
    ) {
        val w = VIDEO_WIDTH.toFloat()
        val h = VIDEO_HEIGHT.toFloat()

        // Background gradient base
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                scene.mood.startColorHex.toInt(),
                scene.mood.endColorHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Camera motion transforms
        var scale = 1.04f
        var dx = 0f
        var dy = 0f
        when (scene.cameraMotion) {
            CameraMotion.ZOOM_IN -> scale = 1.02f + 0.14f * progress
            CameraMotion.ZOOM_OUT -> scale = 1.18f - 0.14f * progress
            CameraMotion.PAN_RIGHT -> {
                scale = 1.15f
                dx = (-0.06f + 0.12f * progress) * w
            }
            CameraMotion.WHIP_PAN -> {
                scale = 1.2f
                val whip = if (progress < 0.25f) (1f - progress / 0.25f) else 0f
                dx = whip * w * 0.28f
            }
            CameraMotion.SHAKE -> {
                scale = 1.12f + 0.04f * sin(progress * PI).toFloat()
                dx = sin(globalFrame * 1.9f) * 14f * (1f - progress * 0.4f)
                dy = cos(globalFrame * 2.3f) * 11f * (1f - progress * 0.4f)
            }
            CameraMotion.STATIC -> scale = 1.03f
        }

        if (bitmap != null) {
            canvas.save()
            canvas.translate(w / 2f + dx, h / 2f + dy)
            canvas.scale(scale, scale)
            val bmpRatio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
            val viewRatio = w / h
            val dstW: Float
            val dstH: Float
            if (bmpRatio > viewRatio) {
                dstH = h
                dstW = h * bmpRatio
            } else {
                dstW = w
                dstH = w / bmpRatio
            }
            val dst = RectF(-dstW / 2f, -dstH / 2f, dstW / 2f, dstH / 2f)
            canvas.drawBitmap(bitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        // Subtle readability gradient behind lower-third captions
        val scrimPaint = Paint().apply {
            shader = LinearGradient(
                0f, h * 0.56f, 0f, h,
                Color.TRANSPARENT, Color.argb(145, 0, 0, 0),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, h * 0.56f, w, h, scrimPaint)

        // Overlay elements echoing the viral camel video
        drawOverlay(canvas, w, h, scene, progress, confettiParticles)

        // Word-by-word bold Shorts caption with thick black stroke
        if (captionChunks.isNotEmpty()) {
            val chunkIdx = (progress * captionChunks.size).toInt().coerceIn(0, captionChunks.lastIndex)
            val activeText = captionChunks[chunkIdx]
            val localPos = (progress * captionChunks.size) - chunkIdx
            val popScale = if (localPos < 0.16f) 0.86f + (localPos / 0.16f) * 0.2f else 1.0f

            val isHighlight = scene.highlightWord.isNotBlank() &&
                activeText.contains(scene.highlightWord, ignoreCase = true)
            val fillColor = if (isHighlight) {
                project.captionStyle.accentColorHex.toInt()
            } else {
                project.captionStyle.textColorHex.toInt()
            }

            val captionY = h * project.captionYFraction.coerceIn(0.45f, 0.86f)
            canvas.save()
            canvas.translate(w / 2f, captionY)
            canvas.scale(popScale, popScale)

            val textSize = when (project.captionMode.wordsPerChunk) {
                1 -> 92f
                2 -> 72f
                else -> 58f
            }
            val displayStr = activeText.uppercase()

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = antonTypeface
                this.textSize = textSize
                textAlign = Paint.Align.CENTER
                style = Paint.Style.STROKE
                strokeWidth = 14f
                strokeJoin = Paint.Join.ROUND
                color = Color.BLACK
                setShadowLayer(12f, 0f, 6f, Color.argb(190, 0, 0, 0))
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = antonTypeface
                this.textSize = textSize
                textAlign = Paint.Align.CENTER
                style = Paint.Style.FILL
                color = fillColor
            }
            canvas.drawText(displayStr, 0f, 0f, strokePaint)
            canvas.drawText(displayStr, 0f, 0f, fillPaint)
            canvas.restore()
        }
    }

    private fun drawOverlay(
        canvas: Canvas,
        w: Float,
        h: Float,
        scene: ShortsScene,
        progress: Float,
        confettiParticles: List<ConfettiPiece>
    ) {
        val bounce = if (progress < 0.2f) {
            val u = progress / 0.2f
            0.3f + 0.82f * u
        } else {
            1.0f + 0.04f * sin(progress * 10f).toFloat()
        }

        when (scene.overlayType) {
            OverlayType.YELLOW_CIRCLE -> {
                val radius = 150f + 16f * sin(progress * 12f).toFloat()
                val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 22f
                    color = Color.argb(150, 0, 0, 0)
                }
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 12f
                    color = Color.rgb(255, 200, 12)
                }
                canvas.drawCircle(w * 0.5f, h * 0.43f, radius, halo)
                canvas.drawCircle(w * 0.5f, h * 0.43f, radius, ring)
            }
            OverlayType.GREEN_CHECK -> {
                drawBadgeCircle(canvas, w * 0.5f, h * 0.20f, 64f * bounce, Color.rgb(0, 208, 126)) { p, r ->
                    val path = Path().apply {
                        moveTo(-r * 0.42f, r * 0.02f)
                        lineTo(-r * 0.12f, r * 0.34f)
                        lineTo(r * 0.44f, -r * 0.30f)
                    }
                    canvas.drawPath(path, p)
                }
            }
            OverlayType.RED_X -> {
                drawBadgeCircle(canvas, w * 0.5f, h * 0.20f, 64f * bounce, Color.rgb(240, 46, 62)) { p, r ->
                    canvas.drawLine(-r * 0.35f, -r * 0.35f, r * 0.35f, r * 0.35f, p)
                    canvas.drawLine(r * 0.35f, -r * 0.35f, -r * 0.35f, r * 0.35f, p)
                }
            }
            OverlayType.BINOCULARS -> {
                val layer = canvas.saveLayer(0f, 0f, w, h, null)
                canvas.drawColor(Color.argb(235, 0, 0, 0))
                val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                }
                canvas.drawCircle(w * 0.32f, h * 0.46f, w * 0.30f, clearPaint)
                canvas.drawCircle(w * 0.68f, h * 0.46f, w * 0.30f, clearPaint)
                canvas.restoreToCount(layer)
            }
            OverlayType.XRAY_CUTAWAY -> {
                val tint = Paint().apply { color = Color.argb(45, 56, 189, 248) }
                canvas.drawRect(0f, 0f, w, h, tint)
                val grid = Paint().apply {
                    color = Color.argb(55, 56, 189, 248)
                    strokeWidth = 2f
                }
                for (y in 0..h.toInt() step 64) {
                    canvas.drawLine(0f, y.toFloat(), w, y.toFloat(), grid)
                }
                val scanY = h * progress
                val beam = Paint().apply {
                    color = Color.argb(190, 56, 232, 255)
                    strokeWidth = 6f
                }
                canvas.drawLine(0f, scanY, w, scanY, beam)
            }
            OverlayType.HEARTS -> {
                val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(255, 70, 95)
                    style = Paint.Style.FILL
                }
                for (i in 0..4) {
                    val hx = w * (0.24f + i * 0.13f) + sin((progress * 6f + i).toDouble()).toFloat() * 14f
                    val hy = h * (0.45f - progress * 0.25f - (i % 2) * 0.06f)
                    val s = 26f + (i % 3) * 6f
                    val p = Path().apply {
                        moveTo(hx, hy + s * 0.5f)
                        cubicTo(hx - s, hy, hx - s * 0.9f, hy - s * 0.8f, hx, hy - s * 0.2f)
                        cubicTo(hx + s * 0.9f, hy - s * 0.8f, hx + s, hy, hx, hy + s * 0.5f)
                    }
                    canvas.drawPath(p, heartPaint)
                }
            }
            OverlayType.EXPLOSION_CONFETTI -> {
                val confettiPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                confettiParticles.forEach { piece ->
                    confettiPaint.color = piece.color
                    val py = ((piece.startOffset + progress * piece.speed * 1.4f) % 1.15f) * h - 40f
                    val px = piece.xNorm * w + sin((progress * 8f + piece.startOffset * 10f).toDouble()).toFloat() * 20f
                    canvas.drawRect(px, py, px + piece.width, py + piece.height, confettiPaint)
                }
                val banner = scene.bannerText.ifBlank { "CONGRATULATIONS" }.uppercase()
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = antonTypeface
                    textSize = 68f
                    textAlign = Paint.Align.CENTER
                    style = Paint.Style.STROKE
                    strokeWidth = 14f
                    strokeJoin = Paint.Join.ROUND
                    color = Color.BLACK
                }
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = antonTypeface
                    textSize = 68f
                    textAlign = Paint.Align.CENTER
                    color = Color.rgb(255, 214, 41)
                }
                canvas.drawText(banner, w / 2f, h * 0.17f, stroke)
                canvas.drawText(banner, w / 2f, h * 0.17f, fill)
            }
            OverlayType.NONE -> Unit
        }
    }

    private fun drawBadgeCircle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        bgColor: Int,
        drawSymbol: (Paint, Float) -> Unit
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
            setShadowLayer(16f, 0f, 8f, Color.argb(130, 0, 0, 0))
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        val symPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 14f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawCircle(0f, 0f, radius, circlePaint)
        canvas.drawCircle(0f, 0f, radius, borderPaint)
        drawSymbol(symPaint, radius)
        canvas.restore()
    }

    private fun splitCaptionChunks(text: String, chunkSize: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return words.chunked(chunkSize.coerceIn(1, 4)).map { it.joinToString(" ") }
    }

    private data class WavPcm(
        val sampleRate: Int,
        val pcm16: ShortArray
    ) {
        val durationSec: Float
            get() = if (sampleRate > 0) pcm16.size.toFloat() / sampleRate else 0f
    }

    private fun readWavPcm(file: File): WavPcm? {
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size <= 44) return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val sampleRate = bb.getInt(24).coerceIn(8000, 48000)
            val channels = bb.getShort(22).toInt().coerceAtLeast(1)
            val bitsPerSample = bb.getShort(34).toInt()
            if (bitsPerSample != 16) return null

            // Locate "data" chunk
            var pos = 12
            var dataStart = 44
            var dataLen = bytes.size - 44
            while (pos + 8 < bytes.size) {
                val id = String(bytes, pos, 4, Charsets.US_ASCII)
                val size = bb.getInt(pos + 4)
                if (id == "data" && size > 0) {
                    dataStart = pos + 8
                    dataLen = min(size, bytes.size - dataStart)
                    break
                }
                pos += 8 + size.coerceAtLeast(0)
            }
            val frameCount = dataLen / (2 * channels)
            val out = ShortArray(frameCount)
            var idx = dataStart
            for (i in 0 until frameCount) {
                out[i] = bb.getShort(idx)
                idx += 2 * channels
            }
            WavPcm(sampleRate, out)
        }.getOrNull()
    }

    private fun buildCombinedPcm(
        sceneAudio: List<WavPcm?>,
        durationsSec: List<Float>,
        targetSampleRate: Int
    ): ShortArray {
        val totalSamples = durationsSec.sumOf { (it * targetSampleRate).toInt().coerceAtLeast(1) }
        val combined = ShortArray(totalSamples)
        var cursor = 0
        sceneAudio.forEachIndexed { idx, wav ->
            val targetLen = (durationsSec[idx] * targetSampleRate).toInt().coerceAtLeast(1)
            if (wav != null && wav.pcm16.isNotEmpty()) {
                val src = wav.pcm16
                val copyLen = min(src.size, targetLen)
                if (wav.sampleRate == targetSampleRate) {
                    System.arraycopy(src, 0, combined, cursor, copyLen)
                } else {
                    val ratio = wav.sampleRate.toFloat() / targetSampleRate
                    val outLen = min((src.size / ratio).toInt(), targetLen)
                    for (i in 0 until outLen) {
                        val srcIdx = (i * ratio).toInt().coerceIn(0, src.lastIndex)
                        combined[cursor + i] = src[srcIdx]
                    }
                }
            }
            cursor += targetLen
        }
        return combined
    }
}
