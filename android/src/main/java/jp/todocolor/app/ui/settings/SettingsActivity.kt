package jp.todocolor.app.ui.settings

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import jp.todocolor.app.data.remote.GoogleAuth
import jp.todocolor.app.notification.ReminderScheduler
import jp.todocolor.app.sync.SyncEngine
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.ui.common.ColorDot
import jp.todocolor.app.ui.common.GoogleSignInLauncher
import jp.todocolor.app.ui.theme.TodoColorTheme
import jp.todocolor.app.widget.TodoWidget
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.NotificationPrefs
import jp.todocolor.core.repository.TaskRepository
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.sync.SettingsSync
import jp.todocolor.core.util.ColorUtils
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {

    private val repository by lazy { TaskRepository(GoogleAuth.access(this)) }
    private var busy by mutableStateOf(false)

    private val signIn = GoogleSignInLauncher(this) { success, message ->
        toast(if (success) "ログインしました" else message ?: "ログインできませんでした")
        if (success) SyncScheduler.syncNow(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TodoColorTheme { SettingsScreen() } }
    }

    private fun toast(message: String, long: Boolean = false) =
        Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

    /** Runs a remote operation with a progress bar, then refreshes widgets and syncs. */
    private fun runRemote(successMessage: String, block: suspend () -> Unit) {
        busy = true
        lifecycleScope.launch {
            try {
                block()
                TodoWidget.updateAll(this@SettingsActivity)
                SyncScheduler.syncNow(this@SettingsActivity)
                toast(successMessage)
            } catch (e: TaskRepository.DefaultListException) {
                toast("最初のリスト（マイタスク）は削除できません", long = true)
            } catch (e: Exception) {
                toast("失敗しました: ${e.message}", long = true)
            } finally {
                busy = false
            }
        }
    }

    private sealed interface Dialog {
        data class Color(val listId: String) : Dialog
        data class Rename(val listId: String) : Dialog
        data object AddList : Dialog
        data class DeleteList(val listId: String) : Dialog
        data object Restore : Dialog
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SettingsScreen() {
        val cache by AppStore.cache.collectAsStateWithLifecycle()
        val settings by AppStore.settings.collectAsStateWithLifecycle()
        var dialog by remember { mutableStateOf<Dialog?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("設定") },
                    navigationIcon = {
                        IconButton(onClick = ::finish) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "戻る") }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

                SectionTitle("リスト")
                Text(
                    "色の丸をタップすると色を変えられます。名前のあたりを長押ししたまま上下に動かすと、並びを入れ替えられます",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cache.lists.isEmpty()) Text("ログインして同期すると、リストが表示されます")

                ReorderableListColumn(
                    ids = cache.lists.map { it.id },
                    onReorder = { order ->
                        AppStore.setListOrder(order)
                        TodoWidget.updateAll(this@SettingsActivity)
                    },
                ) { id ->
                    val title = cache.lists.firstOrNull { it.id == id }?.title.orEmpty()
                    val color = settings.lists[id]?.color ?: AppStore.listColor(id)
                    Icon(
                        Icons.Default.DragHandle,
                        "並べ替え",
                        Modifier.padding(start = 4.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { dialog = Dialog.Color(id) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ColorDot(color, size = 26.dp)
                        ColorDot(ColorUtils.lighten(color), Modifier.padding(start = 4.dp))
                    }
                    Text(title, Modifier.padding(start = 8.dp).weight(1f))
                    IconButton(onClick = { dialog = Dialog.Rename(id) }, enabled = !busy) {
                        Icon(Icons.Default.Edit, "名前を変える")
                    }
                    IconButton(onClick = { dialog = Dialog.DeleteList(id) }, enabled = !busy) {
                        Icon(Icons.Default.Delete, "削除")
                    }
                }
                OutlinedButton(onClick = { dialog = Dialog.AddList }, enabled = !busy && cache.lists.isNotEmpty()) {
                    Icon(Icons.Default.Add, null)
                    Text(" リストを追加")
                }

                HorizontalDivider()
                SectionTitle("このスマホの通知")
                val local by AppStore.local.collectAsStateWithLifecycle()
                PhoneNotificationSection(local.notifications ?: NotificationPrefs.defaultsFor(DeviceType.ANDROID)) { prefs ->
                    AppStore.updateLocal { it.copy(notifications = prefs) }
                    ReminderScheduler.scheduleAll(this@SettingsActivity)
                }

                HorizontalDivider()
                SectionTitle("メイン端末")
                MainDeviceSection(settings)

                HorizontalDivider()
                SectionTitle("パソコンとの同期")
                Text(
                    "色・事前通知・繰り返しなどの設定は Google ドライブ（アプリ専用の見えない場所）に保存され、パソコン版と同期されます。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy, onClick = {
                        runRemote("同期しました") { SyncEngine.sync(this@SettingsActivity) }
                    }) { Text("今すぐ同期") }
                    OutlinedButton(enabled = !busy, onClick = { dialog = Dialog.Restore }) { Text("ドライブの内容で上書き") }
                }

                HorizontalDivider()
                SectionTitle("アカウント")
                OutlinedButton(onClick = signIn::launch) { Text("Google にログインし直す") }
            }
        }

        val dismiss = { dialog = null }
        when (val d = dialog) {
            null -> Unit
            is Dialog.Color -> ColorPickerDialog(
                listTitle = AppStore.listTitle(d.listId),
                initial = AppStore.listColor(d.listId),
                onDismiss = dismiss,
                onConfirm = { hex ->
                    AppStore.setListColor(d.listId, hex)
                    TodoWidget.updateAll(this)
                    SyncScheduler.syncNow(this)
                    dialog = null
                },
            )
            Dialog.AddList -> NameDialog("リストを追加", "", dismiss) { name ->
                dialog = null
                runRemote("「$name」を追加しました") { repository.addList(name) }
            }
            is Dialog.Rename -> NameDialog("リストの名前を変える", AppStore.listTitle(d.listId), dismiss) { name ->
                dialog = null
                runRemote("名前を変えました") { repository.renameList(d.listId, name) }
            }
            is Dialog.DeleteList -> ConfirmDialog(
                title = "「${AppStore.listTitle(d.listId)}」を削除しますか？",
                message = "このリストの中のタスクも、Google ToDo からすべて削除されます。元には戻せません。",
                confirmLabel = "削除する",
                onDismiss = dismiss,
            ) {
                dialog = null
                runRemote("削除しました") { repository.deleteList(d.listId) }
            }
            Dialog.Restore -> ConfirmDialog(
                title = "ドライブの内容で上書きしますか？",
                message = "このスマホの色・事前通知・お気に入り・繰り返しの設定が、ドライブに保存されている内容に置き換わります。",
                confirmLabel = "上書きする",
                onDismiss = dismiss,
            ) {
                dialog = null
                runRemote("上書きしました") {
                    val restored = GoogleAuth.withApis(this@SettingsActivity) { SettingsSync.overwriteFromDrive(it) }
                    check(restored) { "ドライブに設定が見つかりません" }
                    SyncEngine.sync(this@SettingsActivity)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("リスト名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}
