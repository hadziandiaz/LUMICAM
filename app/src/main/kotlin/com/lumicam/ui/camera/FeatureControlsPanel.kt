package com.lumicam.ui.camera

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.camera.core.CameraManager
import com.lumicam.camera.core.SmoothCamMode
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.camera.video.VideoFrameRate
import com.lumicam.camera.video.VideoGradingPresets
import com.lumicam.camera.video.VideoProfile
import com.lumicam.camera.video.VideoProfileManager
import com.lumicam.camera.video.VideoResolution
import com.lumicam.processing.advanced.AIEnhancementSettings
import com.lumicam.processing.advanced.SmoothCamBokehStyle
import com.lumicam.processing.advanced.SmoothCamWatermarkConfig
import com.lumicam.processing.filters.FilterLibrary
import com.lumicam.processing.filters.FilterPreset
import com.lumicam.processing.filters.SmoothCamFilter
import com.lumicam.processing.stabilization.StabilizationMode
import com.lumicam.ui.advanced.AIEnhancementPanel
import com.lumicam.ui.filters.FilterSelector
import com.lumicam.ui.pro.ProModePanel
import com.lumicam.ui.stabilization.StabilizationInfo
import com.lumicam.ui.stabilization.StabilizationModeSelector
import com.lumicam.ui.stabilization.StabilizationStrengthControl
import com.lumicam.ui.video.VideoGradingPresetsPanel
import com.lumicam.ui.video.VideoProfileSelector
import com.lumicam.ui.video.VideoRecordingPanel
import com.lumicam.ui.video.VideoSettingsPanel

@Composable
fun FeatureControlsPanel(
    cameraManager: CameraManager,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profileManager = remember { VideoProfileManager() }

    val smoothCamMode = remember { mutableStateOf(SmoothCamMode.PHOTO) }
    val cinematicMode = remember { mutableStateOf(false) }
    val portraitMode = remember { mutableStateOf(false) }
    val nightMode = remember { mutableStateOf(false) }
    val fNumber = remember { mutableStateOf(2.0f) }
    val edgeSoftness = remember { mutableStateOf(0.55f) }
    val bokehStyle = remember { mutableStateOf(SmoothCamBokehStyle.NORMAL) }
    val watermarkEnabled = remember { mutableStateOf(false) }
    val proMode = remember { mutableStateOf(false) }
    val iso = remember { mutableStateOf(100) }
    val exposure = remember { mutableStateOf(0) }
    val whiteBalance = remember { mutableStateOf(WhiteBalanceMode.AUTO) }
    val autoFocus = remember { mutableStateOf(true) }
    val focusDistance = remember { mutableStateOf(0.0f) }

    val selectedFilter = remember { mutableStateOf<FilterPreset>(FilterLibrary.NATURAL) }
    val filterIntensity = remember { mutableStateOf(1.0f) }
    val lutProfile = remember { mutableStateOf(VideoProfile.STANDARD) }
    val smoothCamFilter = remember { mutableStateOf(SmoothCamFilter.NONE) }
    val fakeLog = remember { mutableStateOf(false) }
    val appleLogRestore = remember { mutableStateOf(false) }
    val lutAmount = remember { mutableStateOf(1.0f) }

    val aiEnabled = remember { mutableStateOf(false) }
    val aiAutoAdjust = remember { mutableStateOf(true) }
    val aiDetail = remember { mutableStateOf(0.5f) }
    val aiDynamicRange = remember { mutableStateOf(0.6f) }

    val stabilizationMode = remember { mutableStateOf(StabilizationMode.OFF) }
    val stabilizationStrength = remember { mutableStateOf(1.0f) }
    val horizonMode = remember { mutableStateOf(0) }

    val videoResolution = remember { mutableStateOf(VideoResolution.FHD_1080) }
    val videoFrameRate = remember { mutableStateOf(VideoFrameRate.FPS_30) }
    val videoAudioEnabled = remember { mutableStateOf(true) }
    val isRecording = remember { mutableStateOf(false) }

    LaunchedEffect(cameraManager) {
        cameraManager.setOnVideoSaved { _, name ->
            isRecording.value = false
            Toast.makeText(context, "Video saved: $name", Toast.LENGTH_SHORT).show()
            cameraManager.rebindPhotoMode()
        }
        cameraManager.setOnVideoError { error ->
            isRecording.value = false
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnRawSaved { _, name ->
            Toast.makeText(context, "RAW DNG saved: $name", Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnRawError { error ->
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(onBack = onClose)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 430.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xE6000000))
            .padding(12.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Pro / RAW / Video / Filters / LUT / AI / Stabilization",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // SmoothCam mode parity.
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            SmoothCamMode.values().forEach { mode ->
                Button(
                    onClick = {
                        smoothCamMode.value = mode
                        cameraManager.setSmoothCamMode(mode)
                        nightMode.value = mode == SmoothCamMode.NIGHT
                        portraitMode.value = mode == SmoothCamMode.PORTRAIT
                        cinematicMode.value = mode == SmoothCamMode.CINEMATIC || mode == SmoothCamMode.PORTRAIT
                        proMode.value = mode == SmoothCamMode.PRO || proMode.value
                    },
                    modifier = Modifier.padding(end = 4.dp)
                ) { Text(mode.name, fontSize = 8.sp) }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { nightMode.value = !nightMode.value; cameraManager.setNightMode(nightMode.value) }, modifier = Modifier.weight(1f)) {
                Text(if (nightMode.value) "Night ON" else "Night", fontSize = 9.sp)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Button(onClick = { portraitMode.value = !portraitMode.value; cameraManager.setPortraitMode(portraitMode.value) }, modifier = Modifier.weight(1f)) {
                Text(if (portraitMode.value) "Portrait ON" else "Portrait", fontSize = 9.sp)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Button(onClick = { cinematicMode.value = !cinematicMode.value; cameraManager.setCinematicMode(cinematicMode.value) }, modifier = Modifier.weight(1f)) {
                Text(if (cinematicMode.value) "Cinematic ON" else "Cinematic", fontSize = 9.sp)
            }
        }

        Text(text = "f/${"%.1f".format(fNumber.value)}", color = Color.White, fontSize = 11.sp)
        androidx.compose.material3.Slider(
            value = fNumber.value,
            onValueChange = { fNumber.value = it; cameraManager.setFNumber(it) },
            valueRange = 1.4f..16f,
            modifier = Modifier.fillMaxWidth()
        )

        Text(text = "Edge softness: ${(edgeSoftness.value * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
        androidx.compose.material3.Slider(
            value = edgeSoftness.value,
            onValueChange = { edgeSoftness.value = it; cameraManager.setEdgeSoftness(it) },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            SmoothCamBokehStyle.values().forEach { style ->
                Button(onClick = { bokehStyle.value = style; cameraManager.setBokehStyle(style) }, modifier = Modifier.padding(end = 4.dp)) {
                    Text(style.name, fontSize = 8.sp)
                }
            }
        }

        Button(
            onClick = {
                watermarkEnabled.value = !watermarkEnabled.value
                cameraManager.setWatermark(SmoothCamWatermarkConfig(enabled = watermarkEnabled.value))
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (watermarkEnabled.value) "Watermark ON" else "Watermark OFF") }

        SectionSpacer()

        ProModePanel(
            isActive = proMode.value,
            iso = iso.value,
            exposure = exposure.value,
            whiteBalance = whiteBalance.value,
            isAutoFocus = autoFocus.value,
            focusDistance = focusDistance.value,
            onISOChange = {
                iso.value = it.coerceIn(50, 3200)
                cameraManager.setIso(iso.value)
            },
            onExposureChange = {
                exposure.value = it.coerceIn(-200, 200)
                cameraManager.setExposureCompensation(exposure.value)
            },
            onWhiteBalanceChange = {
                whiteBalance.value = it
                cameraManager.setWhiteBalance(it)
            },
            onAutoFocusToggle = {
                autoFocus.value = !autoFocus.value
                cameraManager.setAutoFocus(autoFocus.value)
            },
            onFocusDistanceChange = {
                focusDistance.value = it.coerceAtLeast(0f)
                cameraManager.setFocusDistance(focusDistance.value)
            },
            onToggleProMode = {
                proMode.value = !proMode.value
                cameraManager.setProMode(proMode.value)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        Button(
            onClick = { cameraManager.takeRawPicture() },
            enabled = cameraManager.isRawSupported(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (cameraManager.isRawSupported()) "Capture RAW (DNG)" else "RAW not supported on this camera")
        }

        SectionSpacer()

        FilterSelector(
            selectedFilter = selectedFilter.value,
            onFilterSelect = {
                selectedFilter.value = it
                cameraManager.setFilter(it)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        Text(
            text = "Filter intensity: ${(filterIntensity.value * 100).toInt()}%",
            color = Color.White,
            fontSize = 11.sp
        )
        androidx.compose.material3.Slider(
            value = filterIntensity.value,
            onValueChange = {
                filterIntensity.value = it
                cameraManager.setFilterIntensity(it)
            },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        // SmoothCam-compatible 10-filter engine.
        Text(text = "SmoothCam filters", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            SmoothCamFilter.values().forEach { sc ->
                Button(
                    onClick = {
                        smoothCamFilter.value = sc
                        cameraManager.setSmoothCamFilter(sc)
                    },
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(sc.label, fontSize = 9.sp)
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
        }

        SectionSpacer()

        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    fakeLog.value = !fakeLog.value
                    cameraManager.setFakeLog(fakeLog.value)
                },
                modifier = Modifier.weight(1f)
            ) { Text(if (fakeLog.value) "Fake LOG ON" else "Fake LOG OFF", fontSize = 9.sp) }

            Spacer(modifier = Modifier.width(4.dp))

            Button(
                onClick = {
                    appleLogRestore.value = !appleLogRestore.value
                    if (appleLogRestore.value) cameraManager.loadAppleLogRestoreLut() else cameraManager.setCubeLut(null)
                },
                modifier = Modifier.weight(1f)
            ) { Text(if (appleLogRestore.value) "Apple Log 2 Restore" else "Apple LUT OFF", fontSize = 9.sp) }
        }

        Text(text = "LUT intensity: ${(lutAmount.value * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
        androidx.compose.material3.Slider(
            value = lutAmount.value,
            onValueChange = {
                lutAmount.value = it
                cameraManager.setLutAmount(it)
            },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        // LUT is generated by VideoProfileManager and applied to every captured JPEG pixel.
        VideoProfileSelector(
            currentProfile = lutProfile.value,
            onProfileSelect = {
                lutProfile.value = it
                cameraManager.setLut(profileManager.getLutForPreview(it))
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        VideoGradingPresetsPanel(
            onPresetSelect = { name ->
                val preset = VideoGradingPresets.getAllPresets().firstOrNull { it.name == name }
                if (preset != null) {
                    lutProfile.value = preset.profile
                    cameraManager.setLut(profileManager.getLutForPreview(preset.profile))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        AIEnhancementPanel(
            aiEnabled = aiEnabled.value,
            autoAdjust = aiAutoAdjust.value,
            detailEnhancement = aiDetail.value,
            dynamicRange = aiDynamicRange.value,
            onToggle = {
                aiEnabled.value = it
                applyAi(cameraManager, aiEnabled.value, aiAutoAdjust.value, aiDetail.value, aiDynamicRange.value)
            },
            onAutoAdjustToggle = {
                aiAutoAdjust.value = it
                applyAi(cameraManager, aiEnabled.value, aiAutoAdjust.value, aiDetail.value, aiDynamicRange.value)
            },
            onDetailChange = {
                aiDetail.value = it
                applyAi(cameraManager, aiEnabled.value, aiAutoAdjust.value, aiDetail.value, aiDynamicRange.value)
            },
            onDynamicRangeChange = {
                aiDynamicRange.value = it
                applyAi(cameraManager, aiEnabled.value, aiAutoAdjust.value, aiDetail.value, aiDynamicRange.value)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        StabilizationModeSelector(
            currentMode = stabilizationMode.value,
            onModeSelect = {
                stabilizationMode.value = it
                cameraManager.setStabilizationMode(it)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        StabilizationStrengthControl(
            strength = stabilizationStrength.value,
            onStrengthChange = {
                stabilizationStrength.value = it
                cameraManager.setStabilizationStrength(it)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf(0 to "Horizon Off", 1 to "Level ±45", 2 to "360° Lock").forEach { (value, label) ->
                Button(
                    onClick = {
                        horizonMode.value = value
                        cameraManager.setHorizonMode(value)
                    },
                    modifier = Modifier.weight(1f).padding(end = 4.dp)
                ) { Text(label, fontSize = 8.sp) }
            }
        }

        SectionSpacer()

        com.lumicam.ui.stabilization.MotionIndicator(
            motionLevel = cameraManager.getMotionLevel().coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = cameraManager.getStabilizationStatus(),
            color = Color.White,
            fontSize = 9.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        SectionSpacer()

        StabilizationInfo(
            mode = stabilizationMode.value,
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        VideoRecordingPanel(
            isRecording = isRecording.value,
            resolution = videoResolution.value,
            frameRate = videoFrameRate.value,
            audioEnabled = videoAudioEnabled.value,
            onStartRecording = {
                isRecording.value = true
                cameraManager.startVideoRecording()
            },
            onStopRecording = {
                cameraManager.stopVideoRecording()
                isRecording.value = false
            },
            onPauseRecording = { cameraManager.pauseVideoRecording() },
            onResumeRecording = { cameraManager.resumeVideoRecording() },
            onResolutionChange = { res ->
                videoResolution.value = res
                cameraManager.setVideoSettings(res, videoFrameRate.value, videoAudioEnabled.value)
            },
            onFrameRateChange = { fps ->
                videoFrameRate.value = fps
                cameraManager.setVideoSettings(videoResolution.value, fps, videoAudioEnabled.value)
            },
            onAudioToggle = {
                videoAudioEnabled.value = !videoAudioEnabled.value
                cameraManager.setVideoSettings(videoResolution.value, videoFrameRate.value, videoAudioEnabled.value)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        VideoSettingsPanel(
            resolution = videoResolution.value,
            frameRate = videoFrameRate.value,
            onResolutionChange = { res ->
                videoResolution.value = res
                cameraManager.setVideoSettings(res, videoFrameRate.value, videoAudioEnabled.value)
            },
            onFrameRateChange = { fps ->
                videoFrameRate.value = fps
                cameraManager.setVideoSettings(videoResolution.value, fps, videoAudioEnabled.value)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SectionSpacer()

        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Close")
        }
    }
}

private fun applyAi(
    cameraManager: CameraManager,
    enabled: Boolean,
    autoAdjust: Boolean,
    detailEnhancement: Float,
    dynamicRange: Float
) {
    cameraManager.setAiSettings(
        AIEnhancementSettings(
            enabled = enabled,
            autoAdjust = autoAdjust,
            detailEnhancement = detailEnhancement,
            dynamicRange = dynamicRange,
            colorAccuracy = 0.7f,
            faceBeautification = 0f,
            sceneDetection = true
        )
    )
}

@Composable
private fun SectionSpacer() {
    Spacer(modifier = Modifier.height(8.dp))
}
