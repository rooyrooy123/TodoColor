package jp.todocolor.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import jp.todocolor.app.R
import jp.todocolor.app.data.local.init
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.app.ui.edit.TaskEditActivity
import jp.todocolor.app.ui.picker.ListPickerActivity
import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.WIDGET_ALL_LISTS
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.util.ColorUtils
import jp.todocolor.core.util.TaskFormatter
import jp.todocolor.core.util.taskOrder

// The class name is referenced by widgets already placed on home screens; don't move or rename it.
class TodoWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        AppStore.init(context)
        ids.forEach { manager.updateAppWidget(it, buildViews(context, it)) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        AppStore.init(context)
        val keys = ids.map(Int::toString).toSet()
        AppStore.updateLocal { it.copy(widgetLists = it.widgetLists - keys) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            AppStore.init(context)
            SyncScheduler.syncNow(context)
        }
    }

    companion object {
        private const val ACTION_REFRESH = "jp.todocolor.app.action.WIDGET_REFRESH"
        private const val OVERDUE_COLOR = 0xFFD93025.toInt()
        private const val TEXT_COLOR = 0xFF202124.toInt()

        // Distinct request codes per widget and per button so PendingIntents don't overwrite each other.
        private const val RC_ADD = 10_000
        private const val RC_REFRESH = 20_000
        private const val RC_ROW = 30_000

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, TodoWidget::class.java))
                .forEach { manager.updateAppWidget(it, buildViews(context, it)) }
        }

        /** The list shown by [widgetId]: a list id, [WIDGET_ALL_LISTS], or null when there are no lists. */
        fun selectionFor(widgetId: Int): String? {
            val lists = AppStore.cache.value.lists
            val chosen = AppStore.local.value.widgetLists[widgetId.toString()]
            if (chosen == WIDGET_ALL_LISTS) return WIDGET_ALL_LISTS
            return lists.firstOrNull { it.id == chosen }?.id ?: lists.firstOrNull()?.id
        }

        private fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val selection = selectionFor(widgetId)
            val showAll = selection == WIDGET_ALL_LISTS
            val listId = selection.takeUnless { showAll }

            return RemoteViews(context.packageName, R.layout.widget).apply {
                setTextViewText(
                    R.id.widget_title,
                    when {
                        showAll -> "すべて ▾"
                        listId != null -> AppStore.listTitle(listId) + " ▾"
                        else -> "TodoColor"
                    },
                )
                setInt(
                    R.id.widget_color,
                    "setBackgroundColor",
                    listId?.let { ColorUtils.argb(AppStore.listColor(it)) } ?: Color.GRAY,
                )
                bindButtons(context, widgetId, listId)

                val tasks = AppStore.cache.value.tasks
                    .filter { (showAll || it.listId == listId) && !it.completed && it.title.isNotBlank() }
                    .sortedWith(taskOrder(AppStore.settings.value.metas))
                val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
                tasks.forEach { items.addItem(it.id.hashCode().toLong(), buildRow(context, it, showAll)) }
                setRemoteAdapter(R.id.widget_list, items.build())
                setEmptyView(R.id.widget_list, R.id.widget_empty)
                setTextViewText(
                    R.id.widget_empty,
                    if (AppStore.local.value.loggedIn) "タスクはありません" else "アプリを開いて Google にログインしてください",
                )
            }
        }

        private fun RemoteViews.bindButtons(context: Context, widgetId: Int, listId: String?) {
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val newTask = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK

            val pick = ListPickerActivity.intent(context, widgetId).addFlags(newTask)
            setOnClickPendingIntent(R.id.widget_header, PendingIntent.getActivity(context, widgetId, pick, flags))

            val add = TaskEditActivity.intent(context, listId).addFlags(newTask)
            setOnClickPendingIntent(R.id.widget_add, PendingIntent.getActivity(context, RC_ADD + widgetId, add, flags))

            val refresh = Intent(context, TodoWidget::class.java).setAction(ACTION_REFRESH)
            setOnClickPendingIntent(
                R.id.widget_refresh,
                PendingIntent.getBroadcast(context, RC_REFRESH + widgetId, refresh, flags),
            )

            // Collection rows can only fill in a template; it must be mutable for that.
            val row = Intent(context, WidgetActionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            setPendingIntentTemplate(
                R.id.widget_list,
                PendingIntent.getActivity(
                    context,
                    RC_ROW + widgetId,
                    row,
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        }

        private fun buildRow(context: Context, task: CachedTask, showListColor: Boolean): RemoteViews {
            val meta = AppStore.meta(task.id)
            return RemoteViews(context.packageName, R.layout.widget_item).apply {
                setTextViewText(R.id.item_text, TaskFormatter.label(task, meta))
                setTextColor(R.id.item_text, if (task.isOverdue(meta)) OVERDUE_COLOR else TEXT_COLOR)

                val notes = task.notes.trim()
                setTextViewText(R.id.item_notes, notes)
                setViewVisibility(R.id.item_notes, if (notes.isEmpty()) View.GONE else View.VISIBLE)

                setViewVisibility(R.id.item_dot, if (showListColor) View.VISIBLE else View.GONE)
                if (showListColor) setInt(R.id.item_dot, "setColorFilter", ColorUtils.argb(AppStore.listColor(task.listId)))

                setOnClickFillInIntent(R.id.item_check, WidgetActionActivity.fillIn(task, WidgetActionActivity.Action.COMPLETE))
                setOnClickFillInIntent(R.id.item_root, WidgetActionActivity.fillIn(task, WidgetActionActivity.Action.EDIT))
            }
        }
    }
}
