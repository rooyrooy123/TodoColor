package jp.todocolor.app.util

import jp.todocolor.app.data.model.CachedTask
import jp.todocolor.app.data.model.Recurrence
import jp.todocolor.app.data.model.RecurrenceEnd
import jp.todocolor.app.data.model.RecurrenceType
import jp.todocolor.app.data.model.Reminder
import jp.todocolor.app.data.model.TaskMeta
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TaskFormatterTest {

    private fun task(due: String? = "2026-12-30") = CachedTask(id = "t", listId = "l", title = "歯医者", due = due)
    private fun meta(block: TaskMeta.() -> TaskMeta = { this }) = TaskMeta(taskId = "t", listId = "l").block()

    @Test
    fun `label without meta`() {
        assertEquals("12/30(水)「歯医者」", TaskFormatter.label(task(), null))
    }

    @Test
    fun `label without due date is the bare title`() {
        assertEquals("★歯医者", TaskFormatter.label(task(due = null), meta { copy(favorite = true) }))
    }

    @Test
    fun `label with time and favorite`() {
        assertEquals("★12/30(水)16:30「歯医者」", TaskFormatter.label(task(), meta { copy(favorite = true, dueTime = "16:30") }))
    }

    @Test
    fun `label for a multi-day task`() {
        assertEquals("12/30(水)〜1/1(金)「歯医者」", TaskFormatter.label(task(), meta { copy(endDate = "2027-01-01") }))
    }

    @Test
    fun `end date not after the start is ignored`() {
        assertEquals("12/30(水)「歯医者」", TaskFormatter.label(task(), meta { copy(endDate = "2026-12-30") }))
    }

    @Test
    fun `reminder shows the actual date once there is a due date`() {
        val reminder = Reminder(daysBefore = 2, hour = 21, minute = 5)
        assertEquals("2日前 21:05", TaskFormatter.reminder(reminder))
        assertEquals("2日前 12/28(月) 21:05", TaskFormatter.reminder(reminder, LocalDate.of(2026, 12, 30)))
    }

    @Test
    fun `automatic reminder is marked`() {
        assertEquals("当日 16:00（時刻の30分前）", TaskFormatter.reminder(Reminder(0, 16, 0, auto = true)))
    }

    @Test
    fun recurrence() {
        val weekly = Recurrence(RecurrenceType.WEEKLY, weekdays = listOf(3, 1), endType = RecurrenceEnd.COUNT, endCount = 5)
        assertEquals("毎週 月・水（5回まで）", TaskFormatter.recurrence(weekly))
        assertEquals("3日ごと", TaskFormatter.recurrence(Recurrence(RecurrenceType.INTERVAL, interval = 3)))
    }
}
