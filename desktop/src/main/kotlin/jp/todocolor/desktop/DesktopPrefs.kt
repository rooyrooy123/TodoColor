package jp.todocolor.desktop

import jp.todocolor.core.store.AppStore
import jp.todocolor.desktop.platform.AppDirs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.io.File

/** A reminder held back by quiet hours or snoozed, waiting for [at]. */
@Serializable
data class PendingReminder(val taskId: String, val index: Int, val at: Long)

/** Settings that only make sense on the PC. */
@Serializable
data class DesktopPrefs(
    val startHidden: Boolean = true,
    val hotkey: Int = 0,
    val lastReminderCheck: Long = 0,
    val pending: List<PendingReminder> = emptyList(),
)

object DesktopPrefsStore {
    private val file = File(AppDirs.data, "desktop.json")
    private val state = MutableStateFlow(
        runCatching { AppStore.json.decodeFromString(DesktopPrefs.serializer(), file.readText()) }.getOrDefault(DesktopPrefs()),
    )
    val prefs: StateFlow<DesktopPrefs> = state.asStateFlow()

    @Synchronized
    fun update(transform: (DesktopPrefs) -> DesktopPrefs) {
        state.value = transform(state.value)
        file.writeText(AppStore.json.encodeToString(DesktopPrefs.serializer(), state.value))
    }
}
