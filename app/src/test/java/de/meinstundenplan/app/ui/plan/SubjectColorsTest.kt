package de.meinstundenplan.app.ui.plan

import org.junit.Assert.*
import org.junit.Test

class SubjectColorsTest {
    @Test fun validatesColorInput() {
        assertTrue(validSubjectColor("#aBc012"))
        listOf("red", "#123", "#12345678", "#12345g").forEach { assertFalse(validSubjectColor(it)) }
    }
}
