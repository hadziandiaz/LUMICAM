package com.lumicam.ui.stabilization

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.VideoStable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.processing.stabilization.StabilizationMode

@Composable
fun StabilizationModeSelector(
    currentMode: StabilizationMode = StabilizationMode.OFF,
    onModeSelect: (StabilizationMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.VideoStable,
                contentDescription = "Stabilization",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )

            Text(
                text = "Stabilization",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column {
            StabilizationMode.values().forEach { mode ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (mode == currentMode) Color(0xFF00D4FF)
                            else Color(0x66FFFFFF)
                        )
                        .clickable { onModeSelect(mode) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mode.name,
                            color = if (mode == currentMode) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = when (mode) {
                                StabilizationMode.OFF -> "Disabled"
                                StabilizationMode.SOFTWARE -> "Software"
                                StabilizationMode.HARDWARE -> "Hardware"
                                StabilizationMode.HYBRID -> "Hybrid"
                            },
                            color = if (mode == currentMode) Color.Black else Color(0xFFB3B3B3),
                            fontSize = 10.sp
                        )
                    }
                }

                if (mode != StabilizationMode.values().last()) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
fun StabilizationStrengthControl(
    strength: Float = 1.0f,
    onStrengthChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Strength",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "%.0f%%".format(strength * 100),
                color = Color(0xFF00D4FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(strength)
                    .height(24.dp)
                    .background(
                        color = Color(0xFF00D4FF),
                        shape = RoundedCornerShape(12.dp)
                    )
            )
        }
    }
}

@Composable
fun StabilizationInfo(
    mode: StabilizationMode = StabilizationMode.OFF,
    modifier: Modifier = Modifier
) {
    val infoText = when (mode) {
        StabilizationMode.OFF -> "Stabilization disabled. Video will show camera shake."
        StabilizationMode.SOFTWARE -> "Software stabilization reduces jitter and micro-movements. Slight cropping may occur."
        StabilizationMode.HARDWARE -> "Hardware stabilization (OIS/EIS) if available. Best for smooth video without cropping."
        StabilizationMode.HYBRID -> "Combines hardware and software stabilization for maximum smoothness."
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = infoText,
            color = Color(0xFFE0E0E0),
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
fun MotionIndicator(
    motionLevel: Float = 0f,  // 0.0 to 1.0
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Motion Level",
            color = Color(0xFFB3B3B3),
            fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x33FFFFFF)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(motionLevel)
                    .height(20.dp)
                    .background(
                        color = when {
                            motionLevel < 0.3f -> Color(0xFF4CAF50)   // Green - low
                            motionLevel < 0.6f -> Color(0xFFFFC107)   // Yellow - medium
                            else -> Color(0xFFFF5722)                 // Red - high
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = when {
                motionLevel < 0.3f -> "Low motion"
                motionLevel < 0.6f -> "Medium motion"
                else -> "High motion"
            },
            color = when {
                motionLevel < 0.3f -> Color(0xFF4CAF50)
                motionLevel < 0.6f -> Color(0xFFFFC107)
                else -> Color(0xFFFF5722)
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StabilizationPerformanceMetrics(
    cpuUsage: Float = 0f,      // 0.0 to 1.0
    frameDropRate: Float = 0f,  // 0.0 to 1.0
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Performance",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // CPU Usage
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CPU",
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp,
                modifier = Modifier.width(40.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x33FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(cpuUsage)
                        .height(16.dp)
                        .background(
                            color = if (cpuUsage < 0.7f) Color(0xFF4CAF50) else Color(0xFFFF5722),
                            shape = RoundedCornerShape(8.dp)
                        )
                )
            }

            Text(
                text = "%.0f%%".format(cpuUsage * 100),
                color = Color(0xFF00D4FF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        // Frame Drop Rate
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Drop",
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp,
                modifier = Modifier.width(40.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x33FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frameDropRate)
                        .height(16.dp)
                        .background(
                            color = if (frameDropRate < 0.1f) Color(0xFF4CAF50) else Color(0xFFFF5722),
                            shape = RoundedCornerShape(8.dp)
                        )
                )
            }

            Text(
                text = "%.1f%%".format(frameDropRate * 100),
                color = Color(0xFF00D4FF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}
