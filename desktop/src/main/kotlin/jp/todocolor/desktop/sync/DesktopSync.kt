package jp.todocolor.desktop.sync

import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.remote.NeedsLoginException
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.sync.SyncCore
import jp.todocolor.desktop.auth.DesktopAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.InetAddress

/**
 * Syncs every five minutes while the app runs, right after each change, and right after the PC
 * wakes up (noticed as a gap in the timer).
 */
class DesktopSync(private val scope: CoroutineScope, private val afterSync: () -> Unit) {
    private val mutex = Mutex()
    private val core = SyncCore(deviceName = computerName(), deviceType = DeviceType.DESKTOP)
    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()
    private var loop: Job? = null

    fun start() {
        loop?.cancel()
        loop = scope.launch {
            var last = System.currentTimeMillis()
            syncNow()
            while (isActive) {
                delay(TICK_MS)
                val now = System.currentTimeMillis()
                val woke = now - last > TICK_MS * 3
                if (woke || now - AppStore.local.value.lastSync >= INTERVAL_MS) syncNow()
                last = now
            }
        }
    }

    fun syncNow(): Job = scope.launch {
        if (!AppStore.local.value.loggedIn) return@launch
        mutex.withLock {
            _syncing.value = true
            try {
                DesktopAuth.withApis { core.runPass(it) }
                AppStore.updateLocal { it.copy(lastSync = System.currentTimeMillis(), lastError = null) }
            } catch (e: NeedsLoginException) {
                AppStore.updateLocal { it.copy(needsLogin = true, lastError = "ログインが切れました。もう一度ログインしてください") }
            } catch (e: Exception) {
                AppStore.updateLocal { it.copy(lastError = "同期できませんでした: ${e.message}") }
            } finally {
                _syncing.value = false
                afterSync()
            }
        }
    }

    private companion object {
        const val TICK_MS = 30_000L
        const val INTERVAL_MS = 5 * 60_000L

        fun computerName(): String =
            System.getenv("COMPUTERNAME")?.takeIf { it.isNotBlank() }
                ?: runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("パソコン")
    }
}
