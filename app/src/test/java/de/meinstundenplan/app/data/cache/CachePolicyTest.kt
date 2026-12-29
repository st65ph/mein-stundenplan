package de.meinstundenplan.app.data.cache

import de.meinstundenplan.app.data.model.PlanType
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CachePolicyTest {
    @Test fun keysSeparateSchoolServerTypeAndDate() {
        val date = LocalDate.of(2027, 1, 4)
        val keys = setOf(
            planCacheKey(1, 0, PlanType.KLASSEN, date), planCacheKey(2, 0, PlanType.KLASSEN, date),
            planCacheKey(1, 3, PlanType.KLASSEN, date), planCacheKey(1, 0, PlanType.LEHRER, date),
            planCacheKey(1, 0, PlanType.KLASSEN, date.plusDays(1))
        )
        assertEquals(5, keys.size)
        assertFalse(planCacheKey(11, 0, PlanType.KLASSEN, date).startsWith(planCachePrefix(1)))
    }
    @Test fun evictsOldestOnlyWhenOverLimit() {
        val entries = (1..62).map { "plan-$it" to it.toLong() }
        assertEquals(listOf("plan-2", "plan-1"), keysToEvict(entries))
        assertTrue(keysToEvict(entries.take(60)).isEmpty())
    }
}
