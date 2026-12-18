package jp.todocolor.core.model

import kotlinx.serialization.Serializable

/** Device-only state; never leaves the device. */
@Serializable
data class LocalState(
    val deviceId: String? = null,
    val loggedIn: Boolean = false,
    val needsLogin: Boolean = false,
    val lastSync: Long = 0,
    val lastError: String? = null,
    val restoreChecked: Boolean = false,
    val notifications: NotificationPrefs? = null,
    val scheduledAlarms: List<Int> = emptyList(),
    /** App widget id -> list id, or [WIDGET_ALL_LISTS]. */
    val widgetLists: Map<String, String> = emptyMap(),
    val selectedList: String? = null,
)

const val WIDGET_ALL_LISTS = "__all__"
