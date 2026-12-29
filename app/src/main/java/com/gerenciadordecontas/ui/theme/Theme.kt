package com.gerenciadordecontas.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Demand
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.GamePass
import com.gerenciadordecontas.domain.Rarity
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.Trend

/** The sea at night, so that the fruits are the most colourful thing on the screen. The app is dark only. */
object Palette {
    val Abyss = Color(0xFF07101A)
    val Deep = Color(0xFF0C1926)
    val Hull = Color(0xFF122232)
    val HullHigh = Color(0xFF1B3146)
    val Line = Color(0xFF28435C)

    val Foam = Color(0xFFEDF5FB)
    val Mist = Color(0xFFA5BACB)
    val Fog = Color(0xFF7F97AB)

    /** Main actions. */
    val Gold = Color(0xFFFFC53D)
    val GoldInk = Color(0xFF2A1C00)

    /** An account that can roll. */
    val Sea = Color(0xFF35E0A1)
    val SeaInk = Color(0xFF00291B)

    /** An account that has just started to wait. */
    val Ember = Color(0xFFFF7A59)

    /** The fruit shop, and the user's side of a trade. */
    val Tide = Color(0xFF62C8FF)

    /** The shop of Mirage Island, and the other side of a trade. */
    val Orchid = Color(0xFFC79BFF)

    /** The Christmas presents. */
    val Holly = Color(0xFFFF6F7D)

    /** The fruits the user wants. */
    val Heart = Color(0xFFFF5C8D)

    val Danger = Color(0xFFFF7079)

    /** Colours the user can give to an account, by index. Only ever append: the index is saved. */
    val accounts = listOf(
        Color(0xFF4DB2FF),
        Color(0xFFB18CFF),
        Color(0xFFFF7EC0),
        Color(0xFFFF8E6B),
        Color(0xFFFFCB52),
        Color(0xFF8FDD5B),
        Color(0xFF3FDDC2),
        Color(0xFFB9C7D6),
    )

    fun account(index: Int): Color = accounts[index.mod(accounts.size)]
}

/** The colours the game uses for each rarity, lightened enough to be read on the dark background. */
val Rarity.color: Color
    get() = when (this) {
        Rarity.COMMON -> Color(0xFFB4C2CF)
        Rarity.UNCOMMON -> Color(0xFF5CB3FF)
        Rarity.RARE -> Color(0xFFB08CFF)
        Rarity.LEGENDARY -> Color(0xFFFF76CF)
        Rarity.MYTHICAL -> Color(0xFFFF6B73)
    }

/** Game passes are golden, like the frame of a permanent fruit: both cost Robux. */
val Tradable.color: Color
    get() = when (this) {
        is Fruit -> rarity.color
        is GamePass -> Palette.Gold
    }

val Demand.color: Color
    get() = when (this) {
        Demand.LOW -> Palette.Mist
        Demand.MEDIUM -> Palette.Tide
        Demand.HIGH -> Palette.Sea
    }

val Trend.color: Color
    get() = when (this) {
        Trend.OVERPAID, Trend.RISING -> Palette.Sea
        Trend.UNDERPAID, Trend.FALLING -> Palette.Ember
        Trend.UNSTABLE -> Palette.Orchid
    }

private val Rubik = FontFamily(
    Font(R.font.rubik_regular, FontWeight.Normal),
    Font(R.font.rubik_medium, FontWeight.Medium),
    Font(R.font.rubik_semibold, FontWeight.SemiBold),
    Font(R.font.rubik_bold, FontWeight.Bold),
    Font(R.font.rubik_extrabold, FontWeight.ExtraBold),
)

/** For names and passwords: 0/O and 1/l/I cannot be mistaken for one another. */
val CodeStyle = TextStyle(
    fontFamily = FontFamily(Font(R.font.jetbrains_mono_medium, FontWeight.Medium)),
    fontWeight = FontWeight.Medium,
    fontSize = 17.sp,
    lineHeight = 24.sp,
)

/** All digits have the same width, so the countdown does not shake. */
val CountdownStyle = TextStyle(
    fontFamily = Rubik,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum",
    fontSize = 18.sp,
    lineHeight = 22.sp,
)

private fun rubik(size: Int, line: Int, weight: FontWeight, spacing: Float = 0f) =
    TextStyle(fontFamily = Rubik, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.em)

private val typography = Typography(
    displayLarge = rubik(48, 52, FontWeight.ExtraBold, -0.02f),
    displayMedium = rubik(40, 46, FontWeight.ExtraBold, -0.02f),
    displaySmall = rubik(34, 40, FontWeight.ExtraBold, -0.015f),
    headlineLarge = rubik(30, 36, FontWeight.ExtraBold, -0.015f),
    headlineMedium = rubik(26, 32, FontWeight.ExtraBold, -0.01f),
    headlineSmall = rubik(22, 28, FontWeight.Bold, -0.01f),
    titleLarge = rubik(20, 26, FontWeight.Bold),
    titleMedium = rubik(17, 22, FontWeight.SemiBold),
    titleSmall = rubik(15, 20, FontWeight.SemiBold),
    bodyLarge = rubik(16, 24, FontWeight.Normal),
    bodyMedium = rubik(14, 20, FontWeight.Normal),
    bodySmall = rubik(13, 18, FontWeight.Normal),
    labelLarge = rubik(15, 20, FontWeight.SemiBold),
    labelMedium = rubik(13, 16, FontWeight.Medium),
    labelSmall = rubik(11, 14, FontWeight.Medium),
)

private val colors = darkColorScheme(
    primary = Palette.Gold,
    onPrimary = Palette.GoldInk,
    secondary = Palette.Sea,
    onSecondary = Palette.SeaInk,
    background = Palette.Abyss,
    onBackground = Palette.Foam,
    surface = Palette.Deep,
    onSurface = Palette.Foam,
    surfaceVariant = Palette.HullHigh,
    onSurfaceVariant = Palette.Mist,
    surfaceContainerLowest = Palette.Abyss,
    surfaceContainerLow = Palette.Deep,
    surfaceContainer = Palette.Hull,
    surfaceContainerHigh = Palette.Hull,
    surfaceContainerHighest = Palette.HullHigh,
    outline = Palette.Line,
    outlineVariant = Palette.Line,
    error = Palette.Danger,
    onError = Palette.Abyss,
    scrim = Color.Black,
)

private val shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
        CompositionLocalProvider(LocalContentColor provides Palette.Foam, content = content)
    }
}
