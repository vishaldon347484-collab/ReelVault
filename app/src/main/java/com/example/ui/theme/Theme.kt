package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AuroraStudioColorScheme = lightColorScheme(
    primary = SunsetCoral,
    onPrimary = StudioWhite,
    primaryContainer = SoftRoseContainer,
    onPrimaryContainer = DeepBerry,
    secondary = ElectricIris,
    onSecondary = StudioWhite,
    secondaryContainer = SoftIrisContainer,
    onSecondaryContainer = DeepIris,
    tertiary = JewelTeal,
    onTertiary = StudioWhite,
    tertiaryContainer = SoftTealContainer,
    onTertiaryContainer = DeepTeal,
    background = PearlCanvas,
    onBackground = InkEspresso,
    surface = StudioWhite,
    onSurface = InkEspresso,
    surfaceVariant = SoftRoseLinen,
    onSurfaceVariant = InkSlate,
    outline = HairlineBorder,
    outlineVariant = HairlineSubtle,
    error = CrimsonError,
    onError = StudioWhite,
    errorContainer = CrimsonMist,
    onErrorContainer = CrimsonError,
    surfaceContainerLowest = StudioWhite,
    surfaceContainerLow = PearlCanvas,
    surfaceContainer = SoftRoseLinen,
    surfaceContainerHigh = SoftPeachMist,
    surfaceContainerHighest = WarmLavenderMist
)

val ReelVaultShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ReelVaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AuroraStudioColorScheme,
        typography = ReelVaultTypography,
        shapes = ReelVaultShapes,
        content = content
    )
}
