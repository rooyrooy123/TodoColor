package jp.todocolor.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import jp.todocolor.app.data.local.AppStore
import java.time.ZoneId

/**
 * Reminders are stored in the app (Google Tasks has none), so they are scheduled here with exact
 * alarms. Every call reschedules everything and cancels alarms that are no longer wanted.
 */
object ReminderScheduler {

    fun scheduleAll(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val metas = AppStore.settings.value.metas
        val scheduled = mutableListOf<Int>()

        for (task in AppStore.cache.value.tasks) {
            if (task.completed) continue
            val due = task.dueDate ?: continue
            val meta = metas[task.id] ?: continue
            meta.reminders.forEachIndexed { index, reminder ->
                val at = due.minusDays(reminder.daysBefore.toLong())
                    .atTime(reminder.hour, reminder.minute)
                    .atZone(zone).toInstant().toEpochMilli()
                if (at <= now) return@forEachIndexed
                val requestCode = requestCode(task.id, index)
                val operation = pendingIntent(context, requestCode, task.id, reminder.daysBefore)
                if (alarms.canScheduleExactAlarms()) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
                } else {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
                }
                scheduled += requestCode
            }
        }

        AppStore.local.value.scheduledAlarms
            .filterNot { it in scheduled }
            .forEach { alarms.cancel(pendingIntent(context, it, taskId = "", daysBefore = 0)) }
        AppStore.updateLocal { it.copy(scheduledAlarms = scheduled) }
    }

    private fun requestCode(taskId: String, index: Int) = "$taskId#$index".hashCode()

    private fun pendingIntent(context: Context, requestCode: Int, taskId: String, daysBefore: Int) =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            ReminderReceiver.intent(context, taskId, daysBefore, requestCode),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
