package com.lumicam.ui.zoom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Accent = Color(0xFF00D4FF)

@Composable
fun ZoomControl(
    currentZoom: Float = 1.0f,
    minZoom: Float = 1.0f,
    maxZoom: Float = 10.0f,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeMax = maxZoom.coerceAtLeast(minZoom + 0.01f)
    val step = ((safeMax - minZoom) * 0.1f).coerceAtLeast(0.1f)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x4D000000))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "%.1fx".format(currentZoom),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        VerticalZoomSlider(
            value = currentZoom,
            minZoom = minZoom,
            maxZoom = safeMax,
            onValueChange = onZoomChange,
            modifier = Modifier
                .weight(1f)
                .width(44.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(1.0f, 2.0f, 5.0f).forEach { preset ->
                if (preset <= safeMax) {
                    val selected = kotlin.math.abs(currentZoom - preset) < 0.15f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Accent else Color(0x33FFFFFF))
                            .pointerInput(preset, minZoom, safeMax) {
                                detectTapGestures {
                                    onZoomChange(preset.coerceIn(minZoom, safeMax))
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${preset.toInt()}x",
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZoomStepButton(Icons.Default.Remove, "Zoom Out") {
                onZoomChange((currentZoom - step).coerceIn(minZoom, safeMax))
            }
            ZoomStepButton(Icons.Default.Add, "Zoom In") {
                onZoomChange((currentZoom + step).coerceIn(minZoom, safeMax))
            }
        }
    }
}

@Composable
private fun ZoomStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(0x66FFFFFF))
            .pointerInput(Unit) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun VerticalZoomSlider(
    value: Float,
    minZoom: Float,
    maxZoom: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val range = (maxZoom - minZoom).coerceAtLeast(0.01f)
    val currentOnChange by rememberUpdatedState(onValueChange)

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x33FFFFFF))
            .pointerInput(minZoom, maxZoom) {
                fun emit(positionY: Float) {
                    val height = size.height.toFloat()
                    if (height <= 0f) return
                    val fraction = (1f - (positionY / height)).coerceIn(0f, 1f)
                    currentOnChange(minZoom + fraction * range)
                }

                detectVerticalDragGestures(
                    onDragStart = { offset -> emit(offset.y) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        emit(change.position.y)
                    }
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        val fraction = ((value - minZoom) / range).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(fraction)
                .clip(RoundedCornerShape(22.dp))
                .background(Accent)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = -((maxHeight - 24.dp) * fraction))
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, Accent, CircleShape)
        )
    }
}

@Composable
fun ZoomIndicator(
    currentZoom: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "%.1fx".format(currentZoom),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
