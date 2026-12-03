package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallDirection
import com.example.data.WhatsAppPresence
import com.example.ui.CallConversationGroup
import com.example.ui.RecentFilter
import com.example.ui.components.ContactMonogramAvatar
import com.example.ui.components.MengiEmptyState
import com.example.ui.components.MengiMotion
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.SimCallIconWithBadge
import com.example.ui.components.SimCallMiniBadgePill
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.components.mengiRecentCallLogMotion
import com.example.ui.components.nextGenPressScale
import com.example.ui.components.rememberMengiBreathingFloat
import com.example.ui.theme.LocalMengiColors

private enum class RecentContentState {
    NO_PERMISSION,
    EMPTY,
    LIST
}

@Composable
fun RecentScreen(
    conversations: List<CallConversationGroup>,
    whatsAppPresenceMap: Map<String, WhatsAppPresence> = emptyMap(),
    selectedFilter: RecentFilter,
    hasCallLogPermission: Boolean,
    onSelectFilter: (RecentFilter) -> Unit,
    onOpenCallerHistory: (CallConversationGroup) -> Unit,
    onCallBack: (String, String) -> Unit,
    onOpenMessage: (String, String) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenDialpad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val distinctConversations = remember(conversations) {
        conversations.distinctBy { it.normalizedPhone }
    }

    LaunchedEffect(selectedFilter) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val contentState = when {
        !hasCallLogPermission && distinctConversations.isEmpty() -> RecentContentState.NO_PERMISSION
        distinctConversations.isEmpty() -> RecentContentState.EMPTY
        else -> RecentContentState.LIST
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Conversation Filter Row (All / In / Out / Missed / Blocked) with elastic spring pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RecentFilterPill(
                label = "All",
                selected = selectedFilter == RecentFilter.ALL,
                onClick = { onSelectFilter(RecentFilter.ALL) },
                tag = "filter_recent_all"
            )
            RecentFilterPill(
                label = "In",
                selected = selectedFilter == RecentFilter.INCOMING,
                onClick = { onSelectFilter(RecentFilter.INCOMING) },
                tag = "filter_recent_incoming"
            )
            RecentFilterPill(
                label = "Out",
                selected = selectedFilter == RecentFilter.OUTGOING,
                onClick = { onSelectFilter(RecentFilter.OUTGOING) },
                tag = "filter_recent_outgoing"
            )
            RecentFilterPill(
                label = "Missed",
                selected = selectedFilter == RecentFilter.MISSED,
                onClick = { onSelectFilter(RecentFilter.MISSED) },
                tag = "filter_recent_missed"
            )
            RecentFilterPill(
                label = "Blocked",
                selected = selectedFilter == RecentFilter.BLOCKED,
                onClick = { onSelectFilter(RecentFilter.BLOCKED) },
                tag = "filter_recent_blocked"
            )
        }

        AnimatedContent(
            targetState = contentState,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = MengiMotion.spatialSpring()
                )) togetherWith (fadeOut(tween(150)) + scaleOut(
                    targetScale = 0.97f,
                    animationSpec = tween(150)
                ))
            },
            label = "recent_list_state_transition",
            modifier = Modifier.fillMaxSize()
        ) { state ->
            when (state) {
                RecentContentState.NO_PERMISSION -> {
                    MengiEmptyState(
                        icon = Icons.Filled.History,
                        title = "No Call History",
                        subtitle = "",
                        actionLabel = "Allow Access",
                        onAction = onRequestPermissions
                    )
                }

                RecentContentState.EMPTY -> {
                    MengiEmptyState(
                        icon = Icons.Filled.History,
                        title = "No Recents",
                        subtitle = "",
                        actionLabel = "Keypad",
                        onAction = onOpenDialpad
                    )
                }

                RecentContentState.LIST -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        itemsIndexed(
                            items = distinctConversations,
                            key = { _, it -> it.normalizedPhone }
                        ) { index, conversation ->
                            val waPresence = whatsAppPresenceMap[conversation.normalizedPhone] ?: WhatsAppPresence()
                            CallConversationRowCard(
                                conversation = conversation,
                                whatsAppPresence = waPresence,
                                isTopRecent = index == 0,
                                onOpenHistory = { onOpenCallerHistory(conversation) },
                                onCallBack = { onCallBack(conversation.phoneNumber, conversation.displayName) },
                                onOpenMessage = { onOpenMessage(conversation.phoneNumber, conversation.displayName) },
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = tween(220),
                                        placementSpec = MengiMotion.itemPlacementSpring,
                                        fadeOutSpec = tween(180)
                                    )
                                    .mengiRecentCallLogMotion(
                                        listState = listState,
                                        itemKey = conversation.normalizedPhone,
                                        index = index,
                                        waveKey = selectedFilter
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme

    val bgColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else colorScheme.surface,
        animationSpec = tween(220),
        label = "recent_filter_bg_$tag"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else extendedColors.cardBorder,
        animationSpec = tween(220),
        label = "recent_filter_border_$tag"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "recent_filter_text_$tag"
    )
    val selectedScale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = MengiMotion.elasticSpring(),
        label = "recent_filter_scale_$tag"
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = selectedScale
                scaleY = selectedScale
            }
            .clip(RoundedCornerShape(22.dp))
            .nextGenPressScale(pressedScale = 0.92f, onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(22.dp),
        color = bgColor,
        shadowElevation = if (selected) 3.dp else 0.dp,
        border = BorderStroke(
            width = if (selected) 1.1.dp else 0.9.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onPrimary.copy(alpha = 0.9f))
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CallConversationRowCard(
    conversation: CallConversationGroup,
    whatsAppPresence: WhatsAppPresence,
    isTopRecent: Boolean,
    onOpenHistory: () -> Unit,
    onCallBack: () -> Unit,
    onOpenMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val latest = conversation.latestCall
    val latestIsMissed = latest.direction == CallDirection.MISSED
    val latestIsBlocked = latest.direction == CallDirection.BLOCKED
    val directionAccent = when (latest.direction) {
        CallDirection.INCOMING -> extendedColors.incomingAccent
        CallDirection.OUTGOING -> colorScheme.primary
        CallDirection.MISSED -> extendedColors.missedAccent
        CallDirection.BLOCKED -> extendedColors.missedAccent
    }

    NextGenGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("recent_call_card_${conversation.normalizedPhone}"),
        cornerRadius = 24.dp,
        accentColor = if (latestIsBlocked) extendedColors.missedAccent else null,
        onClick = onOpenHistory
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Subtle Kinetic Direction Accent Bar on left edge of every call log card
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(directionAccent.copy(alpha = if (latestIsMissed || latestIsBlocked) 0.95f else 0.65f))
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Avatar with subtle breathing halo on top missed call
            Box(contentAlignment = Alignment.Center) {
                if (latestIsMissed && isTopRecent) {
                    val haloScale = rememberMengiBreathingFloat(
                        minValue = 1.02f,
                        maxValue = 1.15f,
                        durationMillis = 1900,
                        label = "missed_halo_scale"
                    )
                    val haloAlpha = rememberMengiBreathingFloat(
                        minValue = 0.14f,
                        maxValue = 0.42f,
                        durationMillis = 1900,
                        label = "missed_halo_alpha"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = haloScale
                                scaleY = haloScale
                                alpha = haloAlpha
                            }
                            .border(
                                width = 2.dp,
                                color = extendedColors.missedAccent,
                                shape = CircleShape
                            )
                    )
                }
                ContactMonogramAvatar(
                    name = conversation.displayName,
                    colorIndex = conversation.displayName.hashCode(),
                    size = 46.dp,
                    isEmergency = latestIsBlocked
                )
            }

            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Header: Caller Name + Conversation Call Count Badge (only when > 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (latestIsMissed) extendedColors.missedAccent else colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (conversation.totalCount > 1) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (latestIsMissed) extendedColors.missedAccent else colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${conversation.totalCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (latestIsMissed) Color.White else colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Caller ID / Spam / Carrier indicator for unsaved phone numbers
                if (!conversation.isSavedContact && (conversation.callerIdBadge.isNotBlank() || conversation.carrierOrRegion.isNotBlank())) {
                    Spacer(modifier = Modifier.height(3.dp))
                    val idLine = buildString {
                        if (conversation.isSpamCaller) {
                            append("Spam / Scam")
                        } else if (conversation.callerIdBadge.isNotBlank()) {
                            append(conversation.callerIdBadge)
                        }
                        if (conversation.carrierOrRegion.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(conversation.carrierOrRegion)
                        }
                    }
                    val badgeBg = when {
                        conversation.isSpamCaller -> extendedColors.emergencyContainer
                        conversation.callerIdBadge.isNotBlank() -> colorScheme.primaryContainer
                        else -> colorScheme.surfaceVariant
                    }
                    val badgeFg = when {
                        conversation.isSpamCaller -> extendedColors.emergency
                        conversation.callerIdBadge.isNotBlank() -> colorScheme.onPrimaryContainer
                        else -> colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = badgeBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (conversation.isSpamCaller || conversation.callerIdBadge.isNotBlank()) {
                                Icon(
                                    imageVector = if (conversation.isSpamCaller) Icons.Filled.ReportProblem else Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = badgeFg,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = idLine,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Direction Trail + Time/Duration + SIM Badge + WA indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        conversation.recentDirections.forEachIndexed { idx, dir ->
                            val (icon, tint) = when (dir) {
                                CallDirection.INCOMING -> Icons.AutoMirrored.Filled.CallReceived to extendedColors.incomingAccent
                                CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade to colorScheme.primary
                                CallDirection.MISSED -> Icons.AutoMirrored.Filled.CallMissed to extendedColors.missedAccent
                                CallDirection.BLOCKED -> Icons.Filled.Shield to extendedColors.missedAccent
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = dir.name,
                                tint = tint,
                                modifier = Modifier.size(14.dp)
                            )
                            if (idx < conversation.recentDirections.lastIndex) {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(formatRelativeTimestamp(latest.timestamp))
                            if (latest.durationSec > 0L) {
                                append(" • ")
                                append(formatCallDuration(latest.durationSec))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    SimCallMiniBadgePill(simSlot = latest.simSlot ?: 0)
                    if (whatsAppPresence.hasAny) {
                        MiniThreadStatBadge(
                            text = if (whatsAppPresence.hasWhatsAppBusiness && !whatsAppPresence.hasWhatsApp) "WA Biz" else "WA",
                            bgColor = if (extendedColors.isDark) Color(0xFF1A2E23) else Color(0xFFDCECE3),
                            textColor = if (extendedColors.isDark) Color(0xFF9AC9AD) else Color(0xFF285C3F)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .nextGenPressScale(pressedScale = 0.86f, onClick = onOpenMessage)
                    .testTag("recent_message_btn_${conversation.normalizedPhone}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = stringResource(R.string.cd_message_contact),
                        tint = extendedColors.messageIconBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (whatsAppPresence.hasAny) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(extendedColors.incomingAccent)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Clean Icon-Only Call Action with Mini SIM Number (1 or 2) — elastic spring tap
            val resolvedSimSlot = latest.simSlot ?: 0
            val simNum = if (resolvedSimSlot == 1) 2 else 1
            val callIconColor = if (resolvedSimSlot == 1) colorScheme.primary else extendedColors.incomingAccent
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .nextGenPressScale(pressedScale = 0.84f, onClick = onCallBack)
                    .testTag("recent_call_btn_${conversation.normalizedPhone}"),
                contentAlignment = Alignment.Center
            ) {
                SimCallIconWithBadge(
                    simNumber = simNum,
                    iconTint = callIconColor,
                    badgeTextColor = callIconColor,
                    size = 26.dp,
                    contentDescription = "${stringResource(R.string.cd_call_contact)} (Line $simNum)"
                )
            }
        }
    }
}

@Composable
private fun MiniThreadStatBadge(
    text: String,
    bgColor: Color,
    textColor: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}
