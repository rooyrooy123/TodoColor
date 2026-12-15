package jp.todocolor.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ModelTest {

    @Test
    fun `reminder before due time`() {
        assertEquals(Reminder(0, 16, 0, auto = true), Reminder.beforeDueTime(LocalTime.of(16, 30)))
    }

    @Test
    fun `reminder before an early due time falls on the previous day`() {
        assertEquals(Reminder(1, 23, 50, auto = true), Reminder.beforeDueTime(LocalTime.of(0, 20)))
    }

    @Test
    fun `multi-day task is overdue only after its last day`() {
        val task = CachedTask(id = "t", listId = "l", title = "合宿", due = "2026-12-20")
        val meta = TaskMeta(taskId = "t", listId = "l", endDate = "2026-12-22")
        assertFalse(task.isOverdue(meta, today = LocalDate.of(2026, 12, 22)))
        assertTrue(task.isOverdue(meta, today = LocalDate.of(2026, 12, 23)))
        assertTrue(task.isOverdue(null, today = LocalDate.of(2026, 12, 21)))
    }

    @Test
    fun `same rule ignores the occurrence index`() {
        val rule = Recurrence(RecurrenceType.DAILY, index = 1)
        assertTrue(rule.sameRuleAs(rule.copy(index = 4)))
        assertFalse(rule.sameRuleAs(rule.copy(type = RecurrenceType.WEEKLY)))
        assertFalse(rule.sameRuleAs(null))
    }
}
