package jp.todocolor.core.notify

import jp.todocolor.core.model.AlertStyle
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.NotificationPrefs
import jp.todocolor.core.model.QuietBehavior
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.ReminderFilter
import jp.todocolor.core.model.TaskMeta
import java.time.LocalDateTime

/** Whether, and how, this device shows a reminder that is due now. */
sealed interface Decision {
    data class Show(val style: AlertStyle) : Decision
    data class Defer(val until: LocalDateTime) : Decision
    data object Skip : Decision
}

/**
 * Two layers decide: the reminder's own target (shared, set per reminder) and this device's
 * preferences (local). Both have to allow it.
 */
object NotificationPolicy {

    fun decide(
        reminder: Reminder,
        meta: TaskMeta?,
        device: DeviceType,
        prefs: NotificationPrefs,
        at: LocalDateTime,
    ): Decision {
        if (!reminder.ringsOn(device) || !prefs.enabled) return Decision.Skip
        val passesFilter = when (prefs.filter) {
            ReminderFilter.ALL -> true
            ReminderFilter.FAVORITES -> meta?.favorite == true
            ReminderFilter.DUE_TODAY -> reminder.daysBefore == 0
        }
        if (!passesFilter) return Decision.Skip

        val quiet = prefs.quietHours
        if (quiet != null && quiet.contains(at.toLocalTime())) {
            return when (prefs.quietBehavior) {
                QuietBehavior.DROP -> Decision.Skip
                QuietBehavior.DEFER -> {
                    val end = at.toLocalDate().atTime(quiet.endTime)
                    Decision.Defer(if (end.isAfter(at)) end else end.plusDays(1))
                }
            }
        }
        return Decision.Show(prefs.style)
    }
}
