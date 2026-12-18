package jp.todocolor.core.sync

import jp.todocolor.core.model.DeviceInfo
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.Settings
import jp.todocolor.core.remote.GoogleApis
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.time.ServerClock

/**
 * Keeps settings.json in step with one file in Drive's hidden appDataFolder. Each pass pulls and
 * merges before anything else runs, and pushes the merged result at the end if it differs.
 *
 * Two devices pushing at the same moment can overwrite each other's upload, but each keeps its
 * own newer items locally and pushes them again on its next pass, so the file still converges.
 */
object SettingsSync {
    private const val FILE_NAME = "todocolor-backup.json"
    private const val HEARTBEAT_MS = 60 * 60 * 1000L

    private var fileId: String? = null
    private var lastPushed: Settings? = null

    /** Merges the Drive copy into the local settings and records this device's heartbeat. */
    suspend fun pull(api: GoogleApis, deviceName: String, type: DeviceType) {
        val files = api.drive.findAppDataFiles(FILE_NAME)
        fileId = files.firstOrNull()
        // Older versions left one file per backup; keep only the newest.
        files.drop(1).forEach { api.drive.delete(it) }

        val remote = fileId?.let { decode(api.drive.download(it)) }
        val merged = if (remote == null) AppStore.settings.value else SettingsMerge.merge(AppStore.settings.value, remote)
        lastPushed = remote
        AppStore.replaceSettings(withHeartbeat(merged, deviceName, type))
    }

    suspend fun push(api: GoogleApis) {
        val current = AppStore.settings.value
        if (current == lastPushed) return
        val content = AppStore.json.encodeToString(Settings.serializer(), current)
        val id = fileId
        if (id == null) fileId = api.drive.uploadAppData(FILE_NAME, content) else api.drive.updateContent(id, content)
        lastPushed = current
    }

    /** Replaces local settings with the Drive copy (the "overwrite from Drive" action). */
    suspend fun overwriteFromDrive(api: GoogleApis): Boolean {
        val id = api.drive.findAppDataFiles(FILE_NAME).firstOrNull() ?: return false
        val remote = decode(api.drive.download(id)) ?: return false
        AppStore.replaceSettings(remote)
        fileId = id
        lastPushed = remote
        return true
    }

    private fun withHeartbeat(settings: Settings, name: String, type: DeviceType): Settings {
        val id = AppStore.deviceId
        val now = ServerClock.now()
        val known = settings.devices[id]
        if (known != null && known.name == name && now - known.lastSeen < HEARTBEAT_MS) return settings
        return settings.copy(devices = settings.devices + (id to DeviceInfo(name, type, now)))
    }

    private fun decode(text: String): Settings? =
        runCatching { AppStore.json.decodeFromString(Settings.serializer(), text) }.getOrNull()
}
