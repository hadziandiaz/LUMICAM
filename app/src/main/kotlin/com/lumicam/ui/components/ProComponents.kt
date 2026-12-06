package com.lumicam.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
@Composable
fun AfOverlay(
    focusX: Float,
    focusY: Float,
    afColor: Color,
    showGrid: Boolean,
    showGuides: Boolean,
    showAfPoints: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val faint = Color.White.copy(alpha = 0.22f)
        val guideColor = Color.White.copy(alpha = 0.35f)

        if (showGuides) {
            // 90% and 80% frame guides
            listOf(0.90f, 0.80f).forEach { fraction ->
                val marginX = w * (1f - fraction) / 2f
                val marginY = h * (1f - fraction) / 2f
                drawRect(
                    color = guideColor,
                    topLeft = Offset(marginX, marginY),
                    size = androidx.compose.ui.geometry.Size(w - marginX * 2f, h - marginY * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        if (showGrid) {
            for (i in 1..2) {
                val x = w * i / 3f
                val y = h * i / 3f
                drawLine(faint, Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
                drawLine(faint, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            // center cross
            drawLine(
                guideColor,
                Offset(w / 2f - 14.dp.toPx(), h / 2f),
                Offset(w / 2f + 14.dp.toPx(), h / 2f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                guideColor,
                Offset(w / 2f, h / 2f - 14.dp.toPx()),
                Offset(w / 2f, h / 2f + 14.dp.toPx()),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (!showAfPoints) return@Canvas

        val cols = 5
        val rows = 4
        val bracket = 9.dp.toPx()
        val activeBracket = 16.dp.toPx()
        val activeCol = (focusX.coerceIn(0f, 1f) * (cols - 1)).toInt()
        val activeRow = (focusY.coerceIn(0f, 1f) * (rows - 1)).toInt()

        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val cx = w * (col + 0.5f) / cols
                val cy = h * (row + 0.5f) / rows
                val isActive = col == activeCol && row == activeRow
                val color = if (isActive) afColor else Color.White.copy(alpha = 0.45f)
                val half = if (isActive) activeBracket / 2f else bracket / 2f
                val stroke = if (isActive) 2.dp.toPx() else 1.dp.toPx()
                val gap = half * 0.45f
                // four corners
                drawLine(color, Offset(cx - half, cy - half), Offset(cx - gap, cy - half), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx - half, cy - half), Offset(cx - half, cy - gap), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx + gap, cy - half), Offset(cx + half, cy - half), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx + half, cy - half), Offset(cx + half, cy - gap), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx - half, cy + half), Offset(cx - gap, cy + half), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx - half, cy + half), Offset(cx - half, cy + gap), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx + gap, cy + half), Offset(cx + half, cy + half), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx + half, cy + half), Offset(cx + half, cy + gap), stroke, StrokeCap.Round)
            }
        }

        // Active focus point marker (exact tap position)
        val fx = focusX.coerceIn(0f, 1f) * w
        val fy = focusY.coerceIn(0f, 1f) * h
        val r = 13.dp.toPx()
        drawCircle(color = afColor, radius = r, center = Offset(fx, fy), style = Stroke(width = 1.6.dp.toPx()))
        drawCircle(color = afColor, radius = 2.2.dp.toPx(), center = Offset(fx, fy))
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
