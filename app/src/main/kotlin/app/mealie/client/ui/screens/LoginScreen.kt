package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import app.mealie.client.data.HomeNetwork
import app.mealie.client.ui.art.Fruit
import app.mealie.client.data.HomeNetworkDenied
import app.mealie.client.ui.rememberHomeAccess
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.asComposePath
import androidx.graphics.shapes.toPath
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.mealie.client.MealieApp
import app.mealie.client.data.AppInfo
import app.mealie.client.data.StaySignedIn
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.PI
import kotlin.math.sin

/** Anmeldung über den Identitätsanbieter (OIDC mit PKCE) im System-Browser, Mealie 3.23+. */
object Oidc {
    const val SCHEME = "mealieapp"
    private const val REDIRECT = "$SCHEME://oauth"
    private val rnd = SecureRandom()
    private fun token() = b64(ByteArray(48).also(rnd::nextBytes))
    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    suspend fun authUrl(app: MealieApp, base: String): Uri {
        val c = app.api.oidcConfig(base)
        val state = token(); val verifier = token(); val nonce = token()
        app.session.pendingOidc = listOf(base, state, verifier, nonce).joinToString("\n")
        return Uri.parse(c.endpoint).buildUpon()
            .appendQueryParameter("response_type", "code").appendQueryParameter("client_id", c.client)
            .appendQueryParameter("redirect_uri", REDIRECT).appendQueryParameter("scope", c.scope)
            .appendQueryParameter("state", state).appendQueryParameter("nonce", nonce)
            .appendQueryParameter("code_challenge", b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray())))
            .appendQueryParameter("code_challenge_method", "S256").build()
    }

    fun finish(app: MealieApp, uri: Uri) {
        val (base, state, verifier, nonce) = app.session.pendingOidc?.split("\n")?.takeIf { it.size == 4 } ?: return
        app.session.pendingOidc = null
        val code = uri.getQueryParameter("code")
        if (code == null || uri.getQueryParameter("state") != state) { app.store.say("Anmeldung abgebrochen"); return }
        app.scope.launch {
            runCatching { app.finishLogin(base, app.api.oidcToken(base, code, verifier, REDIRECT, nonce)) }.onFailure { app.store.fail(it) }
        }
    }
}

/** Tauscht den kurzlebigen Login gegen einen langlebigen Geräte-Token. */
suspend fun MealieApp.finishLogin(base: String, token: String) {
    api.self(base, token)
    val device = runCatching { api.createLongLivedToken(base, token, StaySignedIn.deviceName()) }.getOrNull()
    session.signIn(base, device?.token ?: token, device?.id)
}

private suspend fun MealieApp.connect(address: String): Pair<String, AppInfo> = address to api.probe(address)

private fun address(secure: Boolean, host: String) = (if (secure) "https://" else "http://") + host.trim().trimEnd('/').removeSuffix("/api")

/** Trennt eine eingefügte Adresse in Protokoll und Rest; ohne Protokoll bleibt die Auswahl, wie sie ist. */
private fun split(text: String): Pair<Boolean?, String> {
    val t = text.trimStart()
    return when {
        t.startsWith("https://", true) -> true to t.drop(8)
        t.startsWith("http://", true) -> false to t.drop(7)
        else -> null to text
    }
}

/** Auswahl des Protokolls vor der Adresse: Antippen wechselt. */
@Composable
private fun Protocol(secure: Boolean, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.padding(end = 10.dp).pressable(scale = 0.92f, label = if (secure) "Zu http wechseln" else "Zu https wechseln") { onChange(!secure) }
            .background(c.onSurface.copy(alpha = 0.03f), RoundedCornerShape(10.dp)).padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        Arrangement.spacedBy(3.dp), Alignment.CenterVertically,
    ) {
        MorphText(if (secure) "https://" else "http://", style = MaterialTheme.typography.bodyLarge)
        Icon(Ic.ChevronsUpDown, null, Modifier.size(14.dp), c.onSurfaceVariant)
    }
}

@Composable
fun LoginScreen() {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    var secure by rememberSaveable { mutableStateOf(split(app.session.baseUrl.orEmpty()).first ?: true) }
    var host by rememberSaveable { mutableStateOf(split(app.session.baseUrl.orEmpty()).second) }
    var base by rememberSaveable { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<AppInfo?>(null) }
    var user by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var useToken by rememberSaveable { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var denied by remember { mutableStateOf(false) }
    val homeAccess = rememberHomeAccess()
    val shake = remember { Animatable(0f) }

    LaunchedEffect(Unit) { app.store.messages.collect { error = it } }
    BackHandler(base != null) { base = null; error = null }

    fun fail(e: Throwable) {
        error = e.readable(); haptics.performHapticFeedback(HapticFeedbackType.Reject)
        scope.launch { shake.snapTo(0f); shake.animateTo(0f, androidx.compose.animation.core.spring(0.25f, 900f), 2600f) }
    }
    fun submit() {
        if (busy) return
        focus.clearFocus(); busy = true; error = null; denied = false
        val url = address(secure, host)
        scope.launch {
            try {
                val b = base
                if (HomeNetwork.blocks(ctx, b ?: url) && !homeAccess()) throw HomeNetworkDenied()
                if (b == null) {
                    val (u, i) = try { app.connect(url) } catch (e: java.net.SocketTimeoutException) {
                        // Keine Antwort, und die Erlaubnis fürs Heimnetz fehlt noch: das ist der wahrscheinlichste Grund.
                        if (HomeNetwork.missing(ctx) && homeAccess()) app.connect(url) else throw e
                    }
                    info = i; base = u; haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                } else app.finishLogin(b, if (useToken) pass.trim() else app.api.login(b, user.trim(), pass))
            } catch (e: Exception) { denied = e is HomeNetworkDenied; fail(e)
                // Falsches Protokoll gewählt? Antwortet Mealie unter dem anderen, stellt sich die Auswahl um. Verbinden bleibt eine bewusste Entscheidung.
                if (base == null && !denied && e !is java.net.SocketTimeoutException && e !is java.net.UnknownHostException && runCatching { app.connect(address(!secure, host)) }.isSuccess) {
                    secure = !secure; busy = false
                    error = if (secure) "Dein Mealie antwortet nur über https://. Ich habe umgestellt, tippe noch einmal auf Verbinden." else "Dein Mealie antwortet nur über http://, also unverschlüsselt. Ich habe umgestellt, tippe noch einmal auf Verbinden."
                    return@launch
                }
                if (e is java.net.SocketTimeoutException || e is java.net.ConnectException) HomeNetwork.resolve(base ?: url)?.let { error = "${e.readable()} ($it)" }
            }
            busy = false
        }
    }

    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(c.background)) {
        // Die Tastatur schiebt die Formen mit nach oben, damit der Text frei steht.
        val ime = androidx.compose.foundation.layout.WindowInsets.ime
        val density = androidx.compose.ui.platform.LocalDensity.current
        Produce(if (base == null) 0f else 1f, Modifier.fillMaxSize().graphicsLayer { translationY = -ime.getBottom(density) * 0.72f })
        Column(
            Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp).widthIn(max = 480.dp).fillMaxWidth(),
            Arrangement.spacedBy(18.dp),
        ) {
            AnimatedContent(
                base, label = "step", contentKey = { it == null },
                transitionSpec = {
                    val d = if (targetState != null) 1 else -1
                    (slideInHorizontally(Springs.offset) { it / 3 * d } + fadeIn(Springs.fade())) togetherWith
                        (slideOutHorizontally(Springs.offset) { -it / 3 * d } + fadeOut(Springs.fade())) using SizeTransform(false) { _, _ -> Springs.size }
                },
            ) { b ->
                Column(Modifier.graphicsLayer { translationX = shake.value }, Arrangement.spacedBy(14.dp)) {
                    if (b == null) {
                        Text("Wo steht dein\nMealie?", style = MaterialTheme.typography.displayMedium)
                        Text("Gib die Adresse ein, unter der du Mealie im Browser öffnest.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                        Field(host, { t -> split(t).let { (s, h) -> if (s != null) secure = s; host = h }; error = null }, "mealie.beispiel.de", container = c.surfaceContainerLowest,
                            leading = { Protocol(secure) { secure = it; error = null } },
                            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false), actions = KeyboardActions(onGo = { submit() }))
                    } else {
                        Text("Schön, dass\ndu da bist", style = MaterialTheme.typography.displayMedium)
                        Text(b.substringAfter("://"), Modifier.pressable { base = null }, c.primary, style = MaterialTheme.typography.titleMedium)
                        if (info?.allowPasswordLogin != false || useToken) {
                            AnimatedVisibility(!useToken, enter = expandVertically(Springs.size) + fadeIn(), exit = shrinkVertically(Springs.size) + fadeOut()) {
                                Field(user, { user = it; error = null }, "E-Mail oder Benutzername", icon = Ic.Mail, container = c.surfaceContainerLowest,
                                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrectEnabled = false))
                            }
                            Field(
                                pass, { pass = it; error = null }, if (useToken) "API-Token" else "Passwort", icon = if (useToken) Ic.KeyRound else Ic.Lock, container = c.surfaceContainerLowest,
                                visual = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go), actions = KeyboardActions(onGo = { submit() }),
                                trailing = { Icon(if (show) Ic.EyeOff else Ic.Eye, "Passwort anzeigen", Modifier.pressable { show = !show }, c.onSurfaceVariant) },
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(error != null, enter = expandVertically(Springs.size) + fadeIn(), exit = shrinkVertically(Springs.size) + fadeOut()) {
                Column(Modifier.fillMaxWidth()) {
                    Text(error.orEmpty().take(160), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall, color = c.error)
                    if (denied) Text("Einstellungen öffnen", Modifier.pressable {
                        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                    }.padding(vertical = 12.dp), c.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            PillButton(
                if (busy) (if (base == null) "Verbinde" else "Melde an") else if (base == null) "Verbinden" else "Anmelden",
                Modifier.fillMaxWidth(), loading = busy, height = 54.dp,
                enabled = if (base == null) host.isNotBlank() else pass.isNotBlank() && (useToken || user.isNotBlank()),
            ) { submit() }
            AnimatedVisibility(base != null, enter = expandVertically(Springs.size) + fadeIn(), exit = shrinkVertically(Springs.size) + fadeOut()) {
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    if (info?.enableOidc == true) {
                        PillButton("Weiter mit ${info?.oidcProviderName}", Modifier.fillMaxWidth(), icon = Ic.Globe, container = c.surfaceContainerHighest, content = c.onSurface) {
                            scope.launch {
                                runCatching { CustomTabsIntent.Builder().build().launchUrl(ctx, Oidc.authUrl(app, base!!)) }.onFailure(::fail)
                            }
                        }
                    }
                    MorphText(
                        if (useToken) "Mit Passwort anmelden" else "Mit API-Token anmelden",
                        Modifier.pressable { useToken = !useToken; pass = "" }.padding(12.dp), MaterialTheme.typography.labelLarge, c.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Schwebendes Obst und Gemüse. Beim Schrittwechsel ordnet es sich federnd neu. */
@Composable
private fun Produce(step: Float, modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "float").animateFloat(0f, 1f, infiniteRepeatable(tween(26_000, easing = LinearEasing)), label = "t")
    val s = remember { Animatable(step) }
    val open = remember { Animatable(0f) }
    LaunchedEffect(step) { s.animateTo(step, Springs.bouncy()) }
    LaunchedEffect(Unit) { open.animateTo(1f, Springs.bouncy()) }
    // x, y (Anteil), Größe, dann dieselben Werte für Schritt 2, zuletzt die Neigung. Hinten zuerst.
    val spots = remember {
        listOf(
            floatArrayOf(0.7f, 0.07f, 0.27f, 0.44f, 0.075f, 0.3f, 8f),
            floatArrayOf(0.11f, 0.37f, 0.19f, 0.93f, 0.33f, 0.22f, -10f),
            floatArrayOf(0.86f, 0.215f, 0.5f, 0.14f, 0.22f, 0.56f, 16f),
            floatArrayOf(0.27f, 0.155f, 0.6f, 0.82f, 0.13f, 0.5f, -8f),
            floatArrayOf(0.585f, 0.368f, 0.28f, 0.54f, 0.32f, 0.25f, -24f),
            floatArrayOf(0.345f, 0.318f, 0.17f, 0.27f, 0.385f, 0.18f, 14f),
        )
    }
    val fruits = remember { listOf(Fruit.Aubergine, Fruit.Blueberry, Fruit.Avocado, Fruit.Tomato, Fruit.Lemon, Fruit.Strawberry) }
    Canvas(modifier) {
        val w = size.width
        spots.forEachIndexed { i, p ->
            val k = s.value
            val o = (open.value - i * 0.02f).coerceAtLeast(0f)
            val a = (t + i * 0.17f) * 2f * PI.toFloat()
            val x = (p[0] + (p[3] - p[0]) * k) * w + sin(a) * 9.dp.toPx()
            val y = (p[1] + (p[4] - p[1]) * k) * size.height + sin(a * 2 + i) * 7.dp.toPx()
            val r = (p[2] + (p[5] - p[2]) * k) * w * o
            // Beim Umsortieren kullern sie einmal leicht mit.
            val tilt = p[6] + sin(a + i) * 3.5f + sin(k * PI.toFloat()) * (if (i % 2 == 0) 16f else -16f)
            if (r > 1f) with(fruits[i]) { draw(Offset(x, y), r, tilt) }
        }
    }
}
