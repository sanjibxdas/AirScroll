package com.airscroll.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.core.glasmioTypography

/** Semantic brand & telemetry accents used alongside GlasmioTheme tokens. */
object AirScrollColors {
    val Background = Color(0xFF060910)
    val Cyan = Color(0xFF00E5FF)
    val Violet = Color(0xFF8B5CF6)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Coral = Color(0xFFEF4444)
    val Rose = Color(0xFFF43F5E)

    /** Ambient dark gradient sampled by Glasmio Liquid Glass surfaces for subtle cyan/violet refraction. */
    val AmbientGlassBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF071A27),
            Color(0xFF080D16),
            Color(0xFF100E24),
            Color(0xFF05080F)
        )
    )
}

@Composable
fun AirScrollTheme(
    liquidGlassEnabled: Boolean = true,
    reduceTransparency: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = remember {
        glasmioColorScheme(isDark = true, accent = AirScrollColors.Cyan)
    }
    val glassColors = remember {
        defaultGlassColors(isDark = true, accent = AirScrollColors.Cyan).copy(
            groupedBackground = AirScrollColors.Background,
            elevatedBackground = Color(0xFF121A26).copy(alpha = 0.72f),
            prominentContainer = AirScrollColors.Cyan.copy(alpha = 0.80f),
            separator = Color(0x28FFFFFF),
            destructive = AirScrollColors.Coral
        )
    }
    val appearance = remember(liquidGlassEnabled, reduceTransparency) {
        GlassAppearance(
            liquidGlassEnabled = liquidGlassEnabled,
            reduceTransparency = reduceTransparency
        )
    }
    val typography = remember { glasmioTypography() }

    GlasmioTheme(
        isDark = true,
        colorScheme = colorScheme,
        typography = typography,
        colors = glassColors,
        appearance = appearance,
        content = content
    )
}
