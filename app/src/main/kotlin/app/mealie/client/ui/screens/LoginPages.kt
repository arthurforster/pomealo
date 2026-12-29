package app.mealie.client.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import app.mealie.client.R
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic

/** For names, addresses and mails: no corrections, and on to the next field. */
private val Plain = KeyboardOptions(imeAction = ImeAction.Next, autoCorrectEnabled = false)

private val Words = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next)

@Composable
internal fun ColumnScope.AddressPage(form: LoginForm, submit: () -> Unit) {
    Heading(
        stringResource(R.string.login_address_title),
        stringResource(R.string.login_address_text),
    )
    LoginField(
        form,
        form.url,
        { form.url = it },
        stringResource(R.string.login_address_hint),
        Ic.Server,
        Plain.copy(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        actions = KeyboardActions(onGo = { submit() }),
    )
}

@Composable
internal fun ColumnScope.SignInPage(form: LoginForm, submit: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Text(stringResource(R.string.login_welcome), style = MaterialTheme.typography.displayMedium)
    Text(
        form.base.orEmpty().substringAfter("://"),
        Modifier.pressable { form.base = null },
        c.primary,
        style = MaterialTheme.typography.titleMedium,
    )
    if (form.info?.allowPasswordLogin == false && !form.useToken) return
    AnimatedVisibility(
        !form.useToken,
        enter = expandVertically(Springs.size) + fadeIn(),
        exit = shrinkVertically(Springs.size) + fadeOut(),
    ) {
        LoginField(
            form,
            form.user,
            { form.user = it },
            stringResource(R.string.login_user),
            Ic.Mail,
            Plain.copy(keyboardType = KeyboardType.Email),
        )
    }
    LoginField(
        form,
        form.password,
        { form.password = it },
        if (form.useToken) stringResource(R.string.login_api_token)
        else stringResource(R.string.login_password),
        if (form.useToken) Ic.KeyRound else Ic.Lock,
        KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        actions = KeyboardActions(onGo = { submit() }),
        visual =
            if (form.showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            Icon(
                if (form.showPassword) Ic.EyeOff else Ic.Eye,
                stringResource(R.string.login_show_password),
                Modifier.pressable { form.showPassword = !form.showPassword },
                c.onSurfaceVariant,
            )
        },
    )
}

@Composable
internal fun ColumnScope.RegisterPage(form: LoginForm, submit: () -> Unit) {
    Heading(
        stringResource(R.string.register_title),
        if (form.ticket != null) stringResource(R.string.register_invited)
        else stringResource(R.string.register_text),
    )
    LoginField(
        form,
        form.name,
        { form.name = it },
        stringResource(R.string.register_name),
        Ic.User,
        Words,
    )
    LoginField(
        form,
        form.user,
        { form.user = it.filterNot(Char::isWhitespace) },
        stringResource(R.string.register_user),
        Ic.IdCard,
        Plain,
    )
    LoginField(
        form,
        form.mail,
        { form.mail = it.trim() },
        stringResource(R.string.register_mail),
        Ic.Mail,
        Plain.copy(keyboardType = KeyboardType.Email),
    )
    if (form.ticket == null) {
        LoginField(
            form,
            form.home,
            { form.home = it },
            stringResource(R.string.register_home),
            Ic.House,
            Words,
        )
        Group { SwitchRow(stringResource(R.string.register_seed), form.seed) { form.seed = it } }
    }
    PasswordTwice(form, submit)
}

@Composable
internal fun ColumnScope.ForgotPage(form: LoginForm, submit: () -> Unit) {
    Heading(stringResource(R.string.forgot_title), stringResource(R.string.forgot_text))
    LoginField(
        form,
        form.mail,
        { form.mail = it.trim() },
        stringResource(R.string.forgot_mail),
        Ic.Mail,
        Plain.copy(keyboardType = KeyboardType.Email, imeAction = ImeAction.Go),
        actions = KeyboardActions(onGo = { submit() }),
    )
}

@Composable
internal fun ColumnScope.ResetPage(form: LoginForm, submit: () -> Unit) {
    Heading(
        stringResource(R.string.reset_title),
        if (form.ticket == null) stringResource(R.string.reset_text)
        else stringResource(R.string.reset_text_link),
    )
    if (form.ticket == null)
        LoginField(
            form,
            form.link,
            { form.link = it },
            stringResource(R.string.reset_link),
            Ic.Link,
            Plain.copy(keyboardType = KeyboardType.Uri),
        )
    LoginField(
        form,
        form.user,
        { form.user = it.trim() },
        stringResource(R.string.forgot_mail),
        Ic.Mail,
        Plain.copy(keyboardType = KeyboardType.Email),
    )
    PasswordTwice(form, submit)
}

@Composable
private fun ColumnScope.Heading(title: String, text: String) {
    Text(title, style = MaterialTheme.typography.displayMedium)
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A field on the plain ground. Typing in it takes the last error away. */
@Composable
private fun LoginField(
    form: LoginForm,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    keyboard: KeyboardOptions,
    actions: KeyboardActions = KeyboardActions.Default,
    visual: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) =
    Field(
        value,
        {
            onChange(it)
            form.error = null
        },
        placeholder,
        icon = icon,
        container = MaterialTheme.colorScheme.surfaceContainerLowest,
        keyboard = keyboard,
        actions = actions,
        visual = visual,
        trailing = trailing,
    )

@Composable
private fun PasswordTwice(form: LoginForm, submit: () -> Unit) =
    NewPassword(
        form.password,
        form.again,
        {
            form.password = it
            form.error = null
        },
        {
            form.again = it
            form.error = null
        },
        submit,
    )
