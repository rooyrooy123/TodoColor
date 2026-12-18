package jp.todocolor.core.sync

import jp.todocolor.core.model.Cache
import jp.todocolor.core.model.CachedList
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.remote.GoogleApis
import jp.todocolor.core.remote.toCachedTask
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.time.ServerClock

/**
 * One full sync pass, the same on every platform:
 * Google Tasks -> settings from Drive -> recurrences -> calendars -> settings back to Drive.
 * Only the main device touches recurrences and calendars (see [MainDevicePolicy]).
 */
class SyncCore(private val deviceName: String, private val deviceType: DeviceType) {

    suspend fun runPass(api: GoogleApis) {
        fetchTasks(api)
        SettingsSync.pull(api, deviceName, deviceType)
        val main = MainDevicePolicy.actsAsMain(AppStore.settings.value, AppStore.deviceId, deviceType, ServerClock.now())
        if (main) RecurrenceProcessor.createDueOccurrences(api)
        pruneSettings()
        if (main) CalendarSync.sync(api)
        SettingsSync.push(api)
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
            AppStore.replaceSettings(settings.copy(metas = metas, lists = lists))
        }
    }

    private companion object {
        const val PENDING_META_GRACE_MS = 10 * 60 * 1000L
    }
}
