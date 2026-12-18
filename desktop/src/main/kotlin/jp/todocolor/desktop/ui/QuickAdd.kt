package jp.todocolor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.todocolor.core.edit.QuickAddParser
import jp.todocolor.core.edit.TaskForm
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.util.TaskFormatter
import jp.todocolor.desktop.AppController
import java.time.LocalDate

/** One line, Enter to add. Tab cycles the list. */
@Composable
fun QuickAddBox(app: AppController, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val lists = AppStore.cache.value.lists
    var listId by remember { mutableStateOf(app.defaultListId()) }
    val focus = remember { FocusRequester() }
    val parsed = QuickAddParser.parse(text, LocalDate.now())
    val hex = listId?.let(AppStore::listColor) ?: "#1E2733"

    LaunchedEffect(Unit) { focus.requestFocus() }

    Box(Modifier.fillMaxSize().padding(8.dp)) {
        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .background(Palette.surface)
                .border(1.dp, Palette.rule, RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(width = 5.dp, height = 26.dp).clip(RoundedCornerShape(3.dp)).background(listColor(hex)))
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) Text("例：明日 15時 歯医者", style = Type.body.copy(fontSize = 18.sp, color = Palette.pencil))
                    BasicTextField(
                        text,
                        { text = it },
                        Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.Enter -> {
                                    if (parsed.title.isNotBlank() && listId != null) {
                                        val form = TaskForm(listId = listId, title = parsed.title, due = parsed.due, reminders = listOf(Reminder()))
                                            .let { f -> parsed.time?.let(f::withDueTime) ?: f }
                                        app.quickAdd(form)
                                        text = ""
                                        onClose()
                                    }
                                    true
                                }
                                Key.Escape -> {
                                    onClose()
                                    true
                                }
                                Key.Tab -> {
                                    val i = lists.indexOfFirst { it.id == listId }
                                    listId = lists.getOrNull((i + 1) % lists.size.coerceAtLeast(1))?.id ?: listId
                                    true
                                }
                                else -> false
                            }
                        },
                        singleLine = true,
                        textStyle = Type.body.copy(fontSize = 18.sp),
                        cursorBrush = SolidColor(Palette.ink),
                    )
                }
            }
            val due = parsed.due?.let { TaskFormatter.shortDate(it) + (parsed.time?.let { t -> " $t" } ?: "") } ?: "期限なし"
            Row(Modifier.fillMaxWidth().padding(start = 17.dp)) {
                Text("${listId?.let(AppStore::listTitle).orEmpty()}に追加　$due", Modifier.weight(1f), style = Type.caption.copy(color = Palette.ink))
                Text("Tab でリストを変える　Esc で閉じる", style = Type.caption)
            }
        }
    }
}
