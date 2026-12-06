package com.lumicam.ui.video

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.lumicam.processing.color.LutEntry
import com.lumicam.processing.color.LutRepository
import com.lumicam.processing.filters.CubeLut
import com.lumicam.processing.stabilization.StabilizationMode
import com.lumicam.ui.color.LutSheetContent
import com.lumicam.ui.components.AfOverlay
import com.lumicam.ui.components.FocusScaleBar
import com.lumicam.ui.components.HistogramView
import com.lumicam.ui.components.PeakingOverlay
import com.lumicam.ui.components.ProPanel
import com.lumicam.ui.components.SectionTitle
import com.lumicam.ui.components.SegmentedControl
import com.lumicam.ui.components.StripCell
import com.lumicam.ui.components.TechLabel
import com.lumicam.ui.components.TechValue
import com.lumicam.ui.components.ToggleRow
import com.lumicam.ui.components.ValueSlider
import com.lumicam.ui.components.formatBytes
import com.lumicam.ui.components.formatDurationMs
import com.lumicam.ui.components.formatRemainingStorage
import com.lumicam.ui.theme.LumicamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CinemaParam { RES, FPS, SHUTTER, ISO, WB, FOCUS, STAB }

@Composable
fun CinemaScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val cameraManager = remember { CameraManager(context.applicationContext) }
    val lutRepository = remember { LutRepository(context.applicationContext) }

    var settings by remember { mutableStateOf(ProVideoSettings()) }
    var telemetry by remember { mutableStateOf(CameraTelemetry()) }
    var capabilities by remember { mutableStateOf(DeviceCapabilities()) }
    var stats by remember { mutableStateOf(RecordingStats()) }
    var focusX by remember { mutableStateOf(0.5f) }
    var focusY by remember { mutableStateOf(0.45f) }
    var showPanel by remember { mutableStateOf(false) }
    var showLut by remember { mutableStateOf(false) }
    var selectedParam by remember { mutableStateOf<CinemaParam?>(null) }
    var showGrid by remember { mutableStateOf(true) }
    var showGuides by remember { mutableStateOf(true) }
    var showAfPoints by remember { mutableStateOf(true) }
    var histEnabled by remember { mutableStateOf(false) }
    var peakEnabled by remember { mutableStateOf(false) }
    var histogramBins by remember { mutableStateOf<FloatArray?>(null) }
    var peakingScores by remember { mutableStateOf<FloatArray?>(null) }
    var peakingCols by remember { mutableStateOf(0) }
    var peakingRows by remember { mutableStateOf(0) }
    var maxZoom by remember { mutableStateOf(1f) }
    var minZoom by remember { mutableStateOf(1f) }
    var zoom by remember { mutableStateOf(1f) }
    var focusA by remember { mutableStateOf(0f) }
    var focusB by remember { mutableStateOf(0f) }
    var pullSeconds by remember { mutableStateOf(3f) }
    var remainingBytes by remember { mutableStateOf(0L) }

    var lutEntries by remember { mutableStateOf<List<LutEntry>>(emptyList()) }
    var lutFavorites by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadedLut by remember { mutableStateOf<CubeLut?>(null) }
    var activeLutName by remember { mutableStateOf<String?>(null) }
    var lutEnabled by remember { mutableStateOf(false) }
    var lutIntensity by remember { mutableStateOf(1f) }
    var lutPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(cameraManager) {
        onDispose {
            cameraManager.setHistogramEnabled(false)
            cameraManager.setPeakingEnabled(false)
            cameraManager.setLutPreviewEnabled(false)
            cameraManager.shutdown()
        }
    }

    fun applySettings(next: ProVideoSettings) {
        settings = next
        cameraManager.updateVideoSettings(next)
    }

    fun applyLutEnabled(enabled: Boolean) {
        lutEnabled = enabled
        // Preview-only in cinema: cubeLut feeds analysis preview frames;
        // the recorder output is never graded. Labelled honestly in the UI.
        cameraManager.setCubeLut(if (enabled) loadedLut else null)
        cameraManager.setLutAmount(lutIntensity)
        cameraManager.setLutPreviewEnabled(enabled)
    }

    val lutImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                lutRepository.importFromUri(uri).onSuccess {
                    lutEntries = lutRepository.list()
                    Toast.makeText(context, "LUT imported: ${it.name}", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "LUT import failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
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
        cameraManager.setOnHistogram { bins -> histogramBins = bins }
        cameraManager.setOnPeakingData { scores, cols, rows ->
            peakingScores = scores
            peakingCols = cols
            peakingRows = rows
        }
        cameraManager.setOnLutPreviewFrame { frame ->
            val previous = lutPreviewBitmap
            if (previous !== frame) previous?.recycle()
            lutPreviewBitmap = frame
        }
    }

    LaunchedEffect(histEnabled, peakEnabled, settings.afMode) {
        cameraManager.setHistogramEnabled(histEnabled)
        cameraManager.setPeakingEnabled(peakEnabled && settings.afMode == AfMode.MF)
    }

    LaunchedEffect(Unit) {
        lutEntries = lutRepository.list()
        lutFavorites = lutRepository.favorites()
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

    val stabShort = stabLabel(settings.stabilization)
    val stabStatus = when (settings.stabilization) {
        StabilizationMode.OFF -> "STAB OFF"
        StabilizationMode.SOFTWARE -> "STAB SW PREVIEW"
        StabilizationMode.HARDWARE,
        StabilizationMode.HYBRID ->
            if (capabilities.hasVideoStabilization) "STAB HW" else "STAB HW N/A"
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
            val scores = peakingScores
            if (peakEnabled && settings.afMode == AfMode.MF && scores != null && peakingCols > 0) {
                PeakingOverlay(scores = scores, cols = peakingCols, rows = peakingRows)
            }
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
                    text = "${settings.resolution.label} · ${settings.frameRate.fps} FPS · ∠${ExposureFormat.shutterAngle(settings.shutterNs, settings.frameRate.fps)}°",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (isRecording) {
                        "${formatBytes(stats.fileSizeBytes)} · ${formatRemainingStorage(remainingBytes, settings.bitrate)} · $stabStatus"
                    } else {
                        "${formatBytes(remainingBytes)} free · ${formatRemainingStorage(remainingBytes, settings.bitrate)} · $stabStatus"
                    },
                    color = if (stabStatus.endsWith("N/A")) LumicamColors.Amber else LumicamColors.TextSecondary,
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

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 10.dp, top = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MonitoringChip("HIST", histEnabled) { histEnabled = !histEnabled }
            MonitoringChip("PEAK", peakEnabled) { peakEnabled = !peakEnabled }
            MonitoringChip(
                if (lutEnabled && activeLutName != null) "LOOK ON" else "LOOK",
                lutEnabled || showLut
            ) {
                showLut = !showLut
                if (showLut) selectedParam = null
            }
        }

        val bins = histogramBins
        if (histEnabled && bins != null) {
            HistogramView(
                bins = bins,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = 92.dp)
            )
        }

        if (showPanel) {
            ProPanel(
                title = "CINEMA SETTINGS",
                onClose = { showPanel = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 230.dp)
            ) {
                CinemaExtrasContent(
                    settings = settings,
                    capabilities = capabilities,
                    pullSeconds = pullSeconds,
                    onPullSeconds = { pullSeconds = it },
                    onChange = { applySettings(it) }
                )
            }
        }

        if (showLut) {
            ProPanel(
                title = "VIDEO LUT — PREVIEW ONLY",
                onClose = { showLut = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 230.dp)
            ) {
                LutSheetContent(
                    entries = lutEntries,
                    favorites = lutFavorites,
                    activeName = activeLutName,
                    intensity = lutIntensity,
                    enabled = lutEnabled,
                    previewBitmap = lutPreviewBitmap,
                    note = "Preview only — recorded video is NOT graded",
                    onToggleEnabled = { applyLutEnabled(it) },
                    onSelect = { entry ->
                        scope.launch {
                            val loaded = lutRepository.load(entry)
                            if (loaded != null) {
                                loadedLut = loaded
                                activeLutName = entry.name
                                if (!lutEnabled) applyLutEnabled(true) else cameraManager.setCubeLut(loaded)
                            } else {
                                Toast.makeText(context, "LUT could not be parsed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onSelectApple = {
                        scope.launch {
                            val loaded = withContext(Dispatchers.IO) {
                                runCatching {
                                    context.assets.open("luts/Apple_Log2_Restore.cube").use { input ->
                                        CubeLut.parse("Apple Log 2 Restore", input)
                                    }
                                }.getOrNull()
                            }
                            if (loaded != null) {
                                loadedLut = loaded
                                activeLutName = "Apple Log 2 Restore"
                                if (!lutEnabled) applyLutEnabled(true) else cameraManager.setCubeLut(loaded)
                            } else {
                                Toast.makeText(context, "Apple Log LUT asset unavailable", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onIntensity = { value ->
                        lutIntensity = value
                        cameraManager.setLutAmount(value)
                    },
                    onToggleFavorite = { name -> lutFavorites = lutRepository.toggleFavorite(name) },
                    onImport = { lutImporter.launch(arrayOf("*/*")) }
                )
            }
        }

        // Zoom presets (hidden while panels are open)
        if (!showPanel && !showLut && selectedParam == null) {
            Row(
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
        }

        // Bottom: adjustment + focus scale + manual strip + record row
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val param = selectedParam
            if (param != null) {
                CinemaAdjustment(
                    param = param,
                    settings = settings,
                    capabilities = capabilities,
                    isRecording = isRecording,
                    onChange = { applySettings(it) },
                    onClose = { selectedParam = null }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (maxDiopters > 0f && !showPanel && !showLut && selectedParam == null) {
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
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StripCell(
                    label = "RES",
                    value = settings.resolution.label,
                    selected = selectedParam == CinemaParam.RES,
                    enabled = !isRecording,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.RES) }

                StripCell(
                    label = "FPS",
                    value = "${settings.frameRate.fps}",
                    selected = selectedParam == CinemaParam.FPS,
                    enabled = !isRecording,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.FPS) }

                StripCell(
                    label = "SHUT",
                    value = ExposureFormat.shutterLabel(settings.shutterNs),
                    selected = selectedParam == CinemaParam.SHUTTER,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.SHUTTER) }

                StripCell(
                    label = "ISO",
                    value = if (settings.manualExposure) settings.iso.toString() else "AUTO",
                    selected = selectedParam == CinemaParam.ISO,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.ISO) }

                StripCell(
                    label = "WB",
                    value = wbShort(settings.whiteBalance),
                    selected = selectedParam == CinemaParam.WB,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.WB) }

                StripCell(
                    label = "FOCUS",
                    value = if (settings.afMode == AfMode.MF) {
                        ExposureFormat.focusMeters(settings.focusDiopters)
                    } else {
                        settings.afMode.label
                    },
                    selected = selectedParam == CinemaParam.FOCUS,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.FOCUS) }

                StripCell(
                    label = "STAB",
                    value = stabShort,
                    selected = selectedParam == CinemaParam.STAB,
                    enabled = !isRecording,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.STAB) }
            }

            Spacer(modifier = Modifier.height(8.dp))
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
                text = "LOG-like look is software only. ${if (lutEnabled) "LUT is preview-only; recording is ungraded." else "Enable LOOK for a live LUT preview thumbnail (recording ungraded)."}",
                color = LumicamColors.TextDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

private fun toggled(current: CinemaParam?, next: CinemaParam): CinemaParam? =
    if (current == next) null else next

private fun wbShort(mode: WhiteBalanceMode): String = when (mode) {
    WhiteBalanceMode.AUTO -> "AUTO"
    else -> "${mode.value.toInt()}K"
}

private fun stabLabel(mode: StabilizationMode): String = when (mode) {
    StabilizationMode.OFF -> "OFF"
    StabilizationMode.SOFTWARE -> "SW"
    StabilizationMode.HARDWARE -> "STD"
    StabilizationMode.HYBRID -> "ENH"
}

@Composable
private fun CinemaAdjustment(
    param: CinemaParam,
    settings: ProVideoSettings,
    capabilities: DeviceCapabilities,
    isRecording: Boolean,
    onChange: (ProVideoSettings) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF121215).copy(alpha = 0.97f))
            .border(1.dp, LumicamColors.Line, RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TechLabel(param.name, color = LumicamColors.Amber, modifier = Modifier.weight(1f))
            Text(
                text = "DONE",
                color = LumicamColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        when (param) {
            CinemaParam.RES -> {
                SegmentedControl(
                    options = VideoResolution.values().map { it.label },
                    selectedIndex = VideoResolution.values().indexOf(settings.resolution),
                    enabled = !isRecording,
                    onSelect = { onChange(settings.copy(resolution = VideoResolution.values()[it])) }
                )
                if (isRecording) {
                    AdjustmentNote("Resolution applies to the next recording.")
                }
            }
            CinemaParam.FPS -> {
                SegmentedControl(
                    options = VideoFrameRate.values().map { "${it.fps}" },
                    selectedIndex = VideoFrameRate.values().indexOf(settings.frameRate),
                    enabled = !isRecording,
                    onSelect = { index ->
                        val fps = VideoFrameRate.values()[index]
                        if (capabilities.supportsFps(fps.fps)) {
                            onChange(settings.copy(frameRate = fps))
                        }
                    }
                )
                AdjustmentNote(
                    "Supported ranges: " + if (capabilities.fpsRanges.isEmpty()) {
                        "device reported none"
                    } else {
                        capabilities.fpsRanges.joinToString(", ") { "${it.first}–${it.last}" }
                    } + if (isRecording) ". Applies to the next recording." else "."
                )
            }
            CinemaParam.SHUTTER -> {
                val options = ExposureFormat.shutterPresetsNs
                val index = options.indexOfFirst { it == settings.shutterNs }
                    .takeIf { it >= 0 } ?: options.indexOfLast { it <= settings.shutterNs }.coerceAtLeast(0)
                SegmentedControl(
                    options = options.map { ExposureFormat.shutterLabel(it) },
                    selectedIndex = index,
                    enabled = settings.manualExposure,
                    onSelect = { onChange(settings.copy(shutterNs = options[it])) }
                )
                AdjustmentNote(
                    "Angle ${ExposureFormat.shutterAngle(settings.shutterNs, settings.frameRate.fps)}° at ${settings.frameRate.fps} fps. " +
                        if (settings.manualExposure) "Applies live." else "Enable MANUAL EXPOSURE in MENU."
                )
            }
            CinemaParam.ISO -> {
                ValueSlider(
                    label = "ISO",
                    valueText = if (settings.manualExposure) settings.iso.toString() else "AUTO",
                    value = settings.iso.toFloat(),
                    valueRange = capabilities.isoRange.first.toFloat()..capabilities.isoRange.last.toFloat(),
                    enabled = settings.manualExposure,
                    onValueChange = { onChange(settings.copy(iso = it.toInt())) }
                )
            }
            CinemaParam.WB -> {
                SegmentedControl(
                    options = WhiteBalanceMode.values().map { wbShort(it) },
                    selectedIndex = WhiteBalanceMode.values().indexOf(settings.whiteBalance),
                    onSelect = { onChange(settings.copy(whiteBalance = WhiteBalanceMode.values()[it])) }
                )
            }
            CinemaParam.FOCUS -> {
                SegmentedControl(
                    options = AfMode.values().map { it.label },
                    selectedIndex = AfMode.values().indexOf(settings.afMode),
                    onSelect = { onChange(settings.copy(afMode = AfMode.values()[it])) }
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
            }
            CinemaParam.STAB -> {
                val labels = listOf("OFF", "SW", "STD", "ENH")
                val modes = listOf(
                    StabilizationMode.OFF,
                    StabilizationMode.SOFTWARE,
                    StabilizationMode.HARDWARE,
                    StabilizationMode.HYBRID
                )
                SegmentedControl(
                    options = labels,
                    selectedIndex = modes.indexOf(settings.stabilization),
                    enabled = !isRecording,
                    onSelect = { index ->
                        val mode = modes[index]
                        val needsHw = mode == StabilizationMode.HARDWARE || mode == StabilizationMode.HYBRID
                        if (!needsHw || capabilities.hasVideoStabilization) {
                            onChange(settings.copy(stabilization = mode))
                        }
                    }
                )
                AdjustmentNote(
                    when {
                        isRecording -> "Stabilization applies to the next recording."
                        capabilities.hasVideoStabilization ->
                            "STD = hardware EIS in the recording pipeline. ENH = HW recording + software preview. SW = software preview only (not recorded)."
                        else ->
                            "Hardware EIS not reported by this camera. SW stabilizes the preview only; recorded video is not software-stabilized."
                    }
                )
            }
        }
    }
}

@Composable
private fun AdjustmentNote(text: String) {
    Text(
        text = text,
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun CinemaExtrasContent(
    settings: ProVideoSettings,
    capabilities: DeviceCapabilities,
    pullSeconds: Float,
    onPullSeconds: (Float) -> Unit,
    onChange: (ProVideoSettings) -> Unit
) {
    SectionTitle("RECORDING")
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
    val evRange = capabilities.evIndexRange
    ValueSlider(
        label = "EXPOSURE COMP",
        valueText = ExposureFormat.evLabel(capabilities.evStep.takeIf { it > 0f } ?: (1f / 6f), settings.evSteps),
        value = settings.evSteps.toFloat(),
        valueRange = evRange.first.toFloat()..evRange.last.toFloat(),
        enabled = evRange.last > evRange.first,
        onValueChange = { onChange(settings.copy(evSteps = it.toInt())) }
    )

    SectionTitle("FOCUS PULL")
    ValueSlider(
        label = "TRANSITION TIME",
        valueText = "${pullSeconds.toInt()}s",
        value = pullSeconds,
        valueRange = 1f..10f,
        onValueChange = onPullSeconds
    )
    Text(
        text = "Set points with SET A / SET B on the focus scale, then PULL.",
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace
    )

    SectionTitle("STABILIZATION — DEVICE REPORT")
    Text(
        text = buildString {
            append("Video stabilization modes: ")
            append(
                if (capabilities.videoStabilizationModes.isEmpty()) "none reported"
                else capabilities.videoStabilizationModes.joinToString(", ") {
                    if (it == 0) "OFF" else "ON($it)"
                }
            )
            append("\nOptical stabilization: ")
            append(if (capabilities.hasOpticalStabilization) "supported" else "not supported")
            append("\nSoftware mode stabilizes the preview only; recorded software stabilization is not applied.")
        },
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace
    )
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
