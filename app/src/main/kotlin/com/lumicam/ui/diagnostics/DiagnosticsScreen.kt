package com.lumicam.ui.diagnostics

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.lumicam.camera.capabilities.CameraCapabilityDetector

@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val diagnosticReport = remember { mutableStateOf("") }
    val isLoading = remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        try {
            val detector = CameraCapabilityDetector(context)
            diagnosticReport.value = detector.getDiagnosticReport()
        } catch (e: Exception) {
            diagnosticReport.value = "Error loading diagnostics:\n${e.message}"
        } finally {
            isLoading.value = false
        }
    }

    // Consume the hardware Back key while diagnostics is open so it returns to camera.
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1A1A))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // Top Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Text(
                    text = "Camera Diagnostics",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Report Content
            if (isLoading.value) {
                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading diagnostics...",
                        color = Color(0xFFB3B3B3),
                        fontSize = 16.sp
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF262626))
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = diagnosticReport.value,
                            color = Color(0xFFE0E0E0),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 18.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsPanel(
    modifier: Modifier = Modifier,
    onShowFullDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val cameraCount = remember { mutableStateOf(0) }
    val wideFOVInfo = remember { mutableStateOf("") }
    val isLoading = remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        try {
            val detector = CameraCapabilityDetector(context)
            val cameras = detector.detectAllCameras()
            cameraCount.value = cameras.size

            val wideFOV = detector.detectWideFOV()
            if (wideFOV != null) {
                wideFOVInfo.value = "FOV: %.1f° | Focal: %.2fmm".format(
                    wideFOV.fov,
                    wideFOV.widestFocalLength
                )
            } else {
                wideFOVInfo.value = "FOV: Unable to detect"
            }
        } catch (e: Exception) {
            wideFOVInfo.value = "Error: ${e.message}"
        } finally {
            isLoading.value = false
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(16.dp)
    ) {
        Column {
            Text(
                text = "Camera Info",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (isLoading.value) {
                Text(
                    text = "Loading...",
                    color = Color(0xFFB3B3B3),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                Text(
                    text = "Cameras: ${cameraCount.value}",
                    color = Color(0xFFE0E0E0),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Text(
                    text = wideFOVInfo.value,
                    color = Color(0xFFE0E0E0),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF00D4FF))
                        .padding(vertical = 8.dp)
                        .clickable { onShowFullDiagnostics() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Full Diagnostics",
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}
