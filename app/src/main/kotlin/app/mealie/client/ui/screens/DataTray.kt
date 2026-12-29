package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.str
import app.mealie.client.data.strings
import app.mealie.client.data.supports
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Load
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

internal enum class DataPage {
    Main,
    Label,
    Merge,
    Confirm,
    Substitute,
    Standard,
}

private fun blank(kind: DataKind) =
    when (kind) {
        DataKind.Units -> json("name" to "", "fraction" to true)
        DataKind.Labels -> json("name" to "", "color" to LabelColors.first())
        else -> json("name" to "")
    }

/** An entry while it is being edited. [original] is null for a new one. */
internal class DataDraft(
    val app: MealieApp,
    val kind: DataKind,
    val original: JsonObject?,
    val load: Load<List<JsonObject>>,
) {
    var entry by mutableStateOf(original ?: blank(kind))
        private set

    /** Typed, but not added to the aliases yet. */
    var alias by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set

    /** All labels to choose from, once they are loaded. Only foods have one. */
    var labels by mutableStateOf<List<JsonObject>?>(null)

    private val others
        get() = load.value.orEmpty().filter { it.id != original?.id }

    val taken
        get() = others.any { it.name.equals(entry.name.trim(), true) }

    val canSave
        get() =
            entry.name.isNotBlank() &&
                !taken &&
                (original == null || entry != original || alias.isNotBlank())

    /** The households that have this food or tool at home, by their slugs. */
    private val householdsKey =
        if (kind == DataKind.Tools) "householdsWithTool" else "householdsWithIngredientFood"

    fun set(vararg fields: Pair<String, Any?>) {
        entry = entry.with(*fields)
    }

    fun isAt(household: String) = household in entry.strings(householdsKey)

    fun setAt(household: String, on: Boolean) {
        val rest = entry.strings(householdsKey).filter { it != household }
        set(householdsKey to if (on) rest + household else rest)
    }

    fun addAlias() {
        if (alias.isBlank()) return
        set("aliases" to entry.list("aliases") + json("name" to alias.trim()))
        alias = ""
    }

    fun save(done: () -> Unit) {
        if (busy || entry.name.isBlank() || taken) return
        addAlias()
        val body = entry.with("name" to entry.name.trim())
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    if (original == null) app.api.call("POST", kind.path, body)
                    else app.api.call("PUT", "${kind.path}/${original.id}", body)
                }
                .onSuccess {
                    done()
                    app.dataChanged(kind, load)
                }
                .onFailure(app.store::fail)
        }
    }
}

/** One [entry] with everything about it, or a new one if it is null. */
@Composable
internal fun DataTray(kind: DataKind, entry: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val draft = remember { DataDraft(app, kind, entry, load) }
    var page by remember { mutableStateOf(DataPage.Main) }
    var mergeInto by remember { mutableStateOf<JsonObject?>(null) }
    val toMain = { page = DataPage.Main }
    if (kind == DataKind.Foods)
        LaunchedEffect(Unit) {
            attempt { app.api.all("groups/labels") }
                .onSuccess { all -> draft.labels = all.sortedBy { it.name.lowercase() } }
        }
    val depth = { p: DataPage ->
        when (p) {
            DataPage.Main -> 0
            DataPage.Confirm -> 2
            else -> 1
        }
    }
    TrayPages(page, depth) { current ->
        when (current) {
            DataPage.Main ->
                MainPage(draft) { next ->
                    if (next == DataPage.Confirm) mergeInto = null
                    page = next
                }
            DataPage.Label ->
                Choose(
                    stringResource(R.string.data_assign_title),
                    draft.labels,
                    { it.id == draft.entry.str("labelId") },
                    { it.name },
                    none = stringResource(R.string.data_label_none),
                    onBack = toMain,
                ) {
                    draft.set("labelId" to it?.id)
                    toMain()
                }
            DataPage.Substitute -> SubstitutePage(draft, toMain)
            DataPage.Merge ->
                Choose(
                    stringResource(R.string.data_merge),
                    load.value?.filter { it.id != entry?.id },
                    { false },
                    { it.name },
                    matches = ::partMatches,
                    onBack = toMain,
                ) {
                    mergeInto = it
                    if (it != null) page = DataPage.Confirm
                }
            DataPage.Confirm -> if (entry != null) ConfirmPage(kind, entry, mergeInto, load, toMain)
            DataPage.Standard -> StandardPage(draft, toMain)
        }
    }
}

@Composable
private fun MainPage(draft: DataDraft, open: (DataPage) -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val user by app.store.user.collectAsStateWithLifecycle()
    val canOrganize = user?.canOrganize == true
    val household = user?.householdSlug.orEmpty()
    val kind = draft.kind
    val isNew = draft.original == null
    val save = { draft.save(tray::close) }
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(14.dp),
    ) {
        Text(
            stringResource(if (isNew) kind.article else kind.one),
            style = MaterialTheme.typography.headlineMedium,
        )
        if (kind == DataKind.Foods || kind == DataKind.Units)
            Group {
                NameRows(draft)
                if (kind == DataKind.Foods) FoodRows(draft, household, open)
                else UnitRows(draft, open)
            }
        else
            Field(
                draft.entry.name,
                { draft.set("name" to it) },
                stringResource(kind.hint),
                keyboard =
                    KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { save() }),
            )
        if (draft.taken)
            Text(
                stringResource(R.string.data_taken),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        if (kind == DataKind.Labels)
            ColorDots(draft.original?.str("color").orEmpty(), draft.entry.str("color")) {
                draft.set("color" to it)
            }
        if (kind == DataKind.Tools)
            Group {
                SwitchRow(stringResource(R.string.data_have_tool), draft.isAt(household)) {
                    draft.setAt(household, it)
                }
            }
        if (kind == DataKind.Foods || kind == DataKind.Units) Aliases(draft)
        if (kind == DataKind.Foods && app.session.server supports Feature.Substitutions)
            Substitutes(draft, open)
        if (canOrganize)
            PillButton(
                if (isNew) stringResource(R.string.data_create)
                else stringResource(R.string.action_save),
                Modifier.fillMaxWidth(),
                enabled = draft.canSave,
                loading = draft.busy,
                onClick = save,
            )
        if (draft.original != null) EntryActions(kind, draft.original, canOrganize, open)
    }
}

/** See the recipes, merge or delete. */
@Composable
private fun EntryActions(
    kind: DataKind,
    entry: JsonObject,
    canOrganize: Boolean,
    open: (DataPage) -> Unit,
) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val recipes = entry.int("recipeCount")
    val canMerge = kind.mergeSince == null || app.session.server supports kind.mergeSince
    Column {
        if (kind.filter != null && recipes > 0)
            MenuRow(
                Ic.BookOpen,
                pluralStringResource(R.plurals.data_see_recipes, recipes, recipes),
                chevron = true,
            ) {
                tray.close()
                nav.go(
                    Route.Panel(
                        Route.Sub.Recipes,
                        "${kind.filter} IN [\"${entry.id}\"]",
                        entry.name,
                    )
                )
            }
        if (canOrganize && canMerge)
            MenuRow(Ic.Merge, stringResource(R.string.data_merge_with), chevron = true) {
                open(DataPage.Merge)
            }
        if (canOrganize)
            MenuRow(
                Ic.Trash,
                stringResource(R.string.action_delete),
                MaterialTheme.colorScheme.error,
            ) {
                open(DataPage.Confirm)
            }
    }
}

@Composable
private fun SubstitutePage(draft: DataDraft, back: () -> Unit) {
    val substitutes = draft.entry.list("substitutions")
    fun has(food: JsonObject) = substitutes.any { it.str("substituteFoodId") == food.id }
    Choose(
        stringResource(R.string.data_substitute),
        draft.load.value?.filter { it.id != draft.original?.id },
        ::has,
        { it.name },
        matches = ::partMatches,
        onBack = back,
    ) { food ->
        if (food != null && !has(food)) {
            val added =
                json(
                    "substituteFoodId" to food.id,
                    "note" to "",
                    "substituteFood" to json("id" to food.id, "name" to food.name),
                )
            draft.set("substitutions" to substitutes + added)
        }
        back()
    }
}

/** Asks before [entry] is merged into another one or, without [into], deleted. */
@Composable
private fun ConfirmPage(
    kind: DataKind,
    entry: JsonObject,
    into: JsonObject?,
    load: Load<List<JsonObject>>,
    back: () -> Unit,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    Confirm(
        if (into != null) stringResource(R.string.data_merge_title)
        else stringResource(R.string.data_delete_title, entry.name),
        if (into != null) stringResource(R.string.data_merge_text, entry.name, into.name)
        else stringResource(kind.stays),
        if (into != null) stringResource(R.string.data_merge)
        else stringResource(R.string.action_delete),
        back = back,
    ) {
        if (into != null)
            app.api.call(
                kind.mergeBy,
                "${kind.path}/merge",
                json(kind.from to entry.id, kind.to to into.id),
            )
        else app.api.call("DELETE", "${kind.path}/${entry.id}")
        tray.close()
        app.dataChanged(kind, load)
    }
}
