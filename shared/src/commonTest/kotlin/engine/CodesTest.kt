package engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodesTest {
    @Test
    fun formatAndNormalize() {
        assertEquals("K7M2-QX9R", formatCode("K7M2QX9R"))
        assertEquals("K7M2QX9R", normalizeCode(" k7m2-qx9r "))
    }

    @Test
    fun newCodesAreEightSafeCharacters() {
        repeat(200) {
            val c = newRoomCode()
            assertEquals(8, c.length)
            assertTrue(c.none { it in "01IO" })
        }
    }

    @Test
    fun linkRoundTrip() {
        val link = JoinLink("K7M2QX9R", listOf("192.168.1.5", "10.0.0.7"), 8765)
        assertEquals(link, JoinLink.parse(link.toUri()))
    }

    @Test
    fun plainCodeIsAccepted() {
        assertEquals(JoinLink("K7M2QX9R", emptyList(), 0), JoinLink.parse("k7m2-qx9r"))
    }

    @Test
    fun garbageIsRejected() {
        assertNull(JoinLink.parse("hello world"))
        assertNull(JoinLink.parse("pulse://join?c=SHORT"))
    }
}
