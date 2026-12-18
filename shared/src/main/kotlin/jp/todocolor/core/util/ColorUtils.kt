package jp.todocolor.core.util

/** Helpers for "#RRGGBB" strings, the format the Calendar API takes. */
object ColorUtils {
    val presets = listOf(
        "#D50000", "#E67C73", "#F4511E", "#F6BF26", "#33B679", "#0B8043",
        "#039BE5", "#3F51B5", "#7986CB", "#8E24AA", "#616161", "#795548",
    )

    fun parse(hex: String): Int? = hex.trim().removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)

    fun toHex(rgb: Int): String = "#%06X".format(rgb and 0xFFFFFF)

    fun argb(hex: String): Int = (parse(hex) ?: FALLBACK) or (0xFF shl 24)

    /** Mixes in white; used for the "completed" calendar. */
    fun lighten(hex: String, amount: Float = 0.6f): String {
        val rgb = parse(hex) ?: return "#CCCCCC"
        return toHex(mapChannels(rgb) { (it + (255 - it) * amount).toInt().coerceIn(0, 255) })
    }

    /** Black or white, whichever reads better on [hex]. */
    fun foreground(hex: String): String {
        val rgb = parse(hex) ?: return "#000000"
        val luma = 0.299 * (rgb shr 16 and 0xFF) + 0.587 * (rgb shr 8 and 0xFF) + 0.114 * (rgb and 0xFF)
        return if (luma > 160) "#000000" else "#FFFFFF"
    }

    private inline fun mapChannels(rgb: Int, f: (Int) -> Int): Int =
        (f(rgb shr 16 and 0xFF) shl 16) or (f(rgb shr 8 and 0xFF) shl 8) or f(rgb and 0xFF)

    private const val FALLBACK = 0x4285F4
}
