package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RecoveryDarkColorScheme = darkColorScheme(
    primary = MintAccent,
    onPrimary = ObsidianBg,
    primaryContainer = MintDeep,
    onPrimaryContainer = MintBright,
    secondary = SlateAction,
    onSecondary = IceWhite,
    secondaryContainer = SlateCardHigh,
    onSecondaryContainer = IceWhite,
    tertiary = AmberWarning,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IceWhite,
    surface = SlateSurface,
    onSurface = IceWhite,
    surfaceVariant = SlateCard,
    onSurfaceVariant = MutedSteel,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardHigh,
    outline = SubtleOutline,
    outlineVariant = SubtleOutline,
    error = CoralAlert,
    onError = ObsidianBg
)

private val RecoveryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun RecoveryToolkitTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RecoveryDarkColorScheme,
        typography = AppTypography,
        shapes = RecoveryShapes,
        content = content
    )
}
