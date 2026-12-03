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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import com.example.data.CallerIdMatch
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
    dialCallerIdMatch: CallerIdMatch? = null,
    isDialCallerIdSearching: Boolean = false,
    onLookupDialCallerId: (String) -> Unit = {},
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
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Upper Live Matching Zone (Call Log History + Contact T9 matches) — grows smoothly when typing
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.BottomCenter
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = callLogMatches.isNotEmpty() || extraContactMatches.isNotEmpty(),
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                ),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.97f, animationSpec = tween(140))
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 8.dp)
                        .testTag("dialpad_live_history_panel"),
                    shape = RoundedCornerShape(24.dp),
                    color = colorScheme.surface,
                    tonalElevation = 0.dp,
                    border = BorderStroke(0.75.dp, extendedColors.cardBorder)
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
                                    tint = colorScheme.primary,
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
                                            fadeInSpec = tween(180),
                                            placementSpec = MengiMotion.itemPlacementSpring,
                                            fadeOutSpec = tween(150)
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
                                            fadeInSpec = tween(180),
                                            placementSpec = MengiMotion.itemPlacementSpring,
                                            fadeOutSpec = tween(150)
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(44.dp))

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
                    .size(44.dp)
                    .clip(CircleShape)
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
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        HorizontalDivider(color = colorScheme.outlineVariant)

        // Live Caller ID Preview Banner for unsaved 7+ digit numbers typed in the dialpad
        val dialDigitsCount = remember(dialInput) { dialInput.count { it.isDigit() } }
        val showDialCallerIdChip = dialDigitsCount >= 7 && (dialCallerIdMatch != null || isDialCallerIdSearching || matches.isEmpty())
        AnimatedVisibility(
            visible = showDialCallerIdChip,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
            ) + fadeIn(tween(150)),
            exit = shrinkVertically(animationSpec = tween(140)) + fadeOut(tween(120))
        ) {
            val isSpam = dialCallerIdMatch?.isSpam == true
            val hasName = dialCallerIdMatch?.hasIdentifiedName == true
            val chipBg = when {
                isSpam -> extendedColors.emergencyContainer
                hasName -> colorScheme.primaryContainer
                else -> colorScheme.surfaceVariant
            }
            val chipFg = when {
                isSpam -> extendedColors.emergency
                hasName -> colorScheme.onPrimaryContainer
                else -> colorScheme.onSurfaceVariant
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isDialCallerIdSearching) { onLookupDialCallerId(dialInput) }
                    .testTag("dialpad_caller_id_banner"),
                shape = RoundedCornerShape(14.dp),
                color = chipBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isDialCallerIdSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                isSpam -> Icons.Filled.ReportProblem
                                hasName -> Icons.Filled.VerifiedUser
                                else -> Icons.Filled.PersonSearch
                            },
                            contentDescription = null,
                            tint = chipFg,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = when {
                            isDialCallerIdSearching -> "Checking MengiCall Caller ID..."
                            hasName -> buildString {
                                append(dialCallerIdMatch?.displayName)
                                if (!dialCallerIdMatch?.carrierOrRegion.isNullOrBlank()) {
                                    append(" • ")
                                    append(dialCallerIdMatch?.carrierOrRegion)
                                }
                            }
                            !dialCallerIdMatch?.carrierOrRegion.isNullOrBlank() ->
                                "${dialCallerIdMatch?.carrierOrRegion} • Tap to check Caller ID"
                            else -> "Tap to check Caller ID"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = chipFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Action Pills when digits are entered (smooth spring reveal)
        AnimatedVisibility(
            visible = dialInput.isNotBlank(),
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
            ) + fadeIn(tween(160)),
            exit = shrinkVertically(animationSpec = tween(150)) + fadeOut(tween(130))
        ) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                FilledTonalButton(
                    onClick = { onSaveNumberAsContact(dialInput) },
                    shape = RoundedCornerShape(20.dp),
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
                    modifier = Modifier.testTag("dialpad_message_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = stringResource(R.string.cd_message_contact),
                        tint = extendedColors.messageIconBlue,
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
                            targetValue = if (isKeyPressed) 0.89f else 1f,
                            animationSpec = MengiMotion.snappySpring(),
                            label = "dial_key_scale_${key.digit}"
                        )
                        val keyTiltX by animateFloatAsState(
                            targetValue = if (isKeyPressed) 10f else 0f,
                            animationSpec = MengiMotion.snappySpring(),
                            label = "dial_key_tilt_${key.digit}"
                        )
                        val keySurfaceColor by animateColorAsState(
                            targetValue = if (isKeyPressed) colorScheme.primaryContainer else colorScheme.surface,
                            animationSpec = tween(durationMillis = 120),
                            label = "dial_key_color_${key.digit}"
                        )
                        val keyBorderColor by animateColorAsState(
                            targetValue = if (isKeyPressed) colorScheme.primary else extendedColors.cardBorder,
                            animationSpec = tween(durationMillis = 120),
                            label = "dial_key_border_${key.digit}"
                        )

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .graphicsLayer {
                                    scaleX = keyScale
                                    scaleY = keyScale
                                    rotationX = keyTiltX
                                    cameraDistance = 12f * density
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
                            border = BorderStroke(if (isKeyPressed) 1.3.dp else 0.9.dp, keyBorderColor)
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
                enter = fadeIn(tween(160)) + scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                ) + expandHorizontally(),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.72f) + shrinkHorizontally()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .nextGenPressScale(pressedScale = 0.90f) { onCallWithSimSlot(0) }
                            .testTag("dialpad_call_line1_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        SimCallIconWithBadge(
                            simNumber = 1,
                            iconTint = extendedColors.incomingAccent,
                            badgeTextColor = extendedColors.incomingAccent,
                            size = 26.dp,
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
                shadowElevation = 6.dp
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
                enter = fadeIn(tween(160)) + scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                ) + expandHorizontally(),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.72f) + shrinkHorizontally()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(24.dp))
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .nextGenPressScale(pressedScale = 0.90f) { onCallWithSimSlot(1) }
                            .testTag("dialpad_call_line2_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        SimCallIconWithBadge(
                            simNumber = 2,
                            iconTint = colorScheme.primary,
                            badgeTextColor = colorScheme.primary,
                            size = 26.dp,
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
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, colorScheme.outline)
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
            val callBtnColor = if (resolvedSimSlot == 1) colorScheme.primary else extendedColors.incomingAccent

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
