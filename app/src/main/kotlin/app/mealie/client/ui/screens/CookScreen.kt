package app.mealie.client.ui.screens

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.Recipe
import app.mealie.client.data.attempt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.Seeds
import app.mealie.client.ui.components.Stars
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.Confetti
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.lerp
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.rememberSlosh
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.rememberNow
import app.mealie.client.ui.theme.DishTheme
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.aura
import kotlin.math.absoluteValue
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cook mode: one step per page, large text, timers, and the screen stays on. */
@Composable
fun CookScreen(route: Route.Cook) {
    val app = LocalApp.current
    val loaded by
        produceState(app.store.cachedRecipe(route.slug)) {
            if (value == null) value = attempt { app.store.recipe(route.slug) }.getOrNull()
        }
    val activity = LocalActivity.current
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val recipe = loaded
    DishTheme(recipe?.let { Seeds[it.id] }) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (recipe != null) Cooking(recipe, route.scale)
        }
    }
}

/** Page and swipe distance in one number: 1.5 is halfway between the second and third page. */
private val PagerState.position
    get() = currentPage + currentPageOffsetFraction

@Composable
private fun Cooking(recipe: Recipe, scale: Double) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    val steps = recipe.recipeInstructions
    // The last page is the finish.
    val pager = rememberPagerState { steps.size + 1 }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val slosh = rememberSlosh(true)
    var party by remember { mutableIntStateOf(0) }
    fun goTo(page: Int) {
        scope.launch { pager.animateScrollToPage(page, animationSpec = Springs.smooth()) }
    }

    LaunchedEffect(pager) {
        // Swiping passes its momentum on to the liquid in the timer.
        var last = 0f
        snapshotFlow { pager.position }
            .collect { position ->
                slosh.kick((position - last) * 7f)
                last = position
            }
    }
    LaunchedEffect(pager) {
        var first = true
        snapshotFlow { pager.currentPage }
            .collect {
                if (!first) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                first = false
            }
    }

    Column(
        Modifier.fillMaxSize()
            .aura(c.primary, 0.20f, 0.5f)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        CookTopBar(recipe, scale, pager)
        HorizontalPager(
            pager,
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            beyondViewportPageCount = 1,
        ) { page ->
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        // The cards sit as if on a turntable: smaller and slightly tilted at the
                        // sides.
                        val offset = pager.offset(page)
                        val distance = offset.absoluteValue.coerceIn(0f, 1f)
                        val zoom = lerp(1f, 0.90f, distance)
                        scaleX = zoom
                        scaleY = zoom
                        rotationZ = -offset.coerceIn(-1f, 1f) * 3.5f * ahead
                        alpha = lerp(1f, 0.55f, distance)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        if (page == steps.size) c.primaryContainer else c.surfaceContainerLowest
                    )
            ) {
                if (page < steps.size)
                    CookStep(
                        page,
                        steps[page],
                        recipe,
                        scale,
                        slosh,
                        active = (pager.currentPage - page).absoluteValue <= 1,
                    )
                else
                    Finish(recipe, party > 0) {
                        party++
                        app.scope.launch {
                            attempt { app.store.cooked(recipe.id, recipe.slug) }
                                .onFailure(app.store::fail)
                        }
                    }
            }
        }
        OtherTimers(recipe, pager, ::goTo)
        PageButtons(pager, steps.size, ::goTo) { nav.back() }
    }
    Confetti(
        party,
        listOf(c.primary, c.secondary, c.tertiary, c.tertiaryContainer, c.primaryContainer),
    )
}

/** Close, progress and the list of all ingredients. */
@Composable
private fun CookTopBar(recipe: Recipe, scale: Double, pager: PagerState) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        RoundButton(Ic.X, stringResource(R.string.cook_close)) { nav.back() }
        Row(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
            recipe.recipeInstructions.indices.forEach {
                ProgressSegment(it, pager, Modifier.weight(1f))
            }
        }
        val anchor = remember { Anchor() }
        RoundButton(
            Ic.ListChecks,
            stringResource(R.string.cook_all_ingredients),
            Modifier.anchor(anchor),
        ) {
            tray.open(anchor.rect) { AllIngredients(recipe, scale) }
        }
    }
}

/** One step in the progress bar. It fills continuously as the pages are swiped. */
@Composable
private fun ProgressSegment(index: Int, pager: PagerState, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Spacer(
        modifier.height(6.dp).drawBehind {
            val filled = (pager.position - index + 1f).coerceIn(0f, 1f)
            val corner = CornerRadius(size.height / 2)
            drawRoundRect(c.surfaceContainerHighest, cornerRadius = corner)
            if (filled > 0f) {
                val width = (size.width * filled).coerceAtLeast(size.height)
                drawRoundRect(
                    c.primary,
                    Offset(fromStart(0f, width), 0f),
                    Size(width, size.height),
                    corner,
                )
            }
        }
    )
}

/** Keeps the timers of the other steps within reach. */
@Composable
private fun OtherTimers(recipe: Recipe, pager: PagerState, goTo: (page: Int) -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    val now = rememberNow(timers.isNotEmpty())
    val others = timers.filterNot { it.key.startsWith("${recipe.slug}-${pager.currentPage}-") }
    AnimatedVisibility(
        others.isNotEmpty(),
        enter = expandVertically(Springs.size) + fadeIn(),
        exit = shrinkVertically(Springs.size) + fadeOut(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            others.take(3).forEach { timer ->
                key(timer.id) {
                    val anchor = remember { Anchor() }
                    TimerPill(timer, now, Modifier.anchor(anchor)) {
                        // The timer may also belong to another recipe.
                        val step =
                            recipe.recipeInstructions.indices.firstOrNull {
                                timer.key.startsWith("${recipe.slug}-$it-")
                            }
                        if (step != null && step != pager.currentPage) goTo(step)
                        else tray.open(anchor.rect) { TimersTray() }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerPill(timer: CookTimer, now: Long, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val done = timer.done(now)
    val background by
        animateColorAsState(
            if (done) c.secondaryContainer else c.surfaceContainerLowest,
            Springs.fade(),
            label = "t",
        )
    Row(
        modifier
            .pressable(onClick = onClick)
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(Ic.Timer, null, Modifier.size(16.dp), c.primary)
        MorphText(
            if (done) stringResource(R.string.timer_finished)
            else Durations.clock((timer.leftMillis(now) + 999) / 1000),
            style = NumberStyle.copy(fontSize = 15.sp),
            mode = MorphMode.Digits,
        )
    }
}

/** Previous and next. On the last page the button leads back to the recipe. */
@Composable
private fun PageButtons(
    pager: PagerState,
    stepCount: Int,
    goTo: (page: Int) -> Unit,
    onClose: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(10.dp)) {
        AnimatedVisibility(pager.targetPage > 0) {
            RoundButton(Ic.ArrowLeft, stringResource(R.string.cook_previous), size = 56.dp) {
                goTo(pager.currentPage - 1)
            }
        }
        val last = pager.targetPage >= stepCount
        PillButton(
            when {
                last -> stringResource(R.string.cook_to_recipe)
                pager.targetPage == stepCount - 1 -> stringResource(R.string.cook_almost)
                else -> stringResource(R.string.cook_next)
            },
            Modifier.weight(1f),
            height = 56.dp,
            container = if (last) c.surfaceContainerHighest else c.primary,
            content = if (last) c.onSurface else c.onPrimary,
        ) {
            if (last) onClose() else goTo(pager.currentPage + 1)
        }
    }
}

/** The last page: hold the button to finish, then rate the dish. */
@Composable
private fun Finish(recipe: Recipe, done: Boolean, onDone: () -> Unit) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val ratings by app.store.ratings.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().padding(30.dp),
        Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        MorphText(
            if (done) stringResource(R.string.cook_enjoy)
            else stringResource(R.string.cook_all_done),
            style = MaterialTheme.typography.displaySmall,
            color = c.onPrimaryContainer,
        )
        Text(
            if (done) stringResource(R.string.cook_how_was_it)
            else stringResource(R.string.cook_hold),
            style = MaterialTheme.typography.bodyLarge,
            color = c.onPrimaryContainer.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
        if (done) {
            val pop = remember { Animatable(0.4f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
            Stars(
                ratings[recipe.id] ?: 0.0,
                { app.store.rate(recipe.id, recipe.slug, it.toDouble()) },
                Modifier.graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
                50.dp,
                c.primary,
            )
        } else HoldButton(stringResource(R.string.cook_finish), onDone)
    }
}

/**
 * Fires after being held down: colour flows in and the haptic ticks close up until it is full. For
 * screen readers it is an ordinary button named [label].
 */
@Composable
private fun HoldButton(label: String, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onDone)
    suspend fun fill() {
        val left = ((1f - hold.value) * 950).toInt()
        hold.animateTo(1f, tween(left, easing = LinearEasing))
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        finish()
    }
    suspend fun tick() {
        var gap = 130L
        while (true) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            delay(gap)
            gap = (gap * 0.86f).toLong().coerceAtLeast(28)
        }
    }
    Box(
        Modifier.semantics {
                onClick(label) {
                    finish()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val filling = scope.launch { fill() }
                    val ticking = scope.launch { tick() }
                    waitForUpOrCancellation()
                    ticking.cancel()
                    if (hold.value < 1f) {
                        filling.cancel()
                        scope.launch { hold.animateTo(0f, Springs.bouncy()) }
                    }
                }
            }
            .graphicsLayer {
                val held = hold.value
                val zoom = 1f - 0.08f * held
                scaleX = zoom
                scaleY = zoom
                // The closer to the goal, the more the button trembles.
                translationX = sin(held * 90f) * held * 4.dp.toPx()
            }
            .size(168.dp)
            .clip(CircleShape)
            .background(c.onPrimaryContainer.copy(alpha = 0.12f))
            .drawBehind {
                drawCircle(
                    c.primary,
                    size.minDimension / 2 * hold.value.coerceIn(0f, 1f),
                    Offset(size.width / 2, size.height / 2),
                )
            },
        Alignment.Center,
    ) {
        Icon(Ic.ChefHat, null, Modifier.size(62.dp), c.onPrimaryContainer)
    }
}

@Composable
private fun AllIngredients(recipe: Recipe, scale: Double) {
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.cook_ingredients))
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
            recipe.recipeIngredient.forEach { ingredient ->
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), Arrangement.SpaceBetween) {
                    Text(
                        ingredient.label,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge.written,
                    )
                    Text(
                        ingredient.amount(scale),
                        style = NumberStyle.copy(fontSize = 16.sp).written,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
