package app.mealie.client.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.AppInfo
import app.mealie.client.data.Feature
import app.mealie.client.data.HomeNetwork
import app.mealie.client.data.HomeNetworkDenied
import app.mealie.client.data.Language
import app.mealie.client.data.ServerTooOld
import app.mealie.client.data.ServerVersion
import app.mealie.client.data.StaySignedIn
import app.mealie.client.data.TellingException
import app.mealie.client.data.Txt
import app.mealie.client.data.json
import app.mealie.client.data.readable
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.art.FloatingFruit
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.rememberHomeAccess
import app.mealie.client.ui.theme.Ic
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.launch

/** Anmeldung über den Identitätsanbieter (OIDC mit PKCE) im System-Browser, Mealie 3.23+. */
object Oidc {
    const val SCHEME = "mealieapp"
    private const val REDIRECT = "$SCHEME://oauth"
    private val rnd = SecureRandom()

    private fun token() = b64(ByteArray(48).also(rnd::nextBytes))

    private fun b64(b: ByteArray) =
        Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    suspend fun authUrl(app: MealieApp, base: String): Uri {
        val c = app.api.oidcConfig(base)
        val state = token()
        val verifier = token()
        val nonce = token()
        app.session.pendingOidc = listOf(base, state, verifier, nonce).joinToString("\n")
        return Uri.parse(c.endpoint)
            .buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", c.client)
            .appendQueryParameter("redirect_uri", REDIRECT)
            .appendQueryParameter("scope", c.scope)
            .appendQueryParameter("state", state)
            .appendQueryParameter("nonce", nonce)
            .appendQueryParameter(
                "code_challenge",
                b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray())),
            )
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
    }

    fun finish(app: MealieApp, uri: Uri) {
        val (base, state, verifier, nonce) =
            app.session.pendingOidc?.split("\n")?.takeIf { it.size == 4 } ?: return
        app.session.pendingOidc = null
        val code = uri.getQueryParameter("code")
        if (code == null || uri.getQueryParameter("state") != state) {
            app.store.say(R.string.login_canceled)
            return
        }
        app.scope.launch {
            runCatching {
                    app.finishLogin(base, app.api.oidcToken(base, code, verifier, REDIRECT, nonce))
                }
                .onFailure { app.store.fail(it) }
        }
    }
}

/** Tauscht den kurzlebigen Login gegen einen langlebigen Geräte-Token. */
suspend fun MealieApp.finishLogin(base: String, token: String) {
    api.self(base, token)
    val device = runCatching {
        api.createLongLivedToken(base, token, StaySignedIn.deviceName())
    }.getOrNull()
    session.signIn(base, device?.token ?: token, device?.id)
}

/**
 * Findet die Adresse selbst heraus, mit oder ohne Protokoll davor. https hat immer Vorrang; http
 * kommt nur dran, wenn es dort kein https gibt. Wer ausdrücklich https:// eingibt, landet nie auf
 * einer unverschlüsselten Verbindung.
 */
private suspend fun MealieApp.connect(input: String): Pair<String, AppInfo> {
    val t = input.filterNot(Char::isWhitespace).trimEnd('/').removeSuffix("/api")
    val host = t.replaceFirst(Regex("^https?://", RegexOption.IGNORE_CASE), "")
    val options =
        if (t.startsWith("https://", true)) listOf("https://$host")
        else listOf("https://$host", "http://$host")
    var err: Throwable? = null
    for (o in options) try {
        return o to api.probe(o)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        if (err == null) err = e
    }
    throw err!!
}

/**
 * Was nach der Adresse kommt. Einladungen und Links zum Zurücksetzen führen direkt zur passenden
 * Seite.
 */
internal enum class Step {
    Address,
    SignIn,
    Register,
    Forgot,
    Reset,
}

private val LinkForm = Regex("""^(\S+?)/(register|reset-password)/?\?(?:\S*&)?token=([^&#\s]+)""")

/** Zerlegt einen solchen Link in Adresse, Seite und Schlüssel; null, wenn es keiner ist. */
internal fun ticketOf(link: String) =
    LinkForm.find(link.trim())?.groupValues?.let {
        Triple(
            it[1],
            if (it[2] == "register") Step.Register else Step.Reset,
            java.net.URLDecoder.decode(it[3], "UTF-8"),
        )
    }

@Composable
fun LoginScreen() {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    var url by rememberSaveable { mutableStateOf(app.session.baseUrl.orEmpty()) }
    var base by rememberSaveable { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<AppInfo?>(null) }
    var user by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var way by rememberSaveable { mutableStateOf(Step.SignIn) }
    var ticket by rememberSaveable { mutableStateOf<String?>(null) }
    var link by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var mail by rememberSaveable { mutableStateOf("") }
    var home by rememberSaveable { mutableStateOf("") }
    var seed by rememberSaveable { mutableStateOf(true) }
    var again by remember { mutableStateOf("") }
    val step = if (base == null) Step.Address else way
    var useToken by rememberSaveable { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    var denied by remember { mutableStateOf(false) }
    val homeAccess = rememberHomeAccess()
    val shake = remember { Animatable(0f) }

    LaunchedEffect(Unit) { app.store.messages.collect { error = it } }
    BackHandler(base != null) {
        error = null
        pass = ""
        again = ""
        if (way == Step.SignIn) base = null
        else {
            way = Step.SignIn
            ticket = null
        }
    }

    val ready =
        when (step) {
            Step.Address -> url.isNotBlank()
            Step.SignIn -> pass.isNotBlank() && (useToken || user.isNotBlank())
            Step.Register ->
                name.isNotBlank() &&
                    user.isNotBlank() &&
                    '@' in mail &&
                    pass.length >= 8 &&
                    pass == again &&
                    (ticket != null || home.isNotBlank())
            Step.Forgot -> '@' in mail
            Step.Reset ->
                (ticket != null || link.isNotBlank()) &&
                    user.isNotBlank() &&
                    pass.length >= 8 &&
                    pass == again
        }

    fun fail(e: Throwable) {
        error = e.readable()
        haptics.performHapticFeedback(HapticFeedbackType.Reject)
        scope.launch {
            shake.snapTo(0f)
            shake.animateTo(0f, androidx.compose.animation.core.spring(0.25f, 900f), 2600f)
        }
    }
    fun submit() {
        if (busy || !ready) return
        focus.clearFocus()
        busy = true
        error = null
        denied = false
        scope.launch {
            try {
                val b = base
                val t = if (b == null) ticketOf(url) else null
                val to = t?.first ?: url
                if (HomeNetwork.blocks(ctx, b ?: to) && !homeAccess()) throw HomeNetworkDenied()
                if (b == null) {
                    val (u, i) =
                        try {
                            app.connect(to)
                        } catch (e: java.net.SocketTimeoutException) {
                            // Keine Antwort, und die Erlaubnis fürs Heimnetz fehlt noch: das ist
                            // der wahrscheinlichste Grund.
                            if (HomeNetwork.missing(ctx) && homeAccess()) app.connect(to)
                            else throw e
                        }
                    val version = ServerVersion.parse(i.version)
                    if (version != null && version < ServerVersion.OLDEST)
                        throw ServerTooOld(version)
                    app.session.setServer(i.version)
                    info = i
                    way = t?.second ?: Step.SignIn
                    ticket = t?.third
                    base = u
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                } else
                    when (way) {
                        Step.Register -> {
                            val house =
                                if (ticket == null)
                                    arrayOf(
                                        "group" to home.trim(),
                                        "household" to home.trim(),
                                        "private" to true,
                                        "seedData" to seed,
                                    )
                                else arrayOf("groupToken" to ticket)
                            app.api.open(
                                b,
                                "users/register",
                                json(
                                    "fullName" to name.trim(),
                                    "username" to user.trim(),
                                    "email" to mail.trim(),
                                    "password" to pass,
                                    "passwordConfirm" to again,
                                    "locale" to Language.forServer(),
                                    *house,
                                ),
                            )
                            // Das Konto steht schon. Klappt das Anmelden nicht, geht es auf der
                            // normalen Seite weiter.
                            user = user.trim().lowercase()
                            way = Step.SignIn
                            ticket = null
                            app.finishLogin(b, app.api.login(b, user, pass))
                        }
                        Step.Forgot -> {
                            app.api.open(b, "users/forgot-password", json("email" to mail.trim()))
                            user = mail.trim()
                            link = ""
                            way = Step.Reset
                            ticket = null
                        }
                        Step.Reset -> {
                            val key =
                                ticket
                                    ?: ticketOf(link)?.third
                                    ?: throw TellingException(txt(R.string.login_wrong_link))
                            app.api.open(
                                b,
                                "users/reset-password",
                                json(
                                    "token" to key,
                                    "email" to user.trim(),
                                    "password" to pass,
                                    "passwordConfirm" to again,
                                ),
                            )
                            way = Step.SignIn
                            ticket = null
                            app.finishLogin(b, app.api.login(b, user.trim(), pass))
                        }
                        else ->
                            app.finishLogin(
                                b,
                                if (useToken) pass.trim() else app.api.login(b, user.trim(), pass),
                            )
                    }
            } catch (e: Exception) {
                denied = e is HomeNetworkDenied
                fail(e)
                if (e is java.net.SocketTimeoutException || e is java.net.ConnectException)
                    HomeNetwork.resolve(base ?: url)?.let {
                        error = txt(R.string.login_error_address, e.readable(), it)
                    }
            }
            busy = false
        }
    }

    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(c.background)) {
        // Die Tastatur schiebt die Formen mit nach oben, damit der Text frei steht.
        val ime = androidx.compose.foundation.layout.WindowInsets.ime
        val density = androidx.compose.ui.platform.LocalDensity.current
        FloatingFruit(
            if (base == null) 0f else 1f,
            Modifier.fillMaxSize().graphicsLayer { translationY = -ime.getBottom(density) * 0.72f },
        )
        Column(
            Modifier.align(Alignment.BottomCenter)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
            Arrangement.spacedBy(18.dp),
        ) {
            AnimatedContent(
                step,
                label = "step",
                transitionSpec = {
                    val d = if (targetState > initialState) ahead else -ahead
                    (slideInHorizontally(Springs.offset) { it / 3 * d } +
                        fadeIn(Springs.fade())) togetherWith
                        (slideOutHorizontally(Springs.offset) { -it / 3 * d } +
                            fadeOut(Springs.fade())) using
                        SizeTransform(false) { _, _ -> Springs.size }
                },
            ) { now ->
                Column(
                    Modifier.graphicsLayer { translationX = shake.value },
                    Arrangement.spacedBy(14.dp),
                ) {
                    val clean =
                        KeyboardOptions(imeAction = ImeAction.Next, autoCorrectEnabled = false)
                    @Composable
                    fun Head(title: String, text: String) {
                        Text(title, style = MaterialTheme.typography.displayMedium)
                        Text(
                            text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.onSurfaceVariant,
                        )
                    }
                    if (now == Step.Register) {
                        Head(
                            stringResource(R.string.register_title),
                            if (ticket != null) stringResource(R.string.register_invited)
                            else stringResource(R.string.register_text),
                        )
                        Field(
                            name,
                            {
                                name = it
                                error = null
                            },
                            stringResource(R.string.register_name),
                            icon = Ic.User,
                            container = c.surfaceContainerLowest,
                            keyboard =
                                KeyboardOptions(
                                    KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                        )
                        Field(
                            user,
                            {
                                user = it.filterNot(Char::isWhitespace)
                                error = null
                            },
                            stringResource(R.string.register_user),
                            icon = Ic.IdCard,
                            container = c.surfaceContainerLowest,
                            keyboard = clean,
                        )
                        Field(
                            mail,
                            {
                                mail = it.trim()
                                error = null
                            },
                            stringResource(R.string.register_mail),
                            icon = Ic.Mail,
                            container = c.surfaceContainerLowest,
                            keyboard = clean.copy(keyboardType = KeyboardType.Email),
                        )
                        if (ticket == null) {
                            Field(
                                home,
                                {
                                    home = it
                                    error = null
                                },
                                stringResource(R.string.register_home),
                                icon = Ic.House,
                                container = c.surfaceContainerLowest,
                                keyboard =
                                    KeyboardOptions(
                                        KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next,
                                    ),
                            )
                            Group {
                                SwitchRow(stringResource(R.string.register_seed), seed) {
                                    seed = it
                                }
                            }
                        }
                        NewPassword(
                            pass,
                            again,
                            {
                                pass = it
                                error = null
                            },
                            {
                                again = it
                                error = null
                            },
                        ) {
                            submit()
                        }
                    } else if (now == Step.Forgot) {
                        Head(
                            stringResource(R.string.forgot_title),
                            stringResource(R.string.forgot_text),
                        )
                        Field(
                            mail,
                            {
                                mail = it.trim()
                                error = null
                            },
                            stringResource(R.string.forgot_mail),
                            icon = Ic.Mail,
                            container = c.surfaceContainerLowest,
                            keyboard =
                                clean.copy(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Go,
                                ),
                            actions = KeyboardActions(onGo = { submit() }),
                        )
                    } else if (now == Step.Reset) {
                        Head(
                            stringResource(R.string.reset_title),
                            if (ticket == null) stringResource(R.string.reset_text)
                            else stringResource(R.string.reset_text_link),
                        )
                        if (ticket == null)
                            Field(
                                link,
                                {
                                    link = it
                                    error = null
                                },
                                stringResource(R.string.reset_link),
                                icon = Ic.Link,
                                container = c.surfaceContainerLowest,
                                keyboard = clean.copy(keyboardType = KeyboardType.Uri),
                            )
                        Field(
                            user,
                            {
                                user = it.trim()
                                error = null
                            },
                            stringResource(R.string.forgot_mail),
                            icon = Ic.Mail,
                            container = c.surfaceContainerLowest,
                            keyboard = clean.copy(keyboardType = KeyboardType.Email),
                        )
                        NewPassword(
                            pass,
                            again,
                            {
                                pass = it
                                error = null
                            },
                            {
                                again = it
                                error = null
                            },
                        ) {
                            submit()
                        }
                    } else if (now == Step.Address) {
                        Text(
                            stringResource(R.string.login_address_title),
                            style = MaterialTheme.typography.displayMedium,
                        )
                        Text(
                            stringResource(R.string.login_address_text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.onSurfaceVariant,
                        )
                        Field(
                            url,
                            {
                                url = it
                                error = null
                            },
                            stringResource(R.string.login_address_hint),
                            icon = Ic.Server,
                            container = c.surfaceContainerLowest,
                            keyboard =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go,
                                    autoCorrectEnabled = false,
                                ),
                            actions = KeyboardActions(onGo = { submit() }),
                        )
                    } else {
                        Text(
                            stringResource(R.string.login_welcome),
                            style = MaterialTheme.typography.displayMedium,
                        )
                        Text(
                            base.orEmpty().substringAfter("://"),
                            Modifier.pressable { base = null },
                            c.primary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (info?.allowPasswordLogin != false || useToken) {
                            AnimatedVisibility(
                                !useToken,
                                enter = expandVertically(Springs.size) + fadeIn(),
                                exit = shrinkVertically(Springs.size) + fadeOut(),
                            ) {
                                Field(
                                    user,
                                    {
                                        user = it
                                        error = null
                                    },
                                    stringResource(R.string.login_user),
                                    icon = Ic.Mail,
                                    container = c.surfaceContainerLowest,
                                    keyboard =
                                        KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next,
                                            autoCorrectEnabled = false,
                                        ),
                                )
                            }
                            Field(
                                pass,
                                {
                                    pass = it
                                    error = null
                                },
                                if (useToken) stringResource(R.string.login_api_token)
                                else stringResource(R.string.login_password),
                                icon = if (useToken) Ic.KeyRound else Ic.Lock,
                                container = c.surfaceContainerLowest,
                                visual =
                                    if (show) VisualTransformation.None
                                    else PasswordVisualTransformation(),
                                keyboard =
                                    KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Go,
                                    ),
                                actions = KeyboardActions(onGo = { submit() }),
                                trailing = {
                                    Icon(
                                        if (show) Ic.EyeOff else Ic.Eye,
                                        stringResource(R.string.login_show_password),
                                        Modifier.pressable { show = !show },
                                        c.onSurfaceVariant,
                                    )
                                },
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(
                error != null,
                enter = expandVertically(Springs.size) + fadeIn(),
                exit = shrinkVertically(Springs.size) + fadeOut(),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        error?.text().orEmpty().take(220),
                        Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.error,
                    )
                    if (denied)
                        Text(
                            stringResource(R.string.login_open_settings),
                            Modifier.pressable {
                                    ctx.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", ctx.packageName, null),
                                        )
                                    )
                                }
                                .padding(vertical = 12.dp),
                            c.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                }
            }
            PillButton(
                when (step) {
                    Step.Address ->
                        if (busy) stringResource(R.string.login_connecting)
                        else stringResource(R.string.login_connect)
                    Step.SignIn ->
                        if (busy) stringResource(R.string.login_signing_in)
                        else stringResource(R.string.login_sign_in)
                    Step.Register -> stringResource(R.string.register_button)
                    Step.Forgot -> stringResource(R.string.forgot_button)
                    Step.Reset -> stringResource(R.string.reset_button)
                },
                Modifier.fillMaxWidth(),
                loading = busy,
                height = 54.dp,
                enabled = ready,
            ) {
                submit()
            }
            AnimatedVisibility(
                step > Step.SignIn,
                enter = expandVertically(Springs.size) + fadeIn(),
                exit = shrinkVertically(Springs.size) + fadeOut(),
            ) {
                Text(
                    stringResource(R.string.login_back),
                    Modifier.fillMaxWidth()
                        .pressable {
                            error = null
                            pass = ""
                            again = ""
                            ticket = null
                            way = Step.SignIn
                        }
                        .padding(12.dp),
                    c.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            AnimatedVisibility(
                step == Step.SignIn,
                enter = expandVertically(Springs.size) + fadeIn(),
                exit = shrinkVertically(Springs.size) + fadeOut(),
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    Arrangement.spacedBy(6.dp),
                    Alignment.CenterHorizontally,
                ) {
                    if (
                        info?.enableOidc == true &&
                            !(app.session.server supports Feature.BrowserLogin)
                    ) {
                        Text(
                            stringResource(
                                R.string.login_oidc_later,
                                info?.oidcProviderName.orEmpty(),
                                Feature.BrowserLogin.since,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceVariant,
                        )
                    } else if (info?.enableOidc == true) {
                        PillButton(
                            stringResource(R.string.login_oidc, info?.oidcProviderName.orEmpty()),
                            Modifier.fillMaxWidth(),
                            icon = Ic.Globe,
                            container = c.surfaceContainerHighest,
                            content = c.onSurface,
                        ) {
                            scope.launch {
                                runCatching {
                                        CustomTabsIntent.Builder()
                                            .build()
                                            .launchUrl(ctx, Oidc.authUrl(app, base!!))
                                    }
                                    .onFailure(::fail)
                            }
                        }
                    }
                    if (info?.allowPasswordLogin != false && !useToken)
                        Text(
                            stringResource(R.string.login_forgot),
                            Modifier.pressable {
                                    if ('@' in user) mail = user.trim()
                                    pass = ""
                                    again = ""
                                    error = null
                                    way = Step.Forgot
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            c.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    if (info?.allowSignup == true)
                        Text(
                            stringResource(R.string.login_new_account),
                            Modifier.pressable {
                                    pass = ""
                                    again = ""
                                    error = null
                                    way = Step.Register
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            c.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    MorphText(
                        if (useToken) stringResource(R.string.login_use_password)
                        else stringResource(R.string.login_use_token),
                        Modifier.pressable {
                                useToken = !useToken
                                pass = ""
                            }
                            .padding(12.dp),
                        MaterialTheme.typography.labelLarge,
                        c.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
