package jp.todocolor.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.todocolor.app.ui.common.hexColor
import jp.todocolor.core.util.ColorUtils
import jp.todocolor.core.util.strikethrough

private const val PREVIEW_TEXT = "英語期末試験"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(listTitle: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var rgb by remember { mutableIntStateOf(ColorUtils.parse(initial) ?: 0x4285F4) }
    var input by remember { mutableStateOf(ColorUtils.toHex(rgb)) }
    val hex = ColorUtils.toHex(rgb)

    fun update(value: Int) {
        rgb = value
        input = ColorUtils.toHex(value)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("「$listTitle」の色") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventPreview(hex, PREVIEW_TEXT)
                    EventPreview(ColorUtils.lighten(hex), PREVIEW_TEXT.strikethrough())
                }

                Text("プリセット", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorUtils.presets.forEach { preset ->
                        val selected = preset.equals(hex, ignoreCase = true)
                        Box(
                            Modifier
                                .size(36.dp)
                                .background(hexColor(preset), CircleShape)
                                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { ColorUtils.parse(preset)?.let(::update) },
                        )
                    }
                }

                Text("自由に指定", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = input,
                    onValueChange = { text ->
                        input = text.take(7)
                        ColorUtils.parse(text)?.let { rgb = it }
                    },
                    label = { Text("色コード（例 #3F51B5）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ChannelSlider("赤", rgb shr 16 and 0xFF) { update((rgb and 0x00FFFF) or (it shl 16)) }
                ChannelSlider("緑", rgb shr 8 and 0xFF) { update((rgb and 0xFF00FF) or (it shl 8)) }
                ChannelSlider("青", rgb and 0xFF) { update((rgb and 0xFFFF00) or it) }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(hex) }) { Text("決定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

/** Roughly how the event chip looks in Google Calendar. */
@Composable
private fun EventPreview(hex: String, text: String) {
    Text(
        text,
        Modifier
            .background(hexColor(hex), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = hexColor(ColorUtils.foreground(hex)),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
    )
}

@Composable
private fun ChannelSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(28.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f).height(32.dp),
        )
    }
}
