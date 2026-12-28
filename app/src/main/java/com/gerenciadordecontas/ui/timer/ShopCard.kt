package com.gerenciadordecontas.ui.timer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.FruitRow
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** Counts to the next change of the shop and keeps the [wishes], the fruits to look for in it. */
@Composable
fun ShopCard(
    now: State<Long>,
    notices: Set<Int>,
    onChooseNotices: (Set<Int>) -> Unit,
    wishes: List<Fruit>,
    onChooseWishes: () -> Unit,
    onOpenFruit: (Fruit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val next by remember { derivedStateOf { Shop.nextChange(now.value) } }
    ClockCard(
        title = stringResource(R.string.shop_changes_in),
        icon = R.drawable.ic_shop,
        color = Palette.Tide,
        next = next,
        now = { now.value },
        progress = { Shop.progress(now.value) },
        bell = stringResource(R.string.shop_notice),
        ringing = notices.isNotEmpty(),
        onRing = { onChooseNotices(if (it) Shop.everyChange else emptySet()) },
        modifier = modifier,
        footnote = {
            if (wishes.isNotEmpty()) {
                Row(
                    Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_heart_fill), stringResource(R.string.wishes), Modifier.size(16.dp), tint = Palette.Heart)
                    FruitRow(wishes, max = if (LocalDensity.current.fontScale > 1.25f) 3 else 4, size = 25.dp)
                }
            }
        },
    ) {
        Text(stringResource(R.string.shop_times), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        ClockTimes(
            Shop.nextDay(next - 1).map { change ->
                val position = Shop.position(change)
                ClockTime(
                    time = change,
                    isNext = change == next,
                    rings = position in notices,
                    description = stringResource(R.string.shop_notice_at, clockText(change)),
                    onRing = { onChooseNotices(if (it) notices + position else notices - position) },
                )
            },
            color = Palette.Tide,
        )
        Wishes(wishes, onChooseWishes, onOpenFruit)
    }
}

@Composable
private fun Wishes(wishes: List<Fruit>, onChoose: () -> Unit, onOpenFruit: (Fruit) -> Unit) {
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.wishes), style = MaterialTheme.typography.titleSmall)
        if (wishes.isEmpty()) {
            Text(stringResource(R.string.wishes_empty), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (fruit in wishes) Wish(fruit, onClick = { onOpenFruit(fruit) })
            }
        }
        SoftButton(
            stringResource(if (wishes.isEmpty()) R.string.wishes_choose else R.string.wishes_change),
            onChoose,
            icon = R.drawable.ic_heart_fill,
            color = Palette.Heart,
        )
    }
}

@Composable
private fun Wish(fruit: Fruit, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(lerp(Palette.Hull, fruit.rarity.color, 0.2f))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FruitImage(fruit, Modifier.size(32.dp))
        Text(fruit.name, style = MaterialTheme.typography.labelLarge)
    }
}
