package app.mealie.client.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerVersionTest {
    @Test
    fun `liest Versionen mit und ohne v`() {
        assertEquals(ServerVersion(3, 33, 0), ServerVersion.parse("v3.33.0"))
        assertEquals(ServerVersion(3, 9, 2), ServerVersion.parse(" 3.9.2 "))
        assertEquals(ServerVersion(3, 0), ServerVersion.parse("3.0"))
        assertEquals(ServerVersion(3, 0, 0), ServerVersion.parse("v3.0.0b1"))
    }

    @Test
    fun `Entwicklungsstände haben keine Version und können alles`() {
        for (text in listOf("develop", "nightly", "", null)) {
            assertNull(ServerVersion.parse(text))
            assertTrue(Feature.entries.all { ServerVersion.parse(text) supports it })
        }
    }

    @Test
    fun `vergleicht Zahlen und nicht Buchstaben`() {
        assertTrue(ServerVersion(3, 9) < ServerVersion(3, 13))
        assertTrue(ServerVersion(2, 40) < ServerVersion.OLDEST)
        assertTrue(ServerVersion(3, 23, 1) > ServerVersion(3, 23))
    }

    @Test
    fun `Funktionen gibt es genau ab ihrer Version`() {
        assertFalse(ServerVersion(3, 22, 9) supports Feature.AiImport)
        assertTrue(ServerVersion(3, 23) supports Feature.AiImport)
        assertFalse(ServerVersion.OLDEST supports Feature.AiProviders)
    }
}
