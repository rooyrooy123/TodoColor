package jp.todocolor.app.data.repository

import android.content.Context
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.CachedList
import jp.todocolor.app.data.model.CachedTask
import jp.todocolor.app.data.model.TaskMeta
import jp.todocolor.app.data.remote.GoogleAuth
import jp.todocolor.app.data.remote.HttpException
import jp.todocolor.app.data.remote.toCachedTask
import jp.todocolor.app.data.remote.toTasksDue
import org.json.JSONObject
import java.time.LocalDate

/** What the edit screen saves. [meta] is written under whatever id the saved task ends up with. */
data class TaskDraft(
    val listId: String,
    val title: String,
    val notes: String,
    val due: LocalDate?,
    val meta: TaskMeta,
)

/**
 * Writes go to Google first and then into the local cache, so the UI and widget update right away
 * instead of waiting for the next sync.
 */
class TaskRepository(private val context: Context) {

    suspend fun save(draft: TaskDraft, existing: CachedTask?): CachedTask {
        val body = JSONObject()
            .put("title", draft.title)
            .put("notes", draft.notes)
            .put("due", draft.due?.toTasksDue() ?: JSONObject.NULL)

        val saved = GoogleAuth.withApis(context) { api ->
            when {
                existing == null -> api.tasks.insert(draft.listId, body)
                existing.listId == draft.listId -> api.tasks.patch(draft.listId, existing.id, body)
                else -> {
                    api.tasks.patch(existing.listId, existing.id, body)
                    try {
                        api.tasks.move(existing.listId, existing.id, draft.listId)
                    } catch (e: HttpException) {
                        // Older accounts can reject cross-list moves; recreate the task instead.
                        if (existing.completed) body.put("status", "completed")
                        api.tasks.insert(draft.listId, body).also { api.tasks.delete(existing.listId, existing.id) }
                    }
                }
            }
        }.toCachedTask(draft.listId)

        AppStore.updateSettings { s ->
            val metas = if (existing != null) s.metas - existing.id else s.metas
            s.copy(metas = metas + (saved.id to draft.meta.copy(taskId = saved.id, listId = saved.listId)))
        }
        AppStore.updateCache { c -> c.copy(tasks = c.tasks.filter { it.id != saved.id && it.id != existing?.id } + saved) }
        return saved
    }

    suspend fun delete(task: CachedTask) {
        GoogleAuth.withApis(context) { it.tasks.delete(task.listId, task.id) }
        AppStore.updateSettings { it.copy(metas = it.metas - task.id) }
        AppStore.updateCache { c -> c.copy(tasks = c.tasks.filter { it.id != task.id }) }
    }

    suspend fun sendCompleted(listId: String, taskId: String, completed: Boolean) {
        val body = if (completed) {
            JSONObject().put("status", "completed")
        } else {
            JSONObject().put("status", "needsAction").put("completed", JSONObject.NULL)
        }
        GoogleAuth.withApis(context) { it.tasks.patch(listId, taskId, body) }
    }

    suspend fun addList(title: String) {
        val created = GoogleAuth.withApis(context) { it.tasks.insertList(title) }
        val list = CachedList(created.getString("id"), created.optString("title", title))
        AppStore.updateCache { it.copy(lists = it.lists + list) }
    }

    suspend fun renameList(listId: String, title: String) {
        GoogleAuth.withApis(context) { it.tasks.renameList(listId, title) }
        AppStore.updateCache { c -> c.copy(lists = c.lists.map { if (it.id == listId) it.copy(title = title) else it }) }
    }

    /** Google refuses to delete the default list with a 400. */
    suspend fun deleteList(listId: String) {
        try {
            GoogleAuth.withApis(context) { it.tasks.deleteList(listId) }
        } catch (e: HttpException) {
            if (e.code == 400) throw DefaultListException()
            throw e
        }
        AppStore.updateCache { c ->
            c.copy(lists = c.lists.filter { it.id != listId }, tasks = c.tasks.filter { it.listId != listId })
        }
    }

    class DefaultListException : Exception("The default list can't be deleted")

    companion object {
        /** Optimistic local update; the server is told separately (see SyncScheduler.setCompleted). */
        fun markCompletedLocally(listId: String, taskId: String, completed: Boolean) {
            AppStore.updateCache { c ->
                c.copy(tasks = c.tasks.map { if (it.id == taskId && it.listId == listId) it.copy(completed = completed) else it })
            }
        }
    }
}
