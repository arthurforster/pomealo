package app.mealie.client.data

/** The meal plan. */
interface PlanApi : DirectApi {
    /** [weeks] also fetches what is planned for a whole week. */
    suspend fun plan(start: String, end: String, weeks: Boolean = false): List<PlanEntry> =
        net.get<Page<PlanEntry>>(
                "households/mealplans",
                "start_date" to start,
                "end_date" to end,
                "include_week_entries" to "$weeks",
                "perPage" to "-1",
            )
            .items

    suspend fun addPlan(
        date: String,
        type: MealType,
        recipeId: String?,
        title: String,
        end: String? = null,
        scale: Double = 1.0,
    ): PlanEntry =
        net.parse(
            net.send(
                "POST",
                "households/mealplans",
                json(
                    "date" to date,
                    "entryType" to type.name.lowercase(),
                    "title" to title,
                    "recipeId" to recipeId,
                    "endDate" to end,
                    "recipeScale" to scale,
                ),
            )
        )

    /** Mealie picks the recipe, following the meal plan rules. */
    suspend fun randomPlan(date: String, type: MealType, end: String? = null): PlanEntry =
        net.parse(
            net.send(
                "POST",
                "households/mealplans/random",
                json("date" to date, "entryType" to type.name.lowercase(), "endDate" to end),
            )
        )

    suspend fun updatePlan(e: PlanEntry): PlanEntry =
        net.parse(
            net.send(
                "PUT",
                "households/mealplans/${e.id}",
                json(
                    "id" to e.id,
                    "date" to e.date,
                    "endDate" to e.endDate,
                    "entryType" to e.entryType.name.lowercase(),
                    "title" to e.title,
                    "text" to e.text,
                    "recipeId" to e.recipeId,
                    "recipeScale" to e.recipeScale,
                    "groupId" to e.groupId,
                    "userId" to e.userId,
                ),
            )
        )

    suspend fun deletePlan(id: Int) {
        net.send("DELETE", "households/mealplans/$id")
    }
}
