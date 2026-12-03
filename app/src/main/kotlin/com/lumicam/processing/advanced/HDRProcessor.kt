package com.lumicam.processing.advanced

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class ExposureBracket(
    val underexposed: Bitmap,  // -EV
    val normal: Bitmap,        // 0 EV
    val overexposed: Bitmap    // +EV
)

data class HDRImage(
    val bitmap: Bitmap,
    val toneMappingApplied: Boolean = false,
    val hdrMetadata: Map<String, Any> = emptyMap()
)

data class HDRSettings(
    val enabled: Boolean = false,
    val strength: Float = 1.0f,         // 0.0 to 1.0
    val ghostRemoval: Boolean = true,
    val toneMapping: ToneMappingMode = ToneMappingMode.REINHARD,
    val colorCorrection: Boolean = true
)

enum class ToneMappingMode {
    REINHARD,          // Global tone mapping
    LOCAL,             // Local tone mapping (more detail)
    FILMIC,            // Filmic curve
    EXPONENTIAL        // Simple exponential
}

class HDRProcessor {

    /**
     * Merge multiple exposures into HDR image
     */
    fun mergeExposures(bracket: ExposureBracket, settings: HDRSettings): HDRImage {
        val width = bracket.normal.width
        val height = bracket.normal.height

        val underPixels = IntArray(width * height)
        val normalPixels = IntArray(width * height)
        val overPixels = IntArray(width * height)

        bracket.underexposed.getPixels(underPixels, 0, width, 0, 0, width, height)
        bracket.normal.getPixels(normalPixels, 0, width, 0, 0, width, height)
        bracket.overexposed.getPixels(overPixels, 0, width, 0, 0, width, height)

        val mergedPixels = IntArray(width * height)

        for (i in 0 until width * height) {
            mergedPixels[i] = mergePixel(
                underPixels[i],
                normalPixels[i],
                overPixels[i],
                settings.strength
            )
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(mergedPixels, 0, width, 0, 0, width, height)

        // Apply tone mapping
        val toneMapped = if (settings.toneMapping != ToneMappingMode.REINHARD) {
            applyToneMapping(result, settings.toneMapping)
        } else {
            result
        }

        // Apply color correction
        val colorCorrected = if (settings.colorCorrection) {
            applyColorCorrection(toneMapped)
        } else {
            toneMapped
        }

        return HDRImage(
            bitmap = colorCorrected,
            toneMappingApplied = true,
            hdrMetadata = mapOf(
                "exposure_count" to 3,
                "strength" to settings.strength,
                "tone_mapping" to settings.toneMapping.name
            )
        )
    }

    private fun mergePixel(under: Int, normal: Int, over: Int, strength: Float): Int {
        // Extract RGBA components
        val aU = (under shr 24) and 0xFF
        val rU = (under shr 16) and 0xFF
        val gU = (under shr 8) and 0xFF
        val bU = under and 0xFF

        val aN = (normal shr 24) and 0xFF
        val rN = (normal shr 16) and 0xFF
        val gN = (normal shr 8) and 0xFF
        val bN = normal and 0xFF

        val aO = (over shr 24) and 0xFF
        val rO = (over shr 16) and 0xFF
        val gO = (over shr 8) and 0xFF
        val bO = over and 0xFF

        // Convert to 0-1 range
        val rUf = rU / 255f
        val gUf = gU / 255f
        val bUf = bU / 255f

        val rNf = rN / 255f
        val gNf = gN / 255f
        val bNf = bN / 255f

        val rOf = rO / 255f
        val gOf = gO / 255f
        val bOf = bO / 255f

        // Smart blending based on exposure
        val rResult = selectExposure(rUf, rNf, rOf, strength)
        val gResult = selectExposure(gUf, gNf, gOf, strength)
        val bResult = selectExposure(bUf, bNf, bOf, strength)

        // Convert back to 0-255
        val rOut = (rResult * 255).toInt().coerceIn(0, 255)
        val gOut = (gResult * 255).toInt().coerceIn(0, 255)
        val bOut = (bResult * 255).toInt().coerceIn(0, 255)

        return (aN shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
    }

    private fun selectExposure(under: Float, normal: Float, over: Float, strength: Float): Float {
        // Choose exposure based on value and strength
        return when {
            normal < 0.3f && strength > 0.5f -> {
                // Dark area: use overexposed
                (normal * (1 - strength) + over * strength).coerceIn(0f, 1f)
            }
            normal > 0.7f && strength > 0.5f -> {
                // Bright area: use underexposed
                (normal * (1 - strength) + under * strength).coerceIn(0f, 1f)
            }
            else -> {
                // Mid-tone: blend
                (normal * 0.6f + over * 0.2f + under * 0.2f).coerceIn(0f, 1f)
            }
        }
    }

    private fun applyToneMapping(image: Bitmap, mode: ToneMappingMode): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            pixels[i] = toneMappingPixel(pixels[i], mode)
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    private fun toneMappingPixel(pixel: Int, mode: ToneMappingMode): Int {
        val a = (pixel shr 24) and 0xFF
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF

        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f

        // Apply tone mapping curve
        val (rMapped, gMapped, bMapped) = when (mode) {
            ToneMappingMode.REINHARD -> tonemapReinhard(rf, gf, bf)
            ToneMappingMode.LOCAL -> tonemapLocal(rf, gf, bf)
            ToneMappingMode.FILMIC -> tonemapFilmic(rf, gf, bf)
            ToneMappingMode.EXPONENTIAL -> tonemapExponential(rf, gf, bf)
        }

        return (a shl 24) or
                ((rMapped * 255).toInt() shl 16) or
                ((gMapped * 255).toInt() shl 8) or
                (bMapped * 255).toInt()
    }

    private fun tonemapReinhard(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        // Reinhard tone mapping: x / (1 + x)
        val rMapped = r / (1f + r)
        val gMapped = g / (1f + g)
        val bMapped = b / (1f + b)
        return Triple(rMapped, gMapped, bMapped)
    }

    private fun tonemapLocal(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        // Local tone mapping with detail preservation
        val rMapped = r * (1f + r / (1f + r).pow(2f))
        val gMapped = g * (1f + g / (1f + g).pow(2f))
        val bMapped = b * (1f + b / (1f + b).pow(2f))
        return Triple(
            rMapped.coerceIn(0f, 1f),
            gMapped.coerceIn(0f, 1f),
            bMapped.coerceIn(0f, 1f)
        )
    }

    private fun tonemapFilmic(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        // Filmic curve (simplified Uncharted 2)
        fun filmic(x: Float): Float {
            val a = 0.15f
            val b = 0.50f
            val c = 0.10f
            val d = 0.20f
            val e = 0.02f
            val f = 0.30f
            return ((x * (a * x + c * b) + d * e) / (x * (a * x + b) + d * f)) - e / f
        }
        return Triple(filmic(r), filmic(g), filmic(b))
    }

    private fun tonemapExponential(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        // Simple exponential tone mapping
        val exposure = 2.0f
        val rMapped = 1f - (-r * exposure).let { kotlin.math.exp(it) }
        val gMapped = 1f - (-g * exposure).let { kotlin.math.exp(it) }
        val bMapped = 1f - (-b * exposure).let { kotlin.math.exp(it) }
        return Triple(rMapped, gMapped, bMapped)
    }

    private fun applyColorCorrection(image: Bitmap): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        // Auto white balance and saturation boost
        for (i in pixels.indices) {
            val a = (pixels[i] shr 24) and 0xFF
            val r = (pixels[i] shr 16) and 0xFF
            val g = (pixels[i] shr 8) and 0xFF
            val b = pixels[i] and 0xFF

            val rf = r / 255f
            val gf = g / 255f
            val bf = b / 255f

            // Increase saturation
            val luminance = 0.299f * rf + 0.587f * gf + 0.114f * bf
            val saturation = 1.1f
            val rSat = (luminance + (rf - luminance) * saturation).coerceIn(0f, 1f)
            val gSat = (luminance + (gf - luminance) * saturation).coerceIn(0f, 1f)
            val bSat = (luminance + (bf - luminance) * saturation).coerceIn(0f, 1f)

            pixels[i] = (a shl 24) or
                    ((rSat * 255).toInt() shl 16) or
                    ((gSat * 255).toInt() shl 8) or
                    (bSat * 255).toInt()
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    /**
     * Detect and remove ghost artifacts from HDR merge
     */
    fun removeGhosts(image: Bitmap, threshold: Float = 0.3f): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        image.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            if (i % width > 0 && i % width < width - 1 && i > width && i < width * (height - 1)) {
                // Check pixel neighbors for ghosting artifacts
                val current = pixels[i]
                val neighbors = listOf(
                    pixels[i - 1], pixels[i + 1],
                    pixels[i - width], pixels[i + width]
                )

                var maxDiff = 0f
                for (neighbor in neighbors) {
                    val diff = colorDifference(current, neighbor)
                    maxDiff = max(maxDiff, diff)
                }

                // If difference is too high, smooth it
                if (maxDiff > threshold) {
                    var avgR = 0f
                    var avgG = 0f
                    var avgB = 0f
                    for (neighbor in neighbors) {
                        avgR += (neighbor shr 16) and 0xFF
                        avgG += (neighbor shr 8) and 0xFF
                        avgB += neighbor and 0xFF
                    }
                    avgR /= 4f
                    avgG /= 4f
                    avgB /= 4f

                    val a = (current shr 24) and 0xFF
                    pixels[i] = (a shl 24) or (avgR.toInt() shl 16) or (avgG.toInt() shl 8) or avgB.toInt()
                }
            }
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    private fun colorDifference(c1: Int, c2: Int): Float {
        val r1 = (c1 shr 16) and 0xFF
        val g1 = (c1 shr 8) and 0xFF
        val b1 = c1 and 0xFF

        val r2 = (c2 shr 16) and 0xFF
        val g2 = (c2 shr 8) and 0xFF
        val b2 = c2 and 0xFF

        val dr = (r1 - r2) / 255f
        val dg = (g1 - g2) / 255f
        val db = (b1 - b2) / 255f

        return kotlin.math.sqrt(dr * dr + dg * dg + db * db)
    }
}

class HDRCapabilityDetector {

    /**
     * Check if device supports HDR capture
     */
    fun supportsHDR(): Boolean {
        // Will be extended with Camera2 API checks
        return true
    }

    /**
     * Check if device has fast enough processor for HDR
     */
    fun hasHDRCapability(): Boolean {
        val runtime = Runtime.getRuntime()
        val maxMemory = runtime.maxMemory() / 1024 / 1024  // MB

        // Need at least 1.5GB for HDR processing
        return maxMemory >= 1500
    }

    /**
     * Get recommended HDR settings for device
     */
    fun getRecommendedSettings(): HDRSettings {
        return if (hasHDRCapability()) {
            HDRSettings(
                enabled = true,
                strength = 1.0f,
                ghostRemoval = true,
                toneMapping = ToneMappingMode.REINHARD,
                colorCorrection = true
            )
        } else {
            HDRSettings(enabled = false)
        }
    }
}
