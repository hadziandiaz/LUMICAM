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
 */
class Camera2RawCaptureManager(private val context: Context) {

    private val mainExecutor = ContextCompat.getMainExecutor(context)

    @SuppressLint("MissingPermission")
    fun captureRawDng(
        outputFile: File,
        onSuccess: (File) -> Unit,
        onError: (String) -> Unit,
        cameraId: String? = null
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

        val size = rawSizes.maxByOrNull { it.width * it.height }!!
        outputFile.parentFile?.mkdirs()

        val imageReader = ImageReader.newInstance(size.width, size.height, ImageFormat.RAW_SENSOR, 1)
        val handlerThread = HandlerThread("LUMICAM-RAW").apply { start() }
        val handler = Handler(handlerThread.looper)

        var cameraDevice: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var pendingImage: Image? = null
        var captureResult: CaptureResult? = null
        var finished = false

        fun cleanup() {
            try { pendingImage?.close() } catch (_: Exception) {}
            pendingImage = null
            try { imageReader.close() } catch (_: Exception) {}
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

        fun tryWriteDng() {
            val image = pendingImage ?: return
            val result = captureResult ?: return
            if (finished) return
            try {
                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use { out ->
                    DngCreator(characteristics, result).writeImage(out, image)
                }
                finished = true
                cleanup()
                mainExecutor.execute { onSuccess(outputFile) }
            } catch (exc: Exception) {
                fail("DNG write failed: ${exc.message}")
            }
        }

        imageReader.setOnImageAvailableListener({ reader ->
            try {
                pendingImage = reader.acquireLatestImage()
                tryWriteDng()
            } catch (exc: Exception) {
                fail("RAW image read failed: ${exc.message}")
            }
        }, handler)

        try {
        cameraService.openCamera(selectedCameraId, object : CameraDevice.StateCallback() {
            override fun onOpened(camera: CameraDevice) {
                cameraDevice = camera
                try {
                    camera.createCaptureSession(
                        listOf(imageReader.surface),
                        object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(captureSession: CameraCaptureSession) {
                                session = captureSession
                                try {
                                    val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                                    request.addTarget(imageReader.surface)
                                    request.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                    request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
                                    request.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)

                                    captureSession.capture(
                                        request.build(),
                                        object : CameraCaptureSession.CaptureCallback() {
                                            override fun onCaptureCompleted(
                                                session: CameraCaptureSession,
                                                request: CaptureRequest,
                                                result: TotalCaptureResult
                                            ) {
                                                captureResult = result
                                                tryWriteDng()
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
