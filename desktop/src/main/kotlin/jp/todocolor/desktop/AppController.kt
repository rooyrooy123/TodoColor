package jp.todocolor.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jp.todocolor.core.edit.TaskForm
import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.WIDGET_ALL_LISTS
import jp.todocolor.core.remote.NeedsLoginException
import jp.todocolor.core.repository.TaskDraft
import jp.todocolor.core.repository.TaskRepository
import jp.todocolor.core.store.AppStore
import jp.todocolor.desktop.auth.DesktopAuth
import jp.todocolor.desktop.notify.DesktopReminders
import jp.todocolor.desktop.sync.DesktopSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.net.URI
import java.net.URLDecoder

/** An open editor: the form as it was when opened, and as it is now. */
data class EditorSession(val task: CachedTask?, val initial: TaskForm, val form: TaskForm)

/**
 * The app's state and actions in one place, shared by every window. Screens read the stores
 * directly and call these methods to change anything.
 */
class AppController(private val scope: CoroutineScope) {
    private val repository = TaskRepository(DesktopAuth)
    val reminders = DesktopReminders(scope)
    val sync = DesktopSync(scope) { reminders.dropFinished() }

    var selection by mutableStateOf(AppStore.local.value.selectedList ?: WIDGET_ALL_LISTS)
        private set
    var editor by mutableStateOf<EditorSession?>(null)
        private set
    var editorError by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
        private set
    var mainWindowVisible by mutableStateOf(true)
    var settingsVisible by mutableStateOf(false)
    var quickAddVisible by mutableStateOf(false)
    var todayVisible by mutableStateOf(false)

    fun select(listId: String) {
        selection = listId
        AppStore.updateLocal { it.copy(selectedList = listId) }
    }

    /** A real list to put new tasks in: the selected one, or the first. */
    fun defaultListId(): String? =
        selection.takeIf { s -> AppStore.cache.value.lists.any { it.id == s } } ?: AppStore.cache.value.lists.firstOrNull()?.id

    fun openNew(prefill: TaskForm? = null) {
        val form = prefill ?: TaskForm(listId = defaultListId())
        editorError = null
        editor = EditorSession(null, TaskForm(listId = form.listId), form)
        mainWindowVisible = true
    }

    fun open(taskId: String) {
        val task = AppStore.cache.value.tasks.firstOrNull { it.id == taskId } ?: return
        val form = TaskForm.of(task, AppStore.meta(task.id))
        editorError = null
        editor = EditorSession(task, form, form)
        mainWindowVisible = true
    }

    fun edit(transform: (TaskForm) -> TaskForm) {
        editor = editor?.let { it.copy(form = transform(it.form)) }
    }

    fun pendingChanges(): List<String> = editor?.let { it.initial.changesTo(it.form, AppStore::listTitle) }.orEmpty()

    fun closeEditor() {
        editor = null
        editorError = null
    }

    fun save(onSaved: () -> Unit = {}) {
        val session = editor ?: return
        val form = session.form.normalized()
        val listId = form.listId ?: return
        if (form.title.isBlank()) {
            editorError = "タスク名を入力してください"
            return
        }
        val meta = session.form.toMeta(session.task?.id.orEmpty(), listId, session.task?.let { AppStore.meta(it.id) })
        perform("保存できませんでした") {
            repository.save(TaskDraft(listId, form.title, form.notes, form.due, meta), session.task)
            closeEditor()
            onSaved()
        }
    }

    /** Saves a one-line entry from the quick-add box without opening the editor. */
    fun quickAdd(form: TaskForm) {
        val listId = form.listId ?: return
        val normalized = form.normalized()
        if (normalized.title.isBlank()) return
        perform("追加できませんでした") {
            repository.save(TaskDraft(listId, normalized.title, "", normalized.due, form.toMeta("", listId, null)), null)
        }
    }

    fun delete() {
        val task = editor?.task ?: return
        perform("削除できませんでした") {
            repository.delete(task)
            closeEditor()
        }
    }

    fun setCompleted(task: CachedTask, completed: Boolean) {
        TaskRepository.markCompletedLocally(task.listId, task.id, completed)
        perform("Google ToDo に送れませんでした") { repository.sendCompleted(task.listId, task.id, completed) }
    }

    fun addList(title: String) = perform("リストを追加できませんでした") { repository.addList(title) }
    fun renameList(id: String, title: String) = perform("名前を変えられませんでした") { repository.renameList(id, title) }
    fun deleteList(id: String) = perform("リストを削除できませんでした") {
        try {
            repository.deleteList(id)
        } catch (e: TaskRepository.DefaultListException) {
            throw IllegalStateException("最初のリスト（マイタスク）は削除できません")
        }
        if (selection == id) select(WIDGET_ALL_LISTS)
    }

    /** todocolor://complete?list=…&task=… and friends, from toast buttons. */
    fun handleUri(raw: String) {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return
        val params = uri.rawQuery.orEmpty().split("&").mapNotNull {
            it.split("=", limit = 2).takeIf { p -> p.size == 2 }
        }.associate { (k, v) -> k to URLDecoder.decode(v, "UTF-8") }
        val taskId = params["task"] ?: return
        when (uri.host) {
            "complete" -> AppStore.cache.value.tasks.firstOrNull { it.id == taskId }?.let { setCompleted(it, true) }
            "snooze" -> reminders.snooze(taskId, params["index"]?.toIntOrNull() ?: 0)
            "open" -> open(taskId)
        }
    }

    private fun perform(failure: String, block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: NeedsLoginException) {
                AppStore.updateLocal { it.copy(needsLogin = true) }
                editorError = "ログインが切れました。もう一度ログインしてください"
            } catch (e: Exception) {
                editorError = "$failure: ${e.message}"
                AppStore.updateLocal { it.copy(lastError = "$failure: ${e.message}") }
            } finally {
                busy = false
                reminders.dropFinished()
                sync.syncNow()
            }
        }
    }
}
