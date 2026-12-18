package jp.todocolor.desktop.notify

import jp.todocolor.core.model.AlertStyle
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.NotificationPrefs
import jp.todocolor.core.notify.Decision
import jp.todocolor.core.notify.NotificationPolicy
import jp.todocolor.core.notify.ReminderPlanner
import jp.todocolor.core.store.AppStore
import jp.todocolor.core.util.TaskFormatter
import jp.todocolor.desktop.DesktopPrefsStore
import jp.todocolor.desktop.PendingReminder
import jp.todocolor.desktop.platform.Toasts
import jp.todocolor.desktop.platform.WindowsRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Fires reminders while the app runs. Each tick looks at what came due since the last tick, so a
 * PC that slept through a reminder still shows it on waking, unless it is over two hours old.
 */
class DesktopReminders(private val scope: CoroutineScope) {
    private val zone = ZoneId.systemDefault()
    private val shownTags = mutableMapOf<String, MutableSet<String>>()

    fun start() {
        scope.launch {
            if (DesktopPrefsStore.prefs.value.lastReminderCheck == 0L) {
                DesktopPrefsStore.update { it.copy(lastReminderCheck = System.currentTimeMillis()) }
            }
            while (isActive) {
                tick()
                delay(TICK_MS)
            }
        }
    }

    fun prefs(): NotificationPrefs = AppStore.local.value.notifications ?: NotificationPrefs.defaultsFor(DeviceType.DESKTOP)

    fun snooze(taskId: String, index: Int) {
        Toasts.remove(shownTags.remove(taskId).orEmpty())
        DesktopPrefsStore.update { it.copy(pending = it.pending + PendingReminder(taskId, index, System.currentTimeMillis() + SNOOZE_MS)) }
    }

    /** Clears toasts and waiting reminders of tasks that are completed or gone. */
    fun dropFinished() {
        val open = AppStore.cache.value.tasks.filterNot { it.completed }.mapTo(HashSet()) { it.id }
        shownTags.keys.filterNot { it in open }.forEach { Toasts.remove(shownTags.remove(it).orEmpty()) }
        DesktopPrefsStore.update { prefs -> prefs.copy(pending = prefs.pending.filter { it.taskId in open }) }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        val since = maxOf(DesktopPrefsStore.prefs.value.lastReminderCheck, now - MISSED_LIMIT_MS)
        val prefs = prefs()

        val due = ReminderPlanner.upcoming(
            AppStore.cache.value.tasks,
            AppStore.settings.value.metas,
            DeviceType.DESKTOP,
            LocalDateTime.ofInstant(Instant.ofEpochMilli(since), zone),
        ).takeWhile { it.at.atZone(zone).toInstant().toEpochMilli() <= now }

        val newlyPending = mutableListOf<PendingReminder>()
        for (planned in due) {
            when (val decision = NotificationPolicy.decide(planned.reminder, AppStore.meta(planned.task.id), DeviceType.DESKTOP, prefs, LocalDateTime.now(zone))) {
                Decision.Skip -> Unit
                is Decision.Show -> show(planned.task.id, planned.index, decision.style)
                is Decision.Defer -> newlyPending += PendingReminder(planned.task.id, planned.index, decision.until.atZone(zone).toInstant().toEpochMilli())
            }
        }

        val (ready, waiting) = DesktopPrefsStore.prefs.value.pending.partition { it.at <= now }
        ready.forEach { show(it.taskId, it.index, prefs.style) }
        DesktopPrefsStore.update { it.copy(lastReminderCheck = now, pending = waiting + newlyPending) }
    }

    private fun show(taskId: String, index: Int, style: AlertStyle) {
        val task = AppStore.cache.value.tasks.firstOrNull { it.id == taskId }?.takeUnless { it.completed } ?: return
        val meta = AppStore.meta(taskId)
        val reminder = meta?.reminders?.getOrNull(index) ?: return
        val tag = "$taskId#$index".hashCode().toString()
        val notes = task.notes.lineSequence().firstOrNull().orEmpty()
        Toasts.show(
            Toasts.Toast(
                tag = tag,
                title = ReminderPlanner.title(reminder.daysBefore),
                body = TaskFormatter.label(task, meta) + if (notes.isNotEmpty()) "\n$notes" else "",
                style = style,
                openUri = uri("open", "task" to taskId),
                completeUri = uri("complete", "list" to task.listId, "task" to taskId),
                snoozeUri = uri("snooze", "task" to taskId, "index" to index.toString()),
            ),
        )
        shownTags.getOrPut(taskId) { mutableSetOf() } += tag
    }

    private fun uri(action: String, vararg params: Pair<String, String>) =
        "${WindowsRegistry.URI_SCHEME}://$action?" + params.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }

    private companion object {
        const val TICK_MS = 20_000L
        const val SNOOZE_MS = 10 * 60_000L
        const val MISSED_LIMIT_MS = 2 * 60 * 60_000L
    }
}
