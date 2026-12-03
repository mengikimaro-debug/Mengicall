package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.PhoneNumberIntel
import com.example.data.BlockedNumberItem
import com.example.data.CallDirection
import com.example.data.CallLogItem
import com.example.data.CallerIdCategory
import com.example.data.CallerIdMatch
import com.example.data.ContactItem
import com.example.data.SimLineInfo
import com.example.data.WhatsAppPresence
import com.example.ui.screens.CallerDetailTarget
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ConversationLogFilter {
    ALL,
    INCOMING,
    OUTGOING,
    MISSED,
    BLOCKED
}

/**
 * Floating Pop-up Dialog for a Dial / Call Conversation.
 * Displays EVERY individual call log for the number front-and-center with filters,
 * exact dates/times, durations, per-log callback/delete, Dual-SIM Line 1 & Line 2 quick buttons,
 * and 100% solid Off-White (Light Mode) / Obsidian (Dark Mode) styling.
 */
@Composable
fun CallConversationPopupDialog(
    target: CallerDetailTarget,
    matchedContact: ContactItem?,
    callHistory: List<CallLogItem>,
    blockedEntry: BlockedNumberItem?,
    simLines: List<SimLineInfo>,
    whatsAppPresence: WhatsAppPresence = WhatsAppPresence(),
    callerIdMatch: CallerIdMatch? = null,
    isLookingUpCallerId: Boolean = false,
    onLookupCallerId: (String) -> Unit = {},
    onIdentifyCaller: (phone: String, name: String, category: CallerIdCategory, markAsSpam: Boolean) -> Unit = { _, _, _, _ -> },
    onCallNumber: (phone: String, name: String, explicitSimSlot: Int?) -> Unit,
    onOpenMessage: (phone: String, name: String) -> Unit,
    onOpenWhatsApp: (phone: String, useBusiness: Boolean) -> Unit = { _, _ -> },
    onEditOrSaveContact: (existing: ContactItem?, prefilledPhone: String) -> Unit,
    onToggleFavorite: (ContactItem) -> Unit,
    onDeleteContact: (ContactItem) -> Unit,
    onBlockNumber: (String) -> Unit,
    onUnblockNumber: (String) -> Unit,
    onDeleteSingleCall: (CallLogItem) -> Unit,
    onClearAllCallerHistory: (numbers: List<String>, displayName: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme

    val displayName = matchedContact?.name?.ifBlank { target.displayName }
        ?: callerIdMatch?.takeIf { it.hasIdentifiedName }?.displayName
        ?: target.displayName.ifBlank { target.primaryPhone }
    val primaryPhone = matchedContact?.phoneNumber?.ifBlank { target.primaryPhone }
        ?: target.primaryPhone
    val allNumbers = remember(primaryPhone, matchedContact?.extraPhoneNumbers) {
        (listOf(primaryPhone) + matchedContact?.extraPhoneNumbers.orEmpty())
            .filter { it.isNotBlank() }
            .distinct()
    }
    val line1 = simLines.getOrNull(0) ?: SimLineInfo(0, "Line 1", "SIM 1")
    val line2 = simLines.getOrNull(1) ?: SimLineInfo(1, "Line 2", "SIM 2")

    var selectedFilter by remember { mutableStateOf(ConversationLogFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showProfilePopup by remember { mutableStateOf(false) }
    var showWhatsAppChooser by remember { mutableStateOf(false) }
    var showIdentifyDialog by remember { mutableStateOf(false) }
    var tagNameInput by remember(primaryPhone, callerIdMatch?.displayName) {
        mutableStateOf(callerIdMatch?.takeIf { it.hasIdentifiedName }?.displayName.orEmpty())
    }
    var tagCategory by remember(primaryPhone, callerIdMatch?.category) {
        mutableStateOf(callerIdMatch?.category ?: CallerIdCategory.PERSONAL)
    }
    val carrierSummary = remember(primaryPhone, callerIdMatch?.carrierOrRegion) {
        callerIdMatch?.carrierOrRegion?.ifBlank { null }
            ?: PhoneNumberIntel.resolve(primaryPhone)?.formattedSummary.orEmpty()
    }

    val sortedHistory = remember(callHistory) {
        callHistory.sortedByDescending { it.timestamp }
    }
    val incomingCount = remember(sortedHistory) { sortedHistory.count { it.direction == CallDirection.INCOMING } }
    val outgoingCount = remember(sortedHistory) { sortedHistory.count { it.direction == CallDirection.OUTGOING } }
    val missedCount = remember(sortedHistory) { sortedHistory.count { it.direction == CallDirection.MISSED } }
    val blockedCount = remember(sortedHistory) { sortedHistory.count { it.direction == CallDirection.BLOCKED } }

    val visibleLogs = remember(sortedHistory, selectedFilter) {
        when (selectedFilter) {
            ConversationLogFilter.ALL -> sortedHistory
            ConversationLogFilter.INCOMING -> sortedHistory.filter { it.direction == CallDirection.INCOMING }
            ConversationLogFilter.OUTGOING -> sortedHistory.filter { it.direction == CallDirection.OUTGOING }
            ConversationLogFilter.MISSED -> sortedHistory.filter { it.direction == CallDirection.MISSED }
            ConversationLogFilter.BLOCKED -> sortedHistory.filter { it.direction == CallDirection.BLOCKED }
        }
    }

    fun copyPhone(number: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", number))
        onShowMessage("Copied $number")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .fillMaxHeight(0.84f)
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .mengiPopupHeroReveal()
                .testTag("call_conversation_popup_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 16.dp,
            border = BorderStroke(0.75.dp, colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // 1. Compact Pop-up Header (Tappable Avatar/Name -> Profile Pop-up + Profile Button + Close)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showProfilePopup = true }
                            .testTag("conversation_popup_avatar_profile_btn")
                    ) {
                        ContactMonogramAvatar(
                            name = displayName,
                            colorIndex = matchedContact?.avatarColorIndex ?: displayName.hashCode(),
                            size = 48.dp,
                            isEmergency = matchedContact?.isEmergency == true || blockedEntry != null
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showProfilePopup = true }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { copyPhone(primaryPhone) }
                        ) {
                            Text(
                                text = primaryPhone,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy number",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showProfilePopup = true }
                            .testTag("conversation_popup_view_profile_btn"),
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "View Profile",
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Profile",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant)
                            .clickable(onClick = onDismiss)
                            .testTag("conversation_popup_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Conversation Pop-up",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Caller ID Intelligence Banner for Unsaved Numbers (Lookup + Identify / Tag)
                if (matchedContact == null && primaryPhone.isNotBlank()) {
                    val isSpam = callerIdMatch?.isSpam == true
                    val hasIdName = callerIdMatch?.hasIdentifiedName == true
                    val bannerBg = when {
                        isSpam -> extendedColors.emergencyContainer
                        hasIdName -> colorScheme.primaryContainer.copy(alpha = 0.72f)
                        else -> colorScheme.surfaceVariant
                    }
                    val bannerAccent = when {
                        isSpam -> extendedColors.emergency
                        hasIdName -> colorScheme.onPrimaryContainer
                        else -> colorScheme.primary
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conversation_popup_caller_id_banner"),
                        shape = RoundedCornerShape(16.dp),
                        color = bannerBg,
                        border = BorderStroke(
                            0.9.dp,
                            if (isSpam) extendedColors.emergency.copy(alpha = 0.45f) else colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isSpam -> Icons.Filled.ReportProblem
                                    hasIdName -> Icons.Filled.VerifiedUser
                                    else -> Icons.Filled.PersonSearch
                                },
                                contentDescription = null,
                                tint = bannerAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isSpam -> "Spam / Scam • ${callerIdMatch?.displayName}"
                                        hasIdName -> "${callerIdMatch?.source?.badgeLabel} • ${callerIdMatch?.category?.label}"
                                        else -> "Unsaved Number"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSpam) extendedColors.emergency else colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = carrierSummary.ifBlank { "Tap Check ID to search MengiCall Directory" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isLookingUpCallerId) { onLookupCallerId(primaryPhone) }
                                    .testTag("conversation_popup_check_id_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isLookingUpCallerId) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.8.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.PersonSearch,
                                            contentDescription = null,
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isLookingUpCallerId) "..." else "Check",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showIdentifyDialog = true }
                                    .testTag("conversation_popup_tag_name_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = colorScheme.primary
                            ) {
                                Text(
                                    text = if (hasIdName) "Edit" else "Tag",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // 2. Quick Compact Action Row: Icon-only Line 1 & Line 2 + SMS, WhatsApp, Save/Edit, Block
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .nextGenPressScale(pressedScale = 0.85f) {
                                onDismiss()
                                onCallNumber(primaryPhone, displayName, 0)
                            }
                            .testTag("conversation_popup_line1_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        SimCallIconWithBadge(
                            simNumber = 1,
                            iconTint = extendedColors.incomingAccent,
                            badgeTextColor = extendedColors.incomingAccent,
                            size = 27.dp,
                            contentDescription = "Call on ${line1.label}"
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .nextGenPressScale(pressedScale = 0.85f) {
                                onDismiss()
                                onCallNumber(primaryPhone, displayName, 1)
                            }
                            .testTag("conversation_popup_line2_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        SimCallIconWithBadge(
                            simNumber = 2,
                            iconTint = colorScheme.primary,
                            badgeTextColor = colorScheme.primary,
                            size = 27.dp,
                            contentDescription = "Call on ${line2.label}"
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant)
                            .nextGenPressScale(pressedScale = 0.86f) {
                                onDismiss()
                                onOpenMessage(primaryPhone, displayName)
                            }
                            .testTag("conversation_popup_sms_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = "Message",
                            tint = extendedColors.messageIconBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    if (whatsAppPresence.hasAny) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (whatsAppPresence.hasWhatsApp) Color(0xFF357350)
                                    else Color(0xFF3B6D78)
                                )
                                .nextGenPressScale(pressedScale = 0.86f) {
                                    when {
                                        whatsAppPresence.hasWhatsApp && whatsAppPresence.hasWhatsAppBusiness -> {
                                            showWhatsAppChooser = true
                                        }
                                        whatsAppPresence.hasWhatsApp -> {
                                            onDismiss()
                                            onOpenWhatsApp(primaryPhone, false)
                                        }
                                        else -> {
                                            onDismiss()
                                            onOpenWhatsApp(primaryPhone, true)
                                        }
                                    }
                                }
                                .testTag("conversation_popup_whatsapp_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (whatsAppPresence.hasWhatsApp) Icons.AutoMirrored.Filled.Chat else Icons.Filled.BusinessCenter,
                                contentDescription = if (whatsAppPresence.hasWhatsApp) "WhatsApp" else "WhatsApp Business",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (matchedContact == null) colorScheme.primaryContainer
                                else colorScheme.surfaceVariant
                            )
                            .nextGenPressScale(pressedScale = 0.86f) {
                                onEditOrSaveContact(matchedContact, primaryPhone)
                            }
                            .testTag("conversation_popup_save_edit_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (matchedContact != null) Icons.Filled.Edit else Icons.Filled.PersonAdd,
                            contentDescription = if (matchedContact != null) "Edit Contact" else "Add Contact",
                            tint = if (matchedContact == null) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (blockedEntry != null) extendedColors.emergency
                                else extendedColors.emergencyContainer
                            )
                            .nextGenPressScale(pressedScale = 0.86f) {
                                if (blockedEntry != null) {
                                    onUnblockNumber(blockedEntry.phoneHash)
                                } else {
                                    onBlockNumber(primaryPhone)
                                }
                            }
                            .testTag("conversation_popup_block_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (blockedEntry != null) Icons.Filled.CheckCircle else Icons.Filled.Block,
                            contentDescription = if (blockedEntry != null) "Unblock Number" else "Block Number",
                            tint = if (blockedEntry != null) Color.White else extendedColors.emergency,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colorScheme.outline)
                Spacer(modifier = Modifier.height(10.dp))

                // 3. Call Logs Header + Clear All Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Call Logs (${sortedHistory.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                    }

                    if (sortedHistory.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showClearConfirm = true }
                                .testTag("conversation_popup_clear_all_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = extendedColors.emergencyContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    tint = extendedColors.emergency,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Clear All",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = extendedColors.emergency
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 4. Filter Pills Inside Conversation Pop-up (All / In / Out / Missed / Blocked)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConversationLogFilterChip(
                        label = "All (${sortedHistory.size})",
                        selected = selectedFilter == ConversationLogFilter.ALL,
                        onClick = { selectedFilter = ConversationLogFilter.ALL }
                    )
                    ConversationLogFilterChip(
                        label = "In ($incomingCount)",
                        selected = selectedFilter == ConversationLogFilter.INCOMING,
                        onClick = { selectedFilter = ConversationLogFilter.INCOMING }
                    )
                    ConversationLogFilterChip(
                        label = "Out ($outgoingCount)",
                        selected = selectedFilter == ConversationLogFilter.OUTGOING,
                        onClick = { selectedFilter = ConversationLogFilter.OUTGOING }
                    )
                    ConversationLogFilterChip(
                        label = "Missed ($missedCount)",
                        selected = selectedFilter == ConversationLogFilter.MISSED,
                        onClick = { selectedFilter = ConversationLogFilter.MISSED }
                    )
                    if (blockedCount > 0) {
                        ConversationLogFilterChip(
                            label = "Blocked ($blockedCount)",
                            selected = selectedFilter == ConversationLogFilter.BLOCKED,
                            onClick = { selectedFilter = ConversationLogFilter.BLOCKED }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 5. Complete Chronological List of EVERY Individual Call Log
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = colorScheme.background,
                    border = BorderStroke(1.dp, colorScheme.outline)
                ) {
                    if (visibleLogs.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No call logs",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val popupLogsListState = rememberLazyListState()
                        LazyColumn(
                            state = popupLogsListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("conversation_popup_logs_list"),
                            contentPadding = PaddingValues(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = visibleLogs,
                                key = { _, it -> "pop_log_${it.id}_${it.timestamp}_${it.direction}" }
                            ) { index, log ->
                                val itemKey = "pop_log_${log.id}_${log.timestamp}_${log.direction}"
                                ConversationSingleCallLogCard(
                                    log = log,
                                    onCallBack = {
                                        onDismiss()
                                        onCallNumber(log.phoneNumber, displayName, null)
                                    },
                                    onDelete = { onDeleteSingleCall(log) },
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = tween(200),
                                            placementSpec = MengiMotion.itemPlacementSpring,
                                            fadeOutSpec = tween(170)
                                        )
                                        .mengiRecentCallLogMotion(
                                            listState = popupLogsListState,
                                            itemKey = itemKey,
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

    if (showProfilePopup) {
        CallerProfilePopupDialog(
            displayName = displayName,
            primaryPhone = primaryPhone,
            matchedContact = matchedContact,
            callHistory = sortedHistory,
            blockedEntry = blockedEntry,
            simLines = simLines,
            whatsAppPresence = whatsAppPresence,
            onCallNumber = { phone, name, slot ->
                showProfilePopup = false
                onDismiss()
                onCallNumber(phone, name, slot)
            },
            onOpenMessage = { phone, name ->
                showProfilePopup = false
                onDismiss()
                onOpenMessage(phone, name)
            },
            onOpenWhatsApp = { phone, useBusiness ->
                showProfilePopup = false
                onDismiss()
                onOpenWhatsApp(phone, useBusiness)
            },
            onEditOrSaveContact = { existing, prefilled ->
                onEditOrSaveContact(existing, prefilled)
            },
            onToggleFavorite = onToggleFavorite,
            onDeleteContact = onDeleteContact,
            onBlockNumber = onBlockNumber,
            onUnblockNumber = onUnblockNumber,
            onShowMessage = onShowMessage,
            onDismiss = { showProfilePopup = false }
        )
    }

    if (showWhatsAppChooser) {
        AlertDialog(
            onDismissRequest = { showWhatsAppChooser = false },
            containerColor = colorScheme.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Choose WhatsApp App") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Send a WhatsApp message to $displayName:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showWhatsAppChooser = false
                            onDismiss()
                            onOpenWhatsApp(primaryPhone, false)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF357350),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("chooser_whatsapp_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("WhatsApp", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            showWhatsAppChooser = false
                            onDismiss()
                            onOpenWhatsApp(primaryPhone, true)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF3B6D78),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("chooser_whatsapp_business_btn")
                    ) {
                        Icon(Icons.Filled.BusinessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("WhatsApp Business", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                Button(
                    onClick = { showWhatsAppChooser = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.surfaceVariant,
                        contentColor = colorScheme.onSurface
                    )
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colorScheme.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Clear All Call Logs?") },
            text = { Text("Delete all ${sortedHistory.size} call log(s) for $displayName?") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAllCallerHistory(allNumbers, displayName)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extendedColors.emergency,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                Button(
                    onClick = { showClearConfirm = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.surfaceVariant,
                        contentColor = colorScheme.onSurface
                    )
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showIdentifyDialog) {
        AlertDialog(
            onDismissRequest = { showIdentifyDialog = false },
            containerColor = colorScheme.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Identify Unsaved Caller",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = buildString {
                            append(primaryPhone)
                            if (carrierSummary.isNotBlank()) append(" • $carrierSummary")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tagNameInput,
                        onValueChange = { tagNameInput = it.take(64) },
                        label = { Text("Caller Name") },
                        placeholder = { Text("e.g. Juma Delivery, Vodacom Agent") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = mengiSolidTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("identify_caller_name_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CallerIdCategory.entries.forEach { cat ->
                            val selected = tagCategory == cat
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { tagCategory = cat },
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    selected && cat == CallerIdCategory.SPAM -> extendedColors.emergency
                                    selected -> colorScheme.primary
                                    else -> colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = tagNameInput.trim()
                        if (trimmed.length >= 2) {
                            showIdentifyDialog = false
                            onIdentifyCaller(
                                primaryPhone,
                                trimmed,
                                tagCategory,
                                tagCategory == CallerIdCategory.SPAM
                            )
                        }
                    },
                    enabled = tagNameInput.trim().length >= 2,
                    modifier = Modifier.testTag("identify_caller_save_btn")
                ) {
                    Text("Save Caller ID")
                }
            },
            dismissButton = {
                Button(
                    onClick = { showIdentifyDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.surfaceVariant,
                        contentColor = colorScheme.onSurface
                    )
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ConversationSingleCallLogCard(
    log: CallLogItem,
    onCallBack: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val (dirIcon, dirColor, dirLabel) = when (log.direction) {
        CallDirection.INCOMING -> Triple(
            Icons.AutoMirrored.Filled.CallReceived,
            extendedColors.incomingAccent,
            "Incoming"
        )
        CallDirection.OUTGOING -> Triple(
            Icons.AutoMirrored.Filled.CallMade,
            colorScheme.primary,
            "Outgoing"
        )
        CallDirection.MISSED -> Triple(
            Icons.AutoMirrored.Filled.CallMissed,
            extendedColors.missedAccent,
            "Missed"
        )
        CallDirection.BLOCKED -> Triple(
            Icons.Filled.Shield,
            extendedColors.missedAccent,
            "Blocked"
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("conversation_log_row_${log.id}"),
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(dirColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = dirIcon,
                    contentDescription = dirLabel,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            val resolvedLogSimSlot = log.simSlot ?: 0
            val logSimNumber = if (resolvedLogSimSlot == 1) 2 else 1
            val logCallBtnColor = if (resolvedLogSimSlot == 1) colorScheme.primary else extendedColors.incomingAccent

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = dirLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (log.direction == CallDirection.MISSED || log.direction == CallDirection.BLOCKED) {
                            dirColor
                        } else {
                            colorScheme.onSurface
                        }
                    )
                    SimCallMiniBadgePill(simSlot = resolvedLogSimSlot)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatConversationLogDateTime(log.timestamp)} • ${formatRelativeTimestamp(log.timestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (log.durationSec > 0L) formatCallDuration(log.durationSec) else "No answer",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = log.phoneNumber,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCallBack)
                    .testTag("conversation_log_call_${log.id}"),
                contentAlignment = Alignment.Center
            ) {
                SimCallIconWithBadge(
                    simNumber = logSimNumber,
                    iconTint = logCallBtnColor,
                    badgeTextColor = logCallBtnColor,
                    size = 24.dp,
                    contentDescription = "Call back on Line $logSimNumber"
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(extendedColors.emergencyContainer)
                    .clickable(onClick = onDelete)
                    .testTag("conversation_log_delete_${log.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete call log",
                    tint = extendedColors.emergency,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun ConversationLogFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val bgColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else colorScheme.surfaceVariant,
        animationSpec = tween(200),
        label = "conv_chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else colorScheme.outline,
        animationSpec = tween(200),
        label = "conv_chip_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
        animationSpec = tween(180),
        label = "conv_chip_text"
    )
    val chipScale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = MengiMotion.elasticSpring(),
        label = "conv_chip_scale"
    )
    Surface(
        modifier = Modifier
            .graphicsLayer {
                scaleX = chipScale
                scaleY = chipScale
            }
            .clip(RoundedCornerShape(14.dp))
            .nextGenPressScale(pressedScale = 0.92f, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

private fun formatConversationLogDateTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
