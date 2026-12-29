package app.mealie.client.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Recipe
import app.mealie.client.data.attempt
import app.mealie.client.data.day
import app.mealie.client.data.id
import app.mealie.client.data.rememberPhotoPicker
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Records that a recipe was cooked, and with it any recipes it contains. */
@Composable
internal fun CookedTray(recipe: Recipe) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val days = remember { List(61) { LocalDate.now().minusDays(it.toLong()) } }
    var day by remember { mutableStateOf(days[0]) }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val parts =
        remember(recipe) {
            recipe.recipeIngredient
                .mapNotNull { it.referencedRecipe }
                .filter { it.id != null }
                .distinctBy { it.id }
        }
    /** Ids of the contained recipes that were cooked along with it. */
    val also = remember {
        mutableStateListOf<String>().apply { addAll(parts.mapNotNull { it.id }) }
    }
    suspend fun record() {
        val at = cookedAt(day)
        val upload = photo?.let { withContext(Dispatchers.IO) { photoUpload(ctx, it) } }
        app.store.cooked(recipe.id, recipe.slug, at, note.trim(), upload)
        parts
            .filter { it.id in also && it.slug.isNotEmpty() }
            .forEach { part ->
                // The recipe itself is saved by now; a part that fails must not undo that.
                attempt {
                    app.store.cooked(
                        part.id!!,
                        part.slug,
                        at,
                        ctx.getString(R.string.made_part_of, recipe.name),
                    )
                }
            }
    }
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(14.dp),
    ) {
        MorphText(
            when (day) {
                days[0] -> stringResource(R.string.made_today)
                days[1] -> stringResource(R.string.made_yesterday)
                else -> stringResource(R.string.made_on, day.written())
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        DayPicker(day, days) { day = it }
        Field(
            note,
            { note = it },
            stringResource(R.string.made_note),
            singleLine = false,
            minLines = 2,
            maxLines = 6,
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        PhotoLine(photo) { photo = it }
        parts.forEach { part ->
            SwitchRow(
                stringResource(R.string.made_also, part.name.orEmpty()),
                part.id in also,
            ) { on ->
                if (on) also += part.id!! else also -= part.id!!
            }
        }
        PillButton(
            stringResource(R.string.made_save),
            Modifier.fillMaxWidth(),
            Ic.CircleCheck,
            loading = busy,
        ) {
            app.scope.launchBusy({ busy = it }) {
                attempt { record() }
                    .onSuccess {
                        app.store.touchRecipes()
                        app.store.say(R.string.made_done)
                        tray.close()
                    }
                    .onFailure(app.store::fail)
            }
        }
    }
}

/** Now for today, otherwise six in the evening of that day. */
private fun cookedAt(day: LocalDate): Instant =
    if (day == LocalDate.now()) Instant.now()
    else day.atTime(LocalTime.of(18, 0)).atZone(ZoneId.systemDefault()).toInstant()

/** Adds a photo: camera and gallery, or the chosen picture with an X to remove it. */
@Composable
internal fun PhotoLine(photo: Any?, onPick: (Uri?) -> Unit) {
    val c = MaterialTheme.colorScheme
    val pick = rememberPhotoPicker { onPick(it) }
    if (photo != null)
        Box(Modifier.fillMaxWidth()) {
            AsyncImage(
                photo,
                null,
                Modifier.fillMaxWidth().heightIn(max = 200.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
            RoundButton(
                Ic.X,
                stringResource(R.string.photo_remove),
                Modifier.align(Alignment.TopEnd).padding(8.dp),
                container = c.inverseSurface,
                tint = c.inverseOnSurface,
                size = 32.dp,
            ) {
                onPick(null)
            }
        }
    else
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                stringResource(R.string.photo_camera),
                Modifier.weight(1f),
                Ic.Camera,
                container = c.surfaceContainerHigh,
                content = c.onSurface,
                onClick = pick.camera,
            )
            PillButton(
                stringResource(R.string.photo_gallery),
                Modifier.weight(1f),
                Ic.Image,
                container = c.surfaceContainerHigh,
                content = c.onSurface,
                onClick = pick.gallery,
            )
        }
}
