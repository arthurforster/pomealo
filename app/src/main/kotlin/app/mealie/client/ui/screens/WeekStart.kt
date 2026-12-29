package app.mealie.client.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.mealie.client.MealieApp
import app.mealie.client.data.int
import app.mealie.client.ui.LocalApp
import kotlinx.serialization.json.JsonObject

internal const val WEEK_START = "firstDayOfWeek"

/**
 * The day the week starts on, the way the planner sees it; 0 is Sunday.
 *
 * Mealie reports Sunday out of the box, whether anybody wanted it or not. The planner therefore
 * ignores a Sunday until somebody picks one in this app (see [PlanVm]) and keeps the day it has.
 * The settings have to show that same day.
 */
internal class WeekStart(private val app: MealieApp) {
    private var chosen by mutableStateOf(app.session.weekChosen)

    fun shown(preferences: JsonObject): Int {
        val day = preferences.int(WEEK_START).coerceIn(0, 6)
        return if (day == 0 && !chosen) app.session.weekStart else day
    }

    /** Shows [day] at once, and hands it to the planner as soon as [save] went through. */
    suspend fun change(day: Int, save: suspend () -> Unit) {
        chosen = true
        try {
            save()
            app.session.weekStart = day
            app.session.weekChosen = true
            app.store.touchPlan()
        } finally {
            chosen = app.session.weekChosen
        }
    }
}

@Composable
internal fun rememberWeekStart(): WeekStart {
    val app = LocalApp.current
    return remember { WeekStart(app) }
}
