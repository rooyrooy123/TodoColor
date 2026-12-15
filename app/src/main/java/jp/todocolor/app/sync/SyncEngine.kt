package jp.todocolor.app.sync

import android.content.Context
import android.util.Log
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.Cache
import jp.todocolor.app.data.model.CachedList
import jp.todocolor.app.data.remote.GoogleApis
import jp.todocolor.app.data.remote.GoogleAuth
import jp.todocolor.app.data.remote.NeedsLoginException
import jp.todocolor.app.data.remote.toCachedTask
import jp.todocolor.app.notification.AppNotifications
import jp.todocolor.app.notification.ReminderScheduler
import jp.todocolor.app.widget.TodoWidget
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One full pass: Google Tasks -> local cache -> recurrences -> Google Calendar -> Drive backup.
 * Called from workers and from the UI, so passes are serialized.
 */
object SyncEngine {
    private const val TAG = "SyncEngine"
    private const val PENDING_META_GRACE_MS = 10 * 60 * 1000L

    private val mutex = Mutex()

    suspend fun sync(context: Context): Boolean = mutex.withLock {
        val ctx = context.applicationContext
        if (!AppStore.local.value.loggedIn) return@withLock false
        try {
            GoogleAuth.withApis(ctx) { api -> runPass(api) }
            AppStore.updateLocal { it.copy(lastSync = System.currentTimeMillis(), lastError = null) }
            true
        } catch (e: NeedsLoginException) {
            AppStore.updateLocal { it.copy(lastError = "ログインが切れました。アプリを開いて再ログインしてください") }
            AppNotifications.showLoginRequired(ctx)
            false
        } catch (e: Exception) {
            Log.w(TAG, "Sync failed", e)
            AppStore.updateLocal { it.copy(lastError = "同期に失敗しました: ${e.message}") }
            false
        } finally {
            TodoWidget.updateAll(ctx)
            ReminderScheduler.scheduleAll(ctx)
        }
    }

    private suspend fun runPass(api: GoogleApis) {
        if (!AppStore.local.value.restoreChecked) {
            BackupManager.restoreIfEmpty(api)
            AppStore.updateLocal { it.copy(restoreChecked = true) }
        }
        fetchTasks(api)
        RecurrenceProcessor.createDueOccurrences(api)
        pruneSettings()
        CalendarSync.sync(api)
        BackupManager.backupIfChanged(api)
    }

    private suspend fun fetchTasks(api: GoogleApis) {
        val lists = api.tasks.lists().map { CachedList(it.getString("id"), it.optString("title")) }
        val tasks = lists.flatMap { list ->
            api.tasks.tasks(list.id).filterNot { it.optBoolean("deleted") }.map { it.toCachedTask(list.id) }
        }
        AppStore.updateCache { Cache(lists, tasks) }
    }

    /**
     * Drops settings for tasks and lists that no longer exist. Metas written in the last few
     * minutes are kept: the task may have been created after this pass fetched the list.
     */
    private fun pruneSettings() {
        val cache = AppStore.cache.value
        val taskIds = cache.tasks.mapTo(HashSet()) { it.id }
        val listIds = cache.lists.mapTo(HashSet()) { it.id }
        val cutoff = System.currentTimeMillis() - PENDING_META_GRACE_MS
        val settings = AppStore.settings.value
        val metas = settings.metas.filter { (id, meta) -> id in taskIds || meta.createdAt > cutoff }
        val lists = settings.lists.filterKeys { it in listIds }
        if (metas.size != settings.metas.size || lists.size != settings.lists.size) {
            AppStore.updateSettings { it.copy(metas = metas, lists = lists) }
        }
    }
}
