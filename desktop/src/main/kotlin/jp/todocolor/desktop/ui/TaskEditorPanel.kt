package jp.todocolor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.util.TaskFormatter
import jp.todocolor.desktop.AppController
import jp.todocolor.desktop.EditorSession
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

private sealed interface EditorDialog {
    data object Due : EditorDialog
    data object End : EditorDialog
    data object Time : EditorDialog
    data class EditReminder(val index: Int?) : EditorDialog
    data class Unsaved(val changes: List<String>) : EditorDialog
    data object ConfirmDelete : EditorDialog
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorPanel(app: AppController, session: EditorSession) {
    val form = session.form
    var dialog by remember { mutableStateOf<EditorDialog?>(null) }
    val requestClose = {
        val changes = app.pendingChanges()
        if (changes.isEmpty()) app.closeEditor() else dialog = EditorDialog.Unsaved(changes)
    }

    Row(Modifier.width(420.dp).fillMaxHeight()) {
        VerticalRule()
        Column(Modifier.fillMaxHeight().background(Palette.paper)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (session.task == null) "タスクを追加" else "タスクを編集", Modifier.weight(1f), style = Type.heading)
                IconButton(onClick = requestClose) { Icon(Icons.Outlined.Close, "閉じる", tint = Palette.pencil) }
            }

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                app.editorError?.let { Text(it, style = Type.small.copy(color = Palette.overdue)) }

                Section("リスト") { ListPicker(form.listId) { id -> app.edit { it.copy(listId = id) } } }
                Section("タスク名") { TextBox(form.title, { v -> app.edit { it.copy(title = v) } }, "例：英語期末試験") }
                Section("詳細") { TextBox(form.notes, { v -> app.edit { it.copy(notes = v) } }, "メモ", singleLine = false, minLines = 3) }

                Section(if (form.endDate != null) "初日" else "期限") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ValueButton(form.due?.let(TaskFormatter::fullDate) ?: "日付を選ぶ", { dialog = EditorDialog.Due }, figures = form.due != null)
                        if (form.due != null) TextButton(onClick = { app.edit { it.withoutDue() } }) { Text("期限を外す", style = Type.small.copy(color = Palette.pencil)) }
                    }
                    if (form.due != null) {
                        SwitchRow("何日か続く（合宿など）", form.endDate != null) { on ->
                            app.edit { it.withMultiDay(on) }
                            if (on) dialog = EditorDialog.End
                        }
                        form.endDate?.let { end ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("最終日", style = Type.small)
                                ValueButton(TaskFormatter.fullDate(end), { dialog = EditorDialog.End })
                                Text("${ChronoUnit.DAYS.between(form.due, end) + 1}日間", style = Type.smallFigure.copy(color = Palette.pencil))
                            }
                        }
                        SwitchRow("時刻も設定する", form.dueTime != null) { on ->
                            app.edit { it.withDueTime(if (on) DEFAULT_TIME else null) }
                            if (on) dialog = EditorDialog.Time
                        }
                        form.dueTime?.let { time -> ValueButton(time.toString(), { dialog = EditorDialog.Time }) }
                    }
                }

                Section("事前通知") {
                    if (form.due == null) Text("期限を決めると通知されます", style = Type.caption)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        form.reminders.forEachIndexed { index, reminder ->
                            ReminderPill(TaskFormatter.reminder(reminder, form.due), onClick = { dialog = EditorDialog.EditReminder(index) }) {
                                app.edit { it.copy(reminders = it.reminders.filterIndexed { i, _ -> i != index }) }
                            }
                        }
                        Chip("＋ 通知を追加", false) { dialog = EditorDialog.EditReminder(null) }
                    }
                }

                SwitchRow("お気に入り（★）", form.favorite) { on -> app.edit { it.copy(favorite = on) } }

                Section("繰り返し") {
                    RecurrenceEditor(form.recurrence, form.due) { r -> app.edit { it.copy(recurrence = r) } }
                }
                Spacer(Modifier.height(8.dp))
            }

            Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.rule))
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (session.task != null) {
                    TextButton(onClick = { dialog = EditorDialog.ConfirmDelete }, enabled = !app.busy) {
                        Text("削除", style = Type.small.copy(color = Palette.overdue, fontWeight = FontWeight.Bold))
                    }
                }
                Spacer(Modifier.weight(1f))
                val hex = form.listId?.let(AppStore::listColor) ?: "#1E2733"
                Button(
                    onClick = { app.save() },
                    enabled = !app.busy && form.listId != null,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = listColor(hex), contentColor = onListColor(hex)),
                ) { Text(if (app.busy) "保存しています" else "保存", style = Type.small.copy(fontWeight = FontWeight.Bold)) }
            }
        }
    }

    val close = { dialog = null }
    when (val d = dialog) {
        null -> Unit
        EditorDialog.Due -> DateDialog(form.due ?: LocalDate.now(), close, { date -> app.edit { it.withDue(date) } })
        EditorDialog.End -> {
            val start = form.due ?: LocalDate.now()
            DateDialog(form.endDate ?: start.plusDays(1), close, { date -> app.edit { it.copy(endDate = date) } }, after = start)
        }
        EditorDialog.Time -> TimeDialog("期限の時刻", form.dueTime ?: DEFAULT_TIME, close) { time ->
            app.edit { it.withDueTime(time) }
            dialog = null
        }
        is EditorDialog.EditReminder -> ReminderDialog(
            initial = d.index?.let { form.reminders.getOrNull(it) } ?: Reminder(),
            due = form.due,
            onDismiss = close,
            onSave = { reminder ->
                app.edit { f ->
                    f.copy(reminders = if (d.index == null) f.reminders + reminder else f.reminders.mapIndexed { i, r -> if (i == d.index) reminder else r })
                }
                dialog = null
            },
        )
        is EditorDialog.Unsaved -> AlertDialog(
            onDismissRequest = close,
            containerColor = Palette.surface,
            title = { Text("変更を保存しますか？", style = Type.heading) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("変更されるところ", style = Type.small.copy(fontWeight = FontWeight.Bold))
                    d.changes.forEach { Text("・$it", style = Type.small) }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null; app.save() }) { Text("保存して閉じる") } },
            dismissButton = {
                Row {
                    TextButton(onClick = close) { Text("編集を続ける") }
                    TextButton(onClick = { dialog = null; app.closeEditor() }) { Text("保存せずに閉じる", color = Palette.overdue) }
                }
            },
        )
        EditorDialog.ConfirmDelete -> AlertDialog(
            onDismissRequest = close,
            containerColor = Palette.surface,
            title = { Text("このタスクを削除しますか？", style = Type.heading) },
            text = { Text("Google ToDo からも削除されます。", style = Type.body) },
            confirmButton = { TextButton(onClick = { dialog = null; app.delete() }) { Text("削除", color = Palette.overdue) } },
            dismissButton = { TextButton(onClick = close) { Text("キャンセル") } },
        )
    }
}

private val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)

@Composable
private fun ListPicker(selectedId: String?, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val lists = AppStore.cache.value.lists
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.surface).clickable { open = true }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            selectedId?.let { Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(listColor(AppStore.listColor(it)))) }
            Text(selectedId?.let(AppStore::listTitle) ?: "リストを選ぶ", style = Type.body)
            Text("▾", style = Type.small.copy(color = Palette.pencil))
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Palette.surface) {
            lists.forEach { list ->
                DropdownMenuItem(
                    text = { Text(list.title, style = Type.body) },
                    leadingIcon = { Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(listColor(AppStore.listColor(list.id)))) },
                    onClick = {
                        onSelect(list.id)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ReminderPill(text: String, onClick: () -> Unit, onRemove: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(Palette.surface).clickable(onClick = onClick).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Type.small)
        IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) { Icon(Icons.Outlined.Close, "この通知を消す", Modifier.size(14.dp), tint = Palette.pencil) }
    }
}

