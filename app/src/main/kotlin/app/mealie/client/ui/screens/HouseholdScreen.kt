package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.Feature
import app.mealie.client.data.copyText
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.shareText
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
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.InfoRow
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.theme.Ic
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private val Rights = listOf(
    Triple("canOrganize", "Ordnen", "Kategorien, Tags, Lebensmittel und Einheiten ändern"),
    Triple("canInvite", "Einladen", "Neue Leute in den Haushalt holen"),
    Triple("canManageHousehold", "Haushalt verwalten", "Einstellungen, Benachrichtigungen und Webhooks"),
    Triple("canManage", "Gruppe verwalten", "Rechte der Mitglieder und KI-Anbieter"),
)

/** Die vier Rechte als Schalter. */
@Composable
internal fun RightsSwitches(u: JsonObject, enabled: Boolean, onChange: (String, Boolean) -> Unit) = Group {
    Rights.forEachIndexed { i, (k, t, s) -> SwitchRow(t, u.flag(k) || u.flag("admin"), sub = s, divider = i < Rights.lastIndex, enabled = enabled) { onChange(k, it) } }
}

@Composable
fun MembersScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("members") { all("households/members") }
    val plus = remember { Anchor() }
    LoadPage("Mitglieder", load, actions = { if (me?.canInvite == true) RoundButton(Ic.UserPlus, "Einladen", Modifier.anchor(plus)) { tray.open(plus.rect) { InviteTray() } } }) { l ->
        itemsIndexed(l, key = { _, u -> u.id }) { i, u ->
            val a = remember { Anchor() }
            val title = u.str("fullName").ifBlank { u.str("username") }
            GroupLine(i == 0, i == l.lastIndex, Modifier.anchor(a), { tray.open(a.rect) { MemberTray(u) { n -> load.show(load.value.orEmpty().map { if (it.id == n.id) n else it }) } } }) {
                Avatar(u.id, title, 42.dp, version = u.str("cacheKey"))
                Lines(title + if (u.id == me?.id) " (du)" else "", if (u.flag("admin")) "Darf alles" else Rights.filter { u.flag(it.first) }.joinToString(", ") { it.second }.ifEmpty { "Kocht mit" })
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun MemberTray(start: JsonObject, onChange: (JsonObject) -> Unit) {
    val app = LocalApp.current
    val me by app.store.user.collectAsStateWithLifecycle()
    var u by remember { mutableStateOf(start) }
    val title = u.str("fullName").ifBlank { u.str("username") }
    val self = u.id == me?.id
    val can = me?.canManage == true && !self && !u.flag("admin")
    Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(u.id, title, 52.dp, version = u.str("cacheKey"))
            Lines(title, u.str("email"))
        }
        RightsSwitches(u, can) { k, on ->
            val old = u; u = u.with(k to on); val n = u; onChange(n)
            app.scope.launch {
                runCatching { app.api.call("PUT", "households/permissions", json("userId" to n.id, "canInvite" to n.flag("canInvite"), "canManage" to n.flag("canManage"), "canManageHousehold" to n.flag("canManageHousehold"), "canOrganize" to n.flag("canOrganize"))) }
                    .onFailure { u = old; onChange(old); app.store.fail(it) }
            }
        }
        if (!can) Hint(if (self) "Deine eigenen Rechte kann nur jemand anderes ändern." else if (u.flag("admin")) "Admins dürfen immer alles." else "Rechte ändern darf, wer die Gruppe verwaltet.")
    }
}

/** Einladung als Link: verschicken, kopieren oder von Mealie mailen lassen. Admins wählen auch den Haushalt. */
@Composable
internal fun InviteTray(household: JsonObject? = null) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val me by app.store.user.collectAsStateWithLifecycle()
    var uses by remember { mutableIntStateOf(1) }
    var home by remember { mutableStateOf(household) }
    var homes by remember { mutableStateOf<List<JsonObject>?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var token by remember { mutableStateOf<String?>(null) }
    var mail by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    if (me?.admin == true) LaunchedEffect(Unit) { runCatching { app.api.all("admin/households") }.onSuccess { homes = it; if (home == null) home = it.firstOrNull { h -> h.id == me?.householdId } } }
    val link = app.session.baseUrl.orEmpty().trimEnd('/') + "/register?token=$token"
    fun send() {
        if (busy || '@' !in mail) return
        busy = true
        app.scope.launch {
            runCatching { app.api.call("POST", "households/invitations/email", json("email" to mail.trim(), "token" to token)) as JsonObject }
                .onSuccess { if (it.flag("success")) { tray.close(); app.store.say("Einladung verschickt") } else app.store.say("Mealie kann keine E-Mails verschicken. Teile den Link selbst.") }.onFailure(app.store::fail)
            busy = false
        }
    }
    TrayPages(page, { it }) { p ->
        when (p) {
            1 -> Choose("Haushalt", homes, { it.id == home?.id }, { it.name }, { it.str("group") }, onBack = { page = 0 }) { home = it ?: home; page = 0 }
            else -> Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                if (token == null) {
                    Text("Einladen", style = MaterialTheme.typography.headlineMedium)
                    Group {
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            Lines("Gilt für", if (uses == 1) "eine Person" else "$uses Personen")
                            RoundButton(Ic.Minus, "Weniger", size = 38.dp) { if (uses > 1) uses-- }
                            MorphText("$uses", style = MaterialTheme.typography.titleLarge)
                            RoundButton(Ic.Plus, "Mehr", size = 38.dp) { if (uses < 50) uses++ }
                        }
                        if ((homes?.size ?: 0) > 1) MenuRow(null, "Haushalt", value = home?.name, chevron = true) { page = 1 }
                    }
                    PillButton("Link erstellen", Modifier.fillMaxWidth(), Ic.Link, loading = busy) {
                        busy = true
                        val h = home
                        val body = if (me?.admin == true && h != null) json("uses" to uses, "groupId" to h.str("groupId"), "householdId" to h.id) else json("uses" to uses)
                        app.scope.launch { runCatching { app.api.call("POST", "households/invitations", body) as JsonObject }.onSuccess { token = it.str("token") }.onFailure(app.store::fail); busy = false }
                    }
                } else {
                    Text("Deine Einladung", style = MaterialTheme.typography.headlineMedium)
                    Text("Wer den Link öffnet, legt sich ein Konto an und kocht gleich mit. In Pomealo kann man ihn auch bei der Adresse einfügen.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PillButton("Link teilen", Modifier.fillMaxWidth(), Ic.Share) { shareText(ctx, link) }
                    PillButton("Link kopieren", Modifier.fillMaxWidth(), Ic.Copy, container = MaterialTheme.colorScheme.surfaceContainer, content = MaterialTheme.colorScheme.onSurface) { copyText(ctx, link); app.store.say("Link kopiert") }
                    Field(mail, { mail = it }, "Oder per E-Mail an …", icon = Ic.Mail, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send), actions = KeyboardActions(onSend = { send() }),
                        trailing = if ('@' !in mail) null else { { Icon(Ic.Send, "Senden", pressIcon { send() }.size(20.dp), MaterialTheme.colorScheme.primary) } })
                }
            }
        }
    }
}

private fun weekday(i: Int) = DayOfWeek.of(if (i == 0) 7 else i).getDisplayName(TextStyle.FULL, Locale.GERMAN)

/** Schalter für Haushalt oder Gruppe; jede Änderung gilt sofort. */
@Composable
internal fun HouseholdSwitches(p: JsonObject, change: (Pair<String, Any?>) -> Unit) {
    val tray = LocalTray.current
    Column {
        Caption("Woche")
        Group {
            val a = remember { Anchor() }
            MenuRow(null, "Beginnt am", value = weekday(p.int("firstDayOfWeek").coerceIn(0, 6)), modifier = Modifier.anchor(a), chevron = true) {
                tray.open(a.rect) { Choose("Die Woche beginnt am", listOf(1, 2, 3, 4, 5, 6, 0), { it == p.int("firstDayOfWeek") }, ::weekday) { if (it != null) change("firstDayOfWeek" to it); tray.close() } }
            }
        }
        Caption("Sichtbarkeit", Modifier.padding(top = 14.dp))
        Group {
            SwitchRow("Privater Haushalt", p.flag("privateHousehold"), sub = "Ohne Anmeldung ist nichts zu sehen. Links zum Teilen gehen trotzdem.", divider = true) { change("privateHousehold" to it) }
            SwitchRow("Rezepte vor anderen schützen", p.flag("lockRecipeEditsFromOtherHouseholds"), sub = "Andere Haushalte können eure Rezepte ansehen, aber nicht ändern", divider = true) { change("lockRecipeEditsFromOtherHouseholds" to it) }
            if ("showAnnouncements" in p) SwitchRow("Neuigkeiten von Mealie", p.flag("showAnnouncements"), sub = "Hinweise zu neuen Versionen im Browser") { change("showAnnouncements" to it) }
        }
        Caption("Neue Rezepte sind von Anfang an", Modifier.padding(top = 14.dp))
        Group {
            SwitchRow("Öffentlich", p.flag("recipePublic"), divider = true) { change("recipePublic" to it) }
            SwitchRow("Mit Nährwerten", p.flag("recipeShowNutrition"), divider = true) { change("recipeShowNutrition" to it) }
            SwitchRow("Mit Anhängen", p.flag("recipeShowAssets"), divider = true) { change("recipeShowAssets" to it) }
            SwitchRow("Im Querformat", p.flag("recipeLandscapeView"), sub = "Nur für die Ansicht im Browser", divider = true) { change("recipeLandscapeView" to it) }
            SwitchRow("Ohne Kommentare", p.flag("recipeDisableComments")) { change("recipeDisableComments" to it) }
        }
    }
}

@Composable
fun HouseholdScreen() {
    val app = LocalApp.current
    val load = rememberLoad("home-prefs") { one("households/preferences") }
    LoadPage("Haushalt", load) { p ->
        item {
            HouseholdSwitches(p) { ch ->
                val n = p.with(ch)
                load.change(n) {
                    app.api.call("PUT", "households/preferences", n)
                    if (ch.first == "firstDayOfWeek") { app.session.weekStart = ch.second as Int; app.session.weekChosen = true; app.store.touchPlan() }
                    app.store.refreshProfile()
                }
            }
        }
    }
}

@Composable
fun GroupPrefsScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val load = rememberLoad("group-prefs") { json("p" to one("groups/preferences"), "s" to one("groups/storage")) }
    LoadPage("Gruppe", load) { v ->
        val p = v.obj("p") ?: return@LoadPage
        fun set(ch: Pair<String, Any?>) { val n = p.with(ch); load.change(v.with("p" to n)) { app.api.call("PUT", "groups/preferences", n) } }
        item("h") { Hint("Eine Gruppe verbindet mehrere Haushalte. Sie teilen sich Rezepte, Kategorien und Lebensmittel.", Modifier.padding(bottom = 14.dp)) }
        item("p") {
            Group {
                SwitchRow("Private Gruppe", p.flag("privateGroup"), sub = "Nichts ist ohne Anmeldung zu sehen, auch keine öffentlichen Rezepte", divider = true) { set("privateGroup" to it) }
                if ("showAnnouncements" in p) SwitchRow("Neuigkeiten von Mealie", p.flag("showAnnouncements"), sub = "Hinweise zu neuen Versionen im Browser") { set("showAnnouncements" to it) }
            }
        }
        item("s") {
            val s = v.obj("s")
            Caption("Speicher und KI", Modifier.padding(top = 14.dp))
            Group {
                InfoRow("Belegter Speicher", s?.str("usedStorageStr"), app.session.server supports Feature.AiProviders)
                if (app.session.server supports Feature.AiProviders) MenuRow(Ic.Sparkles, "KI-Anbieter", divider = app.session.server supports Feature.AiPrompts, chevron = true) { nav.go(Route.Ai) }
                if (app.session.server supports Feature.AiPrompts) MenuRow(Ic.ScrollText, "KI-Anweisungen", sub = "Was Mealie der KI bei jeder Aufgabe sagt", chevron = true) { nav.go(Route.Panel(Sub.Prompts)) }
            }
        }
    }
}
