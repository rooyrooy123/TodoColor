package jp.todocolor.app.domain

import jp.todocolor.app.data.model.Recurrence
import jp.todocolor.app.data.model.RecurrenceEnd
import jp.todocolor.app.data.model.RecurrenceType
import jp.todocolor.app.data.model.Reminder
import java.time.LocalDate

object RecurrenceRules {

    /** Due date of the occurrence after [due], or null once the series has ended. */
    fun nextDue(rule: Recurrence, due: LocalDate): LocalDate? {
        val next = when (rule.type) {
            RecurrenceType.DAILY -> due.plusDays(1)
            RecurrenceType.INTERVAL -> due.plusDays(rule.interval.coerceAtLeast(1).toLong())
            RecurrenceType.WEEKLY -> {
                val days = rule.weekdays.ifEmpty { listOf(due.dayOfWeek.value) }
                generateSequence(due.plusDays(1)) { it.plusDays(1) }.first { it.dayOfWeek.value in days }
            }
            RecurrenceType.MONTHLY -> {
                val month = due.withDayOfMonth(1).plusMonths(1)
                month.withDayOfMonth(rule.monthDay.coerceIn(1, month.lengthOfMonth()))
            }
        }
        val ended = when (rule.endType) {
            RecurrenceEnd.NONE -> false
            RecurrenceEnd.DATE -> rule.endDate?.let { next.isAfter(LocalDate.parse(it)) } ?: false
            RecurrenceEnd.COUNT -> rule.index >= rule.endCount
        }
        return next.takeUnless { ended }
    }

    /**
     * When to create the next occurrence. Normally on the current one's due date (whether or not
     * it was completed), but early enough that the next occurrence's earliest reminder can fire.
     */
    fun creationDate(currentDue: LocalDate, nextDue: LocalDate, reminders: List<Reminder>): LocalDate {
        val maxLead = reminders.maxOfOrNull { it.daysBefore } ?: 0
        return minOf(currentDue, nextDue.minusDays(maxLead.toLong()))
    }
}
