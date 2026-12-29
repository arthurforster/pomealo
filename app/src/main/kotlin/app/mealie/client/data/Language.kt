package app.mealie.client.data

import android.content.res.Resources
import app.mealie.client.R
import java.util.Locale

/** The app's language, as the server and the formats need it. */
object Language {
    /**
     * Sets [Locale.getDefault] to the language the texts really appear in. If the app lacks the
     * phone's language, the texts are English, and dates and numbers should be, too.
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
     * The languages Mealie knows. It accepts exactly these tags; where a language appears more than
     * once, the first entry is the usual one.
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

    /** The tag under which Mealie knows the language [l]. */
    fun forServer(l: Locale = Locale.getDefault()): String {
        val lang =
            when (val s = l.language) {
                "nb",
                "nn" -> "no"
                "iw" -> "he"
                else -> s
            }
        val traditional = l.script == "Hant" || l.country in setOf("HK", "MO")
        val country = if (lang == "zh" && traditional) "TW" else l.country
        val known = mealie.filter { it.substringBefore('-') == lang }
        return "$lang-$country".takeIf { it in known } ?: known.firstOrNull() ?: "en-US"
    }
}
