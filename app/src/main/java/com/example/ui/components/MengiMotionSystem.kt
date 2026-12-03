package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Mengi Kinetic Motion System — unified modern flagship spring physics,
 * 3D perspective scroll curves, staggered cascade waves, and hero popup reveals.
 */
object MengiMotion {
    /** Smooth, expressive spring for spatial transitions (cards, dialogs, tabs). */
    fun <T> spatialSpring() = spring<T>(
        dampingRatio = 0.76f,
        stiffness = 380f
    )

    /** Snappy micro-spring for tactile keys, pills, chips, and icon bounces. */
    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.62f,
        stiffness = 560f
    )

    /** Silky hero spring for pop-up blooms and full-screen spatial depth shifts. */
    fun <T> heroSpring() = spring<T>(
        dampingRatio = 0.74f,
        stiffness = 320f
    )

    /** Elastic playful spring for favorites, active badges, and call actions. */
    fun <T> elasticSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = 440f
    )

    /** Integer offset spring for LazyColumn item placement animations. */
    val itemPlacementSpring = spring<IntOffset>(
        dampingRatio = 0.78f,
        stiffness = 400f
    )
}

/**
 * Clean flat kinetic motion for Recent Call Log items (100% solid opaque, zero 3D skew/tilt).
 */
fun Modifier.mengiRecentCallLogMotion(
    listState: LazyListState,
    itemKey: Any,
    index: Int,
    waveKey: Any
): Modifier = composed {
    val entranceProgress = remember(itemKey, waveKey) { Animatable(0f) }

    LaunchedEffect(itemKey, waveKey) {
        val staggerMs = (index.coerceIn(0, 6) * 24L)
        if (staggerMs > 0L) delay(staggerMs)
        entranceProgress.animateTo(
            targetValue = 1f,
            animationSpec = MengiMotion.spatialSpring()
        )
    }

    this.graphicsLayer {
        val p = entranceProgress.value.coerceIn(0f, 1f)
        val inv = 1f - p
        translationY = inv * 24f
        alpha = 1f
    }
}

/**
 * Clean flat staggered slide reveal for list items (100% solid opaque, zero 3D skew).
 */
fun Modifier.mengiKineticCascade(
    index: Int,
    triggerKey: Any = Unit,
    maxStaggerIndex: Int = 8,
    staggerStepMs: Long = 22L,
    slideDistancePx: Float = 20f
): Modifier = composed {
    val progress = remember(triggerKey) { Animatable(0f) }

    LaunchedEffect(triggerKey) {
        val wait = index.coerceIn(0, maxStaggerIndex) * staggerStepMs
        if (wait > 0L) delay(wait)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = MengiMotion.spatialSpring()
        )
    }

    this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1f)
        val inv = 1f - p
        alpha = 1f
        translationY = inv * slideDistancePx
    }
}

/**
 * Clean flat reveal for Contacts list items (100% solid opaque, zero edge shrinkage).
 */
fun Modifier.mengiViewportDepthMotion(
    listState: LazyListState,
    itemKey: Any,
    index: Int
): Modifier = composed {
    val reveal = remember(itemKey) { Animatable(0f) }

    LaunchedEffect(itemKey) {
        val wait = (index.coerceIn(0, 6) * 20L)
        if (wait > 0L) delay(wait)
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = MengiMotion.spatialSpring()
        )
    }

    this.graphicsLayer {
        val p = reveal.value.coerceIn(0f, 1f)
        val inv = 1f - p
        translationY = inv * 18f
        alpha = 1f
    }
}

/**
 * Clean crisp spring reveal for floating Pop-up Dialogs (100% solid opaque, zero 3D tilt).
 */
fun Modifier.mengiPopupHeroReveal(): Modifier = composed {
    val scale = remember { Animatable(0.94f) }
    val translateY = remember { Animatable(24f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(1f, animationSpec = MengiMotion.heroSpring())
        }
        launch {
            translateY.animateTo(0f, animationSpec = MengiMotion.heroSpring())
        }
    }

    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        alpha = 1f
        translationY = translateY.value
    }
}

/**
 * Ambient gentle breathing scale for status indicators.
 */
@Composable
fun rememberMengiBreathingFloat(
    minValue: Float = 0.96f,
    maxValue: Float = 1.05f,
    durationMillis: Int = 2200,
    label: String = "mengi_breath"
): Float {
    val transition = rememberInfiniteTransition(label = "${label}_transition")
    val value by transition.animateFloat(
        initialValue = minValue,
        targetValue = maxValue,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = label
    )
    return value
}

/**
 * Subtle floating Y-offset for empty state hero emblems.
 */
@Composable
fun rememberMengiFloatOffset(
    amplitudeDp: Float = 5f,
    durationMillis: Int = 2400
): Float {
    val transition = rememberInfiniteTransition(label = "mengi_float_transition")
    val value by transition.animateFloat(
        initialValue = -amplitudeDp,
        targetValue = amplitudeDp,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mengi_float_y"
    )
    return value
}

/**
 * Elastic bounce state helper for icons like Favorite stars or selection ticks.
 */
@Composable
fun rememberElasticSelectionScale(selected: Boolean): Float {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.14f else 1f,
        animationSpec = MengiMotion.elasticSpring(),
        label = "mengi_elastic_selection"
    )
    return scale
}

/**
 * Clean flat horizontal page transition (100% solid opaque, zero 3D rotation or shrinkage).
 */
fun Modifier.mengiPagerDepthTransition(pageOffset: Float): Modifier = this.graphicsLayer {
    alpha = 1f
}
