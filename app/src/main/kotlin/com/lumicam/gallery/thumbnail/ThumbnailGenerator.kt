package com.lumicam.gallery.thumbnail

import android.content.ContentResolver
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.request.ImageRequest
import com.lumicam.gallery.data.MediaItem
import com.lumicam.gallery.data.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ThumbnailGenerator(
    private val contentResolver: ContentResolver,
    private val imageLoader: ImageLoader,
    private val context: android.content.Context
) {

    /**
     * Generate or retrieve thumbnail for media item
     */
    suspend fun getThumbnail(item: MediaItem, size: Int = 256): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                when (item.type) {
                    MediaType.PHOTO -> getPhotoThumbnail(item, size)
                    MediaType.VIDEO -> getVideoThumbnail(item, size)
                    else -> null
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

    private suspend fun getPhotoThumbnail(item: MediaItem, size: Int): Bitmap? {
        return try {
            // Try to get system thumbnail first
            val bitmap = MediaStore.Images.Thumbnails.getThumbnail(
                contentResolver,
                item.id,
                MediaStore.Images.Thumbnails.MINI_KIND,
                null
            )

            if (bitmap != null) {
                scaleBitmap(bitmap, size)
            } else {
                // Fallback: load full image and scale down
                loadAndScaleBitmap(item.uri, size)
            }
        } catch (e: Exception) {
            loadAndScaleBitmap(item.uri, size)
        }
    }

    private suspend fun getVideoThumbnail(item: MediaItem, size: Int): Bitmap? {
        return try {
            // Try system video thumbnail
            val bitmap = MediaStore.Video.Thumbnails.getThumbnail(
                contentResolver,
                item.id,
                MediaStore.Video.Thumbnails.MINI_KIND,
                null
            )

            if (bitmap != null) {
                scaleBitmap(bitmap, size)
            } else {
                // Fallback: extract frame from video
                extractVideoFrame(item.uri, size)
            }
        } catch (e: Exception) {
            extractVideoFrame(item.uri, size)
        }
    }

    private suspend fun loadAndScaleBitmap(uri: Uri, size: Int): Bitmap? {
        return withContext(Dispatchers.IO) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(uri)
                    .size(size)
                    .build()

                val drawable = imageLoader.execute(request).drawable
                drawable?.toBitmap(size, size)
            } catch (e: Exception) {
                null
            }
        }
    }

    private fun extractVideoFrame(uri: Uri, size: Int): Bitmap? {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)

            val bitmap = retriever.getFrameAtTime(
                1000000,  // 1 second
                MediaMetadataRetriever.OPTION_CLOSEST
            )

            retriever.release()

            if (bitmap != null) {
                scaleBitmap(bitmap, size)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, size: Int): Bitmap {
        return if (bitmap.width == size && bitmap.height == size) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, size, size, true)
        }
    }

    /**
     * Generate batch thumbnails for multiple items
     */
    suspend fun generateBatchThumbnails(
        items: List<MediaItem>,
        size: Int = 256,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Map<Long, Bitmap> = withContext(Dispatchers.IO) {
        val thumbnails = mutableMapOf<Long, Bitmap>()

        items.forEachIndexed { index, item ->
            val thumbnail = getThumbnail(item, size)
            if (thumbnail != null) {
                thumbnails[item.id] = thumbnail
            }
            onProgress(index + 1, items.size)
        }

        thumbnails
    }

    /**
     * Clear cached thumbnails
     */
    suspend fun clearThumbnailCache() = withContext(Dispatchers.IO) {
        try {
            // Clear system thumbnail cache
            contentResolver.delete(
                MediaStore.Images.Thumbnails.EXTERNAL_CONTENT_URI,
                null,
                null
            )
            contentResolver.delete(
                MediaStore.Video.Thumbnails.EXTERNAL_CONTENT_URI,
                null,
                null
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

class AspectRatioCalculator {

    /**
     * Calculate aspect ratio from dimensions
     */
    fun calculateAspectRatio(width: Int, height: Int): Float {
        return if (height > 0) width.toFloat() / height else 1f
    }

    /**
     * Get aspect ratio category
     */
    fun getAspectRatioCategory(width: Int, height: Int): AspectRatioCategory {
        val ratio = calculateAspectRatio(width, height)
        return when {
            ratio > 1.5f -> AspectRatioCategory.ULTRA_WIDE  // > 3:2
            ratio > 1.3f -> AspectRatioCategory.WIDE        // > 4:3
            ratio > 0.9f && ratio < 1.1f -> AspectRatioCategory.SQUARE  // ~1:1
            ratio < 0.75f -> AspectRatioCategory.ULTRA_TALL // < 3:4
            ratio < 0.9f -> AspectRatioCategory.TALL        // < 10:9
            else -> AspectRatioCategory.STANDARD            // 16:9 or close
        }
    }

    /**
     * Calculate scaled dimensions maintaining aspect ratio
     */
    fun calculateScaledDimensions(
        originalWidth: Int,
        originalHeight: Int,
        targetSize: Int
    ): Pair<Int, Int> {
        val ratio = calculateAspectRatio(originalWidth, originalHeight)

        return if (originalWidth > originalHeight) {
            Pair(targetSize, (targetSize / ratio).toInt())
        } else {
            Pair((targetSize * ratio).toInt(), targetSize)
        }
    }
}

enum class AspectRatioCategory {
    ULTRA_WIDE,    // > 3:2
    WIDE,          // 4:3
    STANDARD,      // 16:9
    SQUARE,        // 1:1
    TALL,          // 10:9
    ULTRA_TALL     // < 3:4
}

class ThumbnailCache(private val maxSize: Int = 100) {
    private val cache = object : LinkedHashMap<Long, Bitmap>(
        maxSize,
        0.75f,
        true  // Access-order
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Bitmap>?): Boolean {
            return size > maxSize
        }
    }

    fun put(id: Long, bitmap: Bitmap) {
        cache[id] = bitmap
    }

    fun get(id: Long): Bitmap? = cache[id]

    fun contains(id: Long): Boolean = id in cache

    fun clear() {
        cache.forEach { (_, bitmap) -> bitmap.recycle() }
        cache.clear()
    }

    fun size(): Int = cache.size
}

class ProgressiveThumbnailLoader(
    private val generator: ThumbnailGenerator,
    private val cache: ThumbnailCache
) {

    /**
     * Load thumbnails progressively (low quality first, then high quality)
     */
    suspend fun loadProgressively(
        items: List<MediaItem>,
        lowQualitySize: Int = 128,
        highQualitySize: Int = 256,
        onLowQualityLoaded: (Map<Long, Bitmap>) -> Unit = {},
        onHighQualityLoaded: (Map<Long, Bitmap>) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        // Load low quality first
        val lowQualityThumbnails = mutableMapOf<Long, Bitmap>()
        items.forEach { item ->
            val thumbnail = generator.getThumbnail(item, lowQualitySize)
            if (thumbnail != null) {
                lowQualityThumbnails[item.id] = thumbnail
                cache.put(item.id, thumbnail)
            }
        }
        onLowQualityLoaded(lowQualityThumbnails)

        // Load high quality
        val highQualityThumbnails = mutableMapOf<Long, Bitmap>()
        items.forEach { item ->
            val thumbnail = generator.getThumbnail(item, highQualitySize)
            if (thumbnail != null) {
                highQualityThumbnails[item.id] = thumbnail
                cache.put(item.id, thumbnail)
            }
        }
        onHighQualityLoaded(highQualityThumbnails)
    }
}
