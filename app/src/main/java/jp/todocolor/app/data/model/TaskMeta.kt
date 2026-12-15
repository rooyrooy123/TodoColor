package jp.todocolor.app.data.model

import kotlinx.serialization.Serializable

/**
 * Per-task data that Google Tasks has no field for. Keyed by task id and backed up to Drive.
 */
@Serializable
data class TaskMeta(
    val taskId: String,
    val listId: String,
    val favorite: Boolean = false,
    val reminders: List<Reminder> = emptyList(),
    val recurrence: Recurrence? = null,
    /** Whether the next occurrence has already been created. */
    val nextCreated: Boolean = false,
    /** "HH:mm". Google Tasks drops the time part of `due`. */
    val dueTime: String? = null,
    /** Last day (yyyy-MM-dd) of a multi-day task; the task's due date is the first day. */
    val endDate: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
