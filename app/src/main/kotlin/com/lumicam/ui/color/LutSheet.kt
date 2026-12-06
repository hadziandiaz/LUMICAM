package com.lumicam.ui.color

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.processing.color.LutEntry
import com.lumicam.ui.components.TechLabel
import com.lumicam.ui.components.ToggleRow
import com.lumicam.ui.components.ValueSlider
import com.lumicam.ui.components.formatBytes
import com.lumicam.ui.theme.LumicamColors

/**
 * Shared camera LUT selector used by PHOTO and VIDEO screens.
 * Preview bitmap comes from live analysis frames graded with the real LUT.
 */
@Composable
fun LutSheetContent(
    entries: List<LutEntry>,
    favorites: Set<String>,
    activeName: String?,
    intensity: Float,
    enabled: Boolean,
    previewBitmap: Bitmap?,
    note: String,
    onToggleEnabled: (Boolean) -> Unit,
    onSelect: (LutEntry) -> Unit,
    onSelectApple: () -> Unit,
    onIntensity: (Float) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onImport: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (enabled) {
            val bmp = previewBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "LUT preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black)
                        .border(1.dp, LumicamColors.Line, RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0D0D10))
                        .border(1.dp, LumicamColors.Line, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "LUT preview frame starting…",
                        color = LumicamColors.TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        ToggleRow(
            label = "APPLY LUT",
            description = note,
            checked = enabled,
            onCheckedChange = onToggleEnabled
        )

        if (enabled) {
            ValueSlider(
                label = "LUT INTENSITY",
                valueText = "${(intensity * 100).toInt()}%",
                value = intensity,
                valueRange = 0f..1f,
                onValueChange = onIntensity
            )
        }

        TechLabel("LIBRARY", modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))

        LutRow(
            name = "Apple Log 2 Restore",
            subtitle = "Built-in",
            selected = activeName == "Apple Log 2 Restore",
            onClick = onSelectApple
        )

        if (entries.isEmpty()) {
            Text(
                text = "No imported .cube LUTs yet.",
                color = LumicamColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        } else {
            entries.forEach { entry ->
                val fav = favorites.contains(entry.name)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (activeName == entry.name && enabled) Color(0xFF2A2000)
                            else Color(0xFF121215)
                        )
                        .border(
                            1.dp,
                            if (activeName == entry.name && enabled) LumicamColors.Amber else LumicamColors.Line,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onSelect(entry) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (fav) "★" else "☆",
                        color = if (fav) LumicamColors.Amber else LumicamColors.TextDim,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .clickable { onToggleFavorite(entry.name) }
                            .padding(end = 10.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.name, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text(formatBytes(entry.sizeBytes), color = LumicamColors.TextDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (activeName == entry.name && enabled) {
                        TechLabel("ACTIVE", color = LumicamColors.Amber)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(LumicamColors.Amber)
                .clickable { onImport() }
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Text(
                "IMPORT .CUBE",
                color = LumicamColors.AmberOn,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun LutRow(
    name: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0xFF2A2000) else Color(0xFF121215))
            .border(1.dp, if (selected) LumicamColors.Amber else LumicamColors.Line, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text(subtitle, color = LumicamColors.TextDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        if (selected) {
            TechLabel("ACTIVE", color = LumicamColors.Amber)
        }
    }
}
