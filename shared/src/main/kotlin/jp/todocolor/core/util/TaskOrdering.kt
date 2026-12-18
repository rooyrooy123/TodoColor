package jp.todocolor.core.util

import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.TaskMeta

/** Nearest due date (and time) first; tasks without a due date go last. */
fun taskOrder(metas: Map<String, TaskMeta>): Comparator<CachedTask> = compareBy(
    { it.due == null },
    { it.due.orEmpty() },
    { metas[it.id]?.dueTime ?: "99:99" },
    { it.position },
)
