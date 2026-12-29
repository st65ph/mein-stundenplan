package de.meinstundenplan.app.ui.theme

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ImportedFontsTest {
    @Test fun recognizesSupportedStandaloneFontFormats() {
        assertTrue(supportedFontHeader(byteArrayOf(0, 1, 0, 0)))
        assertTrue(supportedFontHeader("OTTO".toByteArray()))
        assertTrue(supportedFontHeader("true".toByteArray()))
        assertFalse(supportedFontHeader("wOFF".toByteArray()))
        assertFalse(supportedFontHeader("ttcf".toByteArray()))
        assertFalse(supportedFontHeader(byteArrayOf(0, 1)))
    }

    @Test fun copyEnforcesLimitAndRejectsEmptyFiles() {
        val bytes = ByteArray(10) { it.toByte() }
        val output = ByteArrayOutputStream()
        copyFontBytes(ByteArrayInputStream(bytes), output, 10)
        assertArrayEquals(bytes, output.toByteArray())
        assertThrows(IllegalArgumentException::class.java) { copyFontBytes(ByteArrayInputStream(bytes), ByteArrayOutputStream(), 9) }
        assertThrows(IllegalArgumentException::class.java) { copyFontBytes(ByteArrayInputStream(byteArrayOf()), ByteArrayOutputStream(), 10) }
    }
}
