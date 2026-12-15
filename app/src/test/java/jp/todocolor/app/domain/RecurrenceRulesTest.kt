package jp.todocolor.app.domain

import jp.todocolor.app.data.model.Recurrence
import jp.todocolor.app.data.model.RecurrenceEnd
import jp.todocolor.app.data.model.RecurrenceType
import jp.todocolor.app.data.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RecurrenceRulesTest {

    private val friday = LocalDate.of(2026, 12, 18)

    @Test
    fun `daily moves one day`() {
        assertEquals(friday.plusDays(1), RecurrenceRules.nextDue(Recurrence(RecurrenceType.DAILY), friday))
    }

    @Test
    fun `interval below one is treated as one`() {
        val rule = Recurrence(RecurrenceType.INTERVAL, interval = 0)
        assertEquals(friday.plusDays(1), RecurrenceRules.nextDue(rule, friday))
    }

    @Test
    fun `weekly picks the next selected weekday`() {
        val monWed = Recurrence(RecurrenceType.WEEKLY, weekdays = listOf(1, 3))
        assertEquals(LocalDate.of(2026, 12, 21), RecurrenceRules.nextDue(monWed, friday))
        assertEquals(LocalDate.of(2026, 12, 23), RecurrenceRules.nextDue(monWed, LocalDate.of(2026, 12, 21)))
    }

    @Test
    fun `weekly without weekdays repeats on the same weekday`() {
        val rule = Recurrence(RecurrenceType.WEEKLY)
        assertEquals(friday.plusWeeks(1), RecurrenceRules.nextDue(rule, friday))
    }

    @Test
    fun `monthly clamps to the end of short months`() {
        val rule = Recurrence(RecurrenceType.MONTHLY, monthDay = 31)
        assertEquals(LocalDate.of(2027, 2, 28), RecurrenceRules.nextDue(rule, LocalDate.of(2027, 1, 31)))
    }

    @Test
    fun `ends after the last date`() {
        val rule = Recurrence(RecurrenceType.DAILY, endType = RecurrenceEnd.DATE, endDate = "2026-12-19")
        assertEquals(LocalDate.of(2026, 12, 19), RecurrenceRules.nextDue(rule, friday))
        assertNull(RecurrenceRules.nextDue(rule, LocalDate.of(2026, 12, 19)))
    }

    @Test
    fun `ends after the given count`() {
        val rule = Recurrence(RecurrenceType.DAILY, endType = RecurrenceEnd.COUNT, endCount = 3)
        assertEquals(friday.plusDays(1), RecurrenceRules.nextDue(rule.copy(index = 2), friday))
        assertNull(RecurrenceRules.nextDue(rule.copy(index = 3), friday))
    }

    @Test
    fun `next occurrence is created on the current due date`() {
        val next = friday.plusWeeks(1)
        assertEquals(friday, RecurrenceRules.creationDate(friday, next, listOf(Reminder(daysBefore = 1))))
    }

    @Test
    fun `next occurrence is created early enough for its reminders`() {
        val next = friday.plusDays(1)
        val reminders = listOf(Reminder(daysBefore = 1), Reminder(daysBefore = 3))
        assertEquals(next.minusDays(3), RecurrenceRules.creationDate(friday, next, reminders))
    }
}
