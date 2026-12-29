package app.mealie.client.data

import android.content.res.Resources
import app.mealie.client.R
import java.util.Locale

/** Die Sprache der App und was davon Server und Formate brauchen. */
object Language {
    /**
     * Stellt [Locale.getDefault] auf die Sprache, in der die Texte wirklich erscheinen. Gibt es die
     * Sprache des Handys in der App nicht, sind die Texte englisch, und dann sollen es auch Datum
     * und Zahlen sein.
     */
    fun apply(res: Resources) {
        val shown = Locale.forLanguageTag(res.getString(R.string.language_tag))
        val wanted = res.configuration.locales
        Locale.setDefault(
            (0 until wanted.size()).map(wanted::get).firstOrNull { it.language == shown.language }
                ?: shown
        )
    }

    /**
     * Sprachen, die Mealie kennt. Es nimmt nur genau diese Kürzel an; steht eine Sprache mehrfach
     * da, gilt der erste Eintrag als üblich.
     */
    private val mealie =
        listOf(
            "af-ZA",
            "ar-SA",
            "bg-BG",
            "ca-ES",
            "cs-CZ",
            "da-DK",
            "de-DE",
            "el-GR",
            "en-US",
            "en-GB",
            "es-ES",
            "et-EE",
            "fi-FI",
            "fr-FR",
            "fr-BE",
            "fr-CA",
            "gl-ES",
            "he-IL",
            "hr-HR",
            "hu-HU",
            "is-IS",
            "it-IT",
            "ja-JP",
            "ko-KR",
            "lt-LT",
            "lv-LV",
            "nl-NL",
            "no-NO",
            "pl-PL",
            "pt-BR",
            "pt-PT",
            "ro-RO",
            "ru-RU",
            "sk-SK",
            "sl-SI",
            "sr-SP",
            "sv-SE",
            "tr-TR",
            "uk-UA",
            "vi-VN",
            "zh-CN",
            "zh-TW",
        )

    /** Das Kürzel, unter dem Mealie die Sprache [l] kennt. */
    fun forServer(l: Locale = Locale.getDefault()): String {
        val lang =
            when (val s = l.language) {
                "nb",
                "nn" -> "no"
                "iw" -> "he"
                else -> s
            }
        val land =
            if (lang == "zh" && (l.script == "Hant" || l.country in setOf("HK", "MO"))) "TW"
            else l.country
        val all = mealie.filter { it.substringBefore('-') == lang }
        return all.firstOrNull { it.substringAfter('-') == land } ?: all.firstOrNull() ?: "en-US"
    }
}
