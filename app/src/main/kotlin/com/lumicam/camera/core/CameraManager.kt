package com.lumicam.camera.core

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.TonemapCurve
import android.media.ExifInterface
import android.media.MediaRecorder
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.util.Size
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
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
import com.lumicam.camera.engine.AfArea
import com.lumicam.camera.engine.AfMode
import com.lumicam.camera.engine.CameraTelemetry
import com.lumicam.camera.engine.CaptureAspect
import com.lumicam.camera.engine.DeviceCapabilities
import com.lumicam.camera.engine.FlashSetting
import com.lumicam.camera.engine.PhotoCaptureSettings
import com.lumicam.camera.engine.PhotoMode
import com.lumicam.camera.engine.PhotoResolution
import com.lumicam.camera.engine.ProVideoSettings
import com.lumicam.camera.engine.RecordingStats
import com.lumicam.camera.engine.VideoProfile
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.camera.raw.Camera2RawCaptureManager
import com.lumicam.camera.raw.RawCaptureConfig
import com.lumicam.camera.video.VideoFrameRate
import com.lumicam.camera.video.VideoResolution
import com.lumicam.processing.advanced.AIEnhancementProcessor
import com.lumicam.processing.advanced.AIEnhancementSettings
import com.lumicam.processing.advanced.ExposureBracket
import com.lumicam.processing.advanced.HDRProcessor
import com.lumicam.processing.advanced.HDRSettings
import com.lumicam.processing.advanced.NightModeProcessor
import com.lumicam.processing.advanced.NightModeSettings
import com.lumicam.processing.advanced.SmoothCamBokehStyle
import com.lumicam.processing.advanced.SmoothCamCinematic
import com.lumicam.processing.advanced.SmoothCamWatermark
import com.lumicam.processing.advanced.SmoothCamWatermarkConfig
import com.lumicam.processing.advanced.ToneMappingMode
import com.lumicam.processing.color.ColorGradeSettings
import com.lumicam.processing.color.ColorGradingEngine
import com.lumicam.processing.filters.CubeLut
import com.lumicam.processing.filters.FilterEngine
import com.lumicam.processing.filters.FilterLibrary
import com.lumicam.processing.filters.FilterPreset
import com.lumicam.processing.filters.SmoothCamFilter
import com.lumicam.processing.filters.SmoothCamFilters
import com.lumicam.processing.stabilization.SmoothCamSoftEis
import com.lumicam.processing.stabilization.StabilizationMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalCamera2Interop::class)
class CameraManager(private val context: Context) {

    companion object {
        private const val TAG = "LUMICAM_CAMERA"
        private const val HDR_MAX_DIMENSION = 1920
    }

    private enum class ActiveUseCase { PHOTO, VIDEO }

    // CameraX lifecycle
    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var camera: Camera? = null
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private var activeUseCase = ActiveUseCase.PHOTO
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val managerScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    private var lastLifecycleOwner: LifecycleOwner? = null
    private var lastPreviewView: PreviewView? = null

    // Callbacks
    private var onPhotoSaved: ((Uri, String) -> Unit)? = null
    private var onPhotoError: ((String) -> Unit)? = null
    private var onCameraReady: (() -> Unit)? = null
    private var onVideoSaved: ((Uri, String) -> Unit)? = null
    private var onVideoError: ((String) -> Unit)? = null
    private var onRawSaved: ((Uri, String) -> Unit)? = null
    private var onRawError: ((String) -> Unit)? = null
    private var onTelemetry: ((CameraTelemetry) -> Unit)? = null
    private var onRecordingStats: ((RecordingStats) -> Unit)? = null
    private var onCountdown: ((Int) -> Unit)? = null
    private var onAfTrack: ((Float, Float) -> Unit)? = null

    // Processing pipeline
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
    private var captureGrade: ColorGradeSettings? = null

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

    // Stabilization
    private var stabilizationMode = StabilizationMode.OFF
    private var stabilizationStrength = 1.0f
    private val softEis = SmoothCamSoftEis(context.applicationContext)

    // Hardware state
    private var photoSettings = PhotoCaptureSettings()
    private var videoSettings = ProVideoSettings()
    private var capabilities = DeviceCapabilities()
    private var lastMeteredIso: Int? = null
    // Last exposure reported while AE was automatic; used as the manual-mode
    // EV reference so users get exposure feedback when the preview goes dark.
    @Volatile private var lastAutoIso: Int? = null
    @Volatile private var lastAutoExposureNs: Long = 0L
    private var telemetryLastAt = 0L

    // Optional low-resolution analysis (histogram / focus peaking / LUT preview frame).
    private var analysisEnabled = false
    private var analysisAvailable = false
    private var histogramEnabled = false
    private var peakingEnabled = false
    private var lutPreviewEnabled = false
    private var onHistogram: ((FloatArray) -> Unit)? = null
    private var onPeakingData: ((FloatArray, Int, Int) -> Unit)? = null
    private var onLutPreviewFrame: ((Bitmap) -> Unit)? = null
    // LUT used only for live preview frames; capture/recording use cubeLut.
    @Volatile private var previewCubeLut: CubeLut? = null
    @Volatile private var previewLutAmount: Float = 1f
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var lastAnalysisAt = 0L
    private var lastLutFrameAt = 0L

    // Subject tracking (real luma block tracker, analysis frames only)
    private val subjectTracker = SubjectTracker()
    @Volatile private var subjectTrackingEnabled = false
    private var lastTrackAt = 0L
    @Volatile private var lastImageRotationDeg: Int? = null
    private var sensorOrientationDeg = 0

    // Physical AF metering refresh while tracking: keeps the real AF region
    // on the tracked subject instead of falling back to centre when the tap
    // metering action auto-cancels.
    private var lastAfRefreshAt = 0L
    private var lastAfRefreshX = 0.5f
    private var lastAfRefreshY = 0.5f
    @Volatile private var lastAfFocused = false

    // Capture jobs
    private var captureJob: Job? = null
    private var focusPullJob: Job? = null
    private var captureInProgress = false
    private var hdrCaptureInProgress = false

    // Video state
    private var currentRecording: Recording? = null
    private var isRecordingVideo = false
    private var isPausedVideo = false
    private var recordingStartedAt = 0L
    private var pausedTotalMs = 0L
    private var pauseStartedAt = 0L
    private var videoTempFile: File? = null
    private var statsJob: Job? = null

    fun initializeCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        preferVideo: Boolean = false,
        onReady: () -> Unit
    ) {
        lastLifecycleOwner = lifecycleOwner
        lastPreviewView = previewView
        softEis.setPreviewView(previewView)
        onCameraReady = onReady
        activeUseCase = if (preferVideo) ActiveUseCase.VIDEO else ActiveUseCase.PHOTO
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                try {
                    cameraProvider = future.get()
                    if (activeUseCase == ActiveUseCase.VIDEO) {
                        bindVideoMode(lifecycleOwner, previewView)
                    } else {
                        bindPhotoMode(lifecycleOwner, previewView)
                    }
                } catch (exc: Exception) {
                    Log.e(TAG, "Camera provider initialization failed", exc)
                    onPhotoError?.invoke("Camera initialization failed: ${exc.message}")
                    onReady()
                }
            },
            mainExecutor
        )
    }

    // ---------------------------------------------------------------------
    // Binding
    // ---------------------------------------------------------------------

    private fun bindPhotoMode(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        activeUseCase = ActiveUseCase.PHOTO
        // AF TRACK mode needs analysis frames to move the AF array with the subject.
        subjectTrackingEnabled = shouldTrackSubject()
        analysisEnabled = analysisEnabled || subjectTrackingEnabled
        subjectTracker.reset(0.5f, 0.5f)
        val rotation = previewView.display?.rotation ?: Surface.ROTATION_0

        val previewBuilder = Preview.Builder()
            .setTargetRotation(rotation)
            .setTargetAspectRatio(photoSettings.aspect.legacyRatio)
        applyStabilization(previewBuilder)
        Camera2Interop.Extender(previewBuilder)
            .setSessionCaptureCallback(sessionCaptureCallback)
        val preview = previewBuilder.build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }

        val captureBuilder = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(photoSettings.jpegQuality.coerceIn(70, 100))
            .setTargetRotation(rotation)
            .setFlashMode(flashModeFor(photoSettings.flash))
        applyResolutionSelector(captureBuilder)
        applyStabilization(captureBuilder)
        Camera2Interop.Extender(captureBuilder)
            .setSessionCaptureCallback(sessionCaptureCallback)

        val capture = captureBuilder.build()
        capture.flashMode = flashModeFor(photoSettings.flash)

        imageCapture = capture
        videoCapture = null
        softEis.setFrontCamera(isFrontCameraActive())
        applySoftEis()

        val analysis = buildAnalysisUseCase()
        try {
            cameraProvider?.unbindAll()
            val useCases = mutableListOf<UseCase>(preview, capture)
            analysis?.let { useCases.add(it) }
            camera = cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                *useCases.toTypedArray()
            )
            analysisAvailable = analysis != null
            capabilities = detectCapabilities()
            applyLiveControls()
            applyExposureCompensation()
            onCameraReady?.invoke()
        } catch (exc: Exception) {
            if (analysis != null) {
                // Analysis combination unsupported on this device; retry without it.
                Log.w(TAG, "Photo bind with analysis failed, retrying without", exc)
                analysisAvailable = false
                try {
                    cameraProvider?.unbindAll()
                    camera = cameraProvider?.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        capture
                    )
                    capabilities = detectCapabilities()
                    applyLiveControls()
                    applyExposureCompensation()
                    onCameraReady?.invoke()
                } catch (retryExc: Exception) {
                    camera = null
                    imageCapture = null
                    Log.e(TAG, "Photo bind failed", retryExc)
                    onPhotoError?.invoke("Failed to bind camera: ${retryExc.message}")
                }
            } else {
                camera = null
                imageCapture = null
                Log.e(TAG, "Photo bind failed", exc)
                onPhotoError?.invoke("Failed to bind camera: ${exc.message}")
            }
        }
    }

    private fun bindVideoMode(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        allowFpsTarget: Boolean = true,
        useAnalysis: Boolean = analysisEnabled
    ) {
        activeUseCase = ActiveUseCase.VIDEO
        subjectTrackingEnabled = shouldTrackSubject()
        if (useAnalysis || subjectTrackingEnabled) analysisEnabled = true
        subjectTracker.reset(0.5f, 0.5f)
        val rotation = previewView.display?.rotation ?: Surface.ROTATION_0

        val previewBuilder = Preview.Builder()
            .setTargetRotation(rotation)
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
        applyStabilization(previewBuilder)
        Camera2Interop.Extender(previewBuilder)
            .setSessionCaptureCallback(sessionCaptureCallback)
        val preview = previewBuilder.build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }

        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    qualityFor(videoSettings.resolution),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
            )
            .setTargetVideoEncodingBitRate(videoSettings.bitrate.coerceAtLeast(1_000_000))
            .build()

        val videoBuilder = VideoCapture.Builder(recorder)
            .setTargetRotation(rotation)
        if (allowFpsTarget && capabilities.supportsFps(videoSettings.frameRate.fps)) {
            videoBuilder.setTargetFrameRate(
                Range(videoSettings.frameRate.fps, videoSettings.frameRate.fps)
            )
        }
        applyStabilization(videoBuilder)
        Camera2Interop.Extender(videoBuilder)
            .setSessionCaptureCallback(sessionCaptureCallback)
        val video = videoBuilder.build()

        softEis.setFrontCamera(isFrontCameraActive())
        applySoftEis()

        val analysis = if (useAnalysis) buildAnalysisUseCase() else null
        try {
            cameraProvider?.unbindAll()
            imageCapture = null
            videoCapture = video
            val useCases = mutableListOf<UseCase>(preview, video)
            analysis?.let { useCases.add(it) }
            camera = cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                *useCases.toTypedArray()
            )
            analysisAvailable = analysis != null
            capabilities = detectCapabilities()
            applyLiveControls(videoFpsOverride = videoSettings.frameRate.fps)
            applyExposureCompensation()
            onCameraReady?.invoke()
        } catch (exc: Exception) {
            camera = null
            videoCapture = null
            Log.e(TAG, "Video bind failed", exc)
            when {
                analysis != null -> {
                    // Retry without analysis (unsupported combination on this device).
                    analysisAvailable = false
                    bindVideoMode(lifecycleOwner, previewView, allowFpsTarget, useAnalysis = false)
                }
                allowFpsTarget -> {
                    // Some devices reject an explicit AE target FPS range. Retry without it.
                    bindVideoMode(lifecycleOwner, previewView, allowFpsTarget = false, useAnalysis = false)
                }
                else -> {
                    onVideoError?.invoke("Failed to bind video camera: ${exc.message}")
                    bindPhotoMode(lifecycleOwner, previewView)
                }
            }
        }
    }

    private fun applyResolutionSelector(builder: ImageCapture.Builder) {
        val maxWidth = photoSettings.resolution.maxWidth
        if (maxWidth == null) {
            builder.setTargetAspectRatio(photoSettings.aspect.legacyRatio)
            return
        }
        val height = when (photoSettings.aspect) {
            CaptureAspect.RATIO_16_9 -> maxWidth * 9 / 16
            else -> maxWidth * 3 / 4
        }
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(
                AspectRatioStrategy(
                    photoSettings.aspect.legacyRatio,
                    AspectRatioStrategy.FALLBACK_RULE_AUTO
                )
            )
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(maxWidth, height),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                )
            )
            .build()
        builder.setResolutionSelector(selector)
    }

    private fun applyStabilization(builder: Preview.Builder) {
        Camera2Interop.Extender(builder)
            .setCaptureRequestOption(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                stabilizationRequestValue()
            )
    }

    private fun applyStabilization(builder: ImageCapture.Builder) {
        Camera2Interop.Extender(builder)
            .setCaptureRequestOption(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                stabilizationRequestValue()
            )
    }

    private fun applyStabilization(builder: VideoCapture.Builder<Recorder>) {
        Camera2Interop.Extender(builder)
            .setCaptureRequestOption(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                stabilizationRequestValue()
            )
    }

    private fun stabilizationRequestValue(): Int = when (stabilizationMode) {
        StabilizationMode.OFF,
        StabilizationMode.SOFTWARE -> CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
        StabilizationMode.HARDWARE,
        StabilizationMode.HYBRID -> CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
    }

    private fun applySoftEis() {
        val software = stabilizationMode == StabilizationMode.SOFTWARE ||
            stabilizationMode == StabilizationMode.HYBRID
        softEis.setStrength(stabilizationStrength)
        softEis.setHorizonMode(
            if (videoSettings.horizonLock) SmoothCamSoftEis.HORIZON_LEVEL
            else SmoothCamSoftEis.HORIZON_OFF
        )
        softEis.setStabilizationEnabled(software)
    }

    private fun flashModeFor(setting: FlashSetting): Int = when (setting) {
        FlashSetting.OFF, FlashSetting.TORCH -> ImageCapture.FLASH_MODE_OFF
        FlashSetting.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashSetting.ON -> ImageCapture.FLASH_MODE_ON
    }

    private fun qualityFor(resolution: VideoResolution): Quality = when (resolution) {
        VideoResolution.HD_720 -> Quality.HD
        VideoResolution.FHD_1080 -> Quality.FHD
        VideoResolution.QHD_1440 -> Quality.FHD
        VideoResolution.UHD_4K -> Quality.UHD
    }

    private fun rebindPhotoModeInternal() {
        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        bindPhotoMode(owner, previewView)
    }

    private fun rebindVideoModeInternal() {
        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        bindVideoMode(owner, previewView)
    }

    // ---------------------------------------------------------------------
    // Capabilities
    // ---------------------------------------------------------------------

    private fun currentCameraId(): String? {
        val info = camera?.cameraInfo ?: return null
        return try {
            Camera2CameraInfo.from(info).cameraId
        } catch (_: Exception) {
            null
        }
    }

    private fun detectCapabilities(): DeviceCapabilities {
        val id = currentCameraId() ?: return DeviceCapabilities()
        return try {
            val service = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            val chars = service.getCameraCharacteristics(id)
            val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val exposureRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val evRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
            val evStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0f
            val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.toList() ?: emptyList()
            val minFocus = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            val flash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false
            val raw = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                ?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) ?: false
            val videoStabModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)?.toList() ?: emptyList()
            val videoStab = videoStabModes.any { it != CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF }
            val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)?.toList() ?: emptyList()
            val opticalStab = oisModes.any { it != CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF }
            val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val photoSizes = streamMap?.getOutputSizes(ImageFormat.JPEG)
                ?.map { it.width to it.height } ?: emptyList()
            val videoSizes = streamMap?.getOutputSizes(MediaRecorder::class.java)
                ?.map { it.width to it.height } ?: emptyList()
            val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                ?.map { it.lower..it.upper } ?: emptyList()
            val sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
            val tonemapModes = chars.get(CameraCharacteristics.TONEMAP_AVAILABLE_TONE_MAP_MODES)
                ?.toList() ?: emptyList()
            val maxCurvePoints = chars.get(CameraCharacteristics.TONEMAP_MAX_CURVE_POINTS) ?: 0
            val supportsCurve = tonemapModes.contains(CameraCharacteristics.TONEMAP_MODE_CONTRAST_CURVE) &&
                maxCurvePoints >= 2
            sensorOrientationDeg = sensorOrientation
            val zoomState = camera?.cameraInfo?.zoomState?.value

            DeviceCapabilities(
                cameraId = id,
                facing = chars.get(CameraCharacteristics.LENS_FACING) ?: 0,
                isoRange = if (isoRange != null) isoRange.lower..isoRange.upper else 100..3200,
                minExposureNs = exposureRange?.lower ?: 100_000L,
                maxExposureNs = exposureRange?.upper ?: 500_000_000L,
                evIndexRange = if (evRange != null) evRange.lower..evRange.upper else 0..0,
                evStep = evStep,
                afModes = afModes,
                supportsAutoFocus = afModes.any { it != CaptureRequest.CONTROL_AF_MODE_OFF },
                supportsManualFocus = minFocus > 0f,
                minimumFocusDiopters = minFocus,
                hasFlash = flash,
                hasRaw = raw,
                hasVideoStabilization = videoStab,
                videoStabilizationModes = videoStabModes,
                hasOpticalStabilization = opticalStab,
                oisModes = oisModes,
                maxZoom = zoomState?.maxZoomRatio ?: 1f,
                minZoom = zoomState?.minZoomRatio ?: 1f,
                focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.toList() ?: emptyList(),
                fpsRanges = fpsRanges,
                supportedPhotoSizes = photoSizes,
                supportedVideoSizes = videoSizes,
                sensorOrientation = sensorOrientation,
                maxTonemapCurvePoints = maxCurvePoints,
                supportsContrastCurveTonemap = supportsCurve
            )
        } catch (exc: Exception) {
            Log.e(TAG, "Capability detection failed", exc)
            DeviceCapabilities()
        }
    }

    // ---------------------------------------------------------------------
    // Live capture controls (no rebind)
    // ---------------------------------------------------------------------

    private val sessionCaptureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult
        ) {
            try {
                val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                val exposure = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                val af = result.get(CaptureResult.CONTROL_AF_STATE)
                    ?: CaptureResult.CONTROL_AF_STATE_INACTIVE
                val ae = result.get(CaptureResult.CONTROL_AE_STATE)
                val focusDistance = result.get(CaptureResult.LENS_FOCUS_DISTANCE)
                if (iso != null) lastMeteredIso = iso
                val exposureIsManual = if (activeUseCase == ActiveUseCase.VIDEO) {
                    videoSettings.manualExposure
                } else {
                    photoSettings.isManualExposure
                }
                if (!exposureIsManual && iso != null && exposure != null && exposure > 0L) {
                    lastAutoIso = iso
                    lastAutoExposureNs = exposure
                }
                val now = SystemClock.elapsedRealtime()
                if (now - telemetryLastAt >= 120L) {
                    telemetryLastAt = now
                    val telemetry = CameraTelemetry(
                        iso = iso,
                        exposureNs = exposure,
                        afState = af,
                        aeState = ae,
                        focusDistanceDiopters = focusDistance,
                        zoomRatio = camera?.cameraInfo?.zoomState?.value?.zoomRatio ?: 1f
                    )
                    lastAfFocused = telemetry.afLocked
                    mainExecutor.execute { onTelemetry?.invoke(telemetry) }
                }
            } catch (exc: Exception) {
                Log.w(TAG, "Capture telemetry read failed", exc)
            }
        }
    }

    // ---------------------------------------------------------------------
    // Low-resolution analysis: histogram, focus peaking, LUT preview frame
    // ---------------------------------------------------------------------

    private fun buildAnalysisUseCase(): ImageAnalysis? {
        if (!analysisEnabled) return null
        return try {
            ImageAnalysis.Builder()
                .setTargetResolution(Size(640, 480))
                .setTargetRotation(lastPreviewView?.display?.rotation ?: Surface.ROTATION_0)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
                .also { it.setAnalyzer(analysisExecutor, frameAnalyzer) }
        } catch (exc: Exception) {
            Log.w(TAG, "Analysis use case build failed", exc)
            null
        }
    }

    private val frameAnalyzer = ImageAnalysis.Analyzer { image ->
        try {
            processAnalysisFrame(image)
        } catch (exc: Exception) {
            Log.w(TAG, "Analysis frame failed", exc)
        } finally {
            image.close()
        }
    }

    private fun processAnalysisFrame(image: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        lastImageRotationDeg = image.imageInfo.rotationDegrees

        if (subjectTrackingEnabled && now - lastTrackAt >= 70L) {
            lastTrackAt = now
            try {
                val yPlane = image.planes[0]
                val anchor = subjectTracker.update(
                    yPlane.buffer.duplicate(),
                    image.width,
                    image.height,
                    yPlane.rowStride,
                    yPlane.pixelStride
                )
                if (anchor != null) {
                    val mapped = sensorToDisplay(
                        anchor[0], anchor[1],
                        image.imageInfo.rotationDegrees,
                        isFrontCameraActive()
                    )
                    mainExecutor.execute { onAfTrack?.invoke(mapped[0], mapped[1]) }
                    maybeRefreshAfMetering(mapped[0], mapped[1], now)
                }
            } catch (exc: Exception) {
                Log.w(TAG, "Subject tracking frame failed", exc)
            }
        }

        if ((histogramEnabled || peakingEnabled) && now - lastAnalysisAt >= 120L) {
            lastAnalysisAt = now
            val yPlane = image.planes[0]
            val buffer = yPlane.buffer.duplicate()
            val width = image.width
            val height = image.height
            val rowStride = yPlane.rowStride
            val pixelStride = yPlane.pixelStride

            fun yAt(x: Int, y: Int): Int {
                val cx = x.coerceIn(0, width - 1)
                val cy = y.coerceIn(0, height - 1)
                return buffer.get(cy * rowStride + cx * pixelStride).toInt() and 0xFF
            }

            if (histogramEnabled) {
                val bins = FloatArray(32)
                var y = 0
                while (y < height) {
                    var x = 0
                    while (x < width) {
                        bins[yAt(x, y) shr 3] += 1f
                        x += 4
                    }
                    y += 4
                }
                var max = 0f
                for (b in bins) if (b > max) max = b
                if (max > 0f) for (i in bins.indices) bins[i] /= max
                mainExecutor.execute { onHistogram?.invoke(bins) }
            }

            if (peakingEnabled) {
                val cols = 48
                val rows = 36
                val scores = FloatArray(cols * rows)
                for (r in 0 until rows) {
                    val cy = ((r + 0.5f) / rows * height).toInt()
                    for (c in 0 until cols) {
                        val cx = ((c + 0.5f) / cols * width).toInt()
                        val gx = kotlin.math.abs(yAt(cx + 2, cy) - yAt(cx - 2, cy))
                        val gy = kotlin.math.abs(yAt(cx, cy + 2) - yAt(cx, cy - 2))
                        scores[r * cols + c] = (gx + gy) / 510f
                    }
                }
                val displayRotation = lastPreviewView?.display?.rotation ?: Surface.ROTATION_0
                if (displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270) {
                    // Analysis buffers are sensor-oriented (landscape); transpose
                    // the grid so peaking aligns with the portrait preview.
                    val transposed = FloatArray(scores.size)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            transposed[c * rows + r] = scores[r * cols + c]
                        }
                    }
                    mainExecutor.execute { onPeakingData?.invoke(transposed, rows, cols) }
                } else {
                    mainExecutor.execute { onPeakingData?.invoke(scores, cols, rows) }
                }
            }
        }

        if (lutPreviewEnabled && now - lastLutFrameAt >= 700L) {
            val lut = previewCubeLut
            if (lut != null) {
                lastLutFrameAt = now
                val frame = yuvToBitmap(image, 320)
                if (frame != null) {
                    lut.applyToBitmap(frame, previewLutAmount)
                    mainExecutor.execute { onLutPreviewFrame?.invoke(frame) }
                }
            }
        }
    }

    private fun yuvToBitmap(image: ImageProxy, targetWidth: Int): Bitmap? {
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return null
        val step = maxOf(1, width / targetWidth)
        val outWidth = width / step
        val outHeight = height / step
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuf = yPlane.buffer.duplicate()
        val uBuf = uPlane.buffer.duplicate()
        val vBuf = vPlane.buffer.duplicate()
        val pixels = IntArray(outWidth * outHeight)
        for (oy in 0 until outHeight) {
            val sy = oy * step
            for (ox in 0 until outWidth) {
                val sx = ox * step
                val yv = yBuf.get(sy * yPlane.rowStride + sx * yPlane.pixelStride).toInt() and 0xFF
                val uIndex = (sy / 2) * uPlane.rowStride + (sx / 2) * uPlane.pixelStride
                val vIndex = (sy / 2) * vPlane.rowStride + (sx / 2) * vPlane.pixelStride
                val c = yv - 16
                val d = (uBuf.get(uIndex).toInt() and 0xFF) - 128
                val e = (vBuf.get(vIndex).toInt() and 0xFF) - 128
                val r = ((298 * c + 409 * e + 128) shr 8).coerceIn(0, 255)
                val g = ((298 * c - 100 * d - 208 * e + 128) shr 8).coerceIn(0, 255)
                val b = ((298 * c + 516 * d + 128) shr 8).coerceIn(0, 255)
                pixels[oy * outWidth + ox] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, outWidth, 0, 0, outWidth, outHeight)
        return bitmap
    }

    fun setHistogramEnabled(enabled: Boolean) {
        histogramEnabled = enabled
        ensureAnalysisBinding()
    }

    fun setPeakingEnabled(enabled: Boolean) {
        peakingEnabled = enabled
        ensureAnalysisBinding()
    }

    fun setLutPreviewEnabled(enabled: Boolean) {
        lutPreviewEnabled = enabled
        ensureAnalysisBinding()
    }

    /** LUT used exclusively for live preview frames (camera tray preview). */
    fun setPreviewCubeLut(lut: CubeLut?) {
        previewCubeLut = lut
    }

    fun setPreviewLutAmount(amount: Float) {
        previewLutAmount = amount.coerceIn(0f, 1f)
    }

    fun isAnalysisAvailable(): Boolean = analysisAvailable

    fun setOnHistogram(callback: (FloatArray) -> Unit) { onHistogram = callback }

    fun setOnPeakingData(callback: (FloatArray, Int, Int) -> Unit) { onPeakingData = callback }

    fun setOnLutPreviewFrame(callback: (Bitmap) -> Unit) { onLutPreviewFrame = callback }

    /** Real subject-tracker position in upright, non-mirrored preview coordinates. */
    fun setOnAfTrack(callback: (Float, Float) -> Unit) { onAfTrack = callback }

    private fun shouldTrackSubject(): Boolean {
        val enabled = if (activeUseCase == ActiveUseCase.VIDEO) {
            videoSettings.afArea == AfArea.TRACK && videoSettings.afMode != AfMode.MF
        } else {
            photoSettings.afArea == AfArea.TRACK && photoSettings.afMode != AfMode.MF
        }
        return enabled
    }

    private fun syncSubjectTracking() {
        val was = subjectTrackingEnabled
        subjectTrackingEnabled = shouldTrackSubject()
        if (subjectTrackingEnabled && !was) subjectTracker.reset(0.5f, 0.5f)
        ensureAnalysisBinding()
    }

    /**
     * Map a sensor-normalised point to the upright preview. [rotationDegrees] is
     * the real ImageProxy rotation; front previews are mirrored horizontally.
     */
    private fun sensorToDisplay(
        sx: Float,
        sy: Float,
        rotationDegrees: Int,
        front: Boolean
    ): FloatArray {
        var dx: Float
        var dy: Float
        when (((rotationDegrees % 360) + 360) % 360) {
            90 -> { dx = 1f - sy; dy = sx }
            180 -> { dx = 1f - sx; dy = 1f - sy }
            270 -> { dx = sy; dy = 1f - sx }
            else -> { dx = sx; dy = sy }
        }
        if (front) dx = 1f - dx
        return floatArrayOf(dx.coerceIn(0f, 1f), dy.coerceIn(0f, 1f))
    }

    private fun displayToSensor(
        dxIn: Float,
        dy: Float,
        rotationDegrees: Int,
        front: Boolean
    ): FloatArray {
        val dx = if (front) 1f - dxIn else dxIn
        return when (((rotationDegrees % 360) + 360) % 360) {
            90 -> floatArrayOf(dy, 1f - dx)
            180 -> floatArrayOf(1f - dx, 1f - dy)
            270 -> floatArrayOf(1f - dy, dx)
            else -> floatArrayOf(dx, dy)
        }
    }

    private fun seedAfTrack(displayX: Float, displayY: Float) {
        val rotation = lastImageRotationDeg ?: sensorOrientationDeg
        val sensor = displayToSensor(displayX, displayY, rotation, isFrontCameraActive())
        subjectTracker.reset(sensor[0], sensor[1])
        mainExecutor.execute { onAfTrack?.invoke(displayX, displayY) }
    }

    private fun ensureAnalysisBinding() {
        subjectTrackingEnabled = shouldTrackSubject()
        val want = histogramEnabled || peakingEnabled || lutPreviewEnabled || subjectTrackingEnabled
        if (want == analysisEnabled) return
        analysisEnabled = want
        if (activeUseCase == ActiveUseCase.VIDEO) rebindVideoModeInternal() else rebindPhotoModeInternal()
    }

    private fun applyLiveControls(
        forceAutoExposure: Boolean = false,
        videoFpsOverride: Int? = null
    ) {
        val cam = camera ?: return
        val isVideo = activeUseCase == ActiveUseCase.VIDEO
        val builder = CaptureRequestOptions.Builder()
        val manual = !forceAutoExposure && if (isVideo) {
            videoSettings.manualExposure
        } else {
            photoSettings.isManualExposure
        }

        val flashSetting = if (isVideo) FlashSetting.OFF else photoSettings.flash
        val flashActive = !isVideo && capabilities.hasFlash &&
            (flashSetting == FlashSetting.ON || flashSetting == FlashSetting.AUTO)
        if (flashActive) {
            // Flash needs a live AE metering sequence to discharge. Using
            // AE_MODE_OFF (manual exposure) blocks CameraX precapture, so the
            // flash AE modes take over metering for this capture (documented
            // trade-off: manual ISO/shutter are not locked while flash fires).
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                if (flashSetting == FlashSetting.AUTO) {
                    CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH
                } else {
                    CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH
                }
            )
            builder.setCaptureRequestOption(
                CaptureRequest.FLASH_MODE,
                CaptureRequest.FLASH_MODE_SINGLE
            )
            builder.clearCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY)
            builder.clearCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME)
        } else if (manual) {
            val iso = if (isVideo) {
                if (videoSettings.isoAuto) {
                    // AUTO ISO with a locked shutter: keep the last AE-metered
                    // sensitivity, like photo S mode.
                    lastMeteredIso ?: videoSettings.iso
                } else {
                    videoSettings.iso
                }
            } else if (photoSettings.mode == PhotoMode.S) {
                lastMeteredIso ?: photoSettings.iso
            } else {
                photoSettings.iso
            }
            val shutter = if (isVideo) {
                if (videoSettings.shutterAuto) {
                    // AUTO shutter with a locked ISO: one frame duration
                    // (1/fps), Camera2 cannot AE-meter with AE off.
                    (1_000_000_000L / videoSettings.frameRate.fps.coerceAtLeast(1)).coerceAtLeast(1L)
                } else {
                    videoSettings.shutterNs
                }
            } else {
                photoSettings.shutterNs
            }
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            builder.setCaptureRequestOption(
                CaptureRequest.FLASH_MODE,
                CaptureRequest.FLASH_MODE_OFF
            )
            builder.setCaptureRequestOption(
                CaptureRequest.SENSOR_SENSITIVITY,
                iso.coerceIn(capabilities.isoRange.first, capabilities.isoRange.last)
            )
            builder.setCaptureRequestOption(
                CaptureRequest.SENSOR_EXPOSURE_TIME,
                shutter.coerceIn(capabilities.minExposureNs, capabilities.maxExposureNs)
            )
        } else {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            builder.setCaptureRequestOption(
                CaptureRequest.FLASH_MODE,
                CaptureRequest.FLASH_MODE_OFF
            )
            builder.clearCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY)
            builder.clearCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME)
        }

        val wb = if (isVideo) videoSettings.whiteBalance else photoSettings.whiteBalance
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbModeFor(wb))

        val af = if (isVideo) videoSettings.afMode else photoSettings.afMode
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, afModeFor(af))
        if (af == AfMode.MF) {
            val diopters = if (isVideo) videoSettings.focusDiopters else photoSettings.focusDiopters
            builder.setCaptureRequestOption(
                CaptureRequest.LENS_FOCUS_DISTANCE,
                diopters.coerceIn(0f, capabilities.minimumFocusDiopters.coerceAtLeast(0f))
            )
        } else {
            builder.clearCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE)
        }

        builder.setCaptureRequestOption(
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
            stabilizationRequestValue()
        )

        if (capabilities.oisModes.isNotEmpty()) {
            val oisOn = stabilizationMode == StabilizationMode.HARDWARE ||
                stabilizationMode == StabilizationMode.HYBRID
            builder.setCaptureRequestOption(
                CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                if (oisOn) {
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                } else {
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF
                }
            )
        }

        if (isVideo) {
            applyVideoToneProfile(builder)
        }

        val fps = videoFpsOverride ?: if (isVideo) videoSettings.frameRate.fps else null
        if (fps != null && fps > 0) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(fps, fps))
        }

        try {
            Camera2CameraControl.from(cam.cameraControl)
                .setCaptureRequestOptions(builder.build())
        } catch (exc: Exception) {
            Log.e(TAG, "Failed to apply live capture options", exc)
        }

        val torch = !isVideo &&
            photoSettings.flash == FlashSetting.TORCH &&
            capabilities.hasFlash
        try {
            cam.cameraControl.enableTorch(torch)
        } catch (_: Exception) {
        }
    }

    private fun afModeFor(mode: AfMode): Int = when (mode) {
        AfMode.AF_S -> CaptureRequest.CONTROL_AF_MODE_AUTO
        AfMode.AF_C -> CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        AfMode.MF -> CaptureRequest.CONTROL_AF_MODE_OFF
    }

    private fun awbModeFor(mode: WhiteBalanceMode): Int = when (mode) {
        WhiteBalanceMode.AUTO -> CaptureRequest.CONTROL_AWB_MODE_AUTO
        WhiteBalanceMode.INCANDESCENT -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
        WhiteBalanceMode.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
        WhiteBalanceMode.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
        WhiteBalanceMode.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
        WhiteBalanceMode.SHADE -> CaptureRequest.CONTROL_AWB_MODE_SHADE
    }

    /**
     * Bakes FLAT / LUMICAM LOG into the recorded video using the device's real
     * contrast-curve tone map mode. This is a genuine capture-request tone
     * curve, not a preview-only filter. It is not a certified S-Log transfer.
     */
    private fun applyVideoToneProfile(builder: CaptureRequestOptions.Builder) {
        val profile = videoSettings.videoProfile
        if (profile == VideoProfile.NORMAL || !capabilities.supportsContrastCurveTonemap) {
            // NORMAL must keep the device's own default tone mapping. Forcing
            // TONEMAP_MODE_FAST here darkened and flattened the image versus
            // the stock camera, so clear any previously set curve instead.
            builder.clearCaptureRequestOption(CaptureRequest.TONEMAP_MODE)
            builder.clearCaptureRequestOption(CaptureRequest.TONEMAP_CURVE)
            return
        }
        builder.setCaptureRequestOption(
            CaptureRequest.TONEMAP_MODE,
            CaptureRequest.TONEMAP_MODE_CONTRAST_CURVE
        )
        builder.setCaptureRequestOption(
            CaptureRequest.TONEMAP_CURVE,
            buildToneCurve(profile)
        )
    }

    private fun buildToneCurve(profile: VideoProfile): TonemapCurve {
        val points = capabilities.maxTonemapCurvePoints.coerceIn(2, 64)
        val red = FloatArray(points * 2)
        val green = FloatArray(points * 2)
        val blue = FloatArray(points * 2)
        for (i in 0 until points) {
            val x = i / (points - 1f)
            val y = when (profile) {
                VideoProfile.LOG -> logCurve(x)
                VideoProfile.FLAT -> flatCurve(x)
                else -> x
            }
            red[i * 2] = x
            red[i * 2 + 1] = y
            green[i * 2] = x
            green[i * 2 + 1] = y
            blue[i * 2] = x
            blue[i * 2 + 1] = y
        }
        return TonemapCurve(red, green, blue)
    }

    private fun logCurve(x: Float): Float {
        val v = (ln(1.0 + 9.0 * x) / ln(10.0)).toFloat()
        return (0.055f + 0.90f * v).coerceIn(0f, 1f)
    }

    private fun flatCurve(x: Float): Float {
        val v = Math.pow(x.toDouble(), 0.82).toFloat()
        return (0.03f + 0.93f * v).coerceIn(0f, 1f)
    }

    private fun applyExposureCompensation() {
        val state = camera?.cameraInfo?.exposureState ?: return
        if (!state.isExposureCompensationSupported) return
        val steps = if (activeUseCase == ActiveUseCase.VIDEO) {
            videoSettings.evSteps
        } else {
            photoSettings.evSteps
        }
        val range = state.exposureCompensationRange
        try {
            camera?.cameraControl?.setExposureCompensationIndex(
                steps.coerceIn(range.lower, range.upper)
            )
        } catch (exc: Exception) {
            Log.w(TAG, "Exposure compensation failed", exc)
        }
    }

    // ---------------------------------------------------------------------
    // Focus and zoom
    // ---------------------------------------------------------------------

    private fun applyFocusMetering(viewX: Float, viewY: Float, flags: Int, autoCancelSeconds: Long) {
        val previewView = lastPreviewView ?: return
        val width = previewView.width
        val height = previewView.height
        if (width <= 0 || height <= 0) return
        val factory = SurfaceOrientedMeteringPointFactory(width.toFloat(), height.toFloat())
        val point = factory.createPoint(
            viewX.coerceIn(0f, 1f) * width,
            viewY.coerceIn(0f, 1f) * height
        )
        val action = FocusMeteringAction.Builder(point, flags)
            .setAutoCancelDuration(autoCancelSeconds, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        try {
            camera?.cameraControl?.startFocusAndMetering(action)
        } catch (exc: Exception) {
            Log.w(TAG, "Tap-to-focus failed", exc)
        }
    }

    /**
     * While TRACK moves the overlay, periodically re-aim the real AF metering
     * region at the tracked subject (AF only, no AE re-metering flicker).
     * Only fires while AF is actually focused and the subject has moved, so
     * it cannot pump the lens in a static scene.
     */
    private fun maybeRefreshAfMetering(displayX: Float, displayY: Float, now: Long) {
        if (!lastAfFocused) return
        if (now - lastAfRefreshAt < 2500L) return
        val moved = kotlin.math.abs(displayX - lastAfRefreshX) +
            kotlin.math.abs(displayY - lastAfRefreshY)
        if (moved < 0.03f) return
        lastAfRefreshAt = now
        lastAfRefreshX = displayX
        lastAfRefreshY = displayY
        val view = previewRectToView(displayX, displayY) ?: return
        mainExecutor.execute {
            applyFocusMetering(view[0], view[1], FocusMeteringAction.FLAG_AF, 10)
            focusX = displayX.coerceIn(0f, 1f)
            focusY = displayY.coerceIn(0f, 1f)
        }
    }

    /** Map preview-rect-normalised coordinates to full-view-normalised ones. */
    private fun previewRectToView(nx: Float, ny: Float): FloatArray? {
        val pv = lastPreviewView ?: return null
        val w = pv.width.toFloat()
        val h = pv.height.toFloat()
        if (w <= 0f || h <= 0f) return null
        val aspect = if (activeUseCase == ActiveUseCase.VIDEO ||
            photoSettings.aspect == CaptureAspect.RATIO_16_9
        ) {
            0.5625f
        } else {
            0.75f
        }
        val rw = min(w, h * aspect)
        val rh = rw / aspect
        val left = (w - rw) / 2f
        val top = (h - rh) / 2f
        return floatArrayOf(
            ((left + nx.coerceIn(0f, 1f) * rw) / w).coerceIn(0f, 1f),
            ((top + ny.coerceIn(0f, 1f) * rh) / h).coerceIn(0f, 1f)
        )
    }

    fun focusAt(x: Float, y: Float, previewX: Float = x, previewY: Float = y) {
        if (lastPreviewView == null) return
        applyFocusMetering(
            x, y,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
            10
        )
        focusX = x.coerceIn(0f, 1f)
        focusY = y.coerceIn(0f, 1f)
        lastAfRefreshAt = SystemClock.elapsedRealtime()
        lastAfRefreshX = previewX.coerceIn(0f, 1f)
        lastAfRefreshY = previewY.coerceIn(0f, 1f)
        if (activeUseCase == ActiveUseCase.PHOTO && photoSettings.afMode == AfMode.MF) {
            photoSettings = photoSettings.copy(afMode = AfMode.AF_S)
            applyLiveControls()
        }
        // Seed the visual subject tracker at the tapped point; continuous AF
        // keeps the physical focus locked while the tracker follows movement.
        seedAfTrack(previewX, previewY)
    }

    fun setManualFocusDistance(diopters: Float) {
        val clamped = diopters.coerceIn(0f, capabilities.minimumFocusDiopters.coerceAtLeast(0f))
        if (activeUseCase == ActiveUseCase.VIDEO) {
            videoSettings = videoSettings.copy(afMode = AfMode.MF, focusDiopters = clamped)
        } else {
            photoSettings = photoSettings.copy(afMode = AfMode.MF, focusDiopters = clamped)
        }
        applyLiveControls()
    }

    fun startFocusPull(fromDiopters: Float, toDiopters: Float, durationMs: Long) {
        focusPullJob?.cancel()
        val maxDiopters = capabilities.minimumFocusDiopters.coerceAtLeast(0f)
        val from = fromDiopters.coerceIn(0f, maxDiopters)
        val to = toDiopters.coerceIn(0f, maxDiopters)
        if (activeUseCase == ActiveUseCase.VIDEO) {
            videoSettings = videoSettings.copy(afMode = AfMode.MF, focusDiopters = from)
        } else {
            photoSettings = photoSettings.copy(afMode = AfMode.MF, focusDiopters = from)
        }
        applyLiveControls()
        val safeDuration = durationMs.coerceIn(200L, 30_000L)
        focusPullJob = managerScope.launch {
            val steps = (safeDuration / 60L).coerceAtLeast(2L)
            for (i in 1..steps) {
                if (!isActive) break
                val t = i.toFloat() / steps
                val value = from + (to - from) * t
                if (activeUseCase == ActiveUseCase.VIDEO) {
                    videoSettings = videoSettings.copy(focusDiopters = value)
                } else {
                    photoSettings = photoSettings.copy(focusDiopters = value)
                }
                applyLiveControls()
                delay(60L)
            }
        }
    }

    fun stopFocusPull() {
        focusPullJob?.cancel()
        focusPullJob = null
    }

    fun setZoom(ratio: Float) {
        val cam = camera ?: return
        val zoomState = cam.cameraInfo.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1.0f
        val maxZoom = zoomState?.maxZoomRatio ?: ratio.coerceAtLeast(1.0f)
        try {
            cam.cameraControl.setZoomRatio(ratio.coerceIn(minZoom, maxZoom))
        } catch (exc: Exception) {
            Log.w(TAG, "Zoom failed", exc)
        }
    }

    fun getMaxZoomRatio(): Float =
        camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1.0f

    fun getMinZoomRatio(): Float =
        camera?.cameraInfo?.zoomState?.value?.minZoomRatio ?: 1.0f

    // ---------------------------------------------------------------------
    // Settings API
    // ---------------------------------------------------------------------

    fun getPhotoSettings(): PhotoCaptureSettings = photoSettings

    fun getVideoSettings(): ProVideoSettings = videoSettings

    fun getDeviceCapabilities(): DeviceCapabilities = capabilities

    /** Last auto-metered (ISO, exposure ns) pair, or null if never metered. */
    fun getMeteredReference(): Pair<Int, Long>? {
        val iso = lastAutoIso
        return if (iso != null && lastAutoExposureNs > 0L) iso to lastAutoExposureNs else null
    }

    fun setOnTelemetry(callback: (CameraTelemetry) -> Unit) {
        onTelemetry = callback
    }

    fun setOnRecordingStats(callback: (RecordingStats) -> Unit) {
        onRecordingStats = callback
    }

    fun setOnCountdown(callback: (Int) -> Unit) {
        onCountdown = callback
    }

    fun setColorGrade(grade: ColorGradeSettings?) {
        captureGrade = grade
    }

    fun updatePhotoSettings(settings: PhotoCaptureSettings) {
        val old = photoSettings
        photoSettings = settings
        if (settings.nightEnabled) nightMode = true
        if (activeUseCase != ActiveUseCase.PHOTO) return

        val structural = old.aspect != settings.aspect ||
            old.resolution != settings.resolution ||
            old.jpegQuality != settings.jpegQuality
        if (structural) {
            rebindPhotoModeInternal()
        } else {
            imageCapture?.flashMode = flashModeFor(settings.flash)
            applyLiveControls()
            applyExposureCompensation()
            if (camera != null) syncSubjectTracking()
        }
    }

    fun updateVideoSettings(settings: ProVideoSettings) {
        val old = videoSettings
        videoSettings = settings
        stabilizationMode = settings.stabilization
        applySoftEis()
        if (activeUseCase != ActiveUseCase.VIDEO) return

        val structural = old.resolution != settings.resolution ||
            old.frameRate != settings.frameRate ||
            old.bitrate != settings.bitrate ||
            old.audioEnabled != settings.audioEnabled ||
            old.stabilization != settings.stabilization
        if (structural && !isRecordingVideo) {
            rebindVideoModeInternal()
        } else {
            applyLiveControls(videoFpsOverride = settings.frameRate.fps)
            applyExposureCompensation()
            if (camera != null) syncSubjectTracking()
        }
    }

    fun remainingVideoStorageBytes(): Long {
        return try {
            val dir = context.getExternalFilesDir(null) ?: Environment.getExternalStorageDirectory()
            StatFs(dir.absolutePath).availableBytes
        } catch (_: Exception) {
            0L
        }
    }

    // ---------------------------------------------------------------------
    // Legacy/compatibility settings used by existing panels
    // ---------------------------------------------------------------------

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
        cubeLut = lut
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
        if (mode == SmoothCamMode.NIGHT || mode == SmoothCamMode.PORTRAIT ||
            mode == SmoothCamMode.CINEMATIC
        ) {
            photoSettings = photoSettings.copy(
                nightEnabled = mode == SmoothCamMode.NIGHT
            )
        }
    }

    fun setNightMode(enabled: Boolean) {
        nightMode = enabled
        photoSettings = photoSettings.copy(nightEnabled = enabled)
    }

    fun setPortraitMode(enabled: Boolean) {
        portraitMode = enabled
        cinematicMode = enabled || cinematicMode
    }

    fun setCinematicMode(enabled: Boolean) {
        cinematicMode = enabled
    }

    fun setFNumber(value: Float) {
        fNumber = value.coerceIn(SmoothCamCinematic.F_MIN, SmoothCamCinematic.F_MAX)
    }

    fun setEdgeSoftness(value: Float) {
        edgeSoftness = value.coerceIn(0f, 1f)
    }

    fun setBokehStyle(style: SmoothCamBokehStyle) {
        bokehStyle = style
    }

    fun setCinematicFocus(x: Float, y: Float) {
        focusX = x.coerceIn(0f, 1f)
        focusY = y.coerceIn(0f, 1f)
    }

    fun setWatermark(config: SmoothCamWatermarkConfig) {
        watermarkConfig = config
        photoSettings = photoSettings.copy(watermarkEnabled = config.enabled)
    }

    fun getSmoothCamMode(): SmoothCamMode = smoothCamMode

    fun setStabilizationMode(mode: StabilizationMode) {
        stabilizationMode = mode
        videoSettings = videoSettings.copy(stabilization = mode)
        applySoftEis()
        applyLiveControls()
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
        photoSettings = photoSettings.copy(mode = if (enabled) PhotoMode.M else PhotoMode.AUTO)
        applyLiveControls()
    }

    fun setIso(iso: Int) {
        val clamped = iso.coerceIn(capabilities.isoRange.first, capabilities.isoRange.last)
        photoSettings = photoSettings.copy(iso = clamped)
        videoSettings = videoSettings.copy(iso = clamped)
        applyLiveControls()
    }

    fun setExposureCompensation(ev100: Int) {
        val step = capabilities.evStep.takeIf { it > 0.0001f } ?: (1f / 6f)
        val steps = (ev100 / 100f / step).roundToInt()
        photoSettings = photoSettings.copy(evSteps = steps)
        videoSettings = videoSettings.copy(evSteps = steps)
        applyLiveControls()
        applyExposureCompensation()
    }

    fun setWhiteBalance(mode: WhiteBalanceMode) {
        photoSettings = photoSettings.copy(whiteBalance = mode)
        videoSettings = videoSettings.copy(whiteBalance = mode)
        applyLiveControls()
    }

    fun setAutoFocus(enabled: Boolean) {
        val mode = if (enabled) AfMode.AF_S else AfMode.MF
        photoSettings = photoSettings.copy(afMode = mode)
        videoSettings = videoSettings.copy(afMode = mode)
        applyLiveControls()
    }

    fun setFocusDistance(distance: Float) {
        val diopters = if (distance > 0f) 1f / distance else 0f
        val clamped = diopters.coerceIn(0f, capabilities.minimumFocusDiopters.coerceAtLeast(0f))
        photoSettings = photoSettings.copy(afMode = AfMode.MF, focusDiopters = clamped)
        videoSettings = videoSettings.copy(afMode = AfMode.MF, focusDiopters = clamped)
        applyLiveControls()
    }

    fun setVideoSettings(
        resolution: VideoResolution,
        frameRate: VideoFrameRate,
        audioEnabled: Boolean
    ) {
        updateVideoSettings(
            videoSettings.copy(
                resolution = resolution,
                frameRate = frameRate,
                audioEnabled = audioEnabled
            )
        )
    }

    // ---------------------------------------------------------------------
    // Capture
    // ---------------------------------------------------------------------

    fun takePicture() {
        if (captureInProgress) {
            onPhotoError?.invoke("Capture already in progress")
            return
        }
        captureJob?.cancel()
        captureJob = managerScope.launch {
            val seconds = photoSettings.timerSeconds.coerceIn(0, 30)
            if (seconds > 0) {
                for (s in seconds downTo 1) {
                    onCountdown?.invoke(s)
                    delay(1000)
                }
                onCountdown?.invoke(0)
            }
            try {
                when {
                    photoSettings.rawEnabled -> takeRawInternal()
                    photoSettings.hdrEnabled -> takeHdrInternal()
                    else -> captureSingleInternal()
                }
            } catch (exc: Exception) {
                Log.e(TAG, "Capture failed", exc)
                mainExecutor.execute { onPhotoError?.invoke("Capture failed: ${exc.message}") }
            }
        }
    }

    fun takeRawPicture() {
        if (captureInProgress) {
            onRawError?.invoke("Capture already in progress")
            return
        }
        captureJob?.cancel()
        captureJob = managerScope.launch {
            try {
                takeRawInternal()
            } catch (exc: Exception) {
                Log.e(TAG, "RAW capture failed", exc)
                mainExecutor.execute { onRawError?.invoke("RAW capture failed: ${exc.message}") }
            }
        }
    }

    private suspend fun captureSingleInternal() {
        if (captureInProgress) return
        captureInProgress = true
        try {
            val name = filename("IMG", "jpg")
            val temp = captureToTempFile(name)
            val processed = withContext(Dispatchers.IO) {
                runCatching { processCapturedFile(temp) }.getOrElse {
                    Log.e(TAG, "Processing failed; publishing original", it)
                    temp
                }
            }
            val uri = withContext(Dispatchers.IO) { publishPhotoToGallery(processed, name) }
            if (uri != null) {
                runCatching { temp.delete() }
                if (processed.absolutePath != temp.absolutePath) runCatching { processed.delete() }
                mainExecutor.execute { onPhotoSaved?.invoke(uri, name) }
            } else {
                mainExecutor.execute { onPhotoError?.invoke("Saved locally; gallery insert failed") }
            }
        } finally {
            captureInProgress = false
        }
    }

    private suspend fun takeHdrInternal() {
        if (captureInProgress || hdrCaptureInProgress) return
        captureInProgress = true
        hdrCaptureInProgress = true
        val frames = mutableListOf<File>()
        try {
            // HDR is an auto-exposure bracket even if the user is in M/S.
            applyLiveControls(forceAutoExposure = true)
            val range = capabilities.evIndexRange
            val step = capabilities.evStep.takeIf { it > 0.0001f } ?: (1f / 3f)
            for (ev in listOf(-2f, 0f, 2f)) {
                val index = (ev / step).roundToInt().coerceIn(range.first, range.last)
                camera?.cameraControl?.setExposureCompensationIndex(index)
                delay(450)
                frames += captureToTempFile(filename("HDR", "jpg"))
            }
            val name = filename("IMG_HDR", "jpg")
            val output = withContext(Dispatchers.Default) {
                mergeHdrFiles(frames, name)
            } ?: throw IllegalStateException("HDR merge failed")
            val uri = withContext(Dispatchers.IO) { publishPhotoToGallery(output, name) }
            runCatching { output.delete() }
            if (uri != null) {
                mainExecutor.execute { onPhotoSaved?.invoke(uri, name) }
            } else {
                mainExecutor.execute { onPhotoError?.invoke("HDR saved locally; gallery insert failed") }
            }
        } finally {
            frames.forEach { runCatching { it.delete() } }
            applyLiveControls()
            applyExposureCompensation()
            hdrCaptureInProgress = false
            captureInProgress = false
        }
    }

    private suspend fun captureToTempFile(name: String): File {
        val capture = imageCapture ?: throw IllegalStateException("Camera is not ready")
        val file = File(context.getExternalFilesDir(null), name)
        return suspendCancellableCoroutine { continuation ->
            capture.takePicture(
                ImageCapture.OutputFileOptions.Builder(file).build(),
                cameraExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        if (continuation.isActive) continuation.resume(file)
                    }

                    override fun onError(exc: ImageCaptureException) {
                        if (continuation.isActive) continuation.resumeWithException(exc)
                    }
                }
            )
        }
    }

    // ---------------------------------------------------------------------
    // RAW / RAW + JPEG
    // ---------------------------------------------------------------------

    fun isRawSupported(): Boolean {
        if (capabilities.hasRaw) return true
        val id = currentCameraId() ?: return false
        return try {
            val service = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            val chars = service.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                ?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) ?: false
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun takeRawInternal() {
        if (captureInProgress) return
        if (!isRawSupported()) {
            onRawError?.invoke("This camera does not advertise RAW capability")
            return
        }
        captureInProgress = true
        val rawCameraId = currentCameraId()
        val rawName = filename("IMG_RAW", "dng")
        val rawFile = File(File(context.getExternalFilesDir(null), "raw").apply { mkdirs() }, rawName)
        val wantJpeg = photoSettings.rawJpeg
        val jpegName = if (wantJpeg) filename("IMG", "jpg") else null
        val jpegFile = jpegName?.let { File(context.getExternalFilesDir(null), it) }

        stopVideoRecording()
        cameraProvider?.unbindAll()
        imageCapture = null
        videoCapture = null
        camera = null
        // Give CameraX a moment to fully release the camera device before
        // opening it directly with Camera2, otherwise openCamera can race.
        delay(250)

        val displayRotation = lastPreviewView?.display?.rotation ?: Surface.ROTATION_0
        val displayDeg = when (displayRotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        val sensorDeg = capabilities.sensorOrientation
        val jpegOrientation = if (isFrontCameraActive()) {
            (sensorDeg + displayDeg) % 360
        } else {
            ((sensorDeg - displayDeg) % 360 + 360) % 360
        }
        val manualRaw = photoSettings.isManualExposure
        val rawIso = if (manualRaw) {
            if (photoSettings.mode == PhotoMode.S) lastMeteredIso ?: photoSettings.iso
            else photoSettings.iso
        } else {
            null
        }
        val rawConfig = RawCaptureConfig(
            iso = rawIso,
            shutterNs = if (manualRaw) photoSettings.shutterNs else null,
            afMode = afModeFor(photoSettings.afMode),
            focusDiopters = if (photoSettings.afMode == AfMode.MF) photoSettings.focusDiopters else null,
            awbMode = awbModeFor(photoSettings.whiteBalance),
            evSteps = photoSettings.evSteps,
            jpegQuality = photoSettings.jpegQuality,
            orientationDegrees = jpegOrientation,
            flashMode = when (photoSettings.flash) {
                FlashSetting.AUTO -> 1
                FlashSetting.ON -> 2
                else -> 0
            }
        )

        try {
            val result = suspendCancellableCoroutine<Pair<File, File?>> { continuation ->
                val rawManager = Camera2RawCaptureManager(context)
                if (jpegFile != null) {
                    rawManager.captureRawAndJpeg(
                        rawFile = rawFile,
                        jpegFile = jpegFile,
                        onSuccess = { raw, jpeg ->
                            if (continuation.isActive) continuation.resume(raw to jpeg)
                        },
                        onError = { message ->
                            if (continuation.isActive) {
                                continuation.resumeWithException(IllegalStateException(message))
                            }
                        },
                        cameraId = rawCameraId,
                        config = rawConfig
                    )
                } else {
                    rawManager.captureRawDng(
                        rawFile = rawFile,
                        onSuccess = { raw ->
                            if (continuation.isActive) continuation.resume(raw to null)
                        },
                        onError = { message ->
                            if (continuation.isActive) {
                                continuation.resumeWithException(IllegalStateException(message))
                            }
                        },
                        cameraId = rawCameraId,
                        config = rawConfig
                    )
                }
            }

            val (raw, jpeg) = result
            val rawUri = withContext(Dispatchers.IO) { publishRawToGallery(raw, rawName) }
            runCatching { raw.delete() }
            if (rawUri != null) {
                mainExecutor.execute { onRawSaved?.invoke(rawUri, rawName) }
            } else {
                mainExecutor.execute { onRawError?.invoke("RAW saved locally; gallery insert failed") }
            }

            if (jpeg != null && jpeg.exists() && jpegName != null) {
                val jpegProcessed = withContext(Dispatchers.IO) {
                    runCatching { processCapturedFile(jpeg) }.getOrElse {
                        Log.e(TAG, "RAW+JPEG processing failed; publishing original", it)
                        jpeg
                    }
                }
                val jpegUri = withContext(Dispatchers.IO) { publishPhotoToGallery(jpegProcessed, jpegName) }
                if (jpegProcessed.absolutePath != jpeg.absolutePath) runCatching { jpegProcessed.delete() }
                runCatching { jpeg.delete() }
                if (jpegUri != null) {
                    mainExecutor.execute { onPhotoSaved?.invoke(jpegUri, jpegName) }
                } else {
                    mainExecutor.execute { onPhotoError?.invoke("JPEG from RAW+JPEG saved locally; gallery insert failed") }
                }
            }
        } finally {
            captureInProgress = false
            mainExecutor.execute { rebindPhotoModeInternal() }
        }
    }

    // ---------------------------------------------------------------------
    // Image processing
    // ---------------------------------------------------------------------

    private fun shouldProcessImage(): Boolean {
        return filter.id != FilterLibrary.NATURAL.id ||
            filterIntensity != 1.0f ||
            lut != null ||
            cubeLut != null ||
            smoothCamFilter != SmoothCamFilter.NONE ||
            fakeLog ||
            aiSettings.enabled ||
            nightMode ||
            photoSettings.nightEnabled ||
            portraitMode ||
            cinematicMode ||
            captureGrade?.isIdentity == false ||
            photoSettings.watermarkEnabled ||
            watermarkConfig.enabled
    }

    private fun processCapturedFile(source: File): File {
        val aspect = photoSettings.aspect
        if (!shouldProcessImage() && aspect != CaptureAspect.RATIO_1_1) return source

        val decoded = BitmapFactory.decodeFile(source.absolutePath) ?: return source
        var working = rotateByExif(decoded, source)
        if (working !== decoded) decoded.recycle()

        if (aspect == CaptureAspect.RATIO_1_1) {
            val side = min(working.width, working.height)
            if (side > 0 && (working.width != side || working.height != side)) {
                val cropped = Bitmap.createBitmap(
                    working,
                    (working.width - side) / 2,
                    (working.height - side) / 2,
                    side,
                    side
                )
                working.recycle()
                working = cropped
            }
        }

        // Bitmaps decoded from JPEG files are immutable; processing (LUT,
        // filters) writes pixels in place, so work on a mutable copy.
        if (!working.isMutable) {
            val mutableCopy = working.copy(Bitmap.Config.ARGB_8888, true)
            if (mutableCopy != null && mutableCopy !== working) {
                working.recycle()
                working = mutableCopy
            }
        }

        val processed = applyPostProcessing(working)
        val output = File(context.getExternalFilesDir(null), "processed_${source.name}")
        FileOutputStream(output).use { out ->
            processed.compress(Bitmap.CompressFormat.JPEG, photoSettings.jpegQuality, out)
        }
        processed.recycle()
        return output
    }

    private fun applyPostProcessing(source: Bitmap): Bitmap {
        var result = source

        if (filter.id != FilterLibrary.NATURAL.id || filterIntensity != 1.0f) {
            val width = result.width
            val height = result.height
            val pixels = IntArray(width * height)
            result.getPixels(pixels, 0, width, 0, 0, width, height)
            var processedPixels = filterEngine.applyFilterToFrame(pixels, filter, filterIntensity)
            lut?.let { processedPixels = filterEngine.applyLutToFrame(processedPixels, it) }
            val filtered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            filtered.setPixels(processedPixels, 0, width, 0, 0, width, height)
            result.recycle()
            result = filtered
        }

        SmoothCamFilters.applyToBitmap(result, smoothCamFilter)
        if (fakeLog) SmoothCamFilters.applyFakeLog(result)
        cubeLut?.applyToBitmap(result, lutAmount)

        if (aiSettings.enabled) {
            val enhanced = aiProcessor.enhance(result, aiSettings)
            if (enhanced !== result) {
                result.recycle()
                result = enhanced
            }
        }

        if (nightMode || photoSettings.nightEnabled) {
            val night = nightModeProcessor.processNightMode(
                result,
                NightModeSettings(
                    enabled = true,
                    brightness = 0.8f,
                    noiseReduction = 0.7f,
                    colorBoost = 0.6f,
                    shadowDetail = 0.8f
                )
            )
            if (night !== result) {
                result.recycle()
                result = night
            }
        }

        if (cinematicMode || portraitMode) {
            val cinematic = SmoothCamCinematic.applyPortrait(
                source = result,
                focusX = focusX,
                focusY = focusY,
                fNumber = fNumber,
                edgeSoftness = edgeSoftness,
                bokehStyle = bokehStyle
            )
            if (cinematic !== result) {
                result.recycle()
                result = cinematic
            }
        }

        captureGrade?.takeIf { !it.isIdentity }?.let { grade ->
            val graded = ColorGradingEngine.apply(result, grade)
            if (graded !== result) {
                result.recycle()
                result = graded
            }
        }

        if (photoSettings.watermarkEnabled || watermarkConfig.enabled) {
            val config = watermarkConfig.copy(
                enabled = true,
                timeInfo = SmoothCamWatermark.formatTimestampNow(),
                frameTime = SmoothCamWatermark.formatFrameTimestampNow()
            )
            val watermarked = SmoothCamWatermark.apply(result, config)
            if (watermarked !== result) {
                result.recycle()
                result = watermarked
            }
        }

        return result
    }

    private fun mergeHdrFiles(files: List<File>, name: String): File? {
        if (files.size != 3) return null
        var frames = files.mapNotNull { decodeSampledRotated(it, HDR_MAX_DIMENSION) }
        if (frames.size != 3) {
            frames.forEach { runCatching { it.recycle() } }
            return null
        }
        val width = frames[1].width
        val height = frames[1].height
        if (width <= 0 || height <= 0) {
            frames.forEach { runCatching { it.recycle() } }
            return null
        }
        frames = frames.map { frame ->
            if (frame.width == width && frame.height == height) {
                frame
            } else {
                val scaled = Bitmap.createScaledBitmap(frame, width, height, true)
                frame.recycle()
                scaled
            }
        }
        val merged = HDRProcessor().mergeExposures(
            ExposureBracket(frames[0], frames[1], frames[2]),
            HDRSettings(
                enabled = true,
                strength = 1f,
                ghostRemoval = true,
                toneMapping = ToneMappingMode.LOCAL,
                colorCorrection = true
            )
        ).bitmap
        frames.forEach { runCatching { it.recycle() } }

        val processed = applyPostProcessing(merged)
        val output = writeTempBitmap(processed, name)
        processed.recycle()
        return output
    }

    private fun writeTempBitmap(bitmap: Bitmap, name: String): File {
        val output = File(context.getExternalFilesDir(null), name)
        FileOutputStream(output).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, photoSettings.jpegQuality, out)
        }
        return output
    }

    private fun decodeSampledRotated(file: File, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDimension) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val rotated = rotateByExif(decoded, file)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    private fun rotateByExif(bitmap: Bitmap, file: File): Bitmap {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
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

    private fun filename(prefix: String, extension: String): String =
        "${prefix}_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(System.currentTimeMillis())}.$extension"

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

    // ---------------------------------------------------------------------
    // Camera switching / lifecycle
    // ---------------------------------------------------------------------

    fun switchCamera() {
        if (isRecordingVideo) stopVideoRecording()
        cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        softEis.reset()
        softEis.setFrontCamera(isFrontCameraActive())
        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        if (activeUseCase == ActiveUseCase.VIDEO) {
            bindVideoMode(owner, previewView)
        } else {
            bindPhotoMode(owner, previewView)
        }
    }

    fun enterVideoMode() {
        if (activeUseCase == ActiveUseCase.VIDEO && videoCapture != null) return
        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        bindVideoMode(owner, previewView)
    }

    fun enterPhotoMode() {
        if (activeUseCase == ActiveUseCase.PHOTO && imageCapture != null) return
        stopVideoRecording()
        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
        bindPhotoMode(owner, previewView)
    }

    fun rebindPhotoMode() {
        stopVideoRecording()
        rebindPhotoModeInternal()
    }

    fun rebindVideoMode() {
        rebindVideoModeInternal()
    }

    fun isFrontCameraActive(): Boolean =
        cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA

    fun shutdown() {
        try {
            camera?.cameraControl?.enableTorch(false)
        } catch (_: Exception) {
        }
        stopFocusPull()
        stopVideoRecording()
        statsJob?.cancel()
        statsJob = null
        softEis.stop()
        runCatching { cameraProvider?.unbindAll() }
        camera = null
        imageCapture = null
        videoCapture = null
        managerScope.cancel()
        cameraExecutor.shutdown()
        analysisExecutor.shutdown()
    }

    // ---------------------------------------------------------------------
    // Video recording
    // ---------------------------------------------------------------------

    fun startVideoRecording() {
        if (isRecordingVideo || currentRecording != null) return
        if (activeUseCase != ActiveUseCase.VIDEO || videoCapture == null) {
            val owner = lastLifecycleOwner ?: return
            val previewView = lastPreviewView ?: return
            bindVideoMode(owner, previewView)
        }
        val video = videoCapture ?: return
        startVideoRecordingWith(video)
    }

    private fun startVideoRecordingWith(video: VideoCapture<Recorder>) {
        val outputDir = File(context.getExternalFilesDir(null), "videos").apply { mkdirs() }
        val name = filename("VID", "mp4")
        val videoFile = File(outputDir, name)
        videoTempFile = videoFile
        val outputOptions = FileOutputOptions.Builder(videoFile).build()

        try {
            var pending = video.output.prepareRecording(context, outputOptions)
            val audioGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (videoSettings.audioEnabled && audioGranted) {
                pending = pending.withAudioEnabled()
            }
            recordingStartedAt = SystemClock.elapsedRealtime()
            pausedTotalMs = 0L
            pauseStartedAt = 0L
            isPausedVideo = false
            isRecordingVideo = true
            currentRecording = pending.start(mainExecutor) { event ->
                onVideoEvent(event, name, videoFile)
            }
            startStatsTicker()
            emitStats()
        } catch (exc: Exception) {
            Log.e(TAG, "Video recording failed to start", exc)
            isRecordingVideo = false
            currentRecording = null
            videoTempFile = null
            stopStatsTicker()
            onVideoError?.invoke("Video recording failed: ${exc.message}")
        }
    }

    private fun onVideoEvent(event: VideoRecordEvent, name: String, videoFile: File) {
        when (event) {
            is VideoRecordEvent.Start -> {
                isRecordingVideo = true
                emitStats()
            }
            is VideoRecordEvent.Status -> {
                emitStats(
                    durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L,
                    fileSize = event.recordingStats.numBytesRecorded
                )
            }
            is VideoRecordEvent.Pause -> {
                isPausedVideo = true
                pauseStartedAt = SystemClock.elapsedRealtime()
                emitStats()
            }
            is VideoRecordEvent.Resume -> {
                if (pauseStartedAt > 0L) {
                    pausedTotalMs += SystemClock.elapsedRealtime() - pauseStartedAt
                    pauseStartedAt = 0L
                }
                isPausedVideo = false
                emitStats()
            }
            is VideoRecordEvent.Finalize -> {
                isRecordingVideo = false
                isPausedVideo = false
                currentRecording = null
                stopStatsTicker()
                val hasError = event.hasError()
                if (!hasError && videoFile.exists() && videoFile.length() > 0) {
                    val published = publishVideoToGallery(videoFile, name)
                    if (published != null) {
                        runCatching { videoFile.delete() }
                        onVideoSaved?.invoke(published, name)
                        emitStats(uri = published)
                    } else {
                        onVideoError?.invoke("Video saved locally; gallery insert failed")
                        emitStats(error = "Gallery insert failed")
                    }
                } else {
                    onVideoError?.invoke("Video recording failed: ${event.error}")
                    emitStats(error = "Recording failed: ${event.error}")
                }
                videoTempFile = null
            }
            else -> Unit
        }
    }

    fun stopVideoRecording() {
        currentRecording?.stop()
        currentRecording = null
        isRecordingVideo = false
        isPausedVideo = false
        stopStatsTicker()
    }

    fun pauseVideoRecording() {
        if (isRecordingVideo && !isPausedVideo) {
            isPausedVideo = true
            pauseStartedAt = SystemClock.elapsedRealtime()
            currentRecording?.pause()
            emitStats()
        }
    }

    fun resumeVideoRecording() {
        if (isRecordingVideo && isPausedVideo) {
            if (pauseStartedAt > 0L) {
                pausedTotalMs += SystemClock.elapsedRealtime() - pauseStartedAt
                pauseStartedAt = 0L
            }
            isPausedVideo = false
            currentRecording?.resume()
            emitStats()
        }
    }

    fun isRecordingVideo(): Boolean = isRecordingVideo

    fun isPausedVideo(): Boolean = isPausedVideo

    fun getRecordingDurationMs(): Long {
        if (!isRecordingVideo || recordingStartedAt == 0L) return 0L
        val now = SystemClock.elapsedRealtime()
        val paused = pausedTotalMs +
            if (isPausedVideo && pauseStartedAt > 0L) now - pauseStartedAt else 0L
        return (now - recordingStartedAt - paused).coerceAtLeast(0L)
    }

    private fun startStatsTicker() {
        statsJob?.cancel()
        statsJob = managerScope.launch {
            while (isActive && isRecordingVideo) {
                emitStats()
                delay(500L)
            }
        }
    }

    private fun stopStatsTicker() {
        statsJob?.cancel()
        statsJob = null
    }

    private fun emitStats(
        durationMs: Long = getRecordingDurationMs(),
        fileSize: Long = videoTempFile?.length() ?: 0L,
        uri: Uri? = null,
        error: String? = null
    ) {
        onRecordingStats?.invoke(
            RecordingStats(
                isRecording = isRecordingVideo,
                isPaused = isPausedVideo,
                durationMs = durationMs,
                fileSizeBytes = fileSize,
                outputUri = uri,
                error = error
            )
        )
    }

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

    // ---------------------------------------------------------------------
    // Callbacks
    // ---------------------------------------------------------------------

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
}
