package app.mealie.client.ui.screens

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
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.shimmer
import app.mealie.client.ui.shared
import app.mealie.client.ui.theme.DishTheme
import app.mealie.client.ui.theme.Ic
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

    // Ziehen über den Anfang hinaus zoomt in das Foto hinein.
    val stretch = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (stretch.value > 0f && available.y < 0f) {
                    val use = maxOf(available.y, -stretch.value); scope.launch { stretch.snapTo(stretch.value + use) }; return Offset(0f, use)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    scope.launch { stretch.snapTo(stretch.value + available.y * 0.45f / (1f + stretch.value / 420f)) }; return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (stretch.value > 0f) { stretch.animateTo(0f, Springs.smooth(), available.y.coerceIn(-3000f, 0f)); return available }
                return Velocity.Zero
            }
        }
    }
    fun scrolled() = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else heroPx * 2
    // Der Text wartet, bis das Foto unterwegs ist, und steigt dann auf.
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(90); rise.animateTo(1f, Springs.smooth()) }

    Box(Modifier.fillMaxSize().background(c.background)) {
        Box(
            Modifier.fillMaxWidth().height(hero + 36.dp).graphicsLayer {
                val s = scrolled(); val st = stretch.value
                translationY = -s * 0.42f
                val z = 1f + st / size.height * 1.15f
                scaleX = z; scaleY = z; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
            },
        ) {
            Box(Modifier.shared("img-${route.source}-${route.id}", 0.dp, if (route.source == "search") 18.dp else 26.dp).fillMaxSize()) {
                DishImage(route.id, r?.image ?: route.image, Modifier.fillMaxSize(), MealieApi.ImageSize.Full, route.name)
            }
            Box(Modifier.fillMaxWidth().height(130.dp).graphicsLayer { alpha = rise.value.coerceIn(0f, 1f) }.background(remember { Brush.verticalGradient(listOf(Color(0x73000000), Color.Transparent)) }))
        }

        LazyColumn(Modifier.fillMaxSize().nestedScroll(nested), list, PaddingValues(bottom = 150.dp)) {
            item("gap") { Spacer(Modifier.fillMaxWidth().height(hero)) }
            item("head") {
                Column(
                    Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - rise.value) * 90.dp.toPx() + stretch.value * 0.9f; alpha = (rise.value * 1.4f).coerceIn(0f, 1f) }
                        .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)).background(c.background).padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 10.dp),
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
                        Sheet(rise, stretch) { IngredientRow(ing, vm.scale, i in vm.ticked) { if (!vm.ticked.add(i)) vm.ticked.remove(i) } }
                    }
                    sheetItem("toList", rise, stretch) {
                        val a = remember { Anchor() }
                        PillButton("Auf die Einkaufsliste", Modifier.anchor(a).fillMaxWidth().padding(top = 14.dp), Ic.ShoppingBasket, container = c.secondaryContainer, content = c.onSecondaryContainer) {
                            tray.open(a.rect) { ToShoppingTray(listOf(r.id to vm.scale)) }
                        }
                    }
                }
                if (r.recipeInstructions.isNotEmpty()) {
                    sheetItem("stepsTitle", rise, stretch) { SectionTitle("Zubereitung", Modifier.padding(top = 34.dp, bottom = 6.dp)) }
                    itemsIndexed(r.recipeInstructions, { i, _ -> "st$i" }, { _, _ -> "step" }) { i, s ->
                        Sheet(rise, stretch) { StepRow(i, s, r, vm.scale) }
                    }
                }
                if (r.notes.isNotEmpty()) sheetItem("notes", rise, stretch) {
                    Column(Modifier.padding(top = 26.dp), Arrangement.spacedBy(10.dp)) {
                        r.notes.forEach { n ->
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.tertiaryContainer).padding(20.dp), Arrangement.spacedBy(4.dp)) {
                                if (n.title.isNotBlank()) Text(n.title, style = MaterialTheme.typography.titleLarge, color = c.onTertiaryContainer)
                                Text(n.text, color = c.onTertiaryContainer, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                if (r.settings.showNutrition && r.nutrition.calories != null) sheetItem("nutri", rise, stretch) { NutritionBlock(r) }
                if (!r.settings.disableComments) sheetItem("comments", rise, stretch) { Comments(r) { vm.comment(it) } }
                r.orgURL?.takeIf { it.isNotBlank() }?.let { u -> sheetItem("src", rise, stretch) { Source(u) } }
            }
        }

        // Kopfleiste: Name übernimmt, sobald die große Überschrift verschwunden ist.
        Row(
            Modifier.fillMaxWidth().drawBehind {
                val a = ((scrolled() - heroPx * 0.78f) / (heroPx * 0.2f)).coerceIn(0f, 1f); drawRect(c.background, alpha = a)
            }.statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) {
            RoundButton(Ic.ArrowLeft, "Zurück", container = c.surface.copy(alpha = 0.92f)) { nav.back() }
            Text(
                r?.name ?: route.name,
                Modifier.weight(1f).graphicsLayer {
                    val a = ((scrolled() - heroPx * 1.02f) / (heroPx * 0.12f)).coerceIn(0f, 1f); alpha = a; translationY = (1f - a) * 16.dp.toPx()
                },
                style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            HeartButton(route.id in favorites, { app.store.toggleFavorite(route.id, route.slug) }, container = c.surface.copy(alpha = 0.92f), tint = c.onSurface)
            val a = remember { Anchor() }
            RoundButton(Ic.Ellipsis, "Mehr", Modifier.anchor(a), container = c.surface.copy(alpha = 0.92f)) { if (r != null) tray.open(a.rect) { DishMenu(r) } }
        }

        AnimatedVisibility(
            r != null && r.recipeInstructions.isNotEmpty(), Modifier.align(Alignment.BottomCenter),
            enter = androidx.compose.animation.slideInVertically(Springs.offset) { it * 2 } + fadeIn(), exit = fadeOut(),
        ) {
            Row(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(10.dp)) {
                val a = remember { Anchor() }
                RoundButton(Ic.CalendarDays, "Einplanen", Modifier.anchor(a), size = 60.dp, container = c.surfaceContainerHighest) { tray.open(a.rect) { ToPlanTray(r!!.id, null) } }
                PillButton("Jetzt kochen", Modifier.weight(1f), Ic.Flame, height = 60.dp) { nav.go(Route.Cook(route.slug, vm.scale)) }
            }
        }
    }
}

private fun LazyListScope.sheetItem(key: String, rise: Animatable<Float, *>, stretch: Animatable<Float, *>, content: @Composable () -> Unit) =
    item(key, key) { Sheet(rise, stretch, content) }

@Composable
private fun Sheet(rise: Animatable<Float, *>, stretch: Animatable<Float, *>, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - rise.value) * 130.dp.toPx() + stretch.value * 0.9f; alpha = rise.value.coerceIn(0f, 1f) }
            .background(MaterialTheme.colorScheme.background).padding(horizontal = 24.dp),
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
        r.tags.forEach { Text(it.name, Modifier.clip(RoundedCornerShape(12.dp)).background(c.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 7.dp), c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }
    }
}

@Composable
private fun Servings(r: Recipe, vm: DishVm) {
    val c = MaterialTheme.colorScheme
    fun change(d: Int) { val n = (vm.servings + d); if (n >= 1 && n <= 200) vm.servings = n.roundToInt().toDouble() }
    Row(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Zutaten", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.clip(CircleShape).background(c.surfaceContainerHigh).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Ic.Minus, "Weniger", size = 40.dp, container = c.surfaceContainerLowest) { change(-1) }
            Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                MorphText(Quantities.format(vm.servings), style = NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize), mode = MorphMode.Digits)
                Text(r.yieldLabel, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundButton(Ic.Plus, "Mehr", size = 40.dp, container = c.surfaceContainerLowest) { change(1) }
        }
    }
}

fun Ingredient.amount(scale: Double): String {
    val q = quantity?.takeIf { it > 0 }?.times(scale) ?: return ""
    return listOf(Quantities.format(q, unit?.fraction ?: true), unit?.labelFor(q).orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
}

@Composable
private fun IngredientRow(i: Ingredient, scale: Double, ticked: Boolean, onTick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val dim by animateFloatAsState(if (ticked) 0.42f else 1f, Springs.fade(), label = "dim")
    Column {
        if (!i.title.isNullOrBlank()) Text(i.title, Modifier.padding(top = 18.dp, bottom = 4.dp), c.primary, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().pressable(scale = 0.98f, haptic = HapticFeedbackType.SegmentTick, onClick = onTick).padding(vertical = 10.dp).graphicsLayer { alpha = dim }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            CheckMark(ticked, color = c.primary, tick = c.onPrimary, size = 24.dp)
            Column(Modifier.weight(1f)) {
                val name = i.label
                Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.W500)
                val extra = listOfNotNull(
                    i.note?.takeIf { it.isNotBlank() && it != name },
                    i.substitutions.mapNotNull { it.substituteFood?.name }.takeIf { it.isNotEmpty() }?.joinToString(", ", "oder "),
                ).joinToString(" · ")
                if (extra.isNotBlank()) Text(extra, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            val a = i.amount(scale)
            if (a.isNotEmpty()) MorphText(a, style = NumberStyle.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize), color = c.onSurface, mode = MorphMode.Digits)
        }
    }
}

/** Fließtext, in dem Zeitangaben hervorgehoben sind und per Tipp einen Timer starten. */
@Composable
fun StepText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, onTime: (Long, String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val clean = remember(text) { text.replace(Regex("""\*\*|__|^#+\s*""", RegexOption.MULTILINE), "").replace(Regex("""\[([^]]+)]\([^)]+\)"""), "$1").trim() }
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
    Text(s, modifier, style = style)
}

@Composable
private fun StepRow(i: Int, s: Step, r: Recipe, scale: Double) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val ask = rememberNotificationAsk()
    Column {
        if (!s.title.isNullOrBlank()) Text(s.title, Modifier.padding(top = 18.dp, bottom = 2.dp), c.primary, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), Arrangement.spacedBy(16.dp)) {
            Text("${i + 1}", Modifier.width(34.dp), c.primary, style = MaterialTheme.typography.displaySmall)
            Column(Modifier.weight(1f).padding(top = 6.dp), Arrangement.spacedBy(6.dp)) {
                if (!s.summary.isNullOrBlank()) Text(s.summary, style = MaterialTheme.typography.titleLarge)
                StepText(s.text, MaterialTheme.typography.bodyLarge) { sec, _ -> ask(); app.timers.start("${r.slug}-$i-$sec", s.summary?.takeIf { it.isNotBlank() } ?: "Schritt ${i + 1}", r.name, sec) }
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
    Column(Modifier.padding(top = 34.dp)) {
        SectionTitle("Pro Portion", Modifier.padding(bottom = 14.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                val cols = listOf(c.primary, c.secondary, c.tertiary)
                Canvas(Modifier.size(124.dp)) {
                    val w = 13.dp.toPx(); var a = -90f
                    drawCircle(c.surfaceContainerHigh, size.minDimension / 2 - w / 2, style = Stroke(w))
                    listOf(carb, prot, fat).forEachIndexed { i, v ->
                        val sweep = 360f * v / sum * p.value
                        if (sweep > 9f) drawArc(cols[i], a + 6f, sweep - 12f.coerceAtMost(sweep - 1f), false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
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
                Column(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f) }.clip(RoundedCornerShape(6.dp, 24.dp, 24.dp, 24.dp)).background(c.surfaceContainer).padding(horizontal = 18.dp, vertical = 12.dp)) {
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
fun MenuRow(icon: ImageVector, text: String, tint: Color = MaterialTheme.colorScheme.onSurface, sub: String? = null, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().pressable(scale = 0.975f, onClick = onClick).padding(vertical = 11.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) { Icon(icon, null, Modifier.size(20.dp), tint) }
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.titleMedium, color = tint)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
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
        MenuRow(Ic.Pencil, "Bearbeiten") { tray.close(); nav.go(Route.Edit(r.slug)) }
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
        val tint by animateColorAsState(if (sure) c.error else c.onSurface, Springs.fade(), label = "del")
        Row(Modifier.fillMaxWidth().pressable(scale = 0.975f) {
            if (!sure) sure = true else {
                tray.close(); nav.home()
                app.scope.launch { runCatching { app.api.deleteRecipe(r.slug) }.onSuccess { app.store.forget(r.slug); app.store.touchRecipes(); app.store.say("Rezept gelöscht") }.onFailure(app.store::fail) }
            }
        }.padding(vertical = 11.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(if (sure) c.error.copy(alpha = 0.16f) else c.surfaceContainerHigh), Alignment.Center) { Icon(Ic.Trash, null, Modifier.size(20.dp), tint) }
            MorphText(if (sure) "Wirklich löschen?" else "Löschen", style = MaterialTheme.typography.titleMedium, color = tint)
        }
    }
}
