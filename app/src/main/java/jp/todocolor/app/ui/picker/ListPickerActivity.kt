package jp.todocolor.app.ui.picker

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.model.WIDGET_ALL_LISTS
import jp.todocolor.app.ui.common.ColorDot
import jp.todocolor.app.ui.theme.TodoColorTheme
import jp.todocolor.app.widget.TodoWidget

/** Dialog-styled list chooser opened from a widget's header. */
class ListPickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val current = TodoWidget.selectionFor(widgetId)
        val lists = AppStore.cache.value.lists

        fun select(selection: String) {
            AppStore.updateLocal { it.copy(widgetLists = it.widgetLists + (widgetId.toString() to selection)) }
            TodoWidget.updateAll(this)
            finish()
        }

        setContent {
            TodoColorTheme {
                AlertDialog(
                    onDismissRequest = ::finish,
                    title = { Text("表示するリスト") },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            if (lists.isEmpty()) {
                                Text("アプリを開いてログインすると、リストが表示されます")
                                return@Column
                            }
                            Option("すべて", current == WIDGET_ALL_LISTS, onClick = { select(WIDGET_ALL_LISTS) }) {
                                Icon(Icons.Default.Apps, null, Modifier.size(18.dp))
                            }
                            lists.forEach { list ->
                                Option(list.title, list.id == current, onClick = { select(list.id) }) {
                                    ColorDot(AppStore.listColor(list.id), size = 18.dp)
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = ::finish) { Text("閉じる") } },
                )
            }
        }
    }

    @Composable
    private fun Option(label: String, selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 14.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Text(label, Modifier.padding(start = 14.dp).weight(1f))
            if (selected) Icon(Icons.Default.Check, "表示中")
        }
    }

    companion object {
        fun intent(context: Context, widgetId: Int): Intent =
            Intent(context, ListPickerActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    }
}
