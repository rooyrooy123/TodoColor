package jp.todocolor.app.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import jp.todocolor.app.data.local.init
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.ui.edit.TaskEditActivity
import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.repository.TaskRepository
import jp.todocolor.core.store.AppStore

/**
 * Invisible trampoline for widget rows. A collection has a single PendingIntent template, so a
 * row's checkbox and the rest of the row are told apart by an extra instead.
 */
class WidgetActionActivity : Activity() {

    enum class Action { COMPLETE, EDIT }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppStore.init(this)
        val listId = intent.getStringExtra(EXTRA_LIST)
        val taskId = intent.getStringExtra(EXTRA_TASK)
        val action = intent.getStringExtra(EXTRA_ACTION)?.let { runCatching { Action.valueOf(it) }.getOrNull() }
        if (listId != null && taskId != null) {
            when (action) {
                Action.COMPLETE -> {
                    TaskRepository.markCompletedLocally(listId, taskId, true)
                    TodoWidget.updateAll(this)
                    SyncScheduler.setCompleted(this, listId, taskId, true)
                }
                Action.EDIT -> startActivity(
                    TaskEditActivity.intent(this, listId, taskId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
                null -> Unit
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        private const val EXTRA_LIST = "list"
        private const val EXTRA_TASK = "task"
        private const val EXTRA_ACTION = "action"

        fun fillIn(task: CachedTask, action: Action): Intent = Intent()
            .putExtra(EXTRA_LIST, task.listId)
            .putExtra(EXTRA_TASK, task.id)
            .putExtra(EXTRA_ACTION, action.name)
    }
}
