package com.lumicam.processing.advanced

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Best-effort Kotlin port of SmoothCam WatermarkRenderer capsule/frame output. */
enum class SmoothCamGlassMode { LIQUID_GLASS, BLUR_ONLY, OFF }
enum class SmoothCamWatermarkStyle { GLASS, FRAME, POLAROID }

data class SmoothCamWatermarkConfig(
    val enabled: Boolean = false,
    val glassMode: SmoothCamGlassMode = SmoothCamGlassMode.LIQUID_GLASS,
    val tintOpacity: Int = 50,
    val refractionStrength: Int = 55,
    val highlightStrength: Int = 60,
    val blurStrength: Int = 55,
    val accentColor: Int = Color.rgb(0, 212, 255),
    val deviceName: String = SmoothCamWatermark.deviceDisplayName(),
    val exposureInfo: String = "",
    val timeInfo: String = SmoothCamWatermark.formatTimestampNow(),
    val style: SmoothCamWatermarkStyle = SmoothCamWatermarkStyle.GLASS,
    val frameSpecs: String = "",
    val frameTime: String = SmoothCamWatermark.formatFrameTimestampNow(),
    val heightPct: Int = 100,
    val widthPct: Int = 91,
    val roundPct: Int = 100
)

object SmoothCamWatermark {
    const val DEFAULT_WIDTH_PCT = 91
    const val DEFAULT_HEIGHT_PCT = 100
    const val DEFAULT_ROUND_PCT = 100
    const val MIN_WIDTH_PCT = 50
    const val MIN_HEIGHT_PCT = 60
    const val MAX_HEIGHT_PCT = 160

    fun apply(source: Bitmap, config: SmoothCamWatermarkConfig, rotationDegrees: Int = 0): Bitmap {
        if (!config.enabled || source.width < 200 || source.height < 200) return source
        return if (config.style == SmoothCamWatermarkStyle.GLASS) {
            val result = source.copy(Bitmap.Config.ARGB_8888, true)
            drawOnBitmap(result, config, rotationDegrees)
            result
        } else {
            applyFrame(source, config, rotationDegrees)
        }
    }

    fun drawOnBitmap(bitmap: Bitmap, config: SmoothCamWatermarkConfig, rotationDegrees: Int = 0) {
        if (!config.enabled || bitmap.width < 200 || bitmap.height < 200) return
        val canvas = Canvas(bitmap)
        canvas.save()
        when ((rotationDegrees % 360 + 360) % 360) {
            90 -> { canvas.translate(bitmap.width.toFloat(), 0f); canvas.rotate(90f) }
            180 -> { canvas.translate(bitmap.width.toFloat(), bitmap.height.toFloat()); canvas.rotate(180f) }
            270 -> { canvas.translate(0f, bitmap.height.toFloat()); canvas.rotate(270f) }
        }
        drawCapsuleAtBottom(canvas, bitmap.width, bitmap.height, config)
        canvas.restore()
    }

    fun applyFrame(source: Bitmap, config: SmoothCamWatermarkConfig, rotationDegrees: Int = 0): Bitmap {
        if (!config.enabled || config.style == SmoothCamWatermarkStyle.GLASS) return source
        val src = if (rotationDegrees % 360 != 0) rotateBitmap(source, rotationDegrees) else source
        val result = drawFrame(src, config)
        if (src != source) src.recycle()
        return if (rotationDegrees % 360 == 0) result else rotateBitmap(result, -rotationDegrees).also { result.recycle() }
    }

    private fun drawCapsuleAtBottom(canvas: Canvas, width: Int, height: Int, config: SmoothCamWatermarkConfig) {
        val minSide = minOf(width, height).toFloat()
        val capsuleWidth = (config.widthPct.coerceIn(MIN_WIDTH_PCT, 100) / 100f) * width
        val capsuleHeight = maxOf(68f, 0.084f * minSide) * (config.heightPct.coerceIn(MIN_HEIGHT_PCT, MAX_HEIGHT_PCT) / 100f)
        val left = (width - capsuleWidth) / 2f
        val top = height - maxOf(26f, minSide * 0.032f) - capsuleHeight
        val rect = RectF(left, top, left + capsuleWidth, top + capsuleHeight)
        val radius = capsuleHeight * 0.5f * (config.roundPct.coerceIn(0, 100) / 100f)
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        // Real drawn glass backing; no `UnsupportedOperationException` placeholder.
        canvas.save()
        canvas.clipPath(path)
        val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        glassPaint.color = when (config.glassMode) {
            SmoothCamGlassMode.OFF -> Color.argb(180, 18, 20, 26)
            SmoothCamGlassMode.BLUR_ONLY -> Color.argb(110, 18, 20, 26)
            SmoothCamGlassMode.LIQUID_GLASS -> Color.argb(96, 245, 245, 255)
        }
        canvas.drawRect(rect, glassPaint)
        canvas.restore()

        val highlight = Paint(Paint.ANTI_ALIAS_FLAG)
        if (config.glassMode != SmoothCamGlassMode.OFF && config.highlightStrength > 0) {
            highlight.shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(Color.argb(120, 255, 255, 255), Color.argb(30, 255, 255, 255), Color.WHITE, Color.argb(70, 215, 232, 255)),
                floatArrayOf(0f, 0.36f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rect, radius, radius, highlight)
        }

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1.5f, capsuleHeight * 0.014f)
            color = if (config.glassMode == SmoothCamGlassMode.OFF) Color.argb(68, 255, 255, 255) else Color.argb(140, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, radius, radius, border)

        val pad = capsuleHeight * 0.55f
        val centerY = rect.centerY()
        val devicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(240, 245, 245, 245)
            textSize = capsuleHeight * 0.32f
            isFakeBoldText = true
            setShadowLayer(capsuleHeight * 0.08f, 0f, capsuleHeight * 0.028f, Color.argb(180, 0, 0, 0))
        }
        val appPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColor
            textSize = capsuleHeight * 0.205f
            isFakeBoldText = true
            letterSpacing = 0.06f
        }
        canvas.drawText(config.deviceName, rect.left + pad, centerY - capsuleHeight * 0.10f, devicePaint)
        canvas.drawText("LUMICAM", rect.left + pad, centerY + capsuleHeight * 0.22f, appPaint)

        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = capsuleHeight * 0.21f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(config.exposureInfo, rect.right - pad, centerY - capsuleHeight * 0.08f, infoPaint)
        canvas.drawText(config.timeInfo, rect.right - pad, centerY + capsuleHeight * 0.20f, infoPaint)
    }

    private fun drawFrame(source: Bitmap, config: SmoothCamWatermarkConfig): Bitmap {
        val width = source.width
        val height = source.height
        val minSide = minOf(width, height).toFloat()
        val polaroid = config.style == SmoothCamWatermarkStyle.POLAROID
        val margin = if (polaroid) maxOf(18f, 0.034f * minSide) else 0f
        val bottom = maxOf(84f, 0.095f * minSide) * (config.heightPct.coerceIn(MIN_HEIGHT_PCT, MAX_HEIGHT_PCT) / 100f)
        val out = Bitmap.createBitmap(
            (width + margin * 2f).toInt(),
            (height + margin + bottom + if (polaroid) bottom * 0.4f else 0f).toInt(),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(out)
        canvas.drawColor(if (polaroid) Color.rgb(249, 248, 245) else Color.WHITE)
        canvas.drawBitmap(source, margin, margin, Paint(Paint.FILTER_BITMAP_FLAG))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(21, 23, 26); isFakeBoldText = true; textSize = bottom * 0.3f }
        canvas.drawText(config.deviceName, margin + bottom * 0.6f, height + margin + bottom * 0.55f, paint)
        canvas.drawText(config.frameSpecs.ifEmpty { config.exposureInfo }, out.width - margin - bottom * 0.6f, height + margin + bottom * 0.35f, paint.apply { textAlign = Paint.Align.RIGHT; textSize = bottom * 0.235f })
        canvas.drawText(config.frameTime.ifEmpty { config.timeInfo }, out.width - margin - bottom * 0.6f, height + margin + bottom * 0.70f, paint.apply { textAlign = Paint.Align.RIGHT; textSize = bottom * 0.17f })
        return out
    }

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun deviceDisplayName(): String {
        val brand = Build.BRAND?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        return when {
            model.isEmpty() -> brand.ifEmpty { "Android" }
            brand.isEmpty() || model.startsWith(brand, ignoreCase = true) -> model
            brand.length <= 4 -> brand.uppercase(Locale.US) + " " + model
            else -> brand.replaceFirstChar { it.uppercaseChar() } + " " + model
        }
    }

    fun formatTimestampNow(): String = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US).format(Date())
    fun formatFrameTimestampNow(): String = SimpleDateFormat("yyyy.MM.dd HH:mm:ss", Locale.US).format(Date())
}
