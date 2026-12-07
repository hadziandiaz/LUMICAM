package com.lumicam.ui.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.camera.permissions.CameraPermissionManager
import com.lumicam.processing.color.ColorGradeSettings
import com.lumicam.ui.gallery.GalleryScreen
import com.lumicam.ui.photo.PhotoScreen
import com.lumicam.ui.theme.LumicamColors
import com.lumicam.ui.video.CinemaScreen

enum class AppSection(val label: String) {
    PHOTO("PHOTO"),
    VIDEO("VIDEO")
}

/** Shared holder so a gallery grade can be applied by the next photo capture. */
class CaptureGradeStore {
    var grade: ColorGradeSettings? by mutableStateOf(null)
}

@Composable
fun LumicamApp() {
    val context = LocalContext.current
    val permissionManager = remember { CameraPermissionManager(context.applicationContext) }
    var hasPermissions by remember { mutableStateOf(permissionManager.hasAllPermissions()) }
    var section by remember { mutableStateOf(AppSection.PHOTO) }
    var galleryOpen by remember { mutableStateOf(false) }
    val gradeStore = remember { CaptureGradeStore() }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = permissionManager.hasAllPermissions()
    }

    LaunchedEffect(Unit) {
        if (!hasPermissions) {
            launcher.launch(permissionManager.getRequiredPermissions())
        }
    }

    // Gallery is a camera overlay, not a tab. Hardware back returns to the
    // viewfinder while the gallery (or its editor/detail) does not consume it.
    BackHandler(enabled = galleryOpen) { galleryOpen = false }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumicamColors.Background)
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!hasPermissions) {
                PermissionScreen(
                    hasCamera = permissionManager.hasCameraPermission(),
                    hasAudio = permissionManager.hasAudioPermission(),
                    hasStorage = permissionManager.hasStoragePermission(),
                    onRequest = { launcher.launch(permissionManager.getRequiredPermissions()) }
                )
            } else if (galleryOpen) {
                GalleryScreen(
                    onApplyGrade = { gradeStore.grade = it },
                    onOpenCamera = {
                        galleryOpen = false
                        section = AppSection.PHOTO
                    },
                    onClose = { galleryOpen = false }
                )
            } else {
                when (section) {
                    AppSection.PHOTO -> PhotoScreen(
                        onOpenGallery = { galleryOpen = true },
                        captureGrade = gradeStore.grade
                    )
                    AppSection.VIDEO -> CinemaScreen(
                        onOpenGallery = { galleryOpen = true }
                    )
                }
            }
        }

        if (!galleryOpen) {
            SectionTabs(
                selected = section,
                enabled = hasPermissions,
                onSelect = { section = it }
            )
        }
    }
}

@Composable
private fun PermissionScreen(
    hasCamera: Boolean,
    hasAudio: Boolean,
    hasStorage: Boolean,
    onRequest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "LUMICAM",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(16.dp))
        PermissionRow("Camera", hasCamera)
        PermissionRow("Microphone (video audio)", hasAudio)
        PermissionRow("Photos & videos", hasStorage)
        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(LumicamColors.Amber)
                .clickable { onRequest() }
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            Text(
                text = "GRANT PERMISSIONS",
                color = LumicamColors.AmberOn,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Camera is required for the viewfinder. Audio is only used while recording video.",
            color = LumicamColors.TextDim,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (granted) "GRANTED" else "REQUIRED",
            color = if (granted) LumicamColors.Green else LumicamColors.Amber,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(90.dp)
        )
        Text(text = label, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun SectionTabs(
    selected: AppSection,
    enabled: Boolean,
    onSelect: (AppSection) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Color(0xFF0D0D10))
            .border(width = 1.dp, color = LumicamColors.Line)
    ) {
        AppSection.values().forEach { section ->
            val isSelected = section == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable(enabled = enabled) { onSelect(section) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (isSelected) LumicamColors.Amber else Color.Transparent)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = section.label,
                    color = when {
                        !enabled -> LumicamColors.TextDim
                        isSelected -> LumicamColors.Amber
                        else -> LumicamColors.TextSecondary
                    },
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 1.2.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
