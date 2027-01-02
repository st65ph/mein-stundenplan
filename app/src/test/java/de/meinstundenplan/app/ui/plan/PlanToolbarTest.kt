package de.meinstundenplan.app.ui.plan

import java.time.LocalDate
import org.junit.Assert.*
import de.meinstundenplan.app.data.model.TimetableDay
import org.junit.Test

class PlanToolbarTest {
    @Test fun weekHeaderUsesMondayThroughFriday() {
        assertEquals("4. Jan. – 8. Jan. 2027", planDateLabel(LocalDate.of(2027, 1, 6)))
    }
    @Test fun weekCrossingYearShowsBothYears() {
        assertEquals("28. Dez. 2026 – 1. Jan. 2027", planDateLabel(LocalDate.of(2026, 12, 30)))
    }
    @Test fun parsesLettersAndNumberedWeekCodes() {
        assertEquals("A-Woche", weekCodeLabel("1"))
        assertEquals("B-Woche", weekCodeLabel("2"))
        assertEquals("C-Woche", weekCodeLabel("3"))
        assertEquals("C-Woche", weekCodeLabel(" c-woche "))
        assertEquals("C-Woche", weekCodeLabel("Woche C"))
        listOf(null, "", "0", "27", "42", "KW 3", "unknown").forEach { assertNull(weekCodeLabel(it)) }
    }
    @Test fun usesMatchingDatesAndDoesNotGuessOnConflicts() {
        val monday = LocalDate.of(2027, 1, 4)
        fun day(date: LocalDate, code: String, saved: Long? = null) = WeekDayResult(date, TimetableDay(date, weekCode = code), cachedAt = saved)
        assertEquals(WeekIndicator("C-Woche", false), weekIndicator(listOf(day(monday, "3")), monday))
        assertEquals(WeekIndicator("B-Woche", true), weekIndicator(listOf(day(monday, "2", 123)), monday))
        assertEquals(WeekIndicator("A-Woche", false), weekIndicator(listOf(day(monday, "1"), day(monday.plusDays(1), "2", 123)), monday))
        assertNull(weekIndicator(listOf(day(monday, "1"), day(monday.plusDays(1), "2")), monday))
        assertNull(weekIndicator(listOf(day(monday.minusWeeks(1), "1")), monday))
        assertEquals("4. Jan. – 8. Jan. 2027\nC-Woche", planDateLabel(monday, WeekIndicator("C-Woche", false)))
    }
}
