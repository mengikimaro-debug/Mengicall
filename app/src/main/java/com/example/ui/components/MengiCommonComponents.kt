package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CallGreenContainerDark
import com.example.ui.theme.CallGreenContainerLight
import com.example.ui.theme.LocalMengiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Samsung One UI 8.5 Signature Squircle Shape for icons, tiles & emblems
val OneUiSquircleShape: Shape = RoundedCornerShape(percent = 36)

// Mixed Matte Contacts Avatar Palette with Dark Gray (Zero Blue, Zero Shine)
private val OneUiAvatarColors = listOf(
    Color(0xFF4C5058), // Matte Dark Gray
    Color(0xFF2E6E52), // Matte Forest Emerald
    Color(0xFF5C498F), // Matte Royal Violet
    Color(0xFFA85444), // Matte Terracotta Coral
    Color(0xFF9E712B), // Matte Warm Ochre
    Color(0xFF5F636B), // Matte Charcoal Gray
    Color(0xFF3B7A52), // Matte Forest Sage
    Color(0xFF8F4466)  // Matte Berry Rose
)

/**
 * Clean solid Samsung One UI 8.5 background canvas.
 */
fun Modifier.nextGenAuroraBackdrop(
    intensity: Float = 1f
): Modifier = composed {
    this.background(MaterialTheme.colorScheme.background)
}

/**
 * Modern flagship spring tactile press scale + Material ripple clickable modifier.
 */
fun Modifier.nextGenPressScale(
    pressedScale: Float = 0.965f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = MengiMotion.snappySpring(),
        label = "mengi_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = onClick
        )
}

/**
 * Solid opaque Samsung One UI 8.5 OutlinedTextField styling.
 */
@Composable
fun mengiSolidTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    errorContainerColor = MaterialTheme.colorScheme.errorContainer,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline
)

/**
 * Solid opaque Samsung One UI 8.5 OutlinedButton styling.
 */
@Composable
fun mengiSolidOutlinedButtonColors(): ButtonColors = ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
    contentColor = MaterialTheme.colorScheme.onSurface,
    disabledContainerColor = MaterialTheme.colorScheme.surface,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/**
 * Authentic Samsung One UI 8.5 Elevated Super-Rounded Card (26.dp default curve,
 * pure white surface on off-white canvas in Light Mode, soft charcoal on OLED dark in Dark Mode).
 */
@Composable
fun NextGenGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    accentColor: Color? = null,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val extended = LocalMengiColors.current
    val resolvedRadius = cornerRadius.coerceAtLeast(20.dp)
    val shape: Shape = RoundedCornerShape(resolvedRadius)
    val baseFill = if (elevated) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderStroke = if (accentColor != null) {
        BorderStroke(width = 1.35.dp, color = accentColor)
    } else {
        BorderStroke(width = 0.85.dp, color = extended.cardBorder)
    }

    val cardModifier = if (onClick != null) {
        modifier
            .clip(shape)
            .nextGenPressScale(pressedScale = 0.975f, onClick = onClick)
    } else {
        modifier
    }

    Surface(
        modifier = cardModifier,
        shape = shape,
        color = baseFill,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = borderStroke
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Samsung One UI 8.5 Signature Squircle Tonal Icon Badge.
 */
@Composable
fun NextGenIconOrb(
    icon: ImageVector,
    tint: Color,
    contentDescription: String? = null,
    size: Dp = 42.dp,
    iconSize: Dp = 21.dp,
    cornerRadius: Dp = 15.dp,
    modifier: Modifier = Modifier
) {
    val extended = LocalMengiColors.current
    val solidContainerColor = when (tint) {
        extended.emergency, extended.missedAccent -> extended.emergencyContainer
        extended.favorite, extended.goldAccent -> extended.favoriteContainer
        extended.incomingAccent -> if (extended.isDark) CallGreenContainerDark else CallGreenContainerLight
        extended.messageIconBlue, extended.tealAccent -> extended.messageContainer
        extended.violetAccent -> extended.violetContainer
        MaterialTheme.colorScheme.secondary -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(OneUiSquircleShape)
            .background(solidContainerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Dual-SIM Call handset icon with a crisp mini SIM number ("1" or "2")
 * tucked cleanly in the top-right pocket of the handset — pure icon only, zero colored background.
 */
@Composable
fun SimCallIconWithBadge(
    simNumber: Int,
    iconTint: Color = Color(0xFF357350),
    badgeBgColor: Color = Color.Unspecified,
    badgeTextColor: Color = iconTint,
    size: Dp = 24.dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val safeNum = if (simNumber == 2) "2" else "1"
    val badgeFontSp = (size.value * 0.45f).coerceAtLeast(9.5f).sp
    val numColor = if (badgeTextColor == Color.Unspecified) iconTint else badgeTextColor
    Box(
        modifier = modifier.size(size)
    ) {
        Icon(
            imageVector = Icons.Filled.Call,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .size((size.value * 0.86f).dp)
                .align(Alignment.BottomStart)
        )
        Text(
            text = safeNum,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = badgeFontSp,
                lineHeight = badgeFontSp
            ),
            color = numColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 0.5.dp)
        )
    }
}

/**
 * Pure icon-only Call Log SIM indicator featuring a mini Call icon + SIM number (1 or 2)
 * with zero colored pill background.
 */
@Composable
fun SimCallMiniBadgePill(
    simSlot: Int,
    modifier: Modifier = Modifier
) {
    val extended = LocalMengiColors.current
    val isLine2 = simSlot == 1
    val simNumber = if (isLine2) 2 else 1
    val fgColor = if (isLine2) {
        MaterialTheme.colorScheme.primary
    } else {
        extended.incomingAccent
    }
    SimCallIconWithBadge(
        simNumber = simNumber,
        iconTint = fgColor,
        badgeTextColor = fgColor,
        size = 18.dp,
        contentDescription = "Line $simNumber",
        modifier = modifier
    )
}

/**
 * Samsung One UI 8.5 Signature Full-Capsule Filled Pill Button.
 */
@Composable
fun NextGenGradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    startColor: Color = MaterialTheme.colorScheme.primary,
    endColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    height: Dp = 50.dp
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = startColor,
            contentColor = contentColor
        ),
        modifier = modifier.height(height)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Samsung One UI 8.5 Bottom Sheet Drag Handle.
 */
@Composable
fun NextGenSheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline)
        )
    }
}

/**
 * Samsung One UI 8.5 Sheet & Dialog Header with Squircle Emblem.
 */
@Composable
fun NextGenSheetHeader(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NextGenIconOrb(
            icon = icon,
            tint = accentColor,
            size = 44.dp,
            iconSize = 22.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Samsung One UI 8.5 Clean Grouped Section Header (sentence-case, refined padding).
 */
@Composable
fun NextGenSectionHeader(
    title: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trailingText: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accentColor
            )
        }
    }
}

@Composable
fun ContactMonogramAvatar(
    name: String,
    colorIndex: Int,
    size: Dp = 46.dp,
    isEmergency: Boolean = false,
    modifier: Modifier = Modifier
) {
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "#" }

    val bgColor = if (isEmergency) {
        LocalMengiColors.current.solidEmergencyBg
    } else {
        OneUiAvatarColors[kotlin.math.abs(colorIndex) % OneUiAvatarColors.size]
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}

@Composable
fun MengiEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val floatY = rememberMengiFloatOffset(amplitudeDp = 4.5f, durationMillis = 2400)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer { translationY = floatY }
                .clip(OneUiSquircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

fun formatCallDuration(seconds: Long): String {
    if (seconds <= 0L) return "00:00"
    val hrs = seconds / 3600L
    val mins = (seconds % 3600L) / 60L
    val secs = seconds % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatRelativeTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        else -> SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
}
