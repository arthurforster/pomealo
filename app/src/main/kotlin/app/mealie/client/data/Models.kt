package app.mealie.client.data

import androidx.annotation.StringRes
import app.mealie.client.R
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Page<T>(
    val page: Int = 1,
    @SerialName("total_pages") val totalPages: Int = 1,
    val total: Int = 0,
    val items: List<T> = emptyList(),
)

@Serializable
data class AppInfo(
    val version: String = "",
    val enableOidc: Boolean = false,
    val oidcProviderName: String = "OAuth",
    val allowPasswordLogin: Boolean = true,
    val allowSignup: Boolean = false,
)

@Serializable
data class OidcConfig(
    @SerialName("authorization_endpoint") val endpointSnake: String? = null,
    val authorizationEndpoint: String? = null,
    @SerialName("client_id") val clientIdSnake: String? = null,
    val clientId: String? = null,
    val scope: String = "openid email profile",
) {
    val endpoint
        get() = authorizationEndpoint ?: endpointSnake.orEmpty()

    val client
        get() = clientId ?: clientIdSnake.orEmpty()
}

@Serializable data class AuthToken(@SerialName("access_token") val accessToken: String)

@Serializable data class DeviceToken(val token: String, val id: Int? = null)

@Serializable
data class User(
    val id: String,
    val username: String? = null,
    val fullName: String? = null,
    val email: String = "",
    val group: String = "",
    val household: String = "",
    val groupSlug: String = "",
    val householdSlug: String = "",
    val canManage: Boolean = false,
    val canOrganize: Boolean = false,
    val canInvite: Boolean = false,
    val canManageHousehold: Boolean = false,
    val admin: Boolean = false,
    val advanced: Boolean = false,
    val groupId: String = "",
    val householdId: String = "",
    val authMethod: String = "Mealie",
    val cacheKey: String = "",
) {
    val displayName
        get() = fullName?.takeIf { it.isNotBlank() } ?: username ?: email

    val firstName
        get() = displayName.substringBefore(' ')
}

@Serializable
data class Organizer(
    val id: String,
    val name: String,
    val slug: String = "",
    val recipeCount: Int = 0,
)

@Serializable
data class RecipeSummary(
    val id: String,
    val name: String = "",
    val slug: String,
    val image: String? = null,
    val recipeServings: Double = 0.0,
    val recipeYieldQuantity: Double = 0.0,
    val recipeYield: String? = null,
    val totalTime: String? = null,
    val prepTime: String? = null,
    val performTime: String? = null,
    val totalTimeSeconds: Long? = null,
    val prepTimeSeconds: Long? = null,
    val performTimeSeconds: Long? = null,
    val description: String? = null,
    val recipeCategory: List<Organizer> = emptyList(),
    val tags: List<Organizer> = emptyList(),
    val rating: Double? = null,
    val orgURL: String? = null,
) {
    val timeLabel: Txt?
        get() =
            Durations.label(totalTimeSeconds, totalTime)
                ?: Durations.label(performTimeSeconds, performTime)
}

@Serializable
data class Recipe(
    val id: String,
    val userId: String = "",
    val householdId: String = "",
    val name: String = "",
    val slug: String,
    val image: String? = null,
    val recipeServings: Double = 0.0,
    val recipeYieldQuantity: Double = 0.0,
    val recipeYield: String? = null,
    val totalTime: String? = null,
    val prepTime: String? = null,
    val performTime: String? = null,
    val totalTimeSeconds: Long? = null,
    val prepTimeSeconds: Long? = null,
    val performTimeSeconds: Long? = null,
    val description: String? = null,
    val recipeCategory: List<Organizer> = emptyList(),
    val tags: List<Organizer> = emptyList(),
    val tools: List<Organizer> = emptyList(),
    val rating: Double? = null,
    val orgURL: String? = null,
    val recipeIngredient: List<Ingredient> = emptyList(),
    val recipeInstructions: List<Step> = emptyList(),
    val nutrition: Nutrition = Nutrition(),
    val settings: RecipeSettings = RecipeSettings(),
    val notes: List<Note> = emptyList(),
    val assets: List<Asset> = emptyList(),
    val comments: List<Comment> = emptyList(),
) {
    val servings: Double
        get() = recipeServings.takeIf { it > 0 } ?: recipeYieldQuantity.takeIf { it > 0 } ?: 1.0

    val yieldLabel: Txt
        get() =
            recipeYield?.takeIf { recipeServings <= 0 && it.isNotBlank() }?.let(::plain)
                ?: txt(R.string.servings)

    fun summary() =
        RecipeSummary(
            id,
            name,
            slug,
            image,
            recipeServings,
            recipeYieldQuantity,
            recipeYield,
            totalTime,
            prepTime,
            performTime,
            totalTimeSeconds,
            prepTimeSeconds,
            performTimeSeconds,
            description,
            recipeCategory,
            tags,
            rating,
            orgURL,
        )
}

@Serializable
data class Asset(val name: String = "", val icon: String = "", val fileName: String? = null) {
    val isImage
        get() =
            fileName.orEmpty().substringAfterLast('.').lowercase() in
                setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "heic", "bmp")
}

@Serializable
data class RecipeSettings(
    val public: Boolean = false,
    val showNutrition: Boolean = false,
    val showAssets: Boolean = false,
    val disableComments: Boolean = false,
    val locked: Boolean = false,
)

@Serializable
data class Ingredient(
    val quantity: Double? = null,
    val unit: MUnit? = null,
    val food: Food? = null,
    val referencedRecipe: RecipeRef? = null,
    val note: String? = null,
    val display: String = "",
    val title: String? = null,
    val originalText: String? = null,
    val substitutions: List<Substitution> = emptyList(),
    val referenceId: String? = null,
) {
    /** Name without the amount, such as "tomato", for chips and lists. */
    val label: String
        get() =
            food?.nameFor(quantity)
                ?: referencedRecipe?.name
                ?: note?.takeIf { it.isNotBlank() }
                ?: display
}

@Serializable
data class RecipeRef(val id: String? = null, val name: String? = null, val slug: String = "")

@Serializable data class Substitution(val note: String? = null, val substituteFood: Food? = null)

@Serializable
data class MUnit(
    val id: String? = null,
    val name: String = "",
    val pluralName: String? = null,
    val abbreviation: String = "",
    val pluralAbbreviation: String? = null,
    val useAbbreviation: Boolean = false,
    val fraction: Boolean = true,
) {
    fun labelFor(q: Double?): String {
        val plural = q != null && q > 1.0
        if (useAbbreviation && abbreviation.isNotBlank()) {
            return if (plural) pluralAbbreviation?.takeIf { it.isNotBlank() } ?: abbreviation
            else abbreviation
        }
        return if (plural) pluralName?.takeIf { it.isNotBlank() } ?: name else name
    }
}

@Serializable
data class Food(
    val id: String? = null,
    val name: String = "",
    val pluralName: String? = null,
    val labelId: String? = null,
    val label: MLabel? = null,
    val householdsWithIngredientFood: List<String> = emptyList(),
) {
    fun nameFor(q: Double?): String =
        if (q != null && q > 1.0) pluralName?.takeIf { it.isNotBlank() } ?: name else name
}

@Serializable
data class MLabel(
    val id: String = "",
    val name: String = "",
    val color: String = "",
    val groupId: String = "",
)

@Serializable
data class Step(
    val id: String? = null,
    val title: String? = null,
    val summary: String? = null,
    val text: String = "",
    val ingredientReferences: List<IngredientReference> = emptyList(),
    val noteReferences: List<IngredientReference> = emptyList(),
    val durationSeconds: Long? = null,
)

@Serializable data class IngredientReference(val referenceId: String? = null)

@Serializable
data class Note(val title: String = "", val text: String = "", val referenceId: String? = null)

@Serializable
data class Nutrition(
    val calories: String? = null,
    val carbohydrateContent: String? = null,
    val fatContent: String? = null,
    val proteinContent: String? = null,
    val saturatedFatContent: String? = null,
    val unsaturatedFatContent: String? = null,
    val transFatContent: String? = null,
    val fiberContent: String? = null,
    val sugarContent: String? = null,
    val cholesterolContent: String? = null,
    val sodiumContent: String? = null,
) {
    /** Field name and value of everything that is set, in the order it is shown. */
    fun values(): List<Pair<String, String>> =
        listOf(
                "calories" to calories,
                "carbohydrateContent" to carbohydrateContent,
                "sugarContent" to sugarContent,
                "proteinContent" to proteinContent,
                "fatContent" to fatContent,
                "saturatedFatContent" to saturatedFatContent,
                "unsaturatedFatContent" to unsaturatedFatContent,
                "transFatContent" to transFatContent,
                "fiberContent" to fiberContent,
                "cholesterolContent" to cholesterolContent,
                "sodiumContent" to sodiumContent,
            )
            .mapNotNull { (k, v) -> v?.takeIf { it.isNotBlank() }?.let { k to it } }
}

@Serializable
data class Comment(
    val id: String,
    val text: String = "",
    val createdAt: String = "",
    val userId: String = "",
    val user: CommentUser? = null,
)

@Serializable
data class CommentUser(
    val id: String = "",
    val username: String? = null,
    val fullName: String? = null,
)

@Serializable
data class UserRating(
    val recipeId: String,
    val rating: Double? = null,
    val isFavorite: Boolean = false,
)

@Serializable data class UserRatings(val ratings: List<UserRating> = emptyList())

@Serializable
data class Cookbook(
    val id: String,
    val name: String,
    val description: String = "",
    val slug: String? = null,
    val position: Int = 1,
)

@Serializable
enum class MealType(@param:StringRes val label: Int) {
    @SerialName("breakfast") Breakfast(R.string.meal_breakfast),
    @SerialName("lunch") Lunch(R.string.meal_lunch),
    @SerialName("dinner") Dinner(R.string.meal_dinner),
    @SerialName("side") Side(R.string.meal_side),
    @SerialName("snack") Snack(R.string.meal_snack),
    @SerialName("drink") Drink(R.string.meal_drink),
    @SerialName("dessert") Dessert(R.string.meal_dessert),
}

@Serializable
data class PlanEntry(
    val id: Int,
    val date: String,
    val endDate: String? = null,
    val entryType: MealType = MealType.Dinner,
    val title: String = "",
    val text: String = "",
    val recipeId: String? = null,
    val recipeScale: Double = 1.0,
    val groupId: String = "",
    val userId: String = "",
    val position: Int = 0,
    val recipe: RecipeSummary? = null,
)

@Serializable data class ShoppingListSummary(val id: String, val name: String? = null)

@Serializable
data class ShoppingList(
    val id: String,
    val name: String? = null,
    val listItems: List<ShoppingItem> = emptyList(),
    /** Order of the labels, which every list has for itself. */
    val labelSettings: List<LabelPlace> = emptyList(),
    val recipeReferences: List<ListRecipe> = emptyList(),
)

@Serializable
data class LabelPlace(
    val id: String,
    val shoppingListId: String,
    val labelId: String,
    val position: Int = 0,
    val label: MLabel? = null,
)

@Serializable
data class ListRecipe(
    val recipeId: String,
    val recipeQuantity: Double = 0.0,
    val recipe: RecipeSummary? = null,
)

@Serializable
data class ShoppingItem(
    val id: String,
    val shoppingListId: String,
    val quantity: Double = 1.0,
    val unit: MUnit? = null,
    val food: Food? = null,
    val note: String? = null,
    val display: String = "",
    val checked: Boolean = false,
    val position: Int = 0,
    val foodId: String? = null,
    val labelId: String? = null,
    val unitId: String? = null,
    val label: MLabel? = null,
) {
    val title: String
        get() = food?.nameFor(quantity) ?: note?.takeIf { it.isNotBlank() } ?: display

    val detail: String
        get() {
            val unitName = unit?.labelFor(quantity).orEmpty()
            val amount =
                if (quantity == 0.0 || (quantity == 1.0 && unitName.isEmpty())) ""
                else Quantities.format(quantity, unit?.fraction ?: true)
            // Without a food the note is already the title.
            val remark = if (food != null) note.orEmpty() else ""
            return listOf("$amount $unitName".trim(), remark)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
        }
}

/**
 * Answer to new items. If the list already has such an item, Mealie raises its amount and reports
 * it as updated.
 */
@Serializable
data class ShoppingChange(
    val createdItems: List<ShoppingItem> = emptyList(),
    val updatedItems: List<ShoppingItem> = emptyList(),
)

@Serializable data class ParsedIngredient(val input: String? = null, val ingredient: Ingredient)

@Serializable
data class AiSettings(
    val defaultProviderId: String? = null,
    val audioProviderId: String? = null,
    val imageProviderId: String? = null,
    val enrichNonAiImports: Boolean = false,
    val providers: List<AiProviderSummary> = emptyList(),
    val aiEnabled: Boolean = false,
    val audioProviderEnabled: Boolean = false,
    val imageProviderEnabled: Boolean = false,
)

@Serializable data class AiProviderSummary(val id: String, val name: String)

@Serializable
data class AiTestResult(
    val success: Boolean = false,
    val message: String? = null,
    val supportsImages: Boolean? = null,
)

@Serializable data class SuggestionResponse(val items: List<SuggestionItem> = emptyList())

@Serializable
data class SuggestionItem(val recipe: RecipeSummary, val missingFoods: List<Food> = emptyList())

@Serializable
data class Statistics(
    val totalRecipes: Int = 0,
    val totalUsers: Int = 0,
    val totalCategories: Int = 0,
    val totalTags: Int = 0,
    val totalTools: Int = 0,
)
