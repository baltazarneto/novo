package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.CameraMotion
import com.example.data.model.CaptionMode
import com.example.data.model.CaptionStyle
import com.example.data.model.OverlayType
import com.example.data.model.ShortsScene
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.CheckEmerald
import com.example.ui.theme.CyanCutaway
import com.example.ui.theme.FailCrimson
import com.example.ui.theme.ViralAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class ComposeConfetti(
    val xNorm: Float,
    val offset: Float,
    val speed: Float,
    val w: Float,
    val h: Float,
    val color: Color
)

@Composable
fun ShortsStageCanvas(
    scene: ShortsScene,
    progress: Float,
    captionStyle: CaptionStyle,
    captionMode: CaptionMode,
    captionYFraction: Float,
    modifier: Modifier = Modifier,
    showBeatChip: Boolean = true,
    compactCaptions: Boolean = false
) {
    val safeProgress = progress.coerceIn(0f, 1f)
    val chunks = remember(scene.narration, captionMode) {
        val words = scene.narration.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) emptyList() else words.chunked(captionMode.wordsPerChunk).map { it.joinToString(" ") }
    }
    val activeChunkIdx = if (chunks.isEmpty()) 0 else (safeProgress * chunks.size).toInt().coerceIn(0, chunks.lastIndex)
    val activeText = chunks.getOrNull(activeChunkIdx).orEmpty()
    val localProgress = if (chunks.isEmpty()) 0f else (safeProgress * chunks.size) - activeChunkIdx
    val captionPopScale = if (localProgress < 0.16f) 0.88f + (localProgress / 0.16f) * 0.18f else 1.0f

    val isHighlightWord = scene.highlightWord.isNotBlank() &&
        activeText.contains(scene.highlightWord, ignoreCase = true)

    val confetti = remember {
        val palette = listOf(ViralAmber, CheckEmerald, FailCrimson, CyanCutaway, Color.White, Color(0xFFA855F7))
        (0 until 36).map { i ->
            val seed = (i * 2654435761L) and 0xFFFFFFL
            ComposeConfetti(
                xNorm = (seed % 1000) / 1000f,
                offset = ((i * 29) % 100) / 100f,
                speed = 0.7f + ((i * 17) % 50) / 100f,
                w = 8f + (i % 4) * 3f,
                h = 14f + (i % 3) * 4f,
                color = palette[i % palette.size]
            )
        }
    }

    val (scale, tx, ty) = remember(scene.cameraMotion, safeProgress) {
        when (scene.cameraMotion) {
            CameraMotion.ZOOM_IN -> Triple(1.03f + 0.14f * safeProgress, 0f, 0f)
            CameraMotion.ZOOM_OUT -> Triple(1.17f - 0.14f * safeProgress, 0f, 0f)
            CameraMotion.PAN_RIGHT -> Triple(1.15f, (-0.05f + 0.10f * safeProgress), 0f)
            CameraMotion.WHIP_PAN -> {
                val whip = if (safeProgress < 0.25f) 1f - (safeProgress / 0.25f) else 0f
                Triple(1.18f, whip * 0.18f, 0f)
            }
            CameraMotion.SHAKE -> {
                val phase = safeProgress * 28f
                val amp = 0.015f * (1f - safeProgress * 0.35f)
                Triple(
                    1.12f + 0.04f * sin(safeProgress * PI).toFloat(),
                    sin(phase) * amp,
                    cos(phase * 1.2f) * amp
                )
            }
            CameraMotion.STATIC -> Triple(1.03f, 0f, 0f)
        }
    }

    val imageModel: Any = scene.customImageUri?.takeIf { it.isNotBlank() } ?: scene.mood.defaultDrawableRes
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(scene.mood.defaultDrawableRes)
    } else null

    Box(
        modifier = modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(scene.mood.startColorHex), Color(scene.mood.endColorHex))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
    ) {
        // Animated scene artwork layer
        AsyncImage(
            model = imageModel,
            contentDescription = scene.visualPrompt.ifBlank { scene.beatType.label },
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = size.width * tx
                    translationY = size.height * ty
                }
        )

        // Readability scrim on lower third
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.15f),
                            0.55f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.65f)
                        )
                    )
                )
        )

        // Animated viral overlays matching the analyzed camel video
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            val w = size.width
            val h = size.height
            val bounce = if (safeProgress < 0.22f) {
                0.35f + 0.72f * (safeProgress / 0.22f)
            } else {
                1.0f + 0.04f * sin(safeProgress * 10f)
            }

            when (scene.overlayType) {
                OverlayType.YELLOW_CIRCLE -> {
                    val radius = w * 0.23f + sin(safeProgress * 12f) * (w * 0.02f)
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.55f),
                        radius = radius,
                        center = Offset(w * 0.5f, h * 0.44f),
                        style = Stroke(width = w * 0.038f)
                    )
                    drawCircle(
                        color = ViralAmber,
                        radius = radius,
                        center = Offset(w * 0.5f, h * 0.44f),
                        style = Stroke(width = w * 0.022f)
                    )
                }
                OverlayType.GREEN_CHECK -> {
                    val r = w * 0.095f * bounce
                    val c = Offset(w * 0.5f, h * 0.21f)
                    drawCircle(color = CheckEmerald, radius = r, center = c)
                    drawCircle(color = Color.White, radius = r, center = c, style = Stroke(width = r * 0.14f))
                    val p = Path().apply {
                        moveTo(c.x - r * 0.42f, c.y + r * 0.02f)
                        lineTo(c.x - r * 0.10f, c.y + r * 0.34f)
                        lineTo(c.x + r * 0.42f, c.y - r * 0.28f)
                    }
                    drawPath(p, Color.White, style = Stroke(width = r * 0.20f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                OverlayType.RED_X -> {
                    val r = w * 0.095f * bounce
                    val c = Offset(w * 0.5f, h * 0.21f)
                    drawCircle(color = FailCrimson, radius = r, center = c)
                    drawCircle(color = Color.White, radius = r, center = c, style = Stroke(width = r * 0.14f))
                    val s = r * 0.36f
                    val st = r * 0.20f
                    drawLine(Color.White, Offset(c.x - s, c.y - s), Offset(c.x + s, c.y + s), strokeWidth = st, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(c.x + s, c.y - s), Offset(c.x - s, c.y + s), strokeWidth = st, cap = StrokeCap.Round)
                }
                OverlayType.BINOCULARS -> {
                    drawRect(color = Color.Black.copy(alpha = 0.90f))
                    drawCircle(color = Color.Transparent, radius = w * 0.30f, center = Offset(w * 0.32f, h * 0.46f), blendMode = BlendMode.Clear)
                    drawCircle(color = Color.Transparent, radius = w * 0.30f, center = Offset(w * 0.68f, h * 0.46f), blendMode = BlendMode.Clear)
                }
                OverlayType.XRAY_CUTAWAY -> {
                    drawRect(color = CyanCutaway.copy(alpha = 0.18f))
                    val step = h / 14f
                    var y = 0f
                    while (y < h) {
                        drawLine(CyanCutaway.copy(alpha = 0.24f), Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
                        y += step
                    }
                    val scanY = h * safeProgress
                    drawLine(Color(0xFF7DD3FC), Offset(0f, scanY), Offset(w, scanY), strokeWidth = 4f)
                    // Cutaway framing brackets
                    val b = w * 0.08f
                    val st = 4f
                    drawLine(CyanCutaway, Offset(w * 0.12f, h * 0.24f), Offset(w * 0.12f + b, h * 0.24f), st)
                    drawLine(CyanCutaway, Offset(w * 0.12f, h * 0.24f), Offset(w * 0.12f, h * 0.24f + b), st)
                    drawLine(CyanCutaway, Offset(w * 0.88f, h * 0.24f), Offset(w * 0.88f - b, h * 0.24f), st)
                    drawLine(CyanCutaway, Offset(w * 0.88f, h * 0.24f), Offset(w * 0.88f, h * 0.24f + b), st)
                }
                OverlayType.HEARTS -> {
                    for (i in 0..4) {
                        val hx = w * (0.24f + i * 0.13f) + sin(safeProgress * 6f + i) * (w * 0.025f)
                        val hy = h * (0.46f - safeProgress * 0.24f - (i % 2) * 0.05f)
                        val s = w * (0.045f + (i % 3) * 0.01f)
                        val p = Path().apply {
                            moveTo(hx, hy + s * 0.5f)
                            cubicTo(hx - s, hy, hx - s * 0.9f, hy - s * 0.8f, hx, hy - s * 0.2f)
                            cubicTo(hx + s * 0.9f, hy - s * 0.8f, hx + s, hy, hx, hy + s * 0.5f)
                        }
                        drawPath(p, FailCrimson)
                    }
                }
                OverlayType.EXPLOSION_CONFETTI -> {
                    confetti.forEach { piece ->
                        val py = ((piece.offset + safeProgress * piece.speed * 1.35f) % 1.1f) * h - 18f
                        val px = piece.xNorm * w + sin(safeProgress * 8f + piece.offset * 10f) * 14f
                        drawRect(color = piece.color, topLeft = Offset(px, py), size = Size(piece.w, piece.h))
                    }
                }
                OverlayType.NONE -> Unit
            }
        }

        // Top celebration banner for EXPLOSION_CONFETTI
        if (scene.overlayType == OverlayType.EXPLOSION_CONFETTI) {
            val banner = scene.bannerText.ifBlank { "CONGRATULATIONS" }.uppercase()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, start = 8.dp, end = 8.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                OutlinedCaptionText(
                    text = banner,
                    fontSizeSp = if (compactCaptions) 18f else 26f,
                    fillColor = ViralAmber,
                    strokeWidthPx = if (compactCaptions) 6f else 10f
                )
            }
        }

        // Optional beat indicator chip
        if (showBeatChip) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.58f))
                    .border(1.dp, Color(scene.beatType.badgeHex).copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = scene.beatType.label,
                    color = Color(scene.beatType.badgeHex),
                    fontSize = 10.sp,
                    fontFamily = AntonFontFamily,
                    letterSpacing = 0.8.sp
                )
            }
        }

        // Word-by-word bold thick-outlined Shorts caption
        if (activeText.isNotBlank()) {
            val fill = if (isHighlightWord) Color(captionStyle.accentColorHex) else Color(captionStyle.textColorHex)
            val baseSize = when {
                compactCaptions && captionMode == CaptionMode.ONE_WORD -> 22f
                compactCaptions -> 16f
                captionMode == CaptionMode.ONE_WORD -> 40f
                captionMode == CaptionMode.TWO_WORDS -> 31f
                else -> 24f
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
                    .graphicsLayer {
                        val targetOffset = (captionYFraction.coerceIn(0.45f, 0.86f) - 0.5f) * size.height
                        translationY = targetOffset
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = captionPopScale
                        scaleY = captionPopScale
                    }
                ) {
                    OutlinedCaptionText(
                        text = activeText.uppercase(),
                        fontSizeSp = baseSize,
                        fillColor = fill,
                        strokeWidthPx = if (compactCaptions) 7f else 13f
                    )
                }
            }
        }
    }
}

@Composable
fun OutlinedCaptionText(
    text: String,
    fontSizeSp: Float,
    fillColor: Color,
    strokeWidthPx: Float,
    modifier: Modifier = Modifier
) {
    val styleBase = TextStyle(
        fontFamily = AntonFontFamily,
        fontSize = fontSizeSp.sp,
        textAlign = TextAlign.Center,
        lineHeight = (fontSizeSp * 1.12f).sp,
        letterSpacing = 0.8.sp
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = styleBase.copy(
                color = Color.Black,
                drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round, cap = StrokeCap.Round)
            )
        )
        Text(
            text = text,
            style = styleBase.copy(color = fillColor)
        )
    }
}
