package com.lumicam.processing.color

import android.graphics.Bitmap
import com.lumicam.processing.filters.CubeLut
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ColorProfile(val label: String, val description: String) {
    NEUTRAL("NEUTRAL", "Clean starting point"),
    CINEMA("CINEMA", "Teal shadows, warm highlights, gentle S-curve"),
    WARM_FILM("WARM FILM", "Lifted blacks and warm highlights"),
    MONO("MONO", "Luminance conversion with contrast")
}

/**
 * Full photo grading settings used by the COLOR section and optional capture grade.
 * Values are intentionally human-readable percentages / stops.
 */
data class ColorGradeSettings(
    val exposureEv: Float = 0f,          // -2..+2
    val contrast: Float = 0f,            // -100..+100
    val saturation: Float = 0f,          // -100..+100 (0 = unchanged)
    val temperature: Float = 0f,         // -100 cool .. +100 warm
    val tint: Float = 0f,                // -100 green .. +100 magenta
    val highlights: Float = 0f,          // -100..+100
    val shadows: Float = 0f,             // -100..+100
    val sharpness: Float = 0f,           // 0..100
    val grain: Float = 0f,               // 0..100
    val profile: ColorProfile = ColorProfile.NEUTRAL,
    val lutName: String? = null,
    val lutIntensity: Float = 1f,
    val lut: CubeLut? = null
) {
    val isIdentity: Boolean
        get() = abs(exposureEv) < 0.001f && abs(contrast) < 0.5f && abs(saturation) < 0.5f &&
            abs(temperature) < 0.5f && abs(tint) < 0.5f && abs(highlights) < 0.5f &&
            abs(shadows) < 0.5f && sharpness < 0.5f && grain < 0.5f &&
            profile == ColorProfile.NEUTRAL && lut == null
}

/**
 * CPU color pipeline. It is deliberately deterministic and allocation-aware:
 * one full pixel pass for the base grade, an optional unsharp pass, and the
 * existing trilinear LUT applier. Used for COLOR preview and final photos.
 */
object ColorGradingEngine {

    fun apply(source: Bitmap, settings: ColorGradeSettings): Bitmap {
        if (settings.isIdentity) return source
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0) return source

        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val exposure = 2.0.pow(settings.exposureEv.toDouble()).toFloat()
        val contrast = 1f + settings.contrast / 100f
        val saturation = 1f + settings.saturation / 100f
        val temp = settings.temperature / 100f
        val tint = settings.tint / 100f
        val highlight = settings.highlights / 100f * 0.28f
        val shadow = settings.shadows / 100f * 0.28f
        val grainAmount = settings.grain / 100f * 26f
        val profile = settings.profile

        for (y in 0 until height) {
            val rowStart = y * width
            for (x in 0 until width) {
                val i = rowStart + x
                val p = pixels[i]
                val a = (p ushr 24) and 0xFF
                var r = ((p ushr 16) and 0xFF) / 255f
                var g = ((p ushr 8) and 0xFF) / 255f
                var b = (p and 0xFF) / 255f

                // Exposure
                if (exposure != 1f) {
                    r *= exposure; g *= exposure; b *= exposure
                }

                // Temperature / tint (simple channel bias)
                if (temp != 0f) {
                    r += temp * 0.12f
                    b -= temp * 0.12f
                }
                if (tint != 0f) {
                    g -= tint * 0.07f
                    r += tint * 0.035f
                    b += tint * 0.035f
                }

                // Contrast around 0.5
                if (contrast != 1f) {
                    r = (r - 0.5f) * contrast + 0.5f
                    g = (g - 0.5f) * contrast + 0.5f
                    b = (b - 0.5f) * contrast + 0.5f
                }

                // Saturation
                if (saturation != 1f) {
                    val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    r = luma + (r - luma) * saturation
                    g = luma + (g - luma) * saturation
                    b = luma + (b - luma) * saturation
                }

                // Highlights / shadows
                if (highlight != 0f || shadow != 0f) {
                    val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
                    val shadowWeight = (1f - luma).let { it * it }
                    val highlightWeight = luma * luma
                    val delta = shadow * shadowWeight + highlight * highlightWeight
                    r += delta; g += delta; b += delta
                }

                // Original LUMICAM profiles
                when (profile) {
                    ColorProfile.NEUTRAL -> Unit
                    ColorProfile.CINEMA -> {
                        val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
                        // gentle S-curve
                        val curved = luma * luma * (3f - 2f * luma)
                        val delta = (curved - luma) * 0.35f
                        r += delta + (1f - luma) * 0.035f - luma * 0.02f
                        g += delta + (1f - luma) * 0.01f
                        b += delta - (1f - luma) * 0.015f + luma * 0.035f
                    }
                    ColorProfile.WARM_FILM -> {
                        r = r * 1.06f + 0.025f
                        g = g * 1.01f + 0.012f
                        b = b * 0.92f + 0.035f
                        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                        r = luma + (r - luma) * 0.92f
                        g = luma + (g - luma) * 0.92f
                        b = luma + (b - luma) * 0.92f
                    }
                    ColorProfile.MONO -> {
                        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                        val contrasted = ((luma - 0.5f) * 1.12f + 0.5f)
                        r = contrasted; g = contrasted; b = contrasted
                    }
                }

                // Deterministic grain
                if (grainAmount > 0.01f) {
                    var n = (x * 73856093) xor (y * 19349663) xor 0x5f3759df
                    n = (n xor (n ushr 13)) * 1274126177
                    val noise = (((n ushr 16) and 0xFF) / 255f - 0.5f) * (grainAmount / 255f)
                    r += noise; g += noise; b += noise
                }

                pixels[i] = (a shl 24) or
                    (clamp255(r) shl 16) or
                    (clamp255(g) shl 8) or
                    clamp255(b)
            }
        }

        if (settings.sharpness > 0.5f) {
            applyUnsharp(pixels, width, height, settings.sharpness / 100f)
        }

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)

        settings.lut?.let { lut ->
            lut.applyToBitmap(out, settings.lutIntensity)
        }
        return out
    }

    private fun applyUnsharp(pixels: IntArray, width: Int, height: Int, amount: Float) {
        val src = pixels.copyOf()
        val strength = amount * 1.35f
        for (y in 0 until height) {
            val y0 = (y - 1).coerceAtLeast(0) * width
            val y1 = y * width
            val y2 = (y + 1).coerceAtMost(height - 1) * width
            for (x in 0 until width) {
                val x0 = (x - 1).coerceAtLeast(0)
                val x2 = (x + 1).coerceAtMost(width - 1)
                val p = src[y1 + x]
                val a = (p ushr 24) and 0xFF
                val r = sharpenChannel(
                    (p ushr 16) and 0xFF,
                    (src[y0 + x0] ushr 16) and 0xFF, (src[y0 + x] ushr 16) and 0xFF, (src[y0 + x2] ushr 16) and 0xFF,
                    (src[y1 + x0] ushr 16) and 0xFF, (src[y1 + x2] ushr 16) and 0xFF,
                    (src[y2 + x0] ushr 16) and 0xFF, (src[y2 + x] ushr 16) and 0xFF, (src[y2 + x2] ushr 16) and 0xFF,
                    strength
                )
                val g = sharpenChannel(
                    (p ushr 8) and 0xFF,
                    (src[y0 + x0] ushr 8) and 0xFF, (src[y0 + x] ushr 8) and 0xFF, (src[y0 + x2] ushr 8) and 0xFF,
                    (src[y1 + x0] ushr 8) and 0xFF, (src[y1 + x2] ushr 8) and 0xFF,
                    (src[y2 + x0] ushr 8) and 0xFF, (src[y2 + x] ushr 8) and 0xFF, (src[y2 + x2] ushr 8) and 0xFF,
                    strength
                )
                val b = sharpenChannel(
                    p and 0xFF,
                    src[y0 + x0] and 0xFF, src[y0 + x] and 0xFF, src[y0 + x2] and 0xFF,
                    src[y1 + x0] and 0xFF, src[y1 + x2] and 0xFF,
                    src[y2 + x0] and 0xFF, src[y2 + x] and 0xFF, src[y2 + x2] and 0xFF,
                    strength
                )
                pixels[y1 + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun sharpenChannel(
        center: Int,
        a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, g: Int, h: Int,
        strength: Float
    ): Int {
        val blur = ((a + b + c + d + e + f + g + h) / 8f)
        return (center + (center - blur) * strength).roundToInt().coerceIn(0, 255)
    }

    private fun clamp255(v: Float): Int = (v * 255f).roundToInt().coerceIn(0, 255)
}
