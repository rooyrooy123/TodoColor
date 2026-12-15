package jp.todocolor.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.repository.TaskRepository
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.util.TaskFormatter
import jp.todocolor.app.widget.TodoWidget

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        val taskId = intent.getStringExtra(EXTRA_TASK) ?: return
        val task = AppStore.cache.value.tasks.firstOrNull { it.id == taskId }?.takeUnless { it.completed } ?: return
        val title = when (val days = intent.getIntExtra(EXTRA_DAYS, 0)) {
            0 -> "今日が期限です"
            1 -> "明日が期限です"
            else -> "${days}日後が期限です"
        }
        AppNotifications.showReminder(
            context,
            id = intent.getIntExtra(EXTRA_ID, 0),
            title = title,
            text = TaskFormatter.label(task, AppStore.meta(taskId)),
            listId = task.listId,
            taskId = task.id,
        )
    }

    companion object {
        private const val EXTRA_TASK = "task"
        private const val EXTRA_DAYS = "days"
        private const val EXTRA_ID = "code"

        fun intent(context: Context, taskId: String, daysBefore: Int, notificationId: Int): Intent =
            Intent(context, ReminderReceiver::class.java)
                .putExtra(EXTRA_TASK, taskId)
                .putExtra(EXTRA_DAYS, daysBefore)
                .putExtra(EXTRA_ID, notificationId)
    }
}

/** The "完了" action on a reminder notification. */
class CompleteTaskReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        val listId = intent.getStringExtra(EXTRA_LIST) ?: return
        val taskId = intent.getStringExtra(EXTRA_TASK) ?: return
        AppNotifications.cancelReminders(context, taskId)
        TaskRepository.markCompletedLocally(listId, taskId, true)
        ReminderScheduler.scheduleAll(context)
        TodoWidget.updateAll(context)
        SyncScheduler.setCompleted(context, listId, taskId, true)
    }

    companion object {
        private const val EXTRA_LIST = "list"
        private const val EXTRA_TASK = "task"

        fun intent(context: Context, listId: String, taskId: String): Intent =
            Intent(context, CompleteTaskReceiver::class.java)
                .putExtra(EXTRA_LIST, listId)
                .putExtra(EXTRA_TASK, taskId)
    }
}

/** Alarms don't survive a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        ReminderScheduler.scheduleAll(context)
        SyncScheduler.start(context)
        TodoWidget.updateAll(context)
    }
}
