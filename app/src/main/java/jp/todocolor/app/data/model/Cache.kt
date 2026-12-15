package jp.todocolor.app.data.model

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class CachedList(val id: String, val title: String)

@Serializable
data class CachedTask(
    val id: String,
    val listId: String,
    val title: String,
    val notes: String = "",
    /** yyyy-MM-dd */
    val due: String? = null,
    val completed: Boolean = false,
    val position: String = "",
    val hidden: Boolean = false,
) {
    val dueDate: LocalDate? get() = due?.toLocalDateOrNull()

    /** Last day of a multi-day task, or null for a single-day one. */
    fun lastDate(meta: TaskMeta?): LocalDate? {
        val start = dueDate ?: return null
        return meta?.endDate?.toLocalDateOrNull()?.takeIf { it.isAfter(start) }
    }

    fun isOverdue(meta: TaskMeta?, today: LocalDate = LocalDate.now()): Boolean =
        (lastDate(meta) ?: dueDate)?.isBefore(today) == true
}

/** Local copy of Google Tasks. */
@Serializable
data class Cache(
    val lists: List<CachedList> = emptyList(),
    val tasks: List<CachedTask> = emptyList(),
)

internal fun String.toLocalDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()
