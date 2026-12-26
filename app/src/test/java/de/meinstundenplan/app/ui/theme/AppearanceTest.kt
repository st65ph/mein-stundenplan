package de.meinstundenplan.app.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test fun acceptsSixDigitRgbColors() {
        assertTrue(validHex("#FFF8F0"))
        assertTrue(validHex("#12abEF"))
        assertTrue(validHex("#000000"))
    }
    @Test fun rejectsInvalidOrUnsupportedFormats() {
        listOf("", "FFF8F0", "#FFF", "#12345678", "#GG0000", " #FFFFFF", "#000000\n").forEach {
            assertFalse(validHex(it))
        }
    }
}
