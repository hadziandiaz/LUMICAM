package com.lumicam.ui.color

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.processing.color.LutEntry
import com.lumicam.processing.filters.BuiltInLuts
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

const val APPLE_LOG_NAME = "Apple Log 2 Restore"

/**
 * Compact bottom LUT tray for the camera screens.
 *
 * Selecting a card immediately updates the live preview LUT; APPLY commits it
 * (photo capture / video preview), CANCEL restores the committed LUT.
 * Selection is encoded as: null = OFF, [APPLE_LOG_NAME] = built-in, else entry name.
 */
@Composable
fun LutTray(
    entries: List<LutEntry>,
    favorites: Set<String>,
    committedName: String?,
    committedIntensity: Float,
    previewBitmap: Bitmap?,
    note: String,
    onPreviewSelect: (String?) -> Unit,
    onPreviewIntensity: (Float) -> Unit,
    onApply: (String?, Float) -> Unit,
    onCancel: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingName by remember(committedName) { mutableStateOf(committedName) }
    var pendingIntensity by remember(committedIntensity) { mutableStateOf(committedIntensity) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF121215).copy(alpha = 0.97f))
            .border(width = 2.dp, color = Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(LumicamColors.Amber)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val bmp = previewBitmap
            if (bmp != null && pendingName != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "LUT preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(104.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                TechLabel("LOOK", color = LumicamColors.Amber)
                Text(
                    text = pendingName ?: "OFF",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = note,
                    color = LumicamColors.TextDim,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            TrayButton("CANCEL", dark = true) { onCancel() }
            Spacer(modifier = Modifier.width(6.dp))
            TrayButton("APPLY", dark = false) { onApply(pendingName, pendingIntensity) }
        }

        Spacer(modifier = Modifier.height(4.dp))
        ValueSlider(
            label = "INTENSITY",
            valueText = "${(pendingIntensity * 100).toInt()}%",
            value = pendingIntensity,
            valueRange = 0f..1f,
            enabled = pendingName != null,
            onValueChange = { value ->
                pendingIntensity = value
                onPreviewIntensity(value)
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LutCard(
                name = "OFF",
                selected = pendingName == null,
                favorite = false,
                onClick = {
                    pendingName = null
                    onPreviewSelect(null)
                },
                onToggleFavorite = null
            )
            LutCard(
                name = "Apple Log 2",
                selected = pendingName == APPLE_LOG_NAME,
                favorite = false,
                onClick = {
                    pendingName = APPLE_LOG_NAME
                    onPreviewSelect(APPLE_LOG_NAME)
                },
                onToggleFavorite = null
            )
            BuiltInLuts.all.forEach { lut ->
                LutCard(
                    name = lut.name,
                    selected = pendingName == lut.name,
                    favorite = false,
                    onClick = {
                        pendingName = lut.name
                        onPreviewSelect(lut.name)
                    },
                    onToggleFavorite = null
                )
            }
            entries.forEach { entry ->
                LutCard(
                    name = entry.name,
                    selected = pendingName == entry.name,
                    favorite = favorites.contains(entry.name),
                    onClick = {
                        pendingName = entry.name
                        onPreviewSelect(entry.name)
                    },
                    onToggleFavorite = { onToggleFavorite(entry.name) }
                )
            }
            LutCard(
                name = "+ Import",
                selected = false,
                favorite = false,
                onClick = onImport,
                onToggleFavorite = null
            )
        }
    }
}

@Composable
private fun TrayButton(text: String, dark: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (dark) Color(0xFF1A1A1E) else LumicamColors.Amber)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (dark) Color.White else LumicamColors.AmberOn,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun LutCard(
    name: String,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) Color(0xFF2A2000) else Color(0xFF1A1A1E))
            .border(1.dp, if (selected) LumicamColors.Amber else LumicamColors.Line, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp),
            contentAlignment = Alignment.Center
        ) {
            if (onToggleFavorite != null) {
                Text(
                    text = if (favorite) "★" else "☆",
                    color = if (favorite) LumicamColors.Amber else LumicamColors.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clickable { onToggleFavorite() }
                )
            }
        }
        Text(
            text = name,
            color = if (selected) LumicamColors.Amber else Color.White,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
