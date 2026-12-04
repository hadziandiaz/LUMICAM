package com.lumicam.ui.advanced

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.HdrOn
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

@Composable
fun HDRControlPanel(
    hdrEnabled: Boolean = false,
    hdrStrength: Float = 1.0f,
    ghostRemovalEnabled: Boolean = true,
    onHDRToggle: (Boolean) -> Unit = {},
    onStrengthChange: (Float) -> Unit = {},
    onGhostRemovalToggle: (Boolean) -> Unit = {},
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
                imageVector = Icons.Default.HdrOn,
                contentDescription = "HDR",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )

            Text(
                text = "HDR Photography",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // Toggle button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (hdrEnabled) Color(0xFF00D4FF) else Color(0x66FFFFFF)
                    )
                    .clickable { onHDRToggle(!hdrEnabled) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (hdrEnabled) "ON" else "OFF",
                    color = if (hdrEnabled) Color.Black else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (hdrEnabled) {
            Spacer(modifier = Modifier.height(8.dp))

            // Strength slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Strength",
                        color = Color(0xFFB3B3B3),
                        fontSize = 10.sp
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = "%.0f%%".format(hdrStrength * 100),
                        color = Color(0xFF00D4FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x33FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hdrStrength)
                            .height(20.dp)
                            .background(
                                color = Color(0xFF00D4FF),
                                shape = RoundedCornerShape(10.dp)
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Ghost removal toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x33FFFFFF))
                    .clickable { onGhostRemovalToggle(!ghostRemovalEnabled) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ghost Removal",
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (ghostRemovalEnabled) Color(0xFF00D4FF)
                            else Color(0x66FFFFFF)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (ghostRemovalEnabled) "✓" else "✕",
                        color = if (ghostRemovalEnabled) Color.Black else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun NightModeControlPanel(
    nightModeEnabled: Boolean = false,
    brightness: Float = 0.8f,
    noiseReduction: Float = 0.7f,
    colorBoost: Float = 0.6f,
    onToggle: (Boolean) -> Unit = {},
    onBrightnessChange: (Float) -> Unit = {},
    onNoiseReductionChange: (Float) -> Unit = {},
    onColorBoostChange: (Float) -> Unit = {},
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
                imageVector = Icons.Default.Brightness2,
                contentDescription = "Night Mode",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )

            Text(
                text = "Night Mode",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (nightModeEnabled) Color(0xFF00D4FF) else Color(0x66FFFFFF)
                    )
                    .clickable { onToggle(!nightModeEnabled) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (nightModeEnabled) "ON" else "OFF",
                    color = if (nightModeEnabled) Color.Black else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (nightModeEnabled) {
            Spacer(modifier = Modifier.height(8.dp))

            // Brightness slider
            SliderControl(
                label = "Brightness",
                value = brightness,
                onValueChange = onBrightnessChange
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Noise reduction slider
            SliderControl(
                label = "Noise Reduction",
                value = noiseReduction,
                onValueChange = onNoiseReductionChange
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Color boost slider
            SliderControl(
                label = "Color Boost",
                value = colorBoost,
                onValueChange = onColorBoostChange
            )
        }
    }
}

@Composable
fun AIEnhancementPanel(
    aiEnabled: Boolean = false,
    autoAdjust: Boolean = true,
    detailEnhancement: Float = 0.5f,
    dynamicRange: Float = 0.6f,
    onToggle: (Boolean) -> Unit = {},
    onAutoAdjustToggle: (Boolean) -> Unit = {},
    onDetailChange: (Float) -> Unit = {},
    onDynamicRangeChange: (Float) -> Unit = {},
    sceneDetected: String = "Unknown",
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
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "AI Enhancement",
                tint = Color(0xFF00D4FF),
                modifier = Modifier.size(16.dp)
            )

            Text(
                text = "AI Enhancement",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (aiEnabled) Color(0xFF00D4FF) else Color(0x66FFFFFF)
                    )
                    .clickable { onToggle(!aiEnabled) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (aiEnabled) "ON" else "OFF",
                    color = if (aiEnabled) Color.Black else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (aiEnabled) {
            Spacer(modifier = Modifier.height(8.dp))

            // Scene detection
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x33FFFFFF))
                    .padding(8.dp)
            ) {
                Column {
                    Text(
                        text = "Scene Detected",
                        color = Color(0xFFB3B3B3),
                        fontSize = 9.sp
                    )

                    Text(
                        text = sceneDetected,
                        color = Color(0xFF00D4FF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Auto adjust toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x33FFFFFF))
                    .clickable { onAutoAdjustToggle(!autoAdjust) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Auto Adjust",
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (autoAdjust) Color(0xFF00D4FF)
                            else Color(0x66FFFFFF)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (autoAdjust) "✓" else "✕",
                        color = if (autoAdjust) Color.Black else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Detail enhancement
            SliderControl(
                label = "Detail",
                value = detailEnhancement,
                onValueChange = onDetailChange
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Dynamic range
            SliderControl(
                label = "Dynamic Range",
                value = dynamicRange,
                onValueChange = onDynamicRangeChange
            )
        }
    }
}

@Composable
fun SliderControl(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "%.0f%%".format(value * 100),
                color = Color(0xFF00D4FF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value)
                    .height(20.dp)
                    .background(
                        color = Color(0xFF00D4FF),
                        shape = RoundedCornerShape(10.dp)
                    )
            )
        }
    }
}

@Composable
fun AdvancedProcessingStatus(
    hdrActive: Boolean = false,
    nightModeActive: Boolean = false,
    aiActive: Boolean = false,
    processingTime: Float = 0f,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Active Processing",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x33FFFFFF))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hdrActive) {
                StatusBadge("HDR")
                Spacer(modifier = Modifier.width(4.dp))
            }

            if (nightModeActive) {
                StatusBadge("Night")
                Spacer(modifier = Modifier.width(4.dp))
            }

            if (aiActive) {
                StatusBadge("AI")
                Spacer(modifier = Modifier.width(4.dp))
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "%.0fms".format(processingTime),
                color = Color(0xFF00D4FF),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF00D4FF))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.Black,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProcessingPresetSelector(
    selectedPreset: String = "Default",
    onPresetSelect: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val presets = listOf(
        "Default",
        "Portrait",
        "Landscape",
        "Night",
        "Food",
        "Document"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Processing Presets",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Column {
            presets.forEach { preset ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (preset == selectedPreset) Color(0xFF00D4FF)
                            else Color(0x66FFFFFF)
                        )
                        .clickable { onPresetSelect(preset) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = preset,
                        color = if (preset == selectedPreset) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (preset != presets.last()) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
