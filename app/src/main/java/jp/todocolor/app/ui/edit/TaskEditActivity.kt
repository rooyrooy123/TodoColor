package jp.todocolor.app.ui.edit

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.Reminder
import jp.todocolor.app.ui.common.ColorDot
import jp.todocolor.app.ui.common.DatePickerDialog
import jp.todocolor.app.ui.common.GoogleSignInLauncher
import jp.todocolor.app.ui.theme.TodoColorTheme
import jp.todocolor.app.util.TaskFormatter
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Add or edit a task. Also opened from the widget's ＋ button and rows. */
class TaskEditActivity : ComponentActivity() {

    private val viewModel: TaskEditViewModel by viewModels()

    private val signIn = GoogleSignInLauncher(this) { success, message ->
        viewModel.needsLogin = !success
        viewModel.error = message
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.load(intent.getStringExtra(EXTRA_LIST), intent.getStringExtra(EXTRA_TASK))
        setContent { TodoColorTheme { EditScreen(viewModel) } }
    }

    private sealed interface Dialog {
        data object DueDate : Dialog
        data object EndDate : Dialog
        data object DueTime : Dialog
        data class EditReminder(val index: Int?) : Dialog
        data class UnsavedChanges(val changes: List<String>) : Dialog
        data object ConfirmDelete : Dialog
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun EditScreen(vm: TaskEditViewModel) {
        var dialog by remember { mutableStateOf<Dialog?>(null) }

        LaunchedEffect(vm.doneMessage) {
            vm.doneMessage?.let {
                Toast.makeText(this@TaskEditActivity, it, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        val tryClose = {
            val changes = vm.pendingChanges()
            if (changes.isEmpty()) finish() else dialog = Dialog.UnsavedChanges(changes)
        }
        BackHandler(onBack = tryClose)

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (vm.isEditing) "タスクを編集" else "タスクを追加") },
                    navigationIcon = {
                        IconButton(onClick = tryClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "戻る") }
                    },
                    actions = {
                        if (vm.isEditing) {
                            IconButton(onClick = { dialog = Dialog.ConfirmDelete }, enabled = !vm.busy) {
                                Icon(Icons.Default.Delete, "削除")
                            }
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (vm.needsLogin) Button(onClick = signIn::launch) { Text("Google に再ログイン") }

                ListDropdown(vm.listId, onSelect = { vm.listId = it })
                OutlinedTextField(
                    value = vm.title,
                    onValueChange = { vm.title = it },
                    label = { Text("タスク名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.notes,
                    onValueChange = { vm.notes = it },
                    label = { Text("詳細") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                DueSection(vm, onPick = { dialog = it })
                HorizontalDivider()
                ReminderSection(vm, onEdit = { dialog = Dialog.EditReminder(it) })
                HorizontalDivider()
                LabeledSwitch("★ お気に入り", vm.favorite) { vm.favorite = it }
                HorizontalDivider()
                RecurrenceEditor(vm.recurrence, vm.due) { vm.recurrence = it }

                Spacer(Modifier.height(8.dp))
                Button(onClick = vm::save, enabled = !vm.busy && vm.listId != null, modifier = Modifier.fillMaxWidth()) {
                    Text("保存")
                }
            }
        }

        when (val d = dialog) {
            null -> Unit
            Dialog.DueDate -> DatePickerDialog(
                initial = vm.due ?: LocalDate.now(),
                onDismiss = { dialog = null },
                onPick = vm::changeDue,
            )
            Dialog.EndDate -> {
                val start = vm.due ?: LocalDate.now()
                DatePickerDialog(
                    initial = vm.endDate ?: start.plusDays(1),
                    onDismiss = { dialog = null },
                    onPick = vm::changeEndDate,
                    title = "最終日を選んでください",
                    selectableAfter = start,
                )
            }
            Dialog.DueTime -> TimeDialog(vm.dueTime ?: DEFAULT_DUE_TIME, onDismiss = { dialog = null }) {
                vm.changeDueTime(it)
                dialog = null
            }
            is Dialog.EditReminder -> ReminderDialog(
                initial = d.index?.let { vm.reminders[it] } ?: Reminder(),
                due = vm.due,
                onDismiss = { dialog = null },
                onSave = { reminder ->
                    if (d.index != null) vm.reminders[d.index] = reminder else vm.reminders += reminder
                    dialog = null
                },
                onDelete = d.index?.let { index -> { vm.reminders.removeAt(index); dialog = null } },
            )
            is Dialog.UnsavedChanges -> UnsavedChangesDialog(
                changes = d.changes,
                saving = vm.busy,
                onSave = { dialog = null; vm.save() },
                onDiscard = { dialog = null; finish() },
                onDismiss = { dialog = null },
            )
            Dialog.ConfirmDelete -> AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("このタスクを削除しますか？") },
                text = { Text("Google ToDo からも削除されます。") },
                confirmButton = { TextButton(onClick = { dialog = null; vm.delete() }) { Text("削除") } },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("キャンセル") } },
            )
        }
    }

    @Composable
    private fun DueSection(vm: TaskEditViewModel, onPick: (Dialog) -> Unit) {
        val due = vm.due
        val endDate = vm.endDate
        Row(verticalAlignment = Alignment.CenterVertically) {
            FieldLabel(if (endDate != null) "初日" else "期限")
            OutlinedButton(onClick = { onPick(Dialog.DueDate) }) {
                Text(due?.let(TaskFormatter::fullDate) ?: "日付を選ぶ")
            }
            if (due != null) {
                IconButton(onClick = vm::clearDue) { Icon(Icons.Default.Close, "期限を外す") }
            }
        }
        if (due == null) return

        LabeledSwitch("何日か続く（合宿など）", endDate != null) { enabled ->
            vm.setMultiDay(enabled)
            if (enabled) onPick(Dialog.EndDate)
        }
        if (endDate != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FieldLabel("最終日")
                OutlinedButton(onClick = { onPick(Dialog.EndDate) }) { Text(TaskFormatter.fullDate(endDate)) }
                Text("（${ChronoUnit.DAYS.between(due, endDate) + 1}日間）", Modifier.padding(start = 8.dp))
            }
        }

        LabeledSwitch("時刻も設定する", vm.dueTime != null) { enabled ->
            vm.changeDueTime(if (enabled) DEFAULT_DUE_TIME else null)
            if (enabled) onPick(Dialog.DueTime)
        }
        vm.dueTime?.let { time ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                FieldLabel("時刻")
                OutlinedButton(onClick = { onPick(Dialog.DueTime) }) { Text(time.toString()) }
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun ReminderSection(vm: TaskEditViewModel, onEdit: (index: Int?) -> Unit) {
        Text("事前通知", style = MaterialTheme.typography.titleSmall)
        if (vm.due == null) {
            Text(
                "期限を決めると通知されます",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.reminders.forEachIndexed { index, reminder ->
                InputChip(
                    selected = false,
                    onClick = { onEdit(index) },
                    label = { Text(TaskFormatter.reminder(reminder, vm.due)) },
                    trailingIcon = {
                        IconButton(onClick = { vm.reminders.removeAt(index) }) {
                            Icon(Icons.Default.Close, "この通知を消す")
                        }
                    },
                )
            }
            AssistChip(
                onClick = { onEdit(null) },
                label = { Text("通知を追加") },
                leadingIcon = { Icon(Icons.Default.Add, null) },
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ListDropdown(selectedId: String?, onSelect: (String) -> Unit) {
        val lists = AppStore.cache.value.lists
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = lists.firstOrNull { it.id == selectedId }?.title.orEmpty(),
                onValueChange = {},
                readOnly = true,
                label = { Text("リスト") },
                leadingIcon = { selectedId?.let { ColorDot(AppStore.listColor(it)) } },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                lists.forEach { list ->
                    DropdownMenuItem(
                        text = { Text(list.title) },
                        leadingIcon = { ColorDot(AppStore.listColor(list.id)) },
                        onClick = {
                            onSelect(list.id)
                            expanded = false
                        },
                    )
                }
            }
        }
    }

    companion object {
        private const val EXTRA_LIST = "list"
        private const val EXTRA_TASK = "task"
        private val DEFAULT_DUE_TIME: LocalTime = LocalTime.of(9, 0)

        /** [taskId] null opens the screen for a new task in [listId]. */
        fun intent(context: Context, listId: String?, taskId: String? = null): Intent =
            Intent(context, TaskEditActivity::class.java)
                .putExtra(EXTRA_LIST, listId)
                .putExtra(EXTRA_TASK, taskId)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, Modifier.width(72.dp), style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun LabeledSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("期限の時刻") },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@Composable
private fun UnsavedChangesDialog(
    changes: List<String>,
    saving: Boolean,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("変更を保存しますか？") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("変更されるところ", style = MaterialTheme.typography.labelLarge)
                changes.forEach { Text("・$it", style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = { TextButton(onClick = onSave, enabled = !saving) { Text("保存して戻る") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("編集を続ける") }
                TextButton(onClick = onDiscard) { Text("保存せずに戻る", color = MaterialTheme.colorScheme.error) }
            }
        },
    )
}
