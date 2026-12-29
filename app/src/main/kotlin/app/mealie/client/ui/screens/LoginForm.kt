package app.mealie.client.ui.screens

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.setValue
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.AppInfo
import app.mealie.client.data.HomeNetwork
import app.mealie.client.data.HomeNetworkDenied
import app.mealie.client.data.Language
import app.mealie.client.data.ServerTooOld
import app.mealie.client.data.ServerVersion
import app.mealie.client.data.TellingException
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.json
import app.mealie.client.data.txt
import java.net.SocketTimeoutException
import java.net.URLDecoder

/**
 * What comes after the address. Invitations and links for resetting the password lead straight to
 * the page they are for. The order counts: the pages slide in along it.
 */
internal enum class Step {
    Address,
    SignIn,
    Register,
    Forgot,
    Reset,
}

private val LinkForm = Regex("""^(\S+?)/(register|reset-password)/?\?(?:\S*&)?token=([^&#\s]+)""")

/** Takes such a link apart into address, page and token; null if it is none. */
internal fun ticketOf(link: String) =
    LinkForm.find(link.trim())?.destructured?.let { (address, page, token) ->
        Triple(
            address,
            if (page == "register") Step.Register else Step.Reset,
            URLDecoder.decode(token, "UTF-8"),
        )
    }

/** Everything typed on the login pages, and where one is. */
@Stable
internal class LoginForm(url: String) {
    var url by mutableStateOf(url)

    /** The address that answered; null while on the first page. */
    var base by mutableStateOf<String?>(null)
    var info by mutableStateOf<AppInfo?>(null)
        private set

    var way by mutableStateOf(Step.SignIn)

    /** Token from an invitation or a link for resetting the password. */
    var ticket by mutableStateOf<String?>(null)
        private set

    /** The link from the mail, when it had to be pasted by hand. */
    var link by mutableStateOf("")
    var user by mutableStateOf("")
    var password by mutableStateOf("")
    var again by mutableStateOf("")
    var name by mutableStateOf("")
    var mail by mutableStateOf("")
    var home by mutableStateOf("")
    var seed by mutableStateOf(true)
    var useToken by mutableStateOf(false)
    var showPassword by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<Txt?>(null)

    /** Failed because the permission for the home network is missing. */
    var denied by mutableStateOf(false)

    val step
        get() = if (base == null) Step.Address else way

    private val newPasswordOk
        get() = password.length >= 8 && password == again

    /** Everything the current page needs has been filled in. */
    val ready
        get() =
            when (step) {
                Step.Address -> url.isNotBlank()
                Step.SignIn -> password.isNotBlank() && (useToken || user.isNotBlank())
                Step.Register ->
                    name.isNotBlank() &&
                        user.isNotBlank() &&
                        '@' in mail &&
                        newPasswordOk &&
                        (ticket != null || home.isNotBlank())
                Step.Forgot -> '@' in mail
                Step.Reset ->
                    (ticket != null || link.isNotBlank()) && user.isNotBlank() && newPasswordOk
            }

    /** Changes the page; passwords never come along. */
    fun go(to: Step) {
        error = null
        password = ""
        again = ""
        way = to
    }

    fun backToSignIn() {
        go(Step.SignIn)
        ticket = null
    }

    /** One page back; from signing in that is the address. */
    fun back() {
        if (way == Step.SignIn) {
            go(Step.SignIn)
            base = null
        } else backToSignIn()
    }

    /** Finds the server behind [url] and turns to the page that fits. */
    suspend fun connect(app: MealieApp, context: Context, homeAccess: suspend () -> Boolean) {
        val invitation = ticketOf(url)
        val address = invitation?.first ?: url
        if (HomeNetwork.blocks(context, address) && !homeAccess()) throw HomeNetworkDenied()
        val (found, server) =
            try {
                app.connect(address)
            } catch (e: SocketTimeoutException) {
                // No answer, and the permission for the home network is still missing: that is the
                // most likely reason.
                if (HomeNetwork.missing(context) && homeAccess()) app.connect(address) else throw e
            }
        val version = ServerVersion.parse(server.version)
        if (version != null && version < ServerVersion.OLDEST) throw ServerTooOld(version)
        app.session.setServer(server.version)
        info = server
        way = invitation?.second ?: Step.SignIn
        ticket = invitation?.third
        base = found
    }

    /** Sends the current page to the server at [base]. */
    suspend fun send(
        app: MealieApp,
        base: String,
        context: Context,
        homeAccess: suspend () -> Boolean,
    ) {
        if (HomeNetwork.blocks(context, base) && !homeAccess()) throw HomeNetworkDenied()
        when (way) {
            Step.Register -> register(app, base)
            Step.Forgot -> requestReset(app, base)
            Step.Reset -> reset(app, base)
            else ->
                app.finishLogin(
                    base,
                    if (useToken) password.trim() else app.api.login(base, user.trim(), password),
                )
        }
    }

    private suspend fun register(app: MealieApp, base: String) {
        // Without an invitation a new household is founded.
        val household =
            if (ticket == null)
                arrayOf(
                    "group" to home.trim(),
                    "household" to home.trim(),
                    "private" to true,
                    "seedData" to seed,
                )
            else arrayOf("groupToken" to ticket)
        app.api.open(
            base,
            "users/register",
            json(
                "fullName" to name.trim(),
                "username" to user.trim(),
                "email" to mail.trim(),
                "password" to password,
                "passwordConfirm" to again,
                "locale" to Language.forServer(),
                *household,
            ),
        )
        // The account exists now. If signing in fails, things go on from the normal page.
        user = user.trim().lowercase()
        way = Step.SignIn
        ticket = null
        app.finishLogin(base, app.api.login(base, user, password))
    }

    private suspend fun requestReset(app: MealieApp, base: String) {
        app.api.open(base, "users/forgot-password", json("email" to mail.trim()))
        user = mail.trim()
        link = ""
        way = Step.Reset
        ticket = null
    }

    private suspend fun reset(app: MealieApp, base: String) {
        val token =
            ticket
                ?: ticketOf(link)?.third
                ?: throw TellingException(txt(R.string.login_wrong_link))
        app.api.open(
            base,
            "users/reset-password",
            json(
                "token" to token,
                "email" to user.trim(),
                "password" to password,
                "passwordConfirm" to again,
            ),
        )
        way = Step.SignIn
        ticket = null
        app.finishLogin(base, app.api.login(base, user.trim(), password))
    }

    companion object {
        /** Passwords are left out on purpose; they must not end up in the saved state. */
        val Saver =
            mapSaver<LoginForm>(
                save = {
                    mapOf(
                        "url" to it.url,
                        "base" to it.base,
                        "way" to it.way,
                        "ticket" to it.ticket,
                        "link" to it.link,
                        "user" to it.user,
                        "name" to it.name,
                        "mail" to it.mail,
                        "home" to it.home,
                        "seed" to it.seed,
                        "useToken" to it.useToken,
                    )
                },
                restore = { saved ->
                    LoginForm(saved["url"] as String).apply {
                        base = saved["base"] as String?
                        way = saved["way"] as Step
                        ticket = saved["ticket"] as String?
                        link = saved["link"] as String
                        user = saved["user"] as String
                        name = saved["name"] as String
                        mail = saved["mail"] as String
                        home = saved["home"] as String
                        seed = saved["seed"] as Boolean
                        useToken = saved["useToken"] as Boolean
                    }
                },
            )
    }
}

/**
 * Works out the address by itself, with or without a protocol in front. https always goes first;
 * http only gets its turn if there is no https. Whoever types https:// explicitly never ends up on
 * an unencrypted connection.
 */
private suspend fun MealieApp.connect(input: String): Pair<String, AppInfo> {
    val typed = input.filterNot(Char::isWhitespace).trimEnd('/').removeSuffix("/api")
    val host = typed.replaceFirst(Regex("^https?://", RegexOption.IGNORE_CASE), "")
    val candidates =
        if (typed.startsWith("https://", true)) listOf("https://$host")
        else listOf("https://$host", "http://$host")
    var first: Throwable? = null
    for (candidate in candidates) {
        attempt { api.probe(candidate) }
            .onSuccess {
                return candidate to it
            }
            .onFailure { if (first == null) first = it }
    }
    throw first!!
}
