package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.ui.components.Load
import kotlinx.serialization.json.JsonObject

/** Everything Mealie sorts things by. Pages and actions are the same for all of them. */
enum class DataKind(
    val path: String,
    @param:StringRes val title: Int,
    @param:StringRes val one: Int,
    @param:StringRes val article: Int,
    @param:StringRes val hint: Int,
    @param:StringRes val stays: Int,
    /** The field of a recipe query that finds the recipes using an entry; null if there is none. */
    val filter: String?,
    val from: String = "fromId",
    val to: String = "toId",
    val mergeBy: String = "POST",
    val seed: Seed? = null,
    /** Since when entries can be merged and unused ones found; null means they always could. */
    val mergeSince: Feature? = null,
    val unusedSince: Feature? = null,
    val unused: Boolean = true,
) {
    Categories(
        "organizers/categories",
        R.string.data_categories,
        R.string.data_category,
        R.string.data_category_new,
        R.string.data_category_hint,
        R.string.data_category_stays,
        "recipe_category.id",
        mergeSince = Feature.MergeTags,
    ),
    Tags(
        "organizers/tags",
        R.string.data_tags,
        R.string.data_tag,
        R.string.data_tag_new,
        R.string.data_tag_hint,
        R.string.data_tag_stays,
        "tags.id",
        mergeSince = Feature.MergeTags,
    ),
    Tools(
        "organizers/tools",
        R.string.data_tools,
        R.string.data_tool,
        R.string.data_tool_new,
        R.string.data_tool_hint,
        R.string.data_tool_stays,
        "tools.id",
        mergeSince = Feature.TidyFoods,
        unusedSince = Feature.TidyFoods,
    ),
    Foods(
        "foods",
        R.string.data_foods,
        R.string.data_food,
        R.string.data_food_new,
        R.string.data_food_hint,
        R.string.data_food_stays,
        "recipe_ingredient.food.id",
        "fromFood",
        "toFood",
        "PUT",
        seed = Seed.Foods,
        unusedSince = Feature.TidyFoods,
    ),
    Units(
        "units",
        R.string.data_units,
        R.string.data_unit,
        R.string.data_unit_new,
        R.string.data_unit_hint,
        R.string.data_unit_stays,
        null,
        "fromUnit",
        "toUnit",
        "PUT",
        seed = Seed.Units,
        unused = false,
    ),
    Labels(
        "groups/labels",
        R.string.data_labels,
        R.string.data_label,
        R.string.data_label_new,
        R.string.data_label_hint,
        R.string.data_label_stays,
        "recipe_ingredient.food.label_id",
        mergeSince = Feature.TidyFoods,
        unusedSince = Feature.TidyFoods,
    ),
}

/** The usual entries Mealie can add by itself. */
enum class Seed(
    val path: String,
    @param:StringRes val sub: Int,
    @param:StringRes val text: Int,
    @param:StringRes val done: Int,
) {
    Foods("foods", R.string.seed_foods_sub, R.string.seed_foods_text, R.string.seed_foods_done),
    Units("units", R.string.seed_units_sub, R.string.seed_units_text, R.string.seed_units_done),
}

/** Reloads the list and everything else in the app that shows entries of this [kind]. */
internal fun MealieApp.dataChanged(kind: DataKind, load: Load<List<JsonObject>>) {
    load.reload()
    if (kind == DataKind.Units || kind == DataKind.Foods || kind == DataKind.Labels)
        store.touchShopping()
    store.touchRecipes()
}
