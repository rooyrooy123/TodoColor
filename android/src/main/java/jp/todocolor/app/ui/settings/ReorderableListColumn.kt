package jp.todocolor.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * A short, fixed-height list that can be reordered by long-pressing and dragging a row.
 * Rows swap as soon as the dragged one passes half a row, so the list never needs to scroll.
 */
@Composable
fun ReorderableListColumn(
    ids: List<String>,
    onReorder: (List<String>) -> Unit,
    rowHeight: Dp = 56.dp,
    row: @Composable RowScope.(id: String) -> Unit,
) {
    var order by remember(ids) { mutableStateOf(ids) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(12.dp)

    fun moveBy(id: String, delta: Int) {
        order = order.toMutableList().apply { val i = indexOf(id); add(i + delta, removeAt(i)) }
        offset -= delta * rowPx
    }

    fun endDrag() {
        draggingId = null
        offset = 0f
    }

    Column {
        order.forEach { id ->
            key(id) {
                val dragging = draggingId == id
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging) offset else 0f }
                        .shadow(if (dragging) 6.dp else 0.dp, shape)
                        .background(
                            if (dragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            shape,
                        )
                        .pointerInput(id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingId = id
                                    offset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    offset += amount.y
                                    val index = order.indexOf(id)
                                    when {
                                        offset > rowPx / 2 && index < order.lastIndex -> moveBy(id, 1)
                                        offset < -rowPx / 2 && index > 0 -> moveBy(id, -1)
                                    }
                                },
                                onDragEnd = {
                                    endDrag()
                                    if (order != ids) onReorder(order)
                                },
                                onDragCancel = ::endDrag,
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row(id)
                }
            }
        }
    }
}
