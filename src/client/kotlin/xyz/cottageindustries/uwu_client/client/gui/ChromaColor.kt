package xyz.cottageindustries.uwu_client.client.gui

object ChromaColor {

    /** ARGB with alpha in [0,255] from HSV; hue in [0,1). */
    fun hsvToArgb(h: Float, s: Float, v: Float, alpha: Int): Int {
        val hh = ((h % 1f) + 1f) % 1f
        val h6 = hh * 6f
        val i = kotlin.math.floor(h6.toDouble()).toInt().coerceIn(0, 5)
        val f = h6 - i
        val p = v * (1f - s)
        val q = v * (1f - s * f)
        val t = v * (1f - s * (1f - f))
        val (rF, gF, bF) = when (i) {
            0 -> Triple(v, t, p)
            1 -> Triple(q, v, p)
            2 -> Triple(p, v, t)
            3 -> Triple(p, q, v)
            4 -> Triple(t, p, v)
            else -> Triple(v, p, q)
        }
        val r = (rF * 255f).toInt().coerceIn(0, 255)
        val g = (gF * 255f).toInt().coerceIn(0, 255)
        val b = (bF * 255f).toInt().coerceIn(0, 255)
        val a = alpha.coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** Shifting hue with per-row phase so multiple hues appear at once. */
    fun chromaHue(timeMs: Long, rowIndex: Int, speed: Float): Float {
        val base = timeMs * 0.001f * speed
        return (base + rowIndex * 0.04f) % 1f
    }
}
