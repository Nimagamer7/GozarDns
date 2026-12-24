package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorBorderSafe = androidx.compose.ui.graphics.Color(0xFF1A313B)

private val GozarDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = SignalCyanMuted,
    onPrimaryContainer = TextPrimary,
    secondary = SignalEmerald,
    onSecondary = ObsidianVoid,
    secondaryContainer = SignalEmeraldMuted,
    onSecondaryContainer = TextPrimary,
    tertiary = SignalAmber,
    onTertiary = ObsidianVoid,
    tertiaryContainer = SignalAmberMuted,
    onTertiaryContainer = TextPrimary,
    error = SignalCoral,
    onError = ObsidianVoid,
    errorContainer = SignalCoralMuted,
    onErrorContainer = TextPrimary,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianDeep,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianDeep,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = ColorBorderSafe,
    outline = SlateCardBorder,
    outlineVariant = SlateElevated
)

private val GozarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GozarDnsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GozarDarkColorScheme,
        typography = Typography,
        shapes = GozarShapes,
        content = content
    )
}
