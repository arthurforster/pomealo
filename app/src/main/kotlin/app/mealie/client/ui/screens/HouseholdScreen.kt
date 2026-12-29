package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.flag
import app.mealie.client.data.json
import app.mealie.client.data.label
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.InfoRow
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import java.time.DayOfWeek
import kotlinx.serialization.json.JsonObject

private fun weekday(day: Int) = DayOfWeek.of(if (day == 0) 7 else day).label()

/**
 * Switches for the [preferences] of a household; every change counts at once. [weekStart] is the
 * first day of the week to show, 0 is Sunday.
 */
@Composable
internal fun HouseholdSwitches(
    preferences: JsonObject,
    weekStart: Int,
    change: (Pair<String, Any?>) -> Unit,
) {
    @Composable
    fun Switch(key: String, title: Int, sub: Int? = null, last: Boolean = false) =
        SwitchRow(
            stringResource(title),
            preferences.flag(key),
            sub = sub?.let { stringResource(it) },
            divider = !last,
        ) {
            change(key to it)
        }
    Column {
        Caption(stringResource(R.string.house_week))
        Group { WeekStartRow(weekStart) { change(WEEK_START to it) } }
        Caption(stringResource(R.string.house_visibility), Modifier.padding(top = 14.dp))
        Group {
            Switch("privateHousehold", R.string.house_private, R.string.house_private_sub)
            Switch(
                "lockRecipeEditsFromOtherHouseholds",
                R.string.house_lock,
                R.string.house_lock_sub,
            )
            if ("showAnnouncements" in preferences)
                Switch(
                    "showAnnouncements",
                    R.string.mealie_news,
                    R.string.mealie_news_sub,
                    last = true,
                )
        }
        Caption(stringResource(R.string.house_new_recipes), Modifier.padding(top = 14.dp))
        Group {
            Switch("recipePublic", R.string.house_new_public)
            Switch("recipeShowNutrition", R.string.house_new_nutrition)
            Switch("recipeShowAssets", R.string.house_new_assets)
            Switch(
                "recipeLandscapeView",
                R.string.house_new_landscape,
                R.string.house_new_landscape_sub,
            )
            Switch("recipeDisableComments", R.string.house_new_comments, last = true)
        }
    }
}

@Composable
private fun WeekStartRow(day: Int, onChange: (Int) -> Unit) {
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    MenuRow(
        null,
        stringResource(R.string.house_week_start),
        value = weekday(day),
        modifier = Modifier.anchor(anchor),
        chevron = true,
    ) {
        tray.open(anchor.rect) {
            Choose(
                stringResource(R.string.house_week_start_title),
                listOf(1, 2, 3, 4, 5, 6, 0),
                { it == day },
                ::weekday,
            ) {
                if (it != null) onChange(it)
                tray.close()
            }
        }
    }
}

@Composable
fun HouseholdScreen() {
    val app = LocalApp.current
    val load = rememberLoad("home-prefs") { one("households/preferences") }
    val weekStart = rememberWeekStart()
    LoadPage(stringResource(R.string.invite_household), load) { preferences ->
        item {
            HouseholdSwitches(preferences, weekStart.shown(preferences)) { (key, value) ->
                val changed = preferences.with(key to value)
                load.change(changed) {
                    val save = suspend {
                        app.api.call("PUT", "households/preferences", changed)
                        Unit
                    }
                    if (key == WEEK_START) weekStart.change(value as Int, save) else save()
                    app.store.refreshProfile()
                }
            }
        }
    }
}

@Composable
fun GroupPrefsScreen() {
    val app = LocalApp.current
    val load =
        rememberLoad("group-prefs") {
            json("preferences" to one("groups/preferences"), "storage" to one("groups/storage"))
        }
    LoadPage(stringResource(R.string.group_page_title), load) { group ->
        val preferences = group.obj("preferences") ?: return@LoadPage
        fun set(change: Pair<String, Any?>) {
            val changed = preferences.with(change)
            load.change(group.with("preferences" to changed)) {
                app.api.call("PUT", "groups/preferences", changed)
            }
        }
        item("h") {
            Hint(stringResource(R.string.group_page_text), Modifier.padding(bottom = 14.dp))
        }
        item("p") {
            Group {
                SwitchRow(
                    stringResource(R.string.group_private),
                    preferences.flag("privateGroup"),
                    sub = stringResource(R.string.group_page_private_sub),
                    divider = true,
                ) {
                    set("privateGroup" to it)
                }
                if ("showAnnouncements" in preferences)
                    SwitchRow(
                        stringResource(R.string.mealie_news),
                        preferences.flag("showAnnouncements"),
                        sub = stringResource(R.string.mealie_news_sub),
                    ) {
                        set("showAnnouncements" to it)
                    }
            }
        }
        item("s") { StorageAndAi(group.obj("storage")) }
    }
}

@Composable
private fun StorageAndAi(storage: JsonObject?) {
    val nav = LocalNav.current
    val server = LocalApp.current.session.server
    Caption(stringResource(R.string.group_page_storage), Modifier.padding(top = 14.dp))
    Group {
        InfoRow(
            stringResource(R.string.group_page_used),
            storage?.str("usedStorageStr")?.let(::localSize),
            server supports Feature.AiProviders,
        )
        if (server supports Feature.AiProviders)
            MenuRow(
                Ic.Sparkles,
                stringResource(R.string.group_page_ai),
                divider = server supports Feature.AiPrompts,
                chevron = true,
            ) {
                nav.go(Route.Ai)
            }
        if (server supports Feature.AiPrompts)
            MenuRow(
                Ic.ScrollText,
                stringResource(R.string.group_page_prompts),
                sub = stringResource(R.string.group_page_prompts_sub),
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Prompts))
            }
    }
}
