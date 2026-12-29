package app.mealie.client.data

import app.mealie.client.R
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DurationsTest {
    private val de = Locale.GERMAN
    private val en = Locale.ENGLISH

    private fun found(text: String, language: String) =
        Durations.findIn(text, Locale.forLanguageTag(language)).map { (r, s) ->
            text.substring(r) to s
        }

    @Test
    fun `liest Zeiten aus Mealie und getippte`() {
        assertEquals(5400L, Durations.parse("PT1H30M", en))
        assertEquals(5400L, Durations.parse("1 Std 30 Min", de))
        assertEquals(5400L, Durations.parse("1 hour 30 minutes", en))
        assertEquals(1200L, Durations.parse("20", en))
        assertEquals(5400L, Durations.parse("1,5 Stunden", de))
        assertNull(Durations.parse("über Nacht", de))
    }

    @Test
    fun `Deutsch und Englisch gelten in jeder Sprache`() {
        for (l in listOf("de", "en", "fr", "ja", "ar", "xx")) {
            assertEquals(
                listOf("10 Minuten" to 600L),
                found("Zugedeckt 10 Minuten ruhen lassen.", l),
            )
            assertEquals(listOf("45 minutes" to 2700L), found("Bake for 45 minutes.", l))
        }
    }

    @Test
    fun `bei einer Spanne zählt das Ende`() {
        assertEquals(listOf("10 bis 15 Min" to 900L), found("Etwa 10 bis 15 Min backen", "de"))
        assertEquals(listOf("10–15 min" to 900L), found("Simmer 10–15 min", "en"))
        assertEquals(listOf("10 à 15 minutes" to 900L), found("Cuire 10 à 15 minutes.", "fr"))
        assertEquals(listOf("10〜15分" to 900L), found("10〜15分煮る", "ja"))
        assertEquals(listOf("5 से 10 मिनट" to 600L), found("5 से 10 मिनट पकाएं", "hi"))
    }

    @Test
    fun `versteht weitere Sprachen`() {
        assertEquals(listOf("2 godziny" to 7200L), found("Odstaw na 2 godziny.", "pl"))
        assertEquals(listOf("30 минут" to 1800L), found("Варить 30 минут.", "ru"))
        assertEquals(listOf("20分钟" to 1200L), found("中火煮20分钟。", "zh"))
        assertEquals(listOf("20분" to 1200L), found("20분간 끓인다".replace("분간", "분"), "ko"))
        assertEquals(listOf("١٥ دقيقة" to 900L), found("تخبز لمدة ١٥ دقيقة", "ar"))
        assertEquals(found("30 min", "nb"), found("30 min", "no"))
    }

    @Test
    fun `was nur so ähnlich aussieht, ist keine Zeit`() {
        assertEquals(emptyList<Any>(), found("3 Mehlschwitzen und 5 Stück", "de"))
        assertEquals(emptyList<Any>(), found("Добавьте 2 ч. л. соли", "ru"))
        assertEquals(emptyList<Any>(), found("水を3分の1加える", "ja"))
        assertEquals(emptyList<Any>(), found("Aggiungere 2 g di sale", "it"))
        assertEquals(emptyList<Any>(), found("5 से अधिक", "hi"))
    }

    @Test
    fun `baut kurze Angaben ohne Null-Teile`() {
        assertEquals(
            listOf(txt(R.string.duration_hours, 1), txt(R.string.duration_minutes, 30)).joined(" "),
            Durations.compact(5400),
        )
        assertEquals(listOf(txt(R.string.duration_seconds, 45)).joined(" "), Durations.compact(45))
    }

    /**
     * Was die App selbst schreibt, muss sie auch wieder lesen können: Die Zeitfelder beim
     * Bearbeiten sind damit gefüllt.
     */
    @Test
    fun `liest die eigenen Kürzel in jeder übersetzten Sprache`() {
        val seconds = mapOf("days" to 86400L, "hours" to 3600L, "minutes" to 60L, "seconds" to 1L)
        var checked = 0
        File("src/main/res")
            .listFiles { f -> File(f, "strings.xml").exists() }!!
            .forEach { dir ->
                val xml = File(dir, "strings.xml").readText()
                fun text(key: String) = Regex("""name="$key">([^<]*)<""").find(xml)!!.groupValues[1]
                val language = Locale.forLanguageTag(text("language_tag"))
                seconds.forEach { (unit, s) ->
                    val shown = text("duration_$unit").replace("%1\$d", "7").trim('"')
                    assertEquals("${dir.name}: $shown", 7 * s, Durations.parse(shown, language))
                    checked++
                }
            }
        assertTrue(checked >= 8)
    }
}
