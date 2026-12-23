package com.airscroll.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.airscroll.app.ui.theme.AirScrollColors

/**
 * Rich ambient dark background rendered into GlasmioBackdropHost so Liquid Glass
 * navigation bars, menus, alerts, sliders, and HUD controls refract subtle cyan & violet depth.
 */
@Composable
fun AmbientBackdrop(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(AirScrollColors.AmbientGlassBrush)
    ) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(AirScrollColors.Cyan.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.18f, h * 0.14f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.18f, h * 0.14f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(AirScrollColors.Violet.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.85f, h * 0.56f),
                radius = w * 0.90f
            ),
            radius = w * 0.90f,
            center = Offset(w * 0.85f, h * 0.56f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(AirScrollColors.Cyan.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.92f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.50f, h * 0.92f)
        )
    }
}

@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(color)
    )
}
