package xyz.cottageindustries.uwu_client.client.gui

/**
 * Accent presets for the ClickGUI (highlights, selection, sliders).
 * Backgrounds stay dark; accent drives interactive emphasis.
 */
enum class ClickGuiAccentPreset(
    val id: String,
    val accentRgb: Int,
    val glowRgb: Int,
    /** Label on theme swatches (may differ from [id]). */
    val swatchLabel: String,
) {
    CYAN("cyan", 0x5EC8FF, 0x3AA8DD, "Cyan"),
    /** Second slot so it stays on the first row without scrolling on small shells. */
    CHROMA("chroma", 0x5EC8FF, 0x3AA8DD, "Rainbow"),
    BLUE("blue", 0x6B8CFF, 0x4A6AE0, "Blue"),
    PURPLE("purple", 0xC78AFF, 0x9B5AE8, "Purple"),
    GREEN("green", 0x5EFFA8, 0x3ACC7A, "Green"),
    ROSE("rose", 0xFF7AB0, 0xE05090, "Rose"),
    ;

    companion object {
        fun fromId(id: String?): ClickGuiAccentPreset =
            entries.find { it.id == id } ?: CYAN
    }
}

object ClickGuiColors {
    /** Shell and cards — independent of accent */
    const val BG_DEEP: Int = 0xFF12141C.toInt()
    const val BG_PANEL: Int = 0xFF1A1D28.toInt()
    const val BG_CARD: Int = 0xFF222530.toInt()
    const val BG_SIDEBAR: Int = 0xFF0E1018.toInt()
    const val TEXT_PRIMARY: Int = 0xFFF0F2F8.toInt()
    const val TEXT_MUTED: Int = 0xFF8A90A8.toInt()
    const val TEXT_DIM: Int = 0xFF5C6278.toInt()
    const val BORDER_SUBTLE: Int = 0xFF2E3344.toInt()

    fun accent(preset: ClickGuiAccentPreset): Int = 0xFF000000.toInt() or preset.accentRgb
    fun glow(preset: ClickGuiAccentPreset): Int = 0xFF000000.toInt() or preset.glowRgb

    /** Primary accent for UI; animates when [preset] is [ClickGuiAccentPreset.CHROMA]. */
    fun accentUi(preset: ClickGuiAccentPreset, timeMs: Long, phaseIndex: Int, chromaSpeed: Float): Int {
        if (preset != ClickGuiAccentPreset.CHROMA) return accent(preset)
        val hue = ChromaColor.chromaHue(timeMs, phaseIndex, chromaSpeed)
        return ChromaColor.hsvToArgb(hue, 0.85f, 1f, 255)
    }

    /** Glow / selection wash; animates when [preset] is Chroma. */
    fun glowUi(preset: ClickGuiAccentPreset, timeMs: Long, phaseIndex: Int, chromaSpeed: Float): Int {
        if (preset != ClickGuiAccentPreset.CHROMA) return glow(preset)
        val hue = ChromaColor.chromaHue(timeMs, phaseIndex + 4, chromaSpeed)
        return ChromaColor.hsvToArgb(hue, 0.5f, 0.92f, 255)
    }

    fun multiplyAlpha(argb: Int, a: Float): Int {
        val ai = (a.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return (argb and 0x00FFFFFF) or (ai shl 24)
    }

    fun multiplyArgb(argb: Int, a: Float): Int {
        val origA = (argb ushr 24) and 0xFF
        val na = (origA * a.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
        return (argb and 0x00FFFFFF) or (na shl 24)
    }
}
