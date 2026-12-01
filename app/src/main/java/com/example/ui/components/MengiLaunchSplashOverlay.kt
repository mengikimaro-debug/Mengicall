package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalMengiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Modern flagship 2-second launch splash animation for MengiCall.
 * Features elastic emblem spring pop + micro-tilt settle, concentric signal ripples,
 * dual counter-rotating orbital arcs, organic audio waveform, and sleek progress capsule.
 */
@Composable
fun MengiLaunchSplashOverlay(
    onAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val matteBlue = extendedColors.messageIconBlue
    val signalAccent = extendedColors.incomingAccent
    val ringContainer = if (extendedColors.isDark) Color(0xFF1A2838) else Color(0xFFE1E8F0)

    val logoScale = remember { Animatable(0.45f) }
    val logoRotation = remember { Animatable(-8f) }
    val badgeScale = remember { Animatable(0f) }
    val ringExpand = remember { Animatable(0.25f) }
    val rippleProgress = remember { Animatable(0f) }
    val contentReveal = remember { Animatable(0f) }
    val orbitAngle = remember { Animatable(0f) }
    val loadProgress = remember { Animatable(0f) }

    BackHandler(enabled = true) {}

    LaunchedEffect(Unit) {
        // 1. Expressive elastic emblem pop + subtle tilt settle
        launch {
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = 0.52f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            logoRotation.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        // 2. Pop-in call badge right after emblem lands
        launch {
            delay(260L)
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.48f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        // 3. Concentric backdrop rings + radar ripple wave
        launch {
            ringExpand.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            rippleProgress.animateTo(
                targetValue = 2.0f,
                animationSpec = tween(durationMillis = 1950, easing = LinearEasing)
            )
        }
        // 4. Staggered wordmark & waveform glide-in
        launch {
            delay(200L)
            contentReveal.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        // 5. Continuous orbital sweep across 2 seconds
        launch {
            orbitAngle.animateTo(
                targetValue = 360f,
                animationSpec = tween(durationMillis = 2000, easing = LinearEasing)
            )
        }
        // 6. Smooth bottom progress bar
        launch {
            loadProgress.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 1800, easing = FastOutSlowInEasing)
            )
        }

        delay(2000L)
        onAnimationFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp)
            .testTag("launch_splash_overlay")
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(240.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.minDimension / 2f
                    val expand = ringExpand.value

                    // Soft expanding signal ripples
                    for (waveIdx in 0..1) {
                        val phase = (rippleProgress.value + waveIdx * 0.5f) % 1f
                        val rippleRadius = maxRadius * (0.48f + 0.52f * phase)
                        val rippleAlpha = (1f - phase) * 0.28f
                        drawCircle(
                            color = matteBlue.copy(alpha = rippleAlpha),
                            radius = rippleRadius,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }

                    // Concentric layered rings
                    drawCircle(
                        color = ringContainer.copy(alpha = 0.65f),
                        radius = maxRadius * 0.80f * expand,
                        center = center
                    )
                    drawCircle(
                        color = colorScheme.surface,
                        radius = maxRadius * 0.60f * expand,
                        center = center
                    )

                    // Counter-rotating modern orbital signal arcs
                    val outerInset = maxRadius * 0.14f
                    val outerSize = Size(size.width - outerInset * 2f, size.height - outerInset * 2f)
                    val strokeWidthPx = 4.5.dp.toPx()

                    drawArc(
                        color = matteBlue,
                        startAngle = -90f + orbitAngle.value,
                        sweepAngle = 100f * expand,
                        useCenter = false,
                        topLeft = Offset(outerInset, outerInset),
                        size = outerSize,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    )

                    drawArc(
                        color = signalAccent.copy(alpha = 0.85f),
                        startAngle = 90f - orbitAngle.value * 0.7f,
                        sweepAngle = 76f * expand,
                        useCenter = false,
                        topLeft = Offset(outerInset, outerInset),
                        size = outerSize,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    )
                }

                // Main app emblem card with elastic spring + micro-tilt settle
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        rotationZ = logoRotation.value
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(110.dp),
                        shape = OneUiSquircleShape,
                        color = colorScheme.surface,
                        border = BorderStroke(2.5.dp, matteBlue),
                        shadowElevation = 14.dp
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.mengicall_call_icon),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(OneUiSquircleShape)
                        )
                    }

                    // Bouncy call badge anchored at bottom-end
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 6.dp, y = 6.dp)
                            .size(34.dp)
                            .graphicsLayer {
                                scaleX = badgeScale.value
                                scaleY = badgeScale.value
                            },
                        shape = CircleShape,
                        color = matteBlue,
                        border = BorderStroke(3.dp, colorScheme.background),
                        shadowElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PhoneInTalk,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val slideOffsetY = ((1f - contentReveal.value) * 32f).roundToInt()
            Column(
                modifier = Modifier
                    .offset { IntOffset(0, slideOffsetY) }
                    .graphicsLayer {
                        alpha = contentReveal.value.coerceIn(0f, 1f)
                        val s = 0.92f + (0.08f * contentReveal.value)
                        scaleX = s
                        scaleY = s
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 5-bar smooth organic audio/signal equalizer wave
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(28.dp)
                ) {
                    val phaseRad = (orbitAngle.value / 360f) * (4.0 * PI)
                    for (barIndex in 0 until 5) {
                        val wave = (sin(phaseRad + barIndex * 0.85) + 1.0) / 2.0
                        val barHeightDp = (8.0 + (18.0 * wave * contentReveal.value.coerceIn(0f, 1f))).dp
                        val barColor = if (barIndex % 2 == 0) matteBlue else signalAccent
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(barHeightDp)
                                .clip(RoundedCornerShape(50))
                                .background(barColor)
                        )
                    }
                }
            }
        }

        // Sleek bottom progress capsule
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 220.dp)
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = loadProgress.value.coerceIn(0.06f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(matteBlue)
            )
        }
    }
}
