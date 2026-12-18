package jp.todocolor.app.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.ReminderTarget
import jp.todocolor.core.util.TaskFormatter
import java.time.LocalDate

private const val MAX_DAYS_BEFORE = 30

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDialog(
    initial: Reminder,
    due: LocalDate?,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var daysBefore by remember { mutableIntStateOf(initial.daysBefore) }
    var target by remember { mutableStateOf(initial.target) }
    val time = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("事前通知") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { if (daysBefore > 0) daysBefore-- }) { Text("－") }
                    Column(Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(TaskFormatter.daysBefore(daysBefore), style = MaterialTheme.typography.titleMedium)
                        if (due != null) {
                            Text(
                                TaskFormatter.shortDate(due.minusDays(daysBefore.toLong())),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    OutlinedButton(onClick = { if (daysBefore < MAX_DAYS_BEFORE) daysBefore++ }) { Text("＋") }
                }
                TimePicker(state = time)
                Text("鳴らす端末", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TargetChip("両方", ReminderTarget.BOTH, target) { target = it }
                    TargetChip("スマホ", ReminderTarget.PHONE, target) { target = it }
                    TargetChip("パソコン", ReminderTarget.DESKTOP, target) { target = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(Reminder(daysBefore, time.hour, time.minute, target = target)) }) { Text("OK") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("この通知を消す") }
                TextButton(onClick = onDismiss) { Text("キャンセル") }
            }
        },
    )
}

@Composable
private fun TargetChip(label: String, value: ReminderTarget, selected: ReminderTarget, onSelect: (ReminderTarget) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
}
