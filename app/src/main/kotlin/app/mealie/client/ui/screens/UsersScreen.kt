package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.copyText
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.Waiting
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun UsersScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("users") { all("admin/users").sortedBy { it.str("fullName").ifBlank { it.str("username") }.lowercase() } }
    val dots = remember { Anchor() }
    var q by rememberSaveable { mutableStateOf("") }
    LoadPage("Nutzer", load, actions = {
        RoundButton(Ic.Ellipsis, "Mehr", Modifier.anchor(dots)) {
            tray.open(dots.rect) {
                Column(Modifier.padding(24.dp)) {
                    TrayTitle("Nutzer")
                    MenuRow(Ic.UserPlus, "Mit Link einladen") { tray.open(dots.rect) { InviteTray() } }
                    MenuRow(Ic.Link, "Offene Einladungen") { tray.open(dots.rect) { InvitesTray() } }
                    MenuRow(Ic.Lock, "Gesperrte freigeben", sub = "Wer sein Passwort zu oft falsch eingibt, wird eine Zeit lang gesperrt") {
                        tray.close()
                        app.scope.launch { runCatching { app.api.call("POST", "admin/users/unlock", null, "force" to "true") as JsonObject }.onSuccess { val n = it.int("unlocked"); app.store.say(if (n == 0) "Niemand war gesperrt" else if (n == 1) "Ein Konto freigegeben" else "$n Konten freigegeben") }.onFailure(app.store::fail) }
                    }
                }
            }
        }
        RoundButton(Ic.Plus, "Neuer Nutzer") { nav.go(Route.Panel(Sub.User)) }
    }) { all ->
        if (all.size > 9) item("q") { Field(q, { q = it }, "Suchen", Modifier.padding(bottom = 12.dp), Ic.Search) }
        val l = all.filter { q.isBlank() || listOf("fullName", "username", "email", "household").any { k -> it.str(k).contains(q.trim(), true) } }
        itemsIndexed(l, key = { _, u -> u.id }) { i, u ->
            val title = u.str("fullName").ifBlank { u.str("username") }
            GroupLine(i == 0, i == l.lastIndex, Modifier, { nav.go(Route.Panel(Sub.User, u.id)) }) {
                Avatar(u.id, title, 42.dp, version = u.str("cacheKey"))
                Lines(title + if (u.id == me?.id) " (du)" else "", listOfNotNull(u.str("household"), if (u.flag("admin")) "Admin" else null).joinToString(" · "))
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun InvitesTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var list by remember { mutableStateOf<List<JsonObject>?>(null) }
    var homes by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    LaunchedEffect(Unit) { runCatching { homes = app.api.all("admin/households"); list = app.api.all("households/invitations").filter { it.int("usesLeft") > 0 } }.onFailure { tray.close(); app.store.fail(it) } }
    Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
        Text("Offene Einladungen", style = MaterialTheme.typography.headlineMedium)
        val l = list
        if (l == null) Waiting() else if (l.isEmpty()) Hint("Gerade ist keine Einladung offen.")
        else Group {
            l.forEachIndexed { i, t ->
                val n = t.int("usesLeft")
                MenuRow(Ic.Link, homes.firstOrNull { it.id == t.str("householdId") }?.name ?: "Einladung", sub = if (n == 1) "Noch für eine Person" else "Noch für $n Personen", divider = i < l.lastIndex, trailing = { Icon(Ic.Copy, "Link kopieren", Modifier.size(18.dp), c.outline) }) {
                    copyText(ctx, app.session.baseUrl.orEmpty().trimEnd('/') + "/register?token=${t.str("token")}"); app.store.say("Link kopiert")
                }
            }
        }
    }
}

/** Einen Nutzer anlegen oder bearbeiten. Ohne [id] entsteht ein neuer. */
@Composable
fun UserScreen(id: String?) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("user-${id ?: "new"}") {
        json("u" to (id?.let { one("admin/users/$it") } ?: json("username" to "", "fullName" to "", "email" to "", "password" to "", "admin" to false, "authMethod" to "Mealie")), "h" to all("admin/households"))
    }
    var base by remember { mutableStateOf<JsonObject?>(null) }
    var d by remember { mutableStateOf<JsonObject?>(null) }
    if (d == null) load.value?.obj("u")?.let { d = it; base = it }
    var busy by remember { mutableStateOf(false) }
    val v = d
    val dirty = v != null && v != base
    val self = id != null && id == me?.id
    fun leave() { if (dirty) tray.confirm(null, "Änderungen verwerfen?", null, "Verwerfen") { nav.back() } else nav.back() }
    androidx.activity.compose.BackHandler(dirty && !tray.isOpen) { leave() }
    val ok = v != null && v.str("username").isNotBlank() && v.str("fullName").isNotBlank() && '@' in v.str("email") && v.str("household").isNotEmpty() && (id != null || v.str("password").length >= 8)
    val title = if (id == null) "Neuer Nutzer" else base?.let { it.str("fullName").ifBlank { it.str("username") } } ?: "Nutzer"
    LoadPage(title, load, onBack = { leave() }, actions = {
        SaveButton(dirty, busy, if (id == null) "Anlegen" else "Sichern", ok) {
            busy = true
            app.scope.launch {
                runCatching { if (id == null) app.api.call("POST", "admin/users", v!!) else app.api.call("PUT", "admin/users/$id", v!!) }
                    .onSuccess { base = v; if (self) app.store.refreshProfile(); app.store.say(if (id == null) "Nutzer angelegt" else "Gesichert"); nav.back() }.onFailure(app.store::fail)
                busy = false
            }
        }
    }) { all ->
        if (v == null) return@LoadPage
        item("fields") {
            Group {
                TextRow("Name", v.str("fullName"), { d = v.with("fullName" to it) }, divider = true, keyboard = KeyboardOptions(KeyboardCapitalization.Words))
                TextRow("Benutzername", v.str("username"), { d = v.with("username" to it.filterNot(Char::isWhitespace)) }, divider = true, keyboard = KeyboardOptions(autoCorrectEnabled = false))
                TextRow("E-Mail", v.str("email"), { d = v.with("email" to it.trim()) }, divider = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
                if (id == null) TextRow("Passwort", v.str("password"), { d = v.with("password" to it) }, hint = "Mindestens 8 Zeichen", divider = true, visual = PasswordVisualTransformation(), keyboard = KeyboardOptions(keyboardType = KeyboardType.Password))
                val a = remember { Anchor() }
                MenuRow(null, "Haushalt", value = v.str("household").ifEmpty { "Wählen" }, modifier = Modifier.anchor(a), divider = id != null, chevron = true) {
                    tray.open(a.rect) { Choose("Haushalt", all.list("h"), { it.name == d?.str("household") && it.str("group") == d?.str("group") }, { it.name }, { it.str("group") }) { h -> if (h != null) d = d?.with("household" to h.name, "householdId" to h.id, "householdSlug" to h.str("slug"), "group" to h.str("group"), "groupId" to h.str("groupId")); tray.close() } }
                }
                if (id != null) {
                    val m = remember { Anchor() }
                    MenuRow(null, "Anmeldung über", value = v.str("authMethod").ifEmpty { "Mealie" }, modifier = Modifier.anchor(m), chevron = true) {
                        tray.open(m.rect) { Choose("Anmeldung über", listOf("Mealie", "LDAP", "OIDC", "Proxy"), { it == d?.str("authMethod") }, { it }) { x -> if (x != null) d = d?.with("authMethod" to x); tray.close() } }
                    }
                }
            }
        }
        item("rights") {
            Caption("Rechte", Modifier.padding(top = 14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Group { SwitchRow("Admin", v.flag("admin"), sub = if (self) "Dir selbst kannst du das nicht nehmen" else "Darf alles, auch Nutzer und Sicherungen verwalten", enabled = !self) { d = v.with("admin" to it) } }
                RightsSwitches(v, !v.flag("admin")) { k, on -> d = v.with(k to on) }
            }
        }
        if (id != null) item("more") {
            Caption("Konto", Modifier.padding(top = 14.dp))
            Group {
                val a = remember { Anchor() }; val b = remember { Anchor() }
                if (v.str("authMethod").ifEmpty { "Mealie" } == "Mealie") MenuRow(Ic.KeyRound, "Passwort zurücksetzen", modifier = Modifier.anchor(a), sub = "Erstellt einen Link, mit dem ein neues Passwort gewählt wird", divider = !self) {
                    app.scope.launch {
                        runCatching { (app.api.call("POST", "admin/users/password-reset-token", json("email" to base?.str("email"))) as JsonObject).str("token") }.onSuccess { t ->
                            val link = app.session.baseUrl.orEmpty().trimEnd('/') + "/reset-password/?token=$t"
                            tray.open(a.rect) {
                                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                                    Text("Link zum Zurücksetzen", style = MaterialTheme.typography.headlineMedium)
                                    Text("Schicke ihn nur an ${base?.str("fullName")}. Wer ihn hat, kann ein neues Passwort wählen, im Browser oder in Pomealo.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                                    PillButton("Link teilen", Modifier.fillMaxWidth(), Ic.Share) { shareText(ctx, link) }
                                    PillButton("Link kopieren", Modifier.fillMaxWidth(), Ic.Copy, container = c.surfaceContainer, content = c.onSurface) { copyText(ctx, link); app.store.say("Link kopiert") }
                                }
                            }
                        }.onFailure(app.store::fail)
                    }
                }
                if (!self) MenuRow(Ic.Trash, "Konto löschen", c.error, modifier = Modifier.anchor(b)) {
                    tray.confirm(b.rect, "Konto von ${base?.str("fullName")} löschen?", "Die Rezepte gehen an jemand anderen in der Gruppe über. Einkaufslisten, Planeinträge und Kommentare dieser Person werden mit gelöscht.", "Löschen") { app.api.call("DELETE", "admin/users/$id"); tray.close(); nav.back() }
                }
            }
        }
    }
}
