package jp.todocolor.core.model

import kotlinx.serialization.Serializable
import java.time.LocalTime

/** Which devices ring for a reminder. */
@Serializable
enum class ReminderTarget { BOTH, PHONE, DESKTOP }

/** Fires [daysBefore] days before the due date at [hour]:[minute]. */
@Serializable
data class Reminder(
    val daysBefore: Int = 1,
    val hour: Int = 21,
    val minute: Int = 30,
    /** Added automatically from the task's due time; replaced whenever that time changes. */
    val auto: Boolean = false,
    val target: ReminderTarget = ReminderTarget.BOTH,
) {
    fun ringsOn(type: DeviceType): Boolean = when (target) {
        ReminderTarget.BOTH -> true
        ReminderTarget.PHONE -> type == DeviceType.ANDROID
        ReminderTarget.DESKTOP -> type == DeviceType.DESKTOP
    }

    companion object {
        private const val LEAD_MINUTES = 30L

        /** The reminder that goes with a due time: 30 minutes earlier, rolling back to the previous day if needed. */
        fun beforeDueTime(time: LocalTime): Reminder {
            val at = time.minusMinutes(LEAD_MINUTES)
            val daysBefore = if (at.isAfter(time)) 1 else 0
            return Reminder(daysBefore, at.hour, at.minute, auto = true)
        }
    }
}
