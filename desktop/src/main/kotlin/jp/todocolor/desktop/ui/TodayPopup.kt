package jp.todocolor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.util.taskOrder
import jp.todocolor.desktop.AppController
import java.time.LocalDate

/** What the tray icon opens: today's and overdue tasks, tickable in place. */
@Composable
fun TodayPopup(app: AppController) {
    val cache by AppStore.cache.collectAsStateWithLifecycle()
    val settings by AppStore.settings.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val tasks = cache.tasks
        .filter { !it.completed && it.title.isNotBlank() && it.dueDate?.isAfter(today) == false }
        .sortedWith(taskOrder(settings.metas))

    Column(
        Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(12.dp)).background(Palette.surface)
            .border(1.dp, Palette.rule, RoundedCornerShape(12.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(today.dayOfMonth.toString(), style = Type.dayNumeral.copy(color = Palette.ink))
            Text("今日まで ${tasks.size}件", Modifier.padding(bottom = 4.dp), style = Type.small.copy(color = Palette.pencil))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tasks.isEmpty()) Text("今日までのタスクはありません", style = Type.body.copy(color = Palette.pencil))
            tasks.forEach { task ->
                val meta = settings.metas[task.id]
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CheckSquare(false, AppStore.listColor(task.listId)) { app.setCompleted(task, true) }
                    Text(
                        listOfNotNull(meta?.dueTime, task.title).joinToString(" "),
                        Modifier.weight(1f).clickable { app.open(task.id); app.todayVisible = false },
                        style = Type.body.copy(color = if (task.dueDate?.isBefore(today) == true) Palette.overdue else Palette.ink),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            "TodoColor を開く",
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { app.mainWindowVisible = true; app.todayVisible = false }.padding(vertical = 4.dp),
            style = Type.small.copy(fontWeight = FontWeight.Bold),
        )
    }
}
