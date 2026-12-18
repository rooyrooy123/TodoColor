package jp.todocolor.core.notify

import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.ReminderTarget
import jp.todocolor.core.model.TaskMeta
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ReminderPlannerTest {

    @Test
    fun `lists future reminders for this device in time order`() {
        val tasks = listOf(
            CachedTask("a", "l", "A", due = "2026-12-20"),
            CachedTask("b", "l", "B", due = "2026-12-19"),
            CachedTask("c", "l", "C", due = "2026-12-19", completed = true),
            CachedTask("d", "l", "D"),
        )
        val metas = mapOf(
            "a" to TaskMeta("a", "l", reminders = listOf(Reminder(1, 21, 30), Reminder(0, 9, 0, target = ReminderTarget.PHONE))),
            "b" to TaskMeta("b", "l", reminders = listOf(Reminder(1, 8, 0), Reminder(0, 12, 0))),
            "c" to TaskMeta("c", "l", reminders = listOf(Reminder(0, 12, 0))),
            "d" to TaskMeta("d", "l", reminders = listOf(Reminder())),
        )

        val planned = ReminderPlanner.upcoming(tasks, metas, DeviceType.DESKTOP, LocalDateTime.of(2026, 12, 18, 10, 0))

        assertEquals(
            listOf("b" to LocalDateTime.of(2026, 12, 19, 12, 0), "a" to LocalDateTime.of(2026, 12, 19, 21, 30)),
            planned.map { it.task.id to it.at },
        )
    }
}
