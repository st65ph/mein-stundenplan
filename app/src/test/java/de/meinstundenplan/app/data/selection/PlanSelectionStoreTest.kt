package de.meinstundenplan.app.data.selection

import de.meinstundenplan.app.data.model.PlanType
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanSelectionStoreTest {
    private class Memory : SelectionStorage {
        val values = mutableMapOf<String, String>()
        override fun get(key: String): String? = values[key]
        override fun put(values: Map<String, String>) { this.values.putAll(values) }
        override fun remove(keys: List<String>) { keys.forEach { values.remove(it) } }
    }

    @Test fun selectionsSurviveStoreRecreationAndAreSeparatePerSchoolAndType() {
        val memory = Memory()
        val store = PlanSelectionStore(memory)
        store.save(1, PlanSelection(PlanType.KLASSEN, "12c"))
        store.save(2, PlanSelection(PlanType.KLASSEN, "8a"))
        store.save(1, PlanSelection(PlanType.LEHRER, "AB"))
        val reopened = PlanSelectionStore(memory)
        assertEquals(PlanSelection(PlanType.LEHRER, "AB"), reopened.load(1))
        assertEquals(PlanSelection(PlanType.KLASSEN, "12c"), reopened.loadType(1, PlanType.KLASSEN))
        assertEquals(PlanSelection(PlanType.KLASSEN, "8a"), reopened.load(2))
        reopened.save(1, reopened.loadType(1, PlanType.KLASSEN))
        assertEquals(PlanSelection(PlanType.KLASSEN, "12c"), PlanSelectionStore(memory).load(1))
    }

    @Test fun missingOrUnknownTypeFallsBackToClassesAndDeletionIsScoped() {
        val memory = Memory()
        val store = PlanSelectionStore(memory)
        store.save(1, PlanSelection(PlanType.KLASSEN, "12c"))
        store.save(2, PlanSelection(PlanType.KLASSEN, "8a"))
        memory.values["last_plan_type_1"] = "unknown"
        assertEquals(PlanSelection(PlanType.KLASSEN, "12c"), store.load(1))
        store.remove(1)
        assertEquals(PlanSelection(PlanType.KLASSEN, ""), store.load(1))
        assertEquals(PlanSelection(PlanType.KLASSEN, "8a"), store.load(2))
    }
}
