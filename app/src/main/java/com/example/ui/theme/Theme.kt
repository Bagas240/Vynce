package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.model.CardColorKey
import com.example.model.WalletCard

private val VynceLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary,
    surfaceDim = LightSurfaceDim,
    surfaceBright = LightSurfaceBright,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest
)

private val VynceDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary,
    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest
)

private val LightExtendedColors = VynceExtendedColors(
    accent = AccentBlueLight,
    onAccent = OnAccentBlueLight,
    heroContainer = CardForest,
    onHeroContainer = OnCardForest,
    heroSubtext = Color(0xFFE4F1FF),
    success = SuccessLight,
    onSuccess = OnSuccess,
    cardForest = CardForest,
    onCardForest = OnCardForest,
    cardMint = CardMint,
    onCardMint = OnCardMint,
    cardSand = CardSand,
    onCardSand = OnCardSand,
    cardSlate = CardSlate,
    onCardSlate = OnCardSlate,
    cardSage = CardSage,
    onCardSage = OnCardSage,
    cardPlum = CardPlum,
    onCardPlum = OnCardPlum,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    backgroundTop = LightBackground,
    backgroundMid = LightBackground,
    backgroundBottom = LightBackground,
    isDark = false
)

private val DarkExtendedColors = VynceExtendedColors(
    accent = AccentBlueDark,
    onAccent = OnAccentBlueDark,
    heroContainer = DarkPrimaryContainer,
    onHeroContainer = DarkOnPrimaryContainer,
    heroSubtext = Color(0xFFB7C5D6),
    success = SuccessDark,
    onSuccess = OnSuccess,
    cardForest = DarkCardForest,
    onCardForest = DarkOnCardForest,
    cardMint = DarkCardMint,
    onCardMint = DarkOnCardMint,
    cardSand = DarkCardSand,
    onCardSand = DarkOnCardSand,
    cardSlate = DarkCardSlate,
    onCardSlate = DarkOnCardSlate,
    cardSage = DarkCardSage,
    onCardSage = DarkOnCardSage,
    cardPlum = DarkCardPlum,
    onCardPlum = DarkOnCardPlum,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    backgroundTop = DarkBackground,
    backgroundMid = DarkBackgroundMid,
    backgroundBottom = DarkBackgroundGradientBottom,
    isDark = true
)

val LocalVynceColors = staticCompositionLocalOf { LightExtendedColors }

val VynceShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val LightBackgroundBrush = Brush.verticalGradient(
    colors = listOf(LightBackground, LightBackground)
)

private val DarkBackgroundBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF172233), DarkBackground, DarkBackgroundGradientBottom)
)

object VynceTheme {
    val colors: VynceExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalVynceColors.current

    // Calm matte charcoal in Dark mode, crisp daylight paper in Light mode
    val backgroundBrush: Brush
        @Composable
        @ReadOnlyComposable
        get() = if (colors.isDark) DarkBackgroundBrush else LightBackgroundBrush
}

@Composable
@ReadOnlyComposable
fun CardColorKey.containerAndContentColors(): Pair<Color, Color> {
    val c = VynceTheme.colors
    return when (this) {
        CardColorKey.CARD_FOREST -> c.cardForest to c.onCardForest
        CardColorKey.CARD_MINT -> c.cardMint to c.onCardMint
        CardColorKey.CARD_SAND -> c.cardSand to c.onCardSand
        CardColorKey.CARD_SLATE -> c.cardSlate to c.onCardSlate
        CardColorKey.CARD_SAGE -> c.cardSage to c.onCardSage
        CardColorKey.CARD_PLUM -> c.cardPlum to c.onCardPlum
    }
}

fun parseHexColorOrNull(hex: String): Color? {
    val clean = hex.trim()
    if (clean.isEmpty()) return null
    val normalized = if (clean.startsWith("#")) clean else "#$clean"
    if (normalized.length != 7 && normalized.length != 9) return null
    return try {
        Color(android.graphics.Color.parseColor(normalized))
    } catch (_: IllegalArgumentException) {
        null
    }
}

fun contrastForegroundFor(background: Color): Color {
    return if (background.luminance() > 0.46f) Color(0xFF081624) else Color.White
}

@Composable
@ReadOnlyComposable
fun WalletCard.resolveContainerAndContentColors(): Pair<Color, Color> {
    val customBg = parseHexColorOrNull(customColorHex)
    return if (customBg != null) {
        customBg to contrastForegroundFor(customBg)
    } else {
        color.containerAndContentColors()
    }
}

@Composable
fun VynceAppTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VynceDarkColorScheme else VynceLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalVynceColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VynceTypography,
            shapes = VynceShapes,
            content = content
        )
    }
}
