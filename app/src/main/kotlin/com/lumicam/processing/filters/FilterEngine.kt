package com.lumicam.processing.filters

data class ColorAdjustment(
    val saturation: Float = 1.0f,     // 0.0 to 2.0
    val hue: Float = 0f,              // -180 to 180
    val brightness: Float = 0f,       // -1.0 to 1.0
    val contrast: Float = 1.0f,       // 0.5 to 2.0
    val temperature: Float = 0f,      // -50 to 50 (blue to warm)
    val tint: Float = 0f              // -50 to 50 (green to magenta)
)

enum class FilterCategory {
    APPLE_INSPIRED,
    FILM,
    CINEMA,
    AESTHETIC,
    MONOCHROME
}

data class FilterPreset(
    val id: String,
    val name: String,
    val category: FilterCategory,
    val description: String,
    val colorAdjustment: ColorAdjustment,
    val lutData: IntArray? = null,
    val intensity: Float = 1.0f
)

object FilterLibrary {

    // Apple-inspired filters
    val NATURAL = FilterPreset(
        id = "natural",
        name = "Natural",
        category = FilterCategory.APPLE_INSPIRED,
        description = "Neutral, true-to-life colors",
        colorAdjustment = ColorAdjustment(saturation = 1.0f, contrast = 1.0f),
        intensity = 1.0f
    )

    val WARM = FilterPreset(
        id = "warm",
        name = "Warm",
        category = FilterCategory.APPLE_INSPIRED,
        description = "Warm, golden tones",
        colorAdjustment = ColorAdjustment(
            temperature = 30f,
            saturation = 1.1f,
            brightness = 0.1f
        ),
        intensity = 1.0f
    )

    val COOL = FilterPreset(
        id = "cool",
        name = "Cool",
        category = FilterCategory.APPLE_INSPIRED,
        description = "Cool, blue-tinted colors",
        colorAdjustment = ColorAdjustment(
            temperature = -30f,
            saturation = 1.0f,
            brightness = -0.05f
        ),
        intensity = 1.0f
    )

    val VIVID = FilterPreset(
        id = "vivid",
        name = "Vivid",
        category = FilterCategory.APPLE_INSPIRED,
        description = "Bold, vibrant colors",
        colorAdjustment = ColorAdjustment(
            saturation = 1.3f,
            contrast = 1.2f,
            brightness = 0.05f
        ),
        intensity = 1.0f
    )

    val CINEMATIC = FilterPreset(
        id = "cinematic",
        name = "Cinematic",
        category = FilterCategory.APPLE_INSPIRED,
        description = "Movie-like color grading",
        colorAdjustment = ColorAdjustment(
            saturation = 1.1f,
            contrast = 1.15f,
            temperature = 20f,
            brightness = 0.05f
        ),
        intensity = 1.0f
    )

    // Film-inspired filters
    val KODAK = FilterPreset(
        id = "kodak",
        name = "Kodak",
        category = FilterCategory.FILM,
        description = "Warm, vintage Kodak film look",
        colorAdjustment = ColorAdjustment(
            temperature = 40f,
            saturation = 0.95f,
            brightness = 0.08f,
            contrast = 1.1f
        ),
        intensity = 1.0f
    )

    val FUJIFILM = FilterPreset(
        id = "fujifilm",
        name = "Fujifilm",
        category = FilterCategory.FILM,
        description = "Rich, saturated film look",
        colorAdjustment = ColorAdjustment(
            saturation = 1.2f,
            contrast = 1.1f,
            temperature = 15f
        ),
        intensity = 1.0f
    )

    val ANALOG = FilterPreset(
        id = "analog",
        name = "Analog",
        category = FilterCategory.FILM,
        description = "Classic analog film grain",
        colorAdjustment = ColorAdjustment(
            saturation = 0.9f,
            contrast = 1.05f,
            brightness = -0.05f
        ),
        intensity = 1.0f
    )

    val VINTAGE = FilterPreset(
        id = "vintage",
        name = "Vintage",
        category = FilterCategory.FILM,
        description = "Faded, aged film appearance",
        colorAdjustment = ColorAdjustment(
            saturation = 0.7f,
            contrast = 0.9f,
            brightness = 0.15f
        ),
        intensity = 1.0f
    )

    // Cinema filters
    val TEAL_ORANGE = FilterPreset(
        id = "teal_orange",
        name = "Teal & Orange",
        category = FilterCategory.CINEMA,
        description = "Popular cinema color grading",
        colorAdjustment = ColorAdjustment(
            temperature = -20f,
            tint = 15f,
            saturation = 1.1f,
            contrast = 1.2f
        ),
        intensity = 1.0f
    )

    val HOLLYWOOD = FilterPreset(
        id = "hollywood",
        name = "Hollywood",
        category = FilterCategory.CINEMA,
        description = "Professional cinema look",
        colorAdjustment = ColorAdjustment(
            saturation = 1.15f,
            contrast = 1.25f,
            brightness = 0.05f
        ),
        intensity = 1.0f
    )

    val BLEACH_BYPASS = FilterPreset(
        id = "bleach_bypass",
        name = "Bleach Bypass",
        category = FilterCategory.CINEMA,
        description = "High-contrast, low-saturation look",
        colorAdjustment = ColorAdjustment(
            saturation = 0.6f,
            contrast = 1.4f,
            brightness = 0.1f
        ),
        intensity = 1.0f
    )

    val MOODY_CINEMA = FilterPreset(
        id = "moody_cinema",
        name = "Moody Cinema",
        category = FilterCategory.CINEMA,
        description = "Dark, atmospheric look",
        colorAdjustment = ColorAdjustment(
            saturation = 1.0f,
            contrast = 1.2f,
            brightness = -0.15f,
            temperature = -15f
        ),
        intensity = 1.0f
    )

    // Aesthetic filters
    val PASTEL = FilterPreset(
        id = "pastel",
        name = "Pastel",
        category = FilterCategory.AESTHETIC,
        description = "Soft, pastel color palette",
        colorAdjustment = ColorAdjustment(
            saturation = 0.7f,
            contrast = 0.8f,
            brightness = 0.2f
        ),
        intensity = 1.0f
    )

    val DREAMY = FilterPreset(
        id = "dreamy",
        name = "Dreamy",
        category = FilterCategory.AESTHETIC,
        description = "Soft, hazy appearance",
        colorAdjustment = ColorAdjustment(
            saturation = 0.8f,
            contrast = 0.7f,
            brightness = 0.25f
        ),
        intensity = 1.0f
    )

    val SOFT = FilterPreset(
        id = "soft",
        name = "Soft",
        category = FilterCategory.AESTHETIC,
        description = "Gentle, flattering tones",
        colorAdjustment = ColorAdjustment(
            saturation = 0.9f,
            contrast = 0.9f,
            brightness = 0.1f
        ),
        intensity = 1.0f
    )

    val GOLDEN_HOUR = FilterPreset(
        id = "golden_hour",
        name = "Golden Hour",
        category = FilterCategory.AESTHETIC,
        description = "Warm sunset-like glow",
        colorAdjustment = ColorAdjustment(
            temperature = 50f,
            saturation = 1.1f,
            brightness = 0.15f,
            contrast = 1.1f
        ),
        intensity = 1.0f
    )

    val DARK_MOODY = FilterPreset(
        id = "dark_moody",
        name = "Dark Moody",
        category = FilterCategory.AESTHETIC,
        description = "Dark, mysterious atmosphere",
        colorAdjustment = ColorAdjustment(
            saturation = 0.95f,
            contrast = 1.3f,
            brightness = -0.2f,
            temperature = -10f
        ),
        intensity = 1.0f
    )

    // Monochrome filters
    val BW_CLASSIC = FilterPreset(
        id = "bw_classic",
        name = "Classic B&W",
        category = FilterCategory.MONOCHROME,
        description = "Classic black and white",
        colorAdjustment = ColorAdjustment(
            saturation = 0.0f,
            contrast = 1.1f,
            brightness = 0.05f
        ),
        intensity = 1.0f
    )

    val BW_NOIR = FilterPreset(
        id = "bw_noir",
        name = "Noir",
        category = FilterCategory.MONOCHROME,
        description = "High-contrast noir style",
        colorAdjustment = ColorAdjustment(
            saturation = 0.0f,
            contrast = 1.5f,
            brightness = -0.1f
        ),
        intensity = 1.0f
    )

    val BW_HIGH_CONTRAST = FilterPreset(
        id = "bw_high_contrast",
        name = "High Contrast",
        category = FilterCategory.MONOCHROME,
        description = "Bold black and white",
        colorAdjustment = ColorAdjustment(
            saturation = 0.0f,
            contrast = 1.6f,
            brightness = 0.1f
        ),
        intensity = 1.0f
    )

    fun getAllFilters(): List<FilterPreset> {
        return listOf(
            NATURAL, WARM, COOL, VIVID, CINEMATIC,
            KODAK, FUJIFILM, ANALOG, VINTAGE,
            TEAL_ORANGE, HOLLYWOOD, BLEACH_BYPASS, MOODY_CINEMA,
            PASTEL, DREAMY, SOFT, GOLDEN_HOUR, DARK_MOODY,
            BW_CLASSIC, BW_NOIR, BW_HIGH_CONTRAST
        )
    }

    fun getFiltersByCategory(category: FilterCategory): List<FilterPreset> {
        return getAllFilters().filter { it.category == category }
    }

    fun getFilterById(id: String): FilterPreset? {
        return getAllFilters().find { it.id == id }
    }
}

class FilterEngine {

    fun applyFilter(
        pixel: Int,
        filter: FilterPreset,
        intensity: Float = 1.0f
    ): Int {
        val adjustment = filter.colorAdjustment
        val finalIntensity = (filter.intensity * intensity).coerceIn(0f, 1f)

        // Extract RGB components
        val a = (pixel shr 24) and 0xFF
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF

        // Normalize to 0-1 range
        var rf = r / 255f
        var gf = g / 255f
        var bf = b / 255f

        // Apply brightness
        rf = (rf + adjustment.brightness * finalIntensity).coerceIn(0f, 1f)
        gf = (gf + adjustment.brightness * finalIntensity).coerceIn(0f, 1f)
        bf = (bf + adjustment.brightness * finalIntensity).coerceIn(0f, 1f)

        // Apply contrast
        val contrastFactor = adjustment.contrast - 1f
        rf = (rf + (rf - 0.5f) * contrastFactor * finalIntensity).coerceIn(0f, 1f)
        gf = (gf + (gf - 0.5f) * contrastFactor * finalIntensity).coerceIn(0f, 1f)
        bf = (bf + (bf - 0.5f) * contrastFactor * finalIntensity).coerceIn(0f, 1f)

        // Apply temperature (Kelvin shift)
        if (adjustment.temperature > 0) {
            // Warm: increase red
            rf = (rf + adjustment.temperature / 100f * finalIntensity).coerceIn(0f, 1f)
        } else {
            // Cool: increase blue
            bf = (bf - adjustment.temperature / 100f * finalIntensity).coerceIn(0f, 1f)
        }

        // Apply saturation as an interpolation around luminance.
        val luminance = 0.299f * rf + 0.587f * gf + 0.114f * bf
        val saturationFactor = adjustment.saturation - 1f
        rf = (rf + (rf - luminance) * saturationFactor * finalIntensity).coerceIn(0f, 1f)
        gf = (gf + (gf - luminance) * saturationFactor * finalIntensity).coerceIn(0f, 1f)
        bf = (bf + (bf - luminance) * saturationFactor * finalIntensity).coerceIn(0f, 1f)

        // Apply tint (green/magenta) after color shifts.
        if (adjustment.tint != 0f) {
            val tintAmount = adjustment.tint / 100f * finalIntensity
            gf = (gf - tintAmount).coerceIn(0f, 1f)
            rf = (rf + tintAmount * 0.5f).coerceIn(0f, 1f)
            bf = (bf + tintAmount * 0.5f).coerceIn(0f, 1f)
        }

        // Apply hue rotation around the neutral gray axis.
        if (adjustment.hue != 0f) {
            val rotated = rotateHue(rf, gf, bf, adjustment.hue * finalIntensity)
            rf = rotated[0]
            gf = rotated[1]
            bf = rotated[2]
        }

        // Convert back to 0-255 range, then apply an optional 256-entry LUT.
        val adjustedPixel = packRgb(a, rf, gf, bf)
        val finalPixel = filter.lutData?.let { lut ->
            blendPixels(adjustedPixel, applyLut(adjustedPixel, lut), finalIntensity)
        } ?: adjustedPixel

        return finalPixel
    }

    fun applyLut(pixel: Int, lut: IntArray): Int {
        if (lut.size != 256) return pixel
        val a = (pixel shr 24) and 0xFF
        val r = lut[(pixel shr 16) and 0xFF]
        val g = lut[(pixel shr 8) and 0xFF]
        val b = lut[pixel and 0xFF]
        return (a shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    }

    fun applyLutToFrame(frame: IntArray, lut: IntArray): IntArray {
        return IntArray(frame.size) { i -> applyLut(frame[i], lut) }
    }

    private fun packRgb(a: Int, r: Float, g: Float, b: Float): Int {
        return (a shl 24) or
            (((r * 255).toInt().coerceIn(0, 255)) shl 16) or
            (((g * 255).toInt().coerceIn(0, 255)) shl 8) or
            ((b * 255).toInt().coerceIn(0, 255))
    }

    private fun blendPixels(original: Int, processed: Int, intensity: Float): Int {
        val t = intensity.coerceIn(0f, 1f)
        val a = (original shr 24) and 0xFF
        fun channel(shift: Int): Int {
            val o = (original shr shift) and 0xFF
            val p = (processed shr shift) and 0xFF
            return (o + (p - o) * t).toInt().coerceIn(0, 255)
        }
        return (a shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private fun rotateHue(r: Float, g: Float, b: Float, degrees: Float): FloatArray {
        val rad = Math.toRadians(degrees.toDouble())
        val cos = kotlin.math.cos(rad).toFloat()
        val sin = kotlin.math.sin(rad).toFloat()

        // RGB luminance-preserving hue rotation matrix.
        val m = floatArrayOf(
            0.213f + cos * 0.787f - sin * 0.213f,
            0.715f - cos * 0.715f - sin * 0.715f,
            0.072f - cos * 0.072f + sin * 0.928f,
            0.213f - cos * 0.213f + sin * 0.143f,
            0.715f + cos * 0.285f + sin * 0.140f,
            0.072f - cos * 0.072f - sin * 0.283f,
            0.213f - cos * 0.213f - sin * 0.787f,
            0.715f - cos * 0.715f + sin * 0.715f,
            0.072f + cos * 0.928f + sin * 0.072f
        )

        return floatArrayOf(
            (r * m[0] + g * m[1] + b * m[2]).coerceIn(0f, 1f),
            (r * m[3] + g * m[4] + b * m[5]).coerceIn(0f, 1f),
            (r * m[6] + g * m[7] + b * m[8]).coerceIn(0f, 1f)
        )
    }

    fun applyFilterToFrame(
        frame: IntArray,
        filter: FilterPreset,
        intensity: Float = 1.0f
    ): IntArray {
        return IntArray(frame.size) { i ->
            applyFilter(frame[i], filter, intensity)
        }
    }

    fun blendFilters(
        pixel: Int,
        filter1: FilterPreset,
        filter2: FilterPreset,
        blend: Float
    ): Int {
        val p1 = applyFilter(pixel, filter1, 1.0f)
        val p2 = applyFilter(pixel, filter2, 1.0f)

        val a1 = (p1 shr 24) and 0xFF
        val r1 = (p1 shr 16) and 0xFF
        val g1 = (p1 shr 8) and 0xFF
        val b1 = p1 and 0xFF

        val a2 = (p2 shr 24) and 0xFF
        val r2 = (p2 shr 16) and 0xFF
        val g2 = (p2 shr 8) and 0xFF
        val b2 = p2 and 0xFF

        val rOut = (r1 * (1f - blend) + r2 * blend).toInt()
        val gOut = (g1 * (1f - blend) + g2 * blend).toInt()
        val bOut = (b1 * (1f - blend) + b2 * blend).toInt()

        return (a1 shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
    }
}
