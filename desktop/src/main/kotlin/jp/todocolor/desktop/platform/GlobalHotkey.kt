package jp.todocolor.desktop.platform

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinUser
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * A system-wide shortcut through RegisterHotKey. The hotkey belongs to the thread that registered
 * it, so registration and the message loop live on one dedicated thread.
 */
class GlobalHotkey(private val onPressed: () -> Unit) {
    private var loop: Thread? = null
    @Volatile private var threadId = 0

    data class Combo(val modifiers: Int, val keyCode: Int, val label: String)

    /** @return false if another app already owns the combination. */
    fun register(combo: Combo): Boolean {
        unregister()
        var registered = false
        val ready = CountDownLatch(1)
        loop = thread(isDaemon = true, name = "global-hotkey") {
            threadId = Kernel32.INSTANCE.GetCurrentThreadId()
            registered = User32.INSTANCE.RegisterHotKey(null, HOTKEY_ID, combo.modifiers or MOD_NOREPEAT, combo.keyCode)
            ready.countDown()
            if (!registered) return@thread
            val msg = WinUser.MSG()
            while (User32.INSTANCE.GetMessage(msg, null, 0, 0) > 0) {
                if (msg.message == WinUser.WM_HOTKEY) onPressed()
            }
            User32.INSTANCE.UnregisterHotKey(null, HOTKEY_ID)
        }
        ready.await(2, TimeUnit.SECONDS)
        return registered
    }

    fun unregister() {
        val id = threadId
        if (loop?.isAlive == true && id != 0) User32.INSTANCE.PostThreadMessage(id, WinUser.WM_QUIT, null, null)
        loop = null
        threadId = 0
    }

    companion object {
        private const val HOTKEY_ID = 1
        private const val MOD_ALT = 0x0001
        private const val MOD_CONTROL = 0x0002
        private const val MOD_SHIFT = 0x0004
        private const val MOD_NOREPEAT = 0x4000

        val DEFAULT = Combo(MOD_CONTROL or MOD_ALT, 'T'.code, "Ctrl + Alt + T")

        val CHOICES = listOf(
            DEFAULT,
            Combo(MOD_CONTROL or MOD_ALT, 'N'.code, "Ctrl + Alt + N"),
            Combo(MOD_CONTROL or MOD_SHIFT, 'T'.code, "Ctrl + Shift + T"),
            Combo(MOD_ALT or MOD_SHIFT, 'T'.code, "Alt + Shift + T"),
        )
    }
}
