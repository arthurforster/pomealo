package app.mealie.client.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.mealie.client.MealieApp
import app.mealie.client.data.HomeNetwork
import app.mealie.client.data.HomeNetworkDenied
import app.mealie.client.data.Txt
import app.mealie.client.ui.components.EdgeVeil
import app.mealie.client.ui.components.TrayHost
import app.mealie.client.ui.components.TrayState
import app.mealie.client.ui.motion.OvershootFactory
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.screens.AiScreen
import app.mealie.client.ui.screens.BookScreen
import app.mealie.client.ui.screens.CookScreen
import app.mealie.client.ui.screens.CreateTray
import app.mealie.client.ui.screens.DishScreen
import app.mealie.client.ui.screens.EditScreen
import app.mealie.client.ui.screens.FinderScreen
import app.mealie.client.ui.screens.HomeScreen
import app.mealie.client.ui.screens.LoginScreen
import app.mealie.client.ui.screens.PanelScreen
import app.mealie.client.ui.screens.SearchScreen
import app.mealie.client.ui.screens.SharedInput
import app.mealie.client.ui.screens.TimersTray
import app.mealie.client.ui.theme.MealieTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun Root(app: MealieApp, shared: SharedInput?, onSharedUsed: () -> Unit) {
    val mode by app.session.theme.collectAsStateWithLifecycle()
    val loggedIn by app.session.loggedIn.collectAsStateWithLifecycle()
    val switch = remember { ThemeSwitch() }
    val reveal = rememberThemeReveal(app.session, mode, switch)

    MealieTheme(mode) {
        CompositionLocalProvider(
            LocalApp provides app,
            LocalOverscrollFactory provides OvershootFactory,
            LocalThemeSwitch provides switch,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    AnimatedContent(
                        loggedIn,
                        label = "auth",
                        transitionSpec = {
                            (fadeIn(Springs.calm()) + scaleIn(Springs.smooth(), 0.94f)) togetherWith
                                (fadeOut(Springs.fade()) + scaleOut(Springs.smooth(), 1.08f))
                        },
                    ) {
                        if (it) Main(app, shared, onSharedUsed) else LoginScreen()
                    }
                }
                OldAppearance(reveal)
            }
        }
    }
}

@Composable
private fun Main(app: MealieApp, sharedInput: SharedInput?, onSharedUsed: () -> Unit) {
    val stack = rememberNavBackStack(Route.Home)
    val nav = remember(stack) { Navigator(stack) }
    val tray = remember { TrayState() }
    val haze = rememberHazeState()
    var tab by rememberSaveable { mutableStateOf(Tab.Recipes) }

    LaunchedEffect(Unit) { app.store.refreshProfile() }
    HomeNetworkRequest(app)
    val message = rememberMessage(app)
    LaunchedEffect(sharedInput) {
        if (sharedInput != null) {
            tray.open { CreateTray(sharedInput) }
            onSharedUsed()
        }
    }

    CompositionLocalProvider(LocalTray provides tray, LocalNav provides nav) {
        Box(Modifier.fillMaxSize()) {
            Pages(stack, nav, tab, Modifier.fillMaxSize().hazeSource(haze))
            FloatingControls(app, stack.lastOrNull(), tab, { tab = it }, message, haze)
            TrayHost(tray, haze)
        }
    }
}

/**
 * Someone who signed in on the road and is on the home network now: this is the latest point at
 * which the app needs the permission for it. Asks once.
 */
@Composable
private fun HomeNetworkRequest(app: MealieApp) {
    val scope = rememberCoroutineScope()
    val homeAccess = rememberHomeAccess()
    var asked by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        val job = scope.launch {
            val base = app.session.baseUrl ?: return@launch
            if (asked || !HomeNetwork.blocks(app, base)) return@launch
            asked = true
            if (homeAccess()) app.store.reloadAll() else app.store.fail(HomeNetworkDenied())
        }
        // The system dialog pauses the app too, so once it is open the job has to keep waiting.
        onPauseOrDispose { if (!asked) job.cancel() }
    }
}

@Composable
private fun Pages(
    stack: NavBackStack<NavKey>,
    nav: Navigator,
    tab: Tab,
    modifier: Modifier = Modifier,
) {
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(LocalShared provides this) {
            NavDisplay(
                backStack = stack,
                onBack = { nav.back() },
                entryDecorators =
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                transitionSpec = { defaultIn() },
                popTransitionSpec = { defaultOut() },
                predictivePopTransitionSpec = { defaultOut() },
                entryProvider =
                    entryProvider<NavKey> {
                        entry<Route.Home> { HomeScreen(tab) }
                        entry<Route.Dish>(metadata = dish) { DishScreen(it) }
                        entry<Route.Search> { SearchScreen() }
                        entry<Route.Cook>(metadata = rise) { CookScreen(it) }
                        entry<Route.Edit>(metadata = rise) { EditScreen(it) }
                        entry<Route.Finder>(metadata = push) { FinderScreen() }
                        entry<Route.Ai>(metadata = push) { AiScreen() }
                        entry<Route.Panel>(metadata = push) { PanelScreen(it) }
                        entry<Route.Book>(metadata = push) { BookScreen(it) }
                    },
            )
        }
    }
}

/**
 * Everything that floats above the pages at the bottom: the island and, on the home page, the dock.
 */
@Composable
private fun BoxScope.FloatingControls(
    app: MealieApp,
    top: NavKey?,
    tab: Tab,
    onTab: (Tab) -> Unit,
    message: Txt?,
    haze: HazeState,
) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    val import by app.imports.state.collectAsStateWithLifecycle()
    // While typing, the dock makes room for the keyboard.
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val typing by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    val showDock = top == Route.Home && !typing

    AnimatedVisibility(
        showDock,
        Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(Springs.fade()),
        exit = fadeOut(Springs.fade()),
    ) {
        EdgeVeil()
    }
    Column(
        Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterHorizontally,
    ) {
        Island(
            message,
            import,
            showImport = !tray.isOpen,
            // The cooking page shows its timers itself.
            timers = if (top is Route.Cook) emptyList() else timers,
            onImport = { tray.open(it.rect) { CreateTray(null) } },
            onTimers = { tray.open(it.rect) { TimersTray() } },
            haze,
            Modifier.padding(bottom = if (top is Route.Dish) 74.dp else 0.dp),
        )
        AnimatedVisibility(
            showDock,
            enter = slideInVertically(Springs.offset) { it * 2 } + fadeIn(Springs.fade()),
            exit = slideOutVertically(Springs.offset) { it * 2 } + fadeOut(Springs.calm()),
        ) {
            val tint = MaterialTheme.colorScheme.primary
            Dock(
                tab,
                onTab,
                onAgain = { if (it == Tab.Recipes) nav.go(Route.Search) },
                onCreate = { tray.open(it.rect, tint) { CreateTray(null) } },
                haze,
            )
        }
    }
}

/** The latest message from the store, for as long as it should be visible. */
@Composable
private fun rememberMessage(app: MealieApp): Txt? {
    var message by remember { mutableStateOf<Txt?>(null) }
    LaunchedEffect(Unit) { app.store.messages.collect { message = it } }
    LaunchedEffect(message) {
        if (message != null) {
            delay(3200)
            message = null
        }
    }
    return message
}
