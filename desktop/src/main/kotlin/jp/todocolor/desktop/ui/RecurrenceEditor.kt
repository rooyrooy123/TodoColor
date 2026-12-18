package jp.todocolor.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import jp.todocolor.core.model.Recurrence
import jp.todocolor.core.model.RecurrenceEnd
import jp.todocolor.core.model.RecurrenceType
import jp.todocolor.core.util.TaskFormatter
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurrenceEditor(recurrence: Recurrence?, due: LocalDate?, onChange: (Recurrence?) -> Unit) {
    if (due == null) {
        Text("期限を決めると使えます", style = Type.caption)
        return
    }
    val base = recurrence ?: Recurrence()
    var pickEnd by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("なし", recurrence == null) { onChange(null) }
            Chip("毎日", recurrence?.type == RecurrenceType.DAILY) { onChange(base.copy(type = RecurrenceType.DAILY)) }
            Chip("毎週", recurrence?.type == RecurrenceType.WEEKLY) {
                onChange(base.copy(type = RecurrenceType.WEEKLY, weekdays = recurrence?.weekdays?.ifEmpty { null } ?: listOf(due.dayOfWeek.value)))
            }
            Chip("毎月", recurrence?.type == RecurrenceType.MONTHLY) { onChange(base.copy(type = RecurrenceType.MONTHLY, monthDay = due.dayOfMonth)) }
            Chip("◯日ごと", recurrence?.type == RecurrenceType.INTERVAL) { onChange(base.copy(type = RecurrenceType.INTERVAL)) }
        }
        val r = recurrence ?: return@Column

        when (r.type) {
            RecurrenceType.WEEKLY -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (day in 1..7) {
                    val on = day in r.weekdays
                    Chip(TaskFormatter.weekday(day), on) {
                        val days = if (on) r.weekdays - day else r.weekdays + day
                        if (days.isNotEmpty()) onChange(r.copy(weekdays = days.sorted()))
                    }
                }
            }
            RecurrenceType.MONTHLY -> NumberRow("毎月", r.monthDay, "日", 1..31) { onChange(r.copy(monthDay = it)) }
            RecurrenceType.INTERVAL -> NumberRow("", r.interval, "日ごと", 1..365) { onChange(r.copy(interval = it)) }
            RecurrenceType.DAILY -> Unit
        }

        Text("終わり", style = Type.small.copy(color = Palette.pencil))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("なし", r.endType == RecurrenceEnd.NONE) { onChange(r.copy(endType = RecurrenceEnd.NONE)) }
            Chip("日付", r.endType == RecurrenceEnd.DATE) {
                onChange(r.copy(endType = RecurrenceEnd.DATE, endDate = r.endDate ?: due.plusMonths(1).toString()))
            }
            Chip("回数", r.endType == RecurrenceEnd.COUNT) { onChange(r.copy(endType = RecurrenceEnd.COUNT)) }
        }
        val endDate = r.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        when (r.endType) {
            RecurrenceEnd.DATE -> ValueButton(endDate?.let { TaskFormatter.fullDate(it) + " まで" } ?: "日付を選ぶ", { pickEnd = true })
            RecurrenceEnd.COUNT -> NumberRow("全部で", r.endCount, "回", 1..999) { onChange(r.copy(endCount = it)) }
            RecurrenceEnd.NONE -> Unit
        }
        Text(TaskFormatter.recurrence(r), style = Type.caption)

        if (pickEnd) DateDialog(endDate ?: due, { pickEnd = false }, { onChange(r.copy(endDate = it.toString())) })
    }
}

@Composable
private fun NumberRow(prefix: String, value: Int, suffix: String, range: IntRange, onChange: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (prefix.isNotEmpty()) Text(prefix, style = Type.body)
        Column(Modifier.width(80.dp)) {
            TextBox(text, { input ->
                text = input.filter(Char::isDigit).take(3)
                text.toIntOrNull()?.takeIf { it in range }?.let(onChange)
            }, "")
        }
        Text(suffix, style = Type.body)
    }
}
