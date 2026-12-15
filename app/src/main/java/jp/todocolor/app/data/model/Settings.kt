package jp.todocolor.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ListSetting(
    val listId: String,
    val color: String = DEFAULT_LIST_COLOR,
)

/** Everything that gets backed up to Drive. */
@Serializable
data class Settings(
    val lists: Map<String, ListSetting> = emptyMap(),
    val metas: Map<String, TaskMeta> = emptyMap(),
    /** Google Tasks has no list ordering, so it lives here. */
    val listOrder: List<String> = emptyList(),
    val updatedAt: Long = 0,
)

const val DEFAULT_LIST_COLOR = "#4285F4"
