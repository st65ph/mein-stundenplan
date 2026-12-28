package de.meinstundenplan.app.data.holidays

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HolidaysTest {
    @Test fun acceptsDateOnlyAndUtcTimestamps() {
        assertEquals(LocalDate.of(2027, 1, 4), holidayDate("2027-01-04"))
        assertEquals(LocalDate.of(2027, 1, 4), holidayDate("2027-01-03T23:00"))
        assertEquals(LocalDate.of(2027, 7, 1), holidayDate("2027-06-30T22:00:00Z"))
    }
    @Test fun calendarEndIsExclusiveIncludingAtYearBoundary() {
        val holiday = SchoolHoliday("Weihnachtsferien", LocalDate.of(2026, 12, 23), LocalDate.of(2027, 1, 4))
        assertTrue(holiday.contains(LocalDate.of(2027, 1, 3)))
        assertFalse(holiday.contains(LocalDate.of(2027, 1, 4)))
    }
}
