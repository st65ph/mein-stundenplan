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
    @Test fun comparesLessonContentButNotTimestampOrOrder() {
        val lesson = Lesson(1, subject = "Ma", room = "1")
        val base = TimetableDay(monday, timestamp = "old", classes = mapOf("12c" to ClassPlan("12c", listOf(lesson, Lesson(2, subject = "En")))))
        val reordered = base.copy(timestamp = "new", classes = mapOf("12c" to ClassPlan("12c", base.classes.getValue("12c").lessons.reversed())))
        assertEquals(planFingerprint(base), planFingerprint(reordered))
        val changed = base.copy(classes = mapOf("12c" to ClassPlan("12c", listOf(lesson.copy(room = "2")))))
        assertNotEquals(planFingerprint(base), planFingerprint(changed))
    }
}
