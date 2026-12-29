package de.meinstundenplan.app.data.holidays

import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HolidaysTest {
    @Test fun apiDatesAreCalendarDaysAndEndIsInclusiveAcrossDst() {
        val summer = holidayFromApi("sommerferien", "2027-07-10T00:00Z", "2027-08-20T23:59Z")
        assertEquals(LocalDate.of(2027, 7, 10), summer.start)
        assertEquals(LocalDate.of(2027, 8, 21), summer.endExclusive)
        assertTrue(summer.contains(LocalDate.of(2027, 8, 20)))
        assertFalse(summer.contains(LocalDate.of(2027, 8, 21)))
    }
    @Test fun christmasCrossesYearWithoutShiftingEnd() {
        val christmas = holidayFromApi("Weihnachtsferien", "2026-12-23T00:00Z", "2027-01-03T23:59Z")
        assertTrue(christmas.contains(LocalDate.of(2027, 1, 3)))
        assertFalse(christmas.contains(LocalDate.of(2027, 1, 4)))
    }
    @Test fun oneFailedYearKeepsOtherResults() = runBlocking {
        val holiday = holidayFromApi("Winterferien", "2027-02-01", "2027-02-06")
        val result = loadHolidayYears(setOf(2026, 2027)) { year -> if (year == 2026) error("unavailable") else listOf(holiday) }
        assertEquals(listOf(holiday), result.holidays)
        assertEquals(setOf(2026), result.unavailableYears)
    }
    @Test fun cancellationIsNotReportedAsAnUnavailableYear() = runBlocking {
        try {
            loadHolidayYears(setOf(2027)) { throw CancellationException() }
            fail("Cancellation must propagate")
        } catch (_: CancellationException) { }
    }
}
