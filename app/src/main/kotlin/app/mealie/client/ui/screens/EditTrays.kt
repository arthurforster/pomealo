package app.mealie.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Durations
import app.mealie.client.data.Feature
import app.mealie.client.data.PhotoPicker
import app.mealie.client.data.comma
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.data.supports
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import kotlinx.serialization.json.JsonObject

/** Title of a new section that starts with this line. */
@Composable
internal fun SectionField(line: EditLine) =
    Fold(line.titled) {
        val c = MaterialTheme.colorScheme
        Field(
            line.title,
            { line.title = it },
            stringResource(R.string.section_name),
            Modifier.padding(top = 8.dp, bottom = 6.dp),
            style = MaterialTheme.typography.titleMedium.copy(color = c.primary),
            container = Color.Transparent,
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
            trailing = {
                Icon(
                    Ic.X,
                    stringResource(R.string.section_remove),
                    pressIcon { line.titled = false }.size(18.dp),
                    c.onSurfaceVariant,
                )
            },
        )
    }

/** Everything attached to a step: images, duration, linked ingredients and notes. */
@Composable
internal fun StepExtras(vm: EditVm, step: EditLine) {
    step.images.forEach { image -> key(image) { StepImage(image) { step.images.remove(image) } } }

    val ingredients =
        vm.ingredients.filter { it.ref in step.links && it.text.isNotBlank() }.map { it.short() }
    val notes =
        vm.notes
            .filter { it.ref in step.noteLinks }
            .map { it.title.ifBlank { stringResource(R.string.word_note) } }
    val summary =
        listOf(
                step.seconds?.let { Durations.compact(it).text() }.orEmpty(),
                ingredients.joinToString(comma),
                notes.joinToString(comma),
            )
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
    if (summary.isNotEmpty())
        Text(
            summary,
            Modifier.padding(start = 16.dp, end = 12.dp, bottom = 12.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
}

@Composable
private fun StepImage(markup: String, onRemove: () -> Unit) {
    val app = LocalApp.current
    Box(Modifier.padding(vertical = 4.dp)) {
        AsyncImage(
            imageUrl(app.session.baseUrl, markup),
            null,
            Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.align(Alignment.TopEnd)
                .then(pressIcon(onRemove))
                .padding(8.dp)
                .size(34.dp)
                .background(Color.Black.copy(alpha = 0.55f), CircleShape),
            Alignment.Center,
        ) {
            Icon(
                Ic.X,
                stringResource(R.string.step_image_remove),
                Modifier.size(16.dp),
                Color.White,
            )
        }
    }
}

/** The settings of a recipe, by Mealie's field names. Only its owner may lock it. */
@Composable
internal fun RecipeSwitches(
    settings: Map<String, Boolean>,
    owner: Boolean,
    onChange: (String, Boolean) -> Unit,
) {
    listOfNotNull(
            Triple("public", R.string.setting_public, R.string.setting_public_sub),
            Triple("showNutrition", R.string.setting_nutrition, null),
            Triple("showAssets", R.string.setting_assets, null),
            Triple("landscapeView", R.string.setting_landscape, R.string.setting_landscape_sub),
            Triple("disableComments", R.string.setting_comments_off, null),
            Triple("locked", R.string.setting_locked, R.string.setting_locked_sub).takeIf { owner },
        )
        .forEach { (field, text, sub) ->
            SwitchRow(
                stringResource(text),
                settings[field] == true,
                sub = sub?.let { stringResource(it) },
                divider = true,
            ) {
                onChange(field, it)
            }
        }
}

@Composable
internal fun PhotoTray(vm: EditVm, pick: PhotoPicker) {
    var linking by remember { mutableStateOf(false) }
    TrayPages(linking, { if (it) 1 else 0 }) { link ->
        Column(Modifier.padding(24.dp)) {
            if (link) PhotoLink(vm) { linking = false }
            else PhotoChoices(vm, pick) { linking = true }
        }
    }
}

@Composable
private fun PhotoChoices(vm: EditVm, pick: PhotoPicker, onLink: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val removable =
        !vm.recipe?.image.isNullOrBlank() && app.session.server supports Feature.DeletePhoto
    TrayTitle(stringResource(R.string.edit_photo_title))
    MenuRow(Ic.Image, stringResource(R.string.edit_photo_gallery)) {
        tray.close()
        pick.gallery()
    }
    MenuRow(Ic.Camera, stringResource(R.string.edit_photo_camera)) {
        tray.close()
        pick.camera()
    }
    MenuRow(Ic.Link, stringResource(R.string.edit_photo_from_link), onClick = onLink)
    if (vm.photo != null)
        MenuRow(Ic.Undo, stringResource(R.string.edit_photo_keep)) {
            vm.photo = null
            tray.close()
        }
    else if (removable)
        MenuRow(
            Ic.Trash,
            stringResource(R.string.edit_photo_remove),
            MaterialTheme.colorScheme.error,
            stringResource(R.string.edit_photo_remove_sub),
        ) {
            vm.photo = PhotoWish.Remove
            tray.close()
        }
}

/** The server fetches the photo from an address. */
@Composable
private fun PhotoLink(vm: EditVm, back: () -> Unit) {
    val tray = LocalTray.current
    var text by remember { mutableStateOf("") }
    val url = text.trim()
    val valid = url.startsWith("http://") || url.startsWith("https://")
    fun apply() {
        if (!valid) return
        vm.photo = PhotoWish.FromLink(url)
        tray.close()
    }
    BackTitle(stringResource(R.string.edit_photo_link_title), back)
    Field(
        text,
        { text = it },
        "https://…/photo.jpg",
        icon = Ic.Link,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        actions = KeyboardActions(onDone = { apply() }),
    )
    Hint(
        stringResource(R.string.edit_photo_link_hint),
        Modifier.padding(top = 8.dp, bottom = 14.dp),
    )
    PillButton(stringResource(R.string.action_apply), Modifier.fillMaxWidth(), enabled = valid) {
        apply()
    }
}

/** Assigns categories, tags and tools, and creates missing ones. */
@Composable
internal fun OrganizerTray(vm: EditVm) {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val query = text.trim()
    val canCreate = user?.canOrganize == true
    @Composable
    fun group(title: String, kind: String, all: List<JsonObject>, chosen: MutableList<JsonObject>) =
        OrganizerGroup(title, all, chosen, query, canCreate) {
            vm.create(kind, query)
            text = ""
        }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.organize_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Field(
            text,
            { text = it },
            if (canCreate) stringResource(R.string.choose_search_or_create)
            else stringResource(R.string.action_search),
            icon = Ic.Tag,
        )
        Column(
            Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(10.dp),
        ) {
            group(
                stringResource(R.string.word_categories),
                "categories",
                vm.allCategories,
                vm.categories,
            )
            group(stringResource(R.string.word_tags), "tags", vm.allTags, vm.tags)
            group(stringResource(R.string.organize_tools), "tools", vm.allTools, vm.tools)
        }
    }
}

/** One kind of organizer: everything matching [query], chosen ones highlighted. */
@Composable
private fun OrganizerGroup(
    title: String,
    all: List<JsonObject>,
    chosen: MutableList<JsonObject>,
    query: String,
    canCreate: Boolean,
    onCreate: () -> Unit,
) {
    Label(title)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        all.filter { query.isEmpty() || it.name.contains(query, true) }
            .take(40)
            .forEach { organizer ->
                val on = chosen.any { it.id == organizer.id }
                key(organizer.id) {
                    Chip(organizer.name, on) {
                        if (on) chosen.removeAll { it.id == organizer.id }
                        else chosen.add(organizer)
                    }
                }
            }
        if (canCreate && query.isNotEmpty() && all.none { it.name.equals(query, true) })
            Chip(
                stringResource(R.string.choose_create, query),
                false,
                icon = Ic.Plus,
                onClick = onCreate,
            )
    }
}
