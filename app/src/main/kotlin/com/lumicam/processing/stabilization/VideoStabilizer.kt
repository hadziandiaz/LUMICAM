package com.lumicam.processing.stabilization

import android.graphics.PointF
import kotlin.math.sqrt

data class MotionVector(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val rotation: Float = 0f,
    val scale: Float = 1f
)

data class FrameMetadata(
    val timestamp: Long = 0,
    val motionVector: MotionVector = MotionVector(),
    val gyroX: Float = 0f,
    val gyroY: Float = 0f,
    val gyroZ: Float = 0f
)

class MotionEstimator {

    /**
     * Estimate motion between two frames using optical flow
     */
    fun estimateMotion(
        previousFrame: Array<IntArray>,
        currentFrame: Array<IntArray>
    ): MotionVector {
        val height = previousFrame.size
        val width = previousFrame[0].size

        var totalDx = 0f
        var totalDy = 0f
        var pointCount = 0

        // Sample corners for motion estimation
        val samplePoints = listOf(
            Pair(width / 4, height / 4),
            Pair(3 * width / 4, height / 4),
            Pair(width / 4, 3 * height / 4),
            Pair(3 * width / 4, 3 * height / 4)
        )

        for ((x, y) in samplePoints) {
            val dy = computeMotionComponent(previousFrame, currentFrame, x, y, true)
            val dx = computeMotionComponent(previousFrame, currentFrame, x, y, false)

            totalDx += dx
            totalDy += dy
            pointCount++
        }

        return MotionVector(
            dx = if (pointCount > 0) totalDx / pointCount else 0f,
            dy = if (pointCount > 0) totalDy / pointCount else 0f,
            rotation = 0f,
            scale = 1f
        )
    }

    private fun computeMotionComponent(
        prev: Array<IntArray>,
        curr: Array<IntArray>,
        x: Int,
        y: Int,
        isVertical: Boolean
    ): Float {
        val height = prev.size
        val width = prev[0].size
        val windowSize = 16

        var minError = Float.MAX_VALUE
        var bestOffset = 0f

        val minOffset = -windowSize / 2
        val maxOffset = windowSize / 2

        for (offset in minOffset..maxOffset) {
            var error = 0f
            var count = 0

            for (dy in -4..4) {
                for (dx in -4..4) {
                    val py = (y + dy).coerceIn(0, height - 1)
                    val px = (x + dx).coerceIn(0, width - 1)

                    val ny = if (isVertical) {
                        (py + offset).coerceIn(0, height - 1)
                    } else {
                        py
                    }

                    val nx = if (isVertical) {
                        px
                    } else {
                        (px + offset).coerceIn(0, width - 1)
                    }

                    val prevPixel = prev[py][px]
                    val currPixel = curr[ny][nx]

                    error += (prevPixel - currPixel) * (prevPixel - currPixel)
                    count++
                }
            }

            error /= count

            if (error < minError) {
                minError = error
                bestOffset = offset.toFloat()
            }
        }

        return bestOffset
    }

    /**
     * Calculate gyroscope-based motion
     */
    fun calculateGyroMotion(
        gyroX: Float,
        gyroY: Float,
        gyroZ: Float,
        frameWidth: Int,
        frameHeight: Int,
        deltaTime: Float
    ): MotionVector {
        // Convert angular velocity to pixel displacement
        val scale = minOf(frameWidth, frameHeight) / 2f

        return MotionVector(
            dx = gyroY * scale * deltaTime,
            dy = -gyroX * scale * deltaTime,
            rotation = gyroZ * deltaTime,
            scale = 1f
        )
    }
}

class MotionCompensator {

    /**
     * Compensate frame based on motion vector
     */
    fun compensateFrame(
        frame: Array<IntArray>,
        motion: MotionVector
    ): Array<IntArray> {
        val height = frame.size
        val width = frame[0].size

        val compensated = Array(height) { IntArray(width) { 0 } }

        for (y in 0 until height) {
            for (x in 0 until width) {
                // Apply reverse motion to get compensated position
                val srcX = (x - motion.dx).toInt().coerceIn(0, width - 1)
                val srcY = (y - motion.dy).toInt().coerceIn(0, height - 1)

                compensated[y][x] = frame[srcY][srcX]
            }
        }

        return compensated
    }

    /**
     * Apply smooth trajectory to remove jitter
     */
    fun smoothTrajectory(
        motionHistory: List<MotionVector>,
        windowSize: Int = 5
    ): List<MotionVector> {
        val smoothed = mutableListOf<MotionVector>()

        for (i in motionHistory.indices) {
            val start = maxOf(0, i - windowSize / 2)
            val end = minOf(motionHistory.size, i + windowSize / 2 + 1)

            var avgDx = 0f
            var avgDy = 0f
            var count = 0

            for (j in start until end) {
                avgDx += motionHistory[j].dx
                avgDy += motionHistory[j].dy
                count++
            }

            smoothed.add(
                MotionVector(
                    dx = avgDx / count,
                    dy = avgDy / count,
                    rotation = motionHistory[i].rotation,
                    scale = motionHistory[i].scale
                )
            )
        }

        return smoothed
    }

    /**
     * Apply cropping to handle stabilization black borders
     */
    fun applyCrop(
        frame: Array<IntArray>,
        maxMotion: Float
    ): Array<IntArray> {
        val height = frame.size
        val width = frame[0].size

        val cropX = (maxMotion * 1.5f).toInt().coerceIn(0, width / 4)
        val cropY = (maxMotion * 1.5f).toInt().coerceIn(0, height / 4)

        val croppedHeight = height - 2 * cropY
        val croppedWidth = width - 2 * cropX

        val cropped = Array(croppedHeight) { y ->
            IntArray(croppedWidth) { x ->
                frame[y + cropY][x + cropX]
            }
        }

        return cropped
    }
}

enum class StabilizationMode {
    OFF,
    SOFTWARE,
    HARDWARE,
    HYBRID
}

data class StabilizationSettings(
    val mode: StabilizationMode = StabilizationMode.SOFTWARE,
    val strength: Float = 1.0f,  // 0.0 to 1.0
    val windowSize: Int = 5,     // Motion history window
    val enableCropping: Boolean = true
)

class VideoStabilizer(
    val settings: StabilizationSettings = StabilizationSettings()
) {
    private val estimator = MotionEstimator()
    private val compensator = MotionCompensator()
    private val motionHistory = mutableListOf<MotionVector>()

    fun processFrame(
        frame: Array<IntArray>,
        previousFrame: Array<IntArray>?,
        frameMetadata: FrameMetadata?
    ): Array<IntArray> {
        if (settings.mode == StabilizationMode.OFF) {
            return frame
        }

        // Estimate motion
        val motion = if (previousFrame != null) {
            estimator.estimateMotion(previousFrame, frame)
        } else {
            MotionVector()
        }

        // Add gyro data if available
        val combinedMotion = if (frameMetadata != null && settings.mode == StabilizationMode.HYBRID) {
            val gyroMotion = estimator.calculateGyroMotion(
                frameMetadata.gyroX,
                frameMetadata.gyroY,
                frameMetadata.gyroZ,
                frame[0].size,
                frame.size,
                1f / 30f // Assume 30fps
            )
            MotionVector(
                dx = motion.dx * 0.7f + gyroMotion.dx * 0.3f,
                dy = motion.dy * 0.7f + gyroMotion.dy * 0.3f,
                rotation = gyroMotion.rotation,
                scale = motion.scale
            )
        } else {
            motion
        }

        // Store motion history
        motionHistory.add(combinedMotion)
        if (motionHistory.size > settings.windowSize * 3) {
            motionHistory.removeAt(0)
        }

        // Smooth trajectory
        val smoothedMotion = if (motionHistory.size >= settings.windowSize) {
            compensator.smoothTrajectory(motionHistory, settings.windowSize).last()
        } else {
            combinedMotion
        }

        // Apply strength factor
        val adjustedMotion = MotionVector(
            dx = smoothedMotion.dx * settings.strength,
            dy = smoothedMotion.dy * settings.strength,
            rotation = smoothedMotion.rotation * settings.strength,
            scale = smoothedMotion.scale
        )

        // Compensate frame
        var stabilized = compensator.compensateFrame(frame, adjustedMotion)

        // Apply cropping if enabled
        if (settings.enableCropping) {
            val maxMotion = sqrt(adjustedMotion.dx * adjustedMotion.dx + 
                               adjustedMotion.dy * adjustedMotion.dy)
            stabilized = compensator.applyCrop(stabilized, maxMotion)
        }

        return stabilized
    }

    fun reset() {
        motionHistory.clear()
    }

    fun getMotionHistory(): List<MotionVector> = motionHistory.toList()
}
