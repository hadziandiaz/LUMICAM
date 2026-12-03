package com.lumicam.processing.advanced

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

data class NightModeSettings(
    val enabled: Boolean = false,
    val brightness: Float = 0.8f,       // 0.0 to 1.0
    val noiseReduction: Float = 0.7f,   // 0.0 to 1.0
    val colorBoost: Float = 0.6f,       // 0.0 to 1.0
    val shadowDetail: Float = 0.8f,     // 0.0 to 1.0
    val enableDenoising: Boolean = true
)

class NightModeProcessor {

    /**
     * Process image for low-light conditions
     */
    fun processNightMode(image: Bitmap, settings: NightModeSettings): Bitmap {
        if (!settings.enabled) {
            return image
        }

        var result = image

        // Step 1: Noise reduction (most important for night mode)
        if (settings.enableDenoising) {
            result = applyDenoising(result, settings.noiseReduction)
        }

        // Step 2: Brightness enhancement
        result = enhanceBrightness(result, settings.brightness, settings.shadowDetail)

        // Step 3: Color boost
        result = boostColor(result, settings.colorBoost)

        // Step 4: Sharpen details
        result = sharpenDetails(result, settings.shadowDetail * 0.5f)

        return result
    }

    private fun applyDenoising(image: Bitmap, strength: Float): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        val denoised = IntArray(width * height)

        // Bilateral filter for edge-preserving denoising
        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                denoised[idx] = bilateralFilter(pixels, x, y, width, height, strength)
            }
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(denoised, 0, width, 0, 0, width, height)
        return result
    }

    private fun bilateralFilter(pixels: IntArray, x: Int, y: Int, width: Int, height: Int, strength: Float): Int {
        val radius = 2
        val sigmaRange = 0.1f + strength * 0.1f
        val sigmaSpatial = 1.5f

        var totalR = 0f
        var totalG = 0f
        var totalB = 0f
        var totalWeight = 0f

        val centerIdx = y * width + x
        val centerPixel = pixels[centerIdx]
        val centerR = ((centerPixel shr 16) and 0xFF) / 255f
        val centerG = ((centerPixel shr 8) and 0xFF) / 255f
        val centerB = (centerPixel and 0xFF) / 255f

        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                val ny = (y + dy).coerceIn(0, height - 1)
                val nx = (x + dx).coerceIn(0, width - 1)
                val idx = ny * width + nx

                val pixel = pixels[idx]
                val r = ((pixel shr 16) and 0xFF) / 255f
                val g = ((pixel shr 8) and 0xFF) / 255f
                val b = (pixel and 0xFF) / 255f

                // Spatial distance
                val spatialDist = sqrt((dx * dx + dy * dy).toFloat())
                val spatialWeight = (-spatialDist * spatialDist / (2f * sigmaSpatial * sigmaSpatial)).let { kotlin.math.exp(it) }

                // Range distance
                val dr = r - centerR
                val dg = g - centerG
                val db = b - centerB
                val rangeDist = sqrt(dr * dr + dg * dg + db * db)
                val rangeWeight = (-rangeDist * rangeDist / (2f * sigmaRange * sigmaRange)).let { kotlin.math.exp(it) }

                val weight = spatialWeight * rangeWeight
                totalR += r * weight
                totalG += g * weight
                totalB += b * weight
                totalWeight += weight
            }
        }

        val a = (pixels[centerIdx] shr 24) and 0xFF
        val rOut = ((totalR / totalWeight) * 255).toInt().coerceIn(0, 255)
        val gOut = ((totalG / totalWeight) * 255).toInt().coerceIn(0, 255)
        val bOut = ((totalB / totalWeight) * 255).toInt().coerceIn(0, 255)

        return (a shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
    }

    private fun enhanceBrightness(image: Bitmap, brightness: Float, shadowDetail: Float): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            val a = (pixels[i] shr 24) and 0xFF
            val r = ((pixels[i] shr 16) and 0xFF) / 255f
            val g = ((pixels[i] shr 8) and 0xFF) / 255f
            val b = (pixels[i] and 0xFF) / 255f

            // Curve-based brightness enhancement
            val rEnhanced = enhanceCurve(r, brightness, shadowDetail)
            val gEnhanced = enhanceCurve(g, brightness, shadowDetail)
            val bEnhanced = enhanceCurve(b, brightness, shadowDetail)

            pixels[i] = (a shl 24) or
                    ((rEnhanced * 255).toInt() shl 16) or
                    ((gEnhanced * 255).toInt() shl 8) or
                    (bEnhanced * 255).toInt()
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    private fun enhanceCurve(value: Float, brightness: Float, shadowDetail: Float): Float {
        // S-curve for night mode: lift shadows, preserve highlights
        var enhanced = value.pow(1f / (1f + brightness * 0.5f))

        // Additional shadow lifting
        if (enhanced < 0.5f) {
            enhanced = enhanced * (1f + shadowDetail * 0.5f)
        }

        return enhanced.coerceIn(0f, 1f)
    }

    private fun boostColor(image: Bitmap, boost: Float): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            val a = (pixels[i] shr 24) and 0xFF
            val r = ((pixels[i] shr 16) and 0xFF) / 255f
            val g = ((pixels[i] shr 8) and 0xFF) / 255f
            val b = (pixels[i] and 0xFF) / 255f

            // Increase saturation for night mode
            val luminance = 0.299f * r + 0.587f * g + 0.114f * b
            val saturation = 1.0f + boost * 0.3f

            val rBoosted = (luminance + (r - luminance) * saturation).coerceIn(0f, 1f)
            val gBoosted = (luminance + (g - luminance) * saturation).coerceIn(0f, 1f)
            val bBoosted = (luminance + (b - luminance) * saturation).coerceIn(0f, 1f)

            pixels[i] = (a shl 24) or
                    ((rBoosted * 255).toInt() shl 16) or
                    ((gBoosted * 255).toInt() shl 8) or
                    (bBoosted * 255).toInt()
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    private fun sharpenDetails(image: Bitmap, strength: Float): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        val sharpened = IntArray(width * height)

        // Unsharp mask kernel
        val kernel = floatArrayOf(
            0f, -0.25f * strength, 0f,
            -0.25f * strength, 1f + strength, -0.25f * strength,
            0f, -0.25f * strength, 0f
        )

        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val idx = y * width + x

                var r = 0f
                var g = 0f
                var b = 0f

                // Apply kernel
                var kidx = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nidx = (y + dy) * width + (x + dx)
                        val pixel = pixels[nidx]
                        val weight = kernel[kidx]

                        r += ((pixel shr 16) and 0xFF) * weight
                        g += ((pixel shr 8) and 0xFF) * weight
                        b += (pixel and 0xFF) * weight

                        kidx++
                    }
                }

                val a = (pixels[idx] shr 24) and 0xFF
                sharpened[idx] = (a shl 24) or
                        (r.toInt().coerceIn(0, 255) shl 16) or
                        (g.toInt().coerceIn(0, 255) shl 8) or
                        b.toInt().coerceIn(0, 255)
            }
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(sharpened, 0, width, 0, 0, width, height)
        return result
    }
}

class LowLightEnhancer {

    /**
     * Automatic enhancement for low-light images
     */
    fun autoEnhance(image: Bitmap): Bitmap {
        // Analyze image brightness
        val brightness = calculateAverageBrightness(image)

        val settings = when {
            brightness < 0.2f -> {
                // Very dark
                NightModeSettings(
                    enabled = true,
                    brightness = 0.9f,
                    noiseReduction = 0.8f,
                    colorBoost = 0.7f,
                    shadowDetail = 0.9f
                )
            }
            brightness < 0.4f -> {
                // Dark
                NightModeSettings(
                    enabled = true,
                    brightness = 0.7f,
                    noiseReduction = 0.6f,
                    colorBoost = 0.5f,
                    shadowDetail = 0.7f
                )
            }
            else -> {
                // Slightly dark
                NightModeSettings(
                    enabled = true,
                    brightness = 0.5f,
                    noiseReduction = 0.4f,
                    colorBoost = 0.3f,
                    shadowDetail = 0.5f
                )
            }
        }

        val processor = NightModeProcessor()
        return processor.processNightMode(image, settings)
    }

    private fun calculateAverageBrightness(image: Bitmap): Float {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        var totalBrightness = 0f

        for (pixel in pixels) {
            val r = ((pixel shr 16) and 0xFF) / 255f
            val g = ((pixel shr 8) and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f

            // Luminance calculation
            val luminance = 0.299f * r + 0.587f * g + 0.114f * b
            totalBrightness += luminance
        }

        return totalBrightness / pixels.size
    }

    /**
     * Get enhancement intensity for UI feedback
     */
    fun getEnhancementIntensity(image: Bitmap): Float {
        val brightness = calculateAverageBrightness(image)
        return (1f - brightness).coerceIn(0f, 1f)
    }
}
