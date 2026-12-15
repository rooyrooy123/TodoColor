package jp.todocolor.app.data.local

import android.content.Context
import jp.todocolor.app.data.model.Cache
import jp.todocolor.app.data.model.DEFAULT_LIST_COLOR
import jp.todocolor.app.data.model.ListSetting
import jp.todocolor.app.data.model.LocalState
import jp.todocolor.app.data.model.Settings
import jp.todocolor.app.data.model.TaskMeta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Small JSON-file store. Three files so that only [Settings] has to go to Drive:
 *
 * - settings.json: colors, reminders, favorites, recurrences (backed up)
 * - cache.json:    local copy of Google Tasks
 * - local.json:    device-only state
 *
 * Widgets, receivers and workers can run without the Application having been created by an
 * activity, so every entry point calls [init] (it is idempotent).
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

    fun init(context: Context) {
        synchronized(lock) {
            if (::dir.isInitialized) return
            dir = context.filesDir
            _settings.value = read(SETTINGS, Settings.serializer()) ?: Settings()
            _cache.value = read(CACHE, Cache.serializer()) ?: Cache()
            _local.value = read(LOCAL, LocalState.serializer()) ?: LocalState()
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) = synchronized(lock) {
        val value = transform(_settings.value).copy(updatedAt = System.currentTimeMillis())
        _settings.value = value
        write(SETTINGS, Settings.serializer(), value)
    }

    /** Used by restore; keeps the backup's own `updatedAt`. */
    fun replaceSettings(value: Settings) = synchronized(lock) {
        _settings.value = value
        write(SETTINGS, Settings.serializer(), value)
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

    fun settingsJson(): String = json.encodeToString(Settings.serializer(), _settings.value)

    fun meta(taskId: String): TaskMeta? = _settings.value.metas[taskId]
    fun listColor(listId: String): String = _settings.value.lists[listId]?.color ?: DEFAULT_LIST_COLOR
    fun listTitle(listId: String): String = _cache.value.lists.firstOrNull { it.id == listId }?.title.orEmpty()

    fun putMeta(meta: TaskMeta) = updateSettings { it.copy(metas = it.metas + (meta.taskId to meta)) }

    fun setListColor(listId: String, color: String) = updateSettings {
        it.copy(lists = it.lists + (listId to ListSetting(listId, color)))
    }

    fun setListOrder(ids: List<String>) {
        updateSettings { it.copy(listOrder = ids) }
        updateCache { it }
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
        tmp.renameTo(File(dir, name))
    }

    private const val SETTINGS = "settings.json"
    private const val CACHE = "cache.json"
    private const val LOCAL = "local.json"
}
