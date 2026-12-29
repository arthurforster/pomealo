package app.mealie.client.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.PickedFile
import app.mealie.client.data.Quantities
import app.mealie.client.data.Txt
import app.mealie.client.data.copyText
import app.mealie.client.data.day
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.moment
import app.mealie.client.data.name
import app.mealie.client.data.readable
import app.mealie.client.data.rememberPhotoPicker
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.Tile
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Alles über dich: Bild, Name, Passwort und Schlüssel für andere Programme. */
@Composable
fun ProfileScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("self") { one("users/self") }
    var base by remember { mutableStateOf<JsonObject?>(null) }
    var d by remember { mutableStateOf<JsonObject?>(null) }
    if (d == null)
        load.value?.let {
            d = it
            base = it
        }
    var busy by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val v = d
    val dirty =
        v != null && listOf("fullName", "username", "email").any { v.str(it) != base?.str(it) }
    val photo = rememberPhotoPicker { uri: Uri ->
        val id = user?.id ?: return@rememberPhotoPicker
        sending = true
        app.scope.launch {
            runCatching {
                    val f = PickedFile(ctx.applicationContext, uri)
                    app.api.upload("POST", "users/$id/image", "profile", f.name, f.body())
                }
                .onSuccess { app.store.refreshProfile() }
                .onFailure(app.store::fail)
            sending = false
        }
    }
    fun leave() {
        if (dirty)
            tray.confirm(null, txt(R.string.discard_title), null, txt(R.string.discard_action)) {
                nav.back()
            }
        else nav.back()
    }
    androidx.activity.compose.BackHandler(dirty && !tray.isOpen) { leave() }
    val a = remember { Anchor() }
    LoadPage(
        stringResource(R.string.profile_title),
        load,
        onBack = { leave() },
        actions = {
            SaveButton(
                dirty &&
                    !v?.str("username").isNullOrBlank() &&
                    v?.str("email")?.contains('@') == true,
                busy,
            ) {
                busy = true
                app.scope.launch {
                    // Der Server erwartet das ganze Profil, sonst setzt er Fehlendes zurück.
                    runCatching {
                            app.api.call(
                                "PUT",
                                "users/${v!!.str("id")}",
                                app.api
                                    .one("users/self")
                                    .with(
                                        "fullName" to v.str("fullName").trim(),
                                        "username" to v.str("username").trim(),
                                        "email" to v.str("email").trim(),
                                    ),
                            )
                        }
                        .onSuccess {
                            base = v
                            app.store.refreshProfile()
                            app.store.say(R.string.message_saved)
                        }
                        .onFailure(app.store::fail)
                    busy = false
                }
            }
        },
    ) { self ->
        if (v == null) return@LoadPage
        item("face") {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.anchor(a).pressable(
                        label = stringResource(R.string.profile_change_photo)
                    ) {
                        tray.open(a.rect) {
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
        item("fields") {
            Group {
                TextRow(
                    stringResource(R.string.person_name),
                    v.str("fullName"),
                    { d = v.with("fullName" to it) },
                    divider = true,
                    keyboard = KeyboardOptions(KeyboardCapitalization.Words),
                )
                TextRow(
                    stringResource(R.string.person_username),
                    v.str("username"),
                    { d = v.with("username" to it.filterNot(Char::isWhitespace)) },
                    divider = true,
                    keyboard = KeyboardOptions(autoCorrectEnabled = false),
                )
                TextRow(
                    stringResource(R.string.person_email),
                    v.str("email"),
                    { d = v.with("email" to it.trim()) },
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
            }
        }
        item("mine") {
            val favorites = stringResource(R.string.profile_favorites)
            val created = stringResource(R.string.profile_created)
            Caption(stringResource(R.string.profile_recipes), Modifier.padding(top = 14.dp))
            Group {
                MenuRow(Ic.Heart, favorites, duo = Tile.Red, divider = true, chevron = true) {
                    nav.go(
                        Route.Panel(
                            Route.Sub.Recipes,
                            "favorited_by.id IN [\"${self.str("id")}\"]",
                            favorites,
                        )
                    )
                }
                MenuRow(Ic.BookOpen, created, duo = Tile.Sand, chevron = true) {
                    nav.go(
                        Route.Panel(
                            Route.Sub.Recipes,
                            "user_id IN [\"${self.str("id")}\"]",
                            created,
                        )
                    )
                }
            }
        }
        item("safe") {
            Caption(stringResource(R.string.profile_security), Modifier.padding(top = 14.dp))
            Group {
                val p = remember { Anchor() }
                if (self.str("authMethod").ifEmpty { "Mealie" } == "Mealie")
                    MenuRow(
                        Ic.Lock,
                        stringResource(R.string.profile_password),
                        duo = Tile.Blue,
                        modifier = Modifier.anchor(p),
                        divider = true,
                        chevron = true,
                    ) {
                        tray.open(p.rect) { PasswordTray() }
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
    }
}

/** Zwei Felder für ein neues Passwort; meldet es erst, wenn beide übereinstimmen. */
@Composable
internal fun NewPassword(
    value: String,
    again: String,
    onValue: (String) -> Unit,
    onAgain: (String) -> Unit,
    done: () -> Unit,
) =
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val dots = PasswordVisualTransformation()
        Field(
            value,
            onValue,
            stringResource(R.string.password_new),
            icon = Ic.Lock,
            visual = dots,
            keyboard =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
        )
        Field(
            again,
            onAgain,
            stringResource(R.string.password_again),
            icon = Ic.Lock,
            visual = dots,
            keyboard =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            actions = KeyboardActions(onDone = { done() }),
        )
        Fold(value.isNotEmpty() && value.length < 8 || again.isNotEmpty() && again != value) {
            Hint(
                if (value.length < 8) stringResource(R.string.password_at_least)
                else stringResource(R.string.password_mismatch),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }

@Composable
private fun PasswordTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    val ok = old.isNotEmpty() && new.length >= 8 && new == again
    fun save() {
        if (!ok || busy) return
        busy = true
        error = null
        app.scope.launch {
            runCatching {
                    app.api.call(
                        "PUT",
                        "users/password",
                        json("currentPassword" to old, "newPassword" to new),
                    )
                }
                .onSuccess {
                    tray.close()
                    app.store.say(R.string.password_changed)
                }
                .onFailure { error = it.readable() }
            busy = false
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.profile_password),
            style = MaterialTheme.typography.headlineMedium,
        )
        Field(
            old,
            {
                old = it
                error = null
            },
            stringResource(R.string.password_current),
            icon = Ic.KeyRound,
            visual = PasswordVisualTransformation(),
            keyboard =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
        )
        NewPassword(new, again, { new = it }, { again = it }) { save() }
        error?.let { Hint(it.text(), color = MaterialTheme.colorScheme.error) }
        PillButton(
            stringResource(R.string.password_change),
            Modifier.fillMaxWidth(),
            enabled = ok,
            loading = busy,
        ) {
            save()
        }
        Hint(stringResource(R.string.password_after))
    }
}

/** Schlüssel, mit denen sich Geräte und Programme bei Mealie anmelden. */
@Composable
fun TokensScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load =
        rememberLoad("tokens") {
            one("users/self").list("tokens").sortedByDescending { it.str("createdAt") }
        }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.tokens_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.tokens_new), Modifier.anchor(plus)) {
                tray.open(plus.rect) { NewTokenTray { load.reload() } }
            }
        },
    ) { l ->
        if (l.isEmpty())
            item("e") {
                Empty(
                    Ic.KeyRound,
                    stringResource(R.string.tokens_empty),
                    stringResource(R.string.tokens_empty_text),
                )
            }
        else
            item("h") {
                Hint(stringResource(R.string.tokens_hint), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(l, key = { _, t -> t.int("id") }) { i, t ->
            val a = remember { Anchor() }
            val here = t.int("id") == app.session.tokenId
            GroupLine(
                i == 0,
                i == l.lastIndex,
                Modifier.anchor(a),
                if (here) null
                else {
                    {
                        tray.confirm(
                            a.rect,
                            txt(R.string.tokens_delete_title, t.name),
                            txt(R.string.tokens_delete_text),
                            txt(R.string.action_delete),
                        ) {
                            app.api.call("DELETE", "users/api-tokens/${t.int("id")}")
                            load.reload()
                        }
                    }
                },
            ) {
                Icon(
                    if (here) Ic.Smartphone else Ic.KeyRound,
                    null,
                    Modifier.size(22.dp),
                    c.onSurfaceVariant,
                )
                Lines(
                    t.name,
                    moment(t.str("createdAt"))?.day()?.written()?.let {
                        stringResource(
                            if (here) R.string.tokens_since_here else R.string.tokens_since,
                            it,
                        )
                    },
                )
                if (!here)
                    Icon(
                        Ic.Trash,
                        stringResource(R.string.action_delete),
                        Modifier.size(19.dp),
                        c.error,
                    )
            }
        }
    }
}

@Composable
private fun NewTokenTray(done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var token by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun go() {
        if (name.isBlank() || busy) return
        busy = true
        app.scope.launch {
            runCatching {
                    app.api.call("POST", "users/api-tokens", json("name" to name.trim()))
                        as JsonObject
                }
                .onSuccess {
                    token = it.str("token")
                    done()
                }
                .onFailure(app.store::fail)
            busy = false
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        val t = token
        if (t == null) {
            Text(
                stringResource(R.string.tokens_new),
                style = MaterialTheme.typography.headlineMedium,
            )
            Field(
                name,
                { name = it },
                stringResource(R.string.tokens_name_hint),
                keyboard =
                    KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { go() }),
            )
            PillButton(
                stringResource(R.string.tokens_create),
                Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
                loading = busy,
            ) {
                go()
            }
        } else {
            Text(
                stringResource(R.string.tokens_copy_now),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                stringResource(R.string.tokens_copy_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Group {
                Text(
                    t,
                    Modifier.padding(vertical = 14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 4,
                )
            }
            PillButton(stringResource(R.string.tokens_copy), Modifier.fillMaxWidth(), Ic.Copy) {
                copyText(ctx, t)
                app.store.say(R.string.tokens_copied)
                tray.close()
            }
            PillButton(
                stringResource(R.string.action_share),
                Modifier.fillMaxWidth(),
                Ic.Share,
                container = MaterialTheme.colorScheme.surfaceContainer,
                content = MaterialTheme.colorScheme.onSurface,
            ) {
                shareText(ctx, t)
            }
        }
    }
}
