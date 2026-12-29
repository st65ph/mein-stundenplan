package de.meinstundenplan.app.data.cache

import de.meinstundenplan.app.data.model.PlanType
import java.time.LocalDate

internal fun planCachePrefix(schoolId: Long) = "plan:$schoolId:"
internal fun planCacheKey(schoolId: Long, server: Int, type: PlanType, date: LocalDate) = "${planCachePrefix(schoolId)}$server:${type.name}:$date"
internal fun keysToEvict(entries: List<Pair<String, Long>>, limit: Int = 60): List<String> =
    entries.sortedByDescending { it.second }.drop(limit).map { it.first }
