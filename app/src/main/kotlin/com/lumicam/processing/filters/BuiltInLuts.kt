package com.lumicam.processing.filters

/**
 * Procedurally generated cinematic 3D LUTs.
 *
 * These are real .cube-style 3D LUTs built at runtime (no fake "preset" flag):
 * the same [CubeLut] trilinear applier used for imported .cube files applies
 * them to the live preview, captured JPEGs and the editor. They are colour
 * transforms only — no per-pixel shape or vignette is baked in.
 */
object BuiltInLuts {

    /** 17^3 is a good balance between colour precision and per-frame cost. */
    private const val SIZE = 17

    private fun build(
        name: String,
        transform: (Float, Float, Float, FloatArray) -> Unit
    ): CubeLut {
        val n = SIZE
        val data = FloatArray(n * n * n * 3)
        val n3 = n * 3
        val n4 = n3 * n
        val denom = (n - 1).toFloat()
        val out = FloatArray(3)
        for (bi in 0 until n) {
            val b = bi / denom
            for (gi in 0 until n) {
                val g = gi / denom
                for (ri in 0 until n) {
                    val r = ri / denom
                    transform(r, g, b, out)
                    val base = ri * 3 + gi * n3 + bi * n4
                    data[base] = out[0].coerceIn(0f, 1f)
                    data[base + 1] = out[1].coerceIn(0f, 1f)
                    data[base + 2] = out[2].coerceIn(0f, 1f)
                }
            }
        }
        return CubeLut(name, n, data)
    }

    private fun luma(r: Float, g: Float, b: Float): Float =
        0.2126f * r + 0.7152f * g + 0.0722f * b

    private fun contrast(v: Float, k: Float, pivot: Float = 0.5f): Float =
        (v - pivot) * k + pivot

    private fun saturate(r: Float, g: Float, b: Float, s: Float, out: FloatArray) {
        val l = luma(r, g, b)
        out[0] = l + (r - l) * s
        out[1] = l + (g - l) * s
        out[2] = l + (b - l) * s
    }

    /** Shared teal-shadow / warm-highlight split tone. */
    private fun splitTone(
        r: Float,
        g: Float,
        b: Float,
        teal: Float,
        warm: Float,
        out: FloatArray
    ) {
        val l = luma(r, g, b).coerceIn(0f, 1f)
        val shadowWeight = (1f - l) * (1f - l)
        val highWeight = l * l
        out[0] = r - shadowWeight * teal * 0.10f + highWeight * warm * 0.10f
        out[1] = g + shadowWeight * teal * 0.03f + highWeight * warm * 0.03f
        out[2] = b + shadowWeight * teal * 0.14f - highWeight * warm * 0.10f
    }

    private val looks: List<Pair<String, (Float, Float, Float, FloatArray) -> Unit>> = listOf(
        "LUMICAM LOG RESTORE" to { r, g, b, out ->
            // Expands the baked flat LOG curve back to a normal contrast range.
            var rr = contrast(r, 1.55f, 0.40f) + 0.02f
            var gg = contrast(g, 1.55f, 0.40f) + 0.02f
            var bb = contrast(b, 1.55f, 0.40f) + 0.02f
            saturate(rr, gg, bb, 1.22f, out)
            splitTone(out[0], out[1], out[2], 0.35f, 0.30f, out)
        },
        "CINE TEAL & ORANGE" to { r, g, b, out ->
            val rr = contrast(r, 1.14f) * 1.06f
            val gg = contrast(g, 1.10f)
            val bb = contrast(b, 1.08f) * 0.96f
            saturate(rr, gg, bb, 1.12f, out)
            splitTone(out[0], out[1], out[2], 0.85f, 0.75f, out)
        },
        "KODAK 2383" to { r, g, b, out ->
            var rr = contrast(r, 1.28f) * 1.05f + 0.01f
            var gg = contrast(g, 1.26f)
            var bb = contrast(b, 1.22f) * 0.95f
            rr = rr.coerceAtLeast(0.012f)
            saturate(rr, gg, bb, 1.08f, out)
            out[0] = out[0] + 0.008f
            out[2] = out[2] - 0.012f
        },
        "FUJI 3510" to { r, g, b, out ->
            val rr = contrast(r, 1.16f) * 1.02f
            val gg = contrast(g, 1.13f)
            val bb = contrast(b, 1.10f) * 1.04f
            saturate(rr, gg, bb, 1.02f, out)
            val l = luma(out[0], out[1], out[2])
            out[0] = out[0] + (1f - l) * 0.010f + l * 0.020f
            out[1] = out[1] + (1f - l) * 0.030f
            out[2] = out[2] + (1f - l) * 0.035f - l * 0.010f
        },
        "BLEACH BYPASS" to { r, g, b, out ->
            saturate(r, g, b, 0.55f, out)
            out[0] = contrast(out[0], 1.42f)
            out[1] = contrast(out[1], 1.40f)
            out[2] = contrast(out[2], 1.36f) + 0.015f
        },
        "WARM CINEMA" to { r, g, b, out ->
            val rr = contrast(r, 1.12f) * 1.06f + 0.012f
            val gg = contrast(g, 1.10f) * 1.01f
            val bb = contrast(b, 1.06f) * 0.93f + 0.010f
            saturate(rr, gg, bb, 1.05f, out)
        },
        "COLD NOIR" to { r, g, b, out ->
            saturate(r, g, b, 0.35f, out)
            out[0] = contrast(out[0], 1.26f) * 0.97f
            out[1] = contrast(out[1], 1.26f) * 1.00f
            out[2] = contrast(out[2], 1.26f) * 1.08f + 0.012f
        },
        "GOLDEN HOUR" to { r, g, b, out ->
            val rr = r * 1.10f + 0.035f
            val gg = g * 1.04f + 0.020f
            val bb = b * 0.88f + 0.028f
            saturate(rr, gg, bb, 1.10f, out)
            out[0] = contrast(out[0], 1.08f)
            out[1] = contrast(out[1], 1.06f)
            out[2] = contrast(out[2], 1.04f)
        },
        "TEAL SHADOW" to { r, g, b, out ->
            val l = luma(r, g, b)
            val shadow = (1f - l) * (1f - l)
            out[0] = contrast(r, 1.10f) - shadow * 0.045f
            out[1] = contrast(g, 1.10f) + shadow * 0.015f
            out[2] = contrast(b, 1.10f) + shadow * 0.075f
        },
        "CYBERPUNK" to { r, g, b, out ->
            val l = luma(r, g, b)
            val shadow = (1f - l) * (1f - l)
            val high = l * l
            val rr = contrast(r, 1.18f) - shadow * 0.05f + high * 0.10f
            val gg = contrast(g, 1.14f) - shadow * 0.01f
            val bb = contrast(b, 1.18f) + shadow * 0.13f - high * 0.02f
            saturate(rr, gg, bb, 1.24f, out)
        },
        "EMERALD" to { r, g, b, out ->
            val rr = contrast(r, 1.12f) * 0.96f
            val gg = contrast(g, 1.14f) * 1.06f
            val bb = contrast(b, 1.12f) * 0.96f
            saturate(rr, gg, bb, 1.06f, out)
        },
        "COPPER" to { r, g, b, out ->
            val l = luma(r, g, b)
            val c = contrast(l, 1.20f)
            out[0] = c * 1.06f + 0.03f
            out[1] = c * 0.97f + 0.015f
            out[2] = c * 0.86f
        },
        "PASTEL FILM" to { r, g, b, out ->
            val rr = contrast(r, 0.86f) * 0.98f + 0.045f
            val gg = contrast(g, 0.86f) + 0.050f
            val bb = contrast(b, 0.86f) * 1.02f + 0.060f
            saturate(rr, gg, bb, 0.86f, out)
        },
        "MONO CONTRAST" to { r, g, b, out ->
            val l = luma(r, g, b)
            val c = contrast(l, 1.30f)
            out[0] = c
            out[1] = c
            out[2] = c * 0.99f
        },
        "VINTAGE 70s" to { r, g, b, out ->
            val rr = contrast(r, 0.92f) * 1.04f + 0.045f
            val gg = contrast(g, 0.92f) * 1.00f + 0.040f
            val bb = contrast(b, 0.92f) * 0.90f + 0.055f
            saturate(rr, gg, bb, 0.88f, out)
            out[0] = out[0] + (1f - out[1]) * 0.02f
        },
        "NIGHT BLUE" to { r, g, b, out ->
            val rr = contrast(r, 1.20f) * 0.92f
            val gg = contrast(g, 1.20f) * 0.96f
            val bb = contrast(b, 1.20f) * 1.10f + 0.018f
            saturate(rr, gg, bb, 0.82f, out)
        },
        "DESERT" to { r, g, b, out ->
            val rr = contrast(r, 1.06f) * 1.06f + 0.02f
            val gg = contrast(g, 1.06f) * 0.99f + 0.01f
            val bb = contrast(b, 1.06f) * 0.86f
            saturate(rr, gg, bb, 0.92f, out)
        },
        "NETFLIX DRAMA" to { r, g, b, out ->
            val rr = contrast(r, 1.18f) * 1.03f
            val gg = contrast(g, 1.16f)
            val bb = contrast(b, 1.16f) * 0.97f
            saturate(rr, gg, bb, 1.10f, out)
            splitTone(out[0], out[1], out[2], 0.70f, 0.45f, out)
        }
    )

    /** All built-in LUTs, generated once and cached. */
    val all: List<CubeLut> by lazy {
        looks.map { (name, transform) -> build(name, transform) }
    }

    fun find(name: String): CubeLut? = all.firstOrNull { it.name == name }

    /** Built-in LUT used to expand the baked LOG video look back to normal. */
    fun logRestore(): CubeLut = all.first()
}
