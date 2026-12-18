package jp.todocolor.core.notify

import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.TaskMeta
import java.time.LocalDateTime

data class PlannedReminder(
    val task: CachedTask,
    val index: Int,
    val reminder: Reminder,
    val at: LocalDateTime,
) {
    /** Stable per task and reminder slot; used as alarm request code and notification id. */
    val id: Int get() = "${task.id}#$index".hashCode()
}

object ReminderPlanner {

    /** Reminders of open tasks that fire after [from] and target [device], earliest first. */
    fun upcoming(
        tasks: List<CachedTask>,
        metas: Map<String, TaskMeta>,
        device: DeviceType,
        from: LocalDateTime,
    ): List<PlannedReminder> = tasks.asSequence()
        .filter { !it.completed }
        .flatMap { task ->
            val due = task.dueDate ?: return@flatMap emptySequence()
            val meta = metas[task.id] ?: return@flatMap emptySequence()
            meta.reminders.asSequence().mapIndexedNotNull { index, reminder ->
                val at = due.minusDays(reminder.daysBefore.toLong()).atTime(reminder.hour, reminder.minute)
                PlannedReminder(task, index, reminder, at).takeIf { at.isAfter(from) && reminder.ringsOn(device) }
            }
        }
        .sortedBy { it.at }
        .toList()

    fun title(daysBefore: Int): String = when (daysBefore) {
        0 -> "今日が期限です"
        1 -> "明日が期限です"
        else -> "${daysBefore}日後が期限です"
    }
}
