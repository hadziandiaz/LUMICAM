package com.lumicam.ui.zoom

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue

@Composable
fun ZoomControl(
    currentZoom: Float = 1.0f,
    minZoom: Float = 1.0f,
    maxZoom: Float = 10.0f,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val zoomPercentage = remember { mutableStateOf(0f) }
    
    // Calculate percentage
    val range = maxZoom - minZoom
    val current = currentZoom - minZoom
    zoomPercentage.value = (current / range) * 100f

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x4D000000))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Zoom Display
        Text(
            text = "%.1fx".format(currentZoom),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Zoom Slider
        ZoomSlider(
            value = zoomPercentage.value,
            onValueChange = { newPercentage ->
                val range = maxZoom - minZoom
                val newZoom = minZoom + (newPercentage / 100f) * range
                onZoomChange(newZoom)
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Zoom Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Zoom Out Button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x66FFFFFF))
                    .clickable {
                        val newZoom = (currentZoom - currentZoom * 0.1f).coerceIn(minZoom, maxZoom)
                        onZoomChange(newZoom)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Zoom Out",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Preset Buttons
            val presets = listOf(1.0f, 2.0f, 5.0f)
            presets.forEach { preset ->
                if (preset <= maxZoom) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (kotlin.math.abs(currentZoom - preset) < 0.1f) {
                                    Color(0xFF00D4FF)
                                } else {
                                    Color(0x66FFFFFF)
                                }
                            )
                            .clickable { onZoomChange(preset) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${preset.toInt()}x",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (preset != presets.last()) {
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Zoom In Button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x66FFFFFF))
                    .clickable {
                        val newZoom = (currentZoom + currentZoom * 0.1f).coerceIn(minZoom, maxZoom)
                        onZoomChange(newZoom)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Zoom In",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun ZoomSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDragging = remember { mutableStateOf(false) }
    val dragOffset = remember { mutableStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .height(40.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x33FFFFFF))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging.value = true },
                    onDragEnd = { isDragging.value = false },
                    onDragCancel = { isDragging.value = false },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffset.value += dragAmount
                        
                        // Calculate new value based on drag
                        val percentage = ((dragOffset.value / size.width) * 100).coerceIn(0f, 100f)
                        onValueChange(percentage)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Progress fill
        Box(
            modifier = Modifier
                .fillMaxWidth(value / 100f)
                .height(40.dp)
                .background(
                    color = Color(0xFF00D4FF),
                    shape = RoundedCornerShape(12.dp)
                )
        )

        // Slider thumb
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White)
                .align(Alignment.CenterStart)
                .padding(start = (value / 100f) * (maxWidth - 32.dp))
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
