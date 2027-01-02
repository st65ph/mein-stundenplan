package de.meinstundenplan.app.data.model

import java.time.LocalDate
import java.time.LocalTime

/**
 * Domain-Modelle für Vertretungspläne (Indiware VpMobil XML).
 * Basiert auf dem öffentlichen XML-Format von stundenplan24.de.
 */

enum class PlanType { KLASSEN, LEHRER, RAEUME }

fun isCancellationMarker(subject: String?): Boolean = subject?.filterNot { it.isWhitespace() } == "---"

data class TimetableDay(
    val date: LocalDate,
    val timestamp: String? = null,       // z. B. "31.08.2026, 16:54"
    val planType: PlanType = PlanType.KLASSEN,
    val freeDays: List<LocalDate> = emptyList(),
    val classes: Map<String, ClassPlan> = emptyMap(),   // Kurz -> Plan
    val teachers: Map<String, TeacherPlan> = emptyMap(),
    val rooms: Map<String, RoomPlan> = emptyMap(),
    val additionalInfo: String? = null,
    val schoolNumber: String? = null,
    val weekCode: String? = null       // exact <Kopf><woche> value from the dated plan
) {
    val isFreeDay: Boolean get() = freeDays.contains(date)
}

data class ClassPlan(
    val shortName: String,               // z. B. "9b"
    val lessons: List<Lesson> = emptyList(),
    val courses: List<Course> = emptyList(),
    val exams: List<Exam> = emptyList()
)

data class TeacherPlan(
    val shortName: String,
    val lessons: List<Lesson> = emptyList(),
    val supervisions: List<Supervision> = emptyList()
)

data class RoomPlan(
    val shortName: String,
    val lessons: List<Lesson> = emptyList()
)

data class Lesson(
    val period: Int,                     // Stundennummer (St)
    val startTime: LocalTime? = null,    // Beginn
    val endTime: LocalTime? = null,      // Ende
    val subject: String? = null,         // Fa
    val subjectChanged: Boolean = false, // FaGeaendert
    val teacher: String? = null,         // Le
    val teacherChanged: Boolean = false, // LeGeaendert
    val room: String? = null,            // Ra
    val roomChanged: Boolean = false,    // RaGeaendert
    val courseNumber: String? = null,    // Nr
    val info: String? = null,            // If
    val isCancelled: Boolean = false     // abgeleitet aus info / subject
) {
    val displaySubject: String get() = if (isCancellationMarker(subject)) "Ausfall" else subject?.takeIf { it.isNotBlank() } ?: "–"
    val isChanged: Boolean get() = subjectChanged || teacherChanged || roomChanged
    val timeRange: String
        get() = if (startTime != null && endTime != null) "$startTime – $endTime" else ""
}

data class Course(
    val number: String,                  // KKz / Nr
    val teacher: String? = null,
    val group: String? = null,
    val subject: String? = null
)

data class Exam(
    val grade: String? = null,
    val course: String? = null,
    val teacher: String? = null,
    val period: Int? = null,
    val start: String? = null,
    val duration: String? = null,
    val info: String? = null
)

data class Supervision(
    val day: String? = null,
    val beforePeriod: String? = null,
    val time: String? = null,
    val place: String? = null,
    val teachers: List<String> = emptyList()
)

/** Für die Update-Seite: GitHub Release Info */
data class AppRelease(
    val version: String,
    val tagName: String,
    val name: String,
    val body: String,
    val publishedAt: String,
    val apkUrl: String?,
    val isPrerelease: Boolean,
    val isLatest: Boolean = false
)
