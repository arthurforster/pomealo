package app.mealie.client.ui.screens

import app.mealie.client.ui.theme.DuoIcon
import app.mealie.client.ui.components.statusBarHeight
import app.mealie.client.ui.components.EdgeBlur
import app.mealie.client.ui.components.EdgeVeil
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.CompositionLocalProvider
import app.mealie.client.ui.theme.groupShape
import app.mealie.client.ui.theme.LocalGlass
import app.mealie.client.ui.theme.CardShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import app.mealie.client.ui.theme.divider
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.offset
import app.mealie.client.data.Durations
import app.mealie.client.data.Ingredient
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.data.Step
import app.mealie.client.data.Store
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.HeartButton
import app.mealie.client.ui.components.Meta
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.Seeds
import app.mealie.client.ui.components.Stars
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.Stretch
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalHapticFeedback
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.shimmer
import app.mealie.client.ui.Frame
import app.mealie.client.ui.rememberHero
import app.mealie.client.ui.sharedHero
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.spring
import app.mealie.client.ui.theme.DishTheme
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.StatusBar
import app.mealie.client.ui.theme.NumberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class DishVm(private val store: Store, private val slug: String) : ViewModel() {
    var recipe by mutableStateOf(store.cachedRecipe(slug)); private set
    var error by mutableStateOf<Throwable?>(null); private set
    var servings by mutableStateOf(recipe?.servings ?: 0.0)
    val scale get() = recipe?.let { servings / it.servings } ?: 1.0
    val ticked = mutableStateSetOf<Int>()

    init { load(); viewModelScope.launch { store.recipesChanged.drop(1).collect { load() } } }

    fun load() {
        viewModelScope.launch {
            runCatching { store.recipe(slug) }.onSuccess {
                if (recipe == null || servings == recipe?.servings) servings = it.servings
                recipe = it; error = null
            }.onFailure { if (recipe == null) error = it }
        }
    }

    fun comment(text: String) {
        val r = recipe ?: return
        viewModelScope.launch {
            runCatching { store.api.comment(r.id, text) }.onSuccess { recipe = r.copy(comments = r.comments + it) }.onFailure(store::fail)
        }
    }
}

/** Anteil, mit dem die Seite dem ziehenden Finger folgt; der Rest der Bewegung kommt vom Schrumpfen. */
private const val FOLLOW = 0.6f

@Composable
fun DishScreen(route: Route.Dish) = DishTheme(Seeds[route.id]) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel(key = route.slug) { DishVm(app.store, route.slug) }
    val r = vm.recipe
    val list = rememberLazyListState()
    val favorites by app.store.favorites.collectAsStateWithLifecycle()
    val ratings by app.store.ratings.collectAsStateWithLifecycle()
    val hero = (LocalConfiguration.current.screenHeightDp * 0.50f).dp
    val heroPx = with(LocalDensity.current) { hero.toPx() }
    val hasImage = !(r?.image ?: route.image).isNullOrBlank()

    // Ziehen ganz oben schließt das Rezept, Schwung über den Anfang hinaus zoomt in das Foto hinein.
    val haptics = LocalHapticFeedback.current
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
    val back = remember { DirectNavigationEventInput() }
    DisposableEffect(dispatcher) { dispatcher?.addInput(back); onDispose { dispatcher?.removeInput(back) } }
    val stretch = remember(heroPx) { Stretch(heroPx, { !list.canScrollBackward }, back) { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) } }
    fun scrolled() = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else heroPx * 2
    // Der Text wartet, bis das Foto unterwegs ist, und steigt dann auf. Nach dem Kochmodus steht alles schon da.
    var opened by rememberSaveable { mutableStateOf(false) }
    val again = remember { opened }
    val rise = remember { Animatable(if (again) 1f else 0f) }
    LaunchedEffect(Unit) { opened = true; delay(90); rise.animateTo(1f, Springs.smooth()) }

    // Tasten blenden ein und aus; ohne passende Karte auch die ganze Seite.
    val covered = nav.covers(route)
    val appear = LocalNavAnimatedContentScope.current.transition.animateFloat({ if (targetState == EnterExitState.PostExit) tween(220, easing = FastOutSlowInEasing) else Springs.calm() }, label = "appear") {
        when (it) { EnterExitState.PreEnter -> if (again) 1f else 0f; EnterExitState.Visible -> 1f; EnterExitState.PostExit -> if (covered) 1f else 0f }
    }
    // Foto und Text sind eine einzige, deckende Karte. Beim Schließen schrumpft ihr Ausschnitt genau auf das Foto der
    // Liste, und der Text gleitet unter dem Foto heraus. Nichts ist unterwegs durchsichtig, also scheint auch nichts durch.
    val shared = rememberHero("img-${route.source}-${route.id}")
    val flight = LocalNavAnimatedContentScope.current.transition.animateFloat({ spring(0.84f, 340f, 0.0005f) }, label = "flight") {
        when (it) { EnterExitState.PreEnter -> if (again) 1f else 0f; EnterExitState.Visible -> 1f; EnterExitState.PostExit -> if (covered) 1f else 0f }
    }
    LaunchedEffect(Unit) { snapshotFlow { flight.value }.collect { nav.flight = it } }
    var photo by remember { mutableStateOf(Rect.Zero) }
    val overlap = with(LocalDensity.current) { 36.dp.toPx() }
    val cardCorner = if (route.source == "search" || route.source.startsWith("plan")) 14.dp else if (route.source.startsWith("today")) 24.dp else 20.dp
    val banner = route.source.startsWith("today")
    fun matched() = shared?.isMatchFound == true
    fun open() = if (matched()) flight.value.coerceIn(0f, 1f) else 1f
    /** Wie tief der Finger die Seite gezogen hat. Beim Flug auf die Karte geht das im selben Maß zurück. */
    fun lowered() = stretch.pull * FOLLOW * open()
    // Sobald man die Seite herunterzieht, wird sie zur Karte: Ecken rund, Tasten weichen dem, was darunter liegt.
    fun loose() = (stretch.pull / (heroPx * 0.22f)).coerceIn(0f, 1f)
    fun chrome() = appear.value.coerceIn(0f, 1f) * (1f - loose())
    fun GraphicsLayerScope.card() {
        val b = photo; val t = open()
        // Die große Karte trägt ihren Titel im Bild. Das Foto liegt am Ende deckungsgleich darüber, also blendet nur er ein.
        alpha = if (!matched()) appear.value.coerceIn(0f, 1f) else if (banner) (t * 10f).coerceAtMost(1f) else 1f
        if (b.width <= 0f || (t == 1f && stretch.pull <= 0f)) return
        val k = b.width / size.width
        val y = lowered()
        val round = (cardCorner + (28.dp - cardCorner) * t) * maxOf((1f - t) * 12f, loose() * 4f).coerceAtMost(1f)
        clip = true
        shape = Frame(Rect(b.left, b.top + y, b.right, b.bottom + y + (size.height - heroPx - overlap) * k * t), round.toPx())
    }
    fun GraphicsLayerScope.text() {
        val b = photo; val t = open()
        val k = if (b.width > 0f && size.width > 0f) b.width / size.width else 1f
        val sink = (1f - t) * (heroPx + overlap - (heroPx - scrolled()).coerceAtLeast(0f))
        scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0f)
        translationX = b.left
        translationY = (if (b.width > 0f) b.bottom - (heroPx + overlap - sink) * k else 0f) + lowered()
    }

    // Über dem Foto und auf der abgedunkelten Kopfleiste helle Symbole in der Statusleiste.
    val shaded by remember(hasImage) { derivedStateOf { hasImage || scrolled() > heroPx * 0.8f } }
    StatusBar(dark = LocalDark.current || shaded)

    val glass = rememberHazeState()
    CompositionLocalProvider(LocalGlass provides glass) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(glass)) { CompositionLocalProvider(LocalGlass provides null) {
        // Die Liste dahinter bleibt stehen, wo sie ist, und wird nur etwas dunkler.
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = 0.26f * (if (matched()) open() else appear.value.coerceIn(0f, 1f))) })
        Box(Modifier.fillMaxSize().graphicsLayer { card() }.background(c.background)) {
        Box(Modifier.sharedHero(shared) { photo = it }.graphicsLayer { translationY = lowered() }.fillMaxWidth().height(hero + 36.dp)) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationY = -scrolled() * 0.42f * open()
                val z = 1f + stretch.value / size.height * 1.15f
                scaleX = z; scaleY = z; transformOrigin = TransformOrigin(0.5f, 0f)
            }) {
                DishImage(
                    route.id, r?.image ?: route.image,
                    Modifier.fillMaxSize().graphicsLayer { if (banner) { val z = 1f + (BANNER_ZOOM - 1f) * (1f - open()); scaleX = z; scaleY = z } },
                    MealieApi.ImageSize.Full, route.name,
                )
                Box(Modifier.fillMaxWidth().height(130.dp).graphicsLayer { alpha = (rise.value * appear.value).coerceIn(0f, 1f) }.background(remember { Brush.verticalGradient(listOf(Color(0x73000000), Color.Transparent)) }))
            }
        }

        LazyColumn(Modifier.fillMaxSize().graphicsLayer { text() }.nestedScroll(stretch), list, PaddingValues(bottom = 150.dp)) {
            item("gap") { Spacer(Modifier.fillMaxWidth().height(hero)) }
            item("head") {
                Column(
                    Modifier.fillMaxWidth().graphicsLayer { translationY = stretch.value * 0.9f; clip = true; (28.dp * open()).let { shape = RoundedCornerShape(topStart = it, topEnd = it) } }
                        .background(c.background).background(remember(c) { Brush.verticalGradient(listOf(c.primary.copy(alpha = 0.10f), Color.Transparent)) }).graphicsLayer {
                            translationY = (1f - rise.value) * 60.dp.toPx()
                            alpha = (rise.value * 1.4f).coerceIn(0f, 1f) * (if (banner) ((open() - 0.12f) * 5f).coerceIn(0f, 1f) else 1f)
                        }.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 6.dp),
                    Arrangement.spacedBy(12.dp),
                ) {
                    Text(r?.name ?: route.name, style = MaterialTheme.typography.displaySmall)
                    if (r != null) Head(r, ratings[r.id] ?: r.rating ?: 0.0) { app.store.rate(r.id, r.slug, it.toDouble()) }
                    else if (vm.error == null) repeat(3) { Box(Modifier.fillMaxWidth(if (it == 2) 0.6f else 1f).height(18.dp).clip(CircleShape).shimmer(c.surfaceContainer, c.surfaceContainerLowest)) }
                    else Empty(Ic.CloudOff, "Rezept nicht geladen", vm.error!!.readable(), action = "Erneut versuchen") { vm.load() }
                }
            }
            if (r != null) {
                if (r.recipeIngredient.isNotEmpty()) {
                    sheetItem("servings", rise, stretch) { Servings(r, vm) }
                    itemsIndexed(r.recipeIngredient, { i, _ -> "ing$i" }, { _, _ -> "ing" }) { i, ing ->
                        Sheet(rise, stretch) { IngredientRow(ing, vm.scale, i in vm.ticked, i == 0, i == r.recipeIngredient.lastIndex) { if (!vm.ticked.add(i)) vm.ticked.remove(i) } }
                    }
                    sheetItem("toList", rise, stretch) {
                        val a = remember { Anchor() }
                        PillButton("Auf die Einkaufsliste", Modifier.anchor(a).fillMaxWidth().padding(top = 14.dp), Ic.ShoppingBasket, container = c.surfaceContainerLowest, content = c.primary) {
                            tray.open(a.rect) { ToShoppingTray(listOf(r.id to vm.scale)) }
                        }
                    }
                }
                if (r.tools.isNotEmpty()) sheetItem("tools", rise, stretch) { Tools(r) }
                if (r.recipeInstructions.isNotEmpty()) {
                    sheetItem("stepsTitle", rise, stretch) { SectionTitle("Zubereitung", Modifier.padding(start = 4.dp, top = 30.dp, bottom = 12.dp)) }
                    itemsIndexed(r.recipeInstructions, { i, _ -> "st$i" }, { _, _ -> "step" }) { i, s ->
                        Sheet(rise, stretch) { StepRow(i, s, r, vm.scale) }
                    }
                }
                if (r.notes.isNotEmpty()) sheetItem("notes", rise, stretch) {
                    Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
                        r.notes.forEach { n ->
                            Column(Modifier.fillMaxWidth().background(c.tertiaryContainer, CardShape).padding(16.dp), Arrangement.spacedBy(4.dp)) {
                                if (n.title.isNotBlank()) Text(n.title, style = MaterialTheme.typography.titleLarge, color = c.onTertiaryContainer)
                                Text(n.text, color = c.onTertiaryContainer, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                if (r.settings.showAssets && r.assets.isNotEmpty()) sheetItem("assets", rise, stretch) { Assets(r) }
                if (r.settings.showNutrition && r.nutrition.values().isNotEmpty()) sheetItem("nutri", rise, stretch) { NutritionBlock(r) }
                if (!r.settings.disableComments) sheetItem("comments", rise, stretch) { Comments(r) { vm.comment(it) } }
                r.orgURL?.takeIf { it.isNotBlank() }?.let { u -> sheetItem("src", rise, stretch) { Source(u) } }
            }
        }
        }

        } }

        // Kopfleiste: Name übernimmt, sobald die große Überschrift verschwunden ist.
        EdgeBlur(glass, Modifier.graphicsLayer { alpha = ((scrolled() - heroPx * 0.70f) / (heroPx * 0.2f)).coerceIn(0f, 1f) * chrome() })
        EdgeVeil(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = chrome() })
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = chrome() }.statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) {
            RoundButton(Ic.ArrowLeft, "Zurück") { nav.back() }
            Text(
                r?.name ?: route.name,
                Modifier.weight(1f).graphicsLayer {
                    val a = ((scrolled() - heroPx * 1.02f) / (heroPx * 0.12f)).coerceIn(0f, 1f); alpha = a; translationY = (1f - a) * 16.dp.toPx()
                },
                color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            HeartButton(route.id in favorites, { app.store.toggleFavorite(route.id, route.slug) }, tint = c.onSurface)
            val a = remember { Anchor() }
            RoundButton(Ic.Ellipsis, "Mehr", Modifier.anchor(a)) { if (r != null) tray.open(a.rect) { DishMenu(r) } }
        }

        AnimatedVisibility(
            r != null && r.recipeInstructions.isNotEmpty(), Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = chrome() },
            enter = androidx.compose.animation.slideInVertically(Springs.offset) { it * 2 } + fadeIn(), exit = fadeOut(),
        ) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(10.dp),
            ) {
                val a = remember { Anchor() }
                RoundButton(Ic.CalendarDays, "Einplanen", Modifier.anchor(a), size = 56.dp) { tray.open(a.rect) { ToPlanTray(r!!.id, null) } }
                PillButton("Jetzt kochen", Modifier.weight(1f), Ic.Flame, height = 56.dp) { nav.go(Route.Cook(route.slug, vm.scale)) }
            }
        }
    }
    }
}

private fun LazyListScope.sheetItem(key: String, rise: Animatable<Float, *>, stretch: Stretch, content: @Composable () -> Unit) =
    item(key, key) { Sheet(rise, stretch, content) }

@Composable
private fun Sheet(rise: Animatable<Float, *>, stretch: Stretch, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - rise.value) * 130.dp.toPx() + stretch.value * 0.9f; alpha = rise.value.coerceIn(0f, 1f) }
            .background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp),
    ) { content() }
}

@Composable
private fun Head(r: Recipe, rating: Double, onRate: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    if (!r.description.isNullOrBlank()) Text(r.description, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Durations.label(r.prepTimeSeconds, r.prepTime)?.let { Meta(Ic.Utensils, "$it Vorbereitung") }
        Durations.label(r.performTimeSeconds, r.performTime)?.let { Meta(Ic.Flame, "$it Kochen") }
        Durations.label(r.totalTimeSeconds, r.totalTime)?.let { Meta(Ic.Clock, "$it gesamt") }
    }
    Stars(rating, onRate, Modifier.padding(vertical = 2.dp))
    if (r.tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        r.tags.forEach { Text(it.name, Modifier.background(c.surfaceContainerHigh, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }
    }
}

/** Küchengeräte, die man vorher bereitlegt. */
@Composable
private fun Tools(r: Recipe) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 14.dp).background(c.surfaceContainerLowest, CardShape).padding(16.dp), Arrangement.spacedBy(14.dp)) {
        Icon(Ic.CookingPot, null, Modifier.size(22.dp), c.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Du brauchst", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Text(r.tools.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Servings(r: Recipe, vm: DishVm) {
    val c = MaterialTheme.colorScheme
    fun change(d: Int) { val n = (vm.servings + d); if (n >= 1 && n <= 200) vm.servings = n.roundToInt().toDouble() }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 22.dp, bottom = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Zutaten", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.background(c.surfaceContainerHigh, CircleShape).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Ic.Minus, "Weniger", size = 36.dp, container = c.surfaceContainerLowest) { change(-1) }
            Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                MorphText(Quantities.format(vm.servings), style = NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize), mode = MorphMode.Digits)
                Text(r.yieldLabel, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundButton(Ic.Plus, "Mehr", size = 36.dp, container = c.surfaceContainerLowest) { change(1) }
        }
    }
}

fun Ingredient.amount(scale: Double): String {
    val q = quantity?.takeIf { it > 0 }?.times(scale) ?: return ""
    return listOf(Quantities.format(q, unit?.fraction ?: true), unit?.labelFor(q).orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
}

@Composable
private fun IngredientRow(i: Ingredient, scale: Double, ticked: Boolean, first: Boolean, last: Boolean, onTick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val dim by animateFloatAsState(if (ticked) 0.42f else 1f, Springs.fade(), label = "dim")
    Column(Modifier.background(c.surfaceContainerLowest, groupShape(first, last)).divider(!last, 53.dp)) {
        if (!i.title.isNullOrBlank()) Text(i.title, Modifier.padding(start = 16.dp, top = 16.dp), c.primary, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().pressable(scale = 0.985f, haptic = HapticFeedbackType.SegmentTick, onClick = onTick).padding(horizontal = 16.dp, vertical = 13.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            CheckMark(ticked, color = c.primary, tick = c.onPrimary, size = 23.dp)
            // Nur der Text wird blasser. Eine Ebene um die ganze Zeile würde den nachfedernden Haken eckig abschneiden.
            Column(Modifier.weight(1f).graphicsLayer { alpha = dim }) {
                val name = i.label
                Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.W500)
                val extra = listOfNotNull(
                    i.note?.takeIf { it.isNotBlank() && it != name },
                    i.substitutions.mapNotNull { it.substituteFood?.name }.takeIf { it.isNotEmpty() }?.joinToString(", ", "oder "),
                ).joinToString(" · ")
                if (extra.isNotBlank()) Text(extra, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            val a = i.amount(scale)
            if (a.isNotEmpty()) MorphText(a, Modifier.graphicsLayer { alpha = dim }, style = NumberStyle.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize), color = c.onSurface, mode = MorphMode.Digits)
        }
    }
}

/** Fließtext, in dem Zeitangaben hervorgehoben sind und per Tipp einen Timer starten. */
@Composable
fun StepText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, onTime: (Long, String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val clean = remember(text) { text.replace(OneImage, "").replace(Regex("""\*\*|__|^#+\s*""", RegexOption.MULTILINE), "").replace(Regex("""\[([^]]+)]\([^)]+\)"""), "$1").trim() }
    val times = remember(clean) { Durations.findIn(clean) }
    val s = remember(clean, times, c.primary) {
        buildAnnotatedString {
            var at = 0
            times.forEach { (r, sec) ->
                append(clean.substring(at, r.first))
                pushLink(androidx.compose.ui.text.LinkAnnotation.Clickable("t${r.first}", androidx.compose.ui.text.TextLinkStyles(SpanStyle(color = c.primary, fontWeight = FontWeight.W600))) { onTime(sec, clean.substring(r)) })
                append(clean.substring(r)); pop(); at = r.last + 1
            }
            append(clean.substring(at))
        }
    }
    if (clean.isNotEmpty()) Text(s, modifier, style = style)
}

/** Bilder, die an einem Schritt hängen. */
@Composable
fun StepImages(text: String) {
    val app = LocalApp.current
    val urls = remember(text) { OneImage.findAll(text).mapNotNull { imageUrl(app.session.baseUrl, it.value) }.toList() }
    urls.forEach { coil3.compose.AsyncImage(it, null, Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)), contentScale = androidx.compose.ui.layout.ContentScale.FillWidth) }
}

/** Dateien, die dem Rezept beiliegen. Tippen öffnet sie in der passenden App. */
@Composable
private fun Assets(r: Recipe) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    Column(Modifier.padding(top = 34.dp)) {
        SectionTitle("Anhänge", Modifier.padding(start = 4.dp, bottom = 12.dp))
        Group {
            r.assets.forEachIndexed { i, a -> MenuRow(if (a.isImage) Ic.Image else Ic.FileText, a.name, divider = i < r.assets.lastIndex) { a.fileName?.let { openAsset(app, ctx, r.id, it) } } }
        }
    }
}

@Composable
private fun StepRow(i: Int, s: Step, r: Recipe, scale: Double) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val ask = rememberNotificationAsk()
    Column {
        if (!s.title.isNullOrBlank()) Text(s.title, Modifier.padding(top = 18.dp, bottom = 2.dp), c.primary, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).background(c.surfaceContainerLowest, CardShape).padding(16.dp), Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(26.dp).background(c.primaryContainer, CircleShape), Alignment.Center) { Text("${i + 1}", color = c.onPrimaryContainer, style = NumberStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize)) }
            Column(Modifier.weight(1f).padding(top = 1.dp), Arrangement.spacedBy(6.dp)) {
                if (!s.summary.isNullOrBlank()) Text(s.summary, style = MaterialTheme.typography.titleLarge)
                StepText(s.text, MaterialTheme.typography.bodyLarge) { sec, _ -> ask(); app.timers.start("${r.slug}-$i-$sec", s.summary?.takeIf { it.isNotBlank() } ?: "Schritt ${i + 1}", r.name, sec) }
                StepImages(s.text)
                val refs = remember(s, r) { s.ingredientReferences.mapNotNull { ref -> r.recipeIngredient.firstOrNull { it.referenceId == ref.referenceId } } }
                if (refs.isNotEmpty()) Text(refs.joinToString("   ") { listOf(it.amount(scale), it.label).filter(String::isNotBlank).joinToString(" ") }, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NutritionBlock(r: Recipe) {
    val c = MaterialTheme.colorScheme
    fun n(s: String?) = s?.replace(',', '.')?.filter { it.isDigit() || it == '.' }?.toFloatOrNull() ?: 0f
    val carb = n(r.nutrition.carbohydrateContent); val prot = n(r.nutrition.proteinContent); val fat = n(r.nutrition.fatContent)
    val sum = (carb + prot + fat).coerceAtLeast(1f)
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, Springs.calm()) }
    val all = r.nutrition.values()
    val rest = if (carb + prot + fat > 0f) all.filterNot { it.first in setOf("calories", "carbohydrateContent", "proteinContent", "fatContent") } else all
    Column(Modifier.padding(top = 34.dp)) {
        SectionTitle("Pro Portion", Modifier.padding(start = 4.dp, bottom = 12.dp))
        Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest, CardShape)) {
        if (carb + prot + fat > 0f) Row(Modifier.fillMaxWidth().padding(18.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                val cols = listOf(c.primary, c.secondary, c.tertiary)
                Canvas(Modifier.size(112.dp)) {
                    val w = 10.dp.toPx(); var a = -90f
                    drawCircle(c.surfaceContainerHigh, size.minDimension / 2 - w / 2, style = Stroke(w))
                    listOf(carb, prot, fat).forEachIndexed { i, v ->
                        val sweep = 360f * v / sum * p.value
                        if (sweep > 3f) drawArc(cols[i], a + 9f.coerceAtMost(sweep / 2 - 0.5f), (sweep - 18f).coerceAtLeast(1f), false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
                        a += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(r.nutrition.calories.orEmpty().filter { it.isDigit() }, style = NumberStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize))
                    Text("kcal", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple("Kohlenhydrate", carb, c.primary), Triple("Eiweiß", prot, c.secondary), Triple("Fett", fat, c.tertiary)).forEach { (l, v, col) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(col))
                        Text(l, Modifier.width(116.dp), style = MaterialTheme.typography.bodyMedium)
                        Text("${Quantities.format(v.toDouble(), false).ifEmpty { "0" }} g", style = NumberStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize))
                    }
                }
            }
        }
        if (rest.isNotEmpty()) Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 10.dp, top = if (rest.size == all.size) 10.dp else 0.dp)) {
            rest.forEachIndexed { i, (k, v) ->
                val f = NutrientFields.first { it.first == k }
                Row(Modifier.fillMaxWidth().divider(i < rest.lastIndex, 0.dp, 0.dp).padding(vertical = 9.dp), Arrangement.SpaceBetween) {
                    Text(f.second, style = MaterialTheme.typography.bodyMedium)
                    Text(if (v.any { it.isLetter() }) v else "$v ${f.third}", style = NumberStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize))
                }
            }
        }
        }
    }
}

@Composable
private fun Comments(r: Recipe, onSend: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    fun send() { if (text.isNotBlank()) { onSend(text.trim()); text = "" } }
    Column(Modifier.padding(top = 34.dp), Arrangement.spacedBy(10.dp)) {
        SectionTitle(if (r.comments.isEmpty()) "Kommentare" else "Kommentare (${r.comments.size})")
        r.comments.forEach { m ->
            androidx.compose.runtime.key(m.id) {
                val pop = remember { Animatable(0.9f) }
                LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
                Column(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f) }.clip(RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp)).background(c.surfaceContainerLowest).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(m.user?.fullName ?: m.user?.username ?: "", style = MaterialTheme.typography.labelMedium, color = c.primary)
                    Text(m.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Field(text, { text = it }, "Tipp oder Erfahrung teilen", keyboard = KeyboardOptions(imeAction = ImeAction.Send), actions = KeyboardActions(onSend = { send() }),
            trailing = if (text.isBlank()) null else { { Icon(Ic.Send, "Senden", pressIcon { send() }, c.primary) } })
    }
}

@Composable
private fun Source(url: String) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 26.dp).pressable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }.padding(vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Icon(Ic.ExternalLink, null, Modifier.size(18.dp), c.primary)
        Text("Original auf ${Uri.parse(url).host?.removePrefix("www.") ?: "der Website"}", style = MaterialTheme.typography.labelLarge, color = c.primary)
    }
}

@Composable
fun MenuRow(
    icon: ImageVector?, text: String, tint: Color = MaterialTheme.colorScheme.onSurface, sub: String? = null, modifier: Modifier = Modifier,
    duo: Color? = null, value: String? = null, chevron: Boolean = false, divider: Boolean = false, trailing: @Composable () -> Unit = {}, onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().divider(divider, if (icon == null) 0.dp else 38.dp, 0.dp).pressable(scale = 0.985f, corner = 14.dp, onClick = onClick).heightIn(min = 54.dp).padding(vertical = 10.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        if (icon != null) { if (duo != null) DuoIcon(icon, duo, Modifier.size(23.dp)) else Icon(icon, null, Modifier.size(22.dp), tint) }
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.titleMedium, color = tint)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        if (value != null) Text(value, Modifier.widthIn(max = 130.dp), c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
        if (chevron) Icon(Ic.ChevronRight, null, Modifier.padding(start = 0.dp).size(17.dp), c.outline)
    }
}

@Composable
private fun DishMenu(r: Recipe) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var sure by remember { mutableStateOf(false) }
    val user by app.store.user.collectAsStateWithLifecycle()
    Column(Modifier.padding(24.dp)) {
        if (app.store.canEdit(r)) MenuRow(Ic.Pencil, "Bearbeiten") { tray.close(); nav.go(Route.Edit(r.slug)) }
        MenuRow(Ic.Share, "Teilen", sub = "Öffentlicher Link, 30 Tage gültig") {
            app.scope.launch {
                runCatching { app.api.share(r.id) }.onSuccess { t ->
                    val link = "${app.session.baseUrl}/g/${user?.groupSlug ?: "home"}/shared/r/$t"
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${r.name}\n$link"), null))
                }.onFailure(app.store::fail)
            }
            tray.close()
        }
        MenuRow(Ic.CircleCheck, "Heute gekocht") {
            app.scope.launch { runCatching { app.api.setLastMade(r.slug, java.time.Instant.now().toString()) }.onSuccess { app.store.say("Gemerkt, guten Appetit!") }.onFailure(app.store::fail) }
            tray.close()
        }
        MenuRow(Ic.Copy, "Duplizieren") {
            app.scope.launch { runCatching { app.api.duplicateRecipe(r.slug, "${r.name} (Kopie)") }.onSuccess { app.store.touchRecipes(); app.store.say("Kopie angelegt") }.onFailure(app.store::fail) }
            tray.close()
        }
        val tint by animateColorAsState(if (sure) c.error else c.error.copy(alpha = 0.85f), Springs.fade(), label = "del")
        Row(Modifier.fillMaxWidth().pressable(scale = 0.975f) {
            if (!sure) sure = true else {
                tray.close(); nav.home()
                app.scope.launch { runCatching { app.api.deleteRecipe(r.slug) }.onSuccess { app.store.forget(r.slug); app.store.touchRecipes(); app.store.say("Rezept gelöscht") }.onFailure(app.store::fail) }
            }
        }.heightIn(min = 54.dp).padding(vertical = 10.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Icon(Ic.Trash, null, Modifier.size(22.dp), tint)
            MorphText(if (sure) "Wirklich löschen?" else "Löschen", style = MaterialTheme.typography.titleMedium, color = tint)
        }
    }
}
