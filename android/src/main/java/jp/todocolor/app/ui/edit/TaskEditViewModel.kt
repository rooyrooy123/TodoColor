package jp.todocolor.app.ui.edit

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import jp.todocolor.app.data.remote.GoogleAuth
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.widget.TodoWidget
import jp.todocolor.core.edit.TaskForm
import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.Recurrence
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.remote.NeedsLoginException
import jp.todocolor.core.repository.TaskDraft
import jp.todocolor.core.repository.TaskRepository
import jp.todocolor.core.store.AppStore
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** Holds a [TaskForm] (shared with the desktop app) and saves it. */
class TaskEditViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TaskRepository(GoogleAuth.access(application))

    var form by mutableStateOf(TaskForm(listId = null))
        private set
    private var initial: TaskForm? = null
    private var existing: CachedTask? = null

    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    var needsLogin by mutableStateOf(false)

    /** Set once the task has been saved or deleted; the screen shows it and closes. */
    var doneMessage by mutableStateOf<String?>(null)
        private set

    val isEditing: Boolean get() = existing != null

    var listId: String?
        get() = form.listId
        set(value) { form = form.copy(listId = value) }
    var title: String
        get() = form.title
        set(value) { form = form.copy(title = value) }
    var notes: String
        get() = form.notes
        set(value) { form = form.copy(notes = value) }
    var favorite: Boolean
        get() = form.favorite
        set(value) { form = form.copy(favorite = value) }
    var recurrence: Recurrence?
        get() = form.recurrence
        set(value) { form = form.copy(recurrence = value) }

    val due: LocalDate? get() = form.due
    val dueTime: LocalTime? get() = form.dueTime
    val endDate: LocalDate? get() = form.endDate
    val reminders: List<Reminder> get() = form.reminders

    fun load(requestedListId: String?, taskId: String?) {
        if (initial != null) return
        val cache = AppStore.cache.value
        val task = taskId?.let { id -> cache.tasks.firstOrNull { it.id == id } }
        existing = task
        form = if (task != null) {
            TaskForm.of(task, AppStore.meta(task.id))
        } else {
            TaskForm(listId = requestedListId?.takeIf { id -> cache.lists.any { it.id == id } } ?: cache.lists.firstOrNull()?.id)
        }
        initial = form
        if (!AppStore.local.value.loggedIn) {
            needsLogin = true
            error = "先に Google にログインしてください"
        }
    }

    fun changeDue(date: LocalDate) { form = form.withDue(date) }
    fun clearDue() { form = form.withoutDue() }
    fun setMultiDay(enabled: Boolean) { form = form.withMultiDay(enabled) }
    fun changeEndDate(date: LocalDate) { form = form.copy(endDate = date) }
    fun changeDueTime(time: LocalTime?) { form = form.withDueTime(time) }

    /** [index] null adds a new reminder. */
    fun putReminder(index: Int?, reminder: Reminder) {
        form = form.copy(reminders = if (index == null) form.reminders + reminder else form.reminders.mapIndexed { i, r -> if (i == index) reminder else r })
    }

    fun removeReminder(index: Int) {
        form = form.copy(reminders = form.reminders.filterIndexed { i, _ -> i != index })
    }

    fun pendingChanges(): List<String> = initial?.changesTo(form, AppStore::listTitle).orEmpty()

    fun save() {
        val values = form.normalized()
        val targetList = values.listId ?: return
        if (values.title.isBlank()) {
            error = "タスク名を入力してください"
            return
        }
        val task = existing
        val meta = form.toMeta(task?.id.orEmpty(), targetList, task?.let { AppStore.meta(it.id) })
        perform(if (task == null) "追加しました" else "保存しました", "保存できませんでした") {
            repository.save(TaskDraft(targetList, values.title, values.notes, values.due, meta), task)
        }
    }

    fun delete() {
        val task = existing ?: return
        perform("削除しました", "削除できませんでした") { repository.delete(task) }
    }

    private fun perform(successMessage: String, failureMessage: String, block: suspend () -> Unit) {
        busy = true
        error = null
        viewModelScope.launch {
            try {
                block()
                val app = getApplication<Application>()
                TodoWidget.updateAll(app)
                SyncScheduler.syncNow(app)
                doneMessage = successMessage
            } catch (e: NeedsLoginException) {
                needsLogin = true
                error = "ログインが切れました。再ログインしてから、もう一度お試しください"
            } catch (e: Exception) {
                error = "$failureMessage: ${e.message}"
            } finally {
                busy = false
            }
        }
    }
}
