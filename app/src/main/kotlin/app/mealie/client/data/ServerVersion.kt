package app.mealie.client.data

import app.mealie.client.R

/** Version eines Mealie-Servers, z. B. „v3.33.0“. */
data class ServerVersion(val major: Int, val minor: Int, val patch: Int = 0) :
    Comparable<ServerVersion> {
    override fun compareTo(other: ServerVersion) =
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })

    override fun toString() = "$major.$minor"

    companion object {
        /** Älteste Version, deren Schnittstelle zur App passt. */
        val OLDEST = ServerVersion(3, 0)
        private val pattern = Regex("""^v?(\d+)\.(\d+)(?:\.(\d+))?""")

        /**
         * Null bei Entwicklungsständen wie „develop“ oder „nightly“. Sie gelten als neu genug für
         * alles.
         */
        fun parse(text: String?): ServerVersion? =
            pattern.find(text.orEmpty().trim())?.destructured?.let { (major, minor, patch) ->
                ServerVersion(major.toInt(), minor.toInt(), patch.toIntOrNull() ?: 0)
            }
    }
}

/**
 * Funktionen, die nicht jeder unterstützte Server kennt. Kommt eine neue dazu, trägt man hier ein,
 * seit wann es sie gibt, und fragt an der passenden Stelle [supports]. Ob ein Aufruf existiert,
 * zeigt werkzeuge/api-abgleich.py.
 */
enum class Feature(val since: ServerVersion) {
    /** Umzug aus DVO Cook'n. */
    ImportCookn(ServerVersion(3, 4)),
    DeletePhoto(ServerVersion(3, 5)),
    /** Mehrere Rezepte zusammen als Zip-Datei. */
    BulkExport(ServerVersion(3, 8)),
    /** Umrechnen von Einheiten über eine feste Größe. */
    StandardUnits(ServerVersion(3, 13)),
    /** Fortschritt beim Holen eines Links und beim Einfügen von Quelltext. */
    LinkProgress(ServerVersion(3, 13)),
    AiProviders(ServerVersion(3, 19)),
    /** Rezepte aus Fotos, Texten und Dokumenten. */
    AiImport(ServerVersion(3, 23)),
    /** Anmeldung über den Identitätsanbieter aus einer App heraus. */
    BrowserLogin(ServerVersion(3, 23)),
    /** Kategorien und Tags zusammenführen. */
    MergeTags(ServerVersion(3, 25)),
    /** Ersatz für ein Lebensmittel, am Lebensmittel und an der Zutat. */
    Substitutions(ServerVersion(3, 26)),
    AiProviderTest(ServerVersion(3, 27)),
    /**
     * Küchengeräte und Einkaufskategorien zusammenführen, Unbenutztes auch bei Lebensmitteln
     * finden.
     */
    TidyFoods(ServerVersion(3, 29)),
    /** Eigene Menge je Eintrag im Planer. */
    PlanAmount(ServerVersion(3, 29)),
    CalendarFeed(ServerVersion(3, 29)),
    /** Einträge für eine ganze Woche ohne festen Tag. */
    WholeWeek(ServerVersion(3, 30)),
    AiPrompts(ServerVersion(3, 30)),
    PdfExport(ServerVersion(3, 31)),
    /** Reihenfolge innerhalb eines Tages. */
    PlanOrder(ServerVersion(3, 32)),
}

infix fun ServerVersion?.supports(feature: Feature) = this == null || this >= feature.since

class ServerTooOld(version: ServerVersion) :
    TellingException(txt(R.string.error_server_too_old, version, ServerVersion.OLDEST))
