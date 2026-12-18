package com.lumicam.camera.engine

import android.hardware.camera2.CaptureResult
import android.net.Uri
import com.lumicam.camera.manual.WhiteBalanceMode
import com.lumicam.camera.video.VideoFrameRate
import com.lumicam.camera.video.VideoResolution
import com.lumicam.processing.stabilization.StabilizationMode

/** Photo exposure workflow. */
enum class PhotoMode(val label: String, val description: String) {
    AUTO("AUTO", "Fully automatic exposure"),
    P("P", "Program AE with exposure compensation"),
    S("S", "Shutter priority using the last metered ISO"),
    M("M", "Manual ISO and shutter speed")
}

enum class AfMode(val label: String) {
    AF_S("AF-S"),
    AF_C("AF-C"),
    MF("MF")
}

/**
 * Size / pattern of the active AF area.
 *
 * These are visualisations of the real Camera2 AF state plus the real active
 * metering region. Android on this device reports one AF region, so the
 * multi-point patterns are a truthful software view of the AF area, not a
 * per-point physical sensor readout.
 */
enum class AfArea(val label: String, val description: String) {
    WIDE("WIDE", "Full-frame AF area"),
    ZONE("ZONE", "AF zone around the metering point"),
    SPOT("SPOT", "Small centre AF spot"),
    TRACK("TRACK", "AF array follows the detected subject")
}

/**
 * Grid layout of the AF point markers drawn inside the active AF area.
 * Freely selectable (1x1 … 5x3); the markers visualize the single real AF
 * region this device exposes, so this chooses the cluster shape, not extra
 * physical sensor points.
 */
enum class AfPattern(val label: String, val cols: Int, val rows: Int) {
    P_1X1("1x1", 1, 1),
    P_1X2("1x2", 1, 2),
    P_2X2("2x2", 2, 2),
    P_3X2("3x2", 3, 2),
    P_3X3("3x3", 3, 3),
    P_5X3("5x3", 5, 3)
}

/** Baked video tone mapping profile. */
enum class VideoProfile(
    val label: String,
    val short: String,
    val description: String
) {
    NORMAL("NORMAL", "STD", "Standard camera tone mapping"),
    FLAT("FLAT", "FLAT", "Lower contrast for easier grading"),
    LOG(
        "LUMICAM LOG",
        "LOG",
        "Baked flat log-like tone curve in the recording (not certified S-Log)"
    )
}

enum class FlashSetting(val label: String) {
    OFF("OFF"),
    AUTO("AUTO"),
    ON("ON"),
    TORCH("TORCH")
}

enum class CaptureAspect(val label: String, val legacyRatio: Int) {
    RATIO_4_3("4:3", androidx.camera.core.AspectRatio.RATIO_4_3),
    RATIO_16_9("16:9", androidx.camera.core.AspectRatio.RATIO_16_9),

    /** CameraX has no native 1:1 still aspect; capture 4:3 and center-crop. */
    RATIO_1_1("1:1", androidx.camera.core.AspectRatio.RATIO_4_3);

    /** Visible preview/capture aspect (portrait height / width), used for ViewPort and tap mapping. */
    val viewAspect: Float
        get() = when (this) {
            RATIO_4_3 -> 0.75f
            RATIO_16_9 -> 0.5625f
            RATIO_1_1 -> 1f
        }

    /** Portrait ViewPort ratio as (numerator, denominator) for CameraX ViewPort.Builder. */
    val viewPortRatio: Pair<Int, Int>
        get() = when (this) {
            RATIO_4_3 -> 3 to 4
            RATIO_16_9 -> 9 to 16
            RATIO_1_1 -> 1 to 1
        }
}

enum class PhotoResolution(val label: String, val maxWidth: Int?) {
    MAX("MAX", null),
    MP_12("12 MP", 4000),
    MP_8("8 MP", 3264)
}

/**
 * Hardware-facing photo configuration. Color looks (filters/LUT/grade) are kept
 * outside this class and applied by the processing pipeline.
 */
data class PhotoCaptureSettings(
    val mode: PhotoMode = PhotoMode.AUTO,
    val iso: Int = 100,
    val shutterNs: Long = 16_666_667L,
    val evSteps: Int = 0,
    val whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val afMode: AfMode = AfMode.AF_C,
    val afArea: AfArea = AfArea.TRACK,
    val afPattern: AfPattern = AfPattern.P_3X3,
    val focusDiopters: Float = 0f,
    val flash: FlashSetting = FlashSetting.OFF,
    val aspect: CaptureAspect = CaptureAspect.RATIO_4_3,
    val resolution: PhotoResolution = PhotoResolution.MAX,
    val rawEnabled: Boolean = false,
    val rawJpeg: Boolean = false,
    val hdrEnabled: Boolean = false,
    val nightEnabled: Boolean = false,
    val timerSeconds: Int = 0,
    val jpegQuality: Int = 95,
    val watermarkEnabled: Boolean = false
) {
    val isManualExposure: Boolean get() = mode == PhotoMode.M || mode == PhotoMode.S
}

/** Hardware-facing video configuration. */
data class ProVideoSettings(
    val resolution: VideoResolution = VideoResolution.FHD_1080,
    val frameRate: VideoFrameRate = VideoFrameRate.FPS_30,
    val bitrate: Int = 20_000_000,
    val audioEnabled: Boolean = true,
    /** ISO handled by AE (true) or locked to [iso] (false). */
    val isoAuto: Boolean = true,
    /** Shutter handled automatically (true, follows the frame duration) or locked to [shutterNs] (false). */
    val shutterAuto: Boolean = true,
    val iso: Int = 100,
    val shutterNs: Long = 16_666_667L,
    val evSteps: Int = 0,
    val whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val afMode: AfMode = AfMode.AF_C,
    val afArea: AfArea = AfArea.TRACK,
    val afPattern: AfPattern = AfPattern.P_3X3,
    val focusDiopters: Float = 0f,
    val stabilization: StabilizationMode = StabilizationMode.OFF,
    val videoProfile: VideoProfile = VideoProfile.NORMAL,
    val horizonLock: Boolean = false
) {
    /** True when AE is off because ISO and/or shutter is locked by the user. */
    val manualExposure: Boolean get() = !isoAuto || !shutterAuto
}

/** Snapshot of the current camera's real capabilities. */
data class DeviceCapabilities(
    val cameraId: String = "",
    val facing: Int = 0,
    val isoRange: IntRange = 100..3200,
    val minExposureNs: Long = 100_000L,
    val maxExposureNs: Long = 500_000_000L,
    val evIndexRange: IntRange = 0..0,
    val evStep: Float = 0f,
    val afModes: List<Int> = emptyList(),
    val supportsAutoFocus: Boolean = false,
    val supportsManualFocus: Boolean = false,
    val minimumFocusDiopters: Float = 0f,
    val hasFlash: Boolean = false,
    val hasRaw: Boolean = false,
    val hasVideoStabilization: Boolean = false,
    /** Raw CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES values (0=OFF, 1=ON...). */
    val videoStabilizationModes: List<Int> = emptyList(),
    val hasOpticalStabilization: Boolean = false,
    /** Raw LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION values. */
    val oisModes: List<Int> = emptyList(),
    val maxZoom: Float = 1f,
    val minZoom: Float = 1f,
    val focalLengths: List<Float> = emptyList(),
    val fpsRanges: List<IntRange> = emptyList(),
    val supportedPhotoSizes: List<Pair<Int, Int>> = emptyList(),
    val supportedVideoSizes: List<Pair<Int, Int>> = emptyList(),
    /** Clockwise rotation needed to make the sensor buffer upright. */
    val sensorOrientation: Int = 0,
    /** 0 when the camera does not advertise the contrast-curve tone map mode. */
    val maxTonemapCurvePoints: Int = 0,
    val supportsContrastCurveTonemap: Boolean = false
) {
    val isoMax: Int get() = isoRange.last.coerceAtLeast(isoRange.first)
    fun supportsFps(fps: Int): Boolean =
        fpsRanges.isEmpty() || fpsRanges.any { fps in it }
}

/** Live capture telemetry read from TotalCaptureResult. */
data class CameraTelemetry(
    val iso: Int? = null,
    val exposureNs: Long? = null,
    val afState: Int = CaptureResult.CONTROL_AF_STATE_INACTIVE,
    val aeState: Int? = null,
    val focusDistanceDiopters: Float? = null,
    val zoomRatio: Float = 1f
) {
    val afLocked: Boolean
        get() = afState == CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED ||
            afState == CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED

    val afScanning: Boolean
        get() = afState == CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN ||
            afState == CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN

    val afFailed: Boolean
        get() = afState == CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED

    val afLabel: String
        get() = when (afState) {
            CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED -> "LOCKED"
            CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED -> "FOCUSED"
            CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN -> "SCANNING"
            CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN -> "SEARCHING"
            CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED -> "NO FOCUS"
            CaptureResult.CONTROL_AF_STATE_INACTIVE -> "READY"
            else -> "AF"
        }
}

data class RecordingStats(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val outputUri: Uri? = null,
    val error: String? = null
)

object ExposureFormat {
    /** Common cinema/photo shutter values in nanoseconds, fastest to slowest. */
    val shutterPresetsNs: List<Long> = listOf(
        1_000_000L,     // 1/1000
        2_500_000L,     // 1/400
        5_000_000L,     // 1/200
        8_333_333L,     // 1/120
        10_000_000L,    // 1/100
        11_111_111L,    // 1/90
        15_625_000L,    // 1/64
        16_666_667L,    // 1/60
        20_833_333L,    // 1/48
        24_000_000L,    // ~1/41.7
        33_333_333L,    // 1/30
        41_666_667L,    // 1/24
        125_000_000L,   // 1/8
        250_000_000L    // 0.25 s
    )

    fun shutterLabel(ns: Long): String {
        if (ns <= 0L) return "AUTO"
        return if (ns >= 1_000_000_000L) {
            "%.2fs".format(ns / 1_000_000_000.0)
        } else {
            "1/${Math.round(1_000_000_000.0 / ns).toInt()}"
        }
    }

    fun shutterAngle(ns: Long, fps: Int): Int {
        if (fps <= 0) return 0
        val frameNs = 1_000_000_000.0 / fps
        return Math.round((ns / frameNs) * 360.0).toInt()
    }

    fun evLabel(evStep: Float, steps: Int): String {
        val value = evStep * steps
        val sign = if (value > 0) "+" else ""
        return "$sign%.1f EV".format(value)
    }

    /**
     * Exposure offset (stops) of a manual ISO/shutter pair against the last
     * auto-metered pair. Positive means brighter than the metered exposure.
     */
    fun evOffset(manualIso: Int, manualNs: Long, meterIso: Int, meterNs: Long): Float {
        if (manualIso <= 0 || meterIso <= 0 || manualNs <= 0L || meterNs <= 0L) return 0f
        val ratio = manualIso.toDouble() * manualNs.toDouble() /
            (meterIso.toDouble() * meterNs.toDouble())
        return kotlin.math.log2(ratio).toFloat()
    }

    fun focusMeters(diopters: Float): String {
        if (diopters <= 0.0001f) return "∞"
        val m = 1f / diopters
        return if (m >= 10f) "%.0f m".format(m) else "%.2f m".format(m)
    }
}
