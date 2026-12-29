package app.mealie.client.ui.screens

import android.app.Application
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class ServerSizeTest {
    private val before = Locale.getDefault()

    @After fun restoreLocale() = Locale.setDefault(before)

    /** The space between number and unit may be one that does not break. */
    private fun shown(size: String) = localSize(size).replace(Regex("\\p{Z}"), " ")

    @Test
    fun `sizes follow the language`() {
        Locale.setDefault(Locale.GERMANY)
        assertEquals("5,14 MB", shown("5.14 MB"))
        assertEquals("1023,99 kB", shown("1023.99 KB"))
        Locale.setDefault(Locale.US)
        assertEquals("5.14 MB", shown("5.14 MB"))
        Locale.setDefault(Locale.FRANCE)
        assertEquals("5,14 Mo", shown("5.14 MB"))
    }

    @Test
    fun `an unknown format stays as it is`() {
        assertEquals("", localSize(""))
        assertEquals("a lot", localSize("a lot"))
    }
}
