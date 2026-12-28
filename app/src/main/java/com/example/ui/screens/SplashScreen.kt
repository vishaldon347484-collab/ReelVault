package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandGradients
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.ElectricIris
import com.example.ui.theme.LuminousAmber
import com.example.ui.theme.MagentaBloom
import com.example.ui.theme.StudioWhite
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.VibrantTangerine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.62f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    val ambient = rememberInfiniteTransition(label = "splashAmbient")
    val drift by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbDrift"
    )
    val ringRotation by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringSpin"
    )

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(220L)
            textAlpha.animateTo(1f, animationSpec = tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            progress.animateTo(1f, animationSpec = tween(1850, easing = FastOutSlowInEasing))
        }
        delay(2050L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandGradients.splashBackdrop)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("splash_screen")
    ) {
        // Infinite-resolution atmospheric glowing bokeh orbs & geometric film arcs
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricIris.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(w * (0.18f + drift * 0.08f), h * (0.22f - drift * 0.04f)),
                    radius = w * 0.65f
                ),
                center = Offset(w * (0.18f + drift * 0.08f), h * (0.22f - drift * 0.04f)),
                radius = w * 0.65f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MagentaBloom.copy(alpha = 0.48f), Color.Transparent),
                    center = Offset(w * (0.86f - drift * 0.09f), h * (0.30f + drift * 0.06f)),
                    radius = w * 0.58f
                ),
                center = Offset(w * (0.86f - drift * 0.09f), h * (0.30f + drift * 0.06f)),
                radius = w * 0.58f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(LuminousAmber.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(w * (0.72f - drift * 0.06f), h * (0.82f - drift * 0.05f)),
                    radius = w * 0.62f
                ),
                center = Offset(w * (0.72f - drift * 0.06f), h * (0.82f - drift * 0.05f)),
                radius = w * 0.62f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(CyanSpark.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(w * (0.16f + drift * 0.05f), h * (0.76f - drift * 0.04f)),
                    radius = w * 0.48f
                ),
                center = Offset(w * (0.16f + drift * 0.05f), h * (0.76f - drift * 0.04f)),
                radius = w * 0.48f
            )

            // Crisp translucent framing arcs
            drawCircle(
                color = StudioWhite.copy(alpha = 0.09f),
                radius = w * 0.48f,
                center = Offset(w * 0.5f, h * 0.45f),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = StudioWhite.copy(alpha = 0.06f),
                radius = w * 0.66f,
                center = Offset(w * 0.5f, h * 0.45f),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Center Brand Emblem & Wordmark
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                // Orbiting luminous halo ring
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(degrees = ringRotation) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    LuminousAmber.copy(alpha = 0.85f),
                                    StudioWhite.copy(alpha = 0.95f),
                                    MagentaBloom.copy(alpha = 0.7f),
                                    Color.Transparent
                                )
                            ),
                            radius = size.minDimension * 0.46f,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Frosted Glass Prism Icon Tile
                Surface(
                    modifier = Modifier.size(116.dp),
                    shape = RoundedCornerShape(34.dp),
                    color = StudioWhite.copy(alpha = 0.16f),
                    border = BorderStroke(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                StudioWhite.copy(alpha = 0.75f),
                                StudioWhite.copy(alpha = 0.18f),
                                LuminousAmber.copy(alpha = 0.55f)
                            )
                        )
                    ),
                    shadowElevation = 24.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        SunsetCoral.copy(alpha = 0.85f),
                                        MagentaBloom.copy(alpha = 0.65f),
                                        ElectricIris.copy(alpha = 0.82f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Razor-sharp vector ReelVault frame + play prism
                        Canvas(modifier = Modifier.size(64.dp)) {
                            val pad = size.minDimension * 0.08f
                            val frameSize = size.minDimension - pad * 2f
                            drawRoundRect(
                                color = StudioWhite.copy(alpha = 0.94f),
                                topLeft = Offset(pad, pad),
                                size = Size(frameSize, frameSize),
                                cornerRadius = CornerRadius(frameSize * 0.28f, frameSize * 0.28f),
                                style = Stroke(width = 4.5.dp.toPx(), join = StrokeJoin.Round)
                            )

                            val cx = size.width * 0.53f
                            val cy = size.height * 0.5f
                            val tri = size.minDimension * 0.2f
                            val playPath = Path().apply {
                                moveTo(cx - tri * 0.72f, cy - tri)
                                lineTo(cx + tri * 1.05f, cy)
                                lineTo(cx - tri * 0.72f, cy + tri)
                                close()
                            }
                            drawPath(path = playPath, color = StudioWhite)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier.alpha(textAlpha.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "ReelVault",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.0).sp,
                        brush = BrandGradients.brandWordmark
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = StudioWhite.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StudioWhite.copy(alpha = 0.30f))
                ) {
                    Text(
                        text = "REELS · POSTS · CAROUSELS · AUDIO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp
                        ),
                        color = StudioWhite.copy(alpha = 0.95f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SplashQualityChip(label = "HD MP4")
                    SplashQualityChip(label = "M4A AUDIO")
                    SplashQualityChip(label = "STUDIO UI")
                }
            }
        }

        // Bottom Glowing Progress Sweep
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 48.dp, vertical = 34.dp)
                .alpha(textAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(StudioWhite.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.value.coerceIn(0.06f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(LuminousAmber, StudioWhite, CyanSpark)
                            )
                        )
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(VibrantTangerine)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Preparing Media Studio…",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioWhite.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
private fun SplashQualityChip(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = StudioWhite.copy(alpha = 0.12f),
        border = BorderStroke(0.75.dp, StudioWhite.copy(alpha = 0.22f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StudioWhite.copy(alpha = 0.9f),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
