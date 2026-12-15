package jp.todocolor.app.sync

import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.CachedTask
import jp.todocolor.app.data.remote.CalendarApi
import jp.todocolor.app.data.remote.GoogleApis
import jp.todocolor.app.util.ColorUtils
import jp.todocolor.app.util.strikethrough
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.TimeZone

/**
 * Mirrors tasks with a due date into two calendars per list: one for open tasks in the list's color
 * and one for completed tasks in a lighter shade with struck-through titles.
 *
 * Calendars are recognized by their description (`todocolor:<listId>:<kind>`) rather than by name,
 * so the user can rename lists freely. Events carry the task id in a private extended property.
 */
internal object CalendarSync {
    private const val DESCRIPTION_PREFIX = "todocolor:"
    private const val TASK_ID_PROPERTY = "todocolorTask"

    suspend fun sync(api: GoogleApis) {
        val owned = api.calendar.calendarList()
            .filter { it.optString("description").startsWith(DESCRIPTION_PREFIX) }
            .toMutableList()
        val calendars = CalendarResolver(api.calendar, owned)

        for (list in AppStore.cache.value.lists) {
            val color = AppStore.listColor(list.id)
            val open = calendars.ensure(list.id, "active", "ToDo・${list.title}", color)
            val done = calendars.ensure(list.id, "done", "ToDo・${list.title}（完了）", ColorUtils.lighten(color))
            syncEvents(api.calendar, list.id, open, done)
        }
        // Whatever is left belongs to lists that were deleted.
        for (calendar in owned) runCatching { api.calendar.deleteCalendar(calendar.getString("id")) }
    }

    private class CalendarResolver(private val api: CalendarApi, private val remaining: MutableList<JSONObject>) {
        private val timeZone = TimeZone.getDefault().id

        suspend fun ensure(listId: String, kind: String, summary: String, color: String): String {
            val description = "$DESCRIPTION_PREFIX$listId:$kind"
            val matches = remaining.filter { it.optString("description") == description }
            remaining.removeAll(matches)
            matches.drop(1).forEach { runCatching { api.deleteCalendar(it.getString("id")) } }

            val existing = matches.firstOrNull()
            val id = existing?.getString("id") ?: api.createCalendar(summary, description, timeZone)
            if (existing != null && existing.optString("summary") != summary) api.renameCalendar(id, summary)
            if (!existing?.optString("backgroundColor").equals(color, ignoreCase = true)) {
                api.setColor(id, color, ColorUtils.foreground(color))
            }
            return id
        }
    }

    private class Event(val calendarId: String, val json: JSONObject) {
        val id: String get() = json.getString("id")
    }

    private suspend fun syncEvents(api: CalendarApi, listId: String, openCalendar: String, doneCalendar: String) {
        val byTask = mutableMapOf<String, MutableList<Event>>()
        for (calendarId in listOf(openCalendar, doneCalendar)) {
            for (json in api.events(calendarId)) {
                val taskId = json.optJSONObject("extendedProperties")?.optJSONObject("private")
                    ?.optString(TASK_ID_PROPERTY)?.ifEmpty { null } ?: continue
                byTask.getOrPut(taskId) { mutableListOf() } += Event(calendarId, json)
            }
        }

        val tasks = AppStore.cache.value.tasks.filter { it.listId == listId }
        for (task in tasks) {
            val first = task.dueDate ?: continue
            val last = task.lastDate(AppStore.meta(task.id)) ?: first
            val target = if (task.completed) doneCalendar else openCalendar
            val summary = if (task.completed) task.title.strikethrough() else task.title

            val events = byTask.remove(task.id)
            if (events.isNullOrEmpty()) {
                api.insertEvent(target, eventBody(task, summary, first, last, isNew = true))
                continue
            }
            val event = events.first()
            events.drop(1).forEach { api.deleteEvent(it.calendarId, it.id) }
            if (event.calendarId != target) api.moveEvent(event.calendarId, event.id, target)

            val changed = event.json.optString("summary") != summary ||
                event.json.optJSONObject("start")?.optString("date") != first.toString() ||
                event.json.optJSONObject("end")?.optString("date") != last.plusDays(1).toString() ||
                event.json.optString("description") != task.notes
            if (changed) api.patchEvent(target, event.id, eventBody(task, summary, first, last, isNew = false))
        }

        // Tasks that were deleted, moved to another list, or lost their due date.
        byTask.values.flatten().forEach { api.deleteEvent(it.calendarId, it.id) }
    }

    /** All-day event; `end` is exclusive. */
    private fun eventBody(task: CachedTask, summary: String, first: LocalDate, last: LocalDate, isNew: Boolean) =
        JSONObject()
            .put("summary", summary)
            .put("description", task.notes)
            .put("start", JSONObject().put("date", first.toString()))
            .put("end", JSONObject().put("date", last.plusDays(1).toString()))
            .apply {
                if (isNew) {
                    // Show as free and don't duplicate the app's own reminders.
                    put("transparency", "transparent")
                    put("reminders", JSONObject().put("useDefault", false).put("overrides", JSONArray()))
                    put("extendedProperties", JSONObject().put("private", JSONObject().put(TASK_ID_PROPERTY, task.id)))
                }
            }
}
