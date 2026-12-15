package jp.todocolor.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class RecurrenceType { DAILY, WEEKLY, MONTHLY, INTERVAL }

@Serializable
enum class RecurrenceEnd { NONE, DATE, COUNT }

@Serializable
data class Recurrence(
    val type: RecurrenceType = RecurrenceType.DAILY,
    /** Days between occurrences for [RecurrenceType.INTERVAL]. */
    val interval: Int = 2,
    /** ISO day-of-week numbers (1 = Monday) for [RecurrenceType.WEEKLY]. */
    val weekdays: List<Int> = emptyList(),
    val monthDay: Int = 1,
    val endType: RecurrenceEnd = RecurrenceEnd.NONE,
    /** yyyy-MM-dd, inclusive. */
    val endDate: String? = null,
    val endCount: Int = 10,
    /** 1-based number of this occurrence. */
    val index: Int = 1,
) {
    /** Same rule, ignoring which occurrence it is. */
    fun sameRuleAs(other: Recurrence?): Boolean = other != null && copy(index = 0) == other.copy(index = 0)
}
