package jp.todocolor.app.sync

import android.content.Context
import android.os.Build
import android.util.Log
import jp.todocolor.app.data.remote.GoogleAuth
import jp.todocolor.app.notification.AppNotifications
import jp.todocolor.app.notification.ReminderScheduler
import jp.todocolor.app.widget.TodoWidget
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.remote.NeedsLoginException
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.sync.SyncCore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Runs [SyncCore] for the phone and refreshes what depends on the result. */
object SyncEngine {
    private const val TAG = "SyncEngine"

    private val mutex = Mutex()
    private val core by lazy { SyncCore(deviceName = Build.MODEL, deviceType = DeviceType.ANDROID) }

    suspend fun sync(context: Context): Boolean = mutex.withLock {
        val ctx = context.applicationContext
        if (!AppStore.local.value.loggedIn) return@withLock false
        try {
            GoogleAuth.withApis(ctx) { core.runPass(it) }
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
}
