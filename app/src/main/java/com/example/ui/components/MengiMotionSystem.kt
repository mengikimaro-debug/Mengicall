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
 * Unique 3D Kinetic Call-Log Scroll & Cascade Modifier for the Recent Call Log list.
 *
 * Combines two flagship motion layers:
 * 1. **Staggered Wave Entrance**: On filter switch or initial appear, cards sweep in with
 *    a crisp diagonal glide, slight 3D pitch (`rotationX`), and spring settle.
 * 2. **Live Viewport 3D Ribbon Curve**: As the user scrolls or flings the Recent list,
 *    cards near the top/bottom viewport edges tilt gracefully in 3D space (`rotationX`),
 *    scale subtly for depth, and soften alpha — creating a sleek, liquid 3D deck feel
 *    without hurting 120fps scrolling performance.
 */
fun Modifier.mengiRecentCallLogMotion(
    listState: LazyListState,
    itemKey: Any,
    index: Int,
    waveKey: Any
): Modifier = composed {
    val entranceProgress = remember(itemKey, waveKey) { Animatable(0f) }

    LaunchedEffect(itemKey, waveKey) {
        val staggerMs = (index.coerceIn(0, 7) * 34L)
        if (staggerMs > 0L) delay(staggerMs)
        entranceProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.76f,
                stiffness = 390f
            )
        )
    }

    this.graphicsLayer {
        val p = entranceProgress.value.coerceIn(0f, 1.15f)
        val inv = (1f - p).coerceAtLeast(0f)

        // Compute live viewport edge depth from LazyListState layoutInfo (read in draw/layer phase!)
        val layoutInfo = listState.layoutInfo
        val viewportStart = layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
        val viewportSpan = (viewportEnd - viewportStart).coerceAtLeast(1f)
        val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }

        var scrollScale = 1f
        var scrollTiltX = 0f
        var scrollAlpha = 1f
        var scrollShiftY = 0f

        if (itemInfo != null && viewportSpan > 120f) {
            val itemCenter = itemInfo.offset + (itemInfo.size * 0.5f)
            val edgeZone = (viewportSpan * 0.24f).coerceAtLeast(120f)

            when {
                itemCenter < viewportStart + edgeZone -> {
                    // Exiting / entering top edge: gentle backward 3D curl
                    val t = ((viewportStart + edgeZone - itemCenter) / edgeZone).coerceIn(0f, 1f)
                    val eased = t * t
                    scrollScale = 1f - (eased * 0.055f)
                    scrollTiltX = -eased * 10.5f
                    scrollAlpha = 1f - (eased * 0.28f)
                    scrollShiftY = eased * 10f
                }

                itemCenter > viewportEnd - edgeZone -> {
                    // Entering / exiting bottom edge: gentle forward 3D rise
                    val t = ((itemCenter - (viewportEnd - edgeZone)) / edgeZone).coerceIn(0f, 1f)
                    val eased = t * t
                    scrollScale = 1f - (eased * 0.065f)
                    scrollTiltX = eased * 12f
                    scrollAlpha = 1f - (eased * 0.34f)
                    scrollShiftY = -eased * 12f
                }
            }
        }

        // Entrance wave motion merged cleanly with viewport 3D ribbon
        val entranceScale = 0.93f + (0.07f * p.coerceAtMost(1f))
        val entranceTranslationY = inv * 42f
        val entranceTranslationX = inv * if (index % 2 == 0) 18f else -12f
        val entranceTiltX = inv * 11f
        val entranceAlpha = p.coerceIn(0f, 1f)

        scaleX = entranceScale * scrollScale
        scaleY = entranceScale * scrollScale
        translationX = entranceTranslationX
        translationY = entranceTranslationY + scrollShiftY
        rotationX = entranceTiltX + scrollTiltX
        alpha = (entranceAlpha * scrollAlpha).coerceIn(0f, 1f)
        cameraDistance = 16f * density
        transformOrigin = TransformOrigin(0.5f, 0.5f)
    }
}

/**
 * Staggered kinetic card reveal for list items (Contacts, Call Logs inside pop-ups, Options rows).
 */
fun Modifier.mengiKineticCascade(
    index: Int,
    triggerKey: Any = Unit,
    maxStaggerIndex: Int = 8,
    staggerStepMs: Long = 28L,
    slideDistancePx: Float = 30f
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
        val p = progress.value
        val inv = (1f - p).coerceAtLeast(0f)
        alpha = p.coerceIn(0f, 1f)
        translationY = inv * slideDistancePx
        val s = 0.955f + (0.045f * p.coerceAtMost(1f))
        scaleX = s
        scaleY = s
        rotationX = inv * 6f
        cameraDistance = 16f * density
    }
}

/**
 * Smooth viewport-depth subtle motion for Contacts and general lists.
 */
fun Modifier.mengiViewportDepthMotion(
    listState: LazyListState,
    itemKey: Any,
    index: Int
): Modifier = composed {
    val reveal = remember(itemKey) { Animatable(0f) }

    LaunchedEffect(itemKey) {
        val wait = (index.coerceIn(0, 6) * 24L)
        if (wait > 0L) delay(wait)
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = MengiMotion.spatialSpring()
        )
    }

    this.graphicsLayer {
        val p = reveal.value
        val inv = (1f - p).coerceAtLeast(0f)
        val layoutInfo = listState.layoutInfo
        val viewportStart = layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
        val viewportSpan = (viewportEnd - viewportStart).coerceAtLeast(1f)
        val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }

        var edgeScale = 1f
        var edgeAlpha = 1f
        if (itemInfo != null && viewportSpan > 120f) {
            val itemCenter = itemInfo.offset + (itemInfo.size * 0.5f)
            val edgeZone = (viewportSpan * 0.18f).coerceAtLeast(90f)
            val edgeFactor = when {
                itemCenter < viewportStart + edgeZone ->
                    ((viewportStart + edgeZone - itemCenter) / edgeZone).coerceIn(0f, 1f)
                itemCenter > viewportEnd - edgeZone ->
                    ((itemCenter - (viewportEnd - edgeZone)) / edgeZone).coerceIn(0f, 1f)
                else -> 0f
            }
            val eased = edgeFactor * edgeFactor
            edgeScale = 1f - (eased * 0.035f)
            edgeAlpha = 1f - (eased * 0.2f)
        }

        val s = (0.96f + 0.04f * p.coerceAtMost(1f)) * edgeScale
        scaleX = s
        scaleY = s
        translationY = inv * 24f
        alpha = (p.coerceIn(0f, 1f) * edgeAlpha).coerceIn(0f, 1f)
    }
}

/**
 * Signature Hero Bloom entrance for floating Pop-up Dialogs (Conversation Pop-up & Profile Pop-up).
 * Lifts smoothly with a 3D tilt-to-flat settle and crisp spring scale.
 */
fun Modifier.mengiPopupHeroReveal(): Modifier = composed {
    val scale = remember { Animatable(0.86f) }
    val alphaAnim = remember { Animatable(0f) }
    val translateY = remember { Animatable(48f) }
    val tiltX = remember { Animatable(8f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(1f, animationSpec = MengiMotion.heroSpring())
        }
        launch {
            alphaAnim.animateTo(1f, animationSpec = tween(200, easing = FastOutSlowInEasing))
        }
        launch {
            translateY.animateTo(0f, animationSpec = MengiMotion.heroSpring())
        }
        launch {
            tiltX.animateTo(0f, animationSpec = MengiMotion.heroSpring())
        }
    }

    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        alpha = alphaAnim.value.coerceIn(0f, 1f)
        translationY = translateY.value
        rotationX = tiltX.value
        cameraDistance = 16f * density
        transformOrigin = TransformOrigin(0.5f, 0.52f)
    }
}

/**
 * Ambient gentle breathing scale/alpha for subtle status indicators (e.g., missed call aura, empty state emblem).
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
 * Computes a refined 3D carousel transform for HorizontalPager pages.
 */
fun Modifier.mengiPagerDepthTransition(pageOffset: Float): Modifier = this.graphicsLayer {
    val clamped = pageOffset.coerceIn(-1f, 1f)
    val absOffset = abs(clamped)
    val depthScale = 1f - (absOffset * 0.065f)
    scaleX = depthScale
    scaleY = depthScale
    rotationY = clamped * -7.5f
    translationX = clamped * -28f
    alpha = 1f - (absOffset * 0.30f)
    cameraDistance = 18f * density
}
