package jp.todocolor.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import jp.todocolor.app.R
import jp.todocolor.app.ui.main.MainActivity
import jp.todocolor.core.model.AlertStyle

object AppNotifications {
    private const val CHANNEL_REMINDER = "reminder"
    private const val CHANNEL_REMINDER_SILENT = "reminder_silent"
    private const val CHANNEL_REMINDER_LIST = "reminder_list"
    private const val CHANNEL_LOGIN = "login"
    private const val LOGIN_NOTIFICATION_ID = 1
    private const val EXTRA_TASK_ID = "jp.todocolor.app.extra.TASK_ID"

    fun createChannels(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_REMINDER, "事前通知", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CHANNEL_REMINDER_SILENT, "事前通知（音なし）", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null)
                    enableVibration(false)
                },
                NotificationChannel(CHANNEL_REMINDER_LIST, "事前通知（一覧に入れるだけ）", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(CHANNEL_LOGIN, "ログインのお知らせ", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    fun showLoginRequired(context: Context) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_LOGIN)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("TodoColor：再ログインが必要です")
            .setContentText("タップしてアプリを開き、Google にログインしてください")
            .setContentIntent(openApp(context, LOGIN_NOTIFICATION_ID))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(LOGIN_NOTIFICATION_ID, notification)
    }

    fun cancelLoginRequired(context: Context) = NotificationManagerCompat.from(context).cancel(LOGIN_NOTIFICATION_ID)

    fun showReminder(
        context: Context,
        id: Int,
        index: Int,
        title: String,
        text: String,
        listId: String,
        taskId: String,
        style: AlertStyle,
    ) {
        if (!canPost(context)) return
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        // Request codes are offset so the two buttons don't replace each other's PendingIntent.
        val complete = PendingIntent.getBroadcast(
            context, id, ReminderActionReceiver.complete(context, listId, taskId), flags,
        )
        val snooze = PendingIntent.getBroadcast(
            context, id + 1, ReminderActionReceiver.snooze(context, listId, taskId, id, index), flags,
        )
        val channel = when (style) {
            AlertStyle.SOUND -> CHANNEL_REMINDER
            AlertStyle.SILENT -> CHANNEL_REMINDER_SILENT
            AlertStyle.LIST_ONLY -> CHANNEL_REMINDER_LIST
        }
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(context, id))
            .addAction(R.drawable.ic_box, "完了", complete)
            .addAction(R.drawable.ic_notify, "10分後", snooze)
            .setPriority(if (style == AlertStyle.LIST_ONLY) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addExtras(Bundle().apply { putString(EXTRA_TASK_ID, taskId) })
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /** A task can have several reminders showing at once. */
    fun cancelReminders(context: Context, taskId: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.activeNotifications
            .filter { it.notification.extras.getString(EXTRA_TASK_ID) == taskId }
            .forEach { manager.cancel(it.id) }
    }

    private fun canPost(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openApp(context: Context, requestCode: Int) = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
