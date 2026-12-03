package com.lumicam.gallery.data

import android.net.Uri
import java.io.File

enum class MediaType {
    PHOTO,
    VIDEO,
    ALL
}

enum class SortOrder {
    DATE_DESCENDING,
    DATE_ASCENDING,
    NAME_ASCENDING,
    NAME_DESCENDING,
    SIZE_DESCENDING,
    SIZE_ASCENDING
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val type: MediaType,
    val dateModified: Long,      // milliseconds
    val size: Long,              // bytes
    val path: String,
    val width: Int,
    val height: Int,
    val duration: Long = 0,      // milliseconds (for videos)
    val isFavorite: Boolean = false,
    val tags: List<String> = emptyList(),
    val rating: Int = 0           // 0-5 stars
) {
    val displaySize: String
        get() = formatBytes(size)

    val displayDate: String
        get() = java.text.SimpleDateFormat(
            "MMM dd, yyyy",
            java.util.Locale.getDefault()
        ).format(java.util.Date(dateModified))

    val displayDuration: String
        get() = if (duration > 0) {
            val seconds = (duration / 1000) % 60
            val minutes = (duration / 60000) % 60
            val hours = duration / 3600000
            when {
                hours > 0 -> String.format("%d:%02d:%02d", hours, minutes, seconds)
                minutes > 0 -> String.format("%d:%02d", minutes, seconds)
                else -> String.format("0:%02d", seconds)
            }
        } else {
            ""
        }

    val aspectRatio: Float
        get() = if (height > 0) width.toFloat() / height else 1f

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1073741824 -> String.format("%.2f GB", bytes / 1073741824.0)
            bytes >= 1048576 -> String.format("%.2f MB", bytes / 1048576.0)
            bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}

data class GalleryFolder(
    val name: String,
    val path: String,
    val itemCount: Int,
    val lastModified: Long,
    val coverUri: Uri? = null,
    val type: FolderType = FolderType.CUSTOM
)

enum class FolderType {
    CAMERA,
    SCREENSHOT,
    DOWNLOAD,
    CUSTOM
}

data class GalleryAlbum(
    val id: String,
    val name: String,
    val description: String = "",
    val items: List<MediaItem> = emptyList(),
    val createdDate: Long = System.currentTimeMillis(),
    val modifiedDate: Long = System.currentTimeMillis(),
    val coverUri: Uri? = null,
    val isPrivate: Boolean = false
)

data class GalleryMetadata(
    val mediaId: Long,
    val scene: String = "",                    // Portrait, Landscape, etc.
    val camera: String = "",                   // Camera model
    val lens: String = "",                     // Lens info
    val focalLength: Float = 0f,               // mm
    val fNumber: Float = 0f,                   // f/stop
    val iso: Int = 0,                          // ISO value
    val exposureTime: String = "",             // shutter speed
    val whiteBalance: String = "",             // white balance mode
    val colorTemperature: Int = 0,             // Kelvin
    val latitude: Double = 0.0,                // GPS location
    val longitude: Double = 0.0,
    val altitude: Double = 0.0,
    val deviceMake: String = "",               // e.g., "Xiaomi"
    val deviceModel: String = "",              // e.g., "POCO M3 Pro 5G"
    val software: String = ""                  // Android version
)

data class GalleryStatistics(
    val totalPhotos: Int = 0,
    val totalVideos: Int = 0,
    val totalSize: Long = 0,
    val totalDuration: Long = 0,              // milliseconds
    val averagePhotoSize: Long = 0,
    val averageVideoSize: Long = 0,
    val oldestDate: Long = 0,
    val newestDate: Long = 0,
    val favoriteCount: Int = 0,
    val taggedCount: Int = 0
) {
    val displayTotalSize: String
        get() = formatBytes(totalSize)

    val displayTotalDuration: String
        get() {
            val seconds = (totalDuration / 1000) % 60
            val minutes = (totalDuration / 60000) % 60
            val hours = totalDuration / 3600000
            return when {
                hours > 0 -> String.format("%dh %dm", hours, minutes)
                minutes > 0 -> String.format("%dm %ds", minutes, seconds)
                else -> String.format("%ds", seconds)
            }
        }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1073741824 -> String.format("%.2f GB", bytes / 1073741824.0)
            bytes >= 1048576 -> String.format("%.2f MB", bytes / 1048576.0)
            bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}

data class SelectionState(
    val selectedItems: Set<Long> = emptySet(),
    val isSelectionMode: Boolean = false
) {
    fun toggle(itemId: Long): SelectionState {
        val newSelected = selectedItems.toMutableSet()
        if (newSelected.contains(itemId)) {
            newSelected.remove(itemId)
        } else {
            newSelected.add(itemId)
        }
        return copy(
            selectedItems = newSelected,
            isSelectionMode = newSelected.isNotEmpty()
        )
    }

    fun selectAll(items: List<MediaItem>): SelectionState {
        return copy(
            selectedItems = items.map { it.id }.toSet(),
            isSelectionMode = items.isNotEmpty()
        )
    }

    fun clearSelection(): SelectionState {
        return copy(
            selectedItems = emptySet(),
            isSelectionMode = false
        )
    }

    fun isSelected(itemId: Long): Boolean = itemId in selectedItems
}

sealed class GalleryAction {
    data class SelectItem(val itemId: Long) : GalleryAction()
    data class DeselectItem(val itemId: Long) : GalleryAction()
    data class SelectAll(val items: List<MediaItem>) : GalleryAction()
    object ClearSelection : GalleryAction()
    data class SetSortOrder(val order: SortOrder) : GalleryAction()
    data class SetMediaType(val type: MediaType) : GalleryAction()
    data class ToggleFavorite(val itemId: Long) : GalleryAction()
    data class AddTag(val itemId: Long, val tag: String) : GalleryAction()
    data class RemoveTag(val itemId: Long, val tag: String) : GalleryAction()
    data class SetRating(val itemId: Long, val rating: Int) : GalleryAction()
    data class DeleteItems(val itemIds: List<Long>) : GalleryAction()
    object RefreshGallery : GalleryAction()
}
