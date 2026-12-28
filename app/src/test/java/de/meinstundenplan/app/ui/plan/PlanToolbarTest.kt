package de.meinstundenplan.app.ui.plan

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanToolbarTest {
    @Test fun weekHeaderUsesMondayThroughFriday() {
        assertEquals("4. Jan. – 8. Jan. 2027", planDateLabel(LocalDate.of(2027, 1, 6), true))
    }
    @Test fun weekCrossingYearShowsBothYears() {
        assertEquals("28. Dez. 2026 – 1. Jan. 2027", planDateLabel(LocalDate.of(2026, 12, 30), true))
    }
    @Test fun dayHeaderShowsSelectedDate() {
        assertEquals("6. Jan. 2027", planDateLabel(LocalDate.of(2027, 1, 6), false))
    }
}
