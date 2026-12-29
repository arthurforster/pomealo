package app.mealie.client.data

import app.mealie.client.R

/** Version of a Mealie server, such as "v3.33.0". */
data class ServerVersion(val major: Int, val minor: Int, val patch: Int = 0) :
    Comparable<ServerVersion> {
    override fun compareTo(other: ServerVersion) =
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })

    override fun toString() = "$major.$minor"

    companion object {
        /** The oldest version whose API fits the app. */
        val OLDEST = ServerVersion(3, 0)
        private val pattern = Regex("""^v?(\d+)\.(\d+)(?:\.(\d+))?""")

        /** Null for builds like "develop" or "nightly". They count as new enough for everything. */
        fun parse(text: String?): ServerVersion? =
            pattern.find(text.orEmpty().trim())?.destructured?.let { (major, minor, patch) ->
                ServerVersion(major.toInt(), minor.toInt(), patch.toIntOrNull() ?: 0)
            }
    }
}

/**
 * Features not every supported server has. For a new one, add the version it came with and ask
 * [supports] where it is used. `tools/check_api.py` shows whether a server knows a call.
 */
enum class Feature(val since: ServerVersion) {
    /** Moving over from DVO Cook'n. */
    ImportCookn(ServerVersion(3, 4)),
    DeletePhoto(ServerVersion(3, 5)),
    /** Several recipes together as a zip file. */
    BulkExport(ServerVersion(3, 8)),
    /** Converting units by way of a fixed size. */
    StandardUnits(ServerVersion(3, 13)),
    /** Progress while fetching a link or reading pasted source text. */
    LinkProgress(ServerVersion(3, 13)),
    AiProviders(ServerVersion(3, 19)),
    /** Recipes from photos, texts and documents. */
    AiImport(ServerVersion(3, 23)),
    /** Signing in with the identity provider from within an app. */
    BrowserLogin(ServerVersion(3, 23)),
    /** Merging categories and tags. */
    MergeTags(ServerVersion(3, 25)),
    /** Substitutes, both on a food and on an ingredient. */
    Substitutions(ServerVersion(3, 26)),
    AiProviderTest(ServerVersion(3, 27)),
    /** Merging tools and labels, finding unused foods as well. */
    TidyFoods(ServerVersion(3, 29)),
    /** An amount of its own for each entry of the meal plan. */
    PlanAmount(ServerVersion(3, 29)),
    CalendarFeed(ServerVersion(3, 29)),
    /** Entries for a whole week without a fixed day. */
    WholeWeek(ServerVersion(3, 30)),
    AiPrompts(ServerVersion(3, 30)),
    PdfExport(ServerVersion(3, 31)),
    /** Order within a day. */
    PlanOrder(ServerVersion(3, 32)),
}

infix fun ServerVersion?.supports(feature: Feature) = this == null || this >= feature.since

class ServerTooOld(version: ServerVersion) :
    TellingException(txt(R.string.error_server_too_old, version, ServerVersion.OLDEST))
