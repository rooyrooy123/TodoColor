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

object AppNotifications {
    private const val CHANNEL_REMINDER = "reminder"
    private const val CHANNEL_LOGIN = "login"
    private const val LOGIN_NOTIFICATION_ID = 1
    private const val EXTRA_TASK_ID = "jp.todocolor.app.extra.TASK_ID"

    fun createChannels(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_REMINDER, "事前通知", NotificationManager.IMPORTANCE_HIGH),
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

    fun showReminder(context: Context, id: Int, title: String, text: String, listId: String, taskId: String) {
        if (!canPost(context)) return
        val complete = PendingIntent.getBroadcast(
            context,
            id,
            CompleteTaskReceiver.intent(context, listId, taskId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(context, id))
            .addAction(R.drawable.ic_box, "完了", complete)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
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
