package jp.todocolor.core.edit

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * Reads a due date and time out of a one-line entry such as "明日 15時 歯医者" or
 * "英語レポート 12/24". Whatever is recognized is removed from the title.
 */
object QuickAddParser {

    data class Result(val title: String, val due: LocalDate?, val time: LocalTime?)

    private val relative = mapOf("今日" to 0L, "明日" to 1L, "あした" to 1L, "明後日" to 2L, "あさって" to 2L)
    private val weekdays = mapOf(
        '月' to DayOfWeek.MONDAY, '火' to DayOfWeek.TUESDAY, '水' to DayOfWeek.WEDNESDAY, '木' to DayOfWeek.THURSDAY,
        '金' to DayOfWeek.FRIDAY, '土' to DayOfWeek.SATURDAY, '日' to DayOfWeek.SUNDAY,
    )

    private val relativeWord = Regex("(今日|明日|あした|明後日|あさって)")
    private val slashDate = Regex("""(?<!\d)(\d{1,2})/(\d{1,2})(?!\d)""")
    private val kanjiDate = Regex("""(\d{1,2})月(\d{1,2})日""")
    private val weekday = Regex("""(来週の?)?([月火水木金土日])曜日?""")
    private val colonTime = Regex("""(?<!\d)(\d{1,2}):(\d{2})(?!\d)""")
    private val kanjiTime = Regex("""(\d{1,2})時(半|(\d{1,2})分)?""")

    fun parse(input: String, today: LocalDate): Result {
        var text = input
        var due: LocalDate? = null
        var time: LocalTime? = null

        fun take(regex: Regex, read: (MatchResult) -> Boolean) {
            val match = regex.find(text) ?: return
            if (read(match)) text = text.removeRange(match.range)
        }

        take(colonTime) { m ->
            time = timeOf(m.groupValues[1].toInt(), m.groupValues[2].toInt())
            time != null
        }
        if (time == null) {
            take(kanjiTime) { m ->
                val minute = when {
                    m.groupValues[2] == "半" -> 30
                    m.groupValues[3].isNotEmpty() -> m.groupValues[3].toInt()
                    else -> 0
                }
                time = timeOf(m.groupValues[1].toInt(), minute)
                time != null
            }
        }

        take(relativeWord) { m ->
            due = today.plusDays(relative.getValue(m.value))
            true
        }
        if (due == null) take(kanjiDate) { m -> dateOf(m.groupValues[1].toInt(), m.groupValues[2].toInt(), today)?.also { due = it } != null }
        if (due == null) take(slashDate) { m -> dateOf(m.groupValues[1].toInt(), m.groupValues[2].toInt(), today)?.also { due = it } != null }
        if (due == null) {
            take(weekday) { m ->
                val day = weekdays.getValue(m.groupValues[2][0])
                val base = if (m.groupValues[1].isNotEmpty()) today.with(TemporalAdjusters.next(DayOfWeek.SUNDAY)) else today
                due = base.with(TemporalAdjusters.nextOrSame(day))
                true
            }
        }

        return Result(text.replace(Regex("""\s+"""), " ").trim(), due, time)
    }

    private fun timeOf(hour: Int, minute: Int): LocalTime? =
        if (hour in 0..23 && minute in 0..59) LocalTime.of(hour, minute) else null

    /** A bare month/day means the next occurrence of that date. */
    private fun dateOf(month: Int, day: Int, today: LocalDate): LocalDate? {
        val thisYear = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return null
        return if (thisYear.isBefore(today)) thisYear.plusYears(1) else thisYear
    }
}
