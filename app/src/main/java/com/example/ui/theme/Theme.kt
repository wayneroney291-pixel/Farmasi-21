package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FarmasiLightColorScheme = lightColorScheme(
    primary = Navy900,
    onPrimary = PureWhite,
    primaryContainer = Blue100,
    onPrimaryContainer = Navy900,
    secondary = Emerald700,
    onSecondary = PureWhite,
    secondaryContainer = Emerald50,
    onSecondaryContainer = Emerald700,
    tertiary = Sky500,
    onTertiary = PureWhite,
    tertiaryContainer = Sky100,
    onTertiaryContainer = Navy900,
    error = Crimson700,
    onError = PureWhite,
    errorContainer = Crimson50,
    onErrorContainer = Crimson700,
    background = SurfaceApp,
    onBackground = Slate900,
    surface = PureWhite,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate500,
    outline = Slate300,
    outlineVariant = Slate200,
)

private val FarmasiDarkColorScheme = darkColorScheme(
    primary = Blue100,
    onPrimary = Navy950,
    primaryContainer = Navy800,
    onPrimaryContainer = PureWhite,
    secondary = Emerald600,
    onSecondary = PureWhite,
    secondaryContainer = Navy800,
    onSecondaryContainer = Emerald50,
    tertiary = Sky500,
    onTertiary = PureWhite,
    error = Crimson600,
    onError = PureWhite,
    background = Navy950,
    onBackground = PureWhite,
    surface = Navy900,
    onSurface = PureWhite,
    surfaceVariant = Navy800,
    onSurfaceVariant = Slate300,
    outline = Navy700,
    outlineVariant = Navy800,
)

val FarmasiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun Farmasi21Theme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FarmasiDarkColorScheme else FarmasiLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FarmasiTypography,
        shapes = FarmasiShapes,
        content = content
    )
}
