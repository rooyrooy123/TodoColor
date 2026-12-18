package jp.todocolor.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import jp.todocolor.core.util.ColorUtils

fun hexColor(hex: String) = Color(ColorUtils.argb(hex))

@Composable
fun ColorDot(hex: String, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Box(modifier.size(size).background(hexColor(hex), CircleShape))
}
