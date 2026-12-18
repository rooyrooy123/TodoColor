package jp.todocolor.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.todocolor.core.store.AppStore
import jp.todocolor.desktop.AppController
import jp.todocolor.desktop.auth.DesktopAuth

@Composable
fun MainScreen(app: AppController) {
    val local by AppStore.local.collectAsStateWithLifecycle()
    val cache by AppStore.cache.collectAsStateWithLifecycle()
    val settings by AppStore.settings.collectAsStateWithLifecycle()
    val syncing by app.sync.syncing.collectAsStateWithLifecycle()

    if (!local.loggedIn || local.needsLogin || !DesktopAuth.hasClient) {
        SignInScreen(app, expired = local.needsLogin)
        return
    }

    Row(Modifier.fillMaxSize()) {
        Sidebar(cache, local, app.selection, syncing, app::select, { app.sync.syncNow() }, { app.settingsVisible = true })
        VerticalRule()
        Row(Modifier.weight(1f)) {
            Box(Modifier.weight(1f)) {
                TaskListPane(
                    tasks = cache.tasks,
                    metas = settings.metas,
                    selection = app.selection,
                    onAdd = { app.openNew() },
                    onOpen = { app.open(it.id) },
                    onToggle = { app.setCompleted(it, !it.completed) },
                )
            }
            val width = with(LocalDensity.current) { 420.dp.roundToPx() }
            AnimatedVisibility(
                visible = app.editor != null,
                enter = slideInHorizontally(tween(180)) { width },
                exit = slideOutHorizontally(tween(140)) { width },
            ) {
                app.editor?.let { TaskEditorPanel(app, it) }
            }
        }
    }
}

