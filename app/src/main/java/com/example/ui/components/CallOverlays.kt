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
import com.example.R
import com.example.core.HapticVibrationManager
import com.example.data.ContactItem
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.telecom.ActiveCallSession
import com.example.telecom.CallParticipantItem
import com.example.telecom.CallPhase
import com.example.ui.theme.AmberLightAccent
import com.example.ui.theme.CallGreenContainerDark
import com.example.ui.theme.CallGreenContainerLight
import com.example.ui.theme.CallGreenDark
import com.example.ui.theme.CallGreenLight
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonLightError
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

    val answerGreen = if (isDark) CallGreenDark else CallGreenLight
    val answerGreenContainer = if (isDark) CallGreenContainerDark else CallGreenContainerLight
    val hangupRed = if (isDark) CrimsonAlert else CrimsonLightError
    val holdAmber = if (isDark) Color(0xFFD97706) else AmberLightAccent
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.callerName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = session.phoneNumber,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
 * Full-Screen Android Phone Call Screen — 100% theme-adaptive (Off-White in Light Mode, Obsidian in Dark Mode).
 */
@Composable
fun FullScreenCallOverlay(
    session: ActiveCallSession,
    contacts: List<ContactItem>,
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
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = extendedColors.isDark

    val answerGreen = if (isDark) CallGreenDark else CallGreenLight
    val answerGreenContainer = if (isDark) CallGreenContainerDark else CallGreenContainerLight
    val hangupRed = if (isDark) CrimsonAlert else CrimsonLightError

    var showKeypad by remember { mutableStateOf(false) }
    var showAddCallerPicker by remember { mutableStateOf(false) }
    val infinite = rememberInfiniteTransition(label = "call_ring_pulse")
    val ringScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .testTag("fullscreen_call_overlay")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Lockscreen indicator (or Minimize when unlocked) & SIM label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (session.isLockScreenIncoming && session.phase == CallPhase.INCOMING) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = answerGreenContainer,
                        border = BorderStroke(1.dp, answerGreen)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = answerGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Incoming Call",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = answerGreen
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onMinimizeToPopup)
                            .testTag("fullscreen_minimize_popup_btn"),
                        shape = RoundedCornerShape(20.dp),
                        color = colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloseFullscreen,
                                contentDescription = stringResource(R.string.action_minimize),
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_minimize),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outline)
                ) {
                    Text(
                        text = session.simSlotLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Caller Info & Timer
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    if (session.phase == CallPhase.INCOMING || session.phase == CallPhase.DIALING) {
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .scale(ringScale)
                                .clip(CircleShape)
                                .background(
                                    if (session.phase == CallPhase.INCOMING) answerGreenContainer
                                    else colorScheme.primaryContainer
                                )
                        )
                    }
                    ContactMonogramAvatar(
                        name = session.callerName,
                        colorIndex = session.callerName.hashCode(),
                        size = 96.dp
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = session.callerName,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = session.phoneNumber,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                val phaseLabel = when (session.phase) {
                    CallPhase.INCOMING -> stringResource(R.string.call_incoming)
                    CallPhase.DIALING -> stringResource(R.string.call_dialing)
                    CallPhase.ACTIVE -> formatCallDuration(session.elapsedSeconds)
                    CallPhase.HOLDING -> "${stringResource(R.string.call_on_hold)} • ${formatCallDuration(session.elapsedSeconds)}"
                    CallPhase.ENDED -> stringResource(R.string.call_ended)
                }

                Text(
                    text = phaseLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (session.phase == CallPhase.ACTIVE) JetBrainsMonoFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (session.phase == CallPhase.INCOMING || session.phase == CallPhase.ACTIVE) answerGreen else colorScheme.onSurfaceVariant
                )
            }

            // In-Call DTMF Keypad
            AnimatedVisibility(visible = showKeypad && session.phase != CallPhase.INCOMING) {
                InCallDtmfPad(onDigit = onSendDtmf)
            }

            // Call Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (session.phase == CallPhase.INCOMING) {
                    // Quick Secondary Incoming Controls: Silence, Decline, Message
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 22.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = if (session.isRingerSilenced) colorScheme.primary else colorScheme.surfaceVariant,
                                shadowElevation = 3.dp,
                                border = BorderStroke(1.dp, if (session.isRingerSilenced) colorScheme.primary else colorScheme.outline),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onSilenceRinger)
                                    .testTag("fullscreen_silence_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (session.isRingerSilenced) Icons.Filled.NotificationsOff else Icons.Filled.NotificationsActive,
                                        contentDescription = "Silence Ringer",
                                        tint = if (session.isRingerSilenced) colorScheme.onPrimary else colorScheme.onSurface,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (session.isRingerSilenced) "Silenced" else "Silence",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = hangupRed,
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onHangUp)
                                    .testTag("fullscreen_decline_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CallEnd,
                                        contentDescription = stringResource(R.string.action_decline),
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.action_decline),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onBackground
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = colorScheme.surfaceVariant,
                                shadowElevation = 3.dp,
                                border = BorderStroke(1.dp, colorScheme.outline),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onOpenMessage)
                                    .testTag("fullscreen_quick_sms_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = stringResource(R.string.action_message),
                                        tint = extendedColors.messageIconBlue,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.action_message),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Pocket-Safe Slide-to-Answer Control
                    SlideToAnswerCallBar(
                        onAnswered = onAnswer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    )
                } else {
                    // Multi-Call / Conference Live Participants Panel (shown whenever 2+ callers or conference active)
                    if (session.participants.size >= 2 || session.isConferenceActive) {
                        MultiCallParticipantsPanel(
                            participants = session.participants,
                            isConferenceActive = session.isConferenceActive,
                            canMergeCalls = session.canMergeCalls,
                            canSwapCalls = session.canSwapCalls,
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
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = colorScheme.surface,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.dp, colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 18.dp, horizontal = 8.dp)) {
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
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    FullCallControlTile(
                                        icon = if (session.phase == CallPhase.HOLDING) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                        label = stringResource(R.string.action_hold),
                                        active = session.phase == CallPhase.HOLDING,
                                        activeBg = colorScheme.primary,
                                        activeContent = colorScheme.onPrimary,
                                        onClick = onToggleHold
                                    )
                                    FullCallControlTile(
                                        icon = Icons.Filled.PersonAdd,
                                        label = "Add Call",
                                        active = showAddCallerPicker || session.participants.size >= 2,
                                        activeBg = answerGreen,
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
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.surfaceVariant,
                                contentColor = colorScheme.onSurface
                            )
                        ) {
                            Text("Hide Keypad")
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Classic Red Circular Hang-Up Button
                    Surface(
                        shape = CircleShape,
                        color = hangupRed,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onHangUp)
                            .testTag("fullscreen_hangup_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CallEnd,
                                contentDescription = stringResource(R.string.action_hangup),
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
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
 * Pocket-safe Slide-to-Answer bar for lockscreen and full-screen incoming calls.
 * Adapts seamlessly to Light Mode (Off-White) and Dark Mode (Obsidian).
 */
@Composable
fun SlideToAnswerCallBar(
    onAnswered: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = extendedColors.isDark

    val answerGreen = if (isDark) CallGreenDark else CallGreenLight
    val answerGreenContainer = if (isDark) CallGreenContainerDark else CallGreenContainerLight

    val trackHeight = 74.dp
    val thumbSize = 62.dp
    val trackPadding = 6.dp

    val dragOffsetPx = remember { Animatable(0f) }
    var answeredTriggered by remember { mutableStateOf(false) }

    val shimmer = rememberInfiniteTransition(label = "slide_hint_pulse")
    val hintShiftDp by shimmer.animateFloat(
        initialValue = 0f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hint_shift"
    )

    Surface(
        modifier = modifier
            .height(trackHeight)
            .testTag("fullscreen_slide_to_answer_bar"),
        shape = RoundedCornerShape(37.dp),
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(2.dp, answerGreen)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(trackPadding)
        ) {
            val maxDragPx = remember(maxWidth, density) {
                with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(1f) }
            }
            val progress = (dragOffsetPx.value / maxDragPx).coerceIn(0f, 1f)

            // Solid progressive green fill track growing behind the dragged thumb
            val fillWidthDp = with(density) {
                (dragOffsetPx.value + thumbSize.toPx()).toDp()
            }
            Box(
                modifier = Modifier
                    .height(thumbSize)
                    .width(fillWidthDp.coerceAtLeast(thumbSize))
                    .clip(CircleShape)
                    .background(answerGreenContainer)
                    .align(Alignment.CenterStart)
            )

            // Center "Slide to Answer" prompt + animated directional chevrons
            if (progress < 0.65f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = 44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (progress > 0.25f) "Release to Answer" else "Slide to Answer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        modifier = Modifier.offset {
                            IntOffset(with(density) { hintShiftDp.dp.toPx().roundToInt() }, 0)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = colorScheme.onSurface,
                            modifier = Modifier
                                .offset(x = (-8).dp)
                                .size(20.dp)
                        )
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = answerGreen,
                            modifier = Modifier
                                .offset(x = (-16).dp)
                                .size(20.dp)
                        )
                    }
                }
            }

            // Draggable Solid Green Call Thumb
            Surface(
                shape = CircleShape,
                color = answerGreen,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .offset { IntOffset(dragOffsetPx.value.roundToInt(), 0) }
                    .size(thumbSize)
                    .align(Alignment.CenterStart)
                    .pointerInput(maxDragPx, answeredTriggered) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                if (!answeredTriggered) {
                                    HapticVibrationManager.vibrateDialKey(context)
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                if (answeredTriggered) return@detectHorizontalDragGestures
                                change.consume()
                                val next = (dragOffsetPx.value + dragAmount).coerceIn(0f, maxDragPx)
                                scope.launch {
                                    dragOffsetPx.snapTo(next)
                                }
                                if (next >= maxDragPx * 0.72f) {
                                    answeredTriggered = true
                                    HapticVibrationManager.vibrateCallAnswered(context)
                                    scope.launch {
                                        dragOffsetPx.animateTo(maxDragPx, tween(120))
                                    }
                                    onAnswered()
                                }
                            },
                            onDragEnd = {
                                if (!answeredTriggered) {
                                    if (dragOffsetPx.value >= maxDragPx * 0.65f) {
                                        answeredTriggered = true
                                        HapticVibrationManager.vibrateCallAnswered(context)
                                        scope.launch {
                                            dragOffsetPx.animateTo(maxDragPx, tween(120))
                                        }
                                        onAnswered()
                                    } else {
                                        scope.launch {
                                            dragOffsetPx.animateTo(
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
                                if (!answeredTriggered) {
                                    scope.launch {
                                        dragOffsetPx.animateTo(0f, spring())
                                    }
                                }
                            }
                        )
                    }
                    .testTag("fullscreen_answer_slider_thumb")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Slide right to answer call",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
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
            .width(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) activeBg else colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeContent else inactiveIconTint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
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
                            .clip(CircleShape)
                            .clickable { onDigit(ch) },
                        shape = CircleShape,
                        color = colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outline)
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
