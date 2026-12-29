package app.mealie.client.ui.screens

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import app.mealie.client.data.Durations
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.data.Step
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
import app.mealie.client.ui.motion.LiquidDial
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.SloshState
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CookScreen(route: Route.Cook) {
    val app = LocalApp.current
    val r by
        produceState(app.store.cachedRecipe(route.slug)) {
            if (value == null) value = runCatching { app.store.recipe(route.slug) }.getOrNull()
        }
    val activity = LocalActivity.current
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val recipe = r
    DishTheme(recipe?.let { Seeds[it.id] }) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (recipe != null) Cooking(recipe, route.scale)
        }
    }
}

@Composable
private fun Cooking(r: Recipe, scale: Double) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val steps = r.recipeInstructions
    val pager = rememberPagerState { steps.size + 1 }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val slosh = rememberSlosh(true)
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    var party by remember { mutableIntStateOf(0) }

    LaunchedEffect(pager) {
        // Wischen überträgt Schwung auf die Flüssigkeit im Timer.
        var last = 0f
        snapshotFlow { pager.currentPage + pager.currentPageOffsetFraction }
            .collect { p ->
                slosh.kick((p - last) * 7f)
                last = p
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
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            RoundButton(Ic.X, stringResource(R.string.cook_close)) { nav.back() }
            // Fortschritt: jedes Segment füllt sich stufenlos mit der Wischbewegung.
            Row(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
                steps.indices.forEach { i ->
                    Spacer(
                        Modifier.weight(1f).height(6.dp).drawBehind {
                            val p =
                                (pager.currentPage + pager.currentPageOffsetFraction - i + 1f)
                                    .coerceIn(0f, 1f)
                            drawRoundRect(
                                c.surfaceContainerHighest,
                                cornerRadius = CornerRadius(size.height / 2),
                            )
                            if (p > 0f) {
                                val w = (size.width * p).coerceAtLeast(size.height)
                                drawRoundRect(
                                    c.primary,
                                    Offset(fromStart(0f, w), 0f),
                                    Size(w, size.height),
                                    CornerRadius(size.height / 2),
                                )
                            }
                        }
                    )
                }
            }
            val a = remember { Anchor() }
            RoundButton(
                Ic.ListChecks,
                stringResource(R.string.cook_all_ingredients),
                Modifier.anchor(a),
            ) {
                tray.open(a.rect) { AllIngredients(r, scale) }
            }
        }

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
                        // Karten liegen wie auf einem Drehteller: außen kleiner, leicht gekippt.
                        val o = pager.offset(page)
                        val a = o.absoluteValue.coerceIn(0f, 1f)
                        val s = lerp(1f, 0.90f, a)
                        scaleX = s
                        scaleY = s
                        rotationZ = -o.coerceIn(-1f, 1f) * 3.5f * ahead
                        alpha = lerp(1f, 0.55f, a)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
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
                        r,
                        scale,
                        slosh,
                        active = (pager.currentPage - page).absoluteValue <= 1,
                    )
                else
                    Finish(r, party > 0) {
                        party++
                        app.scope.launch {
                            runCatching { app.store.cooked(r.id, r.slug) }
                                .onFailure(app.store::fail)
                        }
                    }
            }
        }

        // Timer der übrigen Schritte bleiben erreichbar.
        val now = rememberNow(timers.isNotEmpty())
        val elsewhere = timers.filterNot { it.key.startsWith("${r.slug}-${pager.currentPage}-") }
        AnimatedVisibility(
            elsewhere.isNotEmpty(),
            enter = androidx.compose.animation.expandVertically(Springs.size) + fadeIn(),
            exit = androidx.compose.animation.shrinkVertically(Springs.size) + fadeOut(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                elsewhere.take(3).forEach { t ->
                    androidx.compose.runtime.key(t.id) {
                        val a = remember { Anchor() }
                        val done = t.done(now)
                        val bg by
                            animateColorAsState(
                                if (done) c.secondaryContainer else c.surfaceContainerLowest,
                                Springs.fade(),
                                label = "t",
                            )
                        Row(
                            Modifier.anchor(a)
                                .pressable {
                                    val i =
                                        steps.indices.firstOrNull {
                                            t.key.startsWith("${r.slug}-$it-")
                                        }
                                    if (i != null && i != pager.currentPage)
                                        scope.launch {
                                            pager.animateScrollToPage(
                                                i,
                                                animationSpec = Springs.smooth(),
                                            )
                                        }
                                    else tray.open(a.rect) { TimersTray() }
                                }
                                .clip(CircleShape)
                                .background(bg)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            Arrangement.spacedBy(8.dp),
                            Alignment.CenterVertically,
                        ) {
                            Icon(Ic.Timer, null, Modifier.size(16.dp), c.primary)
                            MorphText(
                                if (done) stringResource(R.string.timer_finished)
                                else Durations.clock((t.leftMillis(now) + 999) / 1000),
                                style = NumberStyle.copy(fontSize = 15.sp),
                                mode = MorphMode.Digits,
                            )
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(10.dp)) {
            AnimatedVisibility(pager.targetPage > 0) {
                RoundButton(Ic.ArrowLeft, stringResource(R.string.cook_previous), size = 56.dp) {
                    scope.launch {
                        pager.animateScrollToPage(
                            pager.currentPage - 1,
                            animationSpec = Springs.smooth(),
                        )
                    }
                }
            }
            val last = pager.targetPage >= steps.size
            PillButton(
                if (last) stringResource(R.string.cook_to_recipe)
                else if (pager.targetPage == steps.size - 1) stringResource(R.string.cook_almost)
                else stringResource(R.string.cook_next),
                Modifier.weight(1f),
                height = 56.dp,
                container = if (last) c.surfaceContainerHighest else c.primary,
                content = if (last) c.onSurface else c.onPrimary,
            ) {
                if (last) nav.back()
                else
                    scope.launch {
                        pager.animateScrollToPage(
                            pager.currentPage + 1,
                            animationSpec = Springs.smooth(),
                        )
                    }
            }
        }
    }
    Confetti(
        party,
        listOf(c.primary, c.secondary, c.tertiary, c.tertiaryContainer, c.primaryContainer),
    )
}

@Composable
private fun CookStep(
    i: Int,
    s: Step,
    r: Recipe,
    scale: Double,
    slosh: SloshState,
    active: Boolean,
) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val ask = rememberNotificationAsk()
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    val prefix = "${r.slug}-$i-"
    val label = s.summary?.takeIf { it.isNotBlank() } ?: stringResource(R.string.cook_step, i + 1)
    val seconds =
        remember(s) { s.durationSeconds ?: Durations.findIn(s.text).firstOrNull()?.second }
    val timer = timers.firstOrNull { it.key.startsWith(prefix) }
    fun start(sec: Long) {
        ask()
        app.timers.start("$prefix$sec", label, r.name, sec)
        slosh.kick(5f)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(26.dp),
        Arrangement.spacedBy(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                Quantities.number(i + 1.0, 0),
                style =
                    MaterialTheme.typography.displayLarge.copy(
                        fontSize = 64.sp,
                        lineHeight = 68.sp,
                    ),
                color = c.primary,
            )
            if (!s.title.isNullOrBlank())
                Text(
                    s.title,
                    Modifier.padding(bottom = 12.dp),
                    c.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                )
        }
        if (!s.summary.isNullOrBlank())
            Text(s.summary, style = MaterialTheme.typography.headlineLarge.written)
        StepText(
            s.text,
            MaterialTheme.typography.bodyLarge.copy(fontSize = 21.sp, lineHeight = 32.sp).written,
        ) { sec, _ ->
            start(sec)
        }

        StepImages(s.text)
        val notes =
            remember(s, r) {
                s.noteReferences.mapNotNull { ref ->
                    r.notes.firstOrNull {
                        it.referenceId != null && it.referenceId == ref.referenceId
                    }
                }
            }
        notes.forEach { n ->
            Column(
                Modifier.fillMaxWidth()
                    .background(c.tertiaryContainer, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                Arrangement.spacedBy(3.dp),
            ) {
                if (n.title.isNotBlank())
                    Text(
                        n.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onTertiaryContainer,
                    )
                Text(
                    n.text,
                    style = MaterialTheme.typography.bodyLarge.written,
                    color = c.onTertiaryContainer,
                )
            }
        }
        val refs =
            remember(s, r) {
                s.ingredientReferences.mapNotNull { ref ->
                    r.recipeIngredient.firstOrNull { it.referenceId == ref.referenceId }
                }
            }
        if (refs.isNotEmpty())
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                refs.forEach {
                    Row(
                        Modifier.background(c.surfaceContainer, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        Arrangement.spacedBy(7.dp),
                    ) {
                        val a = it.amount(scale)
                        if (a.isNotEmpty())
                            Text(
                                a,
                                style = NumberStyle.copy(fontSize = 15.sp).written,
                                color = c.onSurface,
                            )
                        Text(
                            it.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurface,
                        )
                    }
                }
            }

        if (seconds != null || timer != null) {
            val now = rememberNow(active && timer != null && !timer.paused)
            val done = timer?.done(now) == true
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                Arrangement.spacedBy(14.dp),
                Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.pressable(
                        scale = 0.95f,
                        haptic = HapticFeedbackType.Confirm,
                        label = stringResource(R.string.cook_timer_label),
                    ) {
                        when {
                            timer == null -> start(seconds!!)
                            done -> app.timers.remove(timer.id)
                            else -> {
                                app.timers.toggle(timer.id)
                                slosh.kick(3.5f)
                            }
                        }
                    },
                    Alignment.Center,
                ) {
                    LiquidDial(
                        {
                            if (timer == null || done) 1f
                            else timer.leftMillis() / timer.total.toFloat()
                        },
                        slosh,
                        if (done) c.secondary else c.primary,
                        c.surfaceContainerHigh,
                        Modifier.size(224.dp),
                        11f,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MorphText(
                            if (done) stringResource(R.string.timer_finished)
                            else
                                Durations.clock(
                                    timer?.let { (it.leftMillis(now) + 999) / 1000 } ?: seconds!!
                                ),
                            style =
                                NumberStyle.copy(
                                    fontSize =
                                        if ((timer?.total ?: (seconds!! * 1000)) >= 3_600_000) 38.sp
                                        else 50.sp
                                ),
                            mode = MorphMode.Digits,
                        )
                        MorphText(
                            when {
                                timer == null -> stringResource(R.string.cook_timer_start)
                                done -> stringResource(R.string.cook_timer_stop)
                                timer.paused -> stringResource(R.string.cook_timer_paused)
                                else -> stringResource(R.string.cook_timer_pause)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = c.onSurfaceVariant,
                        )
                    }
                }
                AnimatedVisibility(
                    timer != null && !done,
                    enter = fadeIn() + scaleIn(Springs.bouncy()),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            stringResource(R.string.timer_add_minute),
                            height = 46.dp,
                            container = c.surfaceContainerHigh,
                            content = c.onSurface,
                        ) {
                            timer?.let { app.timers.addMinute(it.id) }
                            slosh.kick(-5f)
                        }
                        PillButton(
                            stringResource(R.string.action_cancel),
                            height = 46.dp,
                            container = c.surfaceContainerHigh,
                            content = c.onSurface,
                        ) {
                            timer?.let { app.timers.remove(it.id) }
                        }
                    }
                }
            }
        }
    }
}

/** Abschluss: gedrückt halten, die Farbe läuft ein, die Haptik verdichtet sich – dann Konfetti. */
@Composable
private fun Finish(r: Recipe, done: Boolean, onDone: () -> Unit) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val ratings by app.store.ratings.collectAsStateWithLifecycle()
    val hold = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val finish by rememberUpdatedState(onDone)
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
                ratings[r.id] ?: 0.0,
                { app.store.rate(r.id, r.slug, it.toDouble()) },
                Modifier.graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
                50.dp,
                c.primary,
            )
        } else {
            val words = stringResource(R.string.cook_finish)
            Box(
                Modifier.semantics {
                        onClick(words) {
                            finish()
                            true
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown()
                            val fill: Job = scope.launch {
                                hold.animateTo(
                                    1f,
                                    tween(((1f - hold.value) * 950).toInt(), easing = LinearEasing),
                                )
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                finish()
                            }
                            val ticks = scope.launch {
                                var gap = 130L
                                while (true) {
                                    haptics.performHapticFeedback(
                                        HapticFeedbackType.SegmentFrequentTick
                                    )
                                    delay(gap)
                                    gap = (gap * 0.86f).toLong().coerceAtLeast(28)
                                }
                            }
                            waitForUpOrCancellation()
                            ticks.cancel()
                            if (hold.value < 1f) {
                                fill.cancel()
                                scope.launch { hold.animateTo(0f, Springs.bouncy()) }
                            }
                        }
                    }
                    .graphicsLayer {
                        val h = hold.value
                        val s = 1f - 0.08f * h
                        scaleX = s
                        scaleY = s
                        // Je näher am Ziel, desto mehr zittert der Knopf.
                        translationX = kotlin.math.sin(h * 90f) * h * 4.dp.toPx()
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
    }
}

@Composable
private fun AllIngredients(r: Recipe, scale: Double) {
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.cook_ingredients))
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
            r.recipeIngredient.forEach { i ->
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), Arrangement.SpaceBetween) {
                    Text(i.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        i.amount(scale),
                        style = NumberStyle.copy(fontSize = 16.sp).written,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
