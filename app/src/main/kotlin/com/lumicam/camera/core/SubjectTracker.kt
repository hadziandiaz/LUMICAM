package com.lumicam.camera.core

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Lightweight luma block tracker used to move the AF array with the subject.
 *
 * It keeps a small patch of Y samples around the current anchor and finds the
 * best matching patch in the next analysis frame (SAD block matching). Results
 * are in sensor-normalised coordinates; the camera maps them to the upright
 * preview using the real ImageProxy rotation and front-camera mirroring.
 *
 * This is a real image tracker: it reacts to actual frame content instead of
 * inventing AF points. It is deliberately tiny (single thread, ~120k ops per
 * frame) so it can share CameraX's analysis executor.
 */
class SubjectTracker {

    private companion object {
        const val PATCH_RADIUS = 9        // 19 x 19 px patch
        const val SAMPLE_STEP = 2         // sample every 2nd pixel
        const val SEARCH_RADIUS = 34      // +-34 px search window
        const val SEARCH_STEP = 2
        const val MAX_SAD = 46f           // average abs diff on 0..255 luma
        const val SMOOTHING = 0.65f
        const val GRID = (PATCH_RADIUS * 2) / SAMPLE_STEP + 1
    }

    private val reference = IntArray(GRID * GRID)
    private var hasReference = false
    private var anchorX = 0.5f
    private var anchorY = 0.5f

    fun reset(sensorX: Float, sensorY: Float) {
        anchorX = sensorX.coerceIn(0.05f, 0.95f)
        anchorY = sensorY.coerceIn(0.05f, 0.95f)
        hasReference = false
    }

    fun currentX(): Float = anchorX
    fun currentY(): Float = anchorY

    /**
     * @return the new sensor-normalised anchor, or null when the frame is too
     *         flat/small to track reliably.
     */
    fun update(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int
    ): FloatArray? {
        if (width < 64 || height < 64) return null
        val cx = (anchorX * (width - 1)).roundToInt()
        val cy = (anchorY * (height - 1)).roundToInt()

        if (!hasReference) {
            if (!capturePatch(buffer, width, height, rowStride, pixelStride, cx, cy)) return null
            return floatArrayOf(anchorX, anchorY)
        }

        var bestX = cx
        var bestY = cy
        var bestScore = Float.MAX_VALUE
        var offset = -SEARCH_RADIUS
        while (offset <= SEARCH_RADIUS) {
            var offsetY = -SEARCH_RADIUS
            while (offsetY <= SEARCH_RADIUS) {
                val score = scoreAt(
                    buffer, width, height, rowStride, pixelStride,
                    cx + offset, cy + offsetY
                )
                if (score < bestScore) {
                    bestScore = score
                    bestX = cx + offset
                    bestY = cy + offsetY
                }
                offsetY += SEARCH_STEP
            }
            offset += SEARCH_STEP
        }

        if (bestScore > MAX_SAD) {
            // Flat or occluded: keep the anchor rather than jumping to noise.
            return floatArrayOf(anchorX, anchorY)
        }

        val targetX = bestX / (width - 1).toFloat()
        val targetY = bestY / (height - 1).toFloat()
        anchorX += (targetX - anchorX) * SMOOTHING
        anchorY += (targetY - anchorY) * SMOOTHING
        anchorX = anchorX.coerceIn(0.03f, 0.97f)
        anchorY = anchorY.coerceIn(0.03f, 0.97f)

        // Refresh the template so slow appearance changes are followed.
        capturePatch(
            buffer, width, height, rowStride, pixelStride,
            (anchorX * (width - 1)).roundToInt(),
            (anchorY * (height - 1)).roundToInt()
        )
        return floatArrayOf(anchorX, anchorY)
    }

    private fun capturePatch(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int,
        centerX: Int,
        centerY: Int
    ): Boolean {
        var index = 0
        for (gy in 0 until GRID) {
            val y = (centerY - PATCH_RADIUS + gy * SAMPLE_STEP).coerceIn(0, height - 1)
            for (gx in 0 until GRID) {
                val x = (centerX - PATCH_RADIUS + gx * SAMPLE_STEP).coerceIn(0, width - 1)
                reference[index++] = lumaAt(buffer, rowStride, pixelStride, x, y)
            }
        }
        hasReference = true
        return true
    }

    private fun scoreAt(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int,
        centerX: Int,
        centerY: Int
    ): Float {
        var sum = 0
        var index = 0
        for (gy in 0 until GRID) {
            val y = (centerY - PATCH_RADIUS + gy * SAMPLE_STEP).coerceIn(0, height - 1)
            for (gx in 0 until GRID) {
                val x = (centerX - PATCH_RADIUS + gx * SAMPLE_STEP).coerceIn(0, width - 1)
                sum += abs(lumaAt(buffer, rowStride, pixelStride, x, y) - reference[index++])
            }
        }
        return sum.toFloat() / (GRID * GRID)
    }

    private fun lumaAt(
        buffer: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        x: Int,
        y: Int
    ): Int = buffer.get(y * rowStride + x * pixelStride).toInt() and 0xFF
}
