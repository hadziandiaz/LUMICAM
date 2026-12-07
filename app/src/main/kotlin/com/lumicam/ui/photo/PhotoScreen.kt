package com.lumicam.ui.photo

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.lumicam.camera.core.CameraManager
import com.lumicam.camera.engine.AfArea
import com.lumicam.camera.engine.AfMode
import com.lumicam.camera.engine.AfPattern
import com.lumicam.camera.engine.CameraTelemetry
import com.lumicam.camera.engine.CaptureAspect
import com.lumicam.camera.engine.DeviceCapabilities
import com.lumicam.camera.engine.ExposureFormat
import com.lumicam.camera.engine.FlashSetting
import com.lumicam.camera.engine.PhotoCaptureSettings
import com.lumicam.camera.engine.PhotoMode
import com.lumicam.camera.engine.PhotoResolution
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.processing.color.ColorGradeSettings
import com.lumicam.processing.color.LutEntry
import com.lumicam.processing.color.LutRepository
import com.lumicam.processing.filters.CubeLut
import com.lumicam.ui.color.APPLE_LOG_NAME
import com.lumicam.ui.color.LutTray
import com.lumicam.ui.components.AfOverlay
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
import com.lumicam.ui.theme.LumicamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class StripParam { ISO, SHUTTER, EV, WB, FOCUS }

@Composable
fun PhotoScreen(onOpenGallery: () -> Unit, captureGrade: ColorGradeSettings? = null) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val cameraManager = remember { CameraManager(context.applicationContext) }
    val lutRepository = remember { LutRepository(context.applicationContext) }

    var settings by remember { mutableStateOf(PhotoCaptureSettings()) }
    var telemetry by remember { mutableStateOf(CameraTelemetry()) }
    var capabilities by remember { mutableStateOf(DeviceCapabilities()) }
    var focusX by remember { mutableStateOf(0.5f) }
    var focusY by remember { mutableStateOf(0.45f) }
    var showPanel by remember { mutableStateOf(false) }
    var showTools by remember { mutableStateOf(false) }
    var showLut by remember { mutableStateOf(false) }
    var selectedParam by remember { mutableStateOf<StripParam?>(null) }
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
    var lastPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var countdown by remember { mutableStateOf<Int?>(null) }
    var rawSupported by remember { mutableStateOf(false) }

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

    fun applySettings(next: PhotoCaptureSettings) {
        settings = next
        cameraManager.updatePhotoSettings(next)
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
            loadedLut = lut
            activeLutName = name
            lutIntensity = intensity
            lutEnabled = name != null
            cameraManager.setCubeLut(lut)
            cameraManager.setLutAmount(intensity)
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
                lutRepository.importFromUri(uri).onSuccess { entry ->
                    lutEntries = lutRepository.list()
                    Toast.makeText(context, "LUT imported: ${entry.name}", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "LUT import failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(captureGrade) {
        cameraManager.setColorGrade(captureGrade)
    }

    LaunchedEffect(cameraManager) {
        cameraManager.setOnPhotoSaved { uri, name ->
            lastPhotoUri = uri
            Toast.makeText(context, "Saved: $name", Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnPhotoError { error ->
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnRawSaved { uri, name ->
            lastPhotoUri = uri
            Toast.makeText(context, "RAW saved: $name", Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnRawError { error ->
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
        }
        cameraManager.setOnTelemetry { telemetry = it }
        cameraManager.setOnCountdown { value ->
            countdown = if (value > 0) value else null
        }
        cameraManager.setOnAfTrack { x, y ->
            // The manager only emits this while the real subject tracker is
            // active (AF TRACK, non-MF). Move the AF array with the subject.
            focusX = x
            focusY = y
        }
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

    val afColor = when {
        telemetry.afLocked -> LumicamColors.Green
        telemetry.afScanning -> LumicamColors.Yellow
        telemetry.afFailed -> LumicamColors.Red
        settings.afMode == AfMode.MF -> LumicamColors.Yellow
        else -> Color.White
    }

    val afText = when {
        settings.afMode == AfMode.MF -> "MF"
        else -> "${settings.afMode.label} ${telemetry.afLabel}"
    }

    val meteredReference = cameraManager.getMeteredReference()
    val manualEvOffset: Float? = if (settings.isManualExposure && meteredReference != null) {
        val iso = if (settings.mode == PhotoMode.M) settings.iso else meteredReference.first
        ExposureFormat.evOffset(iso, settings.shutterNs, meteredReference.first, meteredReference.second)
    } else {
        null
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
                    cameraManager.initializeCamera(lifecycleOwner, this, preferVideo = false) {
                        capabilities = cameraManager.getDeviceCapabilities()
                        rawSupported = cameraManager.isRawSupported()
                        maxZoom = cameraManager.getMaxZoomRatio().coerceAtLeast(1f)
                        minZoom = cameraManager.getMinZoomRatio().coerceAtLeast(1f)
                        zoom = minZoom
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
                        val aspect = if (settings.aspect == CaptureAspect.RATIO_16_9) 0.5625f else 0.75f
                        val rect = com.lumicam.ui.components.computePreviewRect(
                            size.width.toFloat(), size.height.toFloat(), aspect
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
                previewAspect = if (settings.aspect == CaptureAspect.RATIO_16_9) 0.5625f else 0.75f
            )
            val scores = peakingScores
            if (peakEnabled && settings.afMode == AfMode.MF && scores != null && peakingCols > 0) {
                PeakingOverlay(
                    scores = scores,
                    cols = peakingCols,
                    rows = peakingRows,
                    previewAspect = if (settings.aspect == CaptureAspect.RATIO_16_9) 0.5625f else 0.75f
                )
            }
        }

        // Top information bar (single compact block)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = settings.mode.label,
                            color = LumicamColors.Amber,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = afText,
                            color = afColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                        if (settings.rawEnabled) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (settings.rawJpeg) "RAW+JPEG" else "RAW",
                                color = LumicamColors.Amber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    val isoText = telemetry.iso?.let { "ISO $it" }
                        ?: if (settings.isManualExposure) "ISO ${settings.iso}" else "ISO AUTO"
                    val shutterText = telemetry.exposureNs?.let { ExposureFormat.shutterLabel(it) }
                        ?: if (settings.mode == PhotoMode.M || settings.mode == PhotoMode.S) {
                            ExposureFormat.shutterLabel(settings.shutterNs)
                        } else {
                            "1/60"
                        }
                    val evText = "%+.1f".format(
                        (capabilities.evStep.takeIf { it > 0f } ?: (1f / 6f)) * settings.evSteps
                    )
                    val focal = capabilities.focalLengths.firstOrNull()
                    val focalText = focal?.let { "%.0fmm".format(it) } ?: ""
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = listOf(isoText, shutterText, "EV $evText", settings.aspect.label, focalText)
                                .filter { it.isNotEmpty() }.joinToString("   "),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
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
                        ToolToggleChip(
                            label = if (capabilities.hasFlash) "FLASH ${settings.flash.label}" else "FLASH N/A",
                            selected = settings.flash != FlashSetting.OFF,
                            enabled = capabilities.hasFlash
                        ) {
                            val next = when (settings.flash) {
                                FlashSetting.OFF -> FlashSetting.AUTO
                                FlashSetting.AUTO -> FlashSetting.ON
                                FlashSetting.ON -> FlashSetting.TORCH
                                FlashSetting.TORCH -> FlashSetting.OFF
                            }
                            applySettings(settings.copy(flash = next))
                        }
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
                title = "CAPTURE SETTINGS",
                onClose = { showPanel = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 196.dp)
            ) {
                PhotoExtrasContent(
                    settings = settings,
                    capabilities = capabilities,
                    rawSupported = rawSupported,
                    onChange = { applySettings(it) }
                )
            }
        }

        if (countdown != null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = countdown.toString(),
                    color = LumicamColors.Amber,
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Slim zoom column (text only, hidden while panels are open)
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

        // Bottom stack: LUT tray / adjustment / strip / modes / shutter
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
                    note = "Applied to captured JPEGs",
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
                PhotoAdjustment(
                    param = selectedParam!!,
                    settings = settings,
                    capabilities = capabilities,
                    telemetryIso = telemetry.iso,
                    onChange = { applySettings(it) },
                    onClose = { selectedParam = null }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Manual strip: all five controls always visible; AUTO/P values
            // show AUTO and lock in the adjustment bar.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                StripCell(
                    label = "ISO",
                    value = when (settings.mode) {
                        PhotoMode.AUTO, PhotoMode.P -> "AUTO"
                        PhotoMode.S -> (telemetry.iso ?: settings.iso).toString()
                        PhotoMode.M -> settings.iso.toString()
                    },
                    selected = selectedParam == StripParam.ISO,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggleParam(selectedParam, StripParam.ISO) }
                StripCell(
                    label = "SHUTTER",
                    value = if (settings.mode == PhotoMode.AUTO || settings.mode == PhotoMode.P) {
                        "AUTO"
                    } else {
                        ExposureFormat.shutterLabel(settings.shutterNs)
                    },
                    selected = selectedParam == StripParam.SHUTTER,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggleParam(selectedParam, StripParam.SHUTTER) }
                StripCell(
                    label = "EV",
                    value = "%+.1f".format(
                        (capabilities.evStep.takeIf { it > 0f } ?: (1f / 6f)) * settings.evSteps
                    ),
                    selected = selectedParam == StripParam.EV,
                    enabled = capabilities.evIndexRange.last > capabilities.evIndexRange.first,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggleParam(selectedParam, StripParam.EV) }
                StripCell(
                    label = "WB",
                    value = wbShort(settings.whiteBalance),
                    selected = selectedParam == StripParam.WB,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggleParam(selectedParam, StripParam.WB) }
                StripCell(
                    label = "FOCUS",
                    value = if (settings.afMode == AfMode.MF) {
                        ExposureFormat.focusMeters(settings.focusDiopters)
                    } else {
                        settings.afMode.label
                    },
                    selected = selectedParam == StripParam.FOCUS,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = toggleParam(selectedParam, StripParam.FOCUS) }
            }

            // Slim mode selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                PhotoMode.values().forEach { mode ->
                    val isSelected = settings.mode == mode
                    Column(
                        modifier = Modifier
                            .clickable { applySettings(settings.copy(mode = mode)) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = mode.label,
                            color = if (isSelected) LumicamColors.Amber else Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(2.dp)
                                .background(if (isSelected) LumicamColors.Amber else Color.Transparent)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF121215))
                        .border(1.dp, LumicamColors.Line, RoundedCornerShape(5.dp))
                        .clickable { onOpenGallery() },
                    contentAlignment = Alignment.Center
                ) {
                    val uri = lastPhotoUri
                    if (uri != null) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Last photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("▦", color = Color.White, fontSize = 18.sp)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .border(3.dp, Color.White, CircleShape)
                        .padding(4.dp)
                        .clickable { cameraManager.takePicture() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(LumicamColors.Amber)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Lens switch (real camera selector) — clearly labelled LENS.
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

                    // Menu — opens capture settings. Separate from the lens switch.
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
            }
        }
    }
}

private fun toggleParam(current: StripParam?, next: StripParam): StripParam? =
    if (current == next) null else next

private fun wbShort(mode: WhiteBalanceMode): String = when (mode) {
    WhiteBalanceMode.AUTO -> "AUTO"
    else -> "${mode.value.toInt()}K"
}

@Composable
private fun PhotoAdjustment(
    param: StripParam,
    settings: PhotoCaptureSettings,
    capabilities: DeviceCapabilities,
    telemetryIso: Int?,
    onChange: (PhotoCaptureSettings) -> Unit,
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
            StripParam.ISO -> {
                val manual = settings.mode == PhotoMode.M
                ValueSlider(
                    label = "ISO",
                    valueText = when (settings.mode) {
                        PhotoMode.AUTO, PhotoMode.P -> "AUTO"
                        PhotoMode.S -> (telemetryIso ?: settings.iso).toString()
                        PhotoMode.M -> settings.iso.toString()
                    },
                    value = settings.iso.toFloat(),
                    valueRange = capabilities.isoRange.first.toFloat()..capabilities.isoRange.last.toFloat(),
                    enabled = manual,
                    onValueChange = { onChange(settings.copy(iso = it.toInt())) }
                )
                Text(
                    text = if (manual) {
                        "Manual ISO applies to preview and stills immediately."
                    } else {
                        "ISO is automatic in ${settings.mode.label}; switch to M to lock ISO."
                    },
                    color = LumicamColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            StripParam.SHUTTER -> {
                val enabled = settings.mode == PhotoMode.M || settings.mode == PhotoMode.S
                val options = ExposureFormat.shutterPresetsNs
                val index = options.indexOfFirst { it == settings.shutterNs }
                    .takeIf { it >= 0 } ?: options.indexOfLast { it <= settings.shutterNs }.coerceAtLeast(0)
                SegmentedControl(
                    options = options.map { ExposureFormat.shutterLabel(it) },
                    selectedIndex = index,
                    enabled = enabled,
                    onSelect = { onChange(settings.copy(shutterNs = options[it])) }
                )
                Text(
                    text = if (enabled) "Shutter lock applies immediately." else "Switch to S or M to lock shutter speed.",
                    color = LumicamColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            StripParam.EV -> {
                val range = capabilities.evIndexRange
                ValueSlider(
                    label = "EXPOSURE COMP",
                    valueText = ExposureFormat.evLabel(
                        capabilities.evStep.takeIf { it > 0f } ?: (1f / 6f),
                        settings.evSteps
                    ),
                    value = settings.evSteps.toFloat(),
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    enabled = range.last > range.first,
                    onValueChange = { onChange(settings.copy(evSteps = it.toInt())) }
                )
            }
            StripParam.WB -> {
                SegmentedControl(
                    options = WhiteBalanceMode.values().map { wbShort(it) },
                    selectedIndex = WhiteBalanceMode.values().indexOf(settings.whiteBalance),
                    onSelect = { onChange(settings.copy(whiteBalance = WhiteBalanceMode.values()[it])) }
                )
            }
            StripParam.FOCUS -> {
                SegmentedControl(
                    options = AfMode.values().map { it.label },
                    selectedIndex = AfMode.values().indexOf(settings.afMode),
                    onSelect = { index ->
                        val mode = AfMode.values()[index]
                        if (mode != AfMode.MF || capabilities.minimumFocusDiopters > 0f || capabilities.supportsManualFocus) {
                            onChange(settings.copy(afMode = mode))
                        }
                    }
                )
                if (settings.afMode != AfMode.MF) {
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
                }
                if (settings.afMode == AfMode.MF) {
                    ValueSlider(
                        label = "FOCUS DISTANCE",
                        valueText = ExposureFormat.focusMeters(settings.focusDiopters),
                        value = settings.focusDiopters,
                        valueRange = 0f..capabilities.minimumFocusDiopters.coerceAtLeast(0f),
                        enabled = capabilities.minimumFocusDiopters > 0f,
                        onValueChange = { onChange(settings.copy(focusDiopters = it)) }
                    )
                    Text(
                        text = "Enable PEAK in TOOLS to highlight in-focus edges.",
                        color = LumicamColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    Text(
                        text = when (settings.afArea) {
                            AfArea.TRACK ->
                                "Tap a subject to lock it once; the AF array then follows it. Continuous AF keeps focus."
                            AfArea.WIDE ->
                                "Full-frame AF area centred on the metering point."
                            AfArea.ZONE ->
                                "AF zone around the metering point, using the AF POINTS pattern above."
                            AfArea.SPOT ->
                                "Single precise AF spot at the metering point."
                        },
                        color = LumicamColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoExtrasContent(
    settings: PhotoCaptureSettings,
    capabilities: DeviceCapabilities,
    rawSupported: Boolean,
    onChange: (PhotoCaptureSettings) -> Unit
) {
    SectionTitle("FRAME")
    SegmentedControl(
        options = CaptureAspect.values().map { it.label },
        selectedIndex = CaptureAspect.values().indexOf(settings.aspect),
        onSelect = { onChange(settings.copy(aspect = CaptureAspect.values()[it])) }
    )
    Text(
        text = "1:1 captures 4:3 and center-crops. Focal length: ${capabilities.focalLengths.firstOrNull()?.let { "%.0fmm".format(it) } ?: "reported by device"}.",
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 4.dp)
    )

    SectionTitle("RESOLUTION")
    SegmentedControl(
        options = PhotoResolution.values().map { it.label },
        selectedIndex = PhotoResolution.values().indexOf(settings.resolution),
        onSelect = { onChange(settings.copy(resolution = PhotoResolution.values()[it])) }
    )

    SectionTitle("CAPTURE FORMAT")
    ToggleRow(
        label = "RAW / DNG",
        description = if (rawSupported) "Camera2 RAW_SENSOR via DngCreator" else "Unavailable: camera does not advertise RAW",
        checked = settings.rawEnabled,
        enabled = rawSupported,
        onCheckedChange = { onChange(settings.copy(rawEnabled = it, rawJpeg = if (it) settings.rawJpeg else false)) }
    )
    ToggleRow(
        label = "RAW + JPEG",
        description = "Writes DNG and JPEG in one capture",
        checked = settings.rawJpeg,
        enabled = settings.rawEnabled,
        onCheckedChange = { onChange(settings.copy(rawJpeg = it)) }
    )
    ToggleRow(
        label = "HDR",
        description = "3-frame bracket and merge",
        checked = settings.hdrEnabled,
        onCheckedChange = { onChange(settings.copy(hdrEnabled = it)) }
    )
    ToggleRow(
        label = "NIGHT",
        description = "Single-frame low-light processing",
        checked = settings.nightEnabled,
        onCheckedChange = { onChange(settings.copy(nightEnabled = it)) }
    )
    ToggleRow(
        label = "WATERMARK",
        description = "Device and time capsule on JPEG",
        checked = settings.watermarkEnabled,
        onCheckedChange = { onChange(settings.copy(watermarkEnabled = it)) }
    )

    SectionTitle("TIMER")
    SegmentedControl(
        options = listOf("OFF", "3s", "5s", "10s"),
        selectedIndex = listOf(0, 3, 5, 10).indexOf(settings.timerSeconds).coerceAtLeast(0),
        onSelect = { onChange(settings.copy(timerSeconds = listOf(0, 3, 5, 10)[it])) }
    )

    SectionTitle("JPEG QUALITY")
    ValueSlider(
        label = "QUALITY",
        valueText = "${settings.jpegQuality}%",
        value = settings.jpegQuality.toFloat(),
        valueRange = 70f..100f,
        onValueChange = { onChange(settings.copy(jpegQuality = it.toInt())) }
    )
}
