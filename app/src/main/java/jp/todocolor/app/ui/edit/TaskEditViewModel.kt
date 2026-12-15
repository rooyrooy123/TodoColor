package jp.todocolor.app.ui.edit

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.CachedTask
import jp.todocolor.app.data.model.Recurrence
import jp.todocolor.app.data.model.Reminder
import jp.todocolor.app.data.model.TaskMeta
import jp.todocolor.app.data.remote.NeedsLoginException
import jp.todocolor.app.data.repository.TaskDraft
import jp.todocolor.app.data.repository.TaskRepository
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.util.TaskFormatter
import jp.todocolor.app.widget.TodoWidget
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class TaskEditViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TaskRepository(application)

    var listId by mutableStateOf<String?>(null)
    var title by mutableStateOf("")
    var notes by mutableStateOf("")
    var favorite by mutableStateOf(false)
    var recurrence by mutableStateOf<Recurrence?>(null)
    val reminders = mutableStateListOf<Reminder>()

    var due by mutableStateOf<LocalDate?>(null)
        private set
    var dueTime by mutableStateOf<LocalTime?>(null)
        private set

    /** Last day of a multi-day task; [due] is the first. */
    var endDate by mutableStateOf<LocalDate?>(null)
        private set

    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    var needsLogin by mutableStateOf(false)

    /** Set once the task has been saved or deleted; the screen shows it and closes. */
    var doneMessage by mutableStateOf<String?>(null)
        private set

    private var existing: CachedTask? = null
    private var originalMeta: TaskMeta? = null
    private var initial: Snapshot? = null

    val isEditing: Boolean get() = existing != null

    fun load(requestedListId: String?, taskId: String?) {
        if (initial != null) return
        val cache = AppStore.cache.value
        listId = requestedListId?.takeIf { id -> cache.lists.any { it.id == id } } ?: cache.lists.firstOrNull()?.id

        val task = taskId?.let { id -> cache.tasks.firstOrNull { it.id == id } }
        if (task != null) {
            existing = task
            listId = task.listId
            title = task.title
            notes = task.notes
            due = task.dueDate
            val meta = AppStore.meta(task.id)
            originalMeta = meta
            if (meta != null) {
                reminders += meta.reminders
                favorite = meta.favorite
                recurrence = meta.recurrence
                dueTime = meta.dueTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                endDate = task.lastDate(meta)
            }
        }
        // Tasks created outside the app get the default reminder too.
        if (originalMeta == null) reminders += Reminder()

        if (!AppStore.local.value.loggedIn) {
            needsLogin = true
            error = "先に Google にログインしてください"
        }
        initial = snapshot()
    }

    fun changeDue(date: LocalDate) {
        val previous = due
        val last = endDate
        due = date
        // Keep the length of a multi-day task when its first day moves.
        if (previous != null && last != null) endDate = last.plusDays(ChronoUnit.DAYS.between(previous, date))
    }

    fun clearDue() {
        due = null
        endDate = null
        changeDueTime(null)
    }

    fun setMultiDay(enabled: Boolean) {
        endDate = if (enabled) due?.plusDays(1) else null
    }

    fun changeEndDate(date: LocalDate) {
        endDate = date
    }

    /** Replaces the automatic "30 minutes before" reminder along with the time. */
    fun changeDueTime(time: LocalTime?) {
        dueTime = time
        reminders.removeAll { it.auto }
        if (time != null) reminders += Reminder.beforeDueTime(time)
    }

    /** Human-readable "field: before → after" lines, empty when nothing changed. */
    fun pendingChanges(): List<String> {
        val before = initial ?: return emptyList()
        val after = snapshot()
        val referenceDate = after.due ?: before.due

        fun date(d: LocalDate?) = d?.let(TaskFormatter::fullDate) ?: "なし"
        fun text(s: String) = when {
            s.isEmpty() -> "（空）"
            s.length > 20 -> s.take(20) + "…"
            else -> s
        }
        fun onOff(b: Boolean) = if (b) "オン" else "オフ"
        fun reminders(list: List<Reminder>) =
            list.joinToString("、") { TaskFormatter.reminder(it, referenceDate) }.ifEmpty { "なし" }
        fun recurrence(r: Recurrence?) = r?.let(TaskFormatter::recurrence) ?: "なし"

        return buildList {
            if (before.listId != after.listId) {
                add("リスト：${AppStore.listTitle(before.listId.orEmpty())} → ${AppStore.listTitle(after.listId.orEmpty())}")
            }
            if (before.title != after.title) add("タスク名：${text(before.title)} → ${text(after.title)}")
            if (before.notes != after.notes) add("詳細：${text(before.notes)} → ${text(after.notes)}")
            if (before.due != after.due) add("期限：${date(before.due)} → ${date(after.due)}")
            if (before.endDate != after.endDate) add("最終日：${date(before.endDate)} → ${date(after.endDate)}")
            if (before.dueTime != after.dueTime) add("時刻：${before.dueTime ?: "なし"} → ${after.dueTime ?: "なし"}")
            if (before.reminders != after.reminders) {
                add("事前通知：${reminders(before.reminders)} → ${reminders(after.reminders)}")
            }
            if (before.favorite != after.favorite) add("お気に入り：${onOff(before.favorite)} → ${onOff(after.favorite)}")
            if (!(before.recurrence?.sameRuleAs(after.recurrence) ?: (after.recurrence == null))) {
                add("繰り返し：${recurrence(before.recurrence)} → ${recurrence(after.recurrence)}")
            }
        }
    }

    fun save() {
        val targetList = listId ?: return
        if (title.isBlank()) {
            error = "タスク名を入力してください"
            return
        }
        val values = snapshot()
        val original = originalMeta
        val meta = TaskMeta(
            taskId = existing?.id.orEmpty(),
            listId = targetList,
            favorite = values.favorite,
            reminders = reminders.toList(),
            recurrence = values.recurrence,
            // Editing the rule restarts the series from this task.
            nextCreated = original?.nextCreated == true && original.recurrence?.sameRuleAs(values.recurrence) == true,
            dueTime = values.dueTime,
            endDate = values.endDate?.toString(),
            createdAt = original?.createdAt ?: System.currentTimeMillis(),
        )
        val draft = TaskDraft(targetList, values.title, values.notes, values.due, meta)
        perform(if (existing == null) "追加しました" else "保存しました", "保存できませんでした") {
            repository.save(draft, existing)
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

    /** Values as they will be saved: fields that depend on a due date are dropped without one. */
    private fun snapshot(): Snapshot {
        val due = due
        return Snapshot(
            listId = listId,
            title = title.trim(),
            notes = notes.trim(),
            due = due,
            dueTime = if (due != null) dueTime?.format(TIME_FORMAT) else null,
            endDate = endDate?.takeIf { due != null && it.isAfter(due) },
            reminders = if (due != null) reminders.toList() else emptyList(),
            favorite = favorite,
            recurrence = if (due != null) recurrence else null,
        )
    }

    private data class Snapshot(
        val listId: String?,
        val title: String,
        val notes: String,
        val due: LocalDate?,
        val dueTime: String?,
        val endDate: LocalDate?,
        val reminders: List<Reminder>,
        val favorite: Boolean,
        val recurrence: Recurrence?,
    )

    private companion object {
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
