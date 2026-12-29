package de.meinstundenplan.app.sync

import de.meinstundenplan.app.data.model.TimetableDay

internal data class LessonSnapshot(
    val period: Int, val start: String, val end: String, val subject: String, val teacher: String,
    val room: String, val course: String, val info: String, val subjectChanged: Boolean,
    val teacherChanged: Boolean, val roomChanged: Boolean, val cancelled: Boolean
)
internal data class PlanSnapshot(val classes: Map<String, List<LessonSnapshot>>)

internal fun snapshot(day: TimetableDay): PlanSnapshot = PlanSnapshot(day.classes.mapValues { (_, plan) ->
    plan.lessons.map { lesson -> LessonSnapshot(lesson.period, lesson.startTime?.toString().orEmpty(), lesson.endTime?.toString().orEmpty(),
        lesson.subject.orEmpty(), lesson.teacher.orEmpty(), lesson.room.orEmpty(), lesson.courseNumber.orEmpty(), lesson.info.orEmpty(),
        lesson.subjectChanged, lesson.teacherChanged, lesson.roomChanged, lesson.isCancelled) }
})

private fun describeSingle(old: LessonSnapshot, new: LessonSnapshot): String {
    val changes = mutableListOf<String>()
    fun field(label: String, before: String, after: String) {
        if (before != after) changes += "$label: ${before.ifBlank { "–" }} → ${after.ifBlank { "–" }}"
    }
    field("Fach", old.subject, new.subject); field("Lehrer", old.teacher, new.teacher)
    field("Raum", old.room, new.room); field("Beginn", old.start, new.start); field("Ende", old.end, new.end)
    field("Kurs", old.course, new.course); field("Info", old.info, new.info)
    if (old.cancelled != new.cancelled) changes += if (new.cancelled) "entfällt" else "Entfall aufgehoben"
    if (old.subjectChanged != new.subjectChanged || old.teacherChanged != new.teacherChanged || old.roomChanged != new.roomChanged) changes += "Änderungsmarkierung angepasst"
    return changes.joinToString("; ").ifEmpty { "Eintrag geändert" }
}

internal fun comparePlans(old: PlanSnapshot, new: PlanSnapshot): List<String> {
    val changes = mutableListOf<String>()
    for (className in (old.classes.keys + new.classes.keys).sorted()) {
        val before = old.classes[className].orEmpty().groupBy { it.period }
        val after = new.classes[className].orEmpty().groupBy { it.period }
        for (period in (before.keys + after.keys).sorted()) {
            val left = before[period].orEmpty(); val right = after[period].orEmpty()
            // Compare as multisets so order alone does not create notifications.
            if (left.groupingBy { it }.eachCount() == right.groupingBy { it }.eachCount()) continue
            val detail = when {
                left.isEmpty() -> "Eintrag hinzugefügt"
                right.isEmpty() -> "Eintrag entfernt"
                left.size == 1 && right.size == 1 -> describeSingle(left.single(), right.single())
                else -> "mehrere Einträge geändert"
            }
            changes += "$className · $period. Stunde: $detail"
        }
        if (before.isEmpty() && after.isEmpty() && (className in old.classes) != (className in new.classes)) changes += "$className: Plan geändert"
    }
    return changes
}
