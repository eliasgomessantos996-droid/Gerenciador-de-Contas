package com.gerenciadordecontas.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.ui.components.pressScale
import com.gerenciadordecontas.ui.theme.Palette

enum class Tab(
    val route: Any,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
    /** Share of the bar; the longest name needs more of it. */
    val weight: Float,
    /** For who uses large text. */
    @param:StringRes val shortLabel: Int = label,
) {
    ACCOUNTS(AccountsRoute, R.string.tab_accounts, R.drawable.ic_group, R.drawable.ic_group_fill, 1f),
    TIMER(TimerRoute, R.string.tab_timer, R.drawable.ic_timer, R.drawable.ic_timer_fill, 1.7f, R.string.tab_timer_short),
    SHOP(ShopRoute, R.string.tab_shop, R.drawable.ic_shop_outline, R.drawable.ic_shop, 1f),
    TRADE(TradeRoute, R.string.tab_trade, R.drawable.ic_calculate, R.drawable.ic_calculate_fill, 1f),
    FRUITS(FruitsRoute, R.string.tab_fruits, R.drawable.ic_fruit, R.drawable.ic_fruit_fill, 1f),
}

private val totalWeight = Tab.entries.map { it.weight }.sum()

/** From this text size on, the longest name would be too small to read. */
private const val LARGE_TEXT = 1.2f

/** Space the dock takes above the system bar. Tab screens leave this free at the end of their lists. */
val DockHeight = 84.dp

/** The bottom bar. A block slides under the tab that is open. [available] is shown on the timer tab. */
@Composable
fun Dock(selected: Tab, available: Int, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val slide = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    val start by animateFloatAsState(Tab.entries.take(selected.ordinal).map { it.weight }.sum() / totalWeight, slide, label = "start")
    val width by animateFloatAsState(selected.weight / totalWeight, slide, label = "width")
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to Palette.Abyss.copy(alpha = 0.92f), 1f to Palette.Abyss))
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(top = 6.dp, bottom = 8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(DockHeight - 14.dp)
                .clip(shape)
                .background(Palette.Hull)
                .border(1.dp, Palette.Line.copy(alpha = 0.7f), shape)
                .padding(6.dp)
                .drawBehind {
                    drawRoundRect(
                        Palette.HullHigh,
                        Offset(size.width * start, 0f),
                        Size(size.width * width, size.height),
                        CornerRadius(20.dp.toPx()),
                    )
                }
                .selectableGroup(),
        ) {
            Tab.entries.forEach { tab ->
                DockItem(
                    tab = tab,
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(tab.weight),
                    badge = if (tab == Tab.TIMER) available else 0,
                )
            }
        }
    }
}

@Composable
private fun DockItem(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, badge: Int = 0) {
    val color by animateColorAsState(if (selected) Palette.Gold else Palette.Mist, label = "tab")
    val interactions = remember { MutableInteractionSource() }
    Column(
        modifier
            .fillMaxHeight()
            .selectable(selected, interactions, indication = null, role = Role.Tab, onClick = onClick)
            .pressScale(interactions, pressed = 0.9f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Box {
            Crossfade(selected, label = "icon") {
                Icon(painterResource(if (it) tab.selectedIcon else tab.icon), null, Modifier.size(24.dp), tint = color)
            }
            if (badge > 0) Badge(badge, Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = (-4).dp))
        }
        // The bar does not grow with the text size of the phone, so a long name may get smaller than usual instead of being cut.
        val textScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        BasicText(
            text = stringResource(if (textScale > LARGE_TEXT) tab.shortLabel else tab.label),
            style = MaterialTheme.typography.labelMedium.copy(textAlign = TextAlign.Center),
            color = { color },
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp / textScale, maxFontSize = 12.sp, stepSize = 0.25.sp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
    }
}

/** How many accounts can roll now. */
@Composable
private fun Badge(count: Int, modifier: Modifier = Modifier) {
    val description = pluralStringResource(R.plurals.available_count, count, count)
    Text(
        count.toString(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        color = Palette.SeaInk,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Palette.Sea)
            .padding(horizontal = 5.dp)
            .semantics { contentDescription = description },
    )
}

/** What a message at the bottom shows. The [next] step is offered before the option of undoing. */
class MessageVisuals(
    override val message: String,
    override val actionLabel: String?,
    val next: Next? = null,
) : SnackbarVisuals {
    class Next(val label: String, @param:DrawableRes val icon: Int, val action: () -> Unit)

    override val duration = if (actionLabel == null && next == null) SnackbarDuration.Short else SnackbarDuration.Long
    override val withDismissAction = false
}

@Composable
fun AppSnackbar(data: SnackbarData) {
    val visuals = data.visuals as MessageVisuals
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.Foam)
            .padding(start = 18.dp, end = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                visuals.message,
                style = MaterialTheme.typography.titleSmall,
                color = Palette.Abyss,
                modifier = Modifier.weight(1f).padding(top = 14.dp, bottom = if (visuals.next == null) 14.dp else 0.dp),
            )
            if (visuals.next == null) visuals.actionLabel?.let { MessageAction(it, data::performAction) }
        }
        if (visuals.next != null) {
            FlowRow(Modifier.align(Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) {
                visuals.actionLabel?.let { MessageAction(it, data::performAction) }
                MessageAction(visuals.next.label, {
                    data.dismiss()
                    visuals.next.action()
                }, icon = visuals.next.icon)
            }
        }
    }
}

@Composable
private fun MessageAction(text: String, onClick: () -> Unit, @DrawableRes icon: Int? = null) {
    val ink = Color(0xFF9A4A00)
    TextButton(onClick) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.padding(end = 6.dp).size(20.dp), tint = ink)
        Text(text, style = MaterialTheme.typography.titleSmall, color = ink)
    }
}
