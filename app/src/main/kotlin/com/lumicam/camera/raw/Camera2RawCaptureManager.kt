package com.lumicam.camera.raw

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.DngCreator
import android.hardware.camera2.TotalCaptureResult
import android.media.ExifInterface
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream

/**
 * Real RAW_SENSOR -> Adobe DNG capture using Camera2.
 *
 * CameraX 1.3.1 does not expose RAW output, so this manager must be called while
 * CameraX is unbound. The caller rebinds CameraX after [onSuccess]/[onError].
 *
 * Capture sequence is a real still-camera sequence:
 *  1. Open camera and build RAW (+ optional JPEG) + small YUV preview outputs.
 *  2. Run a repeating preview request and wait for AE/AF convergence.
 *  3. Optionally run an AE precapture trigger before a flash still.
 *  4. Send TEMPLATE_STILL_CAPTURE with the user's ISO/shutter/WB/AF settings.
 *  5. Write the RAW frame with DngCreator and the real JPEG bytes.
 *
 * The preview output is only used for metering/convergence; it is never saved.
 */
class Camera2RawCaptureManager(private val context: Context) {

    private companion object {
        const val TAG = "LUMICAM_RAW"
        const val SETTLE_TIMEOUT_MS = 2800L
        const val PRECAPTURE_TIMEOUT_MS = 900L
        const val HARD_TIMEOUT_MS = 6000L
    }

    private val mainExecutor = ContextCompat.getMainExecutor(context)

    @SuppressLint("MissingPermission")
    fun captureRawDng(
        rawFile: File,
        onSuccess: (File) -> Unit,
        onError: (String) -> Unit,
        cameraId: String? = null,
        config: RawCaptureConfig = RawCaptureConfig()
    ) {
        capture(
            rawFile = rawFile,
            jpegFile = null,
            onSuccess = { raw, _ -> onSuccess(raw) },
            onError = onError,
            cameraId = cameraId,
            config = config
        )
    }

    @SuppressLint("MissingPermission")
    fun captureRawAndJpeg(
        rawFile: File,
        jpegFile: File,
        onSuccess: (File, File?) -> Unit,
        onError: (String) -> Unit,
        cameraId: String? = null,
        config: RawCaptureConfig = RawCaptureConfig()
    ) {
        capture(
            rawFile = rawFile,
            jpegFile = jpegFile,
            onSuccess = onSuccess,
            onError = onError,
            cameraId = cameraId,
            config = config
        )
    }

    @SuppressLint("MissingPermission")
    private fun capture(
        rawFile: File,
        jpegFile: File?,
        onSuccess: (File, File?) -> Unit,
        onError: (String) -> Unit,
        cameraId: String?,
        config: RawCaptureConfig
    ) {
        val cameraService = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val selectedCameraId = cameraId ?: chooseCameraId(cameraService)
        if (selectedCameraId == null) {
            mainExecutor.execute { onError("No camera available for RAW capture") }
            return
        }

        val characteristics: CameraCharacteristics = try {
            cameraService.getCameraCharacteristics(selectedCameraId)
        } catch (exc: Exception) {
            mainExecutor.execute { onError("Cannot read RAW camera capabilities: ${exc.message}") }
            return
        }

        val available = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
        if (!available.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)) {
            mainExecutor.execute { onError("This camera does not advertise RAW capability") }
            return
        }

        val streamMap = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val rawSizes: Array<Size> = streamMap?.getOutputSizes(ImageFormat.RAW_SENSOR) ?: emptyArray()
        if (rawSizes.isEmpty()) {
            mainExecutor.execute { onError("This camera has no RAW_SENSOR output size") }
            return
        }
        val jpegSizes: Array<Size> = jpegFile?.let {
            streamMap?.getOutputSizes(ImageFormat.JPEG) ?: emptyArray()
        } ?: emptyArray()
        if (jpegFile != null && jpegSizes.isEmpty()) {
            mainExecutor.execute { onError("This camera has no JPEG output size for RAW+JPEG") }
            return
        }
        val previewSizes: Array<Size> =
            streamMap?.getOutputSizes(ImageFormat.YUV_420_888) ?: emptyArray()
        val previewSize = previewSizes
            .filter { it.width >= 320 && it.height >= 240 }
            .minByOrNull { it.width * it.height }
            ?: previewSizes.minByOrNull { it.width * it.height }
            ?: Size(640, 480)

        val rawSize = rawSizes.maxByOrNull { it.width * it.height }!!
        val jpegSize = jpegFile?.let { jpegSizes.maxByOrNull { w -> w.width * w.height }!! }

        val afAvailable = characteristics
            .get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.toList() ?: emptyList()
        val afMode = if (afAvailable.isEmpty() || afAvailable.contains(config.afMode)) {
            config.afMode
        } else {
            CaptureRequest.CONTROL_AF_MODE_AUTO
        }

        rawFile.parentFile?.mkdirs()
        jpegFile?.parentFile?.mkdirs()

        val rawReader = ImageReader.newInstance(rawSize.width, rawSize.height, ImageFormat.RAW_SENSOR, 2)
        val jpegReader = jpegSize?.let {
            ImageReader.newInstance(it.width, it.height, ImageFormat.JPEG, 2)
        }
        val previewReader = ImageReader.newInstance(
            previewSize.width, previewSize.height, ImageFormat.YUV_420_888, 2
        )

        val handlerThread = HandlerThread("LUMICAM-RAW").apply { start() }
        val handler = Handler(handlerThread.looper)

        var cameraDevice: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var rawImage: Image? = null
        var jpegImage: Image? = null
        var jpegBytes: ByteArray? = null
        var captureResult: TotalCaptureResult? = null
        var finished = false
        var captureStarted = false
        var phase = "settle" // settle -> precapture -> still
        var aeSettled = config.manualExposure
        var afSettled = false
        var configuredAt = 0L
        var lastAeState: Int? = null

        val aeRange = characteristics.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val evSteps = if (aeRange != null) {
            config.evSteps.coerceIn(aeRange.lower, aeRange.upper)
        } else {
            0
        }

        fun cleanup() {
            handler.removeCallbacksAndMessages(null)
            try { rawImage?.close() } catch (_: Exception) {}
            rawImage = null
            try { jpegImage?.close() } catch (_: Exception) {}
            jpegImage = null
            try { rawReader.close() } catch (_: Exception) {}
            try { jpegReader?.close() } catch (_: Exception) {}
            try { previewReader.close() } catch (_: Exception) {}
            try { session?.close() } catch (_: Exception) {}
            try { cameraDevice?.close() } catch (_: Exception) {}
            handlerThread.quitSafely()
        }

        fun fail(message: String) {
            if (finished) return
            finished = true
            cleanup()
            mainExecutor.execute { onError(message) }
        }

        fun tryWriteOutputs() {
            val image = rawImage ?: return
            val result = captureResult ?: return
            if (finished) return
            if (jpegFile != null && jpegBytes == null && jpegImage == null) return
            try {
                rawFile.parentFile?.mkdirs()
                val creator = DngCreator(characteristics, result)
                creator.setOrientation(exifOrientation(config.orientationDegrees))
                creator.setDescription("LUMICAM RAW")
                // No setDateTime on DngCreator (API 34): the DNG DateTimeOriginal
                // tag is written from the capture result's sensor timestamp.
                FileOutputStream(rawFile).use { out ->
                    creator.writeImage(out, image)
                }
                if (jpegFile != null) {
                    val bytes = jpegBytes ?: run {
                        val plane = jpegImage?.planes?.firstOrNull()
                            ?: error("JPEG image has no planes")
                        val buffer = plane.buffer
                        val data = ByteArray(buffer.remaining())
                        buffer.get(data)
                        data
                    }
                    jpegFile.parentFile?.mkdirs()
                    FileOutputStream(jpegFile).use { out -> out.write(bytes) }
                }
                finished = true
                cleanup()
                mainExecutor.execute { onSuccess(rawFile, jpegFile?.takeIf { it.exists() }) }
            } catch (exc: Exception) {
                fail("RAW/JPEG write failed: ${exc.message}")
            }
        }

        fun applyCommon(target: CaptureRequest.Builder) {
            // Exposure
            if (config.manualExposure) {
                target.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                target.set(CaptureRequest.SENSOR_SENSITIVITY, config.iso!!)
                target.set(CaptureRequest.SENSOR_EXPOSURE_TIME, config.shutterNs!!)
            } else {
                target.set(CaptureRequest.CONTROL_AE_MODE, when (config.flashMode) {
                    1 -> CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH
                    2 -> CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH
                    else -> CaptureRequest.CONTROL_AE_MODE_ON
                })
                target.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, evSteps)
            }
            // White balance / focus
            target.set(CaptureRequest.CONTROL_AWB_MODE, config.awbMode)
            target.set(CaptureRequest.CONTROL_AF_MODE, afMode)
            if (afMode == CaptureRequest.CONTROL_AF_MODE_OFF && config.focusDiopters != null) {
                target.set(CaptureRequest.LENS_FOCUS_DISTANCE, config.focusDiopters)
            }
        }

        fun startStillCapture() {
            if (finished || captureStarted) return
            captureStarted = true
            phase = "still"
            val captureSession = session ?: run { fail("RAW session lost"); return }
            try {
                captureSession.stopRepeating()
                val request = cameraDevice!!.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                request.addTarget(rawReader.surface)
                jpegReader?.let { request.addTarget(it.surface) }
                applyCommon(request)
                if (config.flashMode != 0) {
                    request.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_SINGLE)
                } else {
                    request.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                }
                request.set(CaptureRequest.JPEG_QUALITY, config.jpegQuality.coerceIn(70, 100).toByte())
                request.set(CaptureRequest.JPEG_ORIENTATION, config.orientationDegrees)
                captureSession.capture(
                    request.build(),
                    object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(
                            s: CameraCaptureSession,
                            r: CaptureRequest,
                            result: TotalCaptureResult
                        ) {
                            captureResult = result
                            tryWriteOutputs()
                        }

                        override fun onCaptureFailed(
                            s: CameraCaptureSession,
                            r: CaptureRequest,
                            failure: android.hardware.camera2.CaptureFailure
                        ) {
                            fail("RAW capture failed: ${failure.reason}")
                        }
                    },
                    handler
                )
            } catch (exc: Exception) {
                fail("RAW request failed: ${exc.message}")
            }
        }

        fun beginPrecapture() {
            if (finished || captureStarted) return
            if (phase != "settle") return
            phase = "precapture"
            val captureSession = session ?: run { fail("RAW session lost"); return }
            try {
                captureSession.stopRepeating()
                val request = cameraDevice!!.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                request.addTarget(previewReader.surface)
                applyCommon(request)
                request.set(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER_START)
                captureSession.capture(
                    request.build(),
                    object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(
                            s: CameraCaptureSession,
                            r: CaptureRequest,
                            result: TotalCaptureResult
                        ) {
                            val state = result.get(CaptureResult.CONTROL_AE_STATE)
                            lastAeState = state
                            if (state == CaptureResult.CONTROL_AE_STATE_CONVERGED ||
                                state == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED ||
                                state == CaptureResult.CONTROL_AE_STATE_LOCKED
                            ) {
                                startStillCapture()
                            }
                        }
                    },
                    handler
                )
                handler.postDelayed({ startStillCapture() }, PRECAPTURE_TIMEOUT_MS)
            } catch (exc: Exception) {
                // Precapture is an optimisation; still try the real capture.
                Log.w(TAG, "Precapture failed, capturing directly", exc)
                startStillCapture()
            }
        }

        fun proceedWhenSettled() {
            if (finished || captureStarted || phase != "settle") return
            val now = SystemClock.elapsedRealtime()
            val timeout = now - configuredAt >= SETTLE_TIMEOUT_MS
            if (!timeout && !(aeSettled && afSettled)) return
            if (config.flashMode != 0 && !config.manualExposure && !timeout) {
                beginPrecapture()
            } else {
                startStillCapture()
            }
        }

        rawReader.setOnImageAvailableListener({ reader ->
            try {
                rawImage = reader.acquireLatestImage()
                tryWriteOutputs()
            } catch (exc: Exception) {
                fail("RAW image read failed: ${exc.message}")
            }
        }, handler)

        jpegReader?.setOnImageAvailableListener({ reader ->
            try {
                val image = reader.acquireLatestImage()
                jpegImage = image
                val plane = image?.planes?.firstOrNull()
                if (plane != null) {
                    val buffer = plane.buffer
                    val data = ByteArray(buffer.remaining())
                    buffer.get(data)
                    jpegBytes = data
                }
                tryWriteOutputs()
            } catch (exc: Exception) {
                fail("JPEG image read failed: ${exc.message}")
            }
        }, handler)

        previewReader.setOnImageAvailableListener({ reader ->
            // Drain metering frames; they are never saved.
            try { reader.acquireLatestImage()?.close() } catch (_: Exception) {}
        }, handler)

        try {
            cameraService.openCamera(selectedCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    try {
                        val surfaces = mutableListOf(rawReader.surface, previewReader.surface)
                        jpegReader?.let { surfaces.add(it.surface) }
                        camera.createCaptureSession(
                            surfaces,
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(captureSession: CameraCaptureSession) {
                                    session = captureSession
                                    configuredAt = SystemClock.elapsedRealtime()
                                    try {
                                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                                        request.addTarget(previewReader.surface)
                                        applyCommon(request)
                                        request.set(CaptureRequest.CONTROL_AF_MODE, afMode)
                                        captureSession.setRepeatingRequest(
                                            request.build(),
                                            object : CameraCaptureSession.CaptureCallback() {
                                                override fun onCaptureCompleted(
                                                    s: CameraCaptureSession,
                                                    r: CaptureRequest,
                                                    result: TotalCaptureResult
                                                ) {
                                                    if (captureStarted || finished) return
                                                    val ae = result.get(CaptureResult.CONTROL_AE_STATE)
                                                    val af = result.get(CaptureResult.CONTROL_AF_STATE)
                                                    lastAeState = ae
                                                    aeSettled = config.manualExposure ||
                                                        ae == null ||
                                                        ae == CaptureResult.CONTROL_AE_STATE_CONVERGED ||
                                                        ae == CaptureResult.CONTROL_AE_STATE_LOCKED ||
                                                        ae == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED
                                                    afSettled = when (afMode) {
                                                        CaptureRequest.CONTROL_AF_MODE_OFF -> true
                                                        CaptureRequest.CONTROL_AF_MODE_AUTO ->
                                                            af == CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED ||
                                                                af == CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED ||
                                                                af == null
                                                        else ->
                                                            af == CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED ||
                                                                af == CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED
                                                    }
                                                    proceedWhenSettled()
                                                }
                                            },
                                            handler
                                        )

                                        // AF-S needs an explicit trigger once the loop is running.
                                        if (afMode == CaptureRequest.CONTROL_AF_MODE_AUTO) {
                                            val trigger = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                                            trigger.addTarget(previewReader.surface)
                                            applyCommon(trigger)
                                            trigger.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
                                            captureSession.capture(
                                                trigger.build(),
                                                object : CameraCaptureSession.CaptureCallback() {},
                                                handler
                                            )
                                        }
                                        // Safety net: never leave the user stuck on a flat scene.
                                        handler.postDelayed({
                                            if (!captureStarted && !finished) {
                                                startStillCapture()
                                            }
                                        }, HARD_TIMEOUT_MS)
                                    } catch (exc: Exception) {
                                        fail("RAW request failed: ${exc.message}")
                                    }
                                }

                                override fun onConfigureFailed(session: CameraCaptureSession) {
                                    fail("RAW capture session configuration failed")
                                }
                            },
                            handler
                        )
                    } catch (exc: Exception) {
                        fail("RAW session failed: ${exc.message}")
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    fail("Camera disconnected during RAW capture")
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    fail("Camera error during RAW capture: $error")
                }
            }, handler)
        } catch (exc: Exception) {
            fail("Cannot open camera for RAW capture: ${exc.message}")
        }
    }

    private fun exifOrientation(degrees: Int): Int = when (((degrees % 360) + 360) % 360) {
        90 -> ExifInterface.ORIENTATION_ROTATE_90
        180 -> ExifInterface.ORIENTATION_ROTATE_180
        270 -> ExifInterface.ORIENTATION_ROTATE_270
        else -> ExifInterface.ORIENTATION_NORMAL
    }

    private fun chooseCameraId(cameraService: CameraManager): String? {
        return try {
            cameraService.cameraIdList.firstOrNull { id ->
                val characteristics = cameraService.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraService.cameraIdList.firstOrNull()
        } catch (_: Exception) {
            null
        }
    }
}
