package app.mealie.client.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import app.mealie.client.data.attempt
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

/** Comments below the recipe. People can edit and delete their own, admins everybody's. */
@Composable
internal fun Comments(recipe: Recipe, vm: DishVm) {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    fun send() {
        if (text.isNotBlank()) {
            vm.comment(text.trim())
            text = ""
        }
    }
    val sendButton: @Composable RowScope.() -> Unit = {
        Icon(
            Ic.Send,
            stringResource(R.string.comments_send),
            pressIcon { send() },
            MaterialTheme.colorScheme.primary,
        )
    }
    Column(Modifier.padding(top = 34.dp), Arrangement.spacedBy(10.dp)) {
        SectionTitle(
            if (recipe.comments.isEmpty()) stringResource(R.string.comments_title)
            else stringResource(R.string.comments_title_count, recipe.comments.size)
        )
        recipe.comments.forEach { comment ->
            key(comment.id) {
                val mine = user?.let { it.admin || it.id == comment.userId } == true
                CommentBubble(comment, mine, vm)
            }
        }
        Field(
            text,
            { text = it },
            stringResource(R.string.comments_hint),
            keyboard = KeyboardOptions(imeAction = ImeAction.Send),
            actions = KeyboardActions(onSend = { send() }),
            trailing = if (text.isBlank()) null else sendButton,
        )
    }
}

@Composable
private fun CommentBubble(comment: Comment, editable: Boolean, vm: DishVm) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val pop = remember { Animatable(0.9f) }
    val anchor = remember { Anchor() }
    LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
    Column(
        Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                transformOrigin = TransformOrigin(if (ahead > 0) 0f else 1f, 1f)
            }
            .anchor(anchor)
            .clip(RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp))
            .background(c.surfaceContainerLowest)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                comment.user?.fullName ?: comment.user?.username ?: "",
                style = MaterialTheme.typography.labelMedium,
                color = c.primary,
            )
            if (editable)
                Icon(
                    Ic.Ellipsis,
                    stringResource(R.string.comments_change),
                    pressIcon { tray.open(anchor.rect) { CommentTray(comment, vm) } }.size(18.dp),
                    c.onSurfaceVariant,
                )
        }
        Text(comment.text, style = MaterialTheme.typography.bodyMedium.written)
    }
}

@Composable
private fun CommentTray(comment: Comment, vm: DishVm) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(comment.text) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    TrayPages(deleting, { if (it) 1 else 0 }) { confirm ->
        if (confirm)
            Confirm(
                stringResource(R.string.comments_delete_title),
                stringResource(R.string.comments_quote, comment.text.take(120)),
                stringResource(R.string.action_delete),
                back = { deleting = false },
            ) {
                vm.deleteComment(comment.id)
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
                    enabled = text.isNotBlank() && text.trim() != comment.text,
                    loading = busy,
                ) {
                    error = null
                    scope.launchBusy({ busy = it }) {
                        attempt { vm.editComment(comment.id, text.trim()) }
                            .onSuccess { tray.close() }
                            .onFailure { error = it.readable() }
                    }
                }
                MenuRow(Ic.Trash, stringResource(R.string.action_delete), c.error) {
                    deleting = true
                }
            }
    }
}
