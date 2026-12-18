package jp.todocolor.core.sync

import jp.todocolor.core.model.Settings

/**
 * Merges two copies of the shared settings item by item; the newer timestamp wins and ties go to
 * [local]. The result is the same whichever device runs it, so both converge after one round trip.
 *
 * Deleted tasks need no tombstones: a meta whose task is gone from Google Tasks is pruned on every
 * device after the merge.
 */
object SettingsMerge {

    fun merge(local: Settings, remote: Settings): Settings = Settings(
        lists = mergeBy(local.lists, remote.lists) { it.updatedAt },
        metas = mergeBy(local.metas, remote.metas) { it.updatedAt },
        listOrder = if (remote.listOrderUpdatedAt > local.listOrderUpdatedAt) remote.listOrder else local.listOrder,
        listOrderUpdatedAt = maxOf(local.listOrderUpdatedAt, remote.listOrderUpdatedAt),
        mainDevice = listOfNotNull(local.mainDevice, remote.mainDevice).maxByOrNull { it.updatedAt },
        devices = mergeBy(local.devices, remote.devices) { it.lastSeen },
        updatedAt = maxOf(local.updatedAt, remote.updatedAt),
    )

    private inline fun <V> mergeBy(local: Map<String, V>, remote: Map<String, V>, stamp: (V) -> Long): Map<String, V> {
        val result = local.toMutableMap()
        for ((key, theirs) in remote) {
            val ours = result[key]
            if (ours == null || stamp(theirs) > stamp(ours)) result[key] = theirs
        }
        return result
    }
}
