package de.meinstundenplan.app.ui.plan

import de.meinstundenplan.app.data.model.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SubjectFilterTest {
    private val date = LocalDate.of(2027, 1, 4)
    private val days = listOf(WeekDayResult(date, TimetableDay(date, classes = mapOf(
        "12c" to ClassPlan("12c", listOf(Lesson(1, subject = " Ma "), Lesson(2, subject = "En"), Lesson(3))),
        "10a" to ClassPlan("10a", listOf(Lesson(1, subject = "Ma")))
    ))), WeekDayResult(date.plusDays(1), error = "Fehler"))

    @Test fun filtersOnlySelectedPlanAndKeepsErrors() {
        val filtered = filterSubjects(days, "12c", setOf("Ma", ""))
        assertEquals(listOf("En"), filtered[0].plan!!.classes.getValue("12c").lessons.map { it.subject })
        assertEquals(1, filtered[0].plan!!.classes.getValue("10a").lessons.size)
        assertEquals("Fehler", filtered[1].error)
        assertEquals(3, days[0].plan!!.classes.getValue("12c").lessons.size)
    }
    @Test fun unknownSubjectsStayVisible() {
        assertEquals(setOf("Ma", "En", ""), availableSubjects(days, "12c"))
        assertEquals(3, filterSubjects(days, "12c", setOf("Bio"))[0].plan!!.classes.getValue("12c").lessons.size)
    }
    @Test fun cancellationMarkersAreNotSubjectsAndRemainVisible() {
        val plan = TimetableDay(date, classes = mapOf("12c" to ClassPlan("12c", listOf(Lesson(1, subject = "- - -"), Lesson(2, subject = "---"), Lesson(3, subject = "Ma")))))
        val week = listOf(WeekDayResult(date, plan))
        assertEquals(setOf("Ma"), availableSubjects(week, "12c"))
        val filtered = filterSubjects(week, "12c", setOf("---", "- - -", "Ma"))
        assertEquals(listOf("Ausfall", "Ausfall"), filtered[0].plan!!.classes.getValue("12c").lessons.map { it.displaySubject })
    }
    @Test fun metadataProvidesSubjectsWithoutAWeekPlan() {
        val catalog = TimetableDay(date, classes = mapOf(
            "10a" to ClassPlan("10a", courses = listOf(Course("1", subject = " Bio "), Course("2", subject = "---"), Course("3"))),
            "10b" to ClassPlan("10b", courses = listOf(Course("4", subject = "Ma")))
        ))
        assertEquals(setOf("Bio"), availableSubjects(emptyList(), "10a", catalog))
        assertEquals(emptySet<String>(), availableSubjects(emptyList(), "missing", catalog))
        assertEquals(setOf("Ma", "En", "", "Bio"), availableSubjects(days, "12c", TimetableDay(date, classes = mapOf("12c" to ClassPlan("12c", courses = listOf(Course("1", subject = "Bio")))))))
    }
}
