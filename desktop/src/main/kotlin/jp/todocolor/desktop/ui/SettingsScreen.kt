package jp.todocolor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.todocolor.core.model.AlertStyle
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.MainDevice
import jp.todocolor.core.model.NotificationPrefs
import jp.todocolor.core.model.QuietBehavior
import jp.todocolor.core.model.QuietHours
import jp.todocolor.core.model.ReminderFilter
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.sync.MainDevicePolicy
import jp.todocolor.core.sync.SettingsSync
import jp.todocolor.core.time.ServerClock
import jp.todocolor.core.util.ColorUtils
import jp.todocolor.core.util.strikethrough
import jp.todocolor.desktop.AppController
import jp.todocolor.desktop.DesktopPrefsStore
import jp.todocolor.desktop.auth.DesktopAuth
import jp.todocolor.desktop.platform.AppDirs
import jp.todocolor.desktop.platform.GlobalHotkey
import jp.todocolor.desktop.platform.WindowsRegistry
import kotlinx.coroutines.launch

private sealed interface SettingsDialog {
    data class Color(val listId: String) : SettingsDialog
    data class Rename(val listId: String) : SettingsDialog
    data object AddList : SettingsDialog
    data class DeleteList(val listId: String) : SettingsDialog
    data object Overwrite : SettingsDialog
    data class QuietTime(val start: Boolean) : SettingsDialog
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(app: AppController, onHotkeyChange: (Int) -> Unit) {
    val local by AppStore.local.collectAsStateWithLifecycle()
    val settings by AppStore.settings.collectAsStateWithLifecycle()
    val cache by AppStore.cache.collectAsStateWithLifecycle()
    val desktop by DesktopPrefsStore.prefs.collectAsStateWithLifecycle()
    val prefs = local.notifications ?: NotificationPrefs.defaultsFor(DeviceType.DESKTOP)
    val setPrefs = { p: NotificationPrefs -> AppStore.updateLocal { it.copy(notifications = p) } }
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var startsWithWindows by remember { mutableStateOf(WindowsRegistry.startsWithWindows) }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().background(Palette.paper).verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Text("設定", style = Type.title)
        notice?.let { Text(it, style = Type.small.copy(color = Palette.pencil)) }

        Group("このパソコンの通知", "スマホの通知とは別に決められます。") {
            SwitchRow("このパソコンで通知する", prefs.enabled) { setPrefs(prefs.copy(enabled = it)) }
            if (prefs.enabled) {
                Labeled("出し方") {
                    Chip("音あり", prefs.style == AlertStyle.SOUND) { setPrefs(prefs.copy(style = AlertStyle.SOUND)) }
                    Chip("音なし", prefs.style == AlertStyle.SILENT) { setPrefs(prefs.copy(style = AlertStyle.SILENT)) }
                    Chip("通知センターに入れるだけ", prefs.style == AlertStyle.LIST_ONLY) { setPrefs(prefs.copy(style = AlertStyle.LIST_ONLY)) }
                }
                Labeled("出す通知") {
                    Chip("すべて", prefs.filter == ReminderFilter.ALL) { setPrefs(prefs.copy(filter = ReminderFilter.ALL)) }
                    Chip("お気に入りだけ", prefs.filter == ReminderFilter.FAVORITES) { setPrefs(prefs.copy(filter = ReminderFilter.FAVORITES)) }
                    Chip("当日の通知だけ", prefs.filter == ReminderFilter.DUE_TODAY) { setPrefs(prefs.copy(filter = ReminderFilter.DUE_TODAY)) }
                }
                SwitchRow("通知しない時間帯", prefs.quietHours != null) { on -> setPrefs(prefs.copy(quietHours = if (on) QuietHours() else null)) }
                prefs.quietHours?.let { quiet ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ValueButton(quiet.start, { dialog = SettingsDialog.QuietTime(start = true) })
                        Text("〜", style = Type.body)
                        ValueButton(quiet.end, { dialog = SettingsDialog.QuietTime(start = false) })
                    }
                    Labeled("この時間帯に来た通知") {
                        Chip("出さない", prefs.quietBehavior == QuietBehavior.DROP) { setPrefs(prefs.copy(quietBehavior = QuietBehavior.DROP)) }
                        Chip("終わったらまとめて出す", prefs.quietBehavior == QuietBehavior.DEFER) { setPrefs(prefs.copy(quietBehavior = QuietBehavior.DEFER)) }
                    }
                }
            }
        }

        Group("メイン端末", "繰り返しの次の回を作ることと、カレンダーへの反映は、メイン端末だけが行います。") {
            val me = AppStore.deviceId
            val mainId = MainDevicePolicy.mainDeviceId(settings)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.devices.forEach { (id, device) ->
                    val label = device.name + if (id == me) "（このパソコン）" else ""
                    Chip(label, id == mainId) { AppStore.replaceSettings(settings.copy(mainDevice = MainDevice(id, ServerClock.now()))) }
                }
            }
            if (MainDevicePolicy.role(settings, me, DeviceType.DESKTOP, ServerClock.now()) == MainDevicePolicy.Role.STANDING_IN) {
                Text("メイン端末が1日以上同期していないため、このパソコンが代わりに行っています。", style = Type.small.copy(color = Palette.overdue))
            }
        }

        Group("起動") {
            if (AppDirs.launcher != null) {
                SwitchRow("Windows の起動時に立ち上げる", startsWithWindows) {
                    WindowsRegistry.startsWithWindows = it
                    startsWithWindows = WindowsRegistry.startsWithWindows
                }
            } else {
                Text("インストールした TodoColor から設定できます。", style = Type.small.copy(color = Palette.pencil))
            }
            SwitchRow("Windows の起動時は画面を出さず、タスクトレイに置く", desktop.startHidden) { on -> DesktopPrefsStore.update { it.copy(startHidden = on) } }
        }

        Group("すばやく追加", "どの画面からでも、このキーで追加の入力欄が開きます。") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlobalHotkey.CHOICES.forEachIndexed { index, combo ->
                    Chip(combo.label, desktop.hotkey == index) { onHotkeyChange(index) }
                }
            }
        }

        Group("リスト", "スマホと同じ内容です。変えると両方に反映されます。") {
            cache.lists.forEachIndexed { index, list ->
                val hex = AppStore.listColor(list.id)
                Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(listColor(hex)).clickable { dialog = SettingsDialog.Color(list.id) },
                    )
                    Box(Modifier.padding(start = 6.dp).size(12.dp).clip(CircleShape).background(listColor(ColorUtils.lighten(hex))))
                    Text(list.title, Modifier.weight(1f).padding(start = 14.dp), style = Type.body)
                    IconButton(onClick = { move(cache.lists.map { it.id }, index, -1) }, enabled = index > 0) {
                        Icon(Icons.Outlined.KeyboardArrowUp, "上へ", tint = Palette.pencil)
                    }
                    IconButton(onClick = { move(cache.lists.map { it.id }, index, 1) }, enabled = index < cache.lists.lastIndex) {
                        Icon(Icons.Outlined.KeyboardArrowDown, "下へ", tint = Palette.pencil)
                    }
                    IconButton(onClick = { dialog = SettingsDialog.Rename(list.id) }) { Icon(Icons.Outlined.Edit, "名前を変える", tint = Palette.pencil) }
                    IconButton(onClick = { dialog = SettingsDialog.DeleteList(list.id) }) { Icon(Icons.Outlined.Delete, "削除", tint = Palette.pencil) }
                }
            }
            Chip("＋ リストを追加", false) { dialog = SettingsDialog.AddList }
        }

        Group("アカウント") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("ドライブの内容で上書き", false) { dialog = SettingsDialog.Overwrite }
                Chip("ログアウト", false) {
                    DesktopAuth.signOut()
                    app.settingsVisible = false
                }
            }
        }
    }

    val close = { dialog = null }
    when (val d = dialog) {
        null -> Unit
        is SettingsDialog.Color -> ColorDialog(AppStore.listTitle(d.listId), AppStore.listColor(d.listId), close) { hex ->
            AppStore.setListColor(d.listId, hex)
            app.sync.syncNow()
            dialog = null
        }
        SettingsDialog.AddList -> NameDialog("リストを追加", "", close) { name ->
            app.addList(name)
            dialog = null
        }
        is SettingsDialog.Rename -> NameDialog("リストの名前を変える", AppStore.listTitle(d.listId), close) { name ->
            app.renameList(d.listId, name)
            dialog = null
        }
        is SettingsDialog.DeleteList -> Confirm(
            "「${AppStore.listTitle(d.listId)}」を削除しますか？",
            "このリストの中のタスクも、Google ToDo からすべて削除されます。元には戻せません。",
            "削除する",
            close,
        ) {
            app.deleteList(d.listId)
            dialog = null
        }
        SettingsDialog.Overwrite -> Confirm(
            "ドライブの内容で上書きしますか？",
            "このパソコンの色・事前通知・お気に入り・繰り返しの設定が、ドライブに保存されている内容に置き換わります。",
            "上書きする",
            close,
        ) {
            dialog = null
            scope.launch {
                notice = runCatching { DesktopAuth.withApis { SettingsSync.overwriteFromDrive(it) } }
                    .fold({ if (it) "ドライブの内容で上書きしました" else "ドライブに設定が見つかりません" }, { "上書きできませんでした: ${it.message}" })
            }
        }
        is SettingsDialog.QuietTime -> {
            val quiet = prefs.quietHours ?: QuietHours()
            TimeDialog(if (d.start) "通知しない時間の始まり" else "通知しない時間の終わり", if (d.start) quiet.startTime else quiet.endTime, close) { t ->
                val text = "%02d:%02d".format(t.hour, t.minute)
                setPrefs(prefs.copy(quietHours = if (d.start) quiet.copy(start = text) else quiet.copy(end = text)))
                dialog = null
            }
        }
    }
}

private fun move(ids: List<String>, index: Int, delta: Int) {
    AppStore.setListOrder(ids.toMutableList().apply { add(index + delta, removeAt(index)) })
}

@Composable
private fun Group(title: String, description: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, style = Type.heading)
        description?.let { Text(it, style = Type.small.copy(color = Palette.pencil)) }
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Labeled(label: String, chips: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = Type.small.copy(color = Palette.pencil, fontWeight = FontWeight.Bold))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.surface,
        title = { Text(title, style = Type.heading) },
        text = { TextBox(name, { name = it }, "リスト名") },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@Composable
private fun Confirm(title: String, message: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.surface,
        title = { Text(title, style = Type.heading) },
        text = { Text(message, style = Type.body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = Palette.overdue) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorDialog(listTitle: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var input by remember { mutableStateOf(initial.uppercase()) }
    val hex = ColorUtils.parse(input)?.let(ColorUtils::toHex) ?: initial
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.surface,
        title = { Text("「$listTitle」の色", style = Type.heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventPreview(hex, "英語期末試験")
                    EventPreview(ColorUtils.lighten(hex), "英語期末試験".strikethrough())
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorUtils.presets.forEach { preset ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(listColor(preset))
                                .then(if (preset.equals(hex, true)) Modifier.border(3.dp, Palette.ink, CircleShape) else Modifier)
                                .clickable { input = preset },
                        )
                    }
                }
                Column(Modifier.width(200.dp)) { TextBox(input, { input = it.take(7) }, "#3F51B5") }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(hex) }) { Text("決定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

/** Roughly how the event looks in Google Calendar. */
@Composable
private fun EventPreview(hex: String, text: String) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(6.dp)).background(listColor(hex)).padding(horizontal = 8.dp, vertical = 4.dp),
        style = Type.small.copy(color = onListColor(hex), fontWeight = FontWeight.Bold),
    )
}
