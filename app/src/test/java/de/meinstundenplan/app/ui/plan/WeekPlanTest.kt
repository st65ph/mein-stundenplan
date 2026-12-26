package de.meinstundenplan.app.ui.plan

import de.meinstundenplan.app.data.model.ClassPlan
import de.meinstundenplan.app.data.model.Lesson
import de.meinstundenplan.app.data.model.TimetableDay
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekPlanTest {
    @Test fun saturdayShowsPrecedingMondayToFriday() {
        assertEquals(listOf("2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25"), schoolWeek(LocalDate.parse("2026-12-26")).map { it.toString() })
    }
    @Test fun periodsAreSortedDeduplicatedAndScopedToSelection() {
        val day = LocalDate.parse("2026-12-21")
        val plan = TimetableDay(day, classes = mapOf(
            "12c" to ClassPlan("12c", listOf(Lesson(3), Lesson(1), Lesson(3))),
            "12d" to ClassPlan("12d", listOf(Lesson(8)))
        ))
        assertEquals(listOf(1, 3), periodsFor(listOf(WeekDayResult(day, plan), WeekDayResult(day.plusDays(1), error = "Kein Plan")), "12c"))
        assertEquals(emptyList<Int>(), periodsFor(listOf(WeekDayResult(day, plan)), "unknown"))
    }
}
