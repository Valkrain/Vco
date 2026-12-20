package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VoidCraftColorScheme = darkColorScheme(
    primary = VoidEmerald,
    onPrimary = ObsidianSlateDeep,
    primaryContainer = VoidEmeraldDark,
    onPrimaryContainer = CrispIvory,
    secondary = ArcaneAmethyst,
    onSecondary = ObsidianSlateDeep,
    secondaryContainer = ArcaneAmethystDark,
    onSecondaryContainer = CrispIvory,
    tertiary = SolarGold,
    onTertiary = ObsidianSlateDeep,
    background = ObsidianSlateDeep,
    onBackground = CrispIvory,
    surface = ObsidianSlate,
    onSurface = CrispIvory,
    surfaceVariant = SteelSurface,
    onSurfaceVariant = MutedMist,
    outline = SteelBorder,
    error = CrimsonHeart,
    onError = CrispIvory,
)

private val VoidCraftShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
)

@Composable
fun VoidCraftTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = VoidCraftColorScheme,
        typography = Typography,
        shapes = VoidCraftShapes,
        content = content,
    )
}
