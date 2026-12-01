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
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.ui.theme.CallGreenDark
import com.example.ui.theme.CallGreenLight
import com.example.ui.theme.LocalMengiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Crisp 2-second (2000ms) app launch animation overlay for MengiCall.
 * Uses 100% solid opaque Material 3 colors (zero transparency) and Android system typography.
 */
@Composable
fun MengiLaunchSplashOverlay(
    onAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val signalGreen = extendedColors.messageIconBlue
    val signalGreenContainer = if (extendedColors.isDark) Color(0xFF1A2838) else Color(0xFFE1E8F0)
    val ringOuterColor = colorScheme.surfaceVariant
    val ringMidColor = signalGreenContainer
    val ringInnerColor = colorScheme.surface
    val arcPrimaryColor = extendedColors.messageIconBlue

    val logoScale = remember { Animatable(0.56f) }
    val ringExpand = remember { Animatable(0.35f) }
    val contentReveal = remember { Animatable(0f) }
    val orbitAngle = remember { Animatable(0f) }
    val loadProgress = remember { Animatable(0f) }

    // Prevent accidental Back press from closing the app mid-animation
    BackHandler(enabled = true) {}

    LaunchedEffect(Unit) {
        // 1. Emblem spring entrance
        launch {
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = 0.56f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        // 2. Concentric solid telecom rings expand outward
        launch {
            ringExpand.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        }
        // 3. Title, signal wave & tagline glide smoothly into view
        launch {
            delay(220L)
            contentReveal.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
        // 4. Continuous orbital signal sweep across the full 2 seconds
        launch {
            orbitAngle.animateTo(
                targetValue = 360f,
                animationSpec = tween(durationMillis = 2000, easing = LinearEasing)
            )
        }
        // 5. Smooth bottom launch progress bar filling to 100%
        launch {
            loadProgress.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 1820, easing = FastOutSlowInEasing)
            )
        }

        // Exact 2-second (2000ms) splash duration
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
        // Center brand stage: Concentric solid signal rings + animated orbital arcs + emblem + typography
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(228.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.minDimension / 2f
                    val expand = ringExpand.value

                    // Three 100% solid opaque concentric backdrop rings
                    drawCircle(
                        color = ringOuterColor,
                        radius = maxRadius * 0.96f * expand,
                        center = center
                    )
                    drawCircle(
                        color = ringMidColor,
                        radius = maxRadius * 0.77f * expand,
                        center = center
                    )
                    drawCircle(
                        color = ringInnerColor,
                        radius = maxRadius * 0.60f * expand,
                        center = center
                    )

                    // Rotating solid dual-tone orbital telecom signal arcs
                    val arcInset = maxRadius * 0.14f
                    val arcSize = Size(
                        width = size.width - arcInset * 2f,
                        height = size.height - arcInset * 2f
                    )
                    val arcTopLeft = Offset(arcInset, arcInset)
                    val strokeWidthPx = 5.dp.toPx()

                    drawArc(
                        color = arcPrimaryColor,
                        startAngle = -90f + orbitAngle.value,
                        sweepAngle = 105f * expand,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    )

                    drawArc(
                        color = signalGreen,
                        startAngle = 90f + orbitAngle.value,
                        sweepAngle = 88f * expand,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    )
                }

                // Main app emblem card with spring pop-in
                Box(
                    modifier = Modifier.scale(logoScale.value),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(108.dp),
                        shape = OneUiSquircleShape,
                        color = colorScheme.surface,
                        border = BorderStroke(3.dp, arcPrimaryColor),
                        shadowElevation = 12.dp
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

                    // Live green call indicator badge anchored at bottom-end of the emblem
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 6.dp, y = 6.dp)
                            .size(34.dp),
                        shape = CircleShape,
                        color = signalGreen,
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

            Spacer(modifier = Modifier.height(22.dp))

            // Brand Name & animated solid voice-signal equalizer bars
            val slideOffsetY = ((1f - contentReveal.value) * 34f).roundToInt()
            Column(
                modifier = Modifier
                    .offset { IntOffset(0, slideOffsetY) }
                    .scale(0.92f + (0.08f * contentReveal.value)),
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

                Spacer(modifier = Modifier.height(10.dp))

                // 5-bar solid animated audio/signal equalizer wave
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(26.dp)
                ) {
                    val phaseRad = (orbitAngle.value / 360f) * (4.0 * PI)
                    for (barIndex in 0 until 5) {
                        val wave = (sin(phaseRad + barIndex * 0.85) + 1.0) / 2.0
                        val barHeightDp = (8.0 + (16.0 * wave * contentReveal.value)).dp
                        val barColor = if (barIndex % 2 == 0) arcPrimaryColor else signalGreen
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

        // Bottom solid progress bar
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
                    .background(arcPrimaryColor)
            )
        }
    }
}
