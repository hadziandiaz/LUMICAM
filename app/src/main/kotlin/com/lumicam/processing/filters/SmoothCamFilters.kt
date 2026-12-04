package com.lumicam.processing.filters

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Direct Kotlin port of SmoothCam's PhotoFilters parameters and pixel math.
 */
enum class SmoothCamFilter(
    val id: Int,
    val label: String,
    val params: FloatArray
) {
    NONE(0, "Original", floatArrayOf(1f, 1f, 0f, 1f, 0f, 1f, 1f, 1f, 0f, 0f, 0f)),
    VIVID(1, "Vivid", floatArrayOf(1.38f, 1.1f, 0.005f, 1f, 0f, 1f, 1f, 1f, 0f, 0f, 0f)),
    VIVID_COOL(2, "Vivid Cool", floatArrayOf(1.3f, 1.11f, 0.005f, 1f, 0f, 0.93f, 0.99f, 1.08f, 0f, 0f, 0f)),
    VIVID_WARM(3, "Vivid Warm", floatArrayOf(1.28f, 1.09f, 0.005f, 1f, 0f, 1.05f, 1f, 0.92f, 0f, 0f, 0f)),
    DRAMATIC(4, "Dramatic", floatArrayOf(0.82f, 1.32f, -0.015f, 1.14f, 0f, 1f, 1f, 1f, 0f, 0f, 0f)),
    DRAMATIC_COOL(5, "Dramatic Cool", floatArrayOf(0.78f, 1.32f, -0.015f, 1.12f, 0f, 0.93f, 0.99f, 1.08f, 0f, 0f, 0f)),
    DRAMATIC_WARM(6, "Dramatic Warm", floatArrayOf(0.84f, 1.3f, -0.015f, 1.12f, 0f, 1.06f, 1f, 0.9f, 0f, 0f, 0f)),
    NOIR(7, "Noir", floatArrayOf(1f, 1.48f, -0.03f, 1.16f, 0f, 1f, 1f, 1f, 0.3f, 0.59f, 0.11f)),
    SILVERTONE(8, "Silvertone", floatArrayOf(1f, 1.12f, 0.035f, 0.98f, 0.045f, 0.98f, 1f, 1.03f, 0.3f, 0.59f, 0.11f)),
    MONO(9, "Mono", floatArrayOf(1f, 1f, 0f, 1f, 0.03f, 1f, 1f, 1f, 0.3f, 0.59f, 0.11f));

    companion object {
        fun fromId(id: Int): SmoothCamFilter = values().firstOrNull { it.id == id } ?: NONE
    }
}

object SmoothCamFilters {
    fun applyToBitmap(bitmap: Bitmap, filter: SmoothCamFilter) {
        if (filter == SmoothCamFilter.NONE || bitmap.width <= 0 || bitmap.height <= 0) return
        val p = filter.params
        val saturation = p[0]
        val contrast = p[1]
        val brightness = p[2]
        val gamma = p[3]
        val flatten = p[4].coerceIn(0f, 1f)
        val channelR = p[5]
        val channelG = p[6]
        val channelB = p[7]
        val monoR = p[8]
        val monoG = p[9]
        val monoB = p[10]
        val mono = (monoR + monoG + monoB) > 0.01f

        val curve = IntArray(256) { i ->
            clampByte(
                (((max(0.0001f, i / 255f).pow(gamma) - 0.5f) * contrast) + 0.5f + brightness) *
                    (1f - flatten) + flatten
            )
        }

        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)

        if (mono) {
            val roundMonoR = (monoR * 256f).roundToInt()
            val roundMonoG = (monoG * 256f).roundToInt()
            val roundMonoB = (monoB * 256f).roundToInt()
            val roundR = (channelR * 256f).roundToInt()
            val roundG = (channelG * 256f).roundToInt()
            val roundB = (channelB * 256f).roundToInt()

            for (y in 0 until height) {
                bitmap.getPixels(row, 0, width, 0, y, width, 1)
                for (x in row.indices) {
                    val pixel = row[x]
                    val r = (pixel shr 16) and 255
                    val g = (pixel shr 8) and 255
                    val b = pixel and 255
                    val lum = (((r * roundMonoR) + (g * roundMonoG) + (b * roundMonoB) + 128) shr 8)
                    val outR = clampInt((((lum * roundR) + 128) shr 8), 0, 255)
                    val outG = clampInt((((lum * roundG) + 128) shr 8), 0, 255)
                    val outB = clampInt((((lum * roundB) + 128) shr 8), 0, 255)
                    row[x] = (pixel and (0xFF shl 24)) or
                        (curve[clampInt(outR, 0, 255)] shl 16) or
                        (curve[clampInt(outG, 0, 255)] shl 8) or
                        curve[clampInt(outB, 0, 255)]
                }
                bitmap.setPixels(row, 0, width, 0, y, width, 1)
            }
            return
        }

        val roundSat = (saturation * 256f).roundToInt()
        val invSat = 256 - roundSat
        val roundR = (channelR * 256f).roundToInt()
        val roundG = (channelG * 256f).roundToInt()
        val roundB = (channelB * 256f).roundToInt()

        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in row.indices) {
                val pixel = row[x]
                val r = (pixel shr 16) and 255
                val g = (pixel shr 8) and 255
                val b = pixel and 255
                val lum = (((r * 77) + (g * 150) + (b * 29) + 128) shr 8) * invSat
                val outR = clampInt(((((r * roundSat + lum) + 128) shr 8) * roundR + 128) shr 8, 0, 255)
                val outG = clampInt(((((g * roundSat + lum) + 128) shr 8) * roundG + 128) shr 8, 0, 255)
                val outB = clampInt(((((b * roundSat + lum) + 128) shr 8) * roundB + 128) shr 8, 0, 255)
                row[x] = (pixel and (0xFF shl 24)) or
                    (curve[clampInt(outR, 0, 255)] shl 16) or
                    (curve[clampInt(outG, 0, 255)] shl 8) or
                    curve[clampInt(outB, 0, 255)]
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
    }

    fun applyFakeLog(bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)
        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in row.indices) {
                val pixel = row[x]
                val a = (pixel shr 24) and 255
                val r = fakeLogChannel(((pixel shr 16) and 255) / 255f)
                val g = fakeLogChannel(((pixel shr 8) and 255) / 255f)
                val b = fakeLogChannel((pixel and 255) / 255f)
                row[x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
    }

    private fun fakeLogChannel(s: Float): Int {
        val lin = if (s < 0.04045f) s / 12.92f else ((s + 0.055f) / 1.055f).pow(2.4f)
        val safe = lin.coerceIn(0f, 1f)
        val lo = 47.28711236f * (safe + 0.05641088f) * (safe + 0.05641088f)
        val hi = 0.08550479f * log2(max(safe, 0.01f) + 0.00964052f) + 0.69336945f
        val out = if (safe < 0.01f) lo else hi
        return clampInt((out.coerceIn(0f, 1f) * 255f).roundToInt(), 0, 255)
    }

    private fun log2(v: Float): Float = kotlin.math.ln(v.toDouble()).toFloat() / kotlin.math.ln(2.0).toFloat()

    private fun clampByte(v: Float): Int = clampInt(v.roundToInt(), 0, 255)
    private fun clampInt(v: Int, lo: Int, hi: Int): Int = min(hi, max(lo, v))
}
