package de.meinstundenplan.app.sync

import de.meinstundenplan.app.data.model.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PlanSyncTest {
    private val monday = LocalDate.of(2027, 1, 4)
    @Test fun checksFiveSchoolDaysAcrossWeekend() {
        assertEquals(listOf("2027-01-08", "2027-01-11", "2027-01-12", "2027-01-13", "2027-01-14"), daysToCheck(LocalDate.of(2027, 1, 8)).map { it.toString() })
        assertEquals(LocalDate.of(2027, 1, 11), daysToCheck(LocalDate.of(2027, 1, 9)).first())
    }
    @Test fun identifiesFieldChangesAndIgnoresOrder() {
        val lesson = Lesson(1, subject = "Ma", room = "1")
        val base = TimetableDay(monday, timestamp = "old", classes = mapOf("12c" to ClassPlan("12c", listOf(lesson, Lesson(2, subject = "En")))))
        val reordered = base.copy(timestamp = "new", classes = mapOf("12c" to ClassPlan("12c", base.classes.getValue("12c").lessons.reversed())))
        assertTrue(comparePlans(snapshot(base), snapshot(reordered)).isEmpty())
        val changed = base.copy(classes = mapOf("12c" to ClassPlan("12c", listOf(lesson.copy(room = "2"), Lesson(2, subject = "En")))))
        assertEquals(listOf("12c · 1. Stunde: Raum: 1 → 2"), comparePlans(snapshot(base), snapshot(changed)))
    }
    @Test fun doesNotInventPairingsForParallelCourses() {
        val old = TimetableDay(monday, classes = mapOf("12c" to ClassPlan("12c", listOf(Lesson(1, subject = "Ma"), Lesson(1, subject = "En")))))
        val new = old.copy(classes = mapOf("12c" to ClassPlan("12c", listOf(Lesson(1, subject = "Ma"), Lesson(1, subject = "De")))))
        assertEquals(listOf("12c · 1. Stunde: mehrere Einträge geändert"), comparePlans(snapshot(old), snapshot(new)))
        assertEquals(listOf("12c · 1. Stunde: Eintrag entfernt"), comparePlans(snapshot(old), snapshot(old.copy(classes = emptyMap()))))
    }
}
