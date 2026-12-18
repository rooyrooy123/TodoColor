package jp.todocolor.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
fun ReminderDialog(initial: Reminder, due: LocalDate?, onDismiss: () -> Unit, onSave: (Reminder) -> Unit) {
    var daysBefore by remember { mutableIntStateOf(initial.daysBefore) }
    var target by remember { mutableStateOf(initial.target) }
    val time = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.surface,
        title = { Text("事前通知", style = Type.heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { if (daysBefore > 0) daysBefore-- }) { Text("－") }
                    Column(Modifier.width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(TaskFormatter.daysBefore(daysBefore), style = Type.heading)
                        if (due != null) Text(TaskFormatter.shortDate(due.minusDays(daysBefore.toLong())), style = Type.figure.copy(color = Palette.pencil))
                    }
                    OutlinedButton(onClick = { if (daysBefore < MAX_DAYS_BEFORE) daysBefore++ }) { Text("＋") }
                }
                TimePicker(state = time)
                Text("鳴らす端末", style = Type.small.copy(color = Palette.pencil))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("両方", target == ReminderTarget.BOTH) { target = ReminderTarget.BOTH }
                    Chip("スマホ", target == ReminderTarget.PHONE) { target = ReminderTarget.PHONE }
                    Chip("パソコン", target == ReminderTarget.DESKTOP) { target = ReminderTarget.DESKTOP }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(Reminder(daysBefore, time.hour, time.minute, target = target)) }) { Text("決定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}
