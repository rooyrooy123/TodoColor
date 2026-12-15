package jp.todocolor.app.sync

import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.remote.GoogleApis
import jp.todocolor.app.data.remote.toCachedTask
import jp.todocolor.app.data.remote.toTasksDue
import jp.todocolor.app.domain.RecurrenceRules
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Google Tasks' own repeat setting isn't exposed by the API, so occurrences are created here.
 * The next one is created when it's due (see [RecurrenceRules.creationDate]), not on completion,
 * so a skipped occurrence doesn't stall the series.
 */
internal object RecurrenceProcessor {
    /** Upper bound per series per pass, in case the device was offline for a long time. */
    private const val MAX_CATCH_UP = 60

    suspend fun createDueOccurrences(api: GoogleApis, today: LocalDate = LocalDate.now()) {
        val pending = AppStore.settings.value.metas.values.filter { it.recurrence != null && !it.nextCreated }
        for (first in pending) {
            var meta = first
            var task = AppStore.cache.value.tasks.firstOrNull { it.id == meta.taskId } ?: continue
            for (step in 1..MAX_CATCH_UP) {
                val rule = meta.recurrence ?: break
                val due = task.dueDate ?: break
                val next = RecurrenceRules.nextDue(rule, due)
                if (next == null) {
                    AppStore.putMeta(meta.copy(nextCreated = true))
                    break
                }
                if (today.isBefore(RecurrenceRules.creationDate(due, next, meta.reminders))) break

                val body = JSONObject().put("title", task.title).put("due", next.toTasksDue())
                if (task.notes.isNotEmpty()) body.put("notes", task.notes)
                val created = api.tasks.insert(task.listId, body).toCachedTask(task.listId)

                val shift = ChronoUnit.DAYS.between(due, next)
                val nextMeta = meta.copy(
                    taskId = created.id,
                    recurrence = rule.copy(index = rule.index + 1),
                    nextCreated = false,
                    endDate = meta.endDate?.let { LocalDate.parse(it).plusDays(shift).toString() },
                    createdAt = System.currentTimeMillis(),
                )
                AppStore.updateSettings {
                    it.copy(metas = it.metas + (meta.taskId to meta.copy(nextCreated = true)) + (created.id to nextMeta))
                }
                AppStore.updateCache { it.copy(tasks = it.tasks + created) }
                meta = nextMeta
                task = created
            }
        }
    }
}
