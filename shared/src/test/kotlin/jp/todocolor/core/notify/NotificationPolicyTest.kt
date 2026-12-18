package jp.todocolor.core.notify

import jp.todocolor.core.model.AlertStyle
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.NotificationPrefs
import jp.todocolor.core.model.QuietBehavior
import jp.todocolor.core.model.QuietHours
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.ReminderFilter
import jp.todocolor.core.model.ReminderTarget
import jp.todocolor.core.model.TaskMeta
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class NotificationPolicyTest {

    private val evening = LocalDateTime.of(2026, 12, 18, 21, 30)
    private val meta = TaskMeta("t", "l")

    private fun decide(
        reminder: Reminder = Reminder(),
        prefs: NotificationPrefs = NotificationPrefs(),
        device: DeviceType = DeviceType.DESKTOP,
        at: LocalDateTime = evening,
        taskMeta: TaskMeta = meta,
    ) = NotificationPolicy.decide(reminder, taskMeta, device, prefs, at)

    @Test
    fun `reminder target limits the devices`() {
        val phoneOnly = Reminder(target = ReminderTarget.PHONE)
        assertEquals(Decision.Skip, decide(phoneOnly, device = DeviceType.DESKTOP))
        assertEquals(Decision.Show(AlertStyle.SOUND), decide(phoneOnly, device = DeviceType.ANDROID))
    }

    @Test
    fun `disabled device shows nothing`() {
        assertEquals(Decision.Skip, decide(prefs = NotificationPrefs(enabled = false)))
    }

    @Test
    fun filters() {
        assertEquals(Decision.Skip, decide(prefs = NotificationPrefs(filter = ReminderFilter.FAVORITES)))
        assertEquals(
            Decision.Show(AlertStyle.SOUND),
            decide(prefs = NotificationPrefs(filter = ReminderFilter.FAVORITES), taskMeta = meta.copy(favorite = true)),
        )
        assertEquals(Decision.Skip, decide(prefs = NotificationPrefs(filter = ReminderFilter.DUE_TODAY)))
        assertEquals(
            Decision.Show(AlertStyle.SOUND),
            decide(Reminder(daysBefore = 0), NotificationPrefs(filter = ReminderFilter.DUE_TODAY)),
        )
    }

    @Test
    fun `quiet hours across midnight defer to the morning`() {
        val prefs = NotificationPrefs(quietHours = QuietHours("23:00", "08:00"), quietBehavior = QuietBehavior.DEFER)
        val late = LocalDateTime.of(2026, 12, 18, 23, 30)
        val early = LocalDateTime.of(2026, 12, 19, 6, 0)
        assertEquals(Decision.Defer(LocalDateTime.of(2026, 12, 19, 8, 0)), decide(prefs = prefs, at = late))
        assertEquals(Decision.Defer(LocalDateTime.of(2026, 12, 19, 8, 0)), decide(prefs = prefs, at = early))
        assertEquals(Decision.Show(AlertStyle.SOUND), decide(prefs = prefs, at = evening))
    }

    @Test
    fun `quiet hours can drop instead`() {
        val prefs = NotificationPrefs(quietHours = QuietHours("21:00", "22:00"))
        assertEquals(Decision.Skip, decide(prefs = prefs))
    }
}
