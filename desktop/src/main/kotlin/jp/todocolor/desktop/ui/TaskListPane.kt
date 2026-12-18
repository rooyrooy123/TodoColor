package jp.todocolor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.TaskMeta
import jp.todocolor.core.model.WIDGET_ALL_LISTS
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.util.TaskFormatter
import jp.todocolor.core.util.taskOrder
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Tasks that share a due date, shown under one day numeral. */
private data class DayGroup(val date: LocalDate?, val tasks: List<CachedTask>)

@Composable
fun TaskListPane(
    tasks: List<CachedTask>,
    metas: Map<String, TaskMeta>,
    selection: String,
    onAdd: () -> Unit,
    onOpen: (CachedTask) -> Unit,
    onToggle: (CachedTask) -> Unit,
) {
    val showAll = selection == WIDGET_ALL_LISTS
    val accentHex = if (showAll) null else AppStore.listColor(selection)
    var query by remember { mutableStateOf("") }
    var showCompleted by remember(selection) { mutableStateOf(false) }

    val visible = tasks.filter { (showAll || it.listId == selection) && it.title.isNotBlank() }
        .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.notes.contains(query, ignoreCase = true) }
    val open = visible.filterNot { it.completed }.sortedWith(taskOrder(metas))
    val completed = visible.filter { it.completed && !it.hidden }.sortedByDescending { it.due.orEmpty() }
    val groups = open.groupBy { it.dueDate }.map { (date, items) -> DayGroup(date, items) }
    val today = LocalDate.now()

    Column(Modifier.fillMaxSize().background(Palette.surface)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 32.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (showAll) "すべて" else AppStore.listTitle(selection), style = Type.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("未完了 ${open.size}件", Modifier.padding(top = 2.dp), style = Type.caption)
            }
            SearchField(query, { query = it })
            Spacer(Modifier.width(12.dp))
            val buttonHex = accentHex ?: DEFAULT_INK_HEX
            Button(
                onClick = onAdd,
                colors = ButtonDefaults.buttonColors(containerColor = listColor(buttonHex), contentColor = onListColor(buttonHex)),
                shape = RoundedCornerShape(8.dp),
            ) { Text("タスクを追加", style = Type.small.copy(fontWeight = FontWeight.Bold)) }
        }
        // The list's color runs under the header; "all" stays neutral.
        Box(Modifier.fillMaxWidth().height(2.dp).background(accentHex?.let(::listColor) ?: Palette.rule))

        if (open.isEmpty() && completed.isEmpty()) {
            EmptyState(if (query.isBlank()) "未完了のタスクはありません" else "「$query」に当てはまるタスクはありません", onAdd, query.isBlank())
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
            var previousMonth: Int? = null
            groups.forEachIndexed { index, group ->
                val showMonth = group.date != null && group.date.monthValue != previousMonth
                previousMonth = group.date?.monthValue ?: previousMonth
                item(key = "day-${group.date}") {
                    DayBlock(group, today, showMonth, first = index == 0, metas, accentHex, showAll, onOpen, onToggle)
                }
            }
            if (completed.isNotEmpty()) {
                item(key = "completed-toggle") {
                    Row(
                        Modifier.fillMaxWidth().clickable { showCompleted = !showCompleted }.padding(start = 32.dp, top = 20.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("完了済み ${completed.size}件", style = Type.small.copy(color = Palette.pencil, fontWeight = FontWeight.Bold))
                        Icon(if (showCompleted) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Palette.pencil)
                    }
                }
                if (showCompleted) {
                    items(completed, key = { "done-" + it.id }) { task ->
                        TaskRow(task, metas[task.id], checked = true, accentHex, showAll, Modifier.padding(start = 108.dp), onOpen, onToggle)
                    }
                }
            }
        }
    }
}

private const val DEFAULT_INK_HEX = "#1E2733"

@Composable
private fun DayBlock(
    group: DayGroup,
    today: LocalDate,
    showMonth: Boolean,
    first: Boolean,
    metas: Map<String, TaskMeta>,
    accentHex: String?,
    showAll: Boolean,
    onOpen: (CachedTask) -> Unit,
    onToggle: (CachedTask) -> Unit,
) {
    Column {
        if (!first) Box(Modifier.fillMaxWidth().padding(start = 32.dp).height(1.dp).background(Palette.rule))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
            DayGutter(group.date, today, showMonth, accentHex)
            Column(Modifier.weight(1f)) {
                group.tasks.forEach { task ->
                    TaskRow(task, metas[task.id], checked = false, accentHex, showAll, Modifier, onOpen, onToggle)
                }
            }
        }
    }
}

/** The desk-calendar column: a large day number, its weekday, and the month when it changes. */
@Composable
private fun DayGutter(date: LocalDate?, today: LocalDate, showMonth: Boolean, accentHex: String?) {
    Column(Modifier.width(108.dp).padding(start = 32.dp, top = 2.dp)) {
        if (date == null) {
            Text("期限なし", style = Type.small.copy(color = Palette.pencil, fontWeight = FontWeight.Bold))
            return@Column
        }
        val color = when {
            date.isBefore(today) -> Palette.overdue
            date == today -> accentHex?.let(::listColor) ?: Palette.ink
            else -> Palette.ink
        }
        if (showMonth || date.year != today.year) {
            Text(if (date.year != today.year) "${date.year}年${date.monthValue}月" else "${date.monthValue}月", style = Type.caption)
        }
        Text(date.dayOfMonth.toString(), Modifier.padding(bottom = 2.dp), style = Type.dayNumeral.copy(color = color))
        val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.JAPANESE)
        val label = when {
            date == today -> "今日"
            date == today.plusDays(1) -> "明日"
            date.isBefore(today) -> "期限切れ"
            else -> null
        }
        val captionColor = if (date.isBefore(today)) Palette.overdue else Palette.pencil
        Text(weekday + "曜", style = Type.caption.copy(color = captionColor))
        label?.let { Text(it, style = Type.caption.copy(color = captionColor, fontWeight = FontWeight.Bold)) }
    }
}

@Composable
private fun TaskRow(
    task: CachedTask,
    meta: TaskMeta?,
    checked: Boolean,
    accentHex: String?,
    showAll: Boolean,
    modifier: Modifier,
    onOpen: (CachedTask) -> Unit,
    onToggle: (CachedTask) -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val boxHex = if (showAll || accentHex == null) AppStore.listColor(task.listId) else accentHex

    Row(
        modifier
            .fillMaxWidth()
            .padding(end = 16.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (hovered) Palette.wash else Color.Transparent)
            .hoverable(hover)
            .clickable { onOpen(task) }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CheckSquare(checked, boxHex) { onToggle(task) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                meta?.dueTime?.let { Text(it, style = Type.figure.copy(color = Palette.ink, fontWeight = FontWeight.SemiBold)) }
                Text(
                    (if (meta?.favorite == true) "★ " else "") + task.title,
                    Modifier.weight(1f, fill = false),
                    style = Type.body.copy(
                        color = if (checked) Palette.pencil else Palette.ink,
                        textDecoration = if (checked) TextDecoration.LineThrough else null,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                task.lastDate(meta)?.let { Text("〜" + TaskFormatter.shortDate(it), style = Type.smallFigure.copy(color = Palette.pencil)) }
            }
            if (!checked && task.notes.isNotBlank()) {
                Text(task.notes.lineSequence().first(), style = Type.small.copy(color = Palette.pencil), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!checked) {
            if (task.due != null && !meta?.reminders.isNullOrEmpty()) {
                Icon(Icons.Outlined.NotificationsNone, "事前通知あり", Modifier.size(16.dp).padding(top = 3.dp), tint = Palette.pencil)
            }
            if (meta?.recurrence != null) Icon(Icons.Outlined.Repeat, "繰り返しあり", Modifier.size(16.dp).padding(top = 3.dp), tint = Palette.pencil)
        }
    }
}

@Composable
fun CheckSquare(checked: Boolean, hex: String, onClick: () -> Unit) {
    val color = listColor(hex)
    Box(
        Modifier
            .padding(top = 2.dp)
            .size(18.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (checked) color else Color.Transparent)
            .border(2.dp, color, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Filled.Check, "完了", Modifier.size(14.dp), tint = onListColor(hex))
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.width(220.dp).height(36.dp).clip(RoundedCornerShape(8.dp)).background(Palette.paper).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), tint = Palette.pencil)
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("タスクを探す", style = Type.small.copy(color = Palette.pencil))
            BasicTextField(value, onChange, singleLine = true, textStyle = Type.small.copy(color = Palette.ink), cursorBrush = SolidColor(Palette.ink))
        }
    }
}

@Composable
private fun EmptyState(message: String, onAdd: () -> Unit, offerAdd: Boolean) {
    Column(Modifier.fillMaxWidth().padding(start = 32.dp, top = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(message, style = Type.body.copy(color = Palette.pencil))
        if (offerAdd) {
            Text(
                "タスクを追加",
                Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onAdd).padding(vertical = 4.dp),
                style = Type.body.copy(fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
            )
        }
    }
}

