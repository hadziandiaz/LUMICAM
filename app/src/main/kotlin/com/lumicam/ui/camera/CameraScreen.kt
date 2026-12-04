package com.lumicam.ui.camera

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lumicam.camera.core.CameraManager
import com.lumicam.camera.permissions.CameraPermissionManager
import com.lumicam.ui.diagnostics.DiagnosticsPanel
import com.lumicam.ui.zoom.ZoomControl

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionManager = remember { CameraPermissionManager(context) }
    val cameraManager = remember { CameraManager(context) }
    val hasPermissions = remember { mutableStateOf(permissionManager.hasAllPermissions()) }
    val isFrontCamera = remember { mutableStateOf(false) }
    val currentZoom = remember { mutableStateOf(1.0f) }
    val showDiagnostics = remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions.value = permissionManager.hasAllPermissions()
    }

    LaunchedEffect(Unit) {
        if (!permissionManager.hasAllPermissions()) {
            permissionLauncher.launch(permissionManager.getRequiredPermissions())
        }
    }

    if (showDiagnostics.value) {
        // Show diagnostics screen
        com.lumicam.ui.diagnostics.DiagnosticsScreen(
            onBack = { showDiagnostics.value = false }
        )
    } else if (hasPermissions.value) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1A1A1A))
        ) {
            // Camera Preview
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        cameraManager.initializeCamera(lifecycleOwner, this) {
                            Toast.makeText(ctx, "Camera ready", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top Controls - Glass Panel with Diagnostics
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
            ) {
                GlassTopPanel(
                    onDiagnostics = { showDiagnostics.value = true }
                )
            }

            // Right Side - Zoom Control
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
            ) {
                ZoomControl(
                    currentZoom = currentZoom.value,
                    minZoom = 1.0f,
                    maxZoom = 10.0f,
                    onZoomChange = { newZoom ->
                        currentZoom.value = newZoom
                    },
                    modifier = Modifier.size(width = 100.dp, height = 320.dp)
                )
            }

            // Bottom Controls - Shutter and Camera Switch
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            ) {
                GlassBottomPanel(
                    onCapture = {
                        cameraManager.takePicture()
                        cameraManager.setOnPhotoSaved { file ->
                            Toast.makeText(
                                context,
                                "Photo saved: ${file.name}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        cameraManager.setOnPhotoError { error ->
                            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSwitchCamera = {
                        cameraManager.switchCamera()
                        isFrontCamera.value = !isFrontCamera.value
                    },
                    onGallery = {
                        Toast.makeText(context, "Gallery - Coming soon", Toast.LENGTH_SHORT)
                            .show()
                    }
                )
            }

            // Left Side - Camera Info Panel
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp)
            ) {
                DiagnosticsPanel(
                    onShowFullDiagnostics = { showDiagnostics.value = true }
                )
            }
        }
    } else {
        // Permission denied screen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1A1A1A)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Camera permissions required",
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        permissionLauncher.launch(permissionManager.getRequiredPermissions())
                    }
                ) {
                    Text("Grant Permissions")
                }
            }
        }
    }
}

@Composable
fun GlassTopPanel(
    onDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 300.dp, height = 60.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
            .background(
                color = Color(0x4D000000),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
            )
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(
            "LUMICAM",
            color = Color.White,
            fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.Center)
        )

        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = "Diagnostics",
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(24.dp)
                .clip(CircleShape)
                .clickable { onDiagnostics() },
            tint = Color.White
        )
    }
}

@Composable
fun GlassBottomPanel(
    onCapture: () -> Unit,
    onSwitchCamera: () -> Unit,
    onGallery: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 320.dp, height = 100.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
            .background(
                color = Color(0x4D000000),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        // Camera Switch
        Icon(
            imageVector = Icons.Default.Cameraswitch,
            contentDescription = "Switch Camera",
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onSwitchCamera() },
            tint = Color.White
        )

        // Shutter Button (Center)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(70.dp)
                .clip(CircleShape)
                .background(Color(0xFF00D4FF))
                .clickable { onCapture() }
        )

        // Gallery
        Icon(
            imageVector = Icons.Default.PhotoLibrary,
            contentDescription = "Gallery",
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onGallery() },
            tint = Color.White
        )
    }
}
