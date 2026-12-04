package com.lumicam.ui.manual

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Iso
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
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

@Composable
fun ManualControlsPanel(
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
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x4D000000))
            .padding(16.dp)
    ) {
        Text(
            text = "Manual Controls",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // ISO Control
        Text(text = "ISO: $iso", color = Color.White, fontSize = 14.sp)
        Slider(
            value = iso.toFloat().coerceIn(50f, 3200f),
            onValueChange = { onISOChange(it.toInt()) },
            valueRange = 50f..3200f,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Exposure Compensation in 1/100 EV units, converted by CameraManager.
        Text(text = "Exposure: %+.1f".format(exposure / 100f), color = Color.White, fontSize = 14.sp)
        Slider(
            value = exposure.toFloat().coerceIn(-200f, 200f),
            onValueChange = { onExposureChange(it.toInt()) },
            valueRange = -200f..200f,
            steps = 7,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // White Balance
        WhiteBalanceSelector(
            current = whiteBalance,
            onSelect = onWhiteBalanceChange
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Focus Control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x33FFFFFF))
                .clickable { onAutoFocusToggle() }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CenterFocusStrong,
                contentDescription = "Focus",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )

            Text(
                text = if (isAutoFocus) "AF: Auto" else "MF: Manual",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            )

            Text(
                text = if (isAutoFocus) "ON" else "OFF",
                color = if (isAutoFocus) Color(0xFF00D4FF) else Color(0xFFB3B3B3),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (!isAutoFocus) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "Focus distance: %.1fm".format(focusDistance), color = Color.White, fontSize = 12.sp)
            Slider(
                value = focusDistance.coerceAtLeast(0f),
                onValueChange = onFocusDistanceChange,
                valueRange = 0f..10f,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ManualControlRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onValueChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x33FFFFFF))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )

        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        )

        Text(
            text = value,
            color = Color(0xFF00D4FF),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun WhiteBalanceSelector(
    current: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    onSelect: (WhiteBalanceMode) -> Unit = {}
) {
    val modes = WhiteBalanceMode.values().toList()

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x33FFFFFF))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "White Balance",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )

            Text(
                text = "WB",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            )

            Text(
                text = current.name,
                color = Color(0xFF00D4FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            modes.forEach { mode ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (mode == current) Color(0xFF00D4FF) else Color(0x66FFFFFF)
                        )
                        .clickable { onSelect(mode) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.name.substring(0, minOf(3, mode.name.length)),
                        color = if (mode == current) Color.Black else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (mode != modes.last()) {
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                }
            }
        }
    }
}

@Composable
fun ProModeIndicator(
    isActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isActive) Color(0xFF00D4FF) else Color(0x4D000000)
            )
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isActive) "PRO MODE ON" else "PRO MODE",
            color = if (isActive) Color.Black else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
