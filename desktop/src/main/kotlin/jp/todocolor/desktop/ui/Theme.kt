package jp.todocolor.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.SystemFont
import androidx.compose.ui.unit.sp
import jp.todocolor.core.util.ColorUtils

/** Neutral, cool paper so the user's own list colors are the only color in the app. */
object Palette {
    val paper = Color(0xFFF5F6F8)
    val surface = Color(0xFFFFFFFF)
    val ink = Color(0xFF1E2733)
    val pencil = Color(0xFF6A7584)
    val rule = Color(0xFFDDE2E8)
    val wash = Color(0xFFEBEEF2)
    val overdue = Color(0xFFC2372B)
}

fun listColor(hex: String) = Color(ColorUtils.argb(hex))

/** Readable text on top of a list color. */
fun onListColor(hex: String) = Color(ColorUtils.argb(ColorUtils.foreground(hex)))

/** Both faces ship with Windows 10 and 11. */
@OptIn(ExperimentalTextApi::class)
object Faces {
    val text = FontFamily(
        SystemFont("BIZ UDPGothic", FontWeight.Normal),
        SystemFont("BIZ UDPGothic", FontWeight.Bold),
    )

    /** Dates, times and counts only. */
    val figures = FontFamily(
        SystemFont("Bahnschrift", FontWeight.Normal),
        SystemFont("Bahnschrift", FontWeight.SemiBold),
    )
}

/** A 1.25 scale from a 15 sp body. */
object Type {
    val caption = TextStyle(fontFamily = Faces.text, fontSize = 12.sp, lineHeight = 18.sp, color = Palette.pencil)
    val small = TextStyle(fontFamily = Faces.text, fontSize = 13.sp, lineHeight = 20.sp)
    val body = TextStyle(fontFamily = Faces.text, fontSize = 15.sp, lineHeight = 22.sp, color = Palette.ink)
    val heading = TextStyle(fontFamily = Faces.text, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
    val title = TextStyle(fontFamily = Faces.text, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
    val dayNumeral = TextStyle(fontFamily = Faces.figures, fontSize = 34.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold)
    val figure = TextStyle(fontFamily = Faces.figures, fontSize = 15.sp, lineHeight = 22.sp)
    val smallFigure = TextStyle(fontFamily = Faces.figures, fontSize = 13.sp, lineHeight = 19.sp)
}

@Composable
fun TodoColorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.ink,
            onPrimary = Palette.surface,
            surface = Palette.surface,
            onSurface = Palette.ink,
            onSurfaceVariant = Palette.pencil,
            surfaceContainerHigh = Palette.surface,
            surfaceContainerHighest = Palette.wash,
            background = Palette.paper,
            outline = Palette.rule,
            outlineVariant = Palette.rule,
            error = Palette.overdue,
        ),
        typography = Typography(
            bodyLarge = Type.body,
            bodyMedium = Type.small.copy(color = Palette.ink),
            bodySmall = Type.caption,
            titleLarge = Type.heading,
            titleMedium = Type.body.copy(fontWeight = FontWeight.Bold),
            titleSmall = Type.small.copy(fontWeight = FontWeight.Bold, color = Palette.ink),
            labelLarge = Type.small.copy(fontWeight = FontWeight.Bold),
            labelMedium = Type.caption,
            headlineSmall = Type.heading,
        ),
        content = content,
    )
}
