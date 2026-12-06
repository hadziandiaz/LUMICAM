package com.lumicam.ui.photo

import android.net.Uri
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
import androidx.compose.material.icons.filled.PhotoLibrary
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
import com.lumicam.ui.components.AfOverlay
import com.lumicam.ui.components.ProPanel
import com.lumicam.ui.components.SectionTitle
import com.lumicam.ui.components.SegmentedControl
import com.lumicam.ui.components.TechLabel
import com.lumicam.ui.components.TechValue
import com.lumicam.ui.components.ToggleRow
import com.lumicam.ui.components.ValueSlider
import com.lumicam.ui.theme.LumicamColors

@Composable
fun PhotoScreen(onOpenGallery: () -> Unit, captureGrade: ColorGradeSettings? = null) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { CameraManager(context.applicationContext) }

    var settings by remember { mutableStateOf(PhotoCaptureSettings()) }
    var telemetry by remember { mutableStateOf(CameraTelemetry()) }
    var capabilities by remember { mutableStateOf(DeviceCapabilities()) }
    var focusX by remember { mutableStateOf(0.5f) }
    var focusY by remember { mutableStateOf(0.45f) }
    var showPanel by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var showGuides by remember { mutableStateOf(false) }
    var showAfPoints by remember { mutableStateOf(true) }
    var maxZoom by remember { mutableStateOf(1f) }
    var minZoom by remember { mutableStateOf(1f) }
    var zoom by remember { mutableStateOf(1f) }
    var lastPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var countdown by remember { mutableStateOf<Int?>(null) }
    var rawSupported by remember { mutableStateOf(false) }

    DisposableEffect(cameraManager) {
        onDispose { cameraManager.shutdown() }
    }

    fun applySettings(next: PhotoCaptureSettings) {
        settings = next
        cameraManager.updatePhotoSettings(next)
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

    // Manual exposure feedback: offset vs the last auto-metered exposure.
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

        // Tap-to-focus surface + AF overlay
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

        // Top technical bar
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
                }
                val isoText = telemetry.iso?.let { "ISO $it" }
                    ?: if (settings.isManualExposure) "ISO ${settings.iso}" else "ISO AUTO"
                val shutterText = telemetry.exposureNs?.let { ExposureFormat.shutterLabel(it) }
                    ?: if (settings.mode == PhotoMode.M || settings.mode == PhotoMode.S) {
                        ExposureFormat.shutterLabel(settings.shutterNs)
                    } else {
                        "1/60"
                    }
                Text(
                    text = "$isoText  $shutterText  ${settings.aspect.label}",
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

        // Monitoring toggles (top-left below bar)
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

        if (showPanel) {
            ProPanel(
                title = "PHOTO SETTINGS",
                onClose = { showPanel = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 170.dp)
            ) {
                PhotoSettingsContent(
                    settings = settings,
                    capabilities = capabilities,
                    rawSupported = rawSupported,
                    telemetryIso = telemetry.iso,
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

        // Zoom presets (hidden while the settings panel is open)
        if (!showPanel) Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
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
                            text = "%.1fx".format(preset).removeSuffix(".0").let {
                                if (it.endsWith("x") && preset == preset.toInt().toFloat()) "${preset.toInt()}x" else it
                            },
                            color = if (selected) LumicamColors.AmberOn else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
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
                // Gallery thumb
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

                // Shutter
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

@Composable
private fun PhotoSettingsContent(
    settings: PhotoCaptureSettings,
    capabilities: DeviceCapabilities,
    rawSupported: Boolean,
    telemetryIso: Int?,
    onChange: (PhotoCaptureSettings) -> Unit
) {
    val manualIso = settings.mode == PhotoMode.M
    val manualShutter = settings.mode == PhotoMode.M || settings.mode == PhotoMode.S

    SectionTitle("EXPOSURE")
    ValueSlider(
        label = "ISO",
        valueText = if (settings.mode == PhotoMode.S) {
            "AUTO ${telemetryIso ?: settings.iso}"
        } else if (manualIso) {
            settings.iso.toString()
        } else {
            "AUTO"
        },
        value = settings.iso.toFloat(),
        valueRange = capabilities.isoRange.first.toFloat()..capabilities.isoRange.last.toFloat(),
        enabled = manualIso,
        onValueChange = { onChange(settings.copy(iso = it.toInt())) }
    )
    Text(
        text = "ISO range ${capabilities.isoRange.first}–${capabilities.isoRange.last}",
        color = LumicamColors.TextDim,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace
    )

    val shutterOptions = ExposureFormat.shutterPresetsNs
    val shutterIndex = shutterOptions.indexOfFirst { it == settings.shutterNs }
        .takeIf { it >= 0 } ?: shutterOptions.indexOfLast { it <= settings.shutterNs }.coerceAtLeast(0)
    TechLabel("SHUTTER", modifier = Modifier.padding(top = 8.dp))
    SegmentedControl(
        options = shutterOptions.map { ExposureFormat.shutterLabel(it) },
        selectedIndex = shutterIndex,
        enabled = manualShutter,
        onSelect = { index -> onChange(settings.copy(shutterNs = shutterOptions[index])) }
    )

    val evRange = capabilities.evIndexRange
    val evValue = settings.evSteps.toFloat()
    ValueSlider(
        label = "EXPOSURE COMP",
        valueText = ExposureFormat.evLabel(capabilities.evStep.takeIf { it > 0f } ?: (1f / 6f), settings.evSteps),
        value = evValue,
        valueRange = evRange.first.toFloat()..evRange.last.toFloat(),
        enabled = evRange.last > evRange.first,
        onValueChange = { onChange(settings.copy(evSteps = it.toInt())) }
    )
    if (capabilities.evStep > 0f && evRange.last > evRange.first) {
        TechValue(
            "%.1f EV".format(capabilities.evStep * settings.evSteps),
            color = LumicamColors.TextDim
        )
    }

    SectionTitle("WHITE BALANCE")
    val wbLabels = listOf("AUTO", "TUNGSTEN", "FLUORO", "DAYLIGHT", "CLOUDY", "SHADE")
    SegmentedControl(
        options = wbLabels,
        selectedIndex = WhiteBalanceMode.values().indexOf(settings.whiteBalance),
        onSelect = { index -> onChange(settings.copy(whiteBalance = WhiteBalanceMode.values()[index])) }
    )

    SectionTitle("FOCUS")
    SegmentedControl(
        options = AfMode.values().map { it.label },
        selectedIndex = AfMode.values().indexOf(settings.afMode),
        onSelect = { index ->
            val mode = AfMode.values()[index]
            if (mode == AfMode.MF && !capabilities.supportsManualFocus && capabilities.minimumFocusDiopters <= 0f) {
                // Leave selection unchanged; control is unsupported on this device.
            } else {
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
            text = "Manual focus range 0–${"%.2f".format(capabilities.minimumFocusDiopters)} diopters",
            color = LumicamColors.TextDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    } else {
        Text(
            text = "Tap the viewfinder to focus. AF points show the active region.",
            color = LumicamColors.TextDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    SectionTitle("IMAGE")
    TechLabel("ASPECT")
    SegmentedControl(
        options = CaptureAspect.values().map { it.label },
        selectedIndex = CaptureAspect.values().indexOf(settings.aspect),
        onSelect = { index -> onChange(settings.copy(aspect = CaptureAspect.values()[index])) }
    )
    Spacer(modifier = Modifier.height(6.dp))
    TechLabel("RESOLUTION")
    SegmentedControl(
        options = PhotoResolution.values().map { it.label },
        selectedIndex = PhotoResolution.values().indexOf(settings.resolution),
        onSelect = { index -> onChange(settings.copy(resolution = PhotoResolution.values()[index])) }
    )
    Spacer(modifier = Modifier.height(6.dp))
    TechLabel("FLASH")
    SegmentedControl(
        options = FlashSetting.values().map { it.label },
        selectedIndex = FlashSetting.values().indexOf(settings.flash),
        enabled = capabilities.hasFlash,
        onSelect = { index -> onChange(settings.copy(flash = FlashSetting.values()[index])) }
    )
    if (!capabilities.hasFlash) {
        Text(
            text = "Flash unavailable on the active camera.",
            color = LumicamColors.TextDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    SectionTitle("CAPTURE")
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
        onSelect = { index -> onChange(settings.copy(timerSeconds = listOf(0, 3, 5, 10)[index])) }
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
