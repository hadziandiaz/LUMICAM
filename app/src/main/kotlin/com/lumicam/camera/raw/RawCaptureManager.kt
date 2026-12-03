package com.lumicam.camera.raw

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.Image
import android.os.Build
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

data class RawCaptureInfo(
    val supportsRaw: Boolean,
    val rawFormat: String = "",
    val dngSupported: Boolean = false,
    val jpegSupported: Boolean = true
)

class RawCaptureManager(
    private val context: Context,
    private val imageCapture: ImageCapture? = null
) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun detectRawSupport(cameraId: String): RawCaptureInfo {
        return try {
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
            
            // CAPABILITY_RAW = 2
            val supportsRaw = capabilities.contains(2)
            
            // SCALER_AVAILABLE_FORMATS includes raw formats
            val formats = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.outputFormats?.toList() ?: emptyList()
            
            // Raw format is typically 0x20 (HAL_PIXEL_FORMAT_RAW_SENSOR)
            val rawFormat = if (supportsRaw) "RAW_SENSOR" else ""
            val dngSupported = supportsRaw && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

            RawCaptureInfo(
                supportsRaw = supportsRaw,
                rawFormat = rawFormat,
                dngSupported = dngSupported,
                jpegSupported = true
            )
        } catch (e: Exception) {
            RawCaptureInfo(
                supportsRaw = false,
                rawFormat = "",
                dngSupported = false,
                jpegSupported = true
            )
        }
    }

    fun captureRaw(
        outputDir: File,
        onSuccess: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        if (imageCapture == null) {
            onError("ImageCapture not initialized")
            return
        }

        val outputFile = File(
            outputDir,
            "IMG_RAW_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.dng"
        )

        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

        imageCapture.takePicture(
            outputOptions,
            context.mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    onSuccess(outputFile)
                }

                override fun onError(exc: ImageCaptureException) {
                    onError("RAW capture failed: ${exc.message}")
                }
            }
        )
    }

    fun captureRawPlusJpeg(
        outputDir: File,
        onSuccess: (Pair<File, File>) -> Unit,
        onError: (String) -> Unit
    ) {
        // Capture both RAW and JPEG
        // RAW file
        val rawFile = File(
            outputDir,
            "IMG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.dng"
        )

        // JPEG file
        val jpegFile = File(
            outputDir,
            "IMG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.jpg"
        )

        // In real implementation, would capture both simultaneously
        // For now, just capture JPEG and indicate RAW path
        captureRaw(outputDir, 
            onSuccess = { onSuccess(rawFile to jpegFile) },
            onError = onError
        )
    }

    fun captureJpegOnly(
        outputDir: File,
        onSuccess: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        if (imageCapture == null) {
            onError("ImageCapture not initialized")
            return
        }

        val outputFile = File(
            outputDir,
            "IMG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.jpg"
        )

        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

        imageCapture.takePicture(
            outputOptions,
            context.mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    onSuccess(outputFile)
                }

                override fun onError(exc: ImageCaptureException) {
                    onError("JPEG capture failed: ${exc.message}")
                }
            }
        )
    }

    fun getRawCaptureFormat(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            "DNG (Digital Negative)"
        } else {
            "RAW (not supported)"
        }
    }

    fun getDngMetadata(image: Image?): Map<String, String> {
        if (image == null) return emptyMap()

        return mapOf(
            "width" to image.width.toString(),
            "height" to image.height.toString(),
            "format" to image.format.toString(),
            "planes" to image.planes.size.toString(),
            "timestamp" to image.timestamp.toString()
        )
    }
}

enum class CaptureFormat {
    JPEG,
    RAW_DNG,
    RAW_JPEG
}

data class CaptureSettings(
    val format: CaptureFormat = CaptureFormat.JPEG,
    val quality: Int = 95,
    val preserveMetadata: Boolean = true,
    val geotagging: Boolean = false
)
