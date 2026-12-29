package app.mealie.client.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import app.mealie.client.R
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeSummary
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.shared
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.DishSchemes
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.divider
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Leitfarbe je Gericht. Wird schon beim Anzeigen der Karte ermittelt, damit das Öffnen sofort
 * farbig ist.
 */
object Seeds {
    private val map = mutableStateMapOf<String, Int>()
    private val asked = HashSet<String>()

    operator fun get(id: String): Int? = map[id]

    suspend fun ensure(ctx: Context, id: String, url: String?) {
        if (url == null || id in map || !asked.add(id)) return
        val seed =
            withContext(Dispatchers.Default) {
                val r =
                    SingletonImageLoader.get(ctx)
                        .execute(
                            ImageRequest.Builder(ctx)
                                .data(url)
                                .size(96)
                                .allowHardware(false)
                                .build()
                        )
                val bmp = (r as? SuccessResult)?.image?.toBitmap() ?: return@withContext null
                val soft =
                    if (bmp.config == Bitmap.Config.HARDWARE)
                        bmp.copy(Bitmap.Config.ARGB_8888, false)
                    else bmp
                val p = Palette.from(soft).maximumColorCount(12).generate()
                (p.vibrantSwatch
                        ?: p.lightVibrantSwatch
                        ?: p.darkVibrantSwatch
                        ?: p.mutedSwatch
                        ?: p.dominantSwatch)
                    ?.rgb
            }
        if (seed != null) map[id] = seed else asked.remove(id)
    }
}

@Composable
fun DishImage(
    id: String,
    version: String?,
    modifier: Modifier = Modifier,
    size: MealieApi.ImageSize = MealieApi.ImageSize.Card,
    description: String? = null,
    scale: ContentScale = ContentScale.Crop,
) {
    val api = LocalApp.current.api
    val ctx = LocalContext.current
    val base = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val url = remember(id, version, size) { api.image(id, version, size) }
    val seed = Seeds[id]
    LaunchedEffect(id, version) {
        Seeds.ensure(ctx, id, api.image(id, version, MealieApi.ImageSize.Tiny))
        // Farbschema vorab berechnen, damit die Öffnen-Animation nicht darauf warten muss.
        Seeds[id]?.let { s -> withContext(Dispatchers.Default) { DishSchemes.of(s, dark, base) } }
    }
    val back = seed?.let { Color(it).copy(alpha = 0.35f) } ?: base.surfaceContainerHighest
    if (url == null) {
        val warm =
            remember(id) {
                listOf(Color(0xFFFF9F5A), Color(0xFF6CC47A), Color(0xFF7FA8F5))[
                    (id.hashCode() and 0xFFFF) % 3]
            }
        val back =
            remember(warm, base) {
                Brush.linearGradient(
                    listOf(
                        lerp(base.surfaceContainerLowest, warm, 0.16f),
                        lerp(base.surfaceContainerLowest, warm, 0.42f),
                    )
                )
            }
        Box(modifier.background(back), Alignment.Center) {
            Icon(
                Ic.CookingPot,
                null,
                Modifier.fillMaxSize(0.28f),
                (if (dark) Color.White else warm).copy(alpha = if (dark) 0.5f else 0.9f),
            )
        }
        return
    }
    val req =
        remember(url) {
            ImageRequest.Builder(ctx)
                .data(url)
                .memoryCacheKey(url)
                .apply {
                    if (size == MealieApi.ImageSize.Full)
                        placeholderMemoryCacheKey(api.image(id, version, MealieApi.ImageSize.Card))
                }
                .build()
        }
    if (size == MealieApi.ImageSize.Full) {
        // Das Kartenbild steht sofort und bleibt darunter, auch wenn das scharfe Original fehlt
        // oder noch lädt.
        val card = remember(id, version) { api.image(id, version, MealieApi.ImageSize.Card) }
        Box(modifier.background(back)) {
            AsyncImage(
                remember(card) {
                    ImageRequest.Builder(ctx).data(card).memoryCacheKey(card).build()
                },
                null,
                Modifier.fillMaxSize(),
                contentScale = scale,
            )
            AsyncImage(req, description, Modifier.fillMaxSize(), contentScale = scale)
        }
        return
    }
    AsyncImage(req, description, modifier.background(back), contentScale = scale)
}

@Composable
fun Meta(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(14.dp), color)
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** Karte im Raster: Bild trägt, Text steht frei darunter. */
@Composable
fun DishCard(
    recipe: RecipeSummary,
    source: String,
    modifier: Modifier = Modifier,
    ratio: Float = 0.86f,
    rating: Double? = recipe.rating,
) {
    val nav = LocalNav.current
    val r = remember(recipe, source) { recipe.route(source) }
    Column(
        modifier
            .pressable(
                label = stringResource(R.string.action_open_recipe),
                corner = 20.dp,
                light = Color.White.copy(alpha = 0.24f),
            ) {
                nav.go(r)
            }
            .semantics(mergeDescendants = true) {}
    ) {
        DishImage(
            recipe.id,
            recipe.image,
            Modifier.shared("img-$source-${recipe.id}")
                .fillMaxWidth()
                .aspectRatio(ratio)
                .clip(CardShape),
        )
        Text(
            recipe.name,
            Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            Modifier.padding(start = 4.dp, top = 3.dp, bottom = 6.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            recipe.timeLabel?.let { Meta(Ic.Clock, it.text()) }
            rating?.takeIf { it > 0 }?.let { Meta(Ic.Star, Quantities.number(it, 1)) }
        }
    }
}

/** Breite Karte mit Text auf dem Bild. */
@Composable
fun DishBanner(
    recipe: RecipeSummary,
    source: String,
    kicker: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    imageModifier: Modifier = Modifier,
) {
    val nav = LocalNav.current
    val r = remember(recipe, source) { recipe.route(source) }
    Box(
        modifier
            .pressable(
                scale = 0.97f,
                label = stringResource(R.string.action_open_recipe),
                corner = corner,
                light = Color.White.copy(alpha = 0.24f),
            ) {
                nav.go(r)
            }
            .clip(RoundedCornerShape(corner))
            .semantics(mergeDescendants = true) {}
    ) {
        Box(
            Modifier.shared("img-$source-${recipe.id}", stay = true)
                .fillMaxSize()
                .clip(RoundedCornerShape(corner))
        ) {
            DishImage(recipe.id, recipe.image, Modifier.fillMaxSize().then(imageModifier))
        }
        Box(
            Modifier.fillMaxSize()
                .background(
                    remember {
                        Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xC0000000))
                    }
                )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(22.dp), Arrangement.spacedBy(6.dp)) {
            if (kicker != null)
                Text(
                    kicker,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.86f),
                )
            Text(
                recipe.name,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DishRow(
    recipe: RecipeSummary,
    modifier: Modifier = Modifier,
    source: String? = null,
    shape: Shape = CardShape,
    divider: Boolean = false,
    trailing: @Composable () -> Unit = {},
    onClick: (() -> Unit)? = null,
) {
    val nav = LocalNav.current
    Row(
        modifier
            .pressable(scale = 0.975f) {
                if (onClick != null) onClick() else nav.go(recipe.route(source ?: "row"))
            }
            .fillMaxWidth()
            .then(
                if (LocalOnCard.current) Modifier.padding(vertical = 6.dp)
                else
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest, shape)
                        .divider(divider, start = 88.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
            ),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        val img = if (source != null) Modifier.shared("img-$source-${recipe.id}") else Modifier
        DishImage(
            recipe.id,
            recipe.image,
            img.size(60.dp).clip(RoundedCornerShape(14.dp)),
            MealieApi.ImageSize.Card,
        )
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Text(
                recipe.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            recipe.timeLabel?.let { Meta(Ic.Clock, it.text()) }
        }
        trailing()
    }
}
