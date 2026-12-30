package com.gerenciadordecontas.ui.components

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Demand
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitType
import com.gerenciadordecontas.domain.GamePass
import com.gerenciadordecontas.domain.GamePassCatalog
import com.gerenciadordecontas.domain.Rarity
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.Trend
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val Rarity.label: Int
    @StringRes get() = when (this) {
        Rarity.COMMON -> R.string.rarity_common
        Rarity.UNCOMMON -> R.string.rarity_uncommon
        Rarity.RARE -> R.string.rarity_rare
        Rarity.LEGENDARY -> R.string.rarity_legendary
        Rarity.MYTHICAL -> R.string.rarity_mythical
    }

/** The rarity of a fruit, or that it is a game pass. */
val Tradable.kind: Int
    @StringRes get() = when (this) {
        is Fruit -> rarity.label
        is GamePass -> R.string.game_pass
    }

val FruitType.label: Int
    @StringRes get() = when (this) {
        FruitType.NATURAL -> R.string.type_natural
        FruitType.ELEMENTAL -> R.string.type_elemental
        FruitType.BEAST -> R.string.type_beast
    }

val Demand.label: Int
    @StringRes get() = when (this) {
        Demand.LOW -> R.string.demand_low
        Demand.MEDIUM -> R.string.demand_medium
        Demand.HIGH -> R.string.demand_high
    }

val Trend.label: Int
    @StringRes get() = when (this) {
        Trend.OVERPAID -> R.string.trend_overpaid
        Trend.UNDERPAID -> R.string.trend_underpaid
        Trend.RISING -> R.string.trend_rising
        Trend.FALLING -> R.string.trend_falling
        Trend.UNSTABLE -> R.string.trend_unstable
    }

val Trend.icon: Int
    @DrawableRes get() = when (this) {
        Trend.OVERPAID, Trend.RISING -> R.drawable.ic_trend_up
        Trend.UNDERPAID, Trend.FALLING -> R.drawable.ic_trend_down
        Trend.UNSTABLE -> R.drawable.ic_trend_unstable
    }

/** Decoded pictures. They are few and small, and keeping them all makes the grid scroll without hiccups. */
object ItemImages {
    private val images = ConcurrentHashMap<Int, ImageBitmap>()

    fun cached(@DrawableRes id: Int): ImageBitmap? = images[id]

    fun load(resources: Resources, @DrawableRes id: Int): ImageBitmap =
        images.getOrPut(id) { BitmapFactory.decodeResource(resources, id).asImageBitmap() }

    fun loadAll(resources: Resources) = (FruitCatalog.all + GamePassCatalog.all).forEach { load(resources, it.image) }
}

@Composable
fun ItemImage(item: Tradable, modifier: Modifier = Modifier, alpha: Float = 1f) {
    val resources = LocalResources.current
    var image by remember(item) { mutableStateOf(ItemImages.cached(item.image)) }
    LaunchedEffect(item) {
        if (image == null) image = withContext(Dispatchers.Default) { ItemImages.load(resources, item.image) }
    }
    val bitmap = image
    if (bitmap == null) Spacer(modifier) else Image(bitmap, contentDescription = null, modifier, alpha = alpha)
}

/** A small picture on the colour of the rarity. One the user is looking for gets a frame. */
@Composable
fun FruitBlock(fruit: Fruit, size: Dp, modifier: Modifier = Modifier, wished: Boolean = false) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(lerp(Palette.Hull, if (wished) Palette.Heart else fruit.rarity.color, 0.2f))
            .then(if (wished) Modifier.border(1.5.dp, Palette.Heart, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        ItemImage(fruit, Modifier.fillMaxSize().padding(3.dp))
    }
}

/** The first [fruits] in a row, with the number of the ones that did not fit. */
@Composable
fun FruitRow(fruits: List<Fruit>, modifier: Modifier = Modifier, max: Int = 5, size: Dp = 34.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        fruits.take(max).forEach { FruitBlock(it, size) }
        if (fruits.size > max) {
            Text("+${fruits.size - max}", style = MaterialTheme.typography.labelMedium, color = Palette.Mist, maxLines = 1, softWrap = false)
        }
    }
}

/** A fruit with its name, in a list that flows like text. The [badge] goes at the end. */
@Composable
fun FruitChip(fruit: Fruit, onClick: () -> Unit, modifier: Modifier = Modifier, badge: (@Composable () -> Unit)? = null) {
    Row(
        modifier
            .clip(RoundedCornerShape(13.dp))
            .background(lerp(Palette.Hull, fruit.rarity.color, 0.2f))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ItemImage(fruit, Modifier.size(32.dp))
        Text(fruit.name, style = MaterialTheme.typography.labelLarge)
        badge?.invoke()
    }
}

/**
 * A fruit or a game pass in a grid.
 *
 * @param quantity how many there are, shown in the corner when it says something.
 * @param highlighted whether it is one the user has; the others are shown a little faded.
 * @param value trade value, shown instead of the [kind], which the colour already tells.
 * @param footer replaces the last line, for example with a stepper.
 * @param badge goes in the lower corner of the picture.
 */
@Composable
fun ItemTile(
    item: Tradable,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    quantity: Int = 0,
    highlighted: Boolean = true,
    wished: Boolean = false,
    value: Long? = null,
    footer: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    val color = item.color
    val shape = RoundedCornerShape(20.dp)
    val interactions = remember { MutableInteractionSource() }
    val light by animateFloatAsState(if (highlighted) 1f else 0f, label = "light")
    val kind = stringResource(item.kind)
    Column(
        modifier
            .pressScale(interactions, pressed = 0.94f)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(lerp(Palette.Hull, color, 0.05f + 0.17f * light), lerp(Palette.Hull, color, 0.02f + 0.03f * light)),
                ),
            )
            .border(1.dp, color.copy(alpha = 0.14f + 0.3f * light), shape)
            .clickable(interactions, ripple(color = color), role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${item.name}, $kind" }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.12f)) {
            ItemImage(
                item,
                Modifier
                    .align(Alignment.Center)
                    .fillMaxSize()
                    .padding(2.dp)
                    .glow(color, strength = 0.22f * light, spread = 0.5f)
                    .then(imageModifier),
                alpha = 0.62f + 0.38f * light,
            )
            if (wished) {
                Icon(
                    painterResource(R.drawable.ic_heart_fill),
                    stringResource(R.string.wished),
                    Modifier.align(Alignment.TopStart).size(18.dp),
                    tint = Palette.Heart,
                )
            }
            if (quantity > 0) QuantityBadge(quantity, color, Modifier.align(Alignment.TopEnd))
            if (badge != null) Box(Modifier.align(Alignment.BottomEnd)) { badge() }
        }
        Spacer(Modifier.height(4.dp))
        val nameStyle = MaterialTheme.typography.labelLarge
        Text(
            item.name,
            modifier = Modifier.height(with(LocalDensity.current) { nameStyle.lineHeight.toDp() }).wrapContentHeight(),
            style = nameStyle,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            // "Dragon (East)" and "Dragon (West)" only differ at the end, so shrink instead of cutting, even when the user has a large text.
            autoSize = TextAutoSize.StepBased(
                minFontSize = 9.sp / LocalDensity.current.fontScale.coerceAtLeast(1f),
                maxFontSize = 15.sp,
                stepSize = 0.5.sp,
            ),
        )
        when {
            footer != null -> footer()
            value != null -> Text(
                TradeValue.compact(value),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Palette.Gold,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 1.dp),
            )
            else -> Text(kind, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

@Composable
private fun QuantityBadge(quantity: Int, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            stringResource(R.string.quantity_badge, quantity),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Palette.Abyss,
        )
    }
}

/** − n +, where the number rolls in the direction of the change. */
@Composable
fun Stepper(
    value: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Foam,
    buttonSize: Dp = 48.dp,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        StepButton(R.drawable.ic_remove, stringResource(R.string.remove_one), color, buttonSize) { onChange(-1) }
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                val up = if (targetState > initialState) 1 else -1
                (slideInVertically { it / 2 * up } + fadeIn()) togetherWith (slideOutVertically { -it / 2 * up } + fadeOut())
            },
            label = "quantity",
        ) {
            Text(it.toString(), style = CountdownStyle, textAlign = TextAlign.Center)
        }
        StepButton(R.drawable.ic_add, stringResource(R.string.add_one), color, buttonSize) { onChange(1) }
    }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, description: String, color: Color, size: Dp, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(size)
            .pressScale(interactions, pressed = 0.86f)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(color.copy(alpha = 0.16f))
            .clickable(interactions, ripple(color = color), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(size * 0.5f), tint = color)
    }
}

/** Pops in with a bounce, the way a rolled fruit lands in front of the player. */
@Composable
fun Modifier.popIn(key: Any): Modifier {
    val shown = remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { shown.value = true }
    val scale by animateFloatAsState(
        if (shown.value) 1f else 0.4f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
        label = "pop",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = ((scale - 0.4f) / 0.4f).coerceIn(0f, 1f)
    }
}
