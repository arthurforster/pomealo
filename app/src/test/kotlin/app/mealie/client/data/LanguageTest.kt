package app.mealie.client.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageTest {
    private fun server(tag: String) = Language.forServer(Locale.forLanguageTag(tag))

    @Test
    fun `nennt dem Server nur Sprachen, die er kennt`() {
        assertEquals("de-DE", server("de"))
        assertEquals("de-DE", server("de-AT"))
        assertEquals("en-US", server("en"))
        assertEquals("en-GB", server("en-GB"))
        assertEquals("fr-CA", server("fr-CA"))
        assertEquals("fr-FR", server("fr-CH"))
        assertEquals("pt-BR", server("pt-BR"))
        assertEquals("pt-PT", server("pt-PT"))
        assertEquals("no-NO", server("nb-NO"))
        assertEquals("he-IL", server("iw"))
        assertEquals("zh-CN", server("zh-Hans-CN"))
        assertEquals("zh-TW", server("zh-Hant-HK"))
        assertEquals("zh-TW", server("zh-TW"))
    }

    @Test
    fun `ohne passende Sprache antwortet er englisch`() {
        assertEquals("en-US", server("hi-IN"))
        assertEquals("en-US", server("und"))
    }
}
