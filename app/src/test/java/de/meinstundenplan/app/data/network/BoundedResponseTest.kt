package de.meinstundenplan.app.data.network

import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class BoundedResponseTest {
    @Test fun acceptsResponseAtLimitAndRejectsLarger() {
        assertEquals("abc", "abc".toResponseBody().use { it.readLimited(3) })
        assertEquals("", "".toResponseBody().use { it.readLimited(3) })
        assertThrows(IllegalArgumentException::class.java) { "abcd".toResponseBody().use { it.readLimited(3) } }
    }
    @Test fun limitCountsBytesRatherThanCharacters() {
        assertThrows(IllegalArgumentException::class.java) { "äö".toResponseBody().use { it.readLimited(3) } }
    }
}
