package com.lumicam.ui.color

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.gallery.core.MediaScanner
import com.lumicam.gallery.data.MediaType
import com.lumicam.processing.color.ColorGradeSettings
import com.lumicam.processing.color.ColorGradingEngine
import com.lumicam.processing.color.ColorProfile
import com.lumicam.processing.color.LutEntry
import com.lumicam.processing.color.LutRepository
import com.lumicam.processing.filters.BuiltInLuts
import com.lumicam.processing.filters.CubeLut
import com.lumicam.ui.components.SectionTitle
import com.lumicam.ui.components.SegmentedControl
import com.lumicam.ui.components.TechLabel
import com.lumicam.ui.components.TechValue
import com.lumicam.ui.components.ValueSlider
import com.lumicam.ui.components.formatBytes
import com.lumicam.ui.theme.LumicamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

private const val EDITOR_MAX_DIMENSION = 2048

/** The live preview is graded from a downscaled copy so sliders stay responsive. */
private const val PREVIEW_MAX_DIMENSION = 1280

@Composable
fun ColorScreen(
    onApplyToCamera: (ColorGradeSettings) -> Unit,
    onOpenCamera: () -> Unit,
    initialUri: Uri? = null,
    initialName: String? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lutRepository = remember { LutRepository(context.applicationContext) }

    // One background thread serialises grading: no pile-up of concurrent passes
    // while the user drags a slider.
    val gradeExecutor = remember { Executors.newSingleThreadExecutor() }
    // Every render bumps the token; stale results are dropped and recycled
    // before they can touch the Compose preview.
    val renderToken = remember { AtomicInteger(0) }

    var source by remember { mutableStateOf<Bitmap?>(null) }        // full-res for saving
    var working by remember { mutableStateOf<Bitmap?>(null) }       // downscaled for preview
    var preview by remember { mutableStateOf<Bitmap?>(null) }       // graded preview
    var sourceName by remember { mutableStateOf("No image") }
    var grade by remember { mutableStateOf(ColorGradeSettings()) }
    var luts by remember { mutableStateOf<List<LutEntry>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var autoLoaded by remember { mutableStateOf(false) }

    fun refreshLuts() {
        luts = lutRepository.list()
    }

    fun loadBitmapFromUri(uri: Uri) {
        busy = true
        renderToken.incrementAndGet() // invalidate any in-flight render
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                decodeSampledFromUri(context, uri, EDITOR_MAX_DIMENSION)
            }
            busy = false
            if (decoded != null) {
                source = decoded
                working = withContext(Dispatchers.Default) { makeWorking(decoded) }
                preview = working
                sourceName = initialName
                    ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { name -> name.any { it.isLetter() } }
                    ?: "Image"
            } else {
                Toast.makeText(context, "Could not decode image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun renderPreview() {
        val src = working ?: return
        val snapshot = grade
        val token = renderToken.incrementAndGet()
        gradeExecutor.execute {
            val graded = runCatching { ColorGradingEngine.apply(src, snapshot) }.getOrNull()
                ?: return@execute
            scope.launch(Dispatchers.Main) {
                if (renderToken.get() != token) {
                    // A newer render superseded this one. Never hand a stale
                    // bitmap to Compose; recycle it before dropping it.
                    if (graded !== src) graded.recycle()
                    return@launch
                }
                // Do not recycle the previously displayed bitmap: Compose may
                // still be drawing it. GC will reclaim it once unreferenced.
                preview = graded
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) loadBitmapFromUri(uri)
    }
    val lutPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val result = lutRepository.importFromUri(uri)
                busy = false
                result.onSuccess {
                    refreshLuts()
                    Toast.makeText(context, "LUT imported: ${it.name}", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "LUT import failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Stop the worker; in-flight work is dropped by the token guard.
            renderToken.incrementAndGet()
            gradeExecutor.shutdownNow()
        }
    }

    LaunchedEffect(Unit) {
        refreshLuts()
        if (initialUri != null) {
            loadBitmapFromUri(initialUri)
        } else if (!autoLoaded) {
            autoLoaded = true
            val latest = withContext(Dispatchers.IO) {
                runCatching {
                    val scanner = MediaScanner(context.contentResolver)
                    scanner.scanMedia(MediaType.PHOTO).firstOrNull()
                }.getOrNull()
            }
            if (latest != null) {
                loadBitmapFromUri(latest.uri)
                sourceName = latest.name
            }
        }
    }

    // Debounced render: rapid slider moves only grade once the user pauses.
    LaunchedEffect(grade, working) {
        if (working == null) return@LaunchedEffect
        delay(160)
        renderPreview()
    }

    fun selectLut(entry: LutEntry) {
        scope.launch {
            val loaded = lutRepository.load(entry)
            if (loaded != null) {
                grade = grade.copy(lut = loaded, lutName = entry.name)
            } else {
                Toast.makeText(context, "LUT could not be parsed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun selectBuiltIn(name: String) {
        val lut = BuiltInLuts.find(name)
        if (lut != null) {
            grade = grade.copy(lut = lut, lutName = lut.name)
        }
    }

    fun loadAppleLog() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open("luts/Apple_Log2_Restore.cube").use { input ->
                        CubeLut.parse("Apple Log 2 Restore", input)
                    }
                }.getOrNull()
            }
            if (loaded != null) {
                grade = grade.copy(lut = loaded, lutName = "Apple Log 2 Restore")
            } else {
                Toast.makeText(context, "Apple Log LUT asset unavailable", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun saveGraded() {
        val src = source ?: return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val graded = ColorGradingEngine.apply(src, grade)
                    val out = File(context.getExternalFilesDir(null), "graded_temp.jpg")
                    FileOutputStream(out).use { stream ->
                        graded.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                    }
                    if (graded !== src) graded.recycle()
                    val name = "IMG_GRADED_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(System.currentTimeMillis())}.jpg"
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LUMICAM")
                    }
                    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    val uri = context.contentResolver.insert(collection, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            out.inputStream().use { it.copyTo(stream) }
                        }
                    }
                    out.delete()
                    uri to name
                }
            }
            busy = false
            result.onSuccess { (uri, name) ->
                if (uri != null) {
                    Toast.makeText(context, "Saved: $name", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Save failed", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumicamColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Text(
                    text = "‹ BACK",
                    color = LumicamColors.Amber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onBack() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = "EDIT",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f)
            )
            TechValue(if (busy) "WORKING…" else sourceName, color = LumicamColors.TextSecondary)
        }
        Spacer(modifier = Modifier.height(8.dp))

        val shown = preview
        if (shown != null) {
            Image(
                bitmap = shown.asImageBitmap(),
                contentDescription = "Graded preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black)
                    .border(1.dp, LumicamColors.Line, RoundedCornerShape(6.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF121215))
                    .border(1.dp, LumicamColors.Line, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("No image loaded", color = LumicamColors.TextDim, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("IMPORT IMAGE", LumicamColors.Amber, LumicamColors.AmberOn, Modifier.weight(1f)) {
                picker.launch("image/*")
            }
            ActionButton("SAVE", Color(0xFF1A1A1E), Color.White, Modifier.weight(1f), enabled = source != null && !busy) {
                saveGraded()
            }
            ActionButton("TO CAMERA", Color(0xFF1A1A1E), Color.White, Modifier.weight(1f)) {
                onApplyToCamera(grade)
                onOpenCamera()
                Toast.makeText(context, "Grade will apply to next capture", Toast.LENGTH_SHORT).show()
            }
        }

        SectionTitle("ADJUST")
        GradeSlider("EXPOSURE", "%.1f EV".format(grade.exposureEv), grade.exposureEv, -2f..2f) { grade = grade.copy(exposureEv = it) }
        GradeSlider("CONTRAST", "${grade.contrast.toInt()}", grade.contrast, -100f..100f) { grade = grade.copy(contrast = it) }
        GradeSlider("SATURATION", "${grade.saturation.toInt()}", grade.saturation, -100f..100f) { grade = grade.copy(saturation = it) }
        GradeSlider("TEMPERATURE", "${grade.temperature.toInt()}", grade.temperature, -100f..100f) { grade = grade.copy(temperature = it) }
        GradeSlider("TINT", "${grade.tint.toInt()}", grade.tint, -100f..100f) { grade = grade.copy(tint = it) }
        GradeSlider("HIGHLIGHTS", "${grade.highlights.toInt()}", grade.highlights, -100f..100f) { grade = grade.copy(highlights = it) }
        GradeSlider("SHADOWS", "${grade.shadows.toInt()}", grade.shadows, -100f..100f) { grade = grade.copy(shadows = it) }
        GradeSlider("SHARPNESS", "${grade.sharpness.toInt()}", grade.sharpness, 0f..100f) { grade = grade.copy(sharpness = it) }
        GradeSlider("GRAIN", "${grade.grain.toInt()}", grade.grain, 0f..100f) { grade = grade.copy(grain = it) }

        SectionTitle("PROFILE")
        SegmentedControl(
            options = ColorProfile.values().map { it.label },
            selectedIndex = ColorProfile.values().indexOf(grade.profile),
            onSelect = { grade = grade.copy(profile = ColorProfile.values()[it]) }
        )
        Text(
            text = grade.profile.description,
            color = LumicamColors.TextDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(top = 4.dp)
        )

        SectionTitle("CINEMATIC BUILT-IN LUTS")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BuiltInLuts.all.forEach { lut ->
                val selected = grade.lutName == lut.name
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (selected) Color(0xFF2A2000) else Color(0xFF1A1A1E))
                        .border(1.dp, if (selected) LumicamColors.Amber else LumicamColors.Line, RoundedCornerShape(5.dp))
                        .clickable { selectBuiltIn(lut.name) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = lut.name,
                        color = if (selected) LumicamColors.Amber else Color.White,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        SectionTitle("LUT LIBRARY")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("IMPORT .CUBE", LumicamColors.Amber, LumicamColors.AmberOn, Modifier.weight(1f)) {
                lutPicker.launch(arrayOf("*/*"))
            }
            ActionButton("APPLE LOG 2", Color(0xFF1A1A1E), Color.White, Modifier.weight(1f)) {
                loadAppleLog()
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (grade.lut != null || grade.lutName != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TechLabel("ACTIVE: ${grade.lutName ?: grade.lut?.name ?: ""}", color = LumicamColors.Amber, modifier = Modifier.weight(1f))
                Text(
                    text = "CLEAR",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF1A1A1E))
                        .clickable { grade = grade.copy(lut = null, lutName = null) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        if (luts.isEmpty()) {
            Text(
                text = "No imported LUTs yet.",
                color = LumicamColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            luts.forEach { entry ->
                val selected = grade.lutName == entry.name
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) Color(0xFF2A2000) else Color(0xFF121215))
                        .border(1.dp, if (selected) LumicamColors.Amber else LumicamColors.Line, RoundedCornerShape(6.dp))
                        .clickable { selectLut(entry) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.name, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text(formatBytes(entry.sizeBytes), color = LumicamColors.TextDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    Text(
                        text = "DEL",
                        color = LumicamColors.Red,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                if (lutRepository.delete(entry)) {
                                    if (grade.lutName == entry.name) grade = grade.copy(lut = null, lutName = null)
                                    refreshLuts()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (grade.lut != null) {
            Spacer(modifier = Modifier.height(6.dp))
            GradeSlider("LUT INTENSITY", "${(grade.lutIntensity * 100).toInt()}%", grade.lutIntensity, 0f..1f) {
                grade = grade.copy(lutIntensity = it)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Reset",
            color = LumicamColors.Amber,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable { grade = ColorGradeSettings() }
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
        Text(
            text = "Preview is graded from a ${PREVIEW_MAX_DIMENSION}px copy for speed; SAVE renders the full ${EDITOR_MAX_DIMENSION}px image. Grade-to-camera applies to captured JPEGs, not recorded video.",
            color = LumicamColors.TextDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/** Downscaled working copy used for the live preview. Never returns [src] itself. */
private fun makeWorking(src: Bitmap): Bitmap {
    val maxDim = max(src.width, src.height)
    if (maxDim <= PREVIEW_MAX_DIMENSION) {
        return src.copy(Bitmap.Config.ARGB_8888, false) ?: src
    }
    val scale = PREVIEW_MAX_DIMENSION / maxDim.toFloat()
    val w = (src.width * scale).toInt().coerceAtLeast(1)
    val h = (src.height * scale).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(src, w, h, true)
}

@Composable
private fun GradeSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    ValueSlider(label = label, valueText = valueText, value = value, valueRange = range, onValueChange = onValueChange)
}

@Composable
private fun ActionButton(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) background else Color(0xFF1A1A1E))
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) foreground else LumicamColors.TextDim,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

private fun decodeSampledFromUri(context: android.content.Context, uri: Uri, maxDimension: Int): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    // NOTE: in bounds mode decodeStream returns null by design; do not Elvis its result.
    val boundsStream = resolver.openInputStream(uri) ?: return null
    boundsStream.use { input -> BitmapFactory.decodeStream(input, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDimension) sample *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decodedStream = resolver.openInputStream(uri) ?: return null
    val decoded = decodedStream.use { input -> BitmapFactory.decodeStream(input, null, options) }
        ?: return null
    val degrees = try {
        resolver.openInputStream(uri)?.use { input ->
            when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    } catch (_: Exception) {
        0f
    }
    if (degrees == 0f) return decoded
    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(degrees) }, true)
    decoded.recycle()
    return rotated
}
