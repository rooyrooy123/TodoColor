package jp.todocolor.core.edit

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class QuickAddParserTest {

    // A Friday.
    private val today = LocalDate.of(2026, 12, 18)

    private fun parse(text: String) = QuickAddParser.parse(text, today)

    @Test
    fun `relative day and hour`() {
        assertEquals(QuickAddParser.Result("歯医者", today.plusDays(1), LocalTime.of(15, 0)), parse("明日 15時 歯医者"))
    }

    @Test
    fun `half past and colon time`() {
        assertEquals(LocalTime.of(9, 30), parse("会議 9時半").time)
        assertEquals(LocalTime.of(16, 5), parse("会議 16:05").time)
    }

    @Test
    fun `month and day roll over to next year when past`() {
        assertEquals(LocalDate.of(2026, 12, 24), parse("英語レポート 12/24").due)
        assertEquals(LocalDate.of(2027, 1, 6), parse("1月6日 名義変更").due)
        assertEquals(LocalDate.of(2027, 12, 1), parse("12/1 何か").due)
    }

    @Test
    fun weekdays() {
        assertEquals(LocalDate.of(2026, 12, 18), parse("金曜 提出").due)
        assertEquals(LocalDate.of(2026, 12, 21), parse("月曜日 提出").due)
        assertEquals(LocalDate.of(2026, 12, 23), parse("来週水曜 提出").due)
    }

    @Test
    fun `plain text stays as is`() {
        assertEquals(QuickAddParser.Result("牛乳を買う", null, null), parse("  牛乳を買う "))
    }

    @Test
    fun `invalid dates are left in the title`() {
        assertEquals(QuickAddParser.Result("2/30 何か", null, null), parse("2/30 何か"))
    }
}
