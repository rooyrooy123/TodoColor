package jp.todocolor.app.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import jp.todocolor.app.data.model.Recurrence
import jp.todocolor.app.data.model.RecurrenceEnd
import jp.todocolor.app.data.model.RecurrenceType
import jp.todocolor.app.ui.common.DatePickerDialog
import jp.todocolor.app.util.TaskFormatter
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurrenceEditor(recurrence: Recurrence?, due: LocalDate?, onChange: (Recurrence?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("繰り返し", style = MaterialTheme.typography.titleSmall)
        if (due == null) {
            Text("期限を決めると使えます", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }

        val base = recurrence ?: Recurrence()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(recurrence == null, onClick = { onChange(null) }, label = { Text("なし") })
            TypeChip("毎日", RecurrenceType.DAILY, recurrence) { onChange(base.copy(type = RecurrenceType.DAILY)) }
            TypeChip("毎週", RecurrenceType.WEEKLY, recurrence) {
                val weekdays = recurrence?.weekdays?.ifEmpty { null } ?: listOf(due.dayOfWeek.value)
                onChange(base.copy(type = RecurrenceType.WEEKLY, weekdays = weekdays))
            }
            TypeChip("毎月", RecurrenceType.MONTHLY, recurrence) {
                onChange(base.copy(type = RecurrenceType.MONTHLY, monthDay = due.dayOfMonth))
            }
            TypeChip("◯日ごと", RecurrenceType.INTERVAL, recurrence) { onChange(base.copy(type = RecurrenceType.INTERVAL)) }
        }
        if (recurrence == null) return@Column

        RuleDetails(recurrence, onChange)
        EndCondition(recurrence, due, onChange)
        Text(TaskFormatter.recurrence(recurrence), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TypeChip(label: String, type: RecurrenceType, current: Recurrence?, onClick: () -> Unit) {
    FilterChip(current?.type == type, onClick = onClick, label = { Text(label) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleDetails(r: Recurrence, onChange: (Recurrence) -> Unit) {
    when (r.type) {
        RecurrenceType.WEEKLY -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (day in 1..7) {
                val selected = day in r.weekdays
                FilterChip(selected, onClick = {
                    val days = if (selected) r.weekdays - day else r.weekdays + day
                    if (days.isNotEmpty()) onChange(r.copy(weekdays = days.sorted()))
                }, label = { Text(TaskFormatter.weekday(day)) })
            }
        }
        RecurrenceType.MONTHLY -> NumberField("毎月", r.monthDay, "日", 1..31) { onChange(r.copy(monthDay = it)) }
        RecurrenceType.INTERVAL -> NumberField("", r.interval, "日ごと", 1..365) { onChange(r.copy(interval = it)) }
        RecurrenceType.DAILY -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EndCondition(r: Recurrence, due: LocalDate, onChange: (Recurrence) -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    val endDate = r.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    Text("終わり", style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(r.endType == RecurrenceEnd.NONE, onClick = { onChange(r.copy(endType = RecurrenceEnd.NONE)) },
            label = { Text("なし") })
        FilterChip(r.endType == RecurrenceEnd.DATE, onClick = {
            onChange(r.copy(endType = RecurrenceEnd.DATE, endDate = r.endDate ?: due.plusMonths(1).toString()))
        }, label = { Text("日付") })
        FilterChip(r.endType == RecurrenceEnd.COUNT, onClick = { onChange(r.copy(endType = RecurrenceEnd.COUNT)) },
            label = { Text("回数") })
    }
    when (r.endType) {
        RecurrenceEnd.DATE -> OutlinedButton(onClick = { pickDate = true }) {
            Text(endDate?.let { TaskFormatter.fullDate(it) + " まで" } ?: "日付を選ぶ")
        }
        RecurrenceEnd.COUNT -> NumberField("全部で", r.endCount, "回", 1..999) { onChange(r.copy(endCount = it)) }
        RecurrenceEnd.NONE -> Unit
    }

    if (pickDate) {
        DatePickerDialog(
            initial = endDate ?: due,
            onDismiss = { pickDate = false },
            onPick = { onChange(r.copy(endDate = it.toString())) },
        )
    }
}

@Composable
private fun NumberField(prefix: String, value: Int, suffix: String, range: IntRange, onChange: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (prefix.isNotEmpty()) Text(prefix)
        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                text = input.filter(Char::isDigit).take(3)
                text.toIntOrNull()?.takeIf { it in range }?.let(onChange)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(90.dp),
        )
        Text(suffix)
    }
}
