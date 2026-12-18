package jp.todocolor.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import jp.todocolor.desktop.ui.resourcePainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import jp.todocolor.core.store.AppStore
import jp.todocolor.desktop.platform.AppDirs
import jp.todocolor.desktop.platform.GlobalHotkey
import jp.todocolor.desktop.platform.SingleInstance
import jp.todocolor.desktop.platform.WindowsRegistry
import jp.todocolor.desktop.ui.MainScreen
import jp.todocolor.desktop.ui.QuickAddBox
import jp.todocolor.desktop.ui.SettingsScreen
import jp.todocolor.desktop.ui.TodayPopup
import jp.todocolor.desktop.ui.TodoColorTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.swing.Swing
import java.awt.GraphicsEnvironment
import java.awt.Window as AwtWindow
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.io.File
import javax.swing.SwingUtilities

fun main(args: Array<String>) {
    val instance = SingleInstance.claim(args.toList()) ?: return
    AppStore.init(AppDirs.data)
    WindowsRegistry.registerForNotifications(exportIcon())

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Swing)
    val app = AppController(scope)
    val launchedAtLogin = "--background" in args
    app.mainWindowVisible = !(launchedAtLogin && DesktopPrefsStore.prefs.value.startHidden)
    args.filter { it.startsWith("${WindowsRegistry.URI_SCHEME}://") }.forEach(app::handleUri)

    instance.listen { messages ->
        SwingUtilities.invokeLater {
            messages.forEach { message ->
                if (message.startsWith("${WindowsRegistry.URI_SCHEME}://")) app.handleUri(message) else app.mainWindowVisible = true
            }
        }
    }

    val hotkey = GlobalHotkey { SwingUtilities.invokeLater { app.quickAddVisible = true } }
    hotkey.register(GlobalHotkey.CHOICES.getOrElse(DesktopPrefsStore.prefs.value.hotkey) { GlobalHotkey.DEFAULT })

    app.sync.start()
    app.reminders.start()

    application(exitProcessOnExit = true) {
        // The application scope has no lifecycle owner (only windows do), so plain collectAsState here.
        val local by AppStore.local.collectAsState()
        val overdue = AppStore.cache.collectAsState().value.tasks.any { it.isOverdue(AppStore.meta(it.id)) && !it.completed }

        Tray(
            icon = resourcePainter(if (overdue) "tray-alert.png" else "tray.png"),
            tooltip = "TodoColor",
            onAction = { app.todayVisible = !app.todayVisible },
            menu = {
                Item("開く", onClick = { app.mainWindowVisible = true })
                Item("すばやく追加", onClick = { app.quickAddVisible = true }, enabled = local.loggedIn)
                Item("今すぐ同期", onClick = { app.sync.syncNow() }, enabled = local.loggedIn)
                Separator()
                Item("終了", onClick = {
                    hotkey.unregister()
                    exitApplication()
                })
            },
        )

        if (app.mainWindowVisible) {
            Window(
                onCloseRequest = { app.mainWindowVisible = false },
                title = "TodoColor",
                icon = resourcePainter("icon.png"),
                state = rememberWindowState(size = DpSize(1120.dp, 780.dp)),
            ) {
                TodoColorTheme { MainScreen(app) }
            }
        }

        if (app.settingsVisible) {
            Window(
                onCloseRequest = { app.settingsVisible = false },
                title = "TodoColor の設定",
                icon = resourcePainter("icon.png"),
                state = rememberWindowState(size = DpSize(640.dp, 820.dp)),
            ) {
                TodoColorTheme {
                    SettingsScreen(app) { index ->
                        val combo = GlobalHotkey.CHOICES[index]
                        if (hotkey.register(combo)) DesktopPrefsStore.update { it.copy(hotkey = index) }
                    }
                }
            }
        }

        if (app.quickAddVisible && local.loggedIn) {
            Window(
                onCloseRequest = { app.quickAddVisible = false },
                title = "すばやく追加",
                undecorated = true,
                transparent = true,
                alwaysOnTop = true,
                resizable = false,
                state = rememberWindowState(size = DpSize(620.dp, 118.dp), position = WindowPosition(Alignment.TopCenter)),
            ) {
                LaunchedEffect(Unit) {
                    window.toFront()
                    window.requestFocus()
                }
                CloseOnFocusLoss(window) { app.quickAddVisible = false }
                TodoColorTheme { QuickAddBox(app) { app.quickAddVisible = false } }
            }
        }

        if (app.todayVisible) {
            val bounds = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
            Window(
                onCloseRequest = { app.todayVisible = false },
                title = "今日のタスク",
                undecorated = true,
                transparent = true,
                alwaysOnTop = true,
                resizable = false,
                state = rememberWindowState(
                    size = DpSize(360.dp, 460.dp),
                    position = WindowPosition((bounds.x + bounds.width - 372).dp, (bounds.y + bounds.height - 472).dp),
                ),
            ) {
                LaunchedEffect(Unit) { window.toFront() }
                CloseOnFocusLoss(window) { app.todayVisible = false }
                TodoColorTheme { TodayPopup(app) }
            }
        }
    }
}

@Composable
private fun CloseOnFocusLoss(window: AwtWindow, onClose: () -> Unit) {
    DisposableEffect(window) {
        val listener = object : WindowFocusListener {
            override fun windowGainedFocus(e: WindowEvent) = Unit
            override fun windowLostFocus(e: WindowEvent) = onClose()
        }
        window.addWindowFocusListener(listener)
        onDispose { window.removeWindowFocusListener(listener) }
    }
}

/** Toasts need the icon as a file on disk. */
private fun exportIcon(): String? = runCatching {
    val target = File(AppDirs.data, "icon.png")
    if (!target.exists()) {
        Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")?.use { input -> target.outputStream().use(input::copyTo) }
    }
    target.absolutePath
}.getOrNull()

