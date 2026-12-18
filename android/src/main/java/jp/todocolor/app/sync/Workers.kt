package jp.todocolor.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import jp.todocolor.app.data.local.init
import jp.todocolor.app.data.remote.GoogleAuth
import jp.todocolor.app.notification.AppNotifications
import jp.todocolor.core.remote.NeedsLoginException
import jp.todocolor.core.repository.TaskRepository
import jp.todocolor.core.store.AppStore

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AppStore.init(applicationContext)
        SyncEngine.sync(applicationContext)
        if (inputData.getBoolean(KEY_LOOP, false)) SyncScheduler.scheduleNextLoop(applicationContext)
        return Result.success()
    }

    companion object {
        const val KEY_LOOP = "loop"
    }
}

class CompleteWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AppStore.init(applicationContext)
        val listId = inputData.getString(KEY_LIST) ?: return Result.failure()
        val taskId = inputData.getString(KEY_TASK) ?: return Result.failure()
        val completed = inputData.getBoolean(KEY_COMPLETED, true)
        return try {
            TaskRepository(GoogleAuth.access(applicationContext)).sendCompleted(listId, taskId, completed)
            SyncEngine.sync(applicationContext)
            Result.success()
        } catch (e: NeedsLoginException) {
            AppNotifications.showLoginRequired(applicationContext)
            Result.failure()
        } catch (e: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        // Keys are persisted with queued work; don't rename.
        private const val KEY_LIST = "list"
        private const val KEY_TASK = "task"
        private const val KEY_COMPLETED = "done"
        private const val MAX_ATTEMPTS = 5

        fun input(listId: String, taskId: String, completed: Boolean): Data =
            workDataOf(KEY_LIST to listId, KEY_TASK to taskId, KEY_COMPLETED to completed)
    }
}
