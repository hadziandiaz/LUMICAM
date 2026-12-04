package com.lumicam.processing.filters

import android.graphics.Bitmap
import java.io.InputStream
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Adobe 3D .cube LUT parser and trilinear applier.
 * Matches SmoothCam's .cube behavior: 3D only, size 2..129, TITLE, comments.
 */
data class CubeLut(
    val name: String,
    val size: Int,
    val data: FloatArray
) {
    fun applyToBitmap(bitmap: Bitmap, intensity: Float) {
        val amount = intensity.coerceIn(0f, 1f)
        if (amount <= 0.001f) return
        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)
        val n = size
        val scale = (n - 1) / 255f
        val n3 = n * 3
        val n4 = n3 * n
        val maxCell = n - 2
        val out = FloatArray(3)

        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in row.indices) {
                val pixel = row[x]
                val rf = ((pixel shr 16) and 255).toFloat()
                val gf = ((pixel shr 8) and 255).toFloat()
                val bf = (pixel and 255).toFloat()
                val r = rf * scale
                val g = gf * scale
                val b = bf * scale

                val r0 = floor(r).toInt().coerceAtMost(maxCell)
                val g0 = floor(g).toInt().coerceAtMost(maxCell)
                val b0 = floor(b).toInt().coerceAtMost(maxCell)
                val tr = r - r0
                val tg = g - g0
                val tb = b - b0

                val base = (r0 * 3) + (g0 * n3) + (b0 * n4)
                for (c in 0..2) {
                    val i = base + c
                    val c000 = data[i]
                    val c100 = data[i + 3]
                    val c010 = data[i + n3]
                    val c110 = data[i + n3 + 3]
                    val c001 = data[i + n4]
                    val c101 = data[i + n4 + 3]
                    val c011 = data[i + n4 + n3]
                    val c111 = data[i + n4 + n3 + 3]

                    val x0 = c000 + (c100 - c000) * tr
                    val x1 = c010 + (c110 - c010) * tr
                    val x2 = c001 + (c101 - c001) * tr
                    val x3 = c011 + (c111 - c011) * tr
                    val y0 = x0 + (x1 - x0) * tg
                    val y1 = x2 + (x3 - x2) * tg
                    out[c] = y0 + (y1 - y0) * tb
                }

                val or = (rf / 255f)
                val og = (gf / 255f)
                val ob = (bf / 255f)
                val rOut = ((or + (out[0] - or) * amount) * 255f).roundToInt().coerceIn(0, 255)
                val gOut = ((og + (out[1] - og) * amount) * 255f).roundToInt().coerceIn(0, 255)
                val bOut = ((ob + (out[2] - ob) * amount) * 255f).roundToInt().coerceIn(0, 255)
                val a = pixel and (0xFF shl 24)
                row[x] = a or (rOut shl 16) or (gOut shl 8) or bOut
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
    }

    companion object {
        fun parse(name: String, inputStream: InputStream): CubeLut {
            val reader = inputStream.bufferedReader(Charsets.UTF_8)
            var title = name
            var size = -1
            var data: FloatArray? = null
            var count = 0
            reader.use { r ->
                r.lineSequence().forEach { raw ->
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    val first = line[0]
                    if (first == '+' || first == '-' || first == '.' || first.isDigit()) {
                        val arr = data ?: throw IllegalArgumentException("data before LUT_3D_SIZE")
                        if (count + 3 > arr.size) throw IllegalArgumentException("too many entries")
                        val parts = line.split(Regex("\\s+"))
                        if (parts.size < 3) throw IllegalArgumentException("bad data row")
                        arr[count] = parts[0].toFloat()
                        arr[count + 1] = parts[1].toFloat()
                        arr[count + 2] = parts[2].toFloat()
                        count += 3
                    } else if (line.startsWith("TITLE")) {
                        title = parseTitle(line) ?: title
                    } else if (line.startsWith("LUT_3D_SIZE")) {
                        size = line.removePrefix("LUT_3D_SIZE").trim().toInt()
                        if (size < 2 || size > 129) throw IllegalArgumentException("bad LUT_3D_SIZE $size")
                        data = FloatArray(size * size * size * 3)
                    } else if (line.startsWith("LUT_1D_SIZE")) {
                        throw IllegalArgumentException("1D LUT not supported")
                    }
                }
            }
            val arr = data ?: throw IllegalArgumentException("missing LUT_3D_SIZE")
            if (count != arr.size) throw IllegalArgumentException("incomplete LUT ($count)")
            return CubeLut(title, size, arr)
        }

        private fun parseTitle(line: String): String? {
            val q1 = line.indexOf('"')
            val q2 = line.lastIndexOf('"')
            val value = if (q1 >= 0 && q2 > q1) line.substring(q1 + 1, q2) else line.removePrefix("TITLE").trim()
            return value.ifEmpty { null }
        }
    }
}
