package com.lumicam.camera.core

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraManager(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var onPhotoSaved: ((File) -> Unit)? = null
    private var onPhotoError: ((String) -> Unit)? = null
    private var lastLifecycleOwner: LifecycleOwner? = null
    private var lastPreviewView: androidx.camera.view.PreviewView? = null

    fun initializeCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: androidx.camera.view.PreviewView,
        onReady: () -> Unit
    ) {
        lastLifecycleOwner = lifecycleOwner
        lastPreviewView = previewView
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        
        cameraProviderFuture.addListener(
            {
                cameraProvider = cameraProviderFuture.get()
                bindCameraPreview(lifecycleOwner, previewView)
                onReady()
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun bindCameraPreview(
        lifecycleOwner: LifecycleOwner,
        previewView: androidx.camera.view.PreviewView
    ) {
        val preview = Preview.Builder()
            .setTargetAspectRatio(androidx.camera.core.AspectRatio.RATIO_16_9)
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        imageCapture = ImageCapture.Builder()
            .setTargetAspectRatio(androidx.camera.core.AspectRatio.RATIO_16_9)
            .setTargetRotation(android.view.Surface.ROTATION_0)
            .build()

        try {
            cameraProvider?.unbindAll()
            cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture
            )
        } catch (exc: Exception) {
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
    }

    fun takePicture() {
        val imageCapture = imageCapture ?: return

        val outputFile = File(
            context.getExternalFilesDir(null),
            "IMG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.jpg"
        )

        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

        imageCapture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    onPhotoSaved?.invoke(outputFile)
                }

                override fun onError(exc: ImageCaptureException) {
                    onPhotoError?.invoke("Photo capture failed: ${exc.message}")
                }
            }
        )
    }

    fun setOnPhotoSaved(callback: (File) -> Unit) {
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
