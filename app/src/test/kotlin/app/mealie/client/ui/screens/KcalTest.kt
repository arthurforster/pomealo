package app.mealie.client.ui.screens

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class KcalTest {
    private val before = Locale.getDefault()

    @Before fun english() = Locale.setDefault(Locale.ENGLISH)

    @After fun reset() = Locale.setDefault(before)

    @Test
    fun `liest die Kalorien aus den üblichen Schreibweisen`() {
        assertEquals("340", kcal("340 kcal"))
        assertEquals("340", kcal("340.5"))
        assertEquals("1200", kcal("1,200 kcal"))
        assertEquals("340", kcal("340 kcal (1423 kJ)"))
        assertEquals("", kcal(null))
        assertEquals("", kcal("keine Angabe"))
    }
}
