package jp.todocolor.desktop.platform

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER

/** Per-user registry entries; nothing here needs administrator rights. */
object WindowsRegistry {
    const val APP_ID = "jp.todocolor.desktop"
    const val URI_SCHEME = "todocolor"
    private const val RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val RUN_VALUE = "TodoColor"

    /**
     * Lets toasts show "TodoColor" as their sender and route button presses back to the app
     * through todocolor:// links. Only possible from the installed copy, which has a launcher.
     */
    fun registerForNotifications(iconPath: String?) = runCatching {
        val aumid = "Software\\Classes\\AppUserModelId\\$APP_ID"
        Advapi32Util.registryCreateKey(HKEY_CURRENT_USER, aumid)
        Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, aumid, "DisplayName", "TodoColor")
        if (iconPath != null) Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, aumid, "IconUri", iconPath)

        val launcher = AppDirs.launcher ?: return@runCatching
        val scheme = "Software\\Classes\\$URI_SCHEME"
        Advapi32Util.registryCreateKey(HKEY_CURRENT_USER, "$scheme\\shell\\open\\command")
        Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, scheme, "", "URL:TodoColor")
        Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, scheme, "URL Protocol", "")
        Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, "$scheme\\shell\\open\\command", "", "\"$launcher\" \"%1\"")
    }

    var startsWithWindows: Boolean
        get() = runCatching { Advapi32Util.registryValueExists(HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE) }.getOrDefault(false)
        set(enabled) {
            runCatching {
                if (enabled) {
                    val launcher = AppDirs.launcher ?: return
                    Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE, "\"$launcher\" --background")
                } else if (Advapi32Util.registryValueExists(HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE)) {
                    Advapi32Util.registryDeleteValue(HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE)
                }
            }
        }
}
