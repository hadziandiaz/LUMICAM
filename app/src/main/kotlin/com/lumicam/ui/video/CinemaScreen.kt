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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.lumicam.camera.engine.AfArea
import com.lumicam.camera.engine.AfMode
import com.lumicam.camera.engine.AfPattern
import com.lumicam.camera.engine.CameraTelemetry
import com.lumicam.camera.engine.DeviceCapabilities
import com.lumicam.camera.engine.ExposureFormat
import com.lumicam.camera.engine.ProVideoSettings
import com.lumicam.camera.engine.RecordingStats
import com.lumicam.camera.engine.VideoProfile
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.camera.video.VideoFrameRate
import com.lumicam.camera.video.VideoResolution
import com.lumicam.processing.color.LutEntry
import com.lumicam.processing.color.LutRepository
import com.lumicam.processing.filters.CubeLut
import com.lumicam.processing.stabilization.StabilizationMode
import com.lumicam.ui.color.APPLE_LOG_NAME
import com.lumicam.ui.color.LutTray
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
import com.lumicam.ui.components.ToolToggleChip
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
fun CinemaScreen(onOpenGallery: () -> Unit = {}) {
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
    var showTools by remember { mutableStateOf(false) }
    var showLut by remember { mutableStateOf(false) }
    var showFocusPull by remember { mutableStateOf(false) }
    var selectedParam by remember { mutableStateOf<CinemaParam?>(null) }
    var showGrid by remember { mutableStateOf(false) }
    var showGuides by remember { mutableStateOf(false) }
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

    suspend fun resolveLut(name: String?): CubeLut? {
        if (name == null) return null
        com.lumicam.processing.filters.BuiltInLuts.find(name)?.let { return it }
        if (name == APPLE_LOG_NAME) {
            return withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open("luts/Apple_Log2_Restore.cube").use { input ->
                        CubeLut.parse(APPLE_LOG_NAME, input)
                    }
                }.getOrNull()
            }
        }
        val entry = lutEntries.firstOrNull { it.name == name } ?: return null
        return lutRepository.load(entry)
    }

    fun previewLut(name: String?) {
        scope.launch {
            val lut = resolveLut(name)
            cameraManager.setPreviewCubeLut(lut)
            cameraManager.setPreviewLutAmount(lutIntensity)
            cameraManager.setLutPreviewEnabled(name != null && lut != null)
            if (name != null && lut == null) {
                Toast.makeText(context, "LUT could not be loaded", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun applyLut(name: String?, intensity: Float) {
        scope.launch {
            val lut = resolveLut(name)
            if (name != null && lut == null) {
                Toast.makeText(context, "LUT could not be loaded", Toast.LENGTH_SHORT).show()
                return@launch
            }
            // Cinema: LUT affects the live preview only; recorder output stays ungraded.
            loadedLut = lut
            activeLutName = name
            lutIntensity = intensity
            lutEnabled = name != null
            cameraManager.setPreviewCubeLut(lut)
            cameraManager.setPreviewLutAmount(intensity)
            cameraManager.setLutPreviewEnabled(name != null)
        }
    }

    fun cancelLutPreview() {
        cameraManager.setPreviewCubeLut(loadedLut)
        cameraManager.setPreviewLutAmount(lutIntensity)
        cameraManager.setLutPreviewEnabled(lutEnabled)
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
        cameraManager.setOnAfTrack { x, y ->
            focusX = x
            focusY = y
        }
        cameraManager.setOnHistogram { histogramBins = it }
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

    val stabStatus = when (settings.stabilization) {
        StabilizationMode.OFF -> "STAB OFF"
        StabilizationMode.SOFTWARE -> "STAB SW"
        StabilizationMode.HARDWARE,
        StabilizationMode.HYBRID ->
            if (capabilities.hasVideoStabilization) "STAB HW" else "STAB N/A"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumicamColors.Background)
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
                        val viewNx = offset.x / size.width.coerceAtLeast(1)
                        val viewNy = offset.y / size.height.coerceAtLeast(1)
                        val rect = com.lumicam.ui.components.computePreviewRect(
                            size.width.toFloat(), size.height.toFloat(), 0.5625f
                        )
                        focusX = ((offset.x - rect.left) / rect.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        focusY = ((offset.y - rect.top) / rect.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        cameraManager.focusAt(viewNx, viewNy, focusX, focusY)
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
                showAfPoints = showAfPoints,
                manualFocus = settings.afMode == AfMode.MF,
                afArea = settings.afArea,
                afPattern = settings.afPattern,
                previewAspect = 0.5625f
            )
            val scores = peakingScores
            if (peakEnabled && settings.afMode == AfMode.MF && scores != null && peakingCols > 0) {
                PeakingOverlay(
                    scores = scores,
                    cols = peakingCols,
                    rows = peakingRows,
                    previewAspect = 0.5625f
                )
            }
        }

        // Top information block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isRecording) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(LumicamColors.Red)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = formatDurationMs(stats.durationMs),
                                color = LumicamColors.Red,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = "${settings.resolution.label} · ${settings.frameRate.fps} FPS · ∠${ExposureFormat.shutterAngle(settings.shutterNs, settings.frameRate.fps)}° · " +
                                if (!settings.isoAuto) "ISO ${settings.iso}" else "ISO AUTO",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace
                        )
                        if (manualEvOffset != null) {
                            val offset = manualEvOffset
                            val evColor = when {
                                kotlin.math.abs(offset) < 0.35f -> LumicamColors.Green
                                kotlin.math.abs(offset) < 2f -> LumicamColors.Amber
                                else -> LumicamColors.Red
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "EV %+.1f".format(offset),
                                color = evColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Text(
                        text = if (isRecording) {
                            "${formatBytes(stats.fileSizeBytes)} · ${formatRemainingStorage(remainingBytes, settings.bitrate)} · $stabStatus · " +
                                if (settings.audioEnabled) "AUDIO" else "NO AUDIO"
                        } else {
                            "${formatBytes(remainingBytes)} free · ${formatRemainingStorage(remainingBytes, settings.bitrate)} · $stabStatus · " +
                                if (settings.audioEnabled) "AUDIO" else "NO AUDIO"
                        },
                        color = if (stabStatus.endsWith("N/A")) LumicamColors.Amber else LumicamColors.TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                ToolToggleChip(
                    label = if (lutEnabled) "LOOK ON" else "LOOK",
                    selected = lutEnabled || showLut
                ) {
                    showLut = !showLut
                    if (showLut) {
                        selectedParam = null
                        showPanel = false
                        showTools = false
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                ToolToggleChip(label = "TOOLS", selected = showTools) {
                    showTools = !showTools
                }
            }

            if (showTools) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF121215).copy(alpha = 0.94f))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    com.lumicam.ui.components.ToolGroupLabel("MONITORING")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToolToggleChip("HIST", histEnabled) { histEnabled = !histEnabled }
                        ToolToggleChip("GRID", showGrid) { showGrid = !showGrid }
                        ToolToggleChip("GUIDE", showGuides) { showGuides = !showGuides }
                        ToolToggleChip("PEAK", peakEnabled) { peakEnabled = !peakEnabled }
                    }
                    com.lumicam.ui.components.ToolGroupLabel("FOCUS")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToolToggleChip("AF PTS", showAfPoints && settings.afMode != AfMode.MF) {
                            showAfPoints = !showAfPoints
                        }
                        ToolToggleChip("FOCUS PULL", showFocusPull) { showFocusPull = !showFocusPull }
                    }
                }
            }
        }

        val bins = histogramBins
        if (histEnabled && bins != null) {
            HistogramView(
                bins = bins,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp, top = 96.dp)
            )
        }

        if (showPanel) {
            ProPanel(
                title = "CINEMA SETTINGS",
                onClose = { showPanel = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 220.dp)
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

        // Slim zoom column (hidden while panels are open)
        if (!showPanel && !showLut && selectedParam == null && maxZoom > minZoom) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                horizontalAlignment = Alignment.End
            ) {
                val presets = listOf(minZoom, 1.5f, 2f, 3f, 5f, maxZoom)
                    .filter { it <= maxZoom + 0.01f }
                    .distinctBy { kotlin.math.round(it * 10) }
                presets.forEach { preset ->
                    val selected = kotlin.math.abs(zoom - preset) < 0.05f
                    Text(
                        text = if (preset == preset.toInt().toFloat()) "${preset.toInt()}x" else "%.1fx".format(preset),
                        color = if (selected) LumicamColors.Amber else Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clickable {
                                zoom = preset
                                cameraManager.setZoom(preset)
                            }
                            .padding(horizontal = 6.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Bottom stack
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (showLut) {
                LutTray(
                    entries = lutEntries,
                    favorites = lutFavorites,
                    committedName = activeLutName,
                    committedIntensity = lutIntensity,
                    previewBitmap = lutPreviewBitmap,
                    note = "Preview only — recording is NOT graded",
                    onPreviewSelect = { previewLut(it) },
                    onPreviewIntensity = { cameraManager.setPreviewLutAmount(it) },
                    onApply = { name, intensity ->
                        applyLut(name, intensity)
                        showLut = false
                    },
                    onCancel = {
                        cancelLutPreview()
                        showLut = false
                    },
                    onToggleFavorite = { name -> lutFavorites = lutRepository.toggleFavorite(name) },
                    onImport = { lutImporter.launch(arrayOf("*/*")) }
                )
                Spacer(modifier = Modifier.height(6.dp))
            } else if (selectedParam != null) {
                CinemaAdjustment(
                    param = selectedParam!!,
                    settings = settings,
                    capabilities = capabilities,
                    isRecording = isRecording,
                    onChange = { applySettings(it) },
                    onClose = { selectedParam = null }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Focus pull block: only when explicitly enabled via TOOLS
            if (showFocusPull && maxDiopters > 0f && !showLut && selectedParam == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TechLabel("FOCUS PULL", color = LumicamColors.Amber, modifier = Modifier.weight(1f))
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
                    ToolToggleChip("SET A", false) { focusA = currentFocusDiopters }
                    ToolToggleChip("SET B", false) { focusB = currentFocusDiopters }
                    ToolToggleChip("PULL", false) {
                        applySettings(settings.copy(afMode = AfMode.MF))
                        cameraManager.startFocusPull(focusA, focusB, (pullSeconds * 1000f).toLong())
                    }
                    ToolToggleChip("STOP", false) { cameraManager.stopFocusPull() }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                    value = if (settings.shutterAuto) "AUTO" else ExposureFormat.shutterLabel(settings.shutterNs),
                    selected = selectedParam == CinemaParam.SHUTTER,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggled(selectedParam, CinemaParam.SHUTTER) }

                StripCell(
                    label = "ISO",
                    value = if (!settings.isoAuto) settings.iso.toString() else "AUTO",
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
                    value = stabShort(settings.stabilization),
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
                // Gallery thumbnail (bottom-left) — the only way to open the gallery.
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF121215))
                            .border(1.dp, LumicamColors.Line, RoundedCornerShape(5.dp))
                            .clickable { onOpenGallery() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("▦", color = Color.White, fontSize = 18.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "GALLERY",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Box(
                    modifier = Modifier
                        .size(68.dp)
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
                                .size(26.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(LumicamColors.Red)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(LumicamColors.Red)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Lens switch — clearly labelled LENS.
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF121215).copy(alpha = 0.85f))
                                    .border(1.dp, LumicamColors.Line, CircleShape)
                                    .clickable {
                                        cameraManager.switchCamera()
                                        zoom = minZoom
                                        cameraManager.setZoom(minZoom)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⇄", color = Color.White, fontSize = 17.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "LENS",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        // Menu — separate from the lens switch.
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (showPanel) LumicamColors.Amber.copy(alpha = 0.20f)
                                        else Color(0xFF121215).copy(alpha = 0.85f)
                                    )
                                    .border(
                                        1.dp,
                                        if (showPanel) LumicamColors.Amber else LumicamColors.Line,
                                        CircleShape
                                    )
                                    .clickable {
                                        showPanel = !showPanel
                                        if (showPanel) {
                                            selectedParam = null
                                            showLut = false
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "≡",
                                    color = if (showPanel) LumicamColors.Amber else Color.White,
                                    fontSize = 18.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "MENU",
                                color = if (showPanel) LumicamColors.Amber else Color.White.copy(alpha = 0.8f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    if (isRecording) {
                        Text(
                            text = if (stats.isPaused) "RESUME" else "PAUSE",
                            color = if (stats.isPaused) LumicamColors.Amber else Color.White.copy(alpha = 0.8f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .clickable {
                                    if (stats.isPaused) cameraManager.resumeVideoRecording()
                                    else cameraManager.pauseVideoRecording()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    } else {
                        TechValue(formatDurationMs(stats.durationMs), color = LumicamColors.TextDim)
                    }
                }
            }
        }
    }
}

private fun toggled(current: CinemaParam?, next: CinemaParam): CinemaParam? =
    if (current == next) null else next

private fun wbShort(mode: WhiteBalanceMode): String = when (mode) {
    WhiteBalanceMode.AUTO -> "AUTO"
    else -> "${mode.value.toInt()}K"
}

private fun stabShort(mode: StabilizationMode): String = when (mode) {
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
            .background(Color(0xFF121215).copy(alpha = 0.97f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(LumicamColors.Amber)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TechLabel(param.name, color = LumicamColors.Amber, modifier = Modifier.weight(1f))
            Text(
                text = "DONE",
                color = LumicamColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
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
                SegmentedControl(
                    options = listOf("AUTO", "MANUAL"),
                    selectedIndex = if (settings.shutterAuto) 0 else 1,
                    onSelect = { onChange(settings.copy(shutterAuto = it == 0)) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                val options = ExposureFormat.shutterPresetsNs
                val index = options.indexOfFirst { it == settings.shutterNs }
                    .takeIf { it >= 0 } ?: options.indexOfLast { it <= settings.shutterNs }.coerceAtLeast(0)
                SegmentedControl(
                    options = options.map { ExposureFormat.shutterLabel(it) },
                    selectedIndex = index,
                    enabled = !settings.shutterAuto,
                    onSelect = { onChange(settings.copy(shutterAuto = false, shutterNs = options[it])) }
                )
                AdjustmentNote(
                    if (settings.shutterAuto) {
                        "AUTO shutter follows the frame duration (1/${settings.frameRate.fps}s at ${settings.frameRate.fps} fps, ~180°). Pick MANUAL to lock a shutter speed."
                    } else {
                        "Angle ${ExposureFormat.shutterAngle(settings.shutterNs, settings.frameRate.fps)}° at ${settings.frameRate.fps} fps. Applies live."
                    }
                )
            }
            CinemaParam.ISO -> {
                SegmentedControl(
                    options = listOf("AUTO", "MANUAL"),
                    selectedIndex = if (settings.isoAuto) 0 else 1,
                    onSelect = { onChange(settings.copy(isoAuto = it == 0)) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                ValueSlider(
                    label = "ISO",
                    valueText = if (!settings.isoAuto) settings.iso.toString() else "AUTO",
                    value = settings.iso.toFloat(),
                    valueRange = capabilities.isoRange.first.toFloat()..capabilities.isoRange.last.toFloat(),
                    enabled = !settings.isoAuto,
                    onValueChange = { onChange(settings.copy(isoAuto = false, iso = it.toInt())) }
                )
                AdjustmentNote(
                    if (settings.isoAuto) {
                        "AUTO ISO is handled by AE (or the last metered value when shutter is locked). Pick MANUAL to lock ISO."
                    } else {
                        "ISO ${settings.iso} locked. Applies live."
                    }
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
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    TechLabel("AF AREA", color = LumicamColors.TextDim)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AfArea.values().forEach { area ->
                            ToolToggleChip(
                                label = area.label,
                                selected = settings.afArea == area
                            ) {
                                onChange(settings.copy(afArea = area))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TechLabel("AF POINTS", color = LumicamColors.TextDim)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AfPattern.values().forEach { pattern ->
                            ToolToggleChip(
                                label = pattern.label,
                                selected = settings.afPattern == pattern
                            ) {
                                onChange(settings.copy(afPattern = pattern))
                            }
                        }
                    }
                    AdjustmentNote(
                        if (settings.afArea == AfArea.TRACK) {
                            "Tap a subject to lock once; the AF array then follows it while continuous AF keeps focus."
                        } else {
                            settings.afArea.description + " Centred on the tap/metering point."
                        }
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

    SectionTitle("VIDEO PROFILE")
    SegmentedControl(
        options = VideoProfile.values().map { it.label },
        selectedIndex = VideoProfile.values().indexOf(settings.videoProfile),
        onSelect = { onChange(settings.copy(videoProfile = VideoProfile.values()[it])) }
    )
    Text(
        text = when {
            settings.videoProfile == VideoProfile.NORMAL ->
                "Standard device tone mapping. Recording equals the normal camera look."
            !capabilities.supportsContrastCurveTonemap ->
                "This camera does not expose the contrast-curve tone map mode, so FLAT/LOG cannot be baked. Recording stays normal."
            settings.videoProfile == VideoProfile.FLAT ->
                "Baked lower-contrast tone curve in the recording. Easier to grade; not a certified log transfer."
            else ->
                "Baked log-like tone curve (LUMICAM LOG) written into the recording. Not certified S-Log; use the LUMICAM LOG RESTORE LUT to normalise."
        },
        color = if (settings.videoProfile != VideoProfile.NORMAL && !capabilities.supportsContrastCurveTonemap) {
            LumicamColors.Amber
        } else {
            LumicamColors.TextDim
        },
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 4.dp)
    )

    SectionTitle("HORIZON")
    ToggleRow(
        label = "HORIZON LOCK",
        description = "Software preview levelling (SW/ENH stabilization). Only rotates when enabled.",
        checked = settings.horizonLock,
        onCheckedChange = { onChange(settings.copy(horizonLock = it)) }
    )

    SectionTitle("EXPOSURE")
    ToggleRow(
        label = "MANUAL EXPOSURE",
        description = "Lock both ISO and shutter (each can also be set AUTO/MANUAL in its strip panel)",
        checked = settings.manualExposure,
        onCheckedChange = { enabled ->
            onChange(
                if (enabled) {
                    settings.copy(isoAuto = false, shutterAuto = false)
                } else {
                    settings.copy(isoAuto = true, shutterAuto = true)
                }
            )
        }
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
        text = "Enable FOCUS PULL in TOOLS, set A/B on the scale, then PULL.",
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
