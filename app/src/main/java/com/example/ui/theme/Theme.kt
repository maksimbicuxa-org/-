package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FactoryDarkColorScheme = darkColorScheme(
    primary = EmergencyCrimsonBright,
    onPrimary = BoneSteelText,
    primaryContainer = EmergencyCrimsonDark,
    onPrimaryContainer = BoneSteelText,
    secondary = HazardAmber,
    onSecondary = AbyssalBlack,
    secondaryContainer = ColorTokens.AmberContainer,
    onSecondaryContainer = HazardAmberBright,
    tertiary = PhosphorGreen,
    onTertiary = AbyssalBlack,
    background = AbyssalBlack,
    onBackground = BoneSteelText,
    surface = SteelSurface,
    onSurface = BoneSteelText,
    surfaceVariant = SteelSurfaceElevated,
    onSurfaceVariant = MutedSteelText,
    outline = SteelBorder,
    error = EmergencyCrimsonBright,
    onError = BoneSteelText
)

private object ColorTokens {
    val AmberContainer = androidx.compose.ui.graphics.Color(0xFF2B2214)
}

private val IndustrialShapes = Shapes(
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FactoryDarkColorScheme,
        typography = Typography,
        shapes = IndustrialShapes,
        content = content
    )
}
