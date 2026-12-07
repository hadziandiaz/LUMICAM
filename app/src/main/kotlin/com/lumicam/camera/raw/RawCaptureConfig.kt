package com.lumicam.camera.raw

/**
 * Hardware settings applied to a RAW (and optional JPEG) still capture.
 * Values are raw Camera2 request values so the RAW path honours the same
 * user settings as the normal CameraX path.
 */
data class RawCaptureConfig(
    val iso: Int? = null,
    val shutterNs: Long? = null,
    /** CaptureRequest.CONTROL_AF_MODE_* value. */
    val afMode: Int = android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE,
    /** Applied only with CONTROL_AF_MODE_OFF. */
    val focusDiopters: Float? = null,
    /** CaptureRequest.CONTROL_AWB_MODE_* value. */
    val awbMode: Int = android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE_AUTO,
    /** CONTROL_AE_EXPOSURE_COMPENSATION steps (already in device step units). */
    val evSteps: Int = 0,
    val jpegQuality: Int = 95,
    /** JPEG orientation in degrees (already includes sensor orientation). */
    val orientationDegrees: Int = 0,
    /** 0 = off, 1 = auto flash, 2 = always flash. */
    val flashMode: Int = 0
) {
    val manualExposure: Boolean get() = iso != null && shutterNs != null && flashMode == 0
}
