package com.lumicam.ui.camera

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Settings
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
    val maxZoom = remember { mutableStateOf(10.0f) }
    val lastPhotoUri = remember { mutableStateOf<Uri?>(null) }
    val showDiagnostics = remember { mutableStateOf(false) }
    val showFeatures = remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions.value = permissionManager.hasAllPermissions()
    }

    LaunchedEffect(cameraManager) {
        // CameraManager invokes these callbacks on the main thread.
        cameraManager.setOnPhotoSaved { uri, name ->
            lastPhotoUri.value = uri
            Toast.makeText(context, "Photo saved: $name", Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnPhotoError { error ->
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
        }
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
                            maxZoom.value = cameraManager.getMaxZoomRatio().coerceAtLeast(1.0f)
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
                    onDiagnostics = { showDiagnostics.value = true },
                    onFeatures = { showFeatures.value = !showFeatures.value }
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
                    maxZoom = maxZoom.value,
                    onZoomChange = { newZoom ->
                        val clamped = newZoom.coerceIn(1.0f, maxZoom.value)
                        currentZoom.value = clamped
                        cameraManager.setZoom(clamped)
                    },
                    modifier = Modifier.size(width = 100.dp, height = 300.dp)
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
                    },
                    onSwitchCamera = {
                        cameraManager.switchCamera()
                        isFrontCamera.value = !isFrontCamera.value
                        currentZoom.value = 1.0f
                        cameraManager.setZoom(1.0f)
                    },
                    onGallery = {
                        val uri = lastPhotoUri.value
                        val intent = if (uri != null) {
                            Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "image/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        } else {
                            Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(
                                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                    "image/*"
                                )
                            }
                        }
                        try {
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(
                                context,
                                "No gallery app found",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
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

            if (showFeatures.value) {
                FeatureControlsPanel(
                    cameraManager = cameraManager,
                    onClose = { showFeatures.value = false },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(start = 16.dp, end = 16.dp, top = 96.dp, bottom = 16.dp)
                )
            }

            BackHandler(enabled = showFeatures.value) {
                showFeatures.value = false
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
    onFeatures: () -> Unit = {},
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
            imageVector = Icons.Default.Settings,
            contentDescription = "Pro and advanced features",
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(24.dp)
                .clip(CircleShape)
                .clickable { onFeatures() },
            tint = Color.White
        )

        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = "Diagnostics",
            modifier = Modifier
                .align(Alignment.Center)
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
