package app.mealie.client.ui

import androidx.navigation3.runtime.NavKey
import app.mealie.client.data.Recipe
import app.mealie.client.data.RecipeSummary
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
    @Serializable data object Home : Route

    /**
     * [source] macht den Schlüssel der geteilten Elemente eindeutig, wenn ein Rezept mehrfach
     * sichtbar ist.
     */
    @Serializable
    data class Dish(
        val id: String,
        val slug: String,
        val name: String,
        val image: String?,
        val source: String,
    ) : Route

    @Serializable data class Cook(val slug: String, val scale: Double) : Route

    @Serializable data class Edit(val slug: String) : Route

    @Serializable data object Search : Route

    @Serializable data object Finder : Route

    @Serializable data object Ai : Route

    /** Seiten zum Verwalten. [id] und [title] sagen, worum es geht. */
    @Serializable
    data class Panel(val sub: Sub, val id: String = "", val title: String = "") : Route

    @Serializable
    enum class Sub {
        Timeline,
        Reports,
        Report,
        Data,
        Recipes,
        Exports,
        Books,
        Book,
        Sorting,
        Rules,
        Rule,
        Calendar,
        Order,
        Profile,
        Tokens,
        Home,
        Members,
        Household,
        GroupPrefs,
        Prompts,
        Automation,
        Notifiers,
        Webhooks,
        Actions,
        Import,
        Admin,
        Users,
        User,
        Households,
        HouseholdEdit,
        Groups,
        Backups,
        Maintenance,
        Server,
    }

    @Serializable
    data class Book(val slug: String, val name: String, val description: String) : Route
}

fun RecipeSummary.route(source: String) = Route.Dish(id, slug, name, image, source)

fun Recipe.route(source: String) = Route.Dish(id, slug, name, image, source)
