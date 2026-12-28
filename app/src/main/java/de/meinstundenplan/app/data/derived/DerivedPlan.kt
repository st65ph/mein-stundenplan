package de.meinstundenplan.app.data.derived

import de.meinstundenplan.app.data.model.*

/** Only transforms class data already returned by the school; it does not request protected plans. */
internal fun derivePlan(source: TimetableDay, type: PlanType): TimetableDay {
    require(type == PlanType.LEHRER || type == PlanType.RAEUME)
    val groups = linkedMapOf<String, MutableList<Lesson>>()
    source.classes.forEach { (className, classPlan) ->
        classPlan.lessons.forEach { lesson ->
            val field = if (type == PlanType.LEHRER) lesson.teacher else lesson.room
            field.orEmpty().split(';', ',').map { it.trim() }.filter { it.isNotEmpty() && it != "---" && it != "-" }.distinct().forEach { name ->
                val details = listOf("Klasse: $className", lesson.info?.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" · ")
                groups.getOrPut(name) { mutableListOf() }.add(lesson.copy(info = details))
            }
        }
    }
    return source.copy(planType = type, classes = groups.mapValues { (name, lessons) -> ClassPlan(name, lessons.sortedBy { it.period }) })
}
