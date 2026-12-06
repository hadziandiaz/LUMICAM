package com.lumicam.ui.video

import android.widget.Toast
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lumicam.camera.core.CameraManager
import com.lumicam.camera.engine.AfMode
import com.lumicam.camera.engine.CameraTelemetry
import com.lumicam.camera.engine.DeviceCapabilities
import com.lumicam.camera.engine.ExposureFormat
import com.lumicam.camera.engine.ProVideoSettings
import com.lumicam.camera.engine.RecordingStats
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.camera.video.VideoFrameRate
import com.lumicam.camera.video.VideoResolution
import com.lumicam.processing.stabilization.StabilizationMode
import com.lumicam.ui.components.AfOverlay
import com.lumicam.ui.components.FocusScaleBar
import com.lumicam.ui.components.ProPanel
import com.lumicam.ui.components.SectionTitle
import com.lumicam.ui.components.SegmentedControl
import com.lumicam.ui.components.TechLabel
import com.lumicam.ui.components.TechValue
import com.lumicam.ui.components.ToggleRow
import com.lumicam.ui.components.ValueSlider
import com.lumicam.ui.components.formatBytes
import com.lumicam.ui.components.formatDurationMs
import com.lumicam.ui.components.formatRemainingStorage
import com.lumicam.ui.theme.LumicamColors

@Composable
fun CinemaScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { CameraManager(context.applicationContext) }

    var settings by remember { mutableStateOf(ProVideoSettings()) }
    var telemetry by remember { mutableStateOf(CameraTelemetry()) }
    var capabilities by remember { mutableStateOf(DeviceCapabilities()) }
    var stats by remember { mutableStateOf(RecordingStats()) }
    var focusX by remember { mutableStateOf(0.5f) }
    var focusY by remember { mutableStateOf(0.45f) }
    var showPanel by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var showGuides by remember { mutableStateOf(true) }
    var showAfPoints by remember { mutableStateOf(true) }
    var maxZoom by remember { mutableStateOf(1f) }
    var minZoom by remember { mutableStateOf(1f) }
    var zoom by remember { mutableStateOf(1f) }
    var focusA by remember { mutableStateOf(0f) }
    var focusB by remember { mutableStateOf(0f) }
    var pullSeconds by remember { mutableStateOf(3f) }
    var remainingBytes by remember { mutableStateOf(0L) }

    DisposableEffect(cameraManager) {
        onDispose { cameraManager.shutdown() }
    }

    fun applySettings(next: ProVideoSettings) {
        settings = next
        cameraManager.updateVideoSettings(next)
    }

    LaunchedEffect(cameraManager) {
        cameraManager.setOnVideoSaved { _, name ->
            Toast.makeText(context, "Video saved: $name", Toast.LENGTH_SHORT).show()
            remainingBytes = cameraManager.remainingVideoStorageBytes()
        }
        cameraManager.setOnVideoError { error ->
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnTelemetry { telemetry = it }
        cameraManager.setOnRecordingStats { stats = it }
    }

    val isRecording = stats.isRecording || cameraManager.isRecordingVideo()
    val afColor = when {
        telemetry.afLocked -> LumicamColors.Green
        telemetry.afScanning -> LumicamColors.Yellow
        telemetry.afFailed -> LumicamColors.Red
        settings.afMode == AfMode.MF -> LumicamColors.Yellow
        else -> Color.White
    }

    val maxDiopters = capabilities.minimumFocusDiopters.coerceAtLeast(0f)
    val currentFocusDiopters = if (settings.afMode == AfMode.MF) {
        settings.focusDiopters
    } else {
        telemetry.focusDistanceDiopters ?: settings.focusDiopters
    }
    val meteredReference = cameraManager.getMeteredReference()
    val manualEvOffset: Float? =
        if (settings.manualExposure && meteredReference != null) {
            ExposureFormat.evOffset(
                settings.iso, settings.shutterNs,
                meteredReference.first, meteredReference.second
            )
        } else {
            null
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FIT_CENTER
                    cameraManager.initializeCamera(lifecycleOwner, this, preferVideo = true) {
                        capabilities = cameraManager.getDeviceCapabilities()
                        maxZoom = cameraManager.getMaxZoomRatio().coerceAtLeast(1f)
                        minZoom = cameraManager.getMinZoomRatio().coerceAtLeast(1f)
                        zoom = minZoom
                        remainingBytes = cameraManager.remainingVideoStorageBytes()
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val nx = offset.x / size.width.coerceAtLeast(1)
                        val ny = offset.y / size.height.coerceAtLeast(1)
                        focusX = nx
                        focusY = ny
                        cameraManager.focusAt(nx, ny)
                        if (settings.afMode == AfMode.MF) {
                            applySettings(settings.copy(afMode = AfMode.AF_S))
                        }
                    }
                }
        ) {
            AfOverlay(
                focusX = focusX,
                focusY = focusY,
                afColor = afColor,
                showGrid = showGrid,
                showGuides = showGuides,
                showAfPoints = showAfPoints
            )
        }

        // Top status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(LumicamColors.Red)
                )
                Spacer(modifier = Modifier.width(6.dp))
                TechValue(formatDurationMs(stats.durationMs), color = LumicamColors.Red)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${settings.resolution.label} · ${settings.frameRate.fps}fps · ${settings.frameRate.fps}fps capture",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (isRecording) {
                        "${formatBytes(stats.fileSizeBytes)} · ${formatRemainingStorage(remainingBytes, settings.bitrate)}"
                    } else {
                        "${formatBytes(remainingBytes)} free · ${formatRemainingStorage(remainingBytes, settings.bitrate)}"
                    },
                    color = LumicamColors.TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF121215))
                    .border(1.dp, LumicamColors.LineStrong, CircleShape)
                    .clickable {
                        cameraManager.switchCamera()
                        zoom = minZoom
                        cameraManager.setZoom(minZoom)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }

        Row(
            modifier = Modifier.padding(start = 10.dp, top = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MonitoringChip("GRID", showGrid) { showGrid = !showGrid }
            MonitoringChip("GUIDE", showGuides) { showGuides = !showGuides }
            MonitoringChip("AF PTS", showAfPoints) { showAfPoints = !showAfPoints }
            TechValue(
                if (settings.audioEnabled) "AUDIO MIC" else "AUDIO OFF",
                color = if (settings.audioEnabled) LumicamColors.Amber else LumicamColors.TextDim,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (manualEvOffset != null) {
                val offset = manualEvOffset
                val evColor = when {
                    kotlin.math.abs(offset) < 0.35f -> LumicamColors.Green
                    kotlin.math.abs(offset) < 2f -> LumicamColors.Amber
                    else -> LumicamColors.Red
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF121215).copy(alpha = 0.85f))
                        .border(1.dp, evColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "EV %+.1f".format(offset),
                        color = evColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        if (showPanel) {
            ProPanel(
                title = "CINEMA SETTINGS",
                onClose = { showPanel = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 190.dp)
            ) {
                CinemaSettingsContent(
                    settings = settings,
                    capabilities = capabilities,
                    focusA = focusA,
                    focusB = focusB,
                    pullSeconds = pullSeconds,
                    onFocusA = { focusA = it },
                    onFocusB = { focusB = it },
                    onPullSeconds = { pullSeconds = it },
                    onStartPull = {
                        applySettings(settings.copy(afMode = AfMode.MF))
                        cameraManager.startFocusPull(focusA, focusB, (pullSeconds * 1000f).toLong())
                    },
                    onStopPull = { cameraManager.stopFocusPull() },
                    onChange = { applySettings(it) }
                )
            }
        }

        // Zoom presets (hidden while the settings panel is open)
        if (!showPanel) Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
        ) {
            val presets = listOf(minZoom, 1.5f, 2f, 3f, 5f, maxZoom)
                .filter { it <= maxZoom + 0.01f }
                .distinctBy { kotlin.math.round(it * 10) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { preset ->
                    val selected = kotlin.math.abs(zoom - preset) < 0.05f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) LumicamColors.Amber else Color(0xFF121215))
                            .border(1.dp, if (selected) LumicamColors.Amber else LumicamColors.LineStrong, RoundedCornerShape(4.dp))
                            .clickable {
                                zoom = preset
                                cameraManager.setZoom(preset)
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (preset == preset.toInt().toFloat()) "${preset.toInt()}x" else "%.1fx".format(preset),
                            color = if (selected) LumicamColors.AmberOn else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Focus distance scale (NEAR–FAR) with A/B pull points
        if (maxDiopters > 0f && !showPanel) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 118.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TechLabel("FOCUS", modifier = Modifier.weight(1f))
                    TechValue(ExposureFormat.focusMeters(currentFocusDiopters), color = LumicamColors.Cyan)
                }
                FocusScaleBar(
                    currentDiopters = currentFocusDiopters,
                    maxDiopters = maxDiopters,
                    pointA = focusA,
                    pointB = focusB,
                    enabled = true,
                    onScrub = { diopters ->
                        applySettings(settings.copy(afMode = AfMode.MF, focusDiopters = diopters))
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MonitoringChip("SET A", false) { focusA = currentFocusDiopters }
                    MonitoringChip("SET B", false) { focusB = currentFocusDiopters }
                    MonitoringChip("PULL", false) {
                        applySettings(settings.copy(afMode = AfMode.MF))
                        cameraManager.startFocusPull(focusA, focusB, (pullSeconds * 1000f).toLong())
                    }
                    MonitoringChip("STOP", false) { cameraManager.stopFocusPull() }
                }
            }
        }

        // Bottom controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    MonitoringChip("MENU", showPanel) { showPanel = !showPanel }
                    Spacer(modifier = Modifier.height(6.dp))
                    TechValue(
                        "∠${ExposureFormat.shutterAngle(settings.shutterNs, settings.frameRate.fps)}°",
                        color = LumicamColors.TextSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(3.dp, if (isRecording) LumicamColors.Red else Color.White, CircleShape)
                        .padding(4.dp)
                        .clickable {
                            if (isRecording) {
                                cameraManager.stopVideoRecording()
                            } else {
                                cameraManager.startVideoRecording()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(LumicamColors.Red)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(LumicamColors.Red)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (isRecording) {
                        MonitoringChip(if (stats.isPaused) "RESUME" else "PAUSE", stats.isPaused) {
                            if (stats.isPaused) cameraManager.resumeVideoRecording() else cameraManager.pauseVideoRecording()
                        }
                    } else {
                        TechValue(formatDurationMs(stats.durationMs), color = LumicamColors.TextDim)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TechLabel("REC ${settings.resolution.label}")
                }
            }
            Text(
                text = "LOG-like profile is software only; recorded LUT/LOG processing is not applied in this build.",
                color = LumicamColors.TextDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun MonitoringChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) LumicamColors.Amber else Color(0xFF121215))
            .border(1.dp, if (selected) LumicamColors.Amber else LumicamColors.LineStrong, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) LumicamColors.AmberOn else Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun CinemaSettingsContent(
    settings: ProVideoSettings,
    capabilities: DeviceCapabilities,
    focusA: Float,
    focusB: Float,
    pullSeconds: Float,
    onFocusA: (Float) -> Unit,
    onFocusB: (Float) -> Unit,
    onPullSeconds: (Float) -> Unit,
    onStartPull: () -> Unit,
    onStopPull: () -> Unit,
    onChange: (ProVideoSettings) -> Unit
) {
    SectionTitle("FORMAT")
    SegmentedControl(
        options = VideoResolution.values().map { it.label },
        selectedIndex = VideoResolution.values().indexOf(settings.resolution),
        onSelect = { index -> onChange(settings.copy(resolution = VideoResolution.values()[index])) }
    )
    Spacer(modifier = Modifier.height(6.dp))
    TechLabel("FRAME RATE")
    SegmentedControl(
        options = VideoFrameRate.values().map { "${it.fps}" },
        selectedIndex = VideoFrameRate.values().indexOf(settings.frameRate),
        onSelect = { index ->
            val fps = VideoFrameRate.values()[index]
            if (capabilities.supportsFps(fps.fps)) {
                onChange(settings.copy(frameRate = fps))
            }
        }
    )
    Text(
        text = "Supported FPS ranges: " + if (capabilities.fpsRanges.isEmpty()) "device reported none" else capabilities.fpsRanges.joinToString(", ") { "${it.first}–${it.last}" },
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 4.dp)
    )

    ValueSlider(
        label = "VIDEO BITRATE",
        valueText = "${settings.bitrate / 1_000_000} Mbps",
        value = (settings.bitrate / 1_000_000).toFloat(),
        valueRange = 2f..50f,
        onValueChange = { onChange(settings.copy(bitrate = (it * 1_000_000f).toInt())) }
    )
    ToggleRow(
        label = "AUDIO",
        description = "Microphone recording with video",
        checked = settings.audioEnabled,
        onCheckedChange = { onChange(settings.copy(audioEnabled = it)) }
    )
    Text(
        text = "Audio level meter: standby. CameraX does not expose the recording audio session.",
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace
    )

    SectionTitle("EXPOSURE")
    ToggleRow(
        label = "MANUAL EXPOSURE",
        description = "Lock ISO and shutter for recording",
        checked = settings.manualExposure,
        onCheckedChange = { onChange(settings.copy(manualExposure = it)) }
    )
    ValueSlider(
        label = "ISO",
        valueText = settings.iso.toString(),
        value = settings.iso.toFloat(),
        valueRange = capabilities.isoRange.first.toFloat()..capabilities.isoRange.last.toFloat(),
        enabled = settings.manualExposure,
        onValueChange = { onChange(settings.copy(iso = it.toInt())) }
    )
    val shutterOptions = ExposureFormat.shutterPresetsNs
    val shutterIndex = shutterOptions.indexOfFirst { it == settings.shutterNs }.takeIf { it >= 0 }
        ?: shutterOptions.indexOfLast { it <= settings.shutterNs }.coerceAtLeast(0)
    TechLabel("SHUTTER", modifier = Modifier.padding(top = 6.dp))
    SegmentedControl(
        options = shutterOptions.map { ExposureFormat.shutterLabel(it) },
        selectedIndex = shutterIndex,
        enabled = settings.manualExposure,
        onSelect = { index -> onChange(settings.copy(shutterNs = shutterOptions[index])) }
    )
    Text(
        text = "Shutter angle ${ExposureFormat.shutterAngle(settings.shutterNs, settings.frameRate.fps)}° at ${settings.frameRate.fps} fps",
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 4.dp)
    )
    val evRange = capabilities.evIndexRange
    ValueSlider(
        label = "EXPOSURE COMP",
        valueText = ExposureFormat.evLabel(capabilities.evStep.takeIf { it > 0f } ?: (1f / 6f), settings.evSteps),
        value = settings.evSteps.toFloat(),
        valueRange = evRange.first.toFloat()..evRange.last.toFloat(),
        enabled = evRange.last > evRange.first,
        onValueChange = { onChange(settings.copy(evSteps = it.toInt())) }
    )

    SectionTitle("WHITE BALANCE")
    SegmentedControl(
        options = listOf("AUTO", "TUNGSTEN", "FLUORO", "DAYLIGHT", "CLOUDY", "SHADE"),
        selectedIndex = WhiteBalanceMode.values().indexOf(settings.whiteBalance),
        onSelect = { index -> onChange(settings.copy(whiteBalance = WhiteBalanceMode.values()[index])) }
    )

    SectionTitle("FOCUS")
    SegmentedControl(
        options = AfMode.values().map { it.label },
        selectedIndex = AfMode.values().indexOf(settings.afMode),
        onSelect = { index -> onChange(settings.copy(afMode = AfMode.values()[index])) }
    )
    if (settings.afMode == AfMode.MF) {
        ValueSlider(
            label = "FOCUS DISTANCE",
            valueText = ExposureFormat.focusMeters(settings.focusDiopters),
            value = settings.focusDiopters,
            valueRange = 0f..capabilities.minimumFocusDiopters.coerceAtLeast(0f),
            enabled = capabilities.minimumFocusDiopters > 0f,
            onValueChange = { onChange(settings.copy(focusDiopters = it)) }
        )
    }

    SectionTitle("FOCUS PULL")
    val maxD = capabilities.minimumFocusDiopters.coerceAtLeast(0f)
    ValueSlider(
        label = "POINT A",
        valueText = ExposureFormat.focusMeters(focusA),
        value = focusA,
        valueRange = 0f..maxD,
        enabled = maxD > 0f,
        onValueChange = onFocusA
    )
    ValueSlider(
        label = "POINT B",
        valueText = ExposureFormat.focusMeters(focusB),
        value = focusB,
        valueRange = 0f..maxD,
        enabled = maxD > 0f,
        onValueChange = onFocusB
    )
    ValueSlider(
        label = "TRANSITION",
        valueText = "${pullSeconds.toInt()}s",
        value = pullSeconds,
        valueRange = 1f..10f,
        onValueChange = onPullSeconds
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(LumicamColors.Amber)
                .clickable(enabled = maxD > 0f) { onStartPull() }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("PULL A → B", color = LumicamColors.AmberOn, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1A1A1E))
                .border(1.dp, LumicamColors.LineStrong, RoundedCornerShape(6.dp))
                .clickable { onStopPull() }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("STOP", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
        }
    }

    SectionTitle("STABILIZATION")
    val stabLabels = StabilizationMode.values().map { mode ->
        when (mode) {
            StabilizationMode.OFF -> "OFF"
            StabilizationMode.SOFTWARE -> "SOFT"
            StabilizationMode.HARDWARE -> "HW"
            StabilizationMode.HYBRID -> "HYBRID"
        }
    }
    SegmentedControl(
        options = stabLabels,
        selectedIndex = StabilizationMode.values().indexOf(settings.stabilization),
        onSelect = { index -> onChange(settings.copy(stabilization = StabilizationMode.values()[index])) }
    )
    Text(
        text = if (capabilities.hasVideoStabilization) {
            "Hardware EIS supported. Software mode stabilizes preview only; recorded software EIS is not applied."
        } else {
            "Hardware EIS not reported. Software mode stabilizes preview only; recorded software EIS is not applied."
        },
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 4.dp)
    )
}
