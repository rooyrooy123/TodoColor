package jp.todocolor.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ListSetting(
    val listId: String,
    val color: String = DEFAULT_LIST_COLOR,
    val updatedAt: Long = 0,
)

@Serializable
enum class DeviceType { ANDROID, DESKTOP }

@Serializable
data class DeviceInfo(
    val name: String,
    val type: DeviceType,
    /** Last time this device synced; refreshed at most hourly to keep the shared file quiet. */
    val lastSeen: Long = 0,
)

@Serializable
data class MainDevice(val deviceId: String, val updatedAt: Long = 0)

/**
 * Everything shared between devices through Drive. Each part carries its own timestamp so that
 * two devices editing different things never overwrite each other (see SettingsMerge).
 */
@Serializable
data class Settings(
    val lists: Map<String, ListSetting> = emptyMap(),
    val metas: Map<String, TaskMeta> = emptyMap(),
    /** Google Tasks has no list ordering, so it lives here. */
    val listOrder: List<String> = emptyList(),
    val listOrderUpdatedAt: Long = 0,
    /** The device that creates recurring occurrences and writes the calendars. Null: the phone. */
    val mainDevice: MainDevice? = null,
    val devices: Map<String, DeviceInfo> = emptyMap(),
    val updatedAt: Long = 0,
)

const val DEFAULT_LIST_COLOR = "#4285F4"
