package com.lumicam.camera.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraManager(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainExecutor = ContextCompat.getMainExecutor(context)

    private var onPhotoSaved: ((Uri, String) -> Unit)? = null
    private var onPhotoError: ((String) -> Unit)? = null
    private var onCameraReady: (() -> Unit)? = null
    private var lastLifecycleOwner: LifecycleOwner? = null
    private var lastPreviewView: PreviewView? = null

    fun initializeCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onReady: () -> Unit
    ) {
        lastLifecycleOwner = lifecycleOwner
        lastPreviewView = previewView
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

        val preview = Preview.Builder()
            .setTargetAspectRatio(androidx.camera.core.AspectRatio.RATIO_16_9)
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        imageCapture = ImageCapture.Builder()
            .setTargetAspectRatio(androidx.camera.core.AspectRatio.RATIO_16_9)
            .setTargetRotation(rotation)
            .build()

        try {
            cameraProvider?.unbindAll()
            camera = cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture
            )
        } catch (exc: Exception) {
            camera = null
            onPhotoError?.invoke("Failed to bind camera: ${exc.message}")
        }
    }

    fun switchCamera() {
        cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val owner = lastLifecycleOwner ?: return
        val previewView = lastPreviewView ?: return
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

    fun takePicture() {
        val capture = imageCapture
        if (capture == null) {
            onPhotoError?.invoke("Camera is not ready yet")
            return
        }

        val name = "IMG_${
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        }.jpg"

        // Save into the public Pictures/LUMICAM folder so the system gallery sees it.
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/LUMICAM"
            )
        }

        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri: Uri? = try {
            context.contentResolver.insert(collection, values)
        } catch (exc: Exception) {
            null
        }

        if (uri == null) {
            onPhotoError?.invoke("Could not create image file")
            return
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            uri,
            values
        ).build()

        capture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    // Callback arrives on a background thread; UI work must run on main.
                    mainExecutor.execute {
                        onPhotoSaved?.invoke(uri, name)
                    }
                }

                override fun onError(exc: ImageCaptureException) {
                    try {
                        context.contentResolver.delete(uri, null, null)
                    } catch (_: Exception) {
                        // Ignore cleanup failures.
                    }
                    mainExecutor.execute {
                        onPhotoError?.invoke("Photo capture failed: ${exc.message}")
                    }
                }
            }
        )
    }

    fun setOnPhotoSaved(callback: (Uri, String) -> Unit) {
        onPhotoSaved = callback
    }

    fun setOnPhotoError(callback: (String) -> Unit) {
        onPhotoError = callback
    }

    fun shutdown() {
        cameraExecutor.shutdown()
    }

    fun isFrontCameraActive(): Boolean {
        return cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA
    }
}
