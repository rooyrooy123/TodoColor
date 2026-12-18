package jp.todocolor.core.edit

import jp.todocolor.core.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TaskFormTest {

    private val form = TaskForm(listId = "L", title = "合宿", due = LocalDate.of(2026, 12, 20))

    @Test
    fun `moving the first day keeps the length`() {
        val moved = form.withMultiDay(true).withDue(LocalDate.of(2026, 12, 25))
        assertEquals(LocalDate.of(2026, 12, 26), moved.endDate)
    }

    @Test
    fun `due time replaces the automatic reminder`() {
        val at16 = form.withDueTime(LocalTime.of(16, 30))
        val at9 = at16.withDueTime(LocalTime.of(9, 0))
        assertEquals(listOf(Reminder(), Reminder(0, 8, 30, auto = true)), at9.reminders)
        assertEquals(listOf(Reminder()), at9.withDueTime(null).reminders)
    }

    @Test
    fun `changes ignore fields that need a due date when there is none`() {
        val noDue = TaskForm(listId = "L", title = "a")
        assertEquals(emptyList<String>(), noDue.changesTo(noDue.copy(favorite = false, title = " a "), { it }))
        assertEquals(listOf("タスク名：a → b"), noDue.changesTo(noDue.copy(title = "b"), { it }))
    }
}
