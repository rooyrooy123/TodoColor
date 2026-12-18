package jp.todocolor.desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image

/** A PNG bundled in src/main/resources. */
@Composable
fun resourcePainter(name: String): Painter = remember(name) {
    val bytes = checkNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream(name)) { "Missing resource $name" }.use { it.readBytes() }
    BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
}
