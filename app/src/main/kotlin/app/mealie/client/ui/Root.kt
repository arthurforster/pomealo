package app.mealie.client.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.mealie.client.MealieApp
import app.mealie.client.data.HomeNetwork
import app.mealie.client.data.HomeNetworkDenied
import app.mealie.client.data.ThemeMode
import app.mealie.client.data.Txt
import app.mealie.client.ui.components.EdgeVeil
import app.mealie.client.ui.components.TrayHost
import app.mealie.client.ui.components.TrayState
import app.mealie.client.ui.motion.OvershootFactory
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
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
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** Wechselt das Erscheinungsbild mit einer Kreisblende, die unter dem Finger beginnt. */
@Stable
class ThemeSwitch {
    var request: ((ThemeMode, Offset) -> Unit)? = null
}

val LocalThemeSwitch = staticCompositionLocalOf { ThemeSwitch() }

@Composable
fun Root(app: MealieApp, shared: SharedInput?, onSharedUsed: () -> Unit) {
    val mode by app.session.theme.collectAsStateWithLifecycle()
    val loggedIn by app.session.loggedIn.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val hole = remember { Animatable(0f) }
    val switch = remember { ThemeSwitch() }
    val system = isSystemInDarkTheme()
    fun dark(m: ThemeMode) =
        when (m) {
            ThemeMode.System -> system
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
    val run = remember {
        object {
            var job: Job? = null
            var wanted = mode
        }
    }
    switch.request = { m, at ->
        // Jeder Tipp zählt, auch mitten in der Blende: Dann beginnt die nächste beim gerade
        // sichtbaren Bild.
        if (m != run.wanted) {
            run.wanted = m
            if (dark(m) == dark(app.session.theme.value)) app.session.setTheme(m)
            else {
                run.job?.cancel()
                run.job = scope.launch {
                    old = activity?.window?.snapshot()
                    origin = at
                    hole.snapTo(0f)
                    app.session.setTheme(run.wanted)
                    hole.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
                    old = null
                }
            }
        }
    }

    MealieTheme(mode) {
        CompositionLocalProvider(
            LocalApp provides app,
            LocalOverscrollFactory provides OvershootFactory,
            LocalThemeSwitch provides switch,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    androidx.compose.animation.AnimatedContent(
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
                old?.let { bmp ->
                    val path = remember { Path() }
                    Image(
                        bmp,
                        null,
                        Modifier.fillMaxSize().drawWithContent {
                            val r =
                                hypot(
                                    maxOf(origin.x, size.width - origin.x),
                                    maxOf(origin.y, size.height - origin.y),
                                ) * hole.value
                            path.rewind()
                            path.addOval(androidx.compose.ui.geometry.Rect(origin, r))
                            clipPath(path, ClipOp.Difference) { this@drawWithContent.drawContent() }
                        },
                    )
                }
            }
        }
    }
}

private suspend fun Window.snapshot(): ImageBitmap? = suspendCancellableCoroutine { c ->
    val v = decorView
    val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
    PixelCopy.request(
        this,
        b,
        { r -> c.resume(if (r == PixelCopy.SUCCESS) b.asImageBitmap() else null) },
        Handler(Looper.getMainLooper()),
    )
}

private fun dishIn(): ContentTransform =
    fadeIn(Springs.calm()) togetherWith
        (fadeOut(Springs.calm(), 0.4f) + scaleOut(Springs.smooth(), 0.95f))

/**
 * Das Rezept wächst selbst aus seiner Karte und schrumpft dorthin zurück; die Seite darunter steht
 * dabei still.
 */
private val dish =
    NavDisplay.transitionSpec {
        EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
    } +
        NavDisplay.popTransitionSpec {
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
        } +
        NavDisplay.predictivePopTransitionSpec {
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
        }

private fun dishOut(): ContentTransform =
    (fadeIn(Springs.calm(), 0.4f) + scaleIn(Springs.smooth(), 0.95f)) togetherWith
        fadeOut(Springs.calm())

private fun pushIn(): ContentTransform =
    (slideInHorizontally(Springs.offset) { ahead * it / 3 } + fadeIn(Springs.fade())) togetherWith
        (slideOutHorizontally(Springs.offset) { -ahead * it / 6 } + fadeOut(Springs.fade()))

private fun pushOut(): ContentTransform =
    (slideInHorizontally(Springs.offset) { -ahead * it / 6 } + fadeIn(Springs.fade())) togetherWith
        (slideOutHorizontally(Springs.offset) { ahead * it / 3 } + fadeOut(Springs.fade()))

private fun riseIn(): ContentTransform =
    (slideInVertically(Springs.offset) { it } + fadeIn(Springs.fade())) togetherWith
        (scaleOut(Springs.smooth(), 0.92f) + fadeOut(Springs.calm(), 0.3f))

private fun riseOut(): ContentTransform =
    (scaleIn(Springs.smooth(), 0.92f) + fadeIn(Springs.calm(), 0.3f)) togetherWith
        (slideOutVertically(Springs.offset) { it } + fadeOut(Springs.calm()))

private val push =
    NavDisplay.transitionSpec { pushIn() } +
        NavDisplay.popTransitionSpec { pushOut() } +
        NavDisplay.predictivePopTransitionSpec { pushOut() }
private val rise =
    NavDisplay.transitionSpec { riseIn() } +
        NavDisplay.popTransitionSpec { riseOut() } +
        NavDisplay.predictivePopTransitionSpec { riseOut() }

@Composable
private fun Main(app: MealieApp, sharedInput: SharedInput?, onSharedUsed: () -> Unit) {
    val stack = rememberNavBackStack(Route.Home)
    val nav = remember(stack) { Navigator(stack) }
    val scope = rememberCoroutineScope()
    val tray = remember { TrayState() }
    val haze = rememberHazeState()
    var tab by rememberSaveable { mutableStateOf(Tab.Recipes) }
    val top = stack.lastOrNull()
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    val import by app.imports.state.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<Txt?>(null) }

    LaunchedEffect(Unit) { app.store.refreshProfile() }
    // Unterwegs angemeldet, jetzt im Heimnetz: spätestens hier braucht die App die Erlaubnis.
    val homeAccess = rememberHomeAccess()
    var asked by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        val j = scope.launch {
            val base = app.session.baseUrl ?: return@launch
            if (asked || !HomeNetwork.blocks(app, base)) return@launch
            asked = true
            if (homeAccess()) app.store.reloadAll() else app.store.fail(HomeNetworkDenied())
        }
        onPauseOrDispose { if (!asked) j.cancel() }
    }
    LaunchedEffect(Unit) { app.store.messages.collect { message = it } }
    LaunchedEffect(message) {
        if (message != null) {
            delay(3200)
            message = null
        }
    }
    LaunchedEffect(sharedInput) {
        if (sharedInput != null) {
            tray.open { CreateTray(sharedInput) }
            onSharedUsed()
        }
    }

    CompositionLocalProvider(LocalTray provides tray, LocalNav provides nav) {
        Box(Modifier.fillMaxSize()) {
            SharedTransitionLayout(Modifier.fillMaxSize().hazeSource(haze)) {
                CompositionLocalProvider(LocalShared provides this) {
                    NavDisplay(
                        backStack = stack,
                        onBack = { nav.back() },
                        entryDecorators =
                            listOf(
                                rememberSaveableStateHolderNavEntryDecorator(),
                                rememberViewModelStoreNavEntryDecorator(),
                            ),
                        transitionSpec = { dishIn() },
                        popTransitionSpec = { dishOut() },
                        predictivePopTransitionSpec = { dishOut() },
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
            // Beim Tippen macht das Dock der Tastatur Platz.
            val ime = WindowInsets.ime
            val density = LocalDensity.current
            val typing by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
            AnimatedVisibility(
                top == Route.Home && !typing,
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
                val hideTimers = top is Route.Cook
                Island(
                    message,
                    import,
                    showImport = !tray.isOpen,
                    timers = if (hideTimers) emptyList() else timers,
                    onImport = { a -> tray.open(a.rect) { CreateTray(null) } },
                    onTimers = { a -> tray.open(a.rect) { TimersTray() } },
                    haze,
                    Modifier.padding(bottom = if (top is Route.Dish) 74.dp else 0.dp),
                )
                AnimatedVisibility(
                    top == Route.Home && !typing,
                    enter = slideInVertically(Springs.offset) { it * 2 } + fadeIn(Springs.fade()),
                    exit = slideOutVertically(Springs.offset) { it * 2 } + fadeOut(Springs.calm()),
                ) {
                    val tint = MaterialTheme.colorScheme.primary
                    Dock(
                        tab,
                        { tab = it },
                        { if (it == Tab.Recipes) nav.go(Route.Search) },
                        { a -> tray.open(a.rect, tint) { CreateTray(null) } },
                        haze,
                    )
                }
            }
            TrayHost(tray, haze)
        }
    }
}
