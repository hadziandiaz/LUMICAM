package com.lumicam.camera.capabilities

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Range
import android.util.SizeF
import kotlin.math.sqrt

data class CameraCapability(
    val cameraId: String,
    val facing: Int, // CameraCharacteristics.LENS_FACING_FRONT or LENS_FACING_BACK
    val focalLengths: FloatArray,
    val sensorSize: SizeF?,
    val maxDigitalZoom: Float,
    val hasAutoFocus: Boolean,
    val hasFlash: Boolean,
    val hasRaw: Boolean,
    val videoStabilization: Boolean,
    val maxVideoFrameRate: Int,
    val supportedVideoSizes: List<Pair<Int, Int>>,
    val opticalStabilization: Boolean,
    val physicalCameraIds: List<String>
)

data class WideFOVInfo(
    val widestFocalLength: Float,
    val widestCameraId: String,
    val fov: Float,
    val cropFactor: Float,
    val recommendation: String
)

class CameraCapabilityDetector(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun detectAllCameras(): List<CameraCapability> {
        val capabilities = mutableListOf<CameraCapability>()
        
        try {
            val cameraIds = cameraManager.cameraIdList
            for (cameraId in cameraIds) {
                val chars = cameraManager.getCameraCharacteristics(cameraId)
                val capability = buildCapability(cameraId, chars)
                capabilities.add(capability)
            }
        } catch (e: Exception) {
            android.util.Log.e("CameraCapabilityDetector", "Error detecting cameras", e)
        }

        return capabilities.sortedBy { it.focalLengths.minOrNull() ?: Float.MAX_VALUE }
    }

    private fun buildCapability(cameraId: String, chars: CameraCharacteristics): CameraCapability {
        val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS) ?: floatArrayOf(0f)
        val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val maxZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f
        val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: 0

        val autoFocusModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
        val hasAutoFocus = autoFocusModes.isNotEmpty() && autoFocusModes.any { it != 0 }

        val flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false

        val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
        val hasRaw = capabilities.contains(2) // CAPABILITY_RAW

        val opticalStab = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION) ?: intArrayOf()
        val opticalStabilization = opticalStab.any { it != 0 }

        val videoStabModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES) ?: intArrayOf()
        val videoStabilization = videoStabModes.isNotEmpty() && videoStabModes.any { it != 0 }

        val streamConfigMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val outputSizes = streamConfigMap?.getOutputSizes(android.media.MediaRecorder::class.java)?.toList() ?: emptyList()
        val videoSizes = outputSizes.map { it.width to it.height }
        val maxFrameRate = streamConfigMap?.getHighSpeedVideoFpsRanges()?.maxByOrNull { it.upper }?.upper ?: 30

        val physicalCameraIds = try {
            chars.physicalCameraIds?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        return CameraCapability(
            cameraId = cameraId,
            facing = facing,
            focalLengths = focalLengths,
            sensorSize = sensorSize,
            maxDigitalZoom = maxZoom,
            hasAutoFocus = hasAutoFocus,
            hasFlash = flashAvailable,
            hasRaw = hasRaw,
            videoStabilization = videoStabilization,
            maxVideoFrameRate = maxFrameRate,
            supportedVideoSizes = videoSizes,
            opticalStabilization = opticalStabilization,
            physicalCameraIds = physicalCameraIds
        )
    }

    fun detectWideFOV(): WideFOVInfo? {
        val cameras = detectAllCameras()
        if (cameras.isEmpty()) return null

        // Find widest camera (smallest focal length)
        val widestCamera = cameras.minByOrNull { it.focalLengths.minOrNull() ?: Float.MAX_VALUE } ?: return null

        val widestFocalLength = widestCamera.focalLengths.minOrNull() ?: return null
        val sensorDiagonal = calculateSensorDiagonal(widestCamera.sensorSize)

        // Calculate field of view using diagonal formula
        // FOV = 2 * atan(diagonalSize / (2 * focalLength))
        val fovRadians = 2 * kotlin.math.atan(sensorDiagonal / (2 * widestFocalLength))
        val fovDegrees = Math.toDegrees(fovRadians.toDouble()).toFloat()

        // Calculate crop factor relative to full frame (43.3mm diagonal)
        val cropFactor = 43.3f / sensorDiagonal

        val recommendation = when {
            fovDegrees >= 110 -> "Excellent wide FOV (${fovDegrees.toInt()}°) - Use for landscape and architectural photography"
            fovDegrees >= 90 -> "Good wide FOV (${fovDegrees.toInt()}°) - Suitable for most general use"
            fovDegrees >= 75 -> "Standard FOV (${fovDegrees.toInt()}°) - Normal to slightly wide"
            else -> "Limited FOV (${fovDegrees.toInt()}°) - Narrow field of view"
        }

        return WideFOVInfo(
            widestFocalLength = widestFocalLength,
            widestCameraId = widestCamera.cameraId,
            fov = fovDegrees,
            cropFactor = cropFactor,
            recommendation = recommendation
        )
    }

    private fun calculateSensorDiagonal(sensorSize: SizeF?): Float {
        if (sensorSize == null) {
            return 5.75f // Default for 1/1.3" sensor (approximate)
        }
        return sqrt((sensorSize.width * sensorSize.width + sensorSize.height * sensorSize.height).toDouble()).toFloat()
    }

    fun getOptimalCameraId(preferWide: Boolean = true): String? {
        val cameras = detectAllCameras()
        
        return if (preferWide) {
            // Find widest camera (back camera with smallest focal length)
            cameras.firstOrNull { it.facing == 1 }?.cameraId // 1 = LENS_FACING_BACK
                ?: cameras.minByOrNull { it.focalLengths.minOrNull() ?: Float.MAX_VALUE }?.cameraId
        } else {
            cameras.firstOrNull { it.facing == 0 }?.cameraId // 0 = LENS_FACING_FRONT
        }
    }

    fun getDiagnosticReport(): String {
        val cameras = detectAllCameras()
        val wideFOV = detectWideFOV()

        val report = StringBuilder()
        report.append("=== CAMERA DIAGNOSTIC REPORT ===\n")
        report.append("Total Cameras: ${cameras.size}\n\n")

        cameras.forEachIndexed { index, camera ->
            report.append("Camera $index (ID: ${camera.cameraId})\n")
            report.append("  Facing: ${if (camera.facing == 0) "Front" else "Back"}\n")
            report.append("  Focal Lengths: ${camera.focalLengths.joinToString(", ") { "%.2f".format(it) }}mm\n")
            report.append("  Sensor Size: ${camera.sensorSize?.let { "%.2f x %.2f".format(it.width, it.height) } ?: "Unknown"}\n")
            report.append("  Max Digital Zoom: %.2f x\n".format(camera.maxDigitalZoom))
            report.append("  Auto Focus: ${if (camera.hasAutoFocus) "Yes" else "No"}\n")
            report.append("  Flash: ${if (camera.hasFlash) "Yes" else "No"}\n")
            report.append("  RAW Support: ${if (camera.hasRaw) "Yes" else "No"}\n")
            report.append("  Optical Stabilization: ${if (camera.opticalStabilization) "Yes" else "No"}\n")
            report.append("  Video Stabilization: ${if (camera.videoStabilization) "Yes" else "No"}\n")
            report.append("  Max Video FPS: ${camera.maxVideoFrameRate}\n")
            if (camera.supportedVideoSizes.isNotEmpty()) {
                report.append("  Video Resolutions: ${camera.supportedVideoSizes.take(5).joinToString(", ") { "${it.first}x${it.second}" }}\n")
            }
            if (camera.physicalCameraIds.isNotEmpty()) {
                report.append("  Physical Cameras: ${camera.physicalCameraIds.joinToString(", ")}\n")
            }
            report.append("\n")
        }

        if (wideFOV != null) {
            report.append("=== WIDE FOV ANALYSIS ===\n")
            report.append("Widest Camera ID: ${wideFOV.widestCameraId}\n")
            report.append("Focal Length: %.2f mm\n".format(wideFOV.widestFocalLength))
            report.append("Field of View: %.1f°\n".format(wideFOV.fov))
            report.append("Crop Factor: %.2f x\n".format(wideFOV.cropFactor))
            report.append("Recommendation: ${wideFOV.recommendation}\n")
        }

        return report.toString()
    }
}
