package de.meinstundenplan.app.data.derived

import de.meinstundenplan.app.data.model.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DerivedPlanTest {
    private val day = TimetableDay(LocalDate.of(2027, 1, 4), classes = mapOf(
        "12c" to ClassPlan("12c", listOf(Lesson(2, subject = "Ma", teacher = "AB; CD", room = "101", info = "Hinweis"))),
        "10a" to ClassPlan("10a", listOf(Lesson(1, teacher = "AB", room = "101"), Lesson(3, teacher = "", room = null)))
    ))
    @Test fun teacherPlansKeepClassesAndAllParallelLessons() {
        val result = derivePlan(day, PlanType.LEHRER)
        assertEquals(setOf("AB", "CD"), result.classes.keys)
        assertEquals(listOf(1, 2), result.classes.getValue("AB").lessons.map { it.period })
        assertEquals("Klasse: 12c · Hinweis", result.classes.getValue("CD").lessons.single().info)
    }
    @Test fun roomPlansAreIncompleteDataNotFreeRoomClaims() {
        val result = derivePlan(day, PlanType.RAEUME)
        assertEquals(2, result.classes.getValue("101").lessons.size)
        assertEquals(PlanType.RAEUME, result.planType)
    }
}
