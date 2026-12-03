package com.lumicam.ui.indicators

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class HistogramData(
    val bins: IntArray = IntArray(256) { 0 },  // 256 bins for each brightness level
    val maxValue: Int = 1
)

@Composable
fun HistogramDisplay(
    data: HistogramData = HistogramData(),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Histogram",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Histogram bars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .background(Color(0x1A000000), RoundedCornerShape(8.dp))
                .padding(4.dp)
        ) {
            repeat(data.bins.size) { index ->
                val binValue = data.bins[index]
                val height = if (data.maxValue > 0) {
                    (binValue.toFloat() / data.maxValue * 100).toInt()
                } else {
                    0
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 1.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxWidth(height / 100f)
                            .height(60.dp)
                            .background(
                                color = when {
                                    index < 85 -> Color(0xFF4040FF)      // Blue shadows
                                    index < 170 -> Color(0xFF00D4FF)     // Cyan midtones
                                    else -> Color(0xFFFFD700)            // Yellow highlights
                                }
                            )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Labels
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Shadows",
                color = Color(0xFF4040FF),
                fontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Midtones",
                color = Color(0xFF00D4FF),
                fontSize = 10.sp,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text(
                text = "Highlights",
                color = Color(0xFFFFD700),
                fontSize = 10.sp,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
        }
    }
}

@Composable
fun ExposureIndicator(
    exposureValue: Float = 0f,  // -2.0 to +2.0
    modifier: Modifier = Modifier
) {
    val range = 4f  // -2.0 to +2.0 EV
    val normalizedEV = (exposureValue + 2f) / range  // 0 to 1

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "-2",
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.width(4.dp))

            // Exposure bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x33FFFFFF))
            ) {
                // Indicator
                Box(
                    modifier = Modifier
                        .fillMaxWidth(normalizedEV)
                        .height(24.dp)
                        .background(
                            color = when {
                                exposureValue < -0.5f -> Color(0xFF4040FF)  // Underexposed
                                exposureValue > 0.5f -> Color(0xFFFFD700)   // Overexposed
                                else -> Color(0xFF00D4FF)                   // Good
                            }
                        )
                )

                // Center marker at 0 EV
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(24.dp)
                            .background(Color.White.copy(alpha = 0.5f))
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = "+2",
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // EV value display
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EV",
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "%+.1f".format(exposureValue),
                color = when {
                    exposureValue < -0.5f -> Color(0xFF4040FF)
                    exposureValue > 0.5f -> Color(0xFFFFD700)
                    else -> Color(0xFF00D4FF)
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = when {
                    exposureValue < -0.5f -> "Dark"
                    exposureValue > 0.5f -> "Bright"
                    else -> "Good"
                },
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun ZebraExposure(
    enabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xBF000000))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "⚠ Overexposed areas highlighted",
            color = Color(0xFFFFD700),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun FocusPeakingIndicator(
    enabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(12.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFFF6B6B))
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Focus Peaking Active",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ExposureMetricsPanel(
    iso: Int = 100,
    shutter: String = "1/125",
    aperture: String = "f/2.0",
    exposureValue: Float = 0f,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Exposure Metrics",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            MetricBox(label = "ISO", value = iso.toString())
            Spacer(modifier = Modifier.width(8.dp))
            MetricBox(label = "Shutter", value = shutter)
            Spacer(modifier = Modifier.width(8.dp))
            MetricBox(label = "Aperture", value = aperture)
        }
    }
}

@Composable
fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x33FFFFFF))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = Color(0xFFB3B3B3),
            fontSize = 10.sp
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = value,
            color = Color(0xFF00D4FF),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
