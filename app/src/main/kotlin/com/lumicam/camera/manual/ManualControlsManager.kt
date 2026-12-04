package com.lumicam.camera.manual

import androidx.camera.core.CameraControl
import androidx.camera.core.ExposureState
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.max
import kotlin.math.min

data class ManualControlLimits(
    val isoRange: IntRange,
    val exposureRange: IntRange,  // EV (exposure value) in units of 1/100 EV
    val focusRange: ClosedFloatingPointRange<Float>
)

data class ManualControlState(
    val iso: Int = 100,
    val exposureCompensation: Int = 0,  // in units of 1/100 EV
    val focusDistance: Float = 0f,       // 0 = infinite focus, >0 = focus distance in meters
    val isAutoFocus: Boolean = true,
    val whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO
)

enum class WhiteBalanceMode(val value: Float) {
    AUTO(0f),
    INCANDESCENT(2700f),    // Warm (2700K)
    FLUORESCENT(4000f),      // Neutral white (4000K)
    DAYLIGHT(5500f),         // Daylight (5500K)
    CLOUDY(6500f),           // Overcast (6500K)
    SHADE(7500f)             // Shade (7500K)
}

class ManualControlsManager(
    private val cameraControl: CameraControl,
    private val exposureState: ExposureState
) {

    private var currentState = ManualControlState()
    private val limits = ManualControlLimits(
        isoRange = IntRange(50, 3200),
        exposureRange = IntRange(-200, 200),  // -2 to +2 EV
        focusRange = 0.1f..Float.MAX_VALUE
    )

    init {
        currentState = ManualControlState(
            iso = 100,
            exposureCompensation = 0,
            focusDistance = 0f,
            isAutoFocus = true,
            whiteBalance = WhiteBalanceMode.AUTO
        )
    }

    /**
     * Set ISO (ISO speed)
     * Note: Actual ISO control requires Camera2 API integration
     * This sets it in the state for now
     */
    fun setISO(iso: Int): Boolean {
        val constrainedISO = max(limits.isoRange.first, min(iso, limits.isoRange.last))
        currentState = currentState.copy(iso = constrainedISO)
        return true
    }

    /**
     * Get current ISO
     */
    fun getISO(): Int = currentState.iso

    /**
     * Get ISO range
     */
    fun getISORanges(): IntRange = limits.isoRange

    /**
     * Set exposure compensation
     * @param ev Exposure value in units of 1/100 EV
     *           Example: 100 = +1.0 EV, -100 = -1.0 EV
     */
    fun setExposureCompensation(ev: Int): ListenableFuture<Void> {
        val constrainedEV = max(limits.exposureRange.first, min(ev, limits.exposureRange.last))
        currentState = currentState.copy(exposureCompensation = constrainedEV)
        
        // Convert from 1/100 EV to rational steps (usually 1/3 EV)
        val step = exposureState.exposureCompensationStep
        val stepFloat = step.toFloat()
        val steps = (constrainedEV / 100f / stepFloat).toInt()
        
        @Suppress("UNCHECKED_CAST")
        return cameraControl.setExposureCompensationIndex(steps) as ListenableFuture<Void>
    }

    /**
     * Get current exposure compensation
     */
    fun getExposureCompensation(): Int = currentState.exposureCompensation

    /**
     * Get exposure compensation range
     */
    fun getExposureRange(): IntRange = limits.exposureRange

    /**
     * Set white balance mode
     */
    fun setWhiteBalance(mode: WhiteBalanceMode) {
        currentState = currentState.copy(whiteBalance = mode)
    }

    /**
     * Get current white balance mode
     */
    fun getWhiteBalance(): WhiteBalanceMode = currentState.whiteBalance

    /**
     * Get all white balance modes
     */
    fun getWhiteBalanceModes(): List<WhiteBalanceMode> = WhiteBalanceMode.values().toList()

    /**
     * Enable auto focus
     */
    fun enableAutoFocus(): ListenableFuture<Void> {
        currentState = currentState.copy(isAutoFocus = true, focusDistance = 0f)
        @Suppress("UNCHECKED_CAST")
        return cameraControl.startFocusAndMetering(
            androidx.camera.core.FocusMeteringAction.Builder(
                androidx.camera.core.SurfaceOrientedMeteringPointFactory(1f, 1f)
                    .createPoint(0.5f, 0.5f)
            ).build()
        ) as ListenableFuture<Void>
    }

    /**
     * Disable auto focus and set manual focus distance
     * @param distance Focus distance in meters (0 = infinity, >0 = distance)
     */
    fun setManualFocus(distance: Float): Boolean {
        val constrainedDistance = if (distance > 0) {
            max(limits.focusRange.start, min(distance, limits.focusRange.endInclusive))
        } else {
            0f
        }
        
        currentState = currentState.copy(
            isAutoFocus = false,
            focusDistance = constrainedDistance
        )
        return true
    }

    /**
     * Get current focus distance
     */
    fun getFocusDistance(): Float = currentState.focusDistance

    /**
     * Check if auto focus is enabled
     */
    fun isAutoFocusEnabled(): Boolean = currentState.isAutoFocus

    /**
     * Get focus range
     */
    fun getFocusRange(): ClosedFloatingPointRange<Float> = limits.focusRange

    /**
     * Get complete manual control state
     */
    fun getState(): ManualControlState = currentState

    /**
     * Reset all to auto
     */
    fun resetToAuto(): ListenableFuture<Void> {
        currentState = ManualControlState(
            iso = 100,
            exposureCompensation = 0,
            focusDistance = 0f,
            isAutoFocus = true,
            whiteBalance = WhiteBalanceMode.AUTO
        )
        return enableAutoFocus()
    }

    /**
     * Get manual controls limits
     */
    fun getLimits(): ManualControlLimits = limits
}
