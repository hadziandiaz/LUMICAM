package com.lumicam.ui.photo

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
import androidx.compose.material.icons.filled.PhotoLibrary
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
import coil.compose.AsyncImage
import com.lumicam.camera.core.CameraManager
import com.lumicam.camera.engine.AfMode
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
import com.lumicam.ui.color.LutSheetContent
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
import com.lumicam.ui.components.ValueSlider
import com.lumicam.ui.theme.LumicamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class StripParam { ISO, SHUTTER, EV, WB, FOCUS, FRAME }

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
    var showLut by remember { mutableStateOf(false) }
    var selectedParam by remember { mutableStateOf<StripParam?>(null) }
    var showGrid by remember { mutableStateOf(true) }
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

    // LUT state (camera-level: preview thumbnail + applied to captured JPEG)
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

    fun applyLutEnabled(enabled: Boolean) {
        lutEnabled = enabled
        cameraManager.setCubeLut(if (enabled) loadedLut else null)
        cameraManager.setLutAmount(lutIntensity)
        cameraManager.setLutPreviewEnabled(enabled)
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
            .background(Color.Black)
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
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = settings.mode.label,
                        color = LumicamColors.Amber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = afText,
                        color = afColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                    if (settings.rawEnabled) {
                        Spacer(modifier = Modifier.width(8.dp))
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
                val focal = capabilities.focalLengths.firstOrNull()
                val focalText = focal?.let { "%.0fmm".format(it) } ?: ""
                Text(
                    text = listOf(isoText, shutterText, settings.aspect.label, focalText)
                        .filter { it.isNotEmpty() }.joinToString("  "),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            TechChip(
                text = settings.flash.label,
                selected = settings.flash != FlashSetting.OFF,
                enabled = capabilities.hasFlash || settings.flash == FlashSetting.OFF,
                onClick = {
                    val next = when (settings.flash) {
                        FlashSetting.OFF -> FlashSetting.AUTO
                        FlashSetting.AUTO -> FlashSetting.ON
                        FlashSetting.ON -> if (capabilities.hasFlash) FlashSetting.TORCH else FlashSetting.OFF
                        FlashSetting.TORCH -> FlashSetting.OFF
                    }
                    applySettings(settings.copy(flash = next))
                }
            )
            Spacer(modifier = Modifier.width(6.dp))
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

        // Monitoring + view options (left)
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TechChip("GRID", showGrid) { showGrid = !showGrid }
            TechChip("GUIDE", showGuides) { showGuides = !showGuides }
            TechChip("AF PTS", showAfPoints) { showAfPoints = !showAfPoints }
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

        // View options (right): histogram, peaking, LUT
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 10.dp, top = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TechChip("HIST", histEnabled) { histEnabled = !histEnabled }
            TechChip("PEAK", peakEnabled) { peakEnabled = !peakEnabled }
            TechChip(
                text = if (lutEnabled && activeLutName != null) "LOOK ON" else "LOOK",
                selected = lutEnabled || showLut,
                onClick = {
                    showLut = !showLut
                    if (showLut) selectedParam = null
                }
            )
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
                title = "CAPTURE SETTINGS",
                onClose = { showPanel = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 210.dp)
            ) {
                PhotoExtrasContent(
                    settings = settings,
                    capabilities = capabilities,
                    rawSupported = rawSupported,
                    onChange = { applySettings(it) }
                )
            }
        }

        if (showLut) {
            ProPanel(
                title = "CAMERA LUT",
                onClose = { showLut = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 210.dp)
            ) {
                LutSheetContent(
                    entries = lutEntries,
                    favorites = lutFavorites,
                    activeName = activeLutName,
                    intensity = lutIntensity,
                    enabled = lutEnabled,
                    previewBitmap = lutPreviewBitmap,
                    note = "Applied to captured JPEGs",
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
                    onToggleFavorite = { name ->
                        lutFavorites = lutRepository.toggleFavorite(name)
                    },
                    onImport = { lutImporter.launch(arrayOf("*/*")) }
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

        // Bottom: adjustment area + manual strip + mode + shutter
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val param = selectedParam
            if (param != null) {
                PhotoAdjustment(
                    param = param,
                    settings = settings,
                    capabilities = capabilities,
                    telemetryIso = telemetry.iso,
                    onChange = { applySettings(it) },
                    onClose = { selectedParam = null }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                ) { selectedParam = if (selectedParam == StripParam.ISO) null else StripParam.ISO }

                StripCell(
                    label = "SHUTTER",
                    value = if (settings.mode == PhotoMode.AUTO || settings.mode == PhotoMode.P) {
                        "AUTO"
                    } else {
                        ExposureFormat.shutterLabel(settings.shutterNs)
                    },
                    selected = selectedParam == StripParam.SHUTTER,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = if (selectedParam == StripParam.SHUTTER) null else StripParam.SHUTTER }

                StripCell(
                    label = "EV",
                    value = "%+.1f".format(
                        (capabilities.evStep.takeIf { it > 0f } ?: (1f / 6f)) * settings.evSteps
                    ),
                    selected = selectedParam == StripParam.EV,
                    enabled = capabilities.evIndexRange.last > capabilities.evIndexRange.first,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = if (selectedParam == StripParam.EV) null else StripParam.EV }

                StripCell(
                    label = "WB",
                    value = wbShort(settings.whiteBalance),
                    selected = selectedParam == StripParam.WB,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = if (selectedParam == StripParam.WB) null else StripParam.WB }

                StripCell(
                    label = "FOCUS",
                    value = if (settings.afMode == AfMode.MF) {
                        ExposureFormat.focusMeters(settings.focusDiopters)
                    } else {
                        settings.afMode.label
                    },
                    selected = selectedParam == StripParam.FOCUS,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = if (selectedParam == StripParam.FOCUS) null else StripParam.FOCUS }

                StripCell(
                    label = "FRAME",
                    value = settings.aspect.label,
                    selected = selectedParam == StripParam.FRAME,
                    modifier = Modifier.weight(1f)
                ) { selectedParam = if (selectedParam == StripParam.FRAME) null else StripParam.FRAME }
            }

            Spacer(modifier = Modifier.height(6.dp))
            SegmentedControl(
                options = PhotoMode.values().map { it.label },
                selectedIndex = PhotoMode.values().indexOf(settings.mode),
                onSelect = { index ->
                    applySettings(settings.copy(mode = PhotoMode.values()[index]))
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF121215))
                        .border(1.dp, LumicamColors.LineStrong, RoundedCornerShape(6.dp))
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
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(3.dp, Color.White, CircleShape)
                        .padding(4.dp)
                        .clickable { cameraManager.takePicture() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(LumicamColors.Amber)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TechChip("MENU", showPanel) { showPanel = !showPanel }
                    Spacer(modifier = Modifier.height(6.dp))
                    TechValue(settings.aspect.label)
                }
            }
            if (settings.mode == PhotoMode.S) {
                Text(
                    text = "S uses the last metered ISO (${telemetry.iso?.toString() ?: settings.iso.toString()}).",
                    color = LumicamColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (settings.hdrEnabled) {
                Text(
                    text = "HDR: 3-frame bracket (−2 / 0 / +2 EV).",
                    color = LumicamColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (settings.nightEnabled) {
                Text(
                    text = "Night is single-frame processing (no multi-frame stack).",
                    color = LumicamColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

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
                        text = "Enable PEAK to highlight in-focus edges.",
                        color = LumicamColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    Text(
                        text = "Tap the viewfinder to move the active focus region.",
                        color = LumicamColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            StripParam.FRAME -> {
                SegmentedControl(
                    options = CaptureAspect.values().map { it.label },
                    selectedIndex = CaptureAspect.values().indexOf(settings.aspect),
                    onSelect = { onChange(settings.copy(aspect = CaptureAspect.values()[it])) }
                )
                Text(
                    text = "Focal length ${capabilities.focalLengths.firstOrNull()?.let { "%.0fmm".format(it) } ?: "reported by device"}. 1:1 captures 4:3 and center-crops.",
                    color = LumicamColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 4.dp)
                )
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

@Composable
private fun TechChip(
    text: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) LumicamColors.Amber else Color(0xFF121215))
            .border(1.dp, if (selected) LumicamColors.Amber else LumicamColors.LineStrong, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = when {
                !enabled -> LumicamColors.TextDim
                selected -> LumicamColors.AmberOn
                else -> Color.White
            },
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
    }
}
