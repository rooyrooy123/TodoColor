package jp.todocolor.app.data.remote

import jp.todocolor.app.data.model.CachedTask
import org.json.JSONObject
import java.time.LocalDate

fun JSONObject.toCachedTask(listId: String) = CachedTask(
    id = getString("id"),
    listId = listId,
    title = optString("title"),
    notes = optString("notes"),
    due = optString("due").takeIf { it.length >= 10 }?.substring(0, 10),
    completed = optString("status") == "completed",
    position = optString("position"),
    hidden = optBoolean("hidden"),
)

/** Google Tasks stores only the date; the time part is always midnight UTC. */
fun LocalDate.toTasksDue(): String = "${this}T00:00:00.000Z"
