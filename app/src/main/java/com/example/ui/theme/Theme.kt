package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalColorScheme = darkColorScheme(
    primary = TacticalAmber,
    onPrimary = SlateOliveBg,
    primaryContainer = TacticalAmberDim,
    onPrimaryContainer = TextPrimary,
    secondary = OliveBrass,
    onSecondary = SlateOliveBg,
    secondaryContainer = SlateOliveElevated,
    onSecondaryContainer = OliveBrassBright,
    tertiary = HighGroundCyan,
    onTertiary = SlateOliveBg,
    background = SlateOliveBg,
    onBackground = TextPrimary,
    surface = SlateOliveSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateOliveElevated,
    onSurfaceVariant = TextSecondary,
    outline = SlateOliveBorder,
    outlineVariant = SlateOliveBorderStrong,
    error = EnemyCrimson,
    onError = TextPrimary
)

val TacticalShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun IronFrontTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalColorScheme,
        typography = IronFrontTypography,
        shapes = TacticalShapes,
        content = content
    )
}
