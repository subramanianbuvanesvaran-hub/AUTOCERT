package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AutoCertExtendedColors(
    val charcoalBlack: Color = CharcoalBlack,
    val deepCharcoal: Color = DeepCharcoal,
    val elevatedCharcoal: Color = ElevatedCharcoal,
    val subtleBorder: Color = SubtleBorder,
    val auroraGreen: Color = AuroraGreen,
    val brightAuroraGreen: Color = BrightAuroraGreen,
    val deepAuroraGreen: Color = DeepAuroraGreen,
    val christmasRed: Color = ChristmasRed,
    val deepChristmasRed: Color = DeepChristmasRed,
    val mutedGrey: Color = MutedGrey,
    val queuedBlue: Color = QueuedBlue,
    val amberWarning: Color = AmberWarning
)

val LocalAutoCertColors = staticCompositionLocalOf { AutoCertExtendedColors() }

private val AutoCertDarkColorScheme = darkColorScheme(
    primary = AuroraGreen,
    onPrimary = CharcoalBlack,
    primaryContainer = DeepAuroraGreen.copy(alpha = 0.25f),
    onPrimaryContainer = BrightAuroraGreen,
    secondary = ChristmasRed,
    onSecondary = PureWhite,
    secondaryContainer = DeepChristmasRed.copy(alpha = 0.28f),
    onSecondaryContainer = PureWhite,
    tertiary = QueuedBlue,
    onTertiary = PureWhite,
    background = CharcoalBlack,
    onBackground = PureWhite,
    surface = DeepCharcoal,
    onSurface = PureWhite,
    surfaceVariant = ElevatedCharcoal,
    onSurfaceVariant = MutedGrey,
    outline = SubtleBorder,
    outlineVariant = SubtleBorder.copy(alpha = 0.6f),
    error = ChristmasRed,
    onError = PureWhite,
    errorContainer = DeepChristmasRed.copy(alpha = 0.3f),
    onErrorContainer = PureWhite
)

private val AutoCertShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AutoCertTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = AutoCertExtendedColors()
    CompositionLocalProvider(LocalAutoCertColors provides extendedColors) {
        MaterialTheme(
            colorScheme = AutoCertDarkColorScheme,
            typography = AutoCertTypography,
            shapes = AutoCertShapes,
            content = content
        )
    }
}
