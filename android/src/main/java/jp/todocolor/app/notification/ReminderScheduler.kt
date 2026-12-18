package jp.todocolor.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.notify.ReminderPlanner
import jp.todocolor.core.store.AppStore
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Reminders are stored in the app (Google Tasks has none), so they are scheduled here with exact
 * alarms. Every call reschedules everything and cancels alarms that are no longer wanted. Whether a
 * firing alarm actually shows anything is decided when it fires (see ReminderReceiver), because
 * this device's preferences can change in between.
 */
object ReminderScheduler {

    fun scheduleAll(context: Context) {
        val zone = ZoneId.systemDefault()
        val planned = ReminderPlanner.upcoming(
            AppStore.cache.value.tasks,
            AppStore.settings.value.metas,
            DeviceType.ANDROID,
            LocalDateTime.now(zone),
        )
        val scheduled = planned.map { reminder ->
            setAlarm(context, reminder.id, reminder.at.atZone(zone).toInstant().toEpochMilli(), reminder.task.id, reminder.index)
            reminder.id
        }
        val alarms = context.getSystemService(AlarmManager::class.java)
        AppStore.local.value.scheduledAlarms
            .filterNot { it in scheduled }
            .forEach { alarms.cancel(pendingIntent(context, it, taskId = "", index = 0)) }
        AppStore.updateLocal { it.copy(scheduledAlarms = scheduled) }
    }

    /** Used for snoozing and for reminders held back by quiet hours. */
    fun scheduleOnce(context: Context, notificationId: Int, atMillis: Long, taskId: String, index: Int) {
        setAlarm(context, notificationId, atMillis, taskId, index)
    }

    private fun setAlarm(context: Context, requestCode: Int, atMillis: Long, taskId: String, index: Int) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val operation = pendingIntent(context, requestCode, taskId, index)
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
    }

    private fun pendingIntent(context: Context, requestCode: Int, taskId: String, index: Int) =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            ReminderReceiver.intent(context, taskId, index, requestCode),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
