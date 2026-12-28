package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Ultra-Rich Sunset Aurora Studio Palette
val PearlCanvas = Color(0xFFFBF8F6)
val StudioWhite = Color(0xFFFFFFFF)
val SoftRoseLinen = Color(0xFFF7F0F4)
val WarmLavenderMist = Color(0xFFF2EEFC)
val SoftPeachMist = Color(0xFFFFF1E9)
val HairlineBorder = Color(0xFFEBE2EC)
val HairlineSubtle = Color(0xFFF2EAF3)

// Primary Vivid Coral-Rose
val SunsetCoral = Color(0xFFFF3D68)
val DeepBerry = Color(0xFFD61F4B)
val SoftRoseContainer = Color(0xFFFFE3EB)
val CoralGlow = Color(0xFFFF6B57)

// Radiant Tangerine & Amber
val VibrantTangerine = Color(0xFFFF7A2F)
val LuminousAmber = Color(0xFFFFB020)
val SoftAmberContainer = Color(0xFFFFF2D6)
val DeepAmber = Color(0xFFB36B00)

// Electric Iris Violet
val ElectricIris = Color(0xFF6C4DFF)
val DeepIris = Color(0xFF4D2FE0)
val SoftIrisContainer = Color(0xFFECE6FF)
val MagentaBloom = Color(0xFFD93BFF)

// Jewel Teal & Emerald
val JewelTeal = Color(0xFF00A896)
val CyanSpark = Color(0xFF00C2D1)
val SoftTealContainer = Color(0xFFD9F7F3)
val DeepTeal = Color(0xFF006D62)

// Rich Ink Hierarchy (WCAG AA+)
val InkEspresso = Color(0xFF171321)
val InkSlate = Color(0xFF534C63)
val InkMuted = Color(0xFF837B94)

// Semantic Status
val EmeraldSuccess = Color(0xFF0F9D6B)
val EmeraldMist = Color(0xFFDDF7EC)
val CrimsonError = Color(0xFFD4283D)
val CrimsonMist = Color(0xFFFFE6EA)

// Dark Player Scrim
val ObsidianStage = Color(0xFF110D1B)
val ObsidianCard = Color(0xFF1E172E)

object BrandGradients {
    val sunsetPrimary = Brush.linearGradient(
        colors = listOf(SunsetCoral, CoralGlow, VibrantTangerine)
    )

    val auroraHero = Brush.linearGradient(
        colors = listOf(SunsetCoral, MagentaBloom, ElectricIris)
    )

    val splashBackdrop = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1A1033),
            Color(0xFF3E164E),
            Color(0xFF8C1D56),
            Color(0xFFFF4D5A),
            Color(0xFFFF8F42)
        )
    )

    val carouselIris = Brush.linearGradient(
        colors = listOf(ElectricIris, MagentaBloom)
    )

    val audioTeal = Brush.linearGradient(
        colors = listOf(JewelTeal, CyanSpark)
    )

    val progressRainbow = Brush.horizontalGradient(
        colors = listOf(SunsetCoral, VibrantTangerine, ElectricIris)
    )

    val softAuroraSurface = Brush.verticalGradient(
        colors = listOf(
            SoftRoseContainer.copy(alpha = 0.72f),
            WarmLavenderMist.copy(alpha = 0.55f),
            PearlCanvas
        )
    )

    val heroVeil = Brush.verticalGradient(
        colors = listOf(
            SunsetCoral.copy(alpha = 0.14f),
            ElectricIris.copy(alpha = 0.08f),
            PearlCanvas.copy(alpha = 0.94f)
        )
    )

    val brandWordmark = Brush.horizontalGradient(
        colors = listOf(StudioWhite, Color(0xFFFFE4C4), Color(0xFFFFD6EA))
    )

    val headlineAccent = Brush.horizontalGradient(
        colors = listOf(DeepBerry, SunsetCoral, ElectricIris)
    )

    val amberGlow = Brush.linearGradient(
        colors = listOf(VibrantTangerine, LuminousAmber)
    )
}
