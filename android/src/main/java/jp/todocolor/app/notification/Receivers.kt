package jp.todocolor.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import jp.todocolor.app.data.local.init
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.widget.TodoWidget
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.NotificationPrefs
import jp.todocolor.core.notify.Decision
import jp.todocolor.core.notify.NotificationPolicy
import jp.todocolor.core.notify.ReminderPlanner
import jp.todocolor.core.repository.TaskRepository
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.util.TaskFormatter
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        val taskId = intent.getStringExtra(EXTRA_TASK) ?: return
        val index = intent.getIntExtra(EXTRA_INDEX, 0)
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val task = AppStore.cache.value.tasks.firstOrNull { it.id == taskId }?.takeUnless { it.completed } ?: return
        val meta = AppStore.meta(taskId)
        val reminder = meta?.reminders?.getOrNull(index) ?: return
        val prefs = AppStore.local.value.notifications ?: NotificationPrefs.defaultsFor(DeviceType.ANDROID)
        val zone = ZoneId.systemDefault()

        when (val decision = NotificationPolicy.decide(reminder, meta, DeviceType.ANDROID, prefs, LocalDateTime.now(zone))) {
            Decision.Skip -> Unit
            is Decision.Defer -> ReminderScheduler.scheduleOnce(
                context, id, decision.until.atZone(zone).toInstant().toEpochMilli(), taskId, index,
            )
            is Decision.Show -> AppNotifications.showReminder(
                context,
                id = id,
                index = index,
                title = ReminderPlanner.title(reminder.daysBefore),
                text = TaskFormatter.label(task, meta),
                listId = task.listId,
                taskId = task.id,
                style = decision.style,
            )
        }
    }

    companion object {
        private const val EXTRA_TASK = "task"
        private const val EXTRA_INDEX = "index"
        private const val EXTRA_ID = "code"

        fun intent(context: Context, taskId: String, index: Int, notificationId: Int): Intent =
            Intent(context, ReminderReceiver::class.java)
                .putExtra(EXTRA_TASK, taskId)
                .putExtra(EXTRA_INDEX, index)
                .putExtra(EXTRA_ID, notificationId)
    }
}

/** Buttons on a reminder notification: complete the task, or ring again in 10 minutes. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        val listId = intent.getStringExtra(EXTRA_LIST) ?: return
        val taskId = intent.getStringExtra(EXTRA_TASK) ?: return
        AppNotifications.cancelReminders(context, taskId)
        when (intent.action) {
            ACTION_COMPLETE -> {
                TaskRepository.markCompletedLocally(listId, taskId, true)
                ReminderScheduler.scheduleAll(context)
                TodoWidget.updateAll(context)
                SyncScheduler.setCompleted(context, listId, taskId, true)
            }
            ACTION_SNOOZE -> ReminderScheduler.scheduleOnce(
                context,
                intent.getIntExtra(EXTRA_ID, 0),
                System.currentTimeMillis() + SNOOZE_MS,
                taskId,
                intent.getIntExtra(EXTRA_INDEX, 0),
            )
        }
    }

    companion object {
        private const val ACTION_COMPLETE = "jp.todocolor.app.action.COMPLETE_TASK"
        private const val ACTION_SNOOZE = "jp.todocolor.app.action.SNOOZE_REMINDER"
        private const val EXTRA_LIST = "list"
        private const val EXTRA_TASK = "task"
        private const val EXTRA_ID = "id"
        private const val EXTRA_INDEX = "index"
        private const val SNOOZE_MS = 10 * 60 * 1000L

        fun complete(context: Context, listId: String, taskId: String): Intent =
            Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_COMPLETE)
                .putExtra(EXTRA_LIST, listId)
                .putExtra(EXTRA_TASK, taskId)

        fun snooze(context: Context, listId: String, taskId: String, id: Int, index: Int): Intent =
            Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_SNOOZE)
                .putExtra(EXTRA_LIST, listId)
                .putExtra(EXTRA_TASK, taskId)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_INDEX, index)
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
