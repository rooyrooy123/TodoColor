package jp.todocolor.core.model

import kotlinx.serialization.Serializable

/**
 * Per-task data that Google Tasks has no field for. Keyed by task id and shared between devices
 * through Drive; [updatedAt] decides which copy wins when both devices changed it.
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
    val updatedAt: Long = 0,
)
