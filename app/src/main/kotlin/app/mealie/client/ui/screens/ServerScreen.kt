package app.mealie.client.ui.screens

import androidx.annotation.StringRes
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Quantities
import app.mealie.client.data.copyText
import app.mealie.client.data.flag
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.obj
import app.mealie.client.data.plain
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.data.txt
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
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun MaintenanceScreen() {
    val tray = LocalTray.current
    val app = LocalApp.current
    val load =
        rememberLoad("maintenance") {
            json("m" to one("admin/maintenance"), "s" to one("admin/maintenance/storage"))
        }
    LoadPage(stringResource(R.string.clean_title), load) { v ->
        val m = v.obj("m") ?: return@LoadPage
        val s = v.obj("s") ?: return@LoadPage
        item("s") {
            Caption(stringResource(R.string.clean_storage))
            Group {
                val rows =
                    listOf(
                        stringResource(R.string.clean_recipes) to s.str("recipesDirSize"),
                        stringResource(R.string.clean_backups) to s.str("backupsDirSize"),
                        stringResource(R.string.clean_groups) to s.str("groupsDirSize"),
                        stringResource(R.string.clean_avatars) to s.str("userDirSize"),
                        stringResource(R.string.clean_temp) to s.str("tempDirSize"),
                        stringResource(R.string.clean_total) to m.str("dataDirSize"),
                    )
                rows.forEachIndexed { i, (t, x) -> InfoRow(t, x, i < rows.lastIndex) }
            }
        }
        item("c") {
            Caption(stringResource(R.string.clean_heading), Modifier.padding(top = 14.dp))
            Group {
                @Composable
                fun Clean(
                    @StringRes action: Int,
                    sub: String,
                    path: String,
                    @StringRes title: Int,
                    @StringRes text: Int,
                    last: Boolean = false,
                ) {
                    val a = remember { Anchor() }
                    MenuRow(
                        Ic.Eraser,
                        stringResource(action),
                        sub = sub,
                        modifier = Modifier.anchor(a),
                        divider = !last,
                        chevron = true,
                    ) {
                        tray.confirm(a.rect, txt(title), txt(text), txt(R.string.clean_heading)) {
                            app.api.callLong("POST", "admin/maintenance/clean/$path", null)
                            tray.close()
                            app.store.say(R.string.clean_done)
                            load.reload()
                        }
                    }
                }
                Clean(
                    R.string.clean_temp_action,
                    s.str("tempDirSize"),
                    "temp",
                    R.string.clean_temp_title,
                    R.string.clean_temp_text,
                )
                val i = m.int("cleanableImages")
                val d = m.int("cleanableDirs")
                Clean(
                    R.string.clean_images_action,
                    if (i == 0) stringResource(R.string.clean_nothing)
                    else pluralStringResource(R.plurals.clean_images_count, i, i),
                    "images",
                    R.string.clean_images_title,
                    R.string.clean_images_text,
                )
                Clean(
                    R.string.clean_folders_action,
                    if (d == 0) stringResource(R.string.clean_nothing)
                    else pluralStringResource(R.plurals.clean_folders_count, d, d),
                    "recipe-folders",
                    R.string.clean_folders_title,
                    R.string.clean_folders_text,
                    true,
                )
            }
        }
    }
}

@Composable
fun ServerScreen() {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val load =
        rememberLoad("server") {
            json(
                "a" to one("admin/about"),
                "c" to one("admin/about/check"),
                "s" to one("admin/about/statistics"),
            )
        }
    val me by app.store.user.collectAsStateWithLifecycle()
    var mail by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    if (mail == null) me?.email?.let { mail = it }
    LoadPage(
        stringResource(R.string.server_title),
        load,
        actions = {
            if (load.value != null)
                RoundButton(Ic.Copy, stringResource(R.string.server_copy)) {
                    val a = load.value?.obj("a")
                    copyText(
                        ctx,
                        ctx.getString(
                            R.string.server_details,
                            a?.str("version"),
                            a?.str("buildId"),
                            a?.str("dbType"),
                            a?.str("recipeScraperVersion"),
                        ),
                    )
                    app.store.say(R.string.server_copied)
                }
        },
    ) { v ->
        val a = v.obj("a") ?: return@LoadPage
        val k = v.obj("c") ?: return@LoadPage
        val s = v.obj("s") ?: return@LoadPage
        item("check") {
            Caption(stringResource(R.string.server_check))
            Group {
                @Composable
                fun Check(
                    ok: Boolean,
                    good: String,
                    bad: String,
                    how: String? = null,
                    last: Boolean = false,
                ) =
                    InfoRow(if (ok) good else bad, null, !last, if (ok) null else how) {
                        Icon(
                            if (ok) Ic.CircleCheck else Ic.CircleAlert,
                            null,
                            Modifier.size(22.dp),
                            if (ok) c.secondary else c.primary,
                        )
                    }
                val latest = a.str("versionLatest")
                Check(
                    k.flag("isUpToDate"),
                    stringResource(R.string.server_up_to_date),
                    stringResource(R.string.server_update),
                    stringResource(R.string.server_update_text, a.str("version"), latest),
                )
                Check(
                    app.session.baseUrl.orEmpty().startsWith("https"),
                    stringResource(R.string.server_https),
                    stringResource(R.string.server_no_https),
                    stringResource(R.string.server_no_https_text),
                )
                Check(
                    k.flag("baseUrlSet"),
                    stringResource(R.string.server_base_url),
                    stringResource(R.string.server_no_base_url),
                    stringResource(R.string.server_no_base_url_text),
                )
                val oidc = a.str("oidcProviderName").ifEmpty { "OIDC" }
                val more =
                    listOf(
                            Triple(
                                "ldap",
                                txt(R.string.server_ldap_ready),
                                txt(R.string.server_ldap_missing),
                            ),
                            Triple(
                                "oidc",
                                txt(R.string.server_oidc_ready, oidc),
                                txt(R.string.server_oidc_missing, oidc),
                            ),
                            Triple(
                                "reverseProxyAuth",
                                txt(R.string.server_proxy_ready),
                                txt(R.string.server_proxy_missing),
                            ),
                        )
                        .filter { !k.flag(it.first + "Disabled") }
                Check(
                    k.flag("emailReady"),
                    stringResource(R.string.server_mail),
                    stringResource(R.string.server_no_mail),
                    stringResource(R.string.server_no_mail_text),
                    more.isEmpty(),
                )
                more.forEachIndexed { i, (key, good, bad) ->
                    Check(
                        k.flag(key + "Ready"),
                        good.text(),
                        bad.text(),
                        stringResource(R.string.server_check_settings),
                        i == more.lastIndex,
                    )
                }
            }
        }
        if (k.flag("emailReady"))
            item("mail") {
                Caption(stringResource(R.string.server_test_mail), Modifier.padding(top = 14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Group {
                        TextRow(
                            stringResource(R.string.server_mail_to),
                            mail.orEmpty(),
                            { mail = it.trim() },
                            keyboard = KeyboardOptions(keyboardType = KeyboardType.Email),
                        )
                    }
                    PillButton(
                        stringResource(R.string.action_send),
                        Modifier.fillMaxWidth(),
                        Ic.Send,
                        enabled = mail?.contains('@') == true,
                        loading = busy,
                    ) {
                        busy = true
                        app.scope.launch {
                            runCatching {
                                    app.api.callLong("POST", "admin/email", json("email" to mail))
                                        as JsonObject
                                }
                                .onSuccess {
                                    app.store.say(
                                        if (it.flag("success")) txt(R.string.server_mail_arrived)
                                        else
                                            it.strOrNull("error")?.let(::plain)
                                                ?: txt(R.string.server_mail_failed)
                                    )
                                }
                                .onFailure(app.store::fail)
                            busy = false
                        }
                    }
                }
            }
        item("nums") {
            Caption(stringResource(R.string.server_numbers), Modifier.padding(top = 14.dp))
            Group {
                val rows =
                    listOf(
                        stringResource(R.string.server_recipes) to "totalRecipes",
                        stringResource(R.string.server_uncategorized) to "uncategorizedRecipes",
                        stringResource(R.string.server_untagged) to "untaggedRecipes",
                        stringResource(R.string.server_users) to "totalUsers",
                        stringResource(R.string.server_households) to "totalHouseholds",
                        stringResource(R.string.clean_groups) to "totalGroups",
                    )
                rows.forEachIndexed { i, (t, x) ->
                    InfoRow(t, Quantities.number(s.int(x).toDouble(), 0), i < rows.lastIndex)
                }
            }
        }
        item("about") {
            Caption(stringResource(R.string.server_heading), Modifier.padding(top = 14.dp))
            Group {
                val rows =
                    listOf(
                        stringResource(R.string.server_version) to a.str("version"),
                        stringResource(R.string.server_build) to a.str("buildId").take(10),
                        stringResource(R.string.server_database) to a.str("dbType"),
                        stringResource(R.string.server_scraper) to a.str("recipeScraperVersion"),
                        stringResource(R.string.server_signup) to
                            if (a.flag("allowSignup")) stringResource(R.string.server_signup_open)
                            else stringResource(R.string.server_signup_invite),
                        stringResource(R.string.server_token_time) to
                            pluralStringResource(
                                R.plurals.server_token_hours,
                                a.int("tokenTime"),
                                a.int("tokenTime"),
                            ),
                        stringResource(R.string.server_default_group) to a.str("defaultGroup"),
                        stringResource(R.string.server_default_household) to
                            a.str("defaultHousehold"),
                    )
                rows.forEachIndexed { i, (t, x) -> InfoRow(t, x, i < rows.lastIndex) }
            }
        }
    }
}
