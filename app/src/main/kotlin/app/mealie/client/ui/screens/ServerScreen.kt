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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Quantities
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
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
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.InfoRow
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

@Composable
fun ServerScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    val load =
        rememberLoad("server") {
            json(
                "about" to one("admin/about"),
                "check" to one("admin/about/check"),
                "statistics" to one("admin/about/statistics"),
            )
        }
    // Up here, so that the address survives scrolling.
    val me by app.store.user.collectAsStateWithLifecycle()
    var mail by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    if (mail == null) me?.email?.let { mail = it }
    fun sendTestMail() =
        app.scope.launchBusy({ sending = it }) {
            attempt {
                    app.api.callLong("POST", "admin/email", json("email" to mail)) as JsonObject
                }
                .onSuccess { app.store.say(mailResult(it)) }
                .onFailure(app.store::fail)
        }
    LoadPage(
        stringResource(R.string.server_title),
        load,
        actions = {
            if (load.value != null)
                RoundButton(Ic.Copy, stringResource(R.string.server_copy)) {
                    val about = load.value?.obj("about")
                    val details =
                        context.getString(
                            R.string.server_details,
                            about?.str("version"),
                            about?.str("buildId"),
                            about?.str("dbType"),
                            about?.str("recipeScraperVersion"),
                        )
                    copyText(context, details)
                    app.store.say(R.string.server_copied)
                }
        },
    ) { loaded ->
        val about = loaded.obj("about") ?: return@LoadPage
        val check = loaded.obj("check") ?: return@LoadPage
        val statistics = loaded.obj("statistics") ?: return@LoadPage
        item("check") {
            Caption(stringResource(R.string.server_check))
            Group { Checks(about, check) }
        }
        if (check.flag("emailReady"))
            item("mail") { TestMail(mail.orEmpty(), { mail = it }, sending, ::sendTestMail) }
        item("nums") { Numbers(statistics) }
        item("about") { About(about) }
    }
}

private fun mailResult(answer: JsonObject): Txt =
    if (answer.flag("success")) txt(R.string.server_mail_arrived)
    else answer.strOrNull("error")?.let(::plain) ?: txt(R.string.server_mail_failed)

/** Everything that should be set up on a server, and what to do where it is not. */
@Composable
private fun Checks(about: JsonObject, check: JsonObject) {
    val app = LocalApp.current
    Check(
        check.flag("isUpToDate"),
        stringResource(R.string.server_up_to_date),
        stringResource(R.string.server_update),
        stringResource(
            R.string.server_update_text,
            about.str("version"),
            about.str("versionLatest"),
        ),
    )
    Check(
        app.session.baseUrl.orEmpty().startsWith("https"),
        stringResource(R.string.server_https),
        stringResource(R.string.server_no_https),
        stringResource(R.string.server_no_https_text),
    )
    Check(
        check.flag("baseUrlSet"),
        stringResource(R.string.server_base_url),
        stringResource(R.string.server_no_base_url),
        stringResource(R.string.server_no_base_url_text),
    )
    val signIns = signInChecks(about).filter { !check.flag("${it.key}Disabled") }
    Check(
        check.flag("emailReady"),
        stringResource(R.string.server_mail),
        stringResource(R.string.server_no_mail),
        stringResource(R.string.server_no_mail_text),
        last = signIns.isEmpty(),
    )
    signIns.forEachIndexed { i, signIn ->
        Check(
            check.flag("${signIn.key}Ready"),
            signIn.ready.text(),
            signIn.missing.text(),
            stringResource(R.string.server_check_settings),
            last = i == signIns.lastIndex,
        )
    }
}

/** A way to sign in besides Mealie's own passwords. */
private class SignInCheck(val key: String, val ready: Txt, val missing: Txt)

private fun signInChecks(about: JsonObject): List<SignInCheck> {
    val provider = about.str("oidcProviderName").ifEmpty { "OIDC" }
    return listOf(
        SignInCheck("ldap", txt(R.string.server_ldap_ready), txt(R.string.server_ldap_missing)),
        SignInCheck(
            "oidc",
            txt(R.string.server_oidc_ready, provider),
            txt(R.string.server_oidc_missing, provider),
        ),
        SignInCheck(
            "reverseProxyAuth",
            txt(R.string.server_proxy_ready),
            txt(R.string.server_proxy_missing),
        ),
    )
}

/** Says [good] or, with [help] below it, [bad]. */
@Composable
private fun Check(ok: Boolean, good: String, bad: String, help: String, last: Boolean = false) {
    val c = MaterialTheme.colorScheme
    InfoRow(if (ok) good else bad, null, !last, help.takeIf { !ok }) {
        Icon(
            if (ok) Ic.CircleCheck else Ic.CircleAlert,
            null,
            Modifier.size(22.dp),
            if (ok) c.secondary else c.primary,
        )
    }
}

@Composable
private fun TestMail(to: String, onChange: (String) -> Unit, sending: Boolean, send: () -> Unit) {
    Caption(stringResource(R.string.server_test_mail), Modifier.padding(top = 14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Group {
            TextRow(
                stringResource(R.string.server_mail_to),
                to,
                { onChange(it.trim()) },
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
        }
        PillButton(
            stringResource(R.string.action_send),
            Modifier.fillMaxWidth(),
            Ic.Send,
            enabled = '@' in to,
            loading = sending,
            onClick = send,
        )
    }
}

@Composable
private fun Numbers(statistics: JsonObject) {
    fun count(key: String) = Quantities.number(statistics.int(key).toDouble(), 0)
    Caption(stringResource(R.string.server_numbers), Modifier.padding(top = 14.dp))
    Group {
        Rows(
            R.string.server_recipes to count("totalRecipes"),
            R.string.server_uncategorized to count("uncategorizedRecipes"),
            R.string.server_untagged to count("untaggedRecipes"),
            R.string.server_users to count("totalUsers"),
            R.string.server_households to count("totalHouseholds"),
            R.string.clean_groups to count("totalGroups"),
        )
    }
}

@Composable
private fun About(about: JsonObject) {
    val signUp =
        if (about.flag("allowSignup")) R.string.server_signup_open
        else R.string.server_signup_invite
    val hours = about.int("tokenTime")
    Caption(stringResource(R.string.server_heading), Modifier.padding(top = 14.dp))
    Group {
        Rows(
            R.string.server_version to about.str("version"),
            R.string.server_build to about.str("buildId").take(10),
            R.string.server_database to about.str("dbType"),
            R.string.server_scraper to about.str("recipeScraperVersion"),
            R.string.server_signup to stringResource(signUp),
            R.string.server_token_time to
                pluralStringResource(R.plurals.server_token_hours, hours, hours),
            R.string.server_default_group to about.str("defaultGroup"),
            R.string.server_default_household to about.str("defaultHousehold"),
        )
    }
}
