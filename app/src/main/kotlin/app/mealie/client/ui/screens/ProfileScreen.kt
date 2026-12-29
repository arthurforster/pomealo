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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.PickedFile
import app.mealie.client.data.copyText
import app.mealie.client.data.day
import app.mealie.client.data.friendly
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.moment
import app.mealie.client.data.name
import app.mealie.client.data.readable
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
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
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
    if (d == null) load.value?.let { d = it; base = it }
    var busy by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val v = d
    val dirty = v != null && listOf("fullName", "username", "email").any { v.str(it) != base?.str(it) }
    val photo = rememberPhotoPicker { uri: Uri ->
        val id = user?.id ?: return@rememberPhotoPicker
        sending = true
        app.scope.launch {
            runCatching { val f = PickedFile(ctx.applicationContext, uri); app.api.upload("POST", "users/$id/image", "profile", f.name, f.body()) }.onSuccess { app.store.refreshProfile() }.onFailure(app.store::fail)
            sending = false
        }
    }
    fun leave() { if (dirty) tray.confirm(null, "Änderungen verwerfen?", null, "Verwerfen") { nav.back() } else nav.back() }
    androidx.activity.compose.BackHandler(dirty && !tray.isOpen) { leave() }
    val a = remember { Anchor() }
    LoadPage("Profil", load, onBack = { leave() }, actions = {
        SaveButton(dirty && !v?.str("username").isNullOrBlank() && v?.str("email")?.contains('@') == true, busy) {
            busy = true
            app.scope.launch {
                // Der Server erwartet das ganze Profil, sonst setzt er Fehlendes zurück.
                runCatching { app.api.call("PUT", "users/${v!!.str("id")}", app.api.one("users/self").with("fullName" to v.str("fullName").trim(), "username" to v.str("username").trim(), "email" to v.str("email").trim())) }
                    .onSuccess { base = v; app.store.refreshProfile(); app.store.say("Gesichert") }.onFailure(app.store::fail)
                busy = false
            }
        }
    }) { self ->
        if (v == null) return@LoadPage
        item("face") {
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                Box(Modifier.anchor(a).pressable(label = "Foto ändern") {
                    tray.open(a.rect) {
                        Column(Modifier.padding(24.dp)) {
                            TrayTitle("Dein Foto")
                            MenuRow(Ic.Image, "Aus der Galerie") { tray.close(); photo.gallery() }
                            MenuRow(Ic.Camera, "Foto machen") { tray.close(); photo.camera() }
                        }
                    }
                }, Alignment.Center) {
                    Avatar(user?.id.orEmpty(), user?.displayName.orEmpty(), 104.dp, version = user?.cacheKey.orEmpty())
                    if (sending) Spinner(Modifier.size(30.dp), c.primary)
                }
                Text("Foto ändern", style = MaterialTheme.typography.labelLarge, color = c.primary)
            }
        }
        item("fields") {
            Group {
                TextRow("Name", v.str("fullName"), { d = v.with("fullName" to it) }, divider = true, keyboard = KeyboardOptions(KeyboardCapitalization.Words))
                TextRow("Benutzername", v.str("username"), { d = v.with("username" to it.filterNot(Char::isWhitespace)) }, divider = true, keyboard = KeyboardOptions(autoCorrectEnabled = false))
                TextRow("E-Mail", v.str("email"), { d = v.with("email" to it.trim()) }, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
            }
        }
        item("mine") {
            Caption("Deine Rezepte", Modifier.padding(top = 14.dp))
            Group {
                MenuRow(Ic.Heart, "Lieblingsrezepte", duo = Tile.Red, divider = true, chevron = true) { nav.go(Route.Panel(Route.Sub.Recipes, "favorited_by.id IN [\"${self.str("id")}\"]", "Lieblingsrezepte")) }
                MenuRow(Ic.BookOpen, "Von dir angelegt", duo = Tile.Sand, chevron = true) { nav.go(Route.Panel(Route.Sub.Recipes, "user_id IN [\"${self.str("id")}\"]", "Von dir angelegt")) }
            }
        }
        item("safe") {
            Caption("Sicherheit", Modifier.padding(top = 14.dp))
            Group {
                val p = remember { Anchor() }
                if (self.str("authMethod").ifEmpty { "Mealie" } == "Mealie") MenuRow(Ic.Lock, "Passwort ändern", duo = Tile.Blue, modifier = Modifier.anchor(p), divider = true, chevron = true) { tray.open(p.rect) { PasswordTray() } }
                MenuRow(Ic.KeyRound, "Geräte und API-Schlüssel", duo = Tile.Violet, value = "${self.list("tokens").size}", chevron = true) { nav.go(Route.Panel(Route.Sub.Tokens)) }
            }
        }
    }
}

/** Zwei Felder für ein neues Passwort; meldet es erst, wenn beide übereinstimmen. */
@Composable
internal fun NewPassword(value: String, again: String, onValue: (String) -> Unit, onAgain: (String) -> Unit, done: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val dots = PasswordVisualTransformation()
    Field(value, onValue, "Neues Passwort", icon = Ic.Lock, visual = dots, keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next))
    Field(again, onAgain, "Noch einmal", icon = Ic.Lock, visual = dots, keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { done() }))
    Fold(value.isNotEmpty() && value.length < 8 || again.isNotEmpty() && again != value) {
        Hint(if (value.length < 8) "Mindestens 8 Zeichen." else "Die beiden stimmen noch nicht überein.", color = MaterialTheme.colorScheme.error)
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
    var error by remember { mutableStateOf<String?>(null) }
    val ok = old.isNotEmpty() && new.length >= 8 && new == again
    fun save() {
        if (!ok || busy) return
        busy = true; error = null
        app.scope.launch {
            runCatching { app.api.call("PUT", "users/password", json("currentPassword" to old, "newPassword" to new)) }
                .onSuccess { tray.close(); app.store.say("Passwort geändert") }.onFailure { error = it.readable() }
            busy = false
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(10.dp)) {
        Text("Passwort ändern", style = MaterialTheme.typography.headlineMedium)
        Field(old, { old = it; error = null }, "Aktuelles Passwort", icon = Ic.KeyRound, visual = PasswordVisualTransformation(), keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next))
        NewPassword(new, again, { new = it }, { again = it }) { save() }
        error?.let { Hint(it, color = MaterialTheme.colorScheme.error) }
        PillButton("Ändern", Modifier.fillMaxWidth(), enabled = ok, loading = busy) { save() }
        Hint("Im Browser musst du dich danach neu anmelden. Hier in der App bleibst du angemeldet.")
    }
}

/** Schlüssel, mit denen sich Geräte und Programme bei Mealie anmelden. */
@Composable
fun TokensScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("tokens") { one("users/self").list("tokens").sortedByDescending { it.str("createdAt") } }
    val plus = remember { Anchor() }
    LoadPage("Geräte und Schlüssel", load, actions = { RoundButton(Ic.Plus, "Neuer Schlüssel", Modifier.anchor(plus)) { tray.open(plus.rect) { NewTokenTray { load.reload() } } } }) { l ->
        if (l.isEmpty()) item("e") { Empty(Ic.KeyRound, "Keine Schlüssel", "Mit einem Schlüssel greifen andere Programme auf Mealie zu, etwa Home Assistant.") }
        else item("h") { Hint("Wer einen Schlüssel hat, kann in deinem Namen alles tun. Lösche, was du nicht mehr brauchst.", Modifier.padding(bottom = 14.dp)) }
        itemsIndexed(l, key = { _, t -> t.int("id") }) { i, t ->
            val a = remember { Anchor() }
            val here = t.int("id") == app.session.tokenId
            GroupLine(i == 0, i == l.lastIndex, Modifier.anchor(a), if (here) null else { {
                tray.confirm(a.rect, "„${t.name}“ löschen?", "Das Gerät oder Programm mit diesem Schlüssel verliert sofort den Zugriff.", "Löschen") { app.api.call("DELETE", "users/api-tokens/${t.int("id")}"); load.reload() }
            } }) {
                Icon(if (here) Ic.Smartphone else Ic.KeyRound, null, Modifier.size(22.dp), c.onSurfaceVariant)
                Lines(t.name, (if (here) "Dieses Handy, seit " else "Seit ") + moment(t.str("createdAt"))?.day()?.friendly().orEmpty())
                if (!here) Icon(Ic.Trash, "Löschen", Modifier.size(19.dp), c.error)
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
        app.scope.launch { runCatching { app.api.call("POST", "users/api-tokens", json("name" to name.trim())) as JsonObject }.onSuccess { token = it.str("token"); done() }.onFailure(app.store::fail); busy = false }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        val t = token
        if (t == null) {
            Text("Neuer Schlüssel", style = MaterialTheme.typography.headlineMedium)
            Field(name, { name = it }, "Wofür? Zum Beispiel Home Assistant", keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { go() }))
            PillButton("Erstellen", Modifier.fillMaxWidth(), enabled = name.isNotBlank(), loading = busy) { go() }
        } else {
            Text("Jetzt kopieren", style = MaterialTheme.typography.headlineMedium)
            Text("Mealie zeigt den Schlüssel nur dieses eine Mal.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Group { Text(t, Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.bodySmall, maxLines = 4) }
            PillButton("Kopieren", Modifier.fillMaxWidth(), Ic.Copy) { copyText(ctx, t); app.store.say("Schlüssel kopiert"); tray.close() }
            PillButton("Teilen", Modifier.fillMaxWidth(), Ic.Share, container = MaterialTheme.colorScheme.surfaceContainer, content = MaterialTheme.colorScheme.onSurface) { shareText(ctx, t) }
        }
    }
}
