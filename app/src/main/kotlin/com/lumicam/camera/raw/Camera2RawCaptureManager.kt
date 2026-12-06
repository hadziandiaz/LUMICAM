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
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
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
 * RAW+JPEG captures both formats in the same session/request; neither file is a
 * renamed copy of the other.
 */
class Camera2RawCaptureManager(private val context: Context) {

    private val mainExecutor = ContextCompat.getMainExecutor(context)

    @SuppressLint("MissingPermission")
    fun captureRawDng(
        rawFile: File,
        onSuccess: (File) -> Unit,
        onError: (String) -> Unit,
        cameraId: String? = null
    ) {
        capture(
            rawFile = rawFile,
            jpegFile = null,
            onSuccess = { raw, _ -> onSuccess(raw) },
            onError = onError,
            cameraId = cameraId
        )
    }

    @SuppressLint("MissingPermission")
    fun captureRawAndJpeg(
        rawFile: File,
        jpegFile: File,
        onSuccess: (File, File?) -> Unit,
        onError: (String) -> Unit,
        cameraId: String? = null
    ) {
        capture(
            rawFile = rawFile,
            jpegFile = jpegFile,
            onSuccess = onSuccess,
            onError = onError,
            cameraId = cameraId
        )
    }

    @SuppressLint("MissingPermission")
    private fun capture(
        rawFile: File,
        jpegFile: File?,
        onSuccess: (File, File?) -> Unit,
        onError: (String) -> Unit,
        cameraId: String?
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

        val capabilities = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
        if (!capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)) {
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

        val rawSize = rawSizes.maxByOrNull { it.width * it.height }!!
        val jpegSize = if (jpegFile != null) {
            jpegSizes.maxByOrNull { it.width * it.height }!!
        } else {
            null
        }

        rawFile.parentFile?.mkdirs()
        jpegFile?.parentFile?.mkdirs()

        val rawReader = ImageReader.newInstance(rawSize.width, rawSize.height, ImageFormat.RAW_SENSOR, 2)
        val jpegReader = jpegSize?.let {
            ImageReader.newInstance(it.width, it.height, ImageFormat.JPEG, 2)
        }

        val handlerThread = HandlerThread("LUMICAM-RAW").apply { start() }
        val handler = Handler(handlerThread.looper)

        var cameraDevice: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var rawImage: Image? = null
        var jpegImage: Image? = null
        var jpegBytes: ByteArray? = null
        var captureResult: CaptureResult? = null
        var finished = false

        fun cleanup() {
            try { rawImage?.close() } catch (_: Exception) {}
            rawImage = null
            try { jpegImage?.close() } catch (_: Exception) {}
            jpegImage = null
            try { rawReader.close() } catch (_: Exception) {}
            try { jpegReader?.close() } catch (_: Exception) {}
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
                FileOutputStream(rawFile).use { out ->
                    DngCreator(characteristics, result).writeImage(out, image)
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

        try {
            cameraService.openCamera(selectedCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    try {
                        val surfaces = mutableListOf(rawReader.surface)
                        jpegReader?.let { surfaces.add(it.surface) }
                        camera.createCaptureSession(
                            surfaces,
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(captureSession: CameraCaptureSession) {
                                    session = captureSession
                                    try {
                                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                                        request.addTarget(rawReader.surface)
                                        jpegReader?.let { request.addTarget(it.surface) }
                                        request.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                        request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
                                        request.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                                        request.set(CaptureRequest.JPEG_QUALITY, 95.toByte())

                                        captureSession.capture(
                                            request.build(),
                                            object : CameraCaptureSession.CaptureCallback() {
                                                override fun onCaptureCompleted(
                                                    session: CameraCaptureSession,
                                                    request: CaptureRequest,
                                                    result: TotalCaptureResult
                                                ) {
                                                    captureResult = result
                                                    tryWriteOutputs()
                                                }

                                                override fun onCaptureFailed(
                                                    session: CameraCaptureSession,
                                                    request: CaptureRequest,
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
