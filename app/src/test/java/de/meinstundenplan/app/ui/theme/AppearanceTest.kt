package de.meinstundenplan.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test fun statusIconsContrastWithTheActualSurface() {
        assertTrue(useDarkStatusIcons(Color.White))
        assertTrue(useDarkStatusIcons(Color(0xFFF6FBF2)))
        assertTrue(useDarkStatusIcons(Color(0xFF808080)))
        assertFalse(useDarkStatusIcons(Color.Black))
        assertFalse(useDarkStatusIcons(Color(0xFF101510)))
        assertFalse(useDarkStatusIcons(Color(0xFF663399)))
    }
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
