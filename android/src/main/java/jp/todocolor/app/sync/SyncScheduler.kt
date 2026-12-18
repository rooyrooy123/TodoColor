package jp.todocolor.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * Periodic work can't run more often than every 15 minutes, so a self-rescheduling one-time job
 * provides the 5-minute loop. The periodic job stays as a safety net in case the loop dies.
 */
object SyncScheduler {
    private const val LOOP = "sync-loop"
    private const val PERIODIC = "sync-periodic"
    private const val NOW = "sync-now"
    private const val LOOP_INTERVAL_MINUTES = 5L
    private const val PERIODIC_INTERVAL_MINUTES = 15L

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun start(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(PERIODIC_INTERVAL_MINUTES, TimeUnit.MINUTES)
                .setConstraints(online)
                .build(),
        )
        scheduleNextLoop(context, ExistingWorkPolicy.KEEP)
    }

    internal fun scheduleNextLoop(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            LOOP,
            policy,
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setInitialDelay(LOOP_INTERVAL_MINUTES, TimeUnit.MINUTES)
                .setConstraints(online)
                .setInputData(workDataOf(SyncWorker.KEY_LOOP to true))
                .build(),
        )
    }

    fun syncNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            NOW,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(online)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build(),
        )
    }

    /** Sends a completion change to Google Tasks (retried while offline), then syncs. */
    fun setCompleted(context: Context, listId: String, taskId: String, completed: Boolean) {
        WorkManager.getInstance(context).enqueue(
            OneTimeWorkRequestBuilder<CompleteWorker>()
                .setConstraints(online)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setInputData(CompleteWorker.input(listId, taskId, completed))
                .build(),
        )
    }
}
