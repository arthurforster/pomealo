package app.mealie.client.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerVersionTest {
    @Test
    fun `reads versions with and without v`() {
        assertEquals(ServerVersion(3, 33, 0), ServerVersion.parse("v3.33.0"))
        assertEquals(ServerVersion(3, 9, 2), ServerVersion.parse(" 3.9.2 "))
        assertEquals(ServerVersion(3, 0), ServerVersion.parse("3.0"))
        assertEquals(ServerVersion(3, 0, 0), ServerVersion.parse("v3.0.0b1"))
    }

    @Test
    fun `development builds have no version and support everything`() {
        for (text in listOf("develop", "nightly", "", null)) {
            assertNull(ServerVersion.parse(text))
            assertTrue(Feature.entries.all { ServerVersion.parse(text) supports it })
        }
    }

    @Test
    fun `compares numbers, not letters`() {
        assertTrue(ServerVersion(3, 9) < ServerVersion(3, 13))
        assertTrue(ServerVersion(2, 40) < ServerVersion.OLDEST)
        assertTrue(ServerVersion(3, 23, 1) > ServerVersion(3, 23))
    }

    @Test
    fun `features start exactly with their version`() {
        assertFalse(ServerVersion(3, 22, 9) supports Feature.AiImport)
        assertTrue(ServerVersion(3, 23) supports Feature.AiImport)
        assertFalse(ServerVersion.OLDEST supports Feature.AiProviders)
    }
}
