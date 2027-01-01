package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ShortsForgeDarkColorScheme = darkColorScheme(
    primary = ViralAmber,
    onPrimary = ObsidianBg,
    primaryContainer = ViralAmberContainer,
    onPrimaryContainer = ViralAmber,
    secondary = CheckEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = CheckEmeraldContainer,
    onSecondaryContainer = CheckEmerald,
    tertiary = CyanCutaway,
    onTertiary = ObsidianBg,
    error = FailCrimson,
    onError = TextPrimary,
    errorContainer = FailCrimsonContainer,
    onErrorContainer = FailCrimson,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    outlineVariant = ElevatedCardHigh,
)

val ShortsForgeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ShortsForgeTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = ShortsForgeDarkColorScheme,
        typography = ShortsForgeTypography,
        shapes = ShortsForgeShapes,
        content = content
    )
}
