package app.mealie.client.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.PhotoPicker
import app.mealie.client.data.PickedFile
import app.mealie.client.data.Quantities
import app.mealie.client.data.User
import app.mealie.client.data.attempt
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.rememberPhotoPicker
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.Tile
import kotlinx.serialization.json.JsonObject

private val EditableFields = listOf("fullName", "username", "email")

/** Everything about the user: photo, name, password and keys for other programs. */
@Composable
fun ProfileScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    val user by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("self") { one("users/self") }
    var saved by remember { mutableStateOf<JsonObject?>(null) }
    var draft by remember { mutableStateOf<JsonObject?>(null) }
    if (draft == null)
        load.value?.let {
            draft = it
            saved = it
        }
    var busy by remember { mutableStateOf(false) }
    val now = draft
    val dirty = now != null && EditableFields.any { now.str(it) != saved?.str(it) }
    val leave = leaveOrAsk(dirty)
    fun save(profile: JsonObject) =
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    // The server expects the whole profile and resets whatever is missing.
                    val onServer = app.api.one("users/self")
                    val fields = EditableFields.map { it to profile.str(it).trim() }
                    app.api.call(
                        "PUT",
                        "users/${profile.str("id")}",
                        onServer.with(*fields.toTypedArray()),
                    )
                }
                .onSuccess {
                    saved = profile
                    app.store.refreshProfile()
                    app.store.say(R.string.message_saved)
                }
                .onFailure(app.store::fail)
        }
    var sending by remember { mutableStateOf(false) }
    val photo = rememberPhotoPicker { uri: Uri ->
        val id = user?.id ?: return@rememberPhotoPicker
        app.scope.launchBusy({ sending = it }) {
            attempt {
                    val file = PickedFile(context.applicationContext, uri)
                    app.api.upload("POST", "users/$id/image", "profile", file.name, file.body())
                }
                .onSuccess { app.store.refreshProfile() }
                .onFailure(app.store::fail)
        }
    }
    LoadPage(
        stringResource(R.string.profile_title),
        load,
        onBack = leave,
        actions = {
            val valid = now != null && now.str("username").isNotBlank() && '@' in now.str("email")
            SaveButton(dirty && valid, busy) { save(now!!) }
        },
    ) { self ->
        if (now == null) return@LoadPage
        item("face") { ProfilePhoto(user, sending, photo) }
        item("fields") { ProfileFields(now) { draft = it } }
        item("mine") { OwnRecipes(self.str("id")) }
        item("safe") { Security(self) }
        item("delete") { DeleteAccount(self.str("username")) }
    }
}

@Composable
private fun ProfilePhoto(user: User?, sending: Boolean, photo: PhotoPicker) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.anchor(anchor).pressable(
                label = stringResource(R.string.profile_change_photo)
            ) {
                tray.open(anchor.rect) { PhotoTray(photo) }
            },
            Alignment.Center,
        ) {
            Avatar(
                user?.id.orEmpty(),
                user?.displayName.orEmpty(),
                104.dp,
                version = user?.cacheKey.orEmpty(),
            )
            if (sending) Spinner(Modifier.size(30.dp), c.primary)
        }
        Text(
            stringResource(R.string.profile_change_photo),
            style = MaterialTheme.typography.labelLarge,
            color = c.primary,
        )
    }
}

@Composable
private fun PhotoTray(photo: PhotoPicker) {
    val tray = LocalTray.current
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.profile_photo))
        MenuRow(Ic.Image, stringResource(R.string.profile_photo_gallery)) {
            tray.close()
            photo.gallery()
        }
        MenuRow(Ic.Camera, stringResource(R.string.profile_photo_camera)) {
            tray.close()
            photo.camera()
        }
    }
}

@Composable
private fun ProfileFields(profile: JsonObject, onChange: (JsonObject) -> Unit) = Group {
    TextRow(
        stringResource(R.string.person_name),
        profile.str("fullName"),
        { onChange(profile.with("fullName" to it)) },
        divider = true,
        keyboard = KeyboardOptions(KeyboardCapitalization.Words),
    )
    TextRow(
        stringResource(R.string.person_username),
        profile.str("username"),
        { onChange(profile.with("username" to it.filterNot(Char::isWhitespace))) },
        divider = true,
        keyboard = KeyboardOptions(autoCorrectEnabled = false),
    )
    TextRow(
        stringResource(R.string.person_email),
        profile.str("email"),
        { onChange(profile.with("email" to it.trim())) },
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
}

@Composable
private fun OwnRecipes(userId: String) {
    val nav = LocalNav.current
    val favorites = stringResource(R.string.profile_favorites)
    val created = stringResource(R.string.profile_created)
    fun open(field: String, title: String) =
        nav.go(Route.Panel(Route.Sub.Recipes, "$field IN [\"$userId\"]", title))
    Caption(stringResource(R.string.profile_recipes), Modifier.padding(top = 14.dp))
    Group {
        MenuRow(Ic.Heart, favorites, duo = Tile.Red, divider = true, chevron = true) {
            open("favorited_by.id", favorites)
        }
        MenuRow(Ic.BookOpen, created, duo = Tile.Sand, chevron = true) {
            open("user_id", created)
        }
    }
}

@Composable
private fun Security(self: JsonObject) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    Caption(stringResource(R.string.profile_security), Modifier.padding(top = 14.dp))
    Group {
        val password = remember { Anchor() }
        if (self.signsInByPassword)
            MenuRow(
                Ic.Lock,
                stringResource(R.string.profile_password),
                duo = Tile.Blue,
                modifier = Modifier.anchor(password),
                divider = true,
                chevron = true,
            ) {
                tray.open(password.rect) { PasswordTray() }
            }
        MenuRow(
            Ic.KeyRound,
            stringResource(R.string.profile_tokens),
            duo = Tile.Violet,
            value = Quantities.number(self.list("tokens").size.toDouble(), 0),
            chevron = true,
        ) {
            nav.go(Route.Panel(Route.Sub.Tokens))
        }
    }
}

/**
 * Mealie only lets admins delete accounts, so all the app can do is ask one. Google Play demands a
 * way to do so wherever accounts can be created.
 */
@Composable
private fun DeleteAccount(username: String) {
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    Group(Modifier.padding(top = 14.dp)) {
        MenuRow(
            Ic.Trash,
            stringResource(R.string.users_delete),
            MaterialTheme.colorScheme.error,
            modifier = Modifier.anchor(anchor),
        ) {
            tray.open(anchor.rect) { DeleteAccountTray(username) }
        }
    }
}

@Composable
private fun DeleteAccountTray(username: String) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val request =
        stringResource(
            R.string.profile_delete_message,
            username,
            app.session.baseUrl.orEmpty(),
        )
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.users_delete),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            stringResource(R.string.profile_delete_text),
            style = MaterialTheme.typography.bodyLarge,
            color = c.onSurfaceVariant,
        )
        PillButton(
            stringResource(R.string.profile_delete_request),
            Modifier.fillMaxWidth(),
            container = c.error,
            content = c.onError,
        ) {
            tray.close()
            shareText(context, request)
        }
        PillButton(
            stringResource(R.string.profile_delete_more),
            Modifier.fillMaxWidth(),
            container = c.surfaceContainer,
            content = c.onSurface,
        ) {
            context.openPage(privacyPage(aboutDeletion = true))
        }
    }
}
