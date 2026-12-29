package app.mealie.client.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Store
import app.mealie.client.data.attempt
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Content of a page that comes from the server. Stays available as long as the page is in the
 * stack, and quietly reloads when someone comes back to it.
 */
class Load<T : Any>(private val store: Store, private val fetch: suspend () -> T) : ViewModel() {
    var value by mutableStateOf<T?>(null)
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

    private var job: Job? = null

    init {
        viewModelScope.launch { store.recipesChanged.drop(1).collect { reload() } }
    }

    fun reload(): Job {
        job?.cancel()
        return viewModelScope
            .launch {
                attempt { fetch() }
                    .onSuccess {
                        value = it
                        error = null
                    }
                    .onFailure { error = it }
            }
            .also { job = it }
    }

    fun show(now: T) {
        job?.cancel()
        value = now
    }

    /** Shows [now] at once and returns to the old state if the server refuses. */
    fun change(now: T?, reload: Boolean = true, work: suspend () -> Unit) {
        val old = value
        if (now != null) show(now)
        viewModelScope.launch {
            attempt { work() }
                .onSuccess { if (reload) reload() }
                .onFailure {
                    if (now != null) value = old
                    store.fail(it)
                    reload()
                }
        }
    }
}

@Composable
fun <T : Any> rememberLoad(key: String, fetch: suspend MealieApi.() -> T): Load<T> {
    val app = LocalApp.current
    val load = viewModel(key = "load-$key") { Load(app.store) { app.api.fetch() } }
    LaunchedEffect(load) { load.reload() }
    return load
}

private enum class Stage {
    Loading,
    Failed,
    Ready,
}

/**
 * Page with header, loading state and error message. [content] fills the list once there is data.
 */
@Composable
fun <T : Any> LoadPage(
    title: String,
    load: Load<T>,
    list: LazyListState = rememberLazyListState(),
    space: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    overlay: @Composable BoxScope.() -> Unit = {},
    bottom: Dp = 40.dp,
    content: LazyListScope.(T) -> Unit,
) {
    val nav = LocalNav.current
    Pinned(title, list, onBack = onBack ?: { nav.back() }, actions = actions, overlay = overlay) {
        top ->
        val value = load.value
        AnimatedContent(
            when {
                value != null -> Stage.Ready
                load.error != null -> Stage.Failed
                else -> Stage.Loading
            },
            Modifier.fillMaxSize(),
            transitionSpec = { fadeIn(Springs.fade()) togetherWith fadeOut(Springs.fade()) },
            label = "load",
        ) { stage ->
            when {
                stage == Stage.Ready && value != null ->
                    LazyColumn(
                        Modifier.fillMaxSize().imePadding().navigationBarsPadding(),
                        list,
                        PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
                        verticalArrangement = Arrangement.spacedBy(space),
                    ) {
                        content(value)
                    }
                stage == Stage.Failed ->
                    Empty(
                        Ic.CloudOff,
                        stringResource(R.string.state_not_loaded),
                        load.error?.readable()?.text().orEmpty(),
                        Modifier.padding(top = top + 30.dp),
                        stringResource(R.string.action_retry),
                    ) {
                        load.reload()
                    }
                else -> Waiting(Modifier.padding(top = top + 90.dp))
            }
        }
    }
}

/** Spinner that only appears when it really takes a while, so nothing flashes up. */
@Composable
fun Waiting(modifier: Modifier = Modifier) {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(350)
        on = true
    }
    Box(modifier.fillMaxWidth(), Alignment.TopCenter) {
        AnimatedVisibility(on, enter = fadeIn(Springs.fade()), exit = fadeOut()) {
            Spinner(Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
        }
    }
}
