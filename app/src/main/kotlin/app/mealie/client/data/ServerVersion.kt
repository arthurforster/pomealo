package app.mealie.client.data

import java.io.IOException

/** Version eines Mealie-Servers, z. B. „v3.33.0“. */
data class ServerVersion(val major: Int, val minor: Int, val patch: Int = 0) : Comparable<ServerVersion> {
    override fun compareTo(other: ServerVersion) = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
    override fun toString() = "$major.$minor"

    companion object {
        /** Älteste Version, deren Schnittstelle zur App passt. */
        val OLDEST = ServerVersion(3, 0)
        private val pattern = Regex("""^v?(\d+)\.(\d+)(?:\.(\d+))?""")

        /** Null bei Entwicklungsständen wie „develop“ oder „nightly“. Sie gelten als neu genug für alles. */
        fun parse(text: String?): ServerVersion? = pattern.find(text.orEmpty().trim())?.destructured?.let { (major, minor, patch) ->
            ServerVersion(major.toInt(), minor.toInt(), patch.toIntOrNull() ?: 0)
        }
    }
}

/**
 * Funktionen, die nicht jeder unterstützte Server kennt. Kommt eine neue dazu, trägt man hier ein, seit wann es sie
 * gibt, und fragt an der passenden Stelle [supports]. Ob ein Aufruf existiert, zeigt werkzeuge/api-abgleich.py.
 */
enum class Feature(val since: ServerVersion) {
    /** Fortschritt beim Holen eines Links. */
    LinkProgress(ServerVersion(3, 13)),
    AiProviders(ServerVersion(3, 19)),
    /** Rezepte aus Fotos, Texten und Dokumenten. */
    AiImport(ServerVersion(3, 23)),
    /** Anmeldung über den Identitätsanbieter aus einer App heraus. */
    BrowserLogin(ServerVersion(3, 23)),
    AiProviderTest(ServerVersion(3, 27)),
}

infix fun ServerVersion?.supports(feature: Feature) = this == null || this >= feature.since

class ServerTooOld(version: ServerVersion) :
    IOException("Dein Mealie ist noch auf Version $version. Pomealo braucht mindestens ${ServerVersion.OLDEST}.")
