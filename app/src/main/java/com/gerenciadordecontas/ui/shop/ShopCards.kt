package com.gerenciadordecontas.ui.shop

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.SiteProblem
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.domain.Freshness
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.timer.ClockBadge

val Shop.color: Color
    get() = when (this) {
        Shop.NORMAL -> Palette.Tide
        Shop.MIRAGE -> Palette.Orchid
    }

val Shop.icon: Int
    @DrawableRes get() = when (this) {
        Shop.NORMAL -> R.drawable.ic_shop
        Shop.MIRAGE -> R.drawable.ic_mirage
    }

val Shop.label: Int
    @StringRes get() = when (this) {
        Shop.NORMAL -> R.string.shop_normal
        Shop.MIRAGE -> R.string.shop_mirage
    }

/** A small sign that a fruit is on sale right now, and where. */
@Composable
fun ShopMarks(shops: List<Shop>, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(Palette.Abyss.copy(alpha = 0.7f)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (shop in shops) {
            val description = stringResource(if (shop == Shop.NORMAL) R.string.on_sale_normal else R.string.on_sale_mirage)
            Icon(painterResource(shop.icon), description, Modifier.size(15.dp), tint = shop.color)
        }
    }
}

/** The two shops at a glance: how long until each one changes and what it is selling. A tap opens the [ShopScreen]. */
@Composable
fun ShopCards(now: State<Long>, stock: StockState, wishes: List<Fruit>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (LocalDensity.current.fontScale > 1.25f) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (shop in Shop.entries) ShopCard(shop, now, stock, wishes, onOpen)
        }
    } else {
        Row(modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (shop in Shop.entries) ShopCard(shop, now, stock, wishes, onOpen, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

private const val MAX_PICTURES = 8

@Composable
private fun ShopCard(
    shop: Shop,
    now: State<Long>,
    stock: StockState,
    wishes: List<Fruit>,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val freshness by remember(shop, stock.stocks) { derivedStateOf { stock.freshness(shop, now.value) } }
    val onSale by remember(shop, stock.stocks) { derivedStateOf { stock.stocks?.likely(shop, now.value) } }
    BlockCard(modifier, onOpen, padding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ClockBadge(shop.icon, shop.color, { shop.progress(now.value) }, size = 42.dp)
                Column {
                    Text(stringResource(shop.label), style = MaterialTheme.typography.labelMedium, color = Palette.Mist, maxLines = 1)
                    Text(formatCountdown(shop.nextChange(now.value) - now.value), style = CountdownStyle, color = shop.color, maxLines = 1)
                }
            }
            val fruits = onSale?.fruits.orEmpty()
            if (fruits.isEmpty()) {
                // There may be only what is newer than this version of the app.
                val names = onSale?.unknown.orEmpty().joinToString()
                Text(names.ifEmpty { stringResource(stock.whyEmpty(freshness)) }, style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
            } else {
                val names = fruits.joinToString { it.name }
                FlowRow(
                    Modifier.semantics { contentDescription = names },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val (wished, others) = fruits.partition { it in wishes }
                    (wished + others).take(MAX_PICTURES).forEach { FruitBlock(it, 28.dp, wished = it in wishes) }
                    if (fruits.size > MAX_PICTURES) {
                        Text("+${fruits.size - MAX_PICTURES}", style = MaterialTheme.typography.labelMedium, color = Palette.Mist)
                    }
                }
                if (freshness == Freshness.UNCHANGED) {
                    Text(stringResource(R.string.shop_unchanged_short), style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
                }
            }
        }
    }
}

/** What to say, in very few words, in the place of the fruits. */
@StringRes
private fun StockState.whyEmpty(freshness: Freshness): Int = when {
    problem == null && freshness == Freshness.LATE -> R.string.shop_late_short
    isReading || problem == null -> R.string.shop_reading
    problem == SiteProblem.NO_ANSWER -> R.string.shop_offline
    else -> R.string.shop_unavailable
}
