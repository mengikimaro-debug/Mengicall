package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalMengiColors
import kotlin.math.abs

enum class MengiTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTagName: String
) {
    KEYPAD(R.string.tab_keypad, Icons.Filled.Dialpad, Icons.Outlined.Dialpad, "tab_keypad"),
    RECENT(R.string.tab_recent, Icons.Filled.History, Icons.Outlined.History, "tab_recent"),
    CONTACTS(R.string.tab_contacts, Icons.Filled.Contacts, Icons.Outlined.Contacts, "tab_contacts")
}

/**
 * Modern Fluid-Spring Floating Capsule Bottom Bar (Keypad • Recents • Contacts)
 * with liquid-spring sliding indicator, dynamic stretch during swipe, and bouncy icon selection.
 */
@Composable
fun MengiSlideBottomBar(
    currentPage: Int,
    pageOffsetFraction: Float,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = MengiTab.entries
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(30.dp),
            color = extendedColors.dialDisplaySurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, extendedColors.cardBorder)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(4.dp)
            ) {
                val tabWidth = maxWidth / tabs.size
                val clampedPosition = (currentPage + pageOffsetFraction).coerceIn(0f, (tabs.size - 1).toFloat())
                val animatedOffset by animateDpAsState(
                    targetValue = tabWidth * clampedPosition,
                    animationSpec = MengiMotion.spatialSpring(),
                    label = "oneui_slide_bar_indicator"
                )
                // Expressive liquid rubber pill stretch while swiping across tabs
                val absSwipe = abs(pageOffsetFraction).coerceIn(0f, 0.5f)
                val pillScaleX by animateFloatAsState(
                    targetValue = 1f + (absSwipe * 0.20f),
                    animationSpec = MengiMotion.snappySpring(),
                    label = "pill_stretch_x"
                )
                val pillScaleY by animateFloatAsState(
                    targetValue = 1f - (absSwipe * 0.13f),
                    animationSpec = MengiMotion.snappySpring(),
                    label = "pill_squash_y"
                )

                // Expressive Liquid-Spring Active Floating Capsule Pill
                Box(
                    modifier = Modifier
                        .offset(x = animatedOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pillScaleX
                            scaleY = pillScaleY
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(colorScheme.primaryContainer)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isSelected = currentPage == index
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                            animationSpec = tween(durationMillis = 210),
                            label = "oneui_tab_color_$index"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = when {
                                isPressed -> 0.84f
                                isSelected -> 1.16f
                                else -> 0.94f
                            },
                            animationSpec = MengiMotion.elasticSpring(),
                            label = "oneui_tab_icon_scale_$index"
                        )
                        val iconLiftY by animateFloatAsState(
                            targetValue = if (isSelected) -1.5f else 0f,
                            animationSpec = MengiMotion.elasticSpring(),
                            label = "oneui_tab_icon_lift_$index"
                        )
                        val iconTiltZ by animateFloatAsState(
                            targetValue = when {
                                isPressed -> -6f
                                isSelected -> 0f
                                else -> 4f
                            },
                            animationSpec = MengiMotion.snappySpring(),
                            label = "oneui_tab_icon_tilt_$index"
                        )
                        val tabPressScale by animateFloatAsState(
                            targetValue = if (isPressed) 0.92f else 1f,
                            animationSpec = MengiMotion.snappySpring(),
                            label = "oneui_tab_press_$index"
                        )

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = tabPressScale
                                    scaleY = tabPressScale
                                }
                                .clip(RoundedCornerShape(26.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelectTab(index) }
                                )
                                .testTag(tab.testTagName),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.titleRes),
                                tint = contentColor,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                        translationY = iconLiftY
                                        rotationZ = iconTiltZ
                                    }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(tab.titleRes),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
