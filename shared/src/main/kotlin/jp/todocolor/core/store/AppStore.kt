package jp.todocolor.core.store

import jp.todocolor.core.model.Cache
import jp.todocolor.core.model.DEFAULT_LIST_COLOR
import jp.todocolor.core.model.ListSetting
import jp.todocolor.core.model.LocalState
import jp.todocolor.core.model.Settings
import jp.todocolor.core.model.TaskMeta
import jp.todocolor.core.time.ServerClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * Small JSON-file store, one per device:
 *
 * - settings.json: shared with the other device through Drive
 * - cache.json:    local copy of Google Tasks
 * - local.json:    device-only state
 *
 * Entry points that can run before anything else (widgets, receivers, workers) call [init];
 * it is idempotent.
 */
object AppStore {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private lateinit var dir: File
    private val lock = Any()

    private val _settings = MutableStateFlow(Settings())
    private val _cache = MutableStateFlow(Cache())
    private val _local = MutableStateFlow(LocalState())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val cache: StateFlow<Cache> = _cache.asStateFlow()
    val local: StateFlow<LocalState> = _local.asStateFlow()

    fun init(directory: File) {
        synchronized(lock) {
            if (::dir.isInitialized) return
            dir = directory.apply { mkdirs() }
            _settings.value = read(SETTINGS, Settings.serializer()) ?: Settings()
            _cache.value = read(CACHE, Cache.serializer()) ?: Cache()
            _local.value = read(LOCAL, LocalState.serializer()) ?: LocalState()
            if (_local.value.deviceId == null) updateLocal { it.copy(deviceId = UUID.randomUUID().toString()) }
        }
    }

    val deviceId: String get() = checkNotNull(_local.value.deviceId) { "AppStore.init has not run" }

    /**
     * Local edits. Every list setting, task meta and the list order that differs from before gets
     * a fresh timestamp, which is what lets [jp.todocolor.core.sync.SettingsMerge] pick the newer side.
     */
    fun updateSettings(transform: (Settings) -> Settings) = synchronized(lock) {
        val before = _settings.value
        val after = transform(before)
        val now = ServerClock.now()
        val value = after.copy(
            metas = after.metas.mapValues { (id, meta) ->
                val old = before.metas[id]
                if (old != null && old.copy(updatedAt = 0) == meta.copy(updatedAt = 0)) meta else meta.copy(updatedAt = now)
            },
            lists = after.lists.mapValues { (id, list) ->
                val old = before.lists[id]
                if (old != null && old.copy(updatedAt = 0) == list.copy(updatedAt = 0)) list else list.copy(updatedAt = now)
            },
            listOrderUpdatedAt = if (after.listOrder != before.listOrder) now else after.listOrderUpdatedAt,
            updatedAt = now,
        )
        _settings.value = value
        write(SETTINGS, Settings.serializer(), value)
        sortCacheLists()
    }

    /** Stores settings as given, timestamps included (merge results and restores). */
    fun replaceSettings(value: Settings) = synchronized(lock) {
        _settings.value = value
        write(SETTINGS, Settings.serializer(), value)
        sortCacheLists()
    }

    fun updateCache(transform: (Cache) -> Cache) = synchronized(lock) {
        val value = sortLists(transform(_cache.value))
        _cache.value = value
        write(CACHE, Cache.serializer(), value)
    }

    fun updateLocal(transform: (LocalState) -> LocalState) = synchronized(lock) {
        val value = transform(_local.value)
        _local.value = value
        write(LOCAL, LocalState.serializer(), value)
    }

    fun meta(taskId: String): TaskMeta? = _settings.value.metas[taskId]
    fun listColor(listId: String): String = _settings.value.lists[listId]?.color ?: DEFAULT_LIST_COLOR
    fun listTitle(listId: String): String = _cache.value.lists.firstOrNull { it.id == listId }?.title.orEmpty()

    fun putMeta(meta: TaskMeta) = updateSettings { it.copy(metas = it.metas + (meta.taskId to meta)) }

    fun setListColor(listId: String, color: String) = updateSettings {
        it.copy(lists = it.lists + (listId to ListSetting(listId, color)))
    }

    fun setListOrder(ids: List<String>) = updateSettings { it.copy(listOrder = ids) }

    private fun sortCacheLists() {
        val sorted = sortLists(_cache.value)
        if (sorted != _cache.value) {
            _cache.value = sorted
            write(CACHE, Cache.serializer(), sorted)
        }
    }

    /** Lists missing from the saved order keep their server order at the end. */
    private fun sortLists(cache: Cache): Cache {
        val order = _settings.value.listOrder
        if (order.isEmpty()) return cache
        val rank = order.withIndex().associate { (i, id) -> id to i }
        return cache.copy(lists = cache.lists.sortedBy { rank[it.id] ?: Int.MAX_VALUE })
    }

    private fun <T> read(name: String, serializer: KSerializer<T>): T? = runCatching {
        File(dir, name).takeIf { it.exists() }?.let { json.decodeFromString(serializer, it.readText()) }
    }.getOrNull()

    private fun <T> write(name: String, serializer: KSerializer<T>, value: T) {
        val tmp = File(dir, "$name.tmp")
        tmp.writeText(json.encodeToString(serializer, value))
        if (!tmp.renameTo(File(dir, name))) {
            // Windows can't rename over an existing file.
            File(dir, name).delete()
            tmp.renameTo(File(dir, name))
        }
    }

    private const val SETTINGS = "settings.json"
    private const val CACHE = "cache.json"
    private const val LOCAL = "local.json"
}
