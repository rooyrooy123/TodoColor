package jp.todocolor.core.model

import kotlinx.serialization.Serializable
import java.time.LocalTime

@Serializable
enum class AlertStyle {
    SOUND,
    SILENT,

    /** Goes straight to the notification list without popping up. */
    LIST_ONLY,
}

@Serializable
enum class ReminderFilter { ALL, FAVORITES, DUE_TODAY }

@Serializable
enum class QuietBehavior {
    DROP,

    /** Shown together once quiet hours end. */
    DEFER,
}

@Serializable
data class QuietHours(val start: String = "23:00", val end: String = "08:00") {
    val startTime: LocalTime get() = LocalTime.parse(start)
    val endTime: LocalTime get() = LocalTime.parse(end)

    /** Handles ranges that cross midnight, such as 23:00–08:00. */
    fun contains(time: LocalTime): Boolean {
        val s = startTime
        val e = endTime
        return if (s <= e) time >= s && time < e else time >= s || time < e
    }
}

/** How this device presents reminders. Per device; never synced. */
@Serializable
data class NotificationPrefs(
    val enabled: Boolean = true,
    val style: AlertStyle = AlertStyle.SOUND,
    val filter: ReminderFilter = ReminderFilter.ALL,
    val quietHours: QuietHours? = null,
    val quietBehavior: QuietBehavior = QuietBehavior.DROP,
) {
    companion object {
        fun defaultsFor(type: DeviceType) = when (type) {
            DeviceType.ANDROID -> NotificationPrefs()
            DeviceType.DESKTOP -> NotificationPrefs(
                style = AlertStyle.SILENT,
                quietHours = QuietHours(),
                quietBehavior = QuietBehavior.DEFER,
            )
        }
    }
}
