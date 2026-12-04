package com.lumicam.camera.video

import android.graphics.Color as AndroidColor

enum class VideoProfile(
    val profileName: String,
    val description: String,
    val colorSpace: String
) {
    STANDARD(
        profileName = "Standard",
        description = "Normal color space with standard gamma curve",
        colorSpace = "Rec.709"
    ),
    FLAT(
        profileName = "Flat",
        description = "Reduced contrast for more grading flexibility",
        colorSpace = "Flat (Custom)"
    ),
    LOG(
        profileName = "LUMICAM LOG",
        description = "Log gamma curve for maximum grading flexibility",
        colorSpace = "Log (Custom)"
    )
}

data class VideoProfileSettings(
    val profile: VideoProfile = VideoProfile.STANDARD,
    val dynamicRange: Float = 1.0f,  // 1.0 = standard, 1.5-2.0 = expanded
    val colorBitDepth: Int = 8,      // 8-bit or 10-bit (if supported)
    val saturation: Float = 1.0f,
    val contrast: Float = 1.0f
)

class VideoProfileManager {

    fun applyVideoProfile(profile: VideoProfile): VideoProfileSettings {
        return when (profile) {
            VideoProfile.STANDARD -> VideoProfileSettings(
                profile = profile,
                dynamicRange = 1.0f,
                colorBitDepth = 8,
                saturation = 1.0f,
                contrast = 1.0f
            )

            VideoProfile.FLAT -> VideoProfileSettings(
                profile = profile,
                dynamicRange = 1.2f,
                colorBitDepth = 8,
                saturation = 0.8f,
                contrast = 0.8f
            )

            VideoProfile.LOG -> VideoProfileSettings(
                profile = profile,
                dynamicRange = 1.8f,
                colorBitDepth = 10,
                saturation = 0.6f,
                contrast = 0.5f
            )
        }
    }

    fun getProfileDescription(profile: VideoProfile): String {
        return """
            ${profile.profileName}
            ${profile.description}
            
            Color Space: ${profile.colorSpace}
            Dynamic Range: ${when(profile) {
                VideoProfile.STANDARD -> "Standard (100%)"
                VideoProfile.FLAT -> "Expanded (120%)"
                VideoProfile.LOG -> "Maximum (180%)"
            }}
        """.trimIndent()
    }

    fun getAvailableProfiles(): List<VideoProfile> {
        return VideoProfile.values().toList()
    }

    /**
     * Calculate LUT for LOG profile
     * Maps linear video signal to log scale for expanded dynamic range
     */
    fun generateLogLUT(): IntArray {
        val lut = IntArray(256)

        for (i in 0..255) {
            val normalized = i / 255f
            
            // Log curve: compressed shadows, expanded highlights
            val logValue = if (normalized > 0) {
                val logResult = kotlin.math.ln((normalized + 0.047f).toDouble()) / kotlin.math.ln(1.047)
                (logResult.toFloat() * 0.9f) + 0.1f
            } else {
                0f
            }

            lut[i] = (logValue.coerceIn(0f, 1f) * 255).toInt()
        }

        return lut
    }

    /**
     * Calculate LUT for Flat profile
     * Reduced contrast for grading flexibility
     */
    fun generateFlatLUT(): IntArray {
        val lut = IntArray(256)

        for (i in 0..255) {
            val normalized = i / 255f
            
            // Flat curve: compressed midtones
            val flatValue = 0.3f + normalized * 0.5f

            lut[i] = (flatValue.coerceIn(0f, 1f) * 255).toInt()
        }

        return lut
    }

    /**
     * Apply gamma correction
     */
    fun applyGammaCorrection(value: Int, gamma: Float): Int {
        val normalized = value / 255f
        val corrected = Math.pow(normalized.toDouble(), (1f / gamma).toDouble()).toFloat()
        return (corrected * 255).toInt()
    }

    /**
     * Color space conversion matrix
     */
    fun getColorSpaceMatrix(profile: VideoProfile): FloatArray {
        return when (profile) {
            VideoProfile.STANDARD -> floatArrayOf(
                1.0f, 0.0f, 0.0f, 0.0f,
                0.0f, 1.0f, 0.0f, 0.0f,
                0.0f, 0.0f, 1.0f, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f
            )

            VideoProfile.FLAT -> floatArrayOf(
                0.9f, 0.0f, 0.0f, 0.0f,
                0.0f, 0.9f, 0.0f, 0.0f,
                0.0f, 0.0f, 0.9f, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f
            )

            VideoProfile.LOG -> floatArrayOf(
                0.8f, 0.1f, 0.0f, 0.0f,
                0.1f, 0.8f, 0.1f, 0.0f,
                0.0f, 0.1f, 0.8f, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f
            )
        }
    }

    /**
     * Get LUT for preview based on profile
     */
    fun getLutForPreview(profile: VideoProfile): IntArray {
        return when (profile) {
            VideoProfile.STANDARD -> IntArray(256) { it }  // Identity LUT
            VideoProfile.FLAT -> generateFlatLUT()
            VideoProfile.LOG -> generateLogLUT()
        }
    }

    /**
     * Calculate exposure recommendation for LOG profile
     */
    fun getExposureRecommendation(profile: VideoProfile): String {
        return when (profile) {
            VideoProfile.STANDARD -> "Expose normally, adjust in post if needed"
            VideoProfile.FLAT -> "Slight overexposure is beneficial for flat profiles"
            VideoProfile.LOG -> "Expose to around 70% brightness for maximum latitude"
        }
    }
}

data class VideoGradingPreset(
    val name: String,
    val profile: VideoProfile,
    val temperature: Int,     // Color temperature in Kelvin
    val tint: Int,            // Tint adjustment
    val saturation: Float,
    val contrast: Float,
    val highlights: Float,
    val shadows: Float
)

class VideoGradingPresets {

    companion object {
        val CINEMATIC = VideoGradingPreset(
            name = "Cinematic",
            profile = VideoProfile.LOG,
            temperature = 3200,
            tint = -20,
            saturation = 1.1f,
            contrast = 1.2f,
            highlights = -0.3f,
            shadows = 0.5f
        )

        val DOCUMENTARY = VideoGradingPreset(
            name = "Documentary",
            profile = VideoProfile.FLAT,
            temperature = 5500,
            tint = 0,
            saturation = 1.0f,
            contrast = 1.0f,
            highlights = 0.2f,
            shadows = 0.3f
        )

        val VIBRANT = VideoGradingPreset(
            name = "Vibrant",
            profile = VideoProfile.STANDARD,
            temperature = 5500,
            tint = 10,
            saturation = 1.3f,
            contrast = 1.1f,
            highlights = 0.1f,
            shadows = -0.2f
        )

        val MOODY = VideoGradingPreset(
            name = "Moody",
            profile = VideoProfile.LOG,
            temperature = 3000,
            tint = -30,
            saturation = 0.9f,
            contrast = 1.3f,
            highlights = -0.5f,
            shadows = 0.2f
        )

        fun getAllPresets(): List<VideoGradingPreset> {
            return listOf(CINEMATIC, DOCUMENTARY, VIBRANT, MOODY)
        }
    }
}
