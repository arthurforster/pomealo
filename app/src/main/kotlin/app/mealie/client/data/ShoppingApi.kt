package app.mealie.client.data

import kotlinx.serialization.json.JsonObject

/** Shopping lists and the labels that group their items. */
interface ShoppingApi : DirectApi {
    suspend fun shoppingLists(): List<ShoppingListSummary> =
        net.get<Page<ShoppingListSummary>>(
                "households/shopping/lists",
                "perPage" to "-1",
                "orderBy" to "created_at",
                "orderDirection" to "asc",
            )
            .items

    suspend fun shoppingList(id: String): ShoppingList = net.get("households/shopping/lists/$id")

    suspend fun createShoppingList(name: String): ShoppingListSummary =
        net.parse(net.send("POST", "households/shopping/lists", json("name" to name)))

    suspend fun deleteShoppingList(id: String) {
        net.send("DELETE", "households/shopping/lists/$id")
    }

    suspend fun labels(): List<MLabel> = net.get<Page<MLabel>>("groups/labels", *AllByName).items

    /** Creates the label if it has no id yet. */
    suspend fun saveLabel(l: MLabel) {
        if (l.id.isEmpty())
            net.send("POST", "groups/labels", json("name" to l.name, "color" to l.color))
        else
            net.send(
                "PUT",
                "groups/labels/${l.id}",
                json("name" to l.name, "color" to l.color, "id" to l.id, "groupId" to l.groupId),
            )
    }

    suspend fun deleteLabel(id: String) {
        net.send("DELETE", "groups/labels/$id")
    }

    /** [parsed] is what Mealie understood of [text]; without a known food the text is the item. */
    suspend fun addShoppingItem(listId: String, parsed: Ingredient?, text: String): ShoppingChange {
        val food = parsed?.food?.takeIf { it.id != null }
        val item =
            if (food != null)
                json(
                    "shoppingListId" to listId,
                    "quantity" to (parsed.quantity?.takeIf { it > 0 } ?: 1.0),
                    "foodId" to food.id,
                    "unitId" to parsed.unit?.id,
                    "labelId" to (food.labelId ?: food.label?.id),
                    "note" to parsed.note.orEmpty(),
                )
            else
                json(
                    "shoppingListId" to listId,
                    // The text already names an amount.
                    "quantity" to if (text.any(Char::isDigit)) 0.0 else 1.0,
                    "note" to text,
                )
        return net.parse(net.send("POST", "households/shopping/items", item))
    }

    /** Mealie overwrites the whole item, so every field it knows has to go back. */
    suspend fun setShoppingChecked(items: List<ShoppingItem>, checked: Boolean) {
        if (items.isEmpty()) return
        net.send(
            "PUT",
            "households/shopping/items",
            items
                .map {
                    json(
                        "id" to it.id,
                        "shoppingListId" to it.shoppingListId,
                        "quantity" to it.quantity,
                        "note" to it.note,
                        "foodId" to it.foodId,
                        "unitId" to it.unitId,
                        "labelId" to it.labelId,
                        "position" to it.position,
                        "checked" to checked,
                    )
                }
                .toJson(),
        )
    }

    suspend fun saveShoppingItem(i: ShoppingItem) {
        net.send(
            "PUT",
            "households/shopping/items/${i.id}",
            json(
                "shoppingListId" to i.shoppingListId,
                "quantity" to i.quantity,
                "note" to i.note.orEmpty(),
                "foodId" to i.foodId,
                "unitId" to i.unitId,
                "labelId" to i.labelId,
                "position" to i.position,
                "checked" to i.checked,
            ),
        )
    }

    suspend fun deleteShoppingItems(ids: List<String>) {
        // The ids go into the address, which must not get too long.
        ids.chunked(40).forEach { chunk ->
            net.send(
                "DELETE",
                "households/shopping/items",
                null,
                *chunk.map { "ids" to it }.toTypedArray(),
            )
        }
    }

    /**
     * [recipes] are ids with the factor for their amounts. [only] names the wanted ingredients of a
     * recipe; without it Mealie adds all that are not in the house.
     */
    suspend fun addRecipesToShopping(
        listId: String,
        recipes: List<Pair<String, Double>>,
        only: Map<String, List<JsonObject>>? = null,
    ) {
        net.send(
            "POST",
            "households/shopping/lists/$listId/recipe",
            recipes
                .map { (id, scale) ->
                    val recipe = json("recipeId" to id, "recipeIncrementQuantity" to scale)
                    only?.get(id)?.let { recipe.with("recipeIngredients" to it) } ?: recipe
                }
                .toJson(),
        )
    }
}
