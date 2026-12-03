package com.lumicam.gallery.core

import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.mutableStateOf
import com.lumicam.gallery.data.MediaItem
import com.lumicam.gallery.data.MediaType
import com.lumicam.gallery.data.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaScanner(private val contentResolver: ContentResolver) {

    private val _mediaItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val mediaItems: StateFlow<List<MediaItem>> = _mediaItems

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    suspend fun scanMedia(
        mediaType: MediaType = MediaType.ALL,
        sortOrder: SortOrder = SortOrder.DATE_DESCENDING
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val items = mutableListOf<MediaItem>()

            when (mediaType) {
                MediaType.ALL -> {
                    items.addAll(scanPhotos())
                    items.addAll(scanVideos())
                }
                MediaType.PHOTO -> items.addAll(scanPhotos())
                MediaType.VIDEO -> items.addAll(scanVideos())
            }

            // Sort items
            val sorted = when (sortOrder) {
                SortOrder.DATE_DESCENDING -> items.sortedByDescending { it.dateModified }
                SortOrder.DATE_ASCENDING -> items.sortedBy { it.dateModified }
                SortOrder.NAME_ASCENDING -> items.sortedBy { it.name }
                SortOrder.NAME_DESCENDING -> items.sortedByDescending { it.name }
                SortOrder.SIZE_DESCENDING -> items.sortedByDescending { it.size }
                SortOrder.SIZE_ASCENDING -> items.sortedBy { it.size }
            }

            _mediaItems.value = sorted
            sorted
        } finally {
            _isScanning.value = false
        }
    }

    private fun scanPhotos(): List<MediaItem> {
        val photos = mutableListOf<MediaItem>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.MIME_TYPE
        )

        val selection = "${MediaStore.Images.Media.DATA} LIKE ?"
        val selectionArgs = arrayOf("%LUMICAM%")

        try {
            val cursor: Cursor? = contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
            )

            cursor?.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dataColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                val widthColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val heightColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)

                while (it.moveToNext()) {
                    val id = it.getLong(idColumn)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    photos.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            name = it.getString(nameColumn),
                            type = MediaType.PHOTO,
                            dateModified = it.getLong(dateColumn) * 1000,
                            size = it.getLong(sizeColumn),
                            path = it.getString(dataColumn),
                            width = it.getInt(widthColumn),
                            height = it.getInt(heightColumn),
                            duration = 0
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return photos
    }

    private fun scanVideos(): List<MediaItem> {
        val videos = mutableListOf<MediaItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.MIME_TYPE
        )

        val selection = "${MediaStore.Video.Media.DATA} LIKE ?"
        val selectionArgs = arrayOf("%LUMICAM%")

        try {
            val cursor: Cursor? = contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )

            cursor?.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dateColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dataColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val widthColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val durationColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)

                while (it.moveToNext()) {
                    val id = it.getLong(idColumn)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    videos.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            name = it.getString(nameColumn),
                            type = MediaType.VIDEO,
                            dateModified = it.getLong(dateColumn) * 1000,
                            size = it.getLong(sizeColumn),
                            path = it.getString(dataColumn),
                            width = it.getInt(widthColumn),
                            height = it.getInt(heightColumn),
                            duration = it.getLong(durationColumn)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return videos
    }

    /**
     * Get media count statistics
     */
    fun getMediaStats(items: List<MediaItem>): MediaStats {
        val photos = items.filter { it.type == MediaType.PHOTO }
        val videos = items.filter { it.type == MediaType.VIDEO }

        val totalSize = items.sumOf { it.size }
        val totalDuration = videos.sumOf { it.duration }

        return MediaStats(
            photoCount = photos.size,
            videoCount = videos.size,
            totalItems = items.size,
            totalSize = totalSize,
            totalDuration = totalDuration
        )
    }
}

data class MediaStats(
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val totalItems: Int = 0,
    val totalSize: Long = 0,
    val totalDuration: Long = 0
)

class MediaOrganizer {

    /**
     * Group media by date
     */
    fun groupByDate(items: List<MediaItem>): Map<String, List<MediaItem>> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return items.groupBy { item ->
            dateFormat.format(Date(item.dateModified))
        }
    }

    /**
     * Group media by scene (if available)
     */
    fun groupByScene(items: List<MediaItem>): Map<String, List<MediaItem>> {
        // Parse scene from filename or metadata
        return items.groupBy { item ->
            val scene = extractScene(item.name)
            scene.ifEmpty { "Other" }
        }
    }

    /**
     * Group media by type
     */
    fun groupByType(items: List<MediaItem>): Map<MediaType, List<MediaItem>> {
        return items.groupBy { it.type }
    }

    private fun extractScene(filename: String): String {
        // Extract scene type from filename
        // e.g., "IMG_20231201_123456_PORTRAIT.jpg" -> "PORTRAIT"
        val parts = filename.uppercase().split("_")
        return parts.lastOrNull()?.substringBefore(".") ?: ""
    }

    /**
     * Get folder structure
     */
    fun getFolderStructure(items: List<MediaItem>): Map<String, List<MediaItem>> {
        return items.groupBy { item ->
            val file = File(item.path)
            file.parentFile?.name ?: "LUMICAM"
        }
    }
}

class MediaFilter {

    /**
     * Filter by date range
     */
    fun filterByDateRange(
        items: List<MediaItem>,
        startDate: Long,
        endDate: Long
    ): List<MediaItem> {
        return items.filter { it.dateModified in startDate..endDate }
    }

    /**
     * Filter by size range
     */
    fun filterBySize(
        items: List<MediaItem>,
        minSize: Long,
        maxSize: Long
    ): List<MediaItem> {
        return items.filter { it.size in minSize..maxSize }
    }

    /**
     * Filter by resolution
     */
    fun filterByResolution(
        items: List<MediaItem>,
        minWidth: Int,
        minHeight: Int
    ): List<MediaItem> {
        return items.filter { it.width >= minWidth && it.height >= minHeight }
    }

    /**
     * Filter by filename pattern
     */
    fun filterByName(items: List<MediaItem>, pattern: String): List<MediaItem> {
        val regex = Regex(pattern, RegexOption.IGNORE_CASE)
        return items.filter { regex.containsMatchIn(it.name) }
    }

    /**
     * Filter duplicates by size and date
     */
    fun removeDuplicates(items: List<MediaItem>): List<MediaItem> {
        val seen = mutableSetOf<Pair<Long, Long>>()
        return items.filter { item ->
            val key = Pair(item.size, item.dateModified)
            if (key in seen) false else {
                seen.add(key)
                true
            }
        }
    }
}
