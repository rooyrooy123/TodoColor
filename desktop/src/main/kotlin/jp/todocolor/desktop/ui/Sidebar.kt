package jp.todocolor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.todocolor.core.model.Cache
import jp.todocolor.core.model.LocalState
import jp.todocolor.core.model.WIDGET_ALL_LISTS
import jp.todocolor.core.store.AppStore
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val SYNC_TIME = DateTimeFormatter.ofPattern("M/d H:mm")

@Composable
fun Sidebar(
    cache: Cache,
    local: LocalState,
    selection: String,
    syncing: Boolean,
    onSelect: (String) -> Unit,
    onSync: () -> Unit,
    onSettings: () -> Unit,
) {
    val openCounts = cache.tasks.filter { !it.completed && it.title.isNotBlank() }.groupingBy { it.listId }.eachCount()

    Column(Modifier.width(232.dp).fillMaxHeight().background(Palette.paper)) {
        Text(
            "TodoColor",
            Modifier.padding(start = 20.dp, top = 22.dp, bottom = 18.dp),
            style = Type.figure.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Palette.ink),
        )

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
            ListEntry(
                title = "すべて",
                count = openCounts.values.sum(),
                selected = selection == WIDGET_ALL_LISTS,
                onClick = { onSelect(WIDGET_ALL_LISTS) },
            ) {
                // A strip of every list color: "all" is literally all of them.
                Column(Modifier.width(5.dp).height(22.dp).clip(RoundedCornerShape(3.dp))) {
                    cache.lists.forEach { Box(Modifier.fillMaxWidth().weight(1f).background(listColor(AppStore.listColor(it.id)))) }
                }
            }
            Spacer(Modifier.height(6.dp))
            cache.lists.forEach { list ->
                ListEntry(
                    title = list.title,
                    count = openCounts[list.id] ?: 0,
                    selected = selection == list.id,
                    onClick = { onSelect(list.id) },
                ) {
                    Box(Modifier.width(5.dp).height(22.dp).clip(RoundedCornerShape(3.dp)).background(listColor(AppStore.listColor(list.id))))
                }
            }
        }

        val status = when {
            syncing -> "同期しています"
            local.lastError != null -> local.lastError
            local.lastSync > 0 -> "最終同期 " + SYNC_TIME.format(Instant.ofEpochMilli(local.lastSync).atZone(ZoneId.systemDefault()))
            else -> "まだ同期していません"
        }.orEmpty()
        Text(
            status,
            Modifier.padding(start = 20.dp, end = 16.dp, top = 8.dp),
            style = Type.caption.copy(color = if (local.lastError != null && !syncing) Palette.overdue else Palette.pencil),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSync, enabled = !syncing) { Icon(Icons.Outlined.Sync, "今すぐ同期", tint = Palette.pencil) }
            IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, "設定", tint = Palette.pencil) }
        }
    }
}

@Composable
private fun ListEntry(title: String, count: Int, selected: Boolean, onClick: () -> Unit, marker: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Palette.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        marker()
        Text(
            title,
            Modifier.weight(1f),
            style = Type.body.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count > 0) Text(count.toString(), style = Type.smallFigure.copy(color = Palette.pencil))
    }
}

@Composable
fun VerticalRule() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(Palette.rule))
}
