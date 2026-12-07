package com.lumicam.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.camera.engine.AfArea
import com.lumicam.ui.theme.LumicamColors

@Composable
fun TechLabel(text: String, color: Color = LumicamColors.TextSecondary, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        fontFamily = FontFamily.Monospace,
        modifier = modifier
    )
}

@Composable
fun TechValue(text: String, color: Color = LumicamColors.Text, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        modifier = modifier
    )
}

@Composable
fun ProPanel(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(LumicamColors.Surface)
            .border(1.dp, LumicamColors.Line, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = LumicamColors.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "CLOSE",
                color = LumicamColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LumicamColors.Line)
        )
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF0D0D10))
            .border(1.dp, LumicamColors.Line, RoundedCornerShape(6.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (selected) LumicamColors.Amber else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(index) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = when {
                        !enabled -> LumicamColors.TextDim
                        selected -> LumicamColors.AmberOn
                        else -> LumicamColors.TextSecondary
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun ValueSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TechLabel(label, modifier = Modifier.weight(1f))
            TechValue(valueText, color = if (enabled) LumicamColors.Amber else LumicamColors.TextDim)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = if (enabled) LumicamColors.Amber else LumicamColors.TextDim,
                activeTrackColor = if (enabled) LumicamColors.Amber else LumicamColors.TextDim,
                inactiveTrackColor = LumicamColors.LineStrong,
                disabledThumbColor = LumicamColors.TextDim,
                disabledActiveTrackColor = LumicamColors.Line,
                disabledInactiveTrackColor = LumicamColors.Line
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun ToggleRow(
    label: String,
    description: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            TechLabel(label, color = if (enabled) LumicamColors.Text else LumicamColors.TextDim)
            if (description != null) {
                Text(
                    text = description,
                    color = LumicamColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LumicamColors.AmberOn,
                checkedTrackColor = LumicamColors.Amber,
                uncheckedThumbColor = LumicamColors.TextSecondary,
                uncheckedTrackColor = Color(0xFF2A2A30),
                disabledCheckedThumbColor = LumicamColors.TextDim,
                disabledUncheckedThumbColor = LumicamColors.TextDim
            )
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        color = LumicamColors.TextDim,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
    )
}

/**
 * Professional viewfinder overlay.
 *
 * Draws a grid of small focus brackets. Color is driven by the real AF state:
 * white = idle/inactive, amber = scanning/searching, green = locked/focused,
 * red = not focused. No indicator is invented.
 */
/** Pixel rect of the letterboxed (FIT_CENTER) preview inside a full-size canvas. */
data class PreviewRect(val left: Float, val top: Float, val width: Float, val height: Float)

fun computePreviewRect(containerW: Float, containerH: Float, aspect: Float): PreviewRect {
    if (containerW <= 0f || containerH <= 0f || aspect <= 0f) {
        return PreviewRect(0f, 0f, containerW, containerH)
    }
    val containerAspect = containerW / containerH
    return if (containerAspect > aspect) {
        val rectW = containerH * aspect
        PreviewRect((containerW - rectW) / 2f, 0f, rectW, containerH)
    } else {
        val rectH = containerW / aspect
        PreviewRect(0f, (containerH - rectH) / 2f, containerW, rectH)
    }
}

@Composable
fun AfOverlay(
    focusX: Float,
    focusY: Float,
    afColor: Color,
    showGrid: Boolean,
    showGuides: Boolean,
    showAfPoints: Boolean,
    manualFocus: Boolean = false,
    previewAspect: Float = 0.75f,
    afArea: AfArea = AfArea.TRACK,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // All overlays are drawn inside the actual preview rect (FIT_CENTER
        // letterbox), never across the black bars.
        val rect = computePreviewRect(w, h, previewAspect)
        val left = rect.left
        val top = rect.top
        val rw = rect.width
        val rh = rect.height
        val centerX = left + rw / 2f
        val centerY = top + rh / 2f

        val faint = Color.White.copy(alpha = 0.22f)
        val guideColor = Color.White.copy(alpha = 0.35f)

        if (showGuides) {
            listOf(0.90f, 0.80f).forEach { fraction ->
                val marginX = rw * (1f - fraction) / 2f
                val marginY = rh * (1f - fraction) / 2f
                drawRect(
                    color = guideColor,
                    topLeft = Offset(left + marginX, top + marginY),
                    size = androidx.compose.ui.geometry.Size(rw - marginX * 2f, rh - marginY * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        if (showGrid) {
            for (i in 1..2) {
                val x = left + rw * i / 3f
                val y = top + rh * i / 3f
                drawLine(faint, Offset(x, top), Offset(x, top + rh), strokeWidth = 1.dp.toPx())
                drawLine(faint, Offset(left, y), Offset(left + rw, y), strokeWidth = 1.dp.toPx())
            }
            // center cross
            drawLine(
                guideColor,
                Offset(centerX - 14.dp.toPx(), centerY),
                Offset(centerX + 14.dp.toPx(), centerY),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                guideColor,
                Offset(centerX, centerY - 14.dp.toPx()),
                Offset(centerX, centerY + 14.dp.toPx()),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Configurable AF area patterns. Color reflects REAL Camera2 AF state
        // (green=locked/focused, amber=scanning, red=not focused, white=idle).
        // WIDE/ZONE/SPOT show the active AF region; TRACK uses the real luma
        // subject tracker to move the 5x3 array with the subject. Android on
        // this device exposes one AF region, so this is a truthful software
        // visualisation, not per-point physical sensor readout.
        if (showAfPoints && !manualFocus) {
            val isActive = afColor != Color.White
            val frameColor = if (isActive) afColor else Color.White.copy(alpha = 0.40f)
            val fillAlpha = when {
                afColor == LumicamColors.Green -> 0.10f
                afColor == LumicamColors.Yellow -> 0.06f
                afColor == LumicamColors.Red -> 0.06f
                else -> 0f
            }
            val anchorX = left + focusX.coerceIn(0f, 1f) * rw
            val anchorY = top + focusY.coerceIn(0f, 1f) * rh
            val stroke = 1.2.dp.toPx()

            when (afArea) {
                AfArea.WIDE -> {
                    val insetX = rw * 0.09f
                    val insetY = rh * 0.09f
                    drawRoundRect(
                        color = frameColor.copy(alpha = if (isActive) 0.95f else 0.55f),
                        topLeft = Offset(left + insetX, top + insetY),
                        size = androidx.compose.ui.geometry.Size(
                            rw - insetX * 2f,
                            rh - insetY * 2f
                        ),
                        cornerRadius = CornerRadius(10.dp.toPx()),
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                    drawBracketCorners(
                        anchorX, anchorY, 11.dp.toPx(), frameColor, 1.5.dp.toPx()
                    )
                }

                AfArea.ZONE -> {
                    val cols = 3
                    val rows = 3
                    val cell = 22.dp.toPx()
                    val gap = 5.dp.toPx()
                    val totalW = cols * cell + (cols - 1) * gap
                    val totalH = rows * cell + (rows - 1) * gap
                    val originX = (anchorX - totalW / 2f)
                        .coerceIn(left + 4.dp.toPx(), left + rw - totalW - 4.dp.toPx())
                    val originY = (anchorY - totalH / 2f)
                        .coerceIn(top + 4.dp.toPx(), top + rh - totalH - 4.dp.toPx())
                    for (row in 0 until rows) {
                        for (col in 0 until cols) {
                            val x = originX + col * (cell + gap)
                            val y = originY + row * (cell + gap)
                            if (fillAlpha > 0f) {
                                drawRect(
                                    color = frameColor.copy(alpha = fillAlpha),
                                    topLeft = Offset(x, y),
                                    size = androidx.compose.ui.geometry.Size(cell, cell)
                                )
                            }
                            drawRect(
                                color = frameColor,
                                topLeft = Offset(x, y),
                                size = androidx.compose.ui.geometry.Size(cell, cell),
                                style = Stroke(width = stroke)
                            )
                        }
                    }
                }

                AfArea.SPOT -> {
                    val half = 24.dp.toPx()
                    drawBracketCorners(
                        anchorX, anchorY, half, frameColor,
                        (stroke * 1.4f).coerceAtLeast(1.6.dp.toPx())
                    )
                    drawCircle(
                        color = frameColor,
                        radius = 1.6.dp.toPx(),
                        center = Offset(anchorX, anchorY)
                    )
                }

                AfArea.TRACK -> {
                    val cols = 5
                    val rows = 3
                    val cell = 9.dp.toPx()
                    val gap = 5.dp.toPx()
                    val totalW = cols * cell + (cols - 1) * gap
                    val totalH = rows * cell + (rows - 1) * gap
                    // Keep the whole cluster inside the preview frame.
                    val originX = (anchorX - totalW / 2f)
                        .coerceIn(left + 4.dp.toPx(), left + rw - totalW - 4.dp.toPx())
                    val originY = (anchorY - totalH / 2f)
                        .coerceIn(top + 4.dp.toPx(), top + rh - totalH - 4.dp.toPx())

                    for (row in 0 until rows) {
                        for (col in 0 until cols) {
                            val x = originX + col * (cell + gap)
                            val y = originY + row * (cell + gap)
                            if (fillAlpha > 0f) {
                                drawRect(
                                    color = frameColor.copy(alpha = fillAlpha),
                                    topLeft = Offset(x, y),
                                    size = androidx.compose.ui.geometry.Size(cell, cell)
                                )
                            }
                            drawRect(
                                color = frameColor,
                                topLeft = Offset(x, y),
                                size = androidx.compose.ui.geometry.Size(cell, cell),
                                style = Stroke(width = 1.1.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBracketCorners(
    cx: Float,
    cy: Float,
    half: Float,
    color: Color,
    strokeW: Float
) {
    val gap = half * 0.42f
    drawLine(color, Offset(cx - half, cy - half), Offset(cx - half + gap, cy - half), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx - half, cy - half), Offset(cx - half, cy - half + gap), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx + half - gap, cy - half), Offset(cx + half, cy - half), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx + half, cy - half), Offset(cx + half, cy - half + gap), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx - half, cy + half - gap), Offset(cx - half, cy + half), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx - half, cy + half), Offset(cx - half + gap, cy + half), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx + half, cy + half - gap), Offset(cx + half, cy + half), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx + half - gap, cy + half), Offset(cx + half, cy + half), strokeW, StrokeCap.Round)
}

/**
 * Cinema-style focus distance scale: NEAR (left) to FAR/infinity (right).
 * Diopters map linearly; A/B triangles mark focus-pull points and the tall
 * bar is the current focus distance. Tap anywhere to scrub manual focus.
 */
@Composable
fun FocusScaleBar(
    currentDiopters: Float,
    maxDiopters: Float,
    pointA: Float?,
    pointB: Float?,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val max = maxDiopters.coerceAtLeast(0f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .pointerInput(enabled, max) {
                if (!enabled || max <= 0f) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onScrub((1f - fraction) * max)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h * 0.52f
            val edge = 10.dp.toPx()
            fun xFor(d: Float): Float {
                val f = if (max > 0f) 1f - (d.coerceIn(0f, max) / max) else 1f
                return edge + f * (w - edge * 2f)
            }

            drawLine(
                LumicamColors.LineStrong,
                Offset(edge, midY), Offset(w - edge, midY),
                strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round
            )

            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 9.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                color = android.graphics.Color.rgb(176, 176, 184)
            }
            val ticks = listOf(0f, 0.1f, 0.2f, 0.5f, 1f, 2f)
            val tickLabels = mapOf(0f to "∞", 0.5f to "2m", 1f to "1m", 2f to "0.5m")
            ticks.forEach { d ->
                if (max > 0f && d <= max) {
                    val x = xFor(d)
                    drawLine(
                        Color.White.copy(alpha = 0.45f),
                        Offset(x, midY - 4.dp.toPx()), Offset(x, midY + 4.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    tickLabels[d]?.let { label ->
                        val labelX = x.coerceIn(14.dp.toPx(), w - 14.dp.toPx())
                        drawContext.canvas.nativeCanvas.drawText(label, labelX, midY + 17.dp.toPx(), labelPaint)
                    }
                }
            }

            labelPaint.textAlign = android.graphics.Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText("NEAR", edge, midY - 9.dp.toPx(), labelPaint)
            labelPaint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText("FAR", w - edge, midY - 9.dp.toPx(), labelPaint)

            fun marker(diopters: Float?, label: String, color: Color) {
                if (diopters == null || max <= 0f) return
                val x = xFor(diopters)
                val y = h - 4.dp.toPx()
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x - 5.dp.toPx(), y - 8.dp.toPx())
                    lineTo(x + 5.dp.toPx(), y - 8.dp.toPx())
                    lineTo(x, y)
                    close()
                }
                drawPath(path, color)
                val p = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textSize = 9.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    this.color = color.toArgb()
                    isFakeBoldText = true
                }
                val labelX = x.coerceIn(12.dp.toPx(), w - 12.dp.toPx())
                drawContext.canvas.nativeCanvas.drawText(label, labelX, midY - 9.dp.toPx(), p)
            }
            marker(pointA, "A", LumicamColors.Amber)
            marker(pointB, "B", Color.White)

            if (max > 0f) {
                val cx = xFor(currentDiopters)
                drawLine(
                    LumicamColors.Cyan,
                    Offset(cx, midY - 10.dp.toPx()), Offset(cx, midY + 10.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun LevelIndicator(level: Float, modifier: Modifier = Modifier) {
    // level: -1..1 (seconds)
    Box(
        modifier = modifier
            .width(120.dp)
            .height(18.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF0D0D10))
            .border(1.dp, LumicamColors.Line, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            drawLine(
                Color.White.copy(alpha = 0.35f),
                Offset(0f, cy), Offset(w, cy),
                strokeWidth = 1.dp.toPx()
            )
            val clamped = level.coerceIn(-1f, 1f)
            val x = w / 2f + clamped * (w / 2f - 4.dp.toPx())
            val barColor = if (kotlin.math.abs(clamped) < 0.08f) LumicamColors.Green else LumicamColors.Amber
            drawLine(
                barColor,
                Offset(x, 3.dp.toPx()), Offset(x, h - 3.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round
            )
        }
    }
}

/**
 * One cell of the manual control strip: borderless text column (label over
 * value) with an amber underline when selected — camera-like, not a card.
 */
@Composable
fun StripCell(
    label: String,
    value: String,
    selected: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = if (selected) LumicamColors.Amber else LumicamColors.TextDim,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Text(
            text = value,
            color = when {
                !enabled -> LumicamColors.TextDim
                selected -> LumicamColors.Amber
                else -> LumicamColors.Text
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(22.dp)
                .height(2.dp)
                .background(if (selected) LumicamColors.Amber else Color.Transparent)
        )
    }
}

/** Tiny group heading inside the grouped tools popover. */
@Composable
fun ToolGroupLabel(text: String) {
    Text(
        text = text,
        color = LumicamColors.TextDim,
        fontSize = 8.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        fontFamily = FontFamily.Monospace
    )
}

/** Small toggle chip used inside the compact tools popover. */
@Composable
fun ToolToggleChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) LumicamColors.Amber else Color(0xFF1A1A1E))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> LumicamColors.TextDim
                selected -> LumicamColors.AmberOn
                else -> LumicamColors.TextSecondary
            },
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
    }
}

/** Real luminance histogram (32 bins, normalized) from ImageAnalysis. */
@Composable
fun HistogramView(bins: FloatArray, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(132.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF0D0D10).copy(alpha = 0.82f))
            .border(1.dp, LumicamColors.Line, RoundedCornerShape(4.dp))
            .padding(5.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (bins.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val barWidth = w / bins.size
            bins.forEachIndexed { i, v ->
                val barHeight = (v.coerceIn(0f, 1f) * h)
                drawRect(
                    color = Color.White.copy(alpha = 0.75f),
                    topLeft = Offset(i * barWidth + barWidth * 0.15f, h - barHeight),
                    size = androidx.compose.ui.geometry.Size(barWidth * 0.7f, barHeight)
                )
            }
            drawLine(
                LumicamColors.Amber.copy(alpha = 0.6f),
                Offset(0f, h), Offset(w, h),
                strokeWidth = 1.dp.toPx()
            )
        }
    }
}

/**
 * Focus peaking overlay: amber dots where the analysis frame has strong local
 * luminance gradients. Driven by real analysis data; empty scores draw nothing.
 */
@Composable
fun PeakingOverlay(
    scores: FloatArray,
    cols: Int,
    rows: Int,
    previewAspect: Float = 0.75f,
    modifier: Modifier = Modifier
) {
    if (scores.isEmpty() || cols <= 0 || rows <= 0) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val rect = computePreviewRect(size.width, size.height, previewAspect)
        val cellW = rect.width / cols
        val cellH = rect.height / rows
        var max = 0f
        for (s in scores) if (s > max) max = s
        if (max <= 0f) return@Canvas
        val threshold = max * 0.55f
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val score = scores.getOrElse(r * cols + c) { 0f }
                if (score >= threshold) {
                    val alpha = (0.35f + 0.65f * (score / max)).coerceIn(0f, 1f)
                    drawCircle(
                        color = LumicamColors.Amber.copy(alpha = alpha),
                        radius = (cellW.coerceAtMost(cellH) * 0.22f).coerceAtLeast(1.5.dp.toPx()),
                        center = Offset(rect.left + (c + 0.5f) * cellW, rect.top + (r + 0.5f) * cellH)
                    )
                }
            }
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return if (unit == 0) "$bytes B" else "%.1f %s".format(value, units[unit])
}

fun formatRemainingStorage(bytes: Long, bitrateBps: Int): String {
    if (bytes <= 0 || bitrateBps <= 0) return "—"
    val seconds = bytes * 8 / bitrateBps
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return if (hours > 0) "~${hours}h ${minutes}m left" else "~${minutes}m left"
}
