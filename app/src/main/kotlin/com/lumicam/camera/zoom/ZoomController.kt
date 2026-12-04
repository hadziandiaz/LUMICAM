package com.lumicam.camera.zoom

import androidx.camera.core.CameraControl
import androidx.camera.core.ZoomState
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.max
import kotlin.math.min

class ZoomController(private val cameraControl: CameraControl, private val zoomState: ZoomState) {

    private var currentZoom = 1.0f
    private var minZoom = 1.0f
    private var maxZoom = 1.0f

    init {
        minZoom = zoomState.minZoomRatio
        maxZoom = zoomState.maxZoomRatio
        currentZoom = zoomState.zoomRatio
    }

    /**
     * Set zoom ratio with constraints
     * @param zoomRatio Zoom ratio (1.0f = no zoom, 2.0f = 2x zoom, etc.)
     */
    fun setZoom(zoomRatio: Float): ListenableFuture<Void> {
        val constrainedZoom = max(minZoom, min(zoomRatio, maxZoom))
        currentZoom = constrainedZoom
        return cameraControl.setZoomRatio(constrainedZoom)
    }

    /**
     * Zoom in by step
     * @param step Zoom step (e.g., 0.1f = 10% step)
     */
    fun zoomIn(step: Float = 0.1f): ListenableFuture<Void> {
        val newZoom = currentZoom + (currentZoom * step)
        return setZoom(newZoom)
    }

    /**
     * Zoom out by step
     * @param step Zoom step (e.g., 0.1f = 10% step)
     */
    fun zoomOut(step: Float = 0.1f): ListenableFuture<Void> {
        val newZoom = currentZoom - (currentZoom * step)
        return setZoom(newZoom)
    }

    /**
     * Reset zoom to 1.0x
     */
    fun resetZoom(): ListenableFuture<Void> {
        return setZoom(1.0f)
    }

    /**
     * Get current zoom ratio
     */
    fun getCurrentZoom(): Float = currentZoom

    /**
     * Get zoom range
     */
    fun getZoomRange(): Pair<Float, Float> = minZoom to maxZoom

    /**
     * Get zoom as percentage (0-100)
     */
    fun getZoomPercentage(): Float {
        val range = maxZoom - minZoom
        val current = currentZoom - minZoom
        return (current / range) * 100f
    }

    /**
     * Set zoom by percentage (0-100)
     */
    fun setZoomByPercentage(percentage: Float): ListenableFuture<Void> {
        val range = maxZoom - minZoom
        val zoomRatio = minZoom + (percentage / 100f) * range
        return setZoom(zoomRatio)
    }

    /**
     * Get available zoom presets
     */
    fun getZoomPresets(): List<Float> {
        val presets = mutableListOf<Float>()
        
        // Always include 1.0x
        if (minZoom <= 1.0f && maxZoom >= 1.0f) {
            presets.add(1.0f)
        }
        
        // Add 2.0x if available
        if (minZoom <= 2.0f && maxZoom >= 2.0f) {
            presets.add(2.0f)
        }
        
        // Add 5.0x if available
        if (minZoom <= 5.0f && maxZoom >= 5.0f) {
            presets.add(5.0f)
        }
        
        // Add 10.0x if available
        if (minZoom <= 10.0f && maxZoom >= 10.0f) {
            presets.add(10.0f)
        }
        
        // Add max zoom
        if (!presets.contains(maxZoom)) {
            presets.add(maxZoom)
        }

        return presets.sorted()
    }

    /**
     * Check if zoom is at minimum
     */
    fun isAtMinZoom(): Boolean = currentZoom <= minZoom

    /**
     * Check if zoom is at maximum
     */
    fun isAtMaxZoom(): Boolean = currentZoom >= maxZoom

    /**
     * Check if device supports zoom
     */
    fun supportsZoom(): Boolean = maxZoom > minZoom
}
