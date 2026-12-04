package com.lumicam.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Compose Liquid Glass approximation matching SmoothCam modes and materials. */
enum class SmoothCamGlassMode { LIQUID_GLASS, BLUR_ONLY, OFF }

object SmoothCamLiquidGlass {
    val Accent = Color(0xFF00D4FF)
    val Glass = Color(0x66FFFFFF)
    val Tint = Color(0x33000000)
    val Rim = Color(0x80FFFFFF)

    fun shape(radius: Dp = 24.dp): Shape = RoundedCornerShape(radius)

    fun Modifier.smoothCamGlass(
        mode: SmoothCamGlassMode = SmoothCamGlassMode.LIQUID_GLASS,
        radius: Dp = 24.dp,
        tintOpacity: Float = 0.5f,
        highlightStrength: Float = 0.6f,
        blurStrength: Float = 0.55f
    ): Modifier {
        val shape = shape(radius)
        if (mode == SmoothCamGlassMode.OFF) {
            return this
                .clip(shape)
                .background(Color(0xCC121418), shape)
                .border(1.dp, Rim.copy(alpha = 0.25f), shape)
        }

        val tintAlpha = tintOpacity.coerceIn(0f, 1f)
        val glassColor = when (mode) {
            SmoothCamGlassMode.BLUR_ONLY -> Color(0x2E000000).copy(alpha = 0.18f + tintAlpha * 0.25f)
            SmoothCamGlassMode.LIQUID_GLASS -> Color(0x33FFFFFF).copy(alpha = 0.18f + tintAlpha * 0.25f)
            SmoothCamGlassMode.OFF -> Color(0xCC121418)
        }
        val brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.20f * highlightStrength.coerceIn(0f, 2f)),
                glassColor,
                Color.White.copy(alpha = 0.04f * highlightStrength.coerceIn(0f, 2f))
            )
        )

        return this
            .shadow((2 + 8 * blurStrength.coerceIn(0f, 1f)).dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(brush, shape)
            .border(1.dp, Rim.copy(alpha = 0.25f + 0.35f * highlightStrength.coerceIn(0f, 2f)), shape)
    }
}
