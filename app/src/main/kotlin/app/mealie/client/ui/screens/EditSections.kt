package app.mealie.client.ui.screens

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.MealieApi
import app.mealie.client.data.PhotoPicker
import app.mealie.client.data.Recipe
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.divider
import coil3.compose.AsyncImage
import java.util.UUID

internal fun LazyListScope.titleItem(key: String, @StringRes title: Int) =
    item(key) { SectionTitle(stringResource(title), Modifier.padding(top = 18.dp)) }

/** Button below a list that adds another entry. */
@Composable
internal fun AddRow(text: String, loading: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    PillButton(
        text,
        Modifier.fillMaxWidth(),
        Ic.Plus,
        loading = loading,
        container = c.surfaceContainerHigh,
        content = c.onSurface,
        height = 50.dp,
        onClick = onClick,
    )
}

/** The photo as it will be after saving. Tapping changes it. */
@Composable
internal fun EditPhoto(vm: EditVm, recipe: Recipe, pick: PhotoPicker) {
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    Box(
        Modifier.anchor(anchor)
            .fillMaxWidth()
            .aspectRatio(1.7f)
            .pressable(scale = 0.98f, label = stringResource(R.string.edit_change_photo)) {
                tray.open(anchor.rect) { PhotoTray(vm, pick) }
            }
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        when (val wish = vm.photo) {
            is PhotoWish.New -> NewPhoto(wish.uri)
            is PhotoWish.FromLink -> NewPhoto(wish.url)
            PhotoWish.Remove -> CurrentPhoto(recipe, null)
            null -> CurrentPhoto(recipe, recipe.image)
        }
        Row(
            Modifier.align(Alignment.BottomEnd)
                .padding(12.dp)
                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Icon(Ic.Camera, null, Modifier.size(16.dp), Color.White)
            Text(
                stringResource(R.string.edit_change_photo),
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun NewPhoto(model: Any) =
    AsyncImage(model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)

@Composable
private fun CurrentPhoto(recipe: Recipe, image: String?) =
    DishImage(recipe.id, image, Modifier.fillMaxSize(), MealieApi.ImageSize.Full, recipe.name)

/** Servings, times and yield. */
@Composable
internal fun EditNumbers(vm: EditVm) {
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    Group {
        PairRow {
            TextRow(
                stringResource(R.string.edit_servings),
                vm.servings,
                { vm.servings = it },
                Modifier.weight(1f),
                "4",
                keyboard = number,
            )
            TextRow(
                stringResource(R.string.edit_total_time),
                vm.total,
                { vm.total = it },
                Modifier.weight(1f),
                stringResource(R.string.edit_total_time_hint),
            )
        }
        PairRow {
            TextRow(
                stringResource(R.string.edit_prep_time),
                vm.prep,
                { vm.prep = it },
                Modifier.weight(1f),
                stringResource(R.string.edit_prep_time_hint),
            )
            TextRow(
                stringResource(R.string.edit_cook_time),
                vm.perform,
                { vm.perform = it },
                Modifier.weight(1f),
                stringResource(R.string.edit_cook_time_hint),
            )
        }
        PairRow(last = true) {
            TextRow(
                stringResource(R.string.edit_yield_amount),
                vm.yieldAmount,
                { vm.yieldAmount = it },
                Modifier.weight(1f),
                "2",
                keyboard = number,
            )
            TextRow(
                stringResource(R.string.edit_yield_what),
                vm.yieldText,
                { vm.yieldText = it },
                Modifier.weight(1f),
                stringResource(R.string.edit_yield_what_hint),
            )
        }
    }
}

/** Two fields next to each other. */
@Composable
private fun PairRow(last: Boolean = false, content: @Composable RowScope.() -> Unit) =
    Row(
        if (last) Modifier else Modifier.divider(true, 0.dp, 0.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.Bottom,
        content,
    )

/** The chosen categories, tags and tools as chips. Tapping one removes it. */
@Composable
internal fun EditOrganizers(vm: EditVm) {
    val tray = LocalTray.current
    FlowRow(
        Modifier.padding(top = 4.dp),
        Arrangement.spacedBy(8.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        val anchor = remember { Anchor() }
        vm.categories.forEach { category ->
            key(category.id) {
                Chip(category.name, true, icon = Ic.X) {
                    vm.categories.removeAll { it.id == category.id }
                }
            }
        }
        vm.tags.forEach { tag ->
            key(tag.id) {
                Chip(tag.name, false, icon = Ic.X) { vm.tags.removeAll { it.id == tag.id } }
            }
        }
        vm.tools.forEach { tool ->
            key(tool.id) {
                Chip(tool.name, false, icon = Ic.CookingPot) {
                    vm.tools.removeAll { it.id == tool.id }
                }
            }
        }
        Chip(
            stringResource(R.string.edit_organize),
            false,
            Modifier.anchor(anchor),
            Ic.Plus,
        ) {
            tray.open(anchor.rect) { OrganizerTray(vm) }
        }
    }
}

internal fun LazyListScope.noteItems(vm: EditVm) {
    titleItem("tn", R.string.edit_notes)
    items(vm.notes, key = { it.key }) { note ->
        NoteFields(note, Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())) {
            vm.notes.remove(note)
        }
    }
    item("an") {
        AddRow(stringResource(R.string.edit_add_note)) {
            vm.notes += EditNote("", "", UUID.randomUUID().toString())
        }
    }
}

@Composable
private fun NoteFields(note: EditNote, modifier: Modifier, onRemove: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().background(c.surfaceContainerLowest, CardShape)) {
        Column(Modifier.weight(1f)) {
            Field(
                note.title,
                { note.title = it },
                stringResource(R.string.word_title),
                container = Color.Transparent,
                style = MaterialTheme.typography.titleMedium,
                keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            Field(
                note.text,
                { note.text = it },
                stringResource(R.string.edit_note_hint),
                Modifier.padding(bottom = 4.dp),
                container = Color.Transparent,
                singleLine = false,
                maxLines = 14,
                keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
        Box(pressIcon(onRemove).size(44.dp, 52.dp), Alignment.Center) {
            Icon(
                Ic.X,
                stringResource(R.string.edit_note_remove),
                Modifier.size(18.dp),
                c.onSurfaceVariant,
            )
        }
    }
}

internal fun LazyListScope.assetItems(vm: EditVm, recipe: Recipe, onAdd: () -> Unit) {
    titleItem("tf", R.string.edit_assets)
    if (vm.assets.isNotEmpty()) item("files") { AssetList(vm, recipe) }
    item("af") {
        AddRow(
            if (vm.attaching) stringResource(R.string.edit_uploading)
            else stringResource(R.string.edit_add_file),
            loading = vm.attaching,
            onClick = onAdd,
        )
    }
}

@Composable
private fun AssetList(vm: EditVm, recipe: Recipe) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    Group {
        vm.assets.forEachIndexed { i, asset ->
            MenuRow(
                if (asset.str("icon") == "mdi-file-image") Ic.Image else Ic.FileText,
                asset.name,
                divider = i < vm.assets.lastIndex,
                trailing = {
                    Icon(
                        Ic.X,
                        stringResource(R.string.action_remove),
                        pressIcon { vm.assets.remove(asset) }.size(18.dp),
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                openAsset(app, ctx, recipe.id, asset.str("fileName"))
            }
        }
    }
}

/** Link, nutrition, settings, owner and, for advanced users, free key and value pairs. */
@Composable
internal fun EditDetails(
    vm: EditVm,
    recipe: Recipe,
    nutritionOpen: MutableState<Boolean>,
    settingsOpen: MutableState<Boolean>,
) {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    val advanced = user?.advanced == true
    val mine = user?.id == recipe.userId
    Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
        SectionTitle(stringResource(R.string.edit_more_details))
        Group {
            TextRow(
                stringResource(R.string.edit_link),
                vm.link,
                { vm.link = it },
                hint = "https://…",
                divider = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            NutritionFold(vm, nutritionOpen)
            FoldRow(
                stringResource(R.string.edit_settings),
                null,
                settingsOpen.value,
                vm.members.size > 1 || advanced,
            ) {
                settingsOpen.value = !settingsOpen.value
            }
            Fold(settingsOpen.value) {
                RecipeSwitches(vm.settings, mine) { key, on -> vm.settings[key] = on }
            }
            if (vm.members.size > 1 && (user?.admin == true || mine))
                OwnerRow(vm, divider = advanced)
            if (advanced || vm.extras.isNotEmpty()) ExtraRows(vm)
        }
    }
}

@Composable
private fun NutritionFold(vm: EditVm, open: MutableState<Boolean>) {
    val filled = vm.nutrition.values.count { it.isNotBlank() }
    FoldRow(
        stringResource(R.string.edit_nutrition),
        if (filled == 0) null
        else pluralStringResource(R.plurals.edit_nutrition_count, filled, filled),
        open.value,
        true,
    ) {
        open.value = !open.value
    }
    Fold(open.value) {
        NutrientFields.forEachIndexed { i, nutrient ->
            TextRow(
                stringResource(
                    R.string.nutrient_field,
                    stringResource(nutrient.label),
                    stringResource(nutrient.unit),
                ),
                vm.nutrition[nutrient.key].orEmpty(),
                { vm.nutrition[nutrient.key] = it },
                divider = true,
                hint = if (i == 0) "350" else "",
                keyboard =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
            )
        }
        Hint(stringResource(R.string.edit_nutrition_hint), Modifier.padding(vertical = 10.dp))
    }
}

@Composable
private fun OwnerRow(vm: EditVm, divider: Boolean) {
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    MenuRow(
        null,
        stringResource(R.string.edit_owner),
        value = vm.members.firstOrNull { it.id == vm.owner }?.str("fullName"),
        modifier = Modifier.anchor(anchor),
        chevron = true,
        divider = divider,
    ) {
        tray.open(anchor.rect) {
            Choose(
                stringResource(R.string.edit_owner_title),
                vm.members,
                { it.id == vm.owner },
                { it.str("fullName").ifBlank { it.str("username") } },
            ) {
                if (it != null) vm.owner = it.id
                tray.close()
            }
        }
    }
}

@Composable
private fun ExtraRows(vm: EditVm) {
    val c = MaterialTheme.colorScheme
    vm.extras.forEach { extra ->
        key(extra.id) {
            Row(
                Modifier.divider(true, 0.dp, 0.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                TextRow(
                    stringResource(R.string.edit_extra_key),
                    extra.key,
                    { extra.key = it },
                    Modifier.weight(1f),
                )
                TextRow(
                    stringResource(R.string.edit_extra_value),
                    extra.value,
                    { extra.value = it },
                    Modifier.weight(1.4f),
                )
                Icon(
                    Ic.X,
                    stringResource(R.string.edit_extra_remove),
                    pressIcon { vm.extras.remove(extra) }.size(18.dp),
                    c.onSurfaceVariant,
                )
            }
        }
    }
    MenuRow(Ic.Plus, stringResource(R.string.edit_extra_add), c.primary) {
        vm.extras += EditExtra("", "")
    }
}
