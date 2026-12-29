package app.mealie.client.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxScope
import android.os.Build
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import app.mealie.client.ui.theme.divider
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.CardShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import app.mealie.client.data.MealieApi
import app.mealie.client.data.RecipeSummary
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.shared
import app.mealie.client.ui.theme.DishSchemes
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Leitfarbe je Gericht. Wird schon beim Anzeigen der Karte ermittelt, damit das Öffnen sofort farbig ist. */
object Seeds {
    private val map = mutableStateMapOf<String, Int>()
    private val asked = HashSet<String>()
    operator fun get(id: String): Int? = map[id]

    suspend fun ensure(ctx: Context, id: String, url: String?) {
        if (url == null || id in map || !asked.add(id)) return
        val seed = withContext(Dispatchers.Default) {
            val r = SingletonImageLoader.get(ctx).execute(ImageRequest.Builder(ctx).data(url).size(96).allowHardware(false).build())
            val bmp = (r as? SuccessResult)?.image?.toBitmap() ?: return@withContext null
            val soft = if (bmp.config == Bitmap.Config.HARDWARE) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
            val p = Palette.from(soft).maximumColorCount(12).generate()
            (p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.darkVibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch)?.rgb
        }
        if (seed != null) map[id] = seed else asked.remove(id)
    }
}

@Composable
fun DishImage(
    id: String, version: String?, modifier: Modifier = Modifier, size: MealieApi.ImageSize = MealieApi.ImageSize.Card,
    description: String? = null, scale: ContentScale = ContentScale.Crop,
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
        val warm = remember(id) { listOf(Color(0xFFFF9F5A), Color(0xFF6CC47A), Color(0xFF7FA8F5))[(id.hashCode() and 0xFFFF) % 3] }
        val back = remember(warm, base) { Brush.linearGradient(listOf(lerp(base.surfaceContainerLowest, warm, 0.16f), lerp(base.surfaceContainerLowest, warm, 0.42f))) }
        Box(modifier.background(back), Alignment.Center) { Icon(Ic.CookingPot, null, Modifier.fillMaxSize(0.28f), (if (dark) Color.White else warm).copy(alpha = if (dark) 0.5f else 0.9f)) }
        return
    }
    val req = remember(url) {
        ImageRequest.Builder(ctx).data(url).memoryCacheKey(url).apply {
            // Beim Öffnen steht sofort das Kartenbild; das scharfe Original blendet darüber ein.
            if (size == MealieApi.ImageSize.Full) placeholderMemoryCacheKey(api.image(id, version, MealieApi.ImageSize.Card))
        }.build()
    }
    AsyncImage(req, description, modifier.background(back), contentScale = scale)
}

@Composable
fun Meta(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), color)
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** Karte im Raster: Bild trägt, Text steht frei darunter. */
@Composable
fun DishCard(recipe: RecipeSummary, source: String, modifier: Modifier = Modifier, ratio: Float = 0.86f, rating: Double? = recipe.rating) {
    val nav = LocalNav.current
    val r = remember(recipe, source) { recipe.route(source) }
    Column(modifier.pressable(label = "Rezept öffnen", corner = 20.dp, light = Color.White.copy(alpha = 0.24f)) { nav.go(r) }.semantics(mergeDescendants = true) {}) {
        DishImage(recipe.id, recipe.image, Modifier.shared("img-$source-${recipe.id}", 20.dp, 0.dp).fillMaxWidth().aspectRatio(ratio).clip(CardShape))
        Text(recipe.name, Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(start = 4.dp, top = 3.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp)) {
            recipe.timeLabel?.let { Meta(Ic.Clock, it) }
            rating?.takeIf { it > 0 }?.let { Meta(Ic.Star, if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it)) }
        }
    }
}

/** Breite Karte mit Text auf dem Bild. */
@Composable
fun DishBanner(recipe: RecipeSummary, source: String, kicker: String?, modifier: Modifier = Modifier, corner: Dp = 24.dp, imageModifier: Modifier = Modifier) {
    val nav = LocalNav.current
    val r = remember(recipe, source) { recipe.route(source) }
    Box(modifier.pressable(scale = 0.97f, label = "Rezept öffnen", corner = corner, light = Color.White.copy(alpha = 0.24f)) { nav.go(r) }.clip(RoundedCornerShape(corner)).semantics(mergeDescendants = true) {}) {
        Box(Modifier.shared("img-$source-${recipe.id}", corner, 0.dp).fillMaxSize().clip(RoundedCornerShape(corner))) {
            DishImage(recipe.id, recipe.image, Modifier.fillMaxSize().then(imageModifier))
        }
        Box(Modifier.fillMaxSize().background(remember { Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xC0000000)) }))
        Column(Modifier.align(Alignment.BottomStart).padding(22.dp), Arrangement.spacedBy(6.dp)) {
            if (kicker != null) Text(kicker, style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.86f))
            Text(recipe.name, style = MaterialTheme.typography.headlineLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DishRow(recipe: RecipeSummary, modifier: Modifier = Modifier, source: String? = null, shape: Shape = CardShape, divider: Boolean = false, trailing: @Composable () -> Unit = {}, onClick: (() -> Unit)? = null) {
    val nav = LocalNav.current
    Row(
        modifier.pressable(scale = 0.975f) { if (onClick != null) onClick() else nav.go(recipe.route(source ?: "row")) }
            .fillMaxWidth().then(if (LocalOnCard.current) Modifier.padding(vertical = 6.dp) else Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest, shape).divider(divider, start = 88.dp).padding(horizontal = 14.dp, vertical = 10.dp)),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        val img = if (source != null) Modifier.shared("img-$source-${recipe.id}", 14.dp, 0.dp) else Modifier
        DishImage(recipe.id, recipe.image, img.size(60.dp).clip(RoundedCornerShape(14.dp)), MealieApi.ImageSize.Card)
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Text(recipe.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            recipe.timeLabel?.let { Meta(Ic.Clock, it) }
        }
        trailing()
    }
}

/** Das Foto spiegelt sich weich auf dem Grund unter der Karte, als stünde sie auf einer matten Fläche. */
@Composable
fun BoxScope.Reflection(id: String, image: String?) {
    if (Build.VERSION.SDK_INT < 31) return
    val strength = if (LocalDark.current) 0.75f else 0.55f
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(76.dp).graphicsLayer {
            translationY = 42.dp.toPx(); scaleY = -1f; alpha = strength
            val b = 20.dp.toPx(); renderEffect = BlurEffect(b, b, TileMode.Decal); clip = false
        }.padding(horizontal = 14.dp),
    ) { DishImage(id, image, Modifier.fillMaxSize(), description = null) }
}
