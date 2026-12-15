package jp.todocolor.app.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.CachedTask
import jp.todocolor.app.data.model.DEFAULT_LIST_COLOR
import jp.todocolor.app.data.repository.TaskRepository
import jp.todocolor.app.sync.SyncEngine
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.ui.common.ColorDot
import jp.todocolor.app.ui.common.GoogleSignInLauncher
import jp.todocolor.app.ui.edit.TaskEditActivity
import jp.todocolor.app.ui.settings.SettingsActivity
import jp.todocolor.app.ui.theme.TodoColorTheme
import jp.todocolor.app.util.TaskFormatter
import jp.todocolor.app.util.taskOrder
import jp.todocolor.app.widget.TodoWidget
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    private var syncing by mutableStateOf(false)
    private var loginError by mutableStateOf<String?>(null)

    private val signIn = GoogleSignInLauncher(this) { success, message ->
        loginError = message
        if (success) syncNow()
    }

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { TodoColorTheme { MainScreen() } }
    }

    override fun onStart() {
        super.onStart()
        if (AppStore.local.value.loggedIn) syncNow()
    }

    private fun syncNow() {
        if (syncing) return
        syncing = true
        lifecycleScope.launch {
            SyncEngine.sync(this@MainActivity)
            syncing = false
        }
    }

    private fun openEditor(listId: String?, taskId: String? = null) {
        startActivity(TaskEditActivity.intent(this, listId, taskId))
    }

    private fun toggleCompleted(task: CachedTask) {
        val completed = !task.completed
        TaskRepository.markCompletedLocally(task.listId, task.id, completed)
        TodoWidget.updateAll(this)
        SyncScheduler.setCompleted(this, task.listId, task.id, completed)
        Toast.makeText(this, if (completed) "完了にしました" else "未完了に戻しました", Toast.LENGTH_SHORT).show()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MainScreen() {
        val local by AppStore.local.collectAsStateWithLifecycle()
        val cache by AppStore.cache.collectAsStateWithLifecycle()
        val settings by AppStore.settings.collectAsStateWithLifecycle()

        val selected = cache.lists.firstOrNull { it.id == local.selectedList }?.id ?: cache.lists.firstOrNull()?.id
        var showCompleted by remember { mutableStateOf(false) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("TodoColor") },
                    actions = {
                        IconButton(onClick = ::syncNow, enabled = local.loggedIn) {
                            Icon(Icons.Default.Refresh, "今すぐ同期")
                        }
                        IconButton(onClick = { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }) {
                            Icon(Icons.Default.Settings, "設定")
                        }
                    },
                )
            },
            floatingActionButton = {
                if (local.loggedIn && selected != null) {
                    FloatingActionButton(onClick = { openEditor(selected) }) { Icon(Icons.Default.Add, "タスクを追加") }
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (syncing) LinearProgressIndicator(Modifier.fillMaxWidth())

                if (!local.loggedIn || local.needsLogin) {
                    LoginCard(expired = local.needsLogin)
                    return@Column
                }

                SyncStatus(local.lastSync, local.lastError)

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(cache.lists, key = { it.id }) { list ->
                        FilterChip(
                            selected = list.id == selected,
                            onClick = { AppStore.updateLocal { it.copy(selectedList = list.id) } },
                            label = { Text(list.title) },
                            leadingIcon = { ColorDot(AppStore.listColor(list.id)) },
                        )
                    }
                }

                val tasks = cache.tasks.filter { it.listId == selected && it.title.isNotBlank() }
                val open = tasks.filterNot { it.completed }.sortedWith(taskOrder(settings.metas))
                val completed = tasks.filter { it.completed && !it.hidden }.sortedByDescending { it.due.orEmpty() }
                val color = selected?.let(AppStore::listColor) ?: DEFAULT_LIST_COLOR

                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)) {
                    if (open.isEmpty()) {
                        item {
                            Text(
                                "未完了のタスクはありません",
                                Modifier.padding(24.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(open, key = { it.id }) { task ->
                        val meta = settings.metas[task.id]
                        TaskRow(
                            label = TaskFormatter.label(task, meta),
                            color = color,
                            checked = false,
                            onCheckedChange = { toggleCompleted(task) },
                            onClick = { openEditor(task.listId, task.id) },
                            notes = task.notes,
                            overdue = task.isOverdue(meta),
                            hasReminder = task.due != null && !meta?.reminders.isNullOrEmpty(),
                            repeats = meta?.recurrence != null,
                        )
                    }
                    if (completed.isNotEmpty()) {
                        item {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { showCompleted = !showCompleted }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("完了済み（${completed.size}）", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.weight(1f))
                                Icon(if (showCompleted) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                            }
                        }
                        if (showCompleted) {
                            items(completed, key = { "done-" + it.id }) { task ->
                                TaskRow(
                                    label = TaskFormatter.label(task, settings.metas[task.id]),
                                    color = color,
                                    checked = true,
                                    onCheckedChange = { toggleCompleted(task) },
                                    onClick = { openEditor(task.listId, task.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun LoginCard(expired: Boolean) {
        Card(
            Modifier.padding(16.dp).fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (expired) "ログインが切れました" else "Google にログイン", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Google ToDo・カレンダー・ドライブ（設定のバックアップ）を使うために、Google アカウントでログインしてください。\n" +
                        "「Google はこのアプリを確認していません」と出たら、「詳細」→「TodoColor（安全ではないページ）に移動」を選んでください。",
                )
                Button(onClick = signIn::launch) { Text(if (expired) "再ログイン" else "Google でログイン") }
                loginError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }

    @Composable
    private fun SyncStatus(lastSync: Long, error: String?) {
        val text = when {
            error != null -> error
            lastSync > 0 -> "最終同期 " + SYNC_TIME_FORMAT.format(Instant.ofEpochMilli(lastSync).atZone(ZoneId.systemDefault()))
            else -> "まだ同期していません"
        }
        Text(
            text,
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    private companion object {
        val SYNC_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d H:mm")
    }
}
