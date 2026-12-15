package jp.todocolor.app.sync

import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.Settings
import jp.todocolor.app.data.remote.GoogleApis

/** Keeps a copy of [Settings] in Drive's appDataFolder so a new device can pick it up. */
object BackupManager {
    private const val FILE_NAME = "todocolor-backup.json"

    suspend fun backupIfChanged(api: GoogleApis, force: Boolean = false) {
        val json = AppStore.settingsJson()
        val hash = json.hashCode().toString()
        if (!force && hash == AppStore.local.value.lastBackupHash) return
        val previous = api.drive.findAppDataFiles(FILE_NAME)
        api.drive.uploadAppData(FILE_NAME, json)
        previous.forEach { api.drive.delete(it) }
        AppStore.updateLocal { it.copy(lastBackupHash = hash) }
    }

    /** Restores automatically only on a fresh install. */
    suspend fun restoreIfEmpty(api: GoogleApis) {
        val settings = AppStore.settings.value
        if (settings.metas.isEmpty() && settings.lists.isEmpty()) restore(api)
    }

    /** @return false if there is no backup. */
    suspend fun restore(api: GoogleApis): Boolean {
        val fileId = api.drive.findAppDataFiles(FILE_NAME).firstOrNull() ?: return false
        val settings = AppStore.json.decodeFromString(Settings.serializer(), api.drive.download(fileId))
        AppStore.replaceSettings(settings)
        AppStore.updateLocal { it.copy(lastBackupHash = AppStore.settingsJson().hashCode().toString()) }
        return true
    }
}
