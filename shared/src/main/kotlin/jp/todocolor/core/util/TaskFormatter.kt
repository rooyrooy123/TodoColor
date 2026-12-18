package jp.todocolor.core.util

import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.Recurrence
import jp.todocolor.core.model.RecurrenceEnd
import jp.todocolor.core.model.RecurrenceType
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.ReminderTarget
import jp.todocolor.core.model.TaskMeta
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Japanese display strings shared by the app, the widget and notifications. */
object TaskFormatter {

    /** 12/21(金) */
    fun shortDate(date: LocalDate): String = "${date.monthValue}/${date.dayOfMonth}(${weekday(date.dayOfWeek)})"

    /** 2026/12/21(金) */
    fun fullDate(date: LocalDate): String = "${date.year}/${shortDate(date)}"

    fun weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, Locale.JAPANESE)

    fun weekday(isoNumber: Int): String = weekday(DayOfWeek.of(isoNumber))

    /**
     * - `★12/30(金)「歯医者」`
     * - `12/30(金)16:30「歯医者」` with a due time
     * - `12/20(日)〜12/22(火)「合宿」` for a multi-day task
     * - `歯医者` without a due date
     */
    fun label(task: CachedTask, meta: TaskMeta?): String {
        val star = if (meta?.favorite == true) "★" else ""
        val due = task.dueDate ?: return star + task.title
        val time = meta?.dueTime.orEmpty()
        val until = task.lastDate(meta)?.let { "〜" + shortDate(it) }.orEmpty()
        return "$star${shortDate(due)}$time$until「${task.title}」"
    }

    fun daysBefore(days: Int): String = when (days) {
        0 -> "当日"
        1 -> "前日"
        else -> "${days}日前"
    }

    /** `2日前 12/12(土) 21:30`; the date is omitted while the task has no due date. */
    fun reminder(reminder: Reminder, due: LocalDate? = null): String {
        val date = due?.let { " " + shortDate(it.minusDays(reminder.daysBefore.toLong())) }.orEmpty()
        val text = "%s%s %d:%02d".format(daysBefore(reminder.daysBefore), date, reminder.hour, reminder.minute)
        val withAuto = if (reminder.auto) "$text（時刻の30分前）" else text
        return when (reminder.target) {
            ReminderTarget.BOTH -> withAuto
            ReminderTarget.PHONE -> "$withAuto・スマホ"
            ReminderTarget.DESKTOP -> "$withAuto・パソコン"
        }
    }

    fun recurrence(r: Recurrence): String {
        val rule = when (r.type) {
            RecurrenceType.DAILY -> "毎日"
            RecurrenceType.WEEKLY -> "毎週 " + r.weekdays.sorted().joinToString("・") { weekday(it) }
            RecurrenceType.MONTHLY -> "毎月 ${r.monthDay}日"
            RecurrenceType.INTERVAL -> "${r.interval}日ごと"
        }
        val end = when (r.endType) {
            RecurrenceEnd.NONE -> ""
            RecurrenceEnd.DATE -> "（${r.endDate}まで）"
            RecurrenceEnd.COUNT -> "（${r.endCount}回まで）"
        }
        return rule + end
    }
}
