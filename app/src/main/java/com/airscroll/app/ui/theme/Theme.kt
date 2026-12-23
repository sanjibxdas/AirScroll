package com.airscroll.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object AirScrollColors {
    val Background = Color(0xFF0A0D12)
    val Surface = Color(0xFF121722)
    val SurfaceElevated = Color(0xFF181F2E)
    val Border = Color(0xFF222B3C)
    val BorderActive = Color(0xFF00E5FF)

    val Cyan = Color(0xFF00E5FF)
    val CyanSoft = Color(0x3300E5FF)
    val Violet = Color(0xFF8B5CF6)
    val VioletSoft = Color(0x338B5CF6)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Coral = Color(0xFFEF4444)

    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val NeonBrush = Brush.linearGradient(colors = listOf(Cyan, Violet))
}

private val AirScrollDarkColorScheme = darkColorScheme(
    primary = AirScrollColors.Cyan,
    onPrimary = Color(0xFF061018),
    secondary = AirScrollColors.Violet,
    onSecondary = Color(0xFFF8F7FF),
    tertiary = AirScrollColors.Emerald,
    background = AirScrollColors.Background,
    onBackground = AirScrollColors.TextPrimary,
    surface = AirScrollColors.Surface,
    onSurface = AirScrollColors.TextPrimary,
    surfaceVariant = AirScrollColors.SurfaceElevated,
    onSurfaceVariant = AirScrollColors.TextSecondary,
    outline = AirScrollColors.Border,
    error = AirScrollColors.Coral,
    onError = Color.White
)

@Composable
fun AirScrollTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AirScrollDarkColorScheme,
        content = content
    )
}
