package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.CryptoManager
import com.example.data.CallDirection
import com.example.data.ContactItem
import com.example.ui.CallConversationGroup
import com.example.ui.components.MengiMotion
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.SimCallIconWithBadge
import com.example.ui.components.SimCallMiniBadgePill
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.components.mengiKineticCascade
import com.example.ui.components.nextGenPressScale
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors

private data class DialKey(val digit: String, val letters: String)

private val DialPadRows = listOf(
    listOf(DialKey("1", "∞"), DialKey("2", "ABC"), DialKey("3", "DEF")),
    listOf(DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO")),
    listOf(DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ")),
    listOf(DialKey("*", ""), DialKey("0", "+"), DialKey("#", ""))
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PremiumDialpadContent(
    dialInput: String,
    matches: List<ContactItem>,
    callLogMatches: List<CallConversationGroup> = emptyList(),
    onDigitClick: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    onCallDefaultOrAsk: () -> Unit,
    onCallWithSimSlot: (Int) -> Unit = {},
    onMessageClick: () -> Unit,
    onSaveNumberAsContact: (String) -> Unit,
    onSelectMatch: (ContactItem) -> Unit,
    onCallMatchedHistory: (phoneNumber: String, displayName: String) -> Unit = { _, _ -> },
    onOpenCallLogs: (phoneNumber: String, displayName: String) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme

    val historyNormalizedSet = remember(callLogMatches) {
        callLogMatches.map { it.normalizedPhone }.toSet()
    }
    val extraContactMatches = remember(matches, historyNormalizedSet) {
        matches.filterNot { contact ->
            historyNormalizedSet.contains(CryptoManager.normalizePhone(contact.phoneNumber))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Upper Live Matching Zone (Call Log History + Contact T9 matches) — 100% solid opaque
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(colorScheme.background),
            contentAlignment = Alignment.BottomCenter
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = callLogMatches.isNotEmpty() || extraContactMatches.isNotEmpty(),
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
                ) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                ),
                exit = shrinkVertically(animationSpec = tween(140)) + scaleOut(
                    targetScale = 0.97f,
                    animationSpec = tween(140)
                )
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 8.dp)
                        .testTag("dialpad_live_history_panel"),
                    shape = RoundedCornerShape(24.dp),
                    color = colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (callLogMatches.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = colorScheme.onSurface,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "History (${callLogMatches.size})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(
                                items = callLogMatches.distinctBy { it.normalizedPhone },
                                key = { _, it -> "dial_hist_${it.normalizedPhone}" }
                            ) { index, group ->
                                DialpadCallHistoryMatchRow(
                                    group = group,
                                    onOpenLogs = { onOpenCallLogs(group.phoneNumber, group.displayName) },
                                    onCall = { onCallMatchedHistory(group.phoneNumber, group.displayName) },
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = MengiMotion.itemPlacementSpring,
                                            fadeOutSpec = null
                                        )
                                        .mengiKineticCascade(
                                            index = index,
                                            triggerKey = group.normalizedPhone,
                                            staggerStepMs = 24L,
                                            slideDistancePx = 22f
                                        )
                                )
                            }

                            itemsIndexed(
                                items = extraContactMatches.distinctBy { "${it.id}_${it.phoneNumber}" }.take(4),
                                key = { _, it -> "dial_contact_${it.id}_${it.phoneNumber}" }
                            ) { index, match ->
                                NextGenGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = MengiMotion.itemPlacementSpring,
                                            fadeOutSpec = null
                                        )
                                        .mengiKineticCascade(
                                            index = index,
                                            triggerKey = "${match.id}_${match.phoneNumber}",
                                            staggerStepMs = 24L,
                                            slideDistancePx = 22f
                                        ),
                                    cornerRadius = 14.dp,
                                    onClick = { onSelectMatch(match) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = match.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = match.phoneNumber,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(colorScheme.primaryContainer)
                                                    .clickable { onOpenCallLogs(match.phoneNumber, match.name) }
                                                    .testTag("dialpad_match_logs_btn_${match.id}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.History,
                                                    contentDescription = "View call logs for ${match.name}",
                                                    tint = colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(extendedColors.incomingAccent),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Call,
                                                    contentDescription = "Call ${match.name}",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Kinetic Phone Number Display with micro-spring pulse on each typed digit
        val numberPulse = remember { Animatable(1f) }
        LaunchedEffect(dialInput) {
            if (dialInput.isNotEmpty()) {
                numberPulse.snapTo(1.045f)
                numberPulse.animateTo(1f, animationSpec = MengiMotion.snappySpring())
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = extendedColors.dialDisplaySurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(42.dp))

                Text(
                    text = dialInput,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (dialInput.length > 13) 23.sp else 30.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = numberPulse.value
                            scaleY = numberPulse.value
                        }
                        .testTag("dialpad_display_text")
                )

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant)
                        .combinedClickable(
                            onClick = onBackspace,
                            onLongClick = onClearAll
                        )
                        .testTag("dialpad_backspace_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = stringResource(R.string.cd_delete_digit),
                        tint = if (dialInput.isNotBlank()) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Action Pills when digits are entered (solid matte containers, zero fade)
        AnimatedVisibility(
            visible = dialInput.isNotBlank(),
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
            ),
            exit = shrinkVertically(animationSpec = tween(150))
        ) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val savePillColors = if (extendedColors.isDark) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.primary,
                            contentColor = Color.White
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurface
                        )
                    }
                    val smsPillColors = if (extendedColors.isDark) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = extendedColors.tealAccent,
                            contentColor = Color.White
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurface
                        )
                    }
                    val logsPillColors = if (extendedColors.isDark) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = extendedColors.violetAccent,
                            contentColor = Color.White
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurface
                        )
                    }
                    FilledTonalButton(
                        onClick = { onSaveNumberAsContact(dialInput) },
                        shape = RoundedCornerShape(20.dp),
                        colors = savePillColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialpad_save_contact_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = stringResource(R.string.save_number),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.save_button),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    FilledTonalButton(
                        onClick = onMessageClick,
                        shape = RoundedCornerShape(20.dp),
                        colors = smsPillColors,
                        modifier = Modifier.testTag("dialpad_message_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = stringResource(R.string.cd_message_contact),
                            tint = if (extendedColors.isDark) extendedColors.messageIconBlue else extendedColors.messageIconBlue,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "SMS",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    FilledTonalButton(
                        onClick = { onOpenCallLogs(dialInput, dialInput) },
                        shape = RoundedCornerShape(20.dp),
                        colors = logsPillColors,
                        modifier = Modifier.testTag("dialpad_logs_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "View call logs",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Logs",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Modern Tactile Spring Keypad Grid
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            DialPadRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { key ->
                        val keyInteraction = remember { MutableInteractionSource() }
                        val isKeyPressed by keyInteraction.collectIsPressedAsState()
                        val keyScale by animateFloatAsState(
                            targetValue = if (isKeyPressed) 0.92f else 1f,
                            animationSpec = MengiMotion.snappySpring(),
                            label = "dial_key_scale_${key.digit}"
                        )
                        val isSymbolKey = key.digit == "*" || key.digit == "#"
                        val normalKeyColor = if (isSymbolKey) {
                            extendedColors.dialSymbolKeySurface
                        } else {
                            extendedColors.dialKeySurface
                        }
                        val pressedKeyColor = if (isSymbolKey) {
                            extendedColors.dialSymbolPressedSurface
                        } else {
                            extendedColors.dialKeyPressedSurface
                        }
                        val keySurfaceColor by animateColorAsState(
                            targetValue = if (isKeyPressed) pressedKeyColor else normalKeyColor,
                            animationSpec = tween(durationMillis = 120),
                            label = "dial_key_color_${key.digit}"
                        )

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .graphicsLayer {
                                    scaleX = keyScale
                                    scaleY = keyScale
                                }
                                .clip(RoundedCornerShape(29.dp))
                                .combinedClickable(
                                    interactionSource = keyInteraction,
                                    indication = LocalIndication.current,
                                    onClick = { onDigitClick(key.digit) },
                                    onLongClick = {
                                        if (key.digit == "0") onDigitClick("+")
                                        else onDigitClick(key.digit)
                                    }
                                )
                                .testTag("dial_key_${key.digit}"),
                            shape = RoundedCornerShape(29.dp),
                            color = keySurfaceColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = key.digit,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 27.sp
                                    ),
                                    color = colorScheme.onSurface
                                )
                                if (key.letters.isNotEmpty()) {
                                    Text(
                                        text = key.letters,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.6.sp
                                        ),
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Animated Call Row: Direct Icon-Only Line 1 + Main Green Call + Direct Icon-Only Line 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = dialInput.isNotBlank(),
                enter = scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                ) + expandHorizontally(),
                exit = scaleOut(targetScale = 0.72f) + shrinkHorizontally()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(extendedColors.incomingContainer)
                            .nextGenPressScale(pressedScale = 0.90f) { onCallWithSimSlot(0) }
                            .testTag("dialpad_call_line1_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        val line1Tint = if (extendedColors.isDark) Color(0xFF66E09F) else extendedColors.incomingAccent
                        SimCallIconWithBadge(
                            simNumber = 1,
                            iconTint = line1Tint,
                            badgeTextColor = line1Tint,
                            size = 25.dp,
                            contentDescription = "Call using Line 1"
                        )
                    }
                    Spacer(modifier = Modifier.width(24.dp))
                }
            }

            Surface(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .nextGenPressScale(pressedScale = 0.90f, onClick = onCallDefaultOrAsk)
                    .testTag("dialpad_call_primary_btn"),
                shape = CircleShape,
                color = extendedColors.incomingAccent,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Place call",
                        tint = Color.White,
                        modifier = Modifier.size(29.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = dialInput.isNotBlank(),
                enter = scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                ) + expandHorizontally(),
                exit = scaleOut(targetScale = 0.72f) + shrinkHorizontally()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(24.dp))
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant)
                            .nextGenPressScale(pressedScale = 0.90f) { onCallWithSimSlot(1) }
                            .testTag("dialpad_call_line2_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        val line2Tint = if (extendedColors.isDark) Color(0xFFE4E6EB) else colorScheme.primary
                        SimCallIconWithBadge(
                            simNumber = 2,
                            iconTint = line2Tint,
                            badgeTextColor = line2Tint,
                            size = 25.dp,
                            contentDescription = "Call using Line 2"
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun DialpadCallHistoryMatchRow(
    group: CallConversationGroup,
    onOpenLogs: () -> Unit,
    onCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val latest = group.latestCall
    val (dirIcon, dirColor) = when (latest.direction) {
        CallDirection.INCOMING -> Icons.AutoMirrored.Filled.CallReceived to extendedColors.incomingAccent
        CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade to colorScheme.primary
        CallDirection.MISSED -> Icons.AutoMirrored.Filled.CallMissed to extendedColors.missedAccent
        CallDirection.BLOCKED -> Icons.Filled.Shield to extendedColors.missedAccent
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .nextGenPressScale(pressedScale = 0.965f, onClick = onOpenLogs)
            .testTag("dialpad_history_match_${group.normalizedPhone}"),
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(dirColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = dirIcon,
                    contentDescription = latest.direction.name,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            val resolvedSimSlot = latest.simSlot ?: 0
            val simNum = if (resolvedSimSlot == 1) 2 else 1
            val callBtnColor = if (resolvedSimSlot == 1) colorScheme.onSurface else extendedColors.incomingAccent

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = group.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (latest.direction == CallDirection.MISSED) extendedColors.missedAccent else colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colorScheme.primaryContainer
                    ) {
                        Text(
                            text = if (group.totalCount == 1) "1 call" else "${group.totalCount} calls",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    SimCallMiniBadgePill(simSlot = resolvedSimSlot)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(group.phoneNumber)
                        append(" • ")
                        append(formatRelativeTimestamp(latest.timestamp))
                        if (latest.durationSec > 0L) {
                            append(" (")
                            append(formatCallDuration(latest.durationSec))
                            append(")")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surface)
                    .clickable(onClick = onCall)
                    .testTag("dialpad_history_call_btn_${group.normalizedPhone}"),
                contentAlignment = Alignment.Center
            ) {
                SimCallIconWithBadge(
                    simNumber = simNum,
                    iconTint = callBtnColor,
                    badgeTextColor = callBtnColor,
                    size = 24.dp,
                    contentDescription = "Call ${group.displayName} (Line $simNum)"
                )
            }
        }
    }
}
