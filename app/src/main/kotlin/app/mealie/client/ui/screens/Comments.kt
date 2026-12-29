package app.mealie.client.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Comment
import app.mealie.client.data.Recipe
import app.mealie.client.data.Txt
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Kommentare unter dem Rezept. Eigene lassen sich ändern und löschen, als Admin alle. */
@Composable
internal fun Comments(r: Recipe, vm: DishVm) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    fun send() {
        if (text.isNotBlank()) {
            vm.comment(text.trim())
            text = ""
        }
    }
    Column(Modifier.padding(top = 34.dp), Arrangement.spacedBy(10.dp)) {
        SectionTitle(
            if (r.comments.isEmpty()) stringResource(R.string.comments_title)
            else stringResource(R.string.comments_title_count, r.comments.size)
        )
        r.comments.forEach { m ->
            key(m.id) {
                val pop = remember { Animatable(0.9f) }
                val a = remember { Anchor() }
                LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
                Column(
                    Modifier.graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                            transformOrigin = TransformOrigin(if (ahead > 0) 0f else 1f, 1f)
                        }
                        .anchor(a)
                        .clip(RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp))
                        .background(c.surfaceContainerLowest)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            m.user?.fullName ?: m.user?.username ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.primary,
                        )
                        if (user != null && (user!!.admin || m.userId == user!!.id))
                            Icon(
                                Ic.Ellipsis,
                                stringResource(R.string.comments_change),
                                pressIcon { tray.open(a.rect) { CommentTray(m, vm) } }.size(18.dp),
                                c.onSurfaceVariant,
                            )
                    }
                    Text(m.text, style = MaterialTheme.typography.bodyMedium.written)
                }
            }
        }
        Field(
            text,
            { text = it },
            stringResource(R.string.comments_hint),
            keyboard = KeyboardOptions(imeAction = ImeAction.Send),
            actions = KeyboardActions(onSend = { send() }),
            trailing =
                if (text.isBlank()) null
                else {
                    {
                        Icon(
                            Ic.Send,
                            stringResource(R.string.comments_send),
                            pressIcon { send() },
                            c.primary,
                        )
                    }
                },
        )
    }
}

@Composable
private fun CommentTray(m: Comment, vm: DishVm) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var sure by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(m.text) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    TrayPages(sure, { if (it) 1 else 0 }) { s ->
        if (s)
            Confirm(
                stringResource(R.string.comments_delete_title),
                stringResource(R.string.comments_quote, m.text.take(120)),
                stringResource(R.string.action_delete),
                back = { sure = false },
            ) {
                vm.deleteComment(m.id)
                tray.close()
            }
        else
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                TrayTitle(stringResource(R.string.comments_edit))
                Field(
                    text,
                    { text = it },
                    stringResource(R.string.comments_edit_hint),
                    singleLine = false,
                    minLines = 2,
                    keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
                )
                if (error != null)
                    Text(
                        error?.text().orEmpty(),
                        color = c.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                PillButton(
                    stringResource(R.string.action_save),
                    Modifier.fillMaxWidth(),
                    enabled = text.isNotBlank() && text.trim() != m.text,
                    loading = busy,
                ) {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            vm.editComment(m.id, text.trim())
                            tray.close()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.readable()
                        }
                        busy = false
                    }
                }
                MenuRow(Ic.Trash, stringResource(R.string.action_delete), c.error) { sure = true }
            }
    }
}
