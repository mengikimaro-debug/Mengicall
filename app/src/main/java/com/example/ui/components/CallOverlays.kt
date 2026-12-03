package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import com.example.R
import com.example.core.HapticVibrationManager
import com.example.data.ContactItem
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.telecom.ActiveCallSession
import com.example.telecom.CallParticipantItem
import com.example.telecom.CallPhase
import com.example.ui.theme.CallGreenContainerDark
import com.example.ui.theme.CallGreenContainerLight
import com.example.ui.theme.CallStudioAnswerEmerald
import com.example.ui.theme.CallStudioAnswerEmeraldGlow
import com.example.ui.theme.CallStudioDarkCanvasBottom
import com.example.ui.theme.CallStudioDarkCanvasTop
import com.example.ui.theme.CallStudioDeclineRuby
import com.example.ui.theme.CallStudioDeclineRubyGlow
import com.example.ui.theme.CallStudioLightCanvasBottom
import com.example.ui.theme.CallStudioLightCanvasTop
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors

/**
 * Sleek, Self-Reliant Single Incoming & Active Call Pop-up Card.
 * Fully adapts to the app's Light Mode (solid warm Off-White) and Dark Mode (solid Obsidian),
 * with crisp typography, balanced spacing, and click isolation so touches never bleed through.
 */
@Composable
fun PopupCallOverlayCard(
    session: ActiveCallSession,
    hideSavedNumberOnCall: Boolean = false,
    onAnswerPopup: () -> Unit,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleHold: () -> Unit,
    onSilenceRinger: () -> Unit,
    onQuickMessage: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = extendedColors.isDark

    val answerGreen = CallStudioAnswerEmerald
    val answerGreenContainer = if (isDark) CallGreenContainerDark else CallGreenContainerLight
    val hangupRed = CallStudioDeclineRuby
    val holdAmber = extendedColors.favorite
    val holdAmberContainer = extendedColors.favoriteContainer

    val infinite = rememberInfiniteTransition(label = "popup_pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val (statusDotColor, statusPillBg, statusPillText) = when (session.phase) {
        CallPhase.INCOMING -> Triple(answerGreen, answerGreenContainer, answerGreen)
        CallPhase.DIALING -> Triple(colorScheme.primary, colorScheme.primaryContainer, colorScheme.onPrimaryContainer)
        CallPhase.ACTIVE -> Triple(answerGreen, answerGreenContainer, answerGreen)
        CallPhase.HOLDING -> Triple(holdAmber, holdAmberContainer, holdAmber)
        CallPhase.ENDED -> Triple(hangupRed, extendedColors.emergencyContainer, hangupRed)
    }

    val statusLabel = when {
        session.isConferenceActive && session.participants.size >= 2 ->
            "Conference (${session.participants.size}) • ${formatCallDuration(session.elapsedSeconds)}"
        session.participants.size >= 2 && session.phase != CallPhase.INCOMING ->
            "Multi-Call (${session.participants.size}) • ${formatCallDuration(session.elapsedSeconds)}"
        session.phase == CallPhase.INCOMING ->
            if (session.isRingerSilenced) "Incoming • Silenced" else "Incoming Call"
        session.phase == CallPhase.DIALING -> "Calling..."
        session.phase == CallPhase.ACTIVE -> "Active • ${formatCallDuration(session.elapsedSeconds)}"
        session.phase == CallPhase.HOLDING -> "On Hold • ${formatCallDuration(session.elapsedSeconds)}"
        else -> "Call Ended"
    }

    val cardInteraction = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = {}
            )
            .testTag("popup_call_card"),
        shape = RoundedCornerShape(28.dp),
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = if (isDark) 16.dp else 12.dp,
        border = BorderStroke(0.75.dp, colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top Row: Clean Tinted Status Pill + SIM Pill + Expand Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = statusPillBg,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .scale(if (session.phase == CallPhase.INCOMING) pulseScale else 1f)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = if (session.phase == CallPhase.ACTIVE || session.phase == CallPhase.HOLDING) {
                                    JetBrainsMonoFontFamily
                                } else {
                                    MaterialTheme.typography.labelMedium.fontFamily
                                }
                            ),
                            color = statusPillText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Text(
                            text = session.simSlotLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant)
                            .clickable(onClick = onExpand)
                            .testTag("popup_expand_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInFull,
                            contentDescription = stringResource(R.string.action_expand),
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Middle Caller Identity Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (session.phase == CallPhase.INCOMING) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(answerGreenContainer)
                        )
                    }
                    ContactMonogramAvatar(
                        name = session.callerName,
                        colorIndex = session.callerName.hashCode(),
                        size = 48.dp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                val hidePopupNumber = com.example.core.CallNotificationManager.shouldHideCallerNumber(
                    hideSetting = hideSavedNumberOnCall,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    isSavedContact = session.isSavedContact
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.callerName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!hidePopupNumber && session.phoneNumber.isNotBlank() && session.callerName != session.phoneNumber) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = session.phoneNumber,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!session.isSavedContact && (session.callerIdBadge.isNotBlank() || session.callerCarrierRegion.isNotBlank())) {
                        Spacer(modifier = Modifier.height(5.dp))
                        val badgeLabel = buildString {
                            if (session.isSpamCaller) {
                                append("Spam / Scam")
                            } else if (session.callerIdBadge.isNotBlank()) {
                                append(session.callerIdBadge)
                            }
                            if (session.callerCarrierRegion.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(session.callerCarrierRegion)
                            }
                        }
                        val pillBg = when {
                            session.isSpamCaller -> extendedColors.emergencyContainer
                            session.callerIdBadge.isNotBlank() -> colorScheme.primaryContainer
                            else -> colorScheme.surfaceVariant
                        }
                        val pillText = when {
                            session.isSpamCaller -> hangupRed
                            session.callerIdBadge.isNotBlank() -> colorScheme.onPrimaryContainer
                            else -> colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = pillBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (session.isSpamCaller || session.callerIdBadge.isNotBlank()) {
                                    Icon(
                                        imageVector = if (session.isSpamCaller) Icons.Filled.ReportProblem else Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = pillText,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = pillText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (session.phase == CallPhase.INCOMING) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (session.isRingerSilenced) colorScheme.primaryContainer
                                    else colorScheme.surfaceVariant
                                )
                                .clickable(onClick = onSilenceRinger)
                                .testTag("popup_silence_ringer_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (session.isRingerSilenced) Icons.Filled.NotificationsOff else Icons.Filled.NotificationsActive,
                                contentDescription = "Silence Ringer",
                                tint = if (session.isRingerSilenced) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                                .clickable(onClick = onQuickMessage)
                                .testTag("popup_quick_sms_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "Quick Message",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom Action Bar
            if (session.phase == CallPhase.INCOMING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onHangUp,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = hangupRed,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("popup_decline_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_decline),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = onAnswerPopup,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = answerGreen,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(50.dp)
                            .testTag("popup_answer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Answer",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PopupMiniAction(
                            icon = if (session.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = stringResource(R.string.action_mute),
                            active = session.isMuted,
                            activeBg = colorScheme.primary,
                            activeContent = colorScheme.onPrimary,
                            onClick = onToggleMute,
                            tag = "popup_mute_btn"
                        )
                        PopupMiniAction(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = stringResource(R.string.action_speaker),
                            active = session.isSpeakerOn,
                            activeBg = colorScheme.primary,
                            activeContent = colorScheme.onPrimary,
                            onClick = onToggleSpeaker,
                            tag = "popup_speaker_btn"
                        )
                        PopupMiniAction(
                            icon = if (session.phase == CallPhase.HOLDING) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            label = stringResource(R.string.action_hold),
                            active = session.phase == CallPhase.HOLDING,
                            activeBg = holdAmber,
                            activeContent = Color.White,
                            onClick = onToggleHold,
                            tag = "popup_hold_btn"
                        )
                        Surface(
                            shape = CircleShape,
                            color = hangupRed,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onHangUp)
                                .testTag("popup_hangup_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = stringResource(R.string.action_hangup),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopupMiniAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeBg: Color,
    activeContent: Color,
    onClick: () -> Unit,
    tag: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (active) activeBg else colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeContent else colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (active) activeBg else colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Flagship Atmospheric Call Studio — Unique Full-Screen Incoming & Active Call Experience.
 * Features radial aura depth, concentric acoustic sonar medallion, live voice waveform,
 * side-by-side Dual Vertical Lift-or-Tap Answer & Decline Pods, and a sculpted control studio deck.
 */
@Composable
fun FullScreenCallOverlay(
    session: ActiveCallSession,
    contacts: List<ContactItem>,
    hideSavedNumberOnCall: Boolean = false,
    onAnswer: () -> Unit,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleHold: () -> Unit,
    onSilenceRinger: () -> Unit,
    onAddCall: (phoneNumber: String, callerName: String) -> Unit,
    onMergeCalls: () -> Unit,
    onSwapCalls: () -> Unit,
    onDisconnectParticipant: (String) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRefreshContacts: () -> Unit,
    onOpenMessage: () -> Unit,
    onSendDtmf: (Char) -> Unit,
    onMinimizeToPopup: () -> Unit
) {
    val context = LocalContext.current
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = extendedColors.isDark

    val answerEmerald = CallStudioAnswerEmerald
    val answerEmeraldGlow = CallStudioAnswerEmeraldGlow
    val declineRuby = CallStudioDeclineRuby
    val declineRubyGlow = CallStudioDeclineRubyGlow

    val canvasTop = if (isDark) CallStudioDarkCanvasTop else CallStudioLightCanvasTop
    val canvasBottom = if (isDark) CallStudioDarkCanvasBottom else CallStudioLightCanvasBottom
    val glassCardBg = if (isDark) colorScheme.surface.copy(alpha = 0.78f) else colorScheme.surface.copy(alpha = 0.88f)
    val glassBorderColor = if (isDark) Color.White.copy(alpha = 0.12f) else colorScheme.outline.copy(alpha = 0.45f)

    val phaseAuraColor = when (session.phase) {
        CallPhase.INCOMING -> answerEmeraldGlow
        CallPhase.ACTIVE -> answerEmerald
        CallPhase.DIALING -> colorScheme.primary
        CallPhase.HOLDING -> extendedColors.favorite
        CallPhase.ENDED -> declineRuby
    }

    var showKeypad by remember { mutableStateOf(false) }
    var showAddCallerPicker by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "call_studio_motion")
    val sonarPhase1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar_1"
    )
    val sonarPhase2 by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar_2"
    )
    val wavePulse by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave_pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(canvasTop, canvasBottom)
                )
            )
            .drawBehind {
                // Upper radial aura spotlight behind caller medallion
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            phaseAuraColor.copy(alpha = if (isDark) 0.24f else 0.16f),
                            colorScheme.primary.copy(alpha = if (isDark) 0.10f else 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.26f),
                        radius = size.minDimension * 0.72f
                    ),
                    radius = size.minDimension * 0.72f,
                    center = Offset(size.width * 0.5f, size.height * 0.26f)
                )
                // Lower atmospheric rim glow behind call response deck
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.88f),
                        radius = size.minDimension * 0.65f
                    ),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.5f, size.height * 0.88f)
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 14.dp)
            .testTag("fullscreen_call_overlay")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Frosted Utility Row: Minimize / Lock badge + SIM & Live Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (session.isLockScreenIncoming && session.phase == CallPhase.INCOMING) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = answerEmerald.copy(alpha = if (isDark) 0.20f else 0.14f),
                        border = BorderStroke(1.dp, answerEmerald.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (isDark) answerEmeraldGlow else answerEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.call_incoming),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isDark) answerEmeraldGlow else answerEmerald
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onMinimizeToPopup)
                            .testTag("fullscreen_minimize_popup_btn"),
                        shape = RoundedCornerShape(22.dp),
                        color = glassCardBg,
                        border = BorderStroke(1.dp, glassBorderColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloseFullscreen,
                                contentDescription = stringResource(R.string.action_minimize),
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = stringResource(R.string.action_minimize),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = glassCardBg,
                    border = BorderStroke(1.dp, glassBorderColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(phaseAuraColor)
                        )
                        Text(
                            text = session.simSlotLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colorScheme.onSurface
                        )
                    }
                }
            }

            // Centerpiece Caller Identity Stage with Multi-Ring Acoustic Sonar Medallion
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(176.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Expanding concentric acoustic sonar rings when incoming or dialing
                    if (session.phase == CallPhase.INCOMING || session.phase == CallPhase.DIALING) {
                        val ring1 = sonarPhase1
                        val ring2 = sonarPhase2 % 1f
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val minR = 54.dp.toPx()
                            val maxR = size.minDimension / 2f
                            listOf(ring1, ring2).forEach { progress ->
                                val radius = minR + (maxR - minR) * progress
                                val alpha = (1f - progress).coerceIn(0f, 1f) * if (isDark) 0.55f else 0.42f
                                drawCircle(
                                    color = phaseAuraColor.copy(alpha = alpha),
                                    radius = radius,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                    }

                    // Sculpted luminous halo ring around avatar medallion
                    Box(
                        modifier = Modifier
                            .size(122.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        phaseAuraColor.copy(alpha = if (isDark) 0.34f else 0.24f),
                                        colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f)
                                    )
                                )
                            )
                            .padding(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.surface,
                            border = BorderStroke(2.dp, phaseAuraColor.copy(alpha = 0.65f)),
                            shadowElevation = 10.dp
                        ) {
                            ContactMonogramAvatar(
                                name = session.callerName,
                                colorIndex = session.callerName.hashCode(),
                                size = 108.dp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = session.callerName,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 31.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val hideFullScreenNumber = com.example.core.CallNotificationManager.shouldHideCallerNumber(
                    hideSetting = hideSavedNumberOnCall,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    isSavedContact = session.isSavedContact
                )

                if (!hideFullScreenNumber && session.phoneNumber.isNotBlank() && session.callerName != session.phoneNumber) {
                    Spacer(modifier = Modifier.height(10.dp))

                    // Sleek Monospaced Number Pill
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = glassCardBg,
                        border = BorderStroke(0.9.dp, glassBorderColor)
                    ) {
                        Text(
                            text = session.phoneNumber,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.4.sp
                            ),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (!session.isSavedContact && (session.callerIdBadge.isNotBlank() || session.callerCarrierRegion.isNotBlank())) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val fsBadgeLabel = buildString {
                        if (session.isSpamCaller) {
                            append("Spam / Scam Warning")
                        } else if (session.callerIdBadge.isNotBlank()) {
                            append(session.callerIdBadge)
                        }
                        if (session.callerCarrierRegion.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(session.callerCarrierRegion)
                        }
                    }
                    val fsPillBg = when {
                        session.isSpamCaller -> declineRuby.copy(alpha = if (isDark) 0.24f else 0.14f)
                        session.callerIdBadge.isNotBlank() -> colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.13f)
                        else -> glassCardBg
                    }
                    val fsPillBorder = when {
                        session.isSpamCaller -> declineRuby.copy(alpha = 0.6f)
                        session.callerIdBadge.isNotBlank() -> colorScheme.primary.copy(alpha = 0.45f)
                        else -> glassBorderColor
                    }
                    val fsPillText = when {
                        session.isSpamCaller -> if (isDark) declineRubyGlow else declineRuby
                        session.callerIdBadge.isNotBlank() -> colorScheme.primary
                        else -> colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = fsPillBg,
                        border = BorderStroke(1.dp, fsPillBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (session.isSpamCaller || session.callerIdBadge.isNotBlank()) {
                                Icon(
                                    imageVector = if (session.isSpamCaller) Icons.Filled.ReportProblem else Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = fsPillText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = fsBadgeLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = fsPillText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Phase Pill + Active Acoustic Waveform Equalizer
                val phaseLabel = when (session.phase) {
                    CallPhase.INCOMING -> if (session.isRingerSilenced) "Incoming • Silenced" else stringResource(R.string.call_incoming)
                    CallPhase.DIALING -> stringResource(R.string.call_dialing)
                    CallPhase.ACTIVE -> formatCallDuration(session.elapsedSeconds)
                    CallPhase.HOLDING -> "${stringResource(R.string.call_on_hold)} • ${formatCallDuration(session.elapsedSeconds)}"
                    CallPhase.ENDED -> stringResource(R.string.call_ended)
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = phaseAuraColor.copy(alpha = if (isDark) 0.18f else 0.13f),
                    border = BorderStroke(1.dp, phaseAuraColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (session.phase == CallPhase.ACTIVE) {
                            LiveCallWaveformBars(
                                pulse = wavePulse,
                                tint = if (isDark) answerEmeraldGlow else answerEmerald
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .scale(0.85f + wavePulse * 0.3f)
                                    .clip(CircleShape)
                                    .background(phaseAuraColor)
                            )
                        }
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = if (session.phase == CallPhase.ACTIVE || session.phase == CallPhase.HOLDING) {
                                    JetBrainsMonoFontFamily
                                } else {
                                    MaterialTheme.typography.titleSmall.fontFamily
                                },
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isDark) phaseAuraColor else phaseAuraColor
                        )
                    }
                }
            }

            // In-Call DTMF Keypad
            AnimatedVisibility(visible = showKeypad && session.phase != CallPhase.INCOMING) {
                InCallDtmfPad(onDigit = onSendDtmf)
            }

            // Bottom Action Stage
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (session.phase == CallPhase.INCOMING) {
                    // Compact Frosted Quick Utility Bar: Silence Ringer & Quick Message
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = glassCardBg,
                        border = BorderStroke(1.dp, glassBorderColor),
                        modifier = Modifier.padding(bottom = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (session.isRingerSilenced) colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable(onClick = onSilenceRinger)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                                    .testTag("fullscreen_silence_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = if (session.isRingerSilenced) Icons.Filled.NotificationsOff else Icons.Filled.NotificationsActive,
                                    contentDescription = "Silence Ringer",
                                    tint = if (session.isRingerSilenced) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (session.isRingerSilenced) "Silenced" else "Silence",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (session.isRingerSilenced) colorScheme.onPrimaryContainer else colorScheme.onSurface
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(22.dp)
                                    .background(glassBorderColor)
                            )

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable(onClick = onOpenMessage)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                                    .testTag("fullscreen_quick_sms_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = stringResource(R.string.action_message),
                                    tint = extendedColors.messageIconBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_message),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Signature Flagship Dual Vertical Lift-or-Tap Gesture Pods
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VerticalLiftCallPod(
                            label = stringResource(R.string.action_decline),
                            hint = "Swipe up or tap",
                            icon = Icons.Filled.CallEnd,
                            primaryColor = declineRuby,
                            glowColor = declineRubyGlow,
                            isDark = isDark,
                            isPulsing = false,
                            podTag = "fullscreen_decline_pod",
                            orbTag = "fullscreen_decline_btn",
                            onTrigger = {
                                HapticVibrationManager.vibrateCallEnded(context)
                                onHangUp()
                            },
                            modifier = Modifier.weight(1f)
                        )

                        VerticalLiftCallPod(
                            label = stringResource(R.string.action_answer_popup),
                            hint = "Swipe up or tap",
                            icon = Icons.Filled.Call,
                            primaryColor = answerEmerald,
                            glowColor = answerEmeraldGlow,
                            isDark = isDark,
                            isPulsing = true,
                            podTag = "fullscreen_slide_to_answer_bar",
                            orbTag = "fullscreen_answer_slider_thumb",
                            onTrigger = {
                                HapticVibrationManager.vibrateCallAnswered(context)
                                onAnswer()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    // Multi-Call / Conference Live Participants Panel
                    if (session.participants.size >= 2 || session.isConferenceActive) {
                        MultiCallParticipantsPanel(
                            participants = session.participants,
                            isConferenceActive = session.isConferenceActive,
                            canMergeCalls = session.canMergeCalls,
                            canSwapCalls = session.canSwapCalls,
                            hideSavedNumberOnCall = hideSavedNumberOnCall,
                            onOpenContacts = { showAddCallerPicker = true },
                            onMergeCalls = onMergeCalls,
                            onSwapCalls = onSwapCalls,
                            onDisconnectParticipant = onDisconnectParticipant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        )
                    }

                    if (!showKeypad) {
                        // Sculpted Frosted Studio 6-Action Control Deck
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(30.dp),
                            color = glassCardBg,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.dp, glassBorderColor)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 18.dp, horizontal = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    FullCallControlTile(
                                        icon = if (session.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        label = stringResource(R.string.action_mute),
                                        active = session.isMuted,
                                        activeBg = colorScheme.primary,
                                        activeContent = colorScheme.onPrimary,
                                        onClick = onToggleMute
                                    )
                                    FullCallControlTile(
                                        icon = Icons.Filled.Dialpad,
                                        label = stringResource(R.string.action_keypad),
                                        active = showKeypad,
                                        activeBg = colorScheme.primary,
                                        activeContent = colorScheme.onPrimary,
                                        onClick = { showKeypad = !showKeypad }
                                    )
                                    FullCallControlTile(
                                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                                        label = stringResource(R.string.action_speaker),
                                        active = session.isSpeakerOn,
                                        activeBg = colorScheme.primary,
                                        activeContent = colorScheme.onPrimary,
                                        onClick = onToggleSpeaker
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    FullCallControlTile(
                                        icon = if (session.phase == CallPhase.HOLDING) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                        label = stringResource(R.string.action_hold),
                                        active = session.phase == CallPhase.HOLDING,
                                        activeBg = extendedColors.favorite,
                                        activeContent = Color.White,
                                        onClick = onToggleHold
                                    )
                                    FullCallControlTile(
                                        icon = Icons.Filled.PersonAdd,
                                        label = "Add Call",
                                        active = showAddCallerPicker || session.participants.size >= 2,
                                        activeBg = answerEmerald,
                                        activeContent = Color.White,
                                        onClick = { showAddCallerPicker = true }
                                    )
                                    FullCallControlTile(
                                        icon = Icons.AutoMirrored.Filled.Chat,
                                        label = stringResource(R.string.action_message),
                                        active = false,
                                        activeBg = extendedColors.messageIconBlue,
                                        activeContent = Color.White,
                                        inactiveIconTint = extendedColors.messageIconBlue,
                                        onClick = onOpenMessage
                                    )
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { showKeypad = false },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glassCardBg,
                                contentColor = colorScheme.onSurface
                            ),
                            border = BorderStroke(1.dp, glassBorderColor)
                        ) {
                            Text("Hide Keypad", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Sculpted Flagship Stadium End-Call Pill Dock
                    Surface(
                        shape = RoundedCornerShape(34.dp),
                        color = declineRuby,
                        shadowElevation = 10.dp,
                        border = BorderStroke(1.5.dp, declineRubyGlow.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(64.dp)
                            .width(196.dp)
                            .clip(RoundedCornerShape(34.dp))
                            .clickable(onClick = {
                                HapticVibrationManager.vibrateCallEnded(context)
                                onHangUp()
                            })
                            .testTag("fullscreen_hangup_btn")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CallEnd,
                                contentDescription = stringResource(R.string.action_hangup),
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.action_hangup),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }

        // Inline Solid Multi-Call Contacts List & Add-Caller Browser Overlay
        if (showAddCallerPicker) {
            InCallMultiCallContactsOverlay(
                contacts = contacts,
                activeParticipants = session.participants,
                onSelectNumber = { number, name ->
                    showAddCallerPicker = false
                    onAddCall(number, name)
                },
                onRequestContactsPermission = onRequestContactsPermission,
                onRefreshContacts = onRefreshContacts,
                onDismiss = { showAddCallerPicker = false }
            )
        }
    }
}

/**
 * Signature Vertical Lift-or-Tap Gesture Pod for Full-Screen Incoming Calls.
 * Supports smooth upward drag along a glowing glass capsule OR instant single-tap response.
 */
@Composable
private fun VerticalLiftCallPod(
    label: String,
    hint: String,
    icon: ImageVector,
    primaryColor: Color,
    glowColor: Color,
    isDark: Boolean,
    isPulsing: Boolean,
    podTag: String,
    orbTag: String,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme

    val podHeight = 158.dp
    val orbSize = 68.dp
    val innerPad = 8.dp

    val dragY = remember { Animatable(0f) }
    var triggered by remember { mutableStateOf(false) }

    val anim = rememberInfiniteTransition(label = "vertical_pod_anim_$label")
    val chevronFloatDp by anim.animateFloat(
        initialValue = 2f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevron_float"
    )
    val orbBreath by anim.animateFloat(
        initialValue = 1f,
        targetValue = if (isPulsing) 1.07f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(podHeight)
                .testTag(podTag),
            shape = RoundedCornerShape(42.dp),
            color = primaryColor.copy(alpha = if (isDark) 0.16f else 0.11f),
            border = BorderStroke(1.4.dp, primaryColor.copy(alpha = if (isDark) 0.52f else 0.42f))
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPad),
                contentAlignment = Alignment.BottomCenter
            ) {
                val maxLiftPx = remember(maxHeight, density) {
                    with(density) { (maxHeight - orbSize).toPx().coerceAtLeast(1f) }
                }
                val progress = ((-dragY.value) / maxLiftPx).coerceIn(0f, 1f)

                // Rising translucent color fill behind the dragged orb
                val fillHeightDp = with(density) {
                    (orbSize.toPx() + (-dragY.value).coerceAtLeast(0f)).toDp()
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fillHeightDp.coerceAtMost(maxHeight))
                        .clip(RoundedCornerShape(34.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = 0.34f + progress * 0.25f),
                                    primaryColor.copy(alpha = 0.22f)
                                )
                            )
                        )
                        .align(Alignment.BottomCenter)
                )

                // Animated Upward Chevron Trail + Label at top of the vertical capsule
                if (progress < 0.7f) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier.offset {
                                IntOffset(0, with(density) { chevronFloatDp.dp.toPx().roundToInt() })
                            },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = null,
                                tint = (if (isDark) glowColor else primaryColor).copy(alpha = 0.95f),
                                modifier = Modifier.size(18.dp)
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = null,
                                tint = (if (isDark) glowColor else primaryColor).copy(alpha = 0.50f),
                                modifier = Modifier
                                    .offset(y = (-8).dp)
                                    .size(18.dp)
                            )
                        }
                        Text(
                            text = if (progress > 0.2f) "Release" else label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.offset(y = (-6).dp)
                        )
                    }
                }

                // Luminous Circular Call Orb (supports smooth Swipe Up OR Direct Tap)
                Surface(
                    shape = CircleShape,
                    color = primaryColor,
                    shadowElevation = 8.dp,
                    border = BorderStroke(2.dp, glowColor.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(0, dragY.value.roundToInt()) }
                        .scale(if (progress == 0f) orbBreath else 1.05f)
                        .size(orbSize)
                        .clip(CircleShape)
                        .clickable {
                            if (!triggered) {
                                triggered = true
                                onTrigger()
                            }
                        }
                        .pointerInput(maxLiftPx, triggered) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    if (!triggered) {
                                        HapticVibrationManager.vibrateDialKey(context)
                                    }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    if (triggered) return@detectVerticalDragGestures
                                    change.consume()
                                    val next = (dragY.value + dragAmount).coerceIn(-maxLiftPx, 0f)
                                    scope.launch { dragY.snapTo(next) }
                                    if (-next >= maxLiftPx * 0.68f) {
                                        triggered = true
                                        scope.launch { dragY.animateTo(-maxLiftPx, tween(110)) }
                                        onTrigger()
                                    }
                                },
                                onDragEnd = {
                                    if (!triggered) {
                                        if (-dragY.value >= maxLiftPx * 0.52f) {
                                            triggered = true
                                            scope.launch { dragY.animateTo(-maxLiftPx, tween(110)) }
                                            onTrigger()
                                        } else {
                                            scope.launch {
                                                dragY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    if (!triggered) {
                                        scope.launch { dragY.animateTo(0f, spring()) }
                                    }
                                }
                            )
                        }
                        .testTag(orbTag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            maxLines = 1
        )
    }
}

/** Compact 5-bar animated live voice waveform shown beside the active call timer. */
@Composable
private fun LiveCallWaveformBars(
    pulse: Float,
    tint: Color
) {
    val heights = listOf(
        6.dp + (8.dp * pulse),
        10.dp + (6.dp * (1f - pulse)),
        7.dp + (10.dp * pulse),
        11.dp + (5.dp * (1f - pulse)),
        6.dp + (7.dp * pulse)
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.height(18.dp)
    ) {
        heights.forEach { barH ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barH)
                    .clip(RoundedCornerShape(2.dp))
                    .background(tint)
            )
        }
    }
}

@Composable
private fun FullCallControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeBg: Color,
    activeContent: Color,
    inactiveIconTint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(92.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Surface(
            modifier = Modifier.size(58.dp),
            shape = RoundedCornerShape(22.dp),
            color = if (active) activeBg else colorScheme.surfaceVariant.copy(alpha = 0.85f),
            border = BorderStroke(
                width = if (active) 0.dp else 0.9.dp,
                color = if (active) Color.Transparent else colorScheme.outline.copy(alpha = 0.45f)
            ),
            shadowElevation = if (active) 5.dp else 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) activeContent else inactiveIconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (active) activeBg else colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun InCallDtmfPad(onDigit: (Char) -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#')
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { ch ->
                    Surface(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onDigit(ch) },
                        shape = RoundedCornerShape(20.dp),
                        color = colorScheme.surfaceVariant.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = ch.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
