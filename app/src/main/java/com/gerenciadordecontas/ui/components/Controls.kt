package com.gerenciadordecontas.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** A chunky button that sinks when pressed, like the ones in the game. For the main action of a place. */
@Composable
fun BlockButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    color: Color = Palette.Gold,
    ink: Color = Palette.GoldInk,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val depth = if (compact) 3.dp else 4.dp
    val sink by animateDpAsState(
        targetValue = if (pressed || !enabled) depth else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "sink",
    )
    val face = if (enabled) color else Palette.HullHigh
    val content = if (enabled) ink else Palette.Fog
    Row(
        modifier = modifier
            .heightIn(min = if (compact) 48.dp else 58.dp)
            .drawBehind {
                val radius = CornerRadius((if (compact) 15.dp else 19.dp).toPx())
                val faceSize = Size(size.width, size.height - depth.toPx())
                if (enabled) drawRoundRect(lerp(face, Color.Black, 0.42f), Offset(0f, depth.toPx()), faceSize, radius)
                drawRoundRect(face, Offset(0f, sink.toPx()), faceSize, radius)
            }
            .clickable(interactions, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .offset { IntOffset(0, sink.roundToPx()) }
            .padding(bottom = depth)
            .padding(horizontal = if (compact) 16.dp else 22.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(if (compact) 20.dp else 24.dp), tint = content)
            Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        }
        Text(
            text = text,
            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            color = content,
            textAlign = TextAlign.Center,
        )
    }
}

/** A quiet button, for the actions around the main one. */
@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    color: Color = Palette.Foam,
) {
    val interactions = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressScale(interactions)
            .clip(RoundedCornerShape(15.dp))
            .background(Palette.HullHigh)
            .clickable(interactions, ripple(), role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, color = color, textAlign = TextAlign.Center)
    }
}

/** Two buttons of the same width, side by side. With large text they would not fit, so one goes below the other. */
@Composable
fun ButtonPair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit, modifier: Modifier = Modifier) {
    if (LocalDensity.current.fontScale > 1.25f) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        // Also of the same height, when the text of one of them takes two lines.
        Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            first(Modifier.weight(1f).fillMaxHeight())
            second(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
fun IconBlock(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Palette.Foam,
    background: Color = Palette.HullHigh,
    size: Dp = 48.dp,
    iconModifier: Modifier = Modifier,
) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .pressScale(interactions, pressed = 0.9f)
            .clip(RoundedCornerShape(15.dp))
            .background(background)
            .clickable(interactions, ripple(), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, iconModifier.size(22.dp), tint = tint)
    }
}

@Composable
fun BlockCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactions)
            .clip(shape)
            .background(Palette.Hull)
            .border(1.dp, Palette.Line.copy(alpha = 0.55f), shape)
            .then(if (onClick == null) Modifier else Modifier.clickable(interactions, ripple(), onClick = onClick))
            .padding(padding),
        content = content,
    )
}

@Composable
fun ScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = Palette.Mist)
            }
        }
        action?.invoke()
    }
}

/** Top of the screens that open over the tabs. */
@Composable
fun BackBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_back,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconBlock(icon, stringResource(R.string.back), onBack, background = Palette.Hull)
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                // The name of an account without spaces would be broken anywhere.
                maxLines = if (' ' in title) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Mist,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

/** One line under the title of a screen that opens something: an [icon], a [text] and, at the end, the [content]. */
@Composable
fun Strip(
    @DrawableRes icon: Int,
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(17.dp)
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(interactions)
            .clip(shape)
            .background(Palette.Hull)
            .border(1.dp, Palette.Line.copy(alpha = 0.55f), shape)
            .clickable(interactions, ripple(), role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = color)
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        content()
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Palette.Fog)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, count: Int? = null, color: Color = Palette.Mist) {
    Row(modifier.semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = Palette.Foam)
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Text(count.toString(), style = MaterialTheme.typography.titleSmall, color = Palette.Fog)
        }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Palette.Foam),
        cursorBrush = SolidColor(Palette.Gold),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { field ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(17.dp))
                    .background(Palette.Hull)
                    .border(1.dp, Palette.Line.copy(alpha = 0.55f), RoundedCornerShape(17.dp))
                    .heightIn(min = 52.dp)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_search), null, Modifier.size(22.dp), tint = Palette.Fog)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        val style = MaterialTheme.typography.bodyLarge
                        Text(
                            hint,
                            style = style,
                            color = Palette.Fog,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                        )
                    }
                    field()
                }
                AnimatedVisibility(value.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                    IconBlock(
                        icon = R.drawable.ic_close,
                        description = stringResource(R.string.search_clear),
                        onClick = { onValueChange("") },
                        tint = Palette.Mist,
                        background = Color.Transparent,
                        size = 44.dp,
                    )
                }
            }
        },
    )
}

/** Looks like a [SearchField], but the search happens on another screen. */
@Composable
fun SearchButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(17.dp)
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(interactions)
            .clip(shape)
            .background(Palette.Hull)
            .border(1.dp, Palette.Line.copy(alpha = 0.55f), shape)
            .clickable(interactions, ripple(), role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(22.dp), tint = Palette.Fog)
        val style = MaterialTheme.typography.bodyLarge
        Text(
            text,
            style = style,
            color = Palette.Fog,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        )
    }
}

@Composable
fun FilterBlock(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Foam,
    /** Has to stand out from what is behind it. */
    unselected: Color = Palette.Hull,
) {
    val background by animateColorAsState(if (selected) color else unselected, label = "filter")
    val ink by animateColorAsState(if (selected) Palette.Abyss else color, label = "filterInk")
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressScale(interactions, pressed = 0.94f)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(background)
            .selectable(selected, interactions, ripple(), role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = ink)
    }
}

@Composable
fun EmptyState(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        picture()
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.Mist,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        action()
    }
}

/** A coloured dot and a short text, such as "Disponível há 12 min". */
@Composable
fun StatusLine(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    maxLines: Int = 1,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.5.dp)).background(color))
        Spacer(Modifier.width(7.dp))
        Text(text, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}
