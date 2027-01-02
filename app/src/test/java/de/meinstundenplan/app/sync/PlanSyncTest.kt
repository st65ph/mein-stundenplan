package de.meinstundenplan.app.sync

import de.meinstundenplan.app.data.model.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PlanSyncTest {
    private val monday = LocalDate.of(2027, 1, 4)
    @Test fun reportsWhyNotificationsAreBlocked() {
        assertTrue(notificationBlockReason(false, false, false)!!.contains("Berechtigung"))
        assertTrue(notificationBlockReason(true, false, false)!!.contains("deaktiviert"))
        assertTrue(notificationBlockReason(true, true, false)!!.contains("Kanal"))
        assertNull(notificationBlockReason(true, true, true))
    }
    @Test fun snapshotsAreSeparatedBySchoolServerAndDate() {
        val key = snapshotKey(1, 0, monday)
        assertNotEquals(key, snapshotKey(2, 0, monday))
        assertNotEquals(key, snapshotKey(1, 1, monday))
        assertNotEquals(key, snapshotKey(1, 0, monday.plusDays(1)))
    }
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
    @Test fun favoritesAndSubjectsLimitChanges() {
        val old = TimetableDay(monday, classes = mapOf(
            "12c" to ClassPlan("12c", listOf(Lesson(1, subject = "Ma", room = "1"), Lesson(2, subject = "En", room = "1"))),
            "10a" to ClassPlan("10a", listOf(Lesson(1, subject = "Ma", room = "1")))
        ))
        val new = old.copy(classes = mapOf(
            "12c" to ClassPlan("12c", listOf(Lesson(1, subject = "Ma", room = "2"), Lesson(2, subject = "En", room = "2"))),
            "10a" to ClassPlan("10a", listOf(Lesson(1, subject = "Ma", room = "2")))
        ))
        val filter = FavoriteFilter(PlanType.KLASSEN, "12c", setOf("En"))
        assertEquals(listOf("12c · 1. Stunde: Raum: 1 → 2"), notificationChanges(snapshot(old), snapshot(new), listOf(filter)))
        assertEquals(listOf("Es gibt eine Veränderung."), notificationChanges(snapshot(old), snapshot(new), emptyList()))
        assertTrue(notificationChanges(snapshot(old), snapshot(old), emptyList()).isEmpty())
        assertTrue(notificationChanges(snapshot(old), snapshot(new), listOf(FavoriteFilter(PlanType.KLASSEN, "9a", emptySet()))).isEmpty())
    }
    @Test fun teacherAndRoomFavoritesUseOldAndNewAndUnionWithoutDuplicates() {
        val old = TimetableDay(monday, classes = mapOf("12c" to ClassPlan("12c", listOf(Lesson(1, subject = "Ma", teacher = "AB; CD", room = "101")))))
        val new = old.copy(classes = mapOf("12c" to ClassPlan("12c", listOf(Lesson(1, subject = "Ma", teacher = "EF", room = "102")))))
        val filters = listOf(FavoriteFilter(PlanType.LEHRER, "AB", emptySet()), FavoriteFilter(PlanType.RAEUME, "102", emptySet()))
        assertEquals(listOf("12c · 1. Stunde: Lehrer: AB; CD → EF; Raum: 101 → 102"), notificationChanges(snapshot(old), snapshot(new), filters))
        assertEquals(listOf("12c · 1. Stunde: Eintrag entfernt"), notificationChanges(snapshot(old), snapshot(new), filters.take(1)))
        assertTrue(notificationChanges(snapshot(old), snapshot(new), listOf(FavoriteFilter(PlanType.RAEUME, "101", setOf("Ma")))).isEmpty())
    }
    @Test fun subjectVisibilityChangesAreAppliedToBothSnapshots() {
        val old = TimetableDay(monday, classes = mapOf("12c" to ClassPlan("12c", listOf(Lesson(1, subject = "Ma")))))
        val current = old.copy(classes = mapOf("12c" to ClassPlan("12c", listOf(Lesson(1, subject = "En")))))
        assertEquals(listOf("12c · 1. Stunde: Eintrag entfernt"), notificationChanges(snapshot(old), snapshot(current), listOf(FavoriteFilter(PlanType.KLASSEN, "12c", setOf("En")))))
        assertTrue(notificationChanges(snapshot(old), snapshot(current), listOf(FavoriteFilter(PlanType.KLASSEN, "12c", setOf("Ma", "En")))).isEmpty())
        assertTrue(notificationChanges(snapshot(old), snapshot(old), listOf(FavoriteFilter(PlanType.KLASSEN, "12c", setOf("Ma")))).isEmpty())
    }
}
