package com.lumicam.ui.gallery

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.lumicam.gallery.core.MediaScanner
import com.lumicam.gallery.data.MediaItem
import com.lumicam.gallery.data.MediaType
import com.lumicam.gallery.data.SortOrder
import com.lumicam.processing.color.ColorGradeSettings
import com.lumicam.ui.color.ColorScreen
import com.lumicam.ui.components.SegmentedControl
import com.lumicam.ui.components.TechLabel
import com.lumicam.ui.components.TechValue
import com.lumicam.ui.theme.LumicamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GalleryScreen(
    onApplyGrade: (ColorGradeSettings) -> Unit = {},
    onOpenCamera: () -> Unit = {},
    onClose: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scanner = remember { MediaScanner(context.contentResolver) }

    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var filterIndex by remember { mutableStateOf(0) } // 0 all, 1 photos, 2 videos
    var selected by remember { mutableStateOf<MediaItem?>(null) }
    var confirmDelete by remember { mutableStateOf<MediaItem?>(null) }
    var editingUri by remember { mutableStateOf<Uri?>(null) }
    var editingName by remember { mutableStateOf<String?>(null) }

    val editing = editingUri
    if (editing != null) {
        BackHandler {
            editingUri = null
            editingName = null
        }
        ColorScreen(
            onApplyToCamera = onApplyGrade,
            onOpenCamera = {
                editingUri = null
                editingName = null
                onOpenCamera()
            },
            initialUri = editing,
            initialName = editingName,
            onBack = {
                editingUri = null
                editingName = null
            }
        )
        return
    }

    suspend fun refresh() {
        loading = true
        items = withContext(Dispatchers.IO) {
            scanner.scanMedia(MediaType.ALL, SortOrder.DATE_DESCENDING)
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    onClose?.let { close ->
        BackHandler(enabled = selected == null) { close() }
    }

    val filtered = when (filterIndex) {
        1 -> items.filter { it.type == MediaType.PHOTO }
        2 -> items.filter { it.type == MediaType.VIDEO }
        else -> items
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumicamColors.Background)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "GALLERY",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    letterSpacing = 2.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f)
                )
                TechValue(if (loading) "LOADING…" else "${items.size} ITEMS", color = LumicamColors.TextSecondary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            SegmentedControl(
                options = listOf("ALL", "PHOTOS", "VIDEOS"),
                selectedIndex = filterIndex,
                onSelect = { filterIndex = it }
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (!loading && filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No media", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Capture a photo or record a video first.",
                            color = LumicamColors.TextDim,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF121215))
                                .border(1.dp, LumicamColors.Line, RoundedCornerShape(4.dp))
                                .clickable { selected = item }
                        ) {
                            AsyncImage(
                                model = item.uri,
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.type == MediaType.VIDEO) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color.Black.copy(alpha = 0.75f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(item.displayDuration, color = Color.White, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                            if (item.name.endsWith(".dng", ignoreCase = true)) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(LumicamColors.Amber)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text("DNG", color = LumicamColors.AmberOn, fontSize = 9.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }

        selected?.let { item ->
            BackHandler { selected = null }
            MediaDetail(
                item = item,
                onBack = { selected = null },
                onShare = { shareItem(context, item) },
                onDelete = { confirmDelete = item },
                onEdit = if (item.type == MediaType.PHOTO) {
                    {
                        editingUri = item.uri
                        editingName = item.name
                    }
                } else {
                    null
                }
            )
        }

        confirmDelete?.let { target ->
            AlertDialog(
                onDismissRequest = { confirmDelete = null },
                containerColor = LumicamColors.Surface,
                title = { Text("Delete item?", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 14.sp) },
                text = { Text(target.name, color = LumicamColors.TextSecondary, fontSize = 12.sp) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDelete = null
                        scope.launch {
                            val deleted = deleteItem(context, target)
                            if (deleted) {
                                selected = null
                                refresh()
                            } else {
                                Toast.makeText(context, "Delete failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Text("DELETE", color = LumicamColors.Red, fontFamily = FontFamily.Monospace)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = null }) {
                        Text("CANCEL", color = Color.White, fontFamily = FontFamily.Monospace)
                    }
                }
            )
        }
    }
}

@Composable
private fun MediaDetail(
    item: MediaItem,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onEdit: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(12.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "‹ BACK",
                color = LumicamColors.Amber,
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (item.type == MediaType.VIDEO) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(item.uri)
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setOnPreparedListener { it.isLooping = false }
                        requestFocus()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF121215))
            )
        } else {
            AsyncImage(
                model = item.uri,
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF121215))
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onEdit != null) {
                ActionBox("EDIT", LumicamColors.Amber, LumicamColors.AmberOn, Modifier.weight(1f), onEdit)
            }
            ActionBox("SHARE", LumicamColors.Amber, LumicamColors.AmberOn, Modifier.weight(1f), onShare)
            ActionBox("DELETE", Color(0xFF2A0D0D), LumicamColors.Red, Modifier.weight(1f), onDelete)
        }

        Spacer(modifier = Modifier.height(14.dp))
        DetailRow("TYPE", if (item.type == MediaType.PHOTO) "Photo" else "Video")
        DetailRow("DATE", item.displayDate)
        DetailRow("SIZE", item.displaySize)
        DetailRow("RESOLUTION", "${item.width} × ${item.height}")
        if (item.type == MediaType.VIDEO) {
            DetailRow("DURATION", item.displayDuration)
        }
        DetailRow("PATH", item.path)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        TechLabel(label, modifier = Modifier.width(110.dp))
        TechValue(value)
    }
}

@Composable
private fun ActionBox(text: String, background: Color, foreground: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = foreground, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

private fun shareItem(context: android.content.Context, item: MediaItem) {
    val mime = if (item.type == MediaType.VIDEO) "video/*" else "image/*"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, item.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Share"))
    } catch (_: Exception) {
        Toast.makeText(context, "No app can share this file", Toast.LENGTH_SHORT).show()
    }
}

private fun deleteItem(context: android.content.Context, item: MediaItem): Boolean {
    val resolver = context.contentResolver
    return try {
        val deleted = resolver.delete(item.uri, null, null)
        deleted > 0
    } catch (exc: SecurityException) {
        // Android 11+ delegated delete request (Recycle Bin / user consent).
        try {
            val intentSender: android.content.IntentSender? =
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    MediaStore.createDeleteRequest(resolver, listOf(item.uri)).intentSender
                } else {
                    null
                }
            if (intentSender != null) {
                val activity = context as? Activity
                if (activity != null) {
                    activity.startIntentSenderForResult(intentSender, 0, null, 0, 0, 0, null)
                    true
                } else {
                    false
                }
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    } catch (_: Exception) {
        false
    }
}
