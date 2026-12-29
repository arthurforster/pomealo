package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.copyText
import app.mealie.client.data.flag
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.InfoRow
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun MaintenanceScreen() {
    val tray = LocalTray.current
    val app = LocalApp.current
    val load = rememberLoad("maintenance") { json("m" to one("admin/maintenance"), "s" to one("admin/maintenance/storage")) }
    LoadPage("Wartung", load) { v ->
        val m = v.obj("m") ?: return@LoadPage; val s = v.obj("s") ?: return@LoadPage
        item("s") {
            Caption("Speicher")
            Group {
                val rows = listOf("Rezepte und Bilder" to s.str("recipesDirSize"), "Sicherungen" to s.str("backupsDirSize"), "Gruppen" to s.str("groupsDirSize"), "Profilbilder" to s.str("userDirSize"), "Zwischenspeicher" to s.str("tempDirSize"), "Zusammen" to m.str("dataDirSize"))
                rows.forEachIndexed { i, (t, x) -> InfoRow(t, x, i < rows.lastIndex) }
            }
        }
        item("c") {
            Caption("Aufräumen", Modifier.padding(top = 14.dp))
            Group {
                @Composable fun Clean(title: String, sub: String, path: String, text: String, last: Boolean = false) {
                    val a = remember { Anchor() }
                    MenuRow(Ic.Eraser, title, sub = sub, modifier = Modifier.anchor(a), divider = !last, chevron = true) {
                        tray.confirm(a.rect, "$title?", text, "Aufräumen") { app.api.callLong("POST", "admin/maintenance/clean/$path", null); tray.close(); app.store.say("Aufgeräumt"); load.reload() }
                    }
                }
                Clean("Zwischenspeicher leeren", s.str("tempDirSize"), "temp", "Mealie löscht Dateien, die von Importen und Exporten übrig sind. Rezepte bleiben unberührt.")
                val i = m.int("cleanableImages"); val d = m.int("cleanableDirs")
                Clean("Alte Bilder löschen", if (i == 0) "Nichts zu tun" else if (i == 1) "1 Bild" else "$i Bilder", "images", "Mealie löscht Bilder in alten Formaten. Die Fotos, die du bei Rezepten siehst, bleiben.")
                Clean("Verwaiste Ordner löschen", if (d == 0) "Nichts zu tun" else if (d == 1) "1 Ordner" else "$d Ordner", "recipe-folders", "Mealie löscht Ordner, zu denen es kein Rezept mehr gibt.", true)
            }
        }
    }
}

@Composable
fun ServerScreen() {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("server") { json("a" to one("admin/about"), "c" to one("admin/about/check"), "s" to one("admin/about/statistics")) }
    val me by app.store.user.collectAsStateWithLifecycle()
    var mail by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    if (mail == null) me?.email?.let { mail = it }
    LoadPage("Zustand", load, actions = {
        if (load.value != null) RoundButton(Ic.Copy, "Angaben kopieren") {
            val a = load.value?.obj("a"); copyText(ctx, "Mealie ${a?.str("version")} (${a?.str("buildId")}), Datenbank ${a?.str("dbType")}, Scraper ${a?.str("recipeScraperVersion")}"); app.store.say("Angaben kopiert")
        }
    }) { v ->
        val a = v.obj("a") ?: return@LoadPage; val k = v.obj("c") ?: return@LoadPage; val s = v.obj("s") ?: return@LoadPage
        item("check") {
            Caption("Prüfung")
            Group {
                @Composable fun Check(ok: Boolean, good: String, bad: String, how: String? = null, last: Boolean = false) =
                    InfoRow(if (ok) good else bad, null, !last, if (ok) null else how) { Icon(if (ok) Ic.CircleCheck else Ic.CircleAlert, null, Modifier.size(22.dp), if (ok) c.secondary else c.primary) }
                val latest = a.str("versionLatest")
                Check(k.flag("isUpToDate"), "Mealie ist aktuell", "Es gibt eine neue Version", "Du hast ${a.str("version")}, neu ist $latest. Aktualisieren geht nur auf dem Server selbst.")
                Check(app.session.baseUrl.orEmpty().startsWith("https"), "Die Verbindung ist verschlüsselt", "Die Verbindung ist nicht verschlüsselt", "Im Heimnetz ist das in Ordnung. Von unterwegs besser nur mit https.")
                Check(k.flag("baseUrlSet"), "Die Adresse ist hinterlegt", "Die Adresse fehlt", "Setze BASE_URL in den Einstellungen des Servers, sonst zeigen Links in Mails und Benachrichtigungen ins Leere.")
                val more = listOf("ldap" to "LDAP", "oidc" to "Anmeldung über ${a.str("oidcProviderName").ifEmpty { "OIDC" }}", "reverseProxyAuth" to "Anmeldung über Proxy").filter { !k.flag(it.first + "Disabled") }
                Check(k.flag("emailReady"), "E-Mail ist eingerichtet", "E-Mail ist nicht eingerichtet", "Ohne die SMTP-Angaben auf dem Server kann Mealie keine Einladungen und Passwort-Links verschicken.", more.isEmpty())
                more.forEachIndexed { i, (key, t) -> Check(k.flag(key + "Ready"), "$t ist bereit", "$t ist unvollständig", "Prüfe die Einstellungen auf dem Server.", i == more.lastIndex) }
            }
        }
        if (k.flag("emailReady")) item("mail") {
            Caption("Probe-Mail", Modifier.padding(top = 14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Group { TextRow("An", mail.orEmpty(), { mail = it.trim() }, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email)) }
                PillButton("Senden", Modifier.fillMaxWidth(), Ic.Send, enabled = mail?.contains('@') == true, loading = busy) {
                    busy = true
                    app.scope.launch {
                        runCatching { app.api.callLong("POST", "admin/email", json("email" to mail)) as JsonObject }.onSuccess { app.store.say(if (it.flag("success")) "Ist angekommen, schau ins Postfach" else it.strOrNull("error") ?: "Das hat nicht geklappt. Prüfe die SMTP-Angaben auf dem Server.") }.onFailure(app.store::fail)
                        busy = false
                    }
                }
            }
        }
        item("nums") {
            Caption("In Zahlen", Modifier.padding(top = 14.dp))
            Group {
                val rows = listOf("Rezepte" to "totalRecipes", "Ohne Kategorie" to "uncategorizedRecipes", "Ohne Tags" to "untaggedRecipes", "Nutzer" to "totalUsers", "Haushalte" to "totalHouseholds", "Gruppen" to "totalGroups")
                rows.forEachIndexed { i, (t, x) -> InfoRow(t, "${s.int(x)}", i < rows.lastIndex) }
            }
        }
        item("about") {
            Caption("Server", Modifier.padding(top = 14.dp))
            Group {
                val rows = listOf("Version" to a.str("version"), "Build" to a.str("buildId").take(10), "Datenbank" to a.str("dbType"), "Rezept-Scraper" to a.str("recipeScraperVersion"), "Registrierung" to if (a.flag("allowSignup")) "Offen für alle" else "Nur mit Einladung", "Anmeldung gilt" to "${a.int("tokenTime")} Stunden", "Standardgruppe" to a.str("defaultGroup"), "Standardhaushalt" to a.str("defaultHousehold"))
                rows.forEachIndexed { i, (t, x) -> InfoRow(t, x, i < rows.lastIndex) }
            }
        }
    }
}
