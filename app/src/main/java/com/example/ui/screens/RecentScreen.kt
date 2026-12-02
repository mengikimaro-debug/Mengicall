package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.SimCallIconWithBadge
import com.example.ui.components.SimCallMiniBadgePill
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.LocalMengiColors

@Composable
fun RecentScreen(
    conversations: List<CallConversationGroup>,
    savedNormalizedPhones: Set<String>,
    whatsAppPresenceMap: Map<String, WhatsAppPresence> = emptyMap(),
    selectedFilter: RecentFilter,
    hasCallLogPermission: Boolean,
    onSelectFilter: (RecentFilter) -> Unit,
    onOpenCallerHistory: (CallConversationGroup) -> Unit,
    onCallBack: (String, String) -> Unit,
    onOpenMessage: (String, String) -> Unit,
    onSaveNumber: (String) -> Unit,
    onDeleteConversation: (CallConversationGroup) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenDialpad: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Conversation Filter Row (All / In / Out / Missed / Blocked)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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

        if (!hasCallLogPermission && conversations.isEmpty()) {
            MengiEmptyState(
                icon = Icons.Filled.History,
                title = "No Call History",
                subtitle = "",
                actionLabel = "Allow Access",
                onAction = onRequestPermissions
            )
        } else if (conversations.isEmpty()) {
            MengiEmptyState(
                icon = Icons.Filled.History,
                title = "No Recents",
                subtitle = "",
                actionLabel = "Keypad",
                onAction = onOpenDialpad
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = conversations.distinctBy { it.normalizedPhone },
                    key = { it.normalizedPhone }
                ) { conversation ->
                    val isSaved = savedNormalizedPhones.contains(conversation.normalizedPhone)
                    val waPresence = whatsAppPresenceMap[conversation.normalizedPhone] ?: WhatsAppPresence()
                    CallConversationRowCard(
                        conversation = conversation,
                        isSaved = isSaved,
                        whatsAppPresence = waPresence,
                        onOpenHistory = { onOpenCallerHistory(conversation) },
                        onCallBack = { onCallBack(conversation.phoneNumber, conversation.displayName) },
                        onOpenMessage = { onOpenMessage(conversation.phoneNumber, conversation.displayName) },
                        onSaveNumber = { onSaveNumber(conversation.phoneNumber) },
                        onDeleteConversation = { onDeleteConversation(conversation) }
                    )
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
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(22.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 0.9.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extendedColors.cardBorder
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CallConversationRowCard(
    conversation: CallConversationGroup,
    isSaved: Boolean,
    whatsAppPresence: WhatsAppPresence,
    onOpenHistory: () -> Unit,
    onCallBack: () -> Unit,
    onOpenMessage: () -> Unit,
    onSaveNumber: () -> Unit,
    onDeleteConversation: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val latest = conversation.latestCall
    val latestIsMissed = latest.direction == CallDirection.MISSED
    val latestIsBlocked = latest.direction == CallDirection.BLOCKED

    NextGenGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_call_card_${conversation.normalizedPhone}"),
        cornerRadius = 24.dp,
        accentColor = if (latestIsBlocked) extendedColors.missedAccent else null,
        onClick = onOpenHistory
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactMonogramAvatar(
                name = conversation.displayName,
                colorIndex = conversation.displayName.hashCode(),
                size = 46.dp,
                isEmergency = latestIsBlocked
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Header: Caller Name + Conversation Call Count Badge (only when > 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (latestIsMissed) extendedColors.missedAccent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (conversation.totalCount > 1) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (latestIsMissed) extendedColors.missedAccent else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${conversation.totalCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (latestIsMissed) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                                CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade to MaterialTheme.colorScheme.primary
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            if (!isSaved) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(onClick = onSaveNumber)
                        .testTag("recent_save_number_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = stringResource(R.string.cd_save_contact),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clickable(onClick = onOpenMessage)
                    .testTag("recent_message_btn_${conversation.normalizedPhone}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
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

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onDeleteConversation)
                    .testTag("recent_delete_call_btn_${conversation.normalizedPhone}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete call conversation",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Clean Icon-Only Call Action with Mini SIM Number (1 or 2) — no colored background
            val resolvedSimSlot = latest.simSlot ?: 0
            val simNum = if (resolvedSimSlot == 1) 2 else 1
            val callIconColor = if (resolvedSimSlot == 1) MaterialTheme.colorScheme.primary else extendedColors.incomingAccent
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCallBack),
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
