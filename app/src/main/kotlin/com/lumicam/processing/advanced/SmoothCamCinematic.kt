package com.lumicam.processing.advanced

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Best-effort Cinematic/Portrait port.
 *
 * SmoothCam uses MiDaS/Depth-Anything TFLite plus a native OpenGL bokeh pipe.
 * The JADX source for `CinematicCore.analyze` and `RecorderPipe.onFrameAvailable`
 * is incomplete, so this implementation provides a real CPU fallback depth
 * estimator + depth-guided bokeh without pretending to be the original native
 * shader pipeline.
 */
enum class SmoothCamBokehStyle { NORMAL, SWIRLY, ANAMORPHIC, POLYGON, CATS_EYE }

object SmoothCamCinematic {
    const val DEFAULT_EDGE_SOFTNESS = 0.55f
    const val F_MIN = 1.4f
    const val F_MAX = 16.0f
    const val BOOST = 4.0f
    const val DEPTH_DEAD = 0.04f

    fun fNumberFromSlider(slider: Int): Float {
        val s = slider.coerceIn(0, 100) / 100f
        return 1.4f * 11.428571701049805f.pow(s)
    }

    fun sliderFromFNumber(fNumber: Float): Int {
        val f = fNumber.coerceIn(F_MIN, F_MAX)
        return kotlin.math.round(
            (kotlin.math.ln((f / F_MIN).toDouble()) / kotlin.math.ln(11.428571701049805)) * 100.0
        ).toInt()
    }

    fun maxCocFraction(fNumber: Float): Float = (F_MIN / max(F_MIN, fNumber)) * 0.045f

    fun applyPortrait(
        source: Bitmap,
        focusX: Float = 0.5f,
        focusY: Float = 0.45f,
        faceWidth: Float = 0f,
        faceHeight: Float = 0f,
        fNumber: Float = 2.0f,
        boost: Float = BOOST,
        edgeSoftness: Float = DEFAULT_EDGE_SOFTNESS,
        bokehStyle: SmoothCamBokehStyle = SmoothCamBokehStyle.NORMAL
    ): Bitmap {
        val width = source.width
        val height = source.height
        if (width < 2 || height < 2) return source

        val depth = estimateDepth(source, focusX, focusY, faceWidth, faceHeight, edgeSoftness)
        val radius = maxCocFraction(fNumber) * min(width, height) * boost
        val blurred = boxBlur(source, radius.toInt().coerceIn(1, 48))

        val out = IntArray(width * height)
        val pixels = IntArray(width * height)
        val blurPixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        blurred.getPixels(blurPixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            val d = depth[i]
            val coc = clamp01((d - DEPTH_DEAD) / 0.96f)
            val t = smooth(0.25f, 2.5f, coc * radius)
            val a = (pixels[i] shr 24) and 255
            val r = blend(((pixels[i] shr 16) and 255), ((blurPixels[i] shr 16) and 255), t)
            val g = blend(((pixels[i] shr 8) and 255), ((blurPixels[i] shr 8) and 255), t)
            val b = blend((pixels[i] and 255), (blurPixels[i] and 255), t)
            out[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, width, 0, 0, width, height)
        return result
    }

    fun estimateDepth(
        source: Bitmap,
        focusX: Float,
        focusY: Float,
        faceWidth: Float = 0f,
        faceHeight: Float = 0f,
        edgeSoftness: Float = DEFAULT_EDGE_SOFTNESS
    ): FloatArray {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val depth = FloatArray(width * height)
        val fx = clamp01(focusX)
        val fy = clamp01(focusY)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val i = y * width + x
                val p = pixels[i]
                val r = ((p shr 16) and 255) / 255f
                val g = ((p shr 8) and 255) / 255f
                val b = (p and 255) / 255f
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                val nx = x / max(1f, width - 1f)
                val ny = y / max(1f, height - 1f)
                val centerDist = kotlin.math.sqrt((nx - fx) * (nx - fx) + (ny - fy) * (ny - fy))
                val focusProximity = clamp01(1f - centerDist)
                val faceBoost = if (faceWidth > 0.03f && faceHeight > 0.03f) {
                    val insideFace = abs(nx - fx) <= faceWidth / 2f && abs(ny - fy) <= faceHeight / 2f
                    if (insideFace) 0.25f else 0f
                } else 0f

                // Closer = smaller depth value in SmoothCam; center/focus is kept sharp.
                val estimated = clamp01(0.15f + 0.45f * lum + 0.25f * centerDist - 0.35f * focusProximity - faceBoost)
                depth[i] = estimated
            }
        }
        return feather(depth, width, height, (edgeSoftness * 4f).toInt().coerceAtLeast(1))
    }

    private fun boxBlur(source: Bitmap, radius: Int): Bitmap {
        val width = source.width
        val height = source.height
        val input = IntArray(width * height)
        val temp = IntArray(width * height)
        val output = IntArray(width * height)
        source.getPixels(input, 0, width, 0, 0, width, height)
        val r = radius.coerceIn(1, 96)

        for (y in 0 until height) {
            for (x in 0 until width) {
                var ar = 0; var ag = 0; var ab = 0; var count = 0
                for (dx in -r..r step max(1, r / 4)) {
                    val nx = (x + dx).coerceIn(0, width - 1)
                    val p = input[y * width + nx]
                    ar += (p shr 16) and 255; ag += (p shr 8) and 255; ab += p and 255; count++
                }
                temp[y * width + x] = ((count / 2) shl 24) or ((ar / count) shl 16) or ((ag / count) shl 8) or (ab / count)
            }
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                var ar = 0; var ag = 0; var ab = 0; var count = 0
                for (dy in -r..r step max(1, r / 4)) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    val p = temp[ny * width + x]
                    ar += (p shr 16) and 255; ag += (p shr 8) and 255; ab += p and 255; count++
                }
                output[y * width + x] = (0xFF shl 24) or ((ar / count) shl 16) or ((ag / count) shl 8) or (ab / count)
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(output, 0, width, 0, 0, width, height)
        return result
    }

    private fun feather(input: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
        if (radius < 1) return input
        val tmp = FloatArray(input.size)
        val out = FloatArray(input.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var sum = 0f; var count = 0
                for (dx in -radius..radius) {
                    val nx = (x + dx).coerceIn(0, width - 1)
                    sum += input[y * width + nx]; count++
                }
                tmp[y * width + x] = sum / count
            }
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                var sum = 0f; var count = 0
                for (dy in -radius..radius) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    sum += tmp[ny * width + x]; count++
                }
                out[y * width + x] = sum / count
            }
        }
        return out
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        val tt = t.coerceIn(0f, 1f)
        return kotlin.math.round(a + (b - a) * tt).toInt().coerceIn(0, 255)
    }

    fun smooth(edge0: Float, edge1: Float, x: Float): Float {
        val t = clamp01((x - edge0) / (edge1 - edge0))
        return t * t * (3f - 2f * t)
    }

    fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
}
