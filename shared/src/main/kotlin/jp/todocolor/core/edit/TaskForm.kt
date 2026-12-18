package jp.todocolor.core.edit

import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.Recurrence
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.TaskMeta
import jp.todocolor.core.util.TaskFormatter
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * The editable values of a task, as one immutable value. Platform screens hold one of these in
 * state and replace it on each edit, so "what changed" is a comparison of two values.
 */
data class TaskForm(
    val listId: String?,
    val title: String = "",
    val notes: String = "",
    val due: LocalDate? = null,
    val dueTime: LocalTime? = null,
    /** Last day of a multi-day task; [due] is the first. */
    val endDate: LocalDate? = null,
    val reminders: List<Reminder> = listOf(Reminder()),
    val favorite: Boolean = false,
    val recurrence: Recurrence? = null,
) {
    /** Moves the due date; a multi-day task keeps its length. */
    fun withDue(date: LocalDate): TaskForm {
        val shiftedEnd = if (due != null && endDate != null) endDate.plusDays(ChronoUnit.DAYS.between(due, date)) else endDate
        return copy(due = date, endDate = shiftedEnd)
    }

    fun withoutDue(): TaskForm = copy(due = null, endDate = null).withDueTime(null)

    /** Sets the time and replaces the automatic "30 minutes before" reminder to match. */
    fun withDueTime(time: LocalTime?): TaskForm {
        val manual = reminders.filterNot { it.auto }
        return copy(dueTime = time, reminders = if (time == null) manual else manual + Reminder.beforeDueTime(time))
    }

    fun withMultiDay(enabled: Boolean): TaskForm = copy(endDate = if (enabled) due?.plusDays(1) else null)

    /** Values as they are saved: everything that depends on a due date is dropped without one. */
    fun normalized(): TaskForm = copy(
        title = title.trim(),
        notes = notes.trim(),
        dueTime = dueTime.takeIf { due != null },
        endDate = endDate?.takeIf { due != null && it.isAfter(due) },
        reminders = if (due != null) reminders else emptyList(),
        recurrence = recurrence.takeIf { due != null },
    )

    fun toMeta(taskId: String, listId: String, original: TaskMeta?): TaskMeta {
        val form = normalized()
        return TaskMeta(
            taskId = taskId,
            listId = listId,
            favorite = form.favorite,
            reminders = reminders,
            recurrence = form.recurrence,
            // Editing the rule restarts the series from this task.
            nextCreated = original?.nextCreated == true && original.recurrence?.sameRuleAs(form.recurrence) == true,
            dueTime = form.dueTime?.format(TIME),
            endDate = form.endDate?.toString(),
            createdAt = original?.createdAt ?: System.currentTimeMillis(),
        )
    }

    /** "field: before → after" lines describing how [other] differs from this form. */
    fun changesTo(other: TaskForm, listTitle: (String) -> String): List<String> {
        val a = normalized()
        val b = other.normalized()
        val referenceDate = b.due ?: a.due

        fun date(d: LocalDate?) = d?.let(TaskFormatter::fullDate) ?: "なし"
        fun text(s: String) = when {
            s.isEmpty() -> "（空）"
            s.length > 20 -> s.take(20) + "…"
            else -> s
        }
        fun onOff(on: Boolean) = if (on) "オン" else "オフ"
        fun reminders(list: List<Reminder>) =
            list.joinToString("、") { TaskFormatter.reminder(it, referenceDate) }.ifEmpty { "なし" }
        fun recurrence(r: Recurrence?) = r?.let(TaskFormatter::recurrence) ?: "なし"

        return buildList {
            if (a.listId != b.listId) add("リスト：${listTitle(a.listId.orEmpty())} → ${listTitle(b.listId.orEmpty())}")
            if (a.title != b.title) add("タスク名：${text(a.title)} → ${text(b.title)}")
            if (a.notes != b.notes) add("詳細：${text(a.notes)} → ${text(b.notes)}")
            if (a.due != b.due) add("期限：${date(a.due)} → ${date(b.due)}")
            if (a.endDate != b.endDate) add("最終日：${date(a.endDate)} → ${date(b.endDate)}")
            if (a.dueTime != b.dueTime) add("時刻：${a.dueTime?.format(TIME) ?: "なし"} → ${b.dueTime?.format(TIME) ?: "なし"}")
            if (a.reminders != b.reminders) add("事前通知：${reminders(a.reminders)} → ${reminders(b.reminders)}")
            if (a.favorite != b.favorite) add("お気に入り：${onOff(a.favorite)} → ${onOff(b.favorite)}")
            val sameRule = a.recurrence?.sameRuleAs(b.recurrence) ?: (b.recurrence == null)
            if (!sameRule) add("繰り返し：${recurrence(a.recurrence)} → ${recurrence(b.recurrence)}")
        }
    }

    companion object {
        private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        /** The form for an existing task; tasks the app never saw get the default reminder. */
        fun of(task: CachedTask, meta: TaskMeta?) = TaskForm(
            listId = task.listId,
            title = task.title,
            notes = task.notes,
            due = task.dueDate,
            dueTime = meta?.dueTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
            endDate = task.lastDate(meta),
            reminders = meta?.reminders ?: listOf(Reminder()),
            favorite = meta?.favorite ?: false,
            recurrence = meta?.recurrence,
        )
    }
}
