package com.lumicam.processing.color

import android.content.Context
import android.net.Uri
import com.lumicam.processing.filters.CubeLut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LutEntry(
    val name: String,
    val file: File,
    val sizeBytes: Long
)

/**
 * Stores imported .cube LUTs in app-private storage so they survive without
 * broad storage permissions. Parsing is validated on import.
 */
class LutRepository(private val context: Context) {

    private val prefs: android.content.SharedPreferences =
        context.getSharedPreferences("lumicam_luts", Context.MODE_PRIVATE)

    private val lutsDir: File
        get() = File(context.filesDir, "luts").apply { mkdirs() }

    fun favorites(): Set<String> =
        prefs.getStringSet("favorites", emptySet()) ?: emptySet()

    fun isFavorite(name: String): Boolean = favorites().contains(name)

    fun toggleFavorite(name: String): Set<String> {
        val current = favorites().toMutableSet()
        if (current.contains(name)) current.remove(name) else current.add(name)
        prefs.edit().putStringSet("favorites", current).apply()
        return current
    }

    fun list(): List<LutEntry> {
        val files = lutsDir.listFiles { file -> file.isFile && file.name.endsWith(".cube", true) }
            ?: return emptyList()
        return files.sortedBy { it.name.lowercase() }.map {
            LutEntry(it.nameWithoutExtension, it, it.length())
        }
    }

    suspend fun importFromUri(uri: Uri): Result<LutEntry> = withContext(Dispatchers.IO) {
        try {
            val displayName = queryDisplayName(uri) ?: "Imported_${System.currentTimeMillis()}"
            val safe = sanitize(displayName.removeSuffix(".cube")) + ".cube"
            val target = File(lutsDir, safe)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext Result.failure(IllegalStateException("Cannot open LUT file"))

            // Validate before keeping it in the library.
            val parsed = try {
                target.inputStream().use { CubeLut.parse(target.nameWithoutExtension, it) }
            } catch (exc: Exception) {
                target.delete()
                return@withContext Result.failure(exc)
            }
            if (parsed.size < 2) {
                target.delete()
                return@withContext Result.failure(IllegalArgumentException("Invalid .cube LUT"))
            }
            Result.success(LutEntry(target.nameWithoutExtension, target, target.length()))
        } catch (exc: Exception) {
            Result.failure(exc)
        }
    }

    suspend fun load(entry: LutEntry): CubeLut? = withContext(Dispatchers.IO) {
        try {
            entry.file.inputStream().use { CubeLut.parse(entry.name, it) }
        } catch (_: Exception) {
            null
        }
    }

    fun delete(entry: LutEntry): Boolean {
        val deleted = runCatching { entry.file.delete() }.getOrDefault(false)
        if (deleted) {
            val current = favorites().toMutableSet()
            if (current.remove(entry.name)) {
                prefs.edit().putStringSet("favorites", current).apply()
            }
        }
        return deleted
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun sanitize(name: String): String {
        val cleaned = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").trim()
        return cleaned.ifEmpty { "LUT_${System.currentTimeMillis()}" }.take(64)
    }
}
