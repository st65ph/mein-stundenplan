package de.meinstundenplan.app.ui.plan

import de.meinstundenplan.app.data.holidays.SchoolHoliday
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HolidayBlocksTest {
    private val monday = LocalDate.of(2027, 2, 1)
    private val dates = (0L..4L).map(monday::plusDays)
    @Test fun entireWeekFormsOneBlock() {
        val holidays = listOf(SchoolHoliday("Winterferien", monday, monday.plusDays(5)))
        assertEquals(listOf(HolidaySpan(listOf("Winterferien"), 5)), holidaySpans(dates, holidays))
    }
    @Test fun partialWeekKeepsGapsAndExclusiveEnd() {
        val holidays = listOf(SchoolHoliday("Ferien", monday.plusDays(1), monday.plusDays(4)))
        assertEquals(listOf(HolidaySpan(emptyList(), 1), HolidaySpan(listOf("Ferien"), 3), HolidaySpan(emptyList(), 1)), holidaySpans(dates, holidays))
    }
    @Test fun separateAndOverlappingHolidaysStayDistinct() {
        val holidays = listOf(SchoolHoliday("A", monday, monday.plusDays(3)), SchoolHoliday("B", monday.plusDays(1), monday.plusDays(2)), SchoolHoliday("C", monday.plusDays(4), monday.plusDays(5)))
        assertEquals(listOf(HolidaySpan(listOf("A"), 1), HolidaySpan(listOf("A", "B"), 1), HolidaySpan(listOf("A"), 1), HolidaySpan(emptyList(), 1), HolidaySpan(listOf("C"), 1)), holidaySpans(dates, holidays))
    }
    @Test fun noHolidaysLeavesOneEmptySpan() {
        assertEquals(listOf(HolidaySpan(emptyList(), 5)), holidaySpans(dates, emptyList()))
        assertEquals(emptyList<HolidaySpan>(), holidaySpans(emptyList(), emptyList()))
    }
}
