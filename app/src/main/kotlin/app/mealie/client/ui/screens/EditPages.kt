package app.mealie.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.copyText
import app.mealie.client.data.shareText
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Launches [work] with [busy] switched on and switches it off again however the work ends, also
 * when it is cancelled.
 */
internal fun CoroutineScope.launchBusy(busy: (Boolean) -> Unit, work: suspend () -> Unit) {
    busy(true)
    launch {
        try {
            work()
        } finally {
            busy(false)
        }
    }
}

/**
 * The way out of an editing page. While there are unsaved changes ([dirty]) it asks first, and so
 * does the system's back gesture.
 */
@Composable
internal fun leaveOrAsk(dirty: Boolean): () -> Unit {
    val nav = LocalNav.current
    val tray = LocalTray.current
    val leave: () -> Unit = {
        if (dirty)
            tray.confirm(null, txt(R.string.discard_title), null, txt(R.string.discard_action)) {
                nav.back()
            }
        else nav.back()
    }
    BackHandler(dirty && !tray.isOpen, leave)
    return leave
}

/** Search field above a list, with a button to clear it. */
@Composable
internal fun ListSearch(text: String, onChange: (String) -> Unit) {
    val clear: @Composable RowScope.() -> Unit = {
        Icon(
            Ic.X,
            stringResource(R.string.action_clear_input),
            pressIcon { onChange("") }.size(18.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Field(
        text,
        onChange,
        stringResource(R.string.action_search),
        Modifier.padding(bottom = 14.dp),
        Ic.Search,
        trailing = clear.takeIf { text.isNotEmpty() },
    )
}

/** Two buttons to pass [link] on: share it or copy it. */
@Composable
internal fun LinkButtons(link: String) {
    val app = LocalApp.current
    val context = LocalContext.current
    PillButton(stringResource(R.string.action_share_link), Modifier.fillMaxWidth(), Ic.Share) {
        shareText(context, link)
    }
    PillButton(
        stringResource(R.string.action_copy_link),
        Modifier.fillMaxWidth(),
        Ic.Copy,
        container = MaterialTheme.colorScheme.surfaceContainer,
        content = MaterialTheme.colorScheme.onSurface,
    ) {
        copyText(context, link)
        app.store.say(R.string.message_link_copied)
    }
}
