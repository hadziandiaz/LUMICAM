package com.lumicam.camera.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.media.ExifInterface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.camera.raw.Camera2RawCaptureManager
import com.lumicam.camera.video.VideoFrameRate
import com.lumicam.camera.video.VideoResolution
import com.lumicam.processing.advanced.AIEnhancementProcessor
import com.lumicam.processing.advanced.AIEnhancementSettings
import com.lumicam.processing.advanced.NightModeProcessor
import com.lumicam.processing.advanced.NightModeSettings
import com.lumicam.processing.advanced.SmoothCamBokehStyle
import com.lumicam.processing.advanced.SmoothCamCinematic
import com.lumicam.processing.advanced.SmoothCamGlassMode
import com.lumicam.processing.advanced.SmoothCamWatermark
import com.lumicam.processing.advanced.SmoothCamWatermarkConfig
import com.lumicam.processing.filters.CubeLut
import com.lumicam.processing.filters.FilterEngine
import com.lumicam.processing.filters.FilterLibrary
import com.lumicam.processing.filters.FilterPreset
import com.lumicam.processing.filters.SmoothCamFilter
import com.lumicam.processing.filters.SmoothCamFilters
import com.lumicam.processing.stabilization.SmoothCamSoftEis
import com.lumicam.processing.stabilization.StabilizationMode
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@OptIn(ExperimentalCamera2Interop::class)
class CameraManager(private val context: Context) {

    companion object {
        private const val TAG = "LUMICAM_CAMERA"
    }

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var camera: Camera? = null
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainExecutor = ContextCompat.getMainExecutor(context)

    private var onPhotoSaved: ((Uri, String) -> Unit)? = null
    private var onPhotoError: ((String) -> Unit)? = null
    private var onCameraReady: (() -> Unit)? = null
    private var onVideoSaved: ((Uri, String) -> Unit)? = null
    private var onVideoError: ((String) -> Unit)? = null
    private var onRawSaved: ((Uri, String) -> Unit)? = null
    private var onRawError: ((String) -> Unit)? = null
    private var lastLifecycleOwner: LifecycleOwner? = null
    private var lastPreviewView: PreviewView? = null

    private val filterEngine = FilterEngine()
    private val aiProcessor = AIEnhancementProcessor()
    private val nightModeProcessor = NightModeProcessor()
    private var filter: FilterPreset = FilterLibrary.NATURAL
    private var filterIntensity = 1.0f
    private var lut: IntArray? = null
    private var cubeLut: CubeLut? = null
    private var lutAmount = 1.0f
    private var smoothCamFilter = SmoothCamFilter.NONE
    private var fakeLog = false
    private var aiSettings = AIEnhancementSettings()
    private var stabilizationMode = StabilizationMode.OFF
    private var stabilizationStrength = 1.0f
    private val softEis = SmoothCamSoftEis(context.applicationContext)

    private var smoothCamMode = SmoothCamMode.PHOTO
    private var nightMode = false
    private var portraitMode = false
    private var cinematicMode = false
    private var fNumber = 2.0f
    private var edgeSoftness = SmoothCamCinematic.DEFAULT_EDGE_SOFTNESS
    private var bokehStyle = SmoothCamBokehStyle.NORMAL
    private var focusX = 0.5f
    private var focusY = 0.45f
    private var watermarkConfig = SmoothCamWatermarkConfig()

    private var currentRecording: Recording? = null
    private var isRecordingVideo = false
    private var videoResolution = VideoResolution.FHD_1080
    private var videoFrameRate = VideoFrameRate.FPS_30
    private var videoAudioEnabled = true

    private var proMode = false
    private var iso = 100
    private var exposureCompensation = 0
    private var whiteBalance = WhiteBalanceMode.AUTO
    private var isAutoFocus = true
    private var focusDistance = 0.0f

    fun initializeCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onReady: () -> Unit
    ) {
        lastLifecycleOwner = lifecycleOwner
        lastPreviewView = previewView
        softEis.setPreviewView(previewView)
        onCameraReady = onReady
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener(
            {
                cameraProvider = cameraProviderFuture.get()
                bindCameraPreview(lifecycleOwner, previewView)
                onReady()
            },
            mainExecutor
        )
    }

    private fun bindCameraPreview(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) {
        // CameraX requires the surface provider to be read on the main thread.
        val rotation = previewView.display?.rotation ?: Surface.ROTATION_0

        val previewBuilder = Preview.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
            .setTargetRotation(rotation)
        applyStabilization(previewBuilder)
        val preview = previewBuilder
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
        softEis.setFrontCamera(isFrontCameraActive())
        applySoftEis()

        val captureBuilder = ImageCapture.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
            .setTargetRotation(rotation)
        applyStabilization(captureBuilder)
        applyProCaptureRequestOptions(captureBuilder)
        val capture = captureBuilder.build()

        imageCapture = capture
        videoCapture = null

        try {
            cameraProvider?.unbindAll()
            camera = cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                capture
            )
            applyExposureCompensation()
        } catch (exc: Exception) {
            camera = null
            imageCapture = null
            onPhotoError?.invoke("Failed to bind camera: ${exc.message}")
        }
    }

    private fun rebindSamePhotoMode() {
        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        bindCameraPreview(owner, previewView)
    }

    private fun rebindVideoMode() {
        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        bindVideoMode(owner, previewView)
    }

    private fun bindVideoMode(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) {
        val rotation = previewView.display?.rotation ?: Surface.ROTATION_0

        val previewBuilder = Preview.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
            .setTargetRotation(rotation)
        applyStabilization(previewBuilder)
        val preview = previewBuilder
            .build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }
        softEis.setFrontCamera(isFrontCameraActive())
        applySoftEis()

        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    qualityFor(videoResolution),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
            )
            .build()

        val video = VideoCapture.withOutput(recorder)
        video.setTargetRotation(rotation)

        try {
            cameraProvider?.unbindAll()
            imageCapture = null
            videoCapture = video
            camera = cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                video
            )
            applyExposureCompensation()
            onCameraReady?.invoke()
        } catch (exc: Exception) {
            camera = null
            videoCapture = null
            onVideoError?.invoke("Failed to bind video camera: ${exc.message}")
            bindCameraPreview(lifecycleOwner, previewView)
        }
    }

    private fun applyStabilization(preview: Preview.Builder) {
        val mode = stabilizationCaptureRequestValue()
        Camera2Interop.Extender(preview)
            .setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, mode)
    }

    private fun applyStabilization(imageCapture: ImageCapture.Builder) {
        val mode = stabilizationCaptureRequestValue()
        Camera2Interop.Extender(imageCapture)
            .setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, mode)
    }

    private fun stabilizationCaptureRequestValue(): Int {
        return when (stabilizationMode) {
            StabilizationMode.OFF,
            StabilizationMode.SOFTWARE -> CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
            StabilizationMode.HARDWARE,
            StabilizationMode.HYBRID -> CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
        }
    }

    private fun applySoftEis() {
        val software = stabilizationMode == StabilizationMode.SOFTWARE ||
            stabilizationMode == StabilizationMode.HYBRID
        softEis.setStrength(stabilizationStrength)
        softEis.setStabilizationEnabled(software)
    }

    private fun applyProCaptureRequestOptions(capture: ImageCapture.Builder) {
        if (!proMode) return
        val extender = Camera2Interop.Extender(capture)
        extender.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
        extender.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode())
        if (isAutoFocus) {
            extender.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
        } else {
            extender.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            extender.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, if (focusDistance > 0f) 1f / focusDistance else 0f)
        }
    }

    private fun awbMode(): Int {
        return when (whiteBalance) {
            WhiteBalanceMode.AUTO -> CaptureRequest.CONTROL_AWB_MODE_AUTO
            WhiteBalanceMode.INCANDESCENT -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
            WhiteBalanceMode.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
            WhiteBalanceMode.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
            WhiteBalanceMode.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            WhiteBalanceMode.SHADE -> CaptureRequest.CONTROL_AWB_MODE_SHADE
        }
    }

    private fun applyExposureCompensation() {
        val state = camera?.cameraInfo?.exposureState ?: return
        if (!state.isExposureCompensationSupported) return
        val step = state.exposureCompensationStep.toFloat().coerceAtLeast(0.0001f)
        val steps = (exposureCompensation / 100f / step).toInt()
        camera?.cameraControl?.setExposureCompensationIndex(
            steps.coerceIn(state.exposureCompensationRange.lower, state.exposureCompensationRange.upper)
        )
    }

    fun switchCamera() {
        stopVideoRecording()
        cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        softEis.reset()
        softEis.setFrontCamera(isFrontCameraActive())
        bindCameraPreview(owner, previewView)
        onCameraReady?.invoke()
    }

    fun setZoom(ratio: Float) {
        val cam = camera ?: return
        val zoomState = cam.cameraInfo.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1.0f
        val maxZoom = zoomState?.maxZoomRatio ?: ratio.coerceAtLeast(1.0f)
        cam.cameraControl.setZoomRatio(ratio.coerceIn(minZoom, maxZoom))
    }

    fun getMaxZoomRatio(): Float {
        return camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1.0f
    }

    fun getMinZoomRatio(): Float {
        return camera?.cameraInfo?.zoomState?.value?.minZoomRatio ?: 1.0f
    }

    fun setFilter(filter: FilterPreset) {
        this.filter = filter
    }

    fun setFilterIntensity(intensity: Float) {
        filterIntensity = intensity.coerceIn(0f, 1f)
    }

    fun setLut(lut: IntArray?) {
        this.lut = lut
    }

    fun setCubeLut(lut: CubeLut?) {
        this.cubeLut = lut
    }

    fun setLutAmount(amount: Float) {
        lutAmount = amount.coerceIn(0f, 1f)
    }

    fun setSmoothCamFilter(filter: SmoothCamFilter) {
        smoothCamFilter = filter
    }

    fun setFakeLog(enabled: Boolean) {
        fakeLog = enabled
    }

    fun loadAppleLogRestoreLut() {
        cubeLut = try {
            context.assets.open("luts/Apple_Log2_Restore.cube").use { input ->
                CubeLut.parse("Apple Log 2 Restore", input)
            }
        } catch (exc: Exception) {
            Log.e(TAG, "Failed to load Apple_Log2_Restore.cube", exc)
            null
        }
    }

    fun setAiSettings(settings: AIEnhancementSettings) {
        aiSettings = settings
    }

    fun setSmoothCamMode(mode: SmoothCamMode) {
        smoothCamMode = mode
        nightMode = mode == SmoothCamMode.NIGHT
        portraitMode = mode == SmoothCamMode.PORTRAIT
        cinematicMode = mode == SmoothCamMode.CINEMATIC || portraitMode
        proMode = mode == SmoothCamMode.PRO || proMode
        if (mode == SmoothCamMode.PRO) rebindSamePhotoMode()
    }

    fun setNightMode(enabled: Boolean) { nightMode = enabled }
    fun setPortraitMode(enabled: Boolean) { portraitMode = enabled; cinematicMode = enabled || cinematicMode }
    fun setCinematicMode(enabled: Boolean) { cinematicMode = enabled }
    fun setFNumber(value: Float) { fNumber = value.coerceIn(SmoothCamCinematic.F_MIN, SmoothCamCinematic.F_MAX) }
    fun setEdgeSoftness(value: Float) { edgeSoftness = value.coerceIn(0f, 1f) }
    fun setBokehStyle(style: SmoothCamBokehStyle) { bokehStyle = style }
    fun setCinematicFocus(x: Float, y: Float) { focusX = x.coerceIn(0f, 1f); focusY = y.coerceIn(0f, 1f) }
    fun setWatermark(config: SmoothCamWatermarkConfig) { watermarkConfig = config }
    fun getSmoothCamMode(): SmoothCamMode = smoothCamMode

    fun setStabilizationMode(mode: StabilizationMode) {
        stabilizationMode = mode
        applySoftEis()
        if (videoCapture != null || isRecordingVideo) rebindVideoMode() else rebindSamePhotoMode()
    }

    fun setStabilizationStrength(strength: Float) {
        stabilizationStrength = strength.coerceIn(0f, 1f)
        softEis.setStrength(stabilizationStrength)
    }

    fun setHorizonMode(mode: Int) {
        softEis.setHorizonMode(mode)
    }

    fun getStabilizationStatus(): String = softEis.status()

    fun getMotionLevel(): Float = softEis.getMotionLevel()

    fun setProMode(enabled: Boolean) {
        proMode = enabled
        rebindSamePhotoMode()
    }

    fun setIso(iso: Int) {
        this.iso = iso.coerceIn(50, 3200)
        if (proMode) rebindSamePhotoMode()
    }

    fun setExposureCompensation(ev100: Int) {
        exposureCompensation = ev100.coerceIn(-200, 200)
        if (proMode) rebindSamePhotoMode() else applyExposureCompensation()
    }

    fun setWhiteBalance(mode: WhiteBalanceMode) {
        whiteBalance = mode
        if (proMode) rebindSamePhotoMode()
    }

    fun setAutoFocus(enabled: Boolean) {
        isAutoFocus = enabled
        if (proMode) rebindSamePhotoMode()
    }

    fun setFocusDistance(distance: Float) {
        focusDistance = distance.coerceAtLeast(0f)
        if (proMode && !isAutoFocus) rebindSamePhotoMode()
    }

    fun setVideoSettings(
        resolution: VideoResolution,
        frameRate: VideoFrameRate,
        audioEnabled: Boolean
    ) {
        videoResolution = resolution
        videoFrameRate = frameRate
        videoAudioEnabled = audioEnabled
        if (!isRecordingVideo) rebindVideoMode()
    }

    fun isRawSupported(): Boolean {
        val info = camera?.cameraInfo ?: return false
        return try {
            val cameraId = Camera2CameraInfo.from(info).cameraId
            val cameraService = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            val characteristics = cameraService.getCameraCharacteristics(cameraId)
            val capabilities = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
            capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)
        } catch (_: Exception) {
            false
        }
    }

    fun takeRawPicture() {
        if (!isRawSupported()) {
            onRawError?.invoke("This camera does not advertise RAW capability")
            return
        }

        val rawCameraId = try {
            Camera2CameraInfo.from(camera?.cameraInfo ?: return).cameraId
        } catch (_: Exception) {
            null
        }

        stopVideoRecording()
        cameraProvider?.unbindAll()
        imageCapture = null
        videoCapture = null
        camera = null

        val outputDir = File(context.getExternalFilesDir(null), "raw").apply { mkdirs() }
        val name = "IMG_RAW_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.dng"
        val outputFile = File(outputDir, name)

        Camera2RawCaptureManager(context).captureRawDng(
            outputFile = outputFile,
            onSuccess = { rawFile ->
                val published = publishRawToGallery(rawFile, name)
                rawFile.delete()
                mainExecutor.execute {
                    if (published != null) {
                        onRawSaved?.invoke(published, name)
                    } else {
                        onRawError?.invoke("RAW saved locally; gallery insert failed")
                    }
                    rebindSamePhotoMode()
                }
            },
            onError = { message ->
                mainExecutor.execute {
                    onRawError?.invoke(message)
                    rebindSamePhotoMode()
                }
            },
            cameraId = rawCameraId
        )
    }

    private fun publishRawToGallery(file: File, name: String): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/x-adobe-dng")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LUMICAM")
            }
            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            uri
        } catch (exc: Exception) {
            Log.e(TAG, "Failed to publish RAW DNG", exc)
            null
        }
    }

    fun takePicture() {
        val capture = imageCapture
        if (capture == null) {
            onPhotoError?.invoke("Camera is not ready yet")
            return
        }

        val name = "IMG_${
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        }.jpg"

        // CameraX writes to an app-owned file first. Some MIUI builds reject a
        // direct MediaStore output stream, so publishing is done separately.
        val tempFile = File(context.getExternalFilesDir(null), name)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()

        capture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val publishFile = try {
                        processCapturedFile(tempFile)
                    } catch (exc: Exception) {
                        Log.e(TAG, "Image processing failed; publishing original", exc)
                        tempFile
                    }

                    val publishedUri = publishPhotoToGallery(publishFile, name)

                    if (publishedUri != null) {
                        tempFile.delete()
                        if (publishFile != tempFile) publishFile.delete()
                    } else {
                        Log.e(TAG, "Photo kept at ${tempFile.absolutePath}")
                    }

                    mainExecutor.execute {
                        if (publishedUri != null) {
                            onPhotoSaved?.invoke(publishedUri, name)
                        } else {
                            onPhotoError?.invoke("Saved locally; gallery insert failed")
                        }
                    }
                }

                override fun onError(exc: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed", exc)
                    mainExecutor.execute {
                        onPhotoError?.invoke("Photo capture failed: ${exc.message}")
                    }
                }
            }
        )
    }

    private fun shouldProcessImage(): Boolean {
        return filter.id != FilterLibrary.NATURAL.id ||
            filterIntensity != 1.0f ||
            lut != null ||
            cubeLut != null ||
            smoothCamFilter != SmoothCamFilter.NONE ||
            fakeLog ||
            aiSettings.enabled ||
            nightMode ||
            portraitMode ||
            cinematicMode ||
            watermarkConfig.enabled
    }

    private fun processCapturedFile(source: File): File {
        if (!shouldProcessImage()) return source

        val original = BitmapFactory.decodeFile(source.absolutePath) ?: return source
        val rotated = rotateByExif(original, source)
        val width = rotated.width
        val height = rotated.height
        if (width <= 0 || height <= 0) return source

        val input = IntArray(width * height)
        rotated.getPixels(input, 0, width, 0, 0, width, height)

        var pixels = filterEngine.applyFilterToFrame(input, filter, filterIntensity)
        lut?.let { pixels = filterEngine.applyLutToFrame(pixels, it) }

        var result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)

        SmoothCamFilters.applyToBitmap(result, smoothCamFilter)
        if (fakeLog) SmoothCamFilters.applyFakeLog(result)
        cubeLut?.applyToBitmap(result, lutAmount)

        if (aiSettings.enabled) {
            result = aiProcessor.enhance(result, aiSettings)
        }

        if (nightMode) {
            result = nightModeProcessor.processNightMode(
                result,
                NightModeSettings(enabled = true, brightness = 0.8f, noiseReduction = 0.7f, colorBoost = 0.6f, shadowDetail = 0.8f)
            )
        }

        if (cinematicMode || portraitMode) {
            result = SmoothCamCinematic.applyPortrait(
                source = result,
                focusX = focusX,
                focusY = focusY,
                fNumber = fNumber,
                edgeSoftness = edgeSoftness,
                bokehStyle = bokehStyle
            )
        }

        if (watermarkConfig.enabled) {
            result = SmoothCamWatermark.apply(result, watermarkConfig)
        }

        val output = File(context.getExternalFilesDir(null), "processed_${source.name}")
        FileOutputStream(output).use { out ->
            result.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        return output
    }

    private fun rotateByExif(bitmap: Bitmap, file: File): Bitmap {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) return bitmap
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun publishPhotoToGallery(file: File, name: String): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LUMICAM")
            }
            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            uri
        } catch (exc: Exception) {
            Log.e(TAG, "Failed to publish photo to gallery", exc)
            null
        }
    }

    fun startVideoRecording() {
        if (isRecordingVideo || currentRecording != null) return
        if (videoCapture == null) {
            bindVideoMode(lastLifecycleOwner ?: return, lastPreviewView ?: return)
        }
        val video = videoCapture ?: return
        startVideoRecordingWith(video)
    }

    private fun startVideoRecordingWith(video: VideoCapture<Recorder>) {
        val outputDir = File(context.getExternalFilesDir(null), "videos").apply { mkdirs() }
        val name = "VID_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.mp4"
        val videoFile = File(outputDir, name)
        val outputOptions = FileOutputOptions.Builder(videoFile).build()

        try {
            var pending = video.output.prepareRecording(context, outputOptions)
            if (videoAudioEnabled) pending = pending.withAudioEnabled()

            currentRecording = pending.start(mainExecutor) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        isRecordingVideo = true
                    }
                    is VideoRecordEvent.Finalize -> {
                        isRecordingVideo = false
                        currentRecording = null
                        val hasError = event.hasError()
                        if (!hasError && videoFile.exists() && videoFile.length() > 0) {
                            val published = publishVideoToGallery(videoFile, name)
                            mainExecutor.execute {
                                if (published != null) {
                                    onVideoSaved?.invoke(published, name)
                                    videoFile.delete()
                                } else {
                                    onVideoError?.invoke("Video saved locally; gallery insert failed")
                                }
                            }
                        } else {
                            mainExecutor.execute {
                                onVideoError?.invoke("Video recording failed: ${event.error}")
                            }
                        }
                    }
                    else -> {}
                }
            }
            isRecordingVideo = true
        } catch (exc: Exception) {
            isRecordingVideo = false
            onVideoError?.invoke("Video recording failed: ${exc.message}")
        }
    }

    fun stopVideoRecording() {
        currentRecording?.stop()
        currentRecording = null
        isRecordingVideo = false
    }

    fun pauseVideoRecording() {
        currentRecording?.pause()
    }

    fun resumeVideoRecording() {
        currentRecording?.resume()
    }

    fun rebindPhotoMode() {
        stopVideoRecording()
        rebindSamePhotoMode()
    }

    fun isRecordingVideo(): Boolean = isRecordingVideo

    private fun publishVideoToGallery(file: File, name: String): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/LUMICAM")
            }
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            uri
        } catch (exc: Exception) {
            Log.e(TAG, "Failed to publish video to gallery", exc)
            null
        }
    }

    private fun qualityFor(resolution: VideoResolution): Quality {
        return when (resolution) {
            VideoResolution.HD_720 -> Quality.HD
            VideoResolution.FHD_1080 -> Quality.FHD
            VideoResolution.QHD_1440 -> Quality.FHD
            VideoResolution.UHD_4K -> Quality.UHD
        }
    }

    fun setOnPhotoSaved(callback: (Uri, String) -> Unit) {
        onPhotoSaved = callback
    }

    fun setOnPhotoError(callback: (String) -> Unit) {
        onPhotoError = callback
    }

    fun setOnVideoSaved(callback: (Uri, String) -> Unit) {
        onVideoSaved = callback
    }

    fun setOnVideoError(callback: (String) -> Unit) {
        onVideoError = callback
    }

    fun setOnRawSaved(callback: (Uri, String) -> Unit) {
        onRawSaved = callback
    }

    fun setOnRawError(callback: (String) -> Unit) {
        onRawError = callback
    }

    fun shutdown() {
        stopVideoRecording()
        softEis.stop()
        cameraExecutor.shutdown()
    }

    fun isFrontCameraActive(): Boolean {
        return cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA
    }
}
