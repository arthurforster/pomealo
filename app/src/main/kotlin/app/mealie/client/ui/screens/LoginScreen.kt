package app.mealie.client.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.HomeNetwork
import app.mealie.client.data.HomeNetworkDenied
import app.mealie.client.data.attempt
import app.mealie.client.data.readable
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.art.FloatingFruit
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.rememberHomeAccess
import app.mealie.client.ui.theme.Ic
import java.net.ConnectException
import java.net.SocketTimeoutException
import kotlinx.coroutines.launch

@Composable
fun LoginScreen() {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val form =
        rememberSaveable(saver = LoginForm.Saver) { LoginForm(app.session.baseUrl.orEmpty()) }
    val homeAccess = rememberHomeAccess()
    val shake = remember { Animatable(0f) }

    LaunchedEffect(Unit) { app.store.messages.collect { form.error = it } }
    BackHandler(form.base != null) { form.back() }

    fun fail(e: Throwable) {
        form.error = e.readable()
        haptics.performHapticFeedback(HapticFeedbackType.Reject)
        scope.launch {
            shake.snapTo(0f)
            shake.animateTo(0f, spring(0.25f, 900f), 2600f)
        }
    }
    fun submit() {
        if (form.busy || !form.ready) return
        focus.clearFocus()
        form.busy = true
        form.error = null
        form.denied = false
        scope.launch {
            try {
                attempt {
                    val base = form.base
                    if (base == null) {
                        form.connect(app, context, homeAccess)
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    } else form.send(app, base, context, homeAccess)
                }
                    .onFailure { e ->
                        form.denied = e is HomeNetworkDenied
                        fail(e)
                        if (e is SocketTimeoutException || e is ConnectException)
                            HomeNetwork.resolve(form.base ?: form.url)?.let {
                                form.error = txt(R.string.login_error_address, e.readable(), it)
                            }
                    }
            } finally {
                form.busy = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // The keyboard pushes the shapes up as well, so that the text stands clear of them.
        val ime = WindowInsets.ime
        val density = LocalDensity.current
        FloatingFruit(
            if (form.base == null) 0f else 1f,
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
            StepPages(form, shake) { submit() }
            ErrorNote(form)
            PillButton(
                buttonText(form),
                Modifier.fillMaxWidth(),
                loading = form.busy,
                height = 54.dp,
                enabled = form.ready,
            ) {
                submit()
            }
            BackToSignIn(form)
            OtherWays(form) {
                scope.launch {
                    attempt {
                            CustomTabsIntent.Builder()
                                .build()
                                .launchUrl(context, Oidc.authUrl(app, form.base!!))
                        }
                        .onFailure(::fail)
                }
            }
        }
    }
}

/** The page for the current step; a failed attempt shakes it by [shake]. */
@Composable
private fun StepPages(
    form: LoginForm,
    shake: Animatable<Float, AnimationVector1D>,
    submit: () -> Unit,
) =
    AnimatedContent(
        form.step,
        label = "step",
        transitionSpec = {
            val d = if (targetState > initialState) ahead else -ahead
            (slideInHorizontally(Springs.offset) { it / 3 * d } +
                fadeIn(Springs.fade())) togetherWith
                (slideOutHorizontally(Springs.offset) { -it / 3 * d } +
                    fadeOut(Springs.fade())) using
                SizeTransform(false) { _, _ -> Springs.size }
        },
    ) { step ->
        Column(
            Modifier.graphicsLayer { translationX = shake.value },
            Arrangement.spacedBy(14.dp),
        ) {
            when (step) {
                Step.Address -> AddressPage(form, submit)
                Step.SignIn -> SignInPage(form, submit)
                Step.Register -> RegisterPage(form, submit)
                Step.Forgot -> ForgotPage(form, submit)
                Step.Reset -> ResetPage(form, submit)
            }
        }
    }

@Composable
private fun buttonText(form: LoginForm) =
    stringResource(
        when (form.step) {
            Step.Address -> if (form.busy) R.string.login_connecting else R.string.login_connect
            Step.SignIn -> if (form.busy) R.string.login_signing_in else R.string.login_sign_in
            Step.Register -> R.string.register_button
            Step.Forgot -> R.string.forgot_button
            Step.Reset -> R.string.reset_button
        }
    )

/** Slides open and shut, for the lines around the main button. */
@Composable
private fun Unfold(visible: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(
        visible,
        enter = expandVertically(Springs.size) + fadeIn(),
        exit = shrinkVertically(Springs.size) + fadeOut(),
    ) {
        content()
    }

@Composable
private fun ErrorNote(form: LoginForm) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    Unfold(form.error != null) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                form.error?.text().orEmpty().take(220),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleSmall,
                color = c.error,
            )
            if (form.denied)
                Text(
                    stringResource(R.string.login_open_settings),
                    Modifier.pressable {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                            )
                        }
                        .padding(vertical = 12.dp),
                    c.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
        }
    }
}

@Composable
private fun BackToSignIn(form: LoginForm) =
    Unfold(form.step > Step.SignIn) {
        Text(
            stringResource(R.string.login_back),
            Modifier.fillMaxWidth().pressable { form.backToSignIn() }.padding(12.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }

/** Below the sign-in button: identity provider, forgotten password, new account, API token. */
@Composable
private fun OtherWays(form: LoginForm, onOidc: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val info = form.info
    Unfold(form.step == Step.SignIn) {
        Column(
            Modifier.fillMaxWidth(),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterHorizontally,
        ) {
            if (info?.enableOidc == true) OidcButton(info.oidcProviderName, onOidc)
            if (info?.allowPasswordLogin != false && !form.useToken)
                SmallLink(stringResource(R.string.login_forgot)) {
                    if ('@' in form.user) form.mail = form.user.trim()
                    form.go(Step.Forgot)
                }
            if (info?.allowSignup == true)
                SmallLink(stringResource(R.string.login_new_account)) { form.go(Step.Register) }
            MorphText(
                if (form.useToken) stringResource(R.string.login_use_password)
                else stringResource(R.string.login_use_token),
                Modifier.pressable {
                        form.useToken = !form.useToken
                        form.password = ""
                    }
                    .padding(12.dp),
                MaterialTheme.typography.labelLarge,
                c.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OidcButton(provider: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    if (LocalApp.current.session.server supports Feature.BrowserLogin)
        PillButton(
            stringResource(R.string.login_oidc, provider),
            Modifier.fillMaxWidth(),
            icon = Ic.Globe,
            container = c.surfaceContainerHighest,
            content = c.onSurface,
            onClick = onClick,
        )
    else
        Text(
            stringResource(R.string.login_oidc_later, provider, Feature.BrowserLogin.since),
            style = MaterialTheme.typography.bodySmall,
            color = c.onSurfaceVariant,
        )
}

@Composable
private fun SmallLink(text: String, onClick: () -> Unit) =
    Text(
        text,
        Modifier.pressable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
    )
