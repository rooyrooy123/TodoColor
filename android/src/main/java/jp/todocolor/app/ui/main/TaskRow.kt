package jp.todocolor.app.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import jp.todocolor.app.ui.common.hexColor
import jp.todocolor.app.ui.theme.OverdueRed

@Composable
fun TaskRow(
    label: String,
    color: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    notes: String = "",
    overdue: Boolean = false,
    hasReminder: Boolean = false,
    repeats: Boolean = false,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onCheckedChange() },
            colors = CheckboxDefaults.colors(checkedColor = hexColor(color), uncheckedColor = hexColor(color)),
        )
        Column(Modifier.weight(1f)) {
            Text(
                label,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
                color = when {
                    checked -> MaterialTheme.colorScheme.onSurfaceVariant
                    overdue -> OverdueRed
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (notes.isNotBlank()) {
                Text(
                    notes,
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        if (hasReminder) {
            Icon(Icons.Default.Notifications, "事前通知あり", Modifier.size(16.dp), tint = iconTint)
            Spacer(Modifier.width(4.dp))
        }
        if (repeats) {
            Icon(Icons.Default.Repeat, "繰り返しあり", Modifier.size(16.dp), tint = iconTint)
        }
    }
}
