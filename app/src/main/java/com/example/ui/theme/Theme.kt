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
import androidx.compose.ui.unit.dp
import com.example.model.CardColorKey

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
    warning = WarningColor,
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
    heroContainer = DarkCardForest,
    onHeroContainer = DarkOnCardForest,
    heroSubtext = Color(0xFFDCEBFF),
    success = SuccessDark,
    onSuccess = OnSuccess,
    warning = WarningColor,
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

object VynceTheme {
    val colors: VynceExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalVynceColors.current

    // Background ONLY: flat solid in Light mode; calm slate-navy vertical transition in Dark mode
    val backgroundBrush: Brush
        @Composable
        @ReadOnlyComposable
        get() = if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(colors.backgroundTop, colors.backgroundMid, colors.backgroundBottom)
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(colors.backgroundTop, colors.backgroundTop)
            )
        }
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
