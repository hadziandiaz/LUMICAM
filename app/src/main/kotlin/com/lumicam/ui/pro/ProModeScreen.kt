package com.lumicam.ui.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.ui.indicators.ExposureIndicator
import com.lumicam.ui.indicators.ExposureMetricsPanel
import com.lumicam.ui.indicators.HistogramDisplay
import com.lumicam.ui.indicators.HistogramData
import com.lumicam.ui.manual.ManualControlsPanel
import com.lumicam.ui.manual.ProModeIndicator

@Composable
fun ProModePanel(
    isActive: Boolean = false,
    iso: Int = 100,
    exposure: Int = 0,
    whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    isAutoFocus: Boolean = true,
    focusDistance: Float = 0f,
    onISOChange: (Int) -> Unit = {},
    onExposureChange: (Int) -> Unit = {},
    onWhiteBalanceChange: (WhiteBalanceMode) -> Unit = {},
    onAutoFocusToggle: () -> Unit = {},
    onFocusDistanceChange: (Float) -> Unit = {},
    onToggleProMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val showDetails = remember { mutableStateOf(false) }

    if (!isActive) {
        // Collapsed view
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x4D000000))
                .clickable { onToggleProMode() }
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            ProModeIndicator(isActive = false)
        }
    } else {
        // Expanded view
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0x4D000000))
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProModeIndicator(isActive = true)

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = { showDetails.value = !showDetails.value },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Details",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Histogram
            HistogramDisplay(
                data = HistogramData(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Exposure Indicator
            ExposureIndicator(
                exposureValue = exposure / 100f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Exposure Metrics
            ExposureMetricsPanel(
                iso = iso,
                shutter = "1/125",
                aperture = "f/2.0",
                exposureValue = exposure / 100f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Manual Controls
            ManualControlsPanel(
                iso = iso,
                exposure = exposure,
                whiteBalance = whiteBalance,
                isAutoFocus = isAutoFocus,
                focusDistance = focusDistance,
                onISOChange = onISOChange,
                onExposureChange = onExposureChange,
                onWhiteBalanceChange = onWhiteBalanceChange,
                onAutoFocusToggle = onAutoFocusToggle,
                onFocusDistanceChange = onFocusDistanceChange,
                modifier = Modifier.fillMaxWidth()
            )

            if (showDetails.value) {
                Spacer(modifier = Modifier.height(12.dp))

                ProModeDetails(
                    iso = iso,
                    exposure = exposure,
                    whiteBalance = whiteBalance
                )
            }
        }
    }
}

@Composable
fun ProModeDetails(
    iso: Int = 100,
    exposure: Int = 0,
    whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x33FFFFFF))
            .padding(12.dp)
    ) {
        Text(
            text = "Pro Details",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        DetailRow(label = "ISO", value = "$iso")
        DetailRow(label = "Exposure", value = "%+.1f EV".format(exposure / 100f))
        DetailRow(label = "White Balance", value = whiteBalance.name)
        DetailRow(label = "Color Temp", value = "${whiteBalance.value.toInt()}K")
    }
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFFB3B3B3),
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = value,
            color = Color(0xFF00D4FF),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProModeFullScreen(
    onBack: () -> Unit,
    iso: Int = 100,
    exposure: Int = 0,
    whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    isAutoFocus: Boolean = true,
    focusDistance: Float = 0f,
    onISOChange: (Int) -> Unit = {},
    onExposureChange: (Int) -> Unit = {},
    onWhiteBalanceChange: (WhiteBalanceMode) -> Unit = {},
    onAutoFocusToggle: () -> Unit = {},
    onFocusDistanceChange: (Float) -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1A1A))
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Text(
                    text = "Professional Mode",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                ProModeIndicator(isActive = true)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Exposure",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                HistogramDisplay(modifier = Modifier.fillMaxWidth())

                Spacer(modifier = Modifier.height(12.dp))

                ExposureIndicator(
                    exposureValue = exposure / 100f,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Controls",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                ManualControlsPanel(
                    iso = iso,
                    exposure = exposure,
                    whiteBalance = whiteBalance,
                    isAutoFocus = isAutoFocus,
                    focusDistance = focusDistance,
                    onISOChange = onISOChange,
                    onExposureChange = onExposureChange,
                    onWhiteBalanceChange = onWhiteBalanceChange,
                    onAutoFocusToggle = onAutoFocusToggle,
                    onFocusDistanceChange = onFocusDistanceChange,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Metrics",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                ExposureMetricsPanel(
                    iso = iso,
                    exposureValue = exposure / 100f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
