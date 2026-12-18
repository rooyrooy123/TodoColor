package jp.todocolor.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import jp.todocolor.core.model.AlertStyle
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.MainDevice
import jp.todocolor.core.model.NotificationPrefs
import jp.todocolor.core.model.QuietBehavior
import jp.todocolor.core.model.QuietHours
import jp.todocolor.core.model.ReminderFilter
import jp.todocolor.core.model.Settings
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.sync.MainDevicePolicy
import jp.todocolor.core.time.ServerClock
import java.time.LocalTime

/** Notification preferences for this phone only; the PC has its own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneNotificationSection(prefs: NotificationPrefs, onChange: (NotificationPrefs) -> Unit) {
    var editing by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SwitchRow("このスマホで通知する", prefs.enabled) { onChange(prefs.copy(enabled = it)) }
        if (!prefs.enabled) return@Column

        Text("出し方", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("音あり", prefs.style == AlertStyle.SOUND) { onChange(prefs.copy(style = AlertStyle.SOUND)) }
            Choice("音なし", prefs.style == AlertStyle.SILENT) { onChange(prefs.copy(style = AlertStyle.SILENT)) }
            Choice("一覧に入れるだけ", prefs.style == AlertStyle.LIST_ONLY) { onChange(prefs.copy(style = AlertStyle.LIST_ONLY)) }
        }

        Text("出す通知", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("すべて", prefs.filter == ReminderFilter.ALL) { onChange(prefs.copy(filter = ReminderFilter.ALL)) }
            Choice("お気に入りだけ", prefs.filter == ReminderFilter.FAVORITES) {
                onChange(prefs.copy(filter = ReminderFilter.FAVORITES))
            }
            Choice("当日の通知だけ", prefs.filter == ReminderFilter.DUE_TODAY) {
                onChange(prefs.copy(filter = ReminderFilter.DUE_TODAY))
            }
        }

        SwitchRow("通知しない時間帯", prefs.quietHours != null) { on ->
            onChange(prefs.copy(quietHours = if (on) QuietHours() else null))
        }
        prefs.quietHours?.let { quiet ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editing = true }) { Text(quiet.start) }
                Text("〜")
                OutlinedButton(onClick = { editing = false }) { Text(quiet.end) }
            }
            Text("この時間帯に来た通知", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("出さない", prefs.quietBehavior == QuietBehavior.DROP) {
                    onChange(prefs.copy(quietBehavior = QuietBehavior.DROP))
                }
                Choice("終わったらまとめて出す", prefs.quietBehavior == QuietBehavior.DEFER) {
                    onChange(prefs.copy(quietBehavior = QuietBehavior.DEFER))
                }
            }
            editing?.let { isStart ->
                TimeDialog(
                    title = if (isStart) "通知しない時間の始まり" else "通知しない時間の終わり",
                    initial = if (isStart) quiet.startTime else quiet.endTime,
                    onDismiss = { editing = null },
                ) { time ->
                    val text = "%02d:%02d".format(time.hour, time.minute)
                    onChange(prefs.copy(quietHours = if (isStart) quiet.copy(start = text) else quiet.copy(end = text)))
                    editing = null
                }
            }
        }
    }
}

/** Which device creates recurring occurrences and writes the calendars. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainDeviceSection(settings: Settings) {
    val me = AppStore.deviceId
    val mainId = MainDevicePolicy.mainDeviceId(settings) ?: me
    val role = MainDevicePolicy.role(settings, me, DeviceType.ANDROID, ServerClock.now())

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "繰り返しの次の回を作ることと、カレンダーへの反映は、メイン端末だけが行います。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            settings.devices.forEach { (id, device) ->
                val label = device.name + if (id == me) "（このスマホ）" else ""
                Choice(label, id == mainId) {
                    AppStore.replaceSettings(settings.copy(mainDevice = MainDevice(id, ServerClock.now())))
                }
            }
        }
        if (role == MainDevicePolicy.Role.STANDING_IN) {
            Text(
                "メイン端末が1日以上同期していないため、このスマホが代わりに行っています。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}
