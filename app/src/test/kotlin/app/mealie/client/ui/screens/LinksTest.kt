package app.mealie.client.ui.screens

import app.mealie.client.data.Recipe
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksTest {
    @Test
    fun `erkennt Einladungen und Links zum Zurücksetzen`() {
        assertEquals(
            Triple("https://kueche.example", Step.Register, "abc-1"),
            ticketOf(" https://kueche.example/register?token=abc-1 "),
        )
        assertEquals(
            Triple("http://192.168.0.5:9000/mealie", Step.Reset, "a+b"),
            ticketOf("http://192.168.0.5:9000/mealie/reset-password/?token=a%2Bb"),
        )
        assertNull(ticketOf("https://kueche.example"))
        assertNull(ticketOf("https://kueche.example/register"))
    }

    @Test
    fun `Aktionen bekommen die Angaben des Rezepts`() {
        val r = Recipe(id = "7", slug = "suppe", recipeServings = 4.0, recipeYield = "Teller")
        assertEquals(
            "https://x/?r=https://m/suppe&p=6&y=1.5&t=Teller&s=suppe&i=7",
            filled(
                "https://x/?r=\${url}&p=\${servings}&y=\${yieldQuantity}&t=\${yieldText}&s=\${slug}&i=\${id}",
                r,
                "https://m/suppe",
                1.5,
            ),
        )
    }

    @Test
    fun `Uhrzeiten von Webhooks überstehen Hin und Zurück`() {
        val india = ZoneId.of("Asia/Kolkata")
        assertEquals("10:30", toUtc("16:00", india))
        assertEquals("16:00", toLocal("10:30", india))
        assertEquals("00:15", toLocal("00:15:00", ZoneOffset.UTC))
        assertEquals("16:00", toLocal("", india))
    }
}
