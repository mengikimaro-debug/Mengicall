package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BlockedNumberItem
import com.example.data.CallDirection
import com.example.data.CallLogItem
import com.example.data.CallRecordingItem
import com.example.data.ContactItem
import com.example.data.SimLineInfo
import com.example.ui.components.ContactMonogramAvatar
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.SimCallIconWithBadge
import com.example.ui.components.SimCallMiniBadgePill
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CallerDetailTarget(
    val displayName: String,
    val primaryPhone: String
)

/**
 * Standard Android Phone Contact & Call History Detail Sheet.
 * Shows full contact info, extra numbers, all quick actions (Call, Line 1/2, Message,
 * Edit/Save, Copy, Share, Favorite, Block/Unblock, Delete Contact), matching recordings,
 * and the complete chronological Call History list with individual & bulk delete.
 */
@Composable
fun CallerHistoryDetailSheetContent(
    target: CallerDetailTarget,
    matchedContact: ContactItem?,
    callHistory: List<CallLogItem>,
    matchedRecordings: List<CallRecordingItem>,
    playingRecordingId: Long?,
    blockedEntry: BlockedNumberItem?,
    simLines: List<SimLineInfo>,
    onCallNumber: (phone: String, name: String, explicitSimSlot: Int?) -> Unit,
    onOpenMessage: (phone: String, name: String) -> Unit,
    onEditOrSaveContact: (existing: ContactItem?, prefilledPhone: String) -> Unit,
    onToggleFavorite: (ContactItem) -> Unit,
    onDeleteContact: (ContactItem) -> Unit,
    onBlockNumber: (String) -> Unit,
    onUnblockNumber: (String) -> Unit,
    onDeleteSingleCall: (CallLogItem) -> Unit,
    onClearAllCallerHistory: (numbers: List<String>, displayName: String) -> Unit,
    onTogglePlayRecording: (CallRecordingItem) -> Unit,
    onDeleteRecording: (CallRecordingItem) -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val extendedColors = LocalMengiColors.current

    val displayName = matchedContact?.name?.ifBlank { target.displayName } ?: target.displayName.ifBlank { target.primaryPhone }
    val primaryPhone = matchedContact?.phoneNumber?.ifBlank { target.primaryPhone } ?: target.primaryPhone
    val extraPhones = matchedContact?.extraPhoneNumbers.orEmpty()
    val allNumbers = remember(primaryPhone, extraPhones) {
        (listOf(primaryPhone) + extraPhones).filter { it.isNotBlank() }.distinct()
    }
    val line1 = simLines.getOrNull(0) ?: SimLineInfo(0, "Line 1", "SIM 1")
    val line2 = simLines.getOrNull(1) ?: SimLineInfo(1, "Line 2", "SIM 2")

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteContactDialog by remember { mutableStateOf(false) }

    val incomingCount = remember(callHistory) { callHistory.count { it.direction == CallDirection.INCOMING } }
    val outgoingCount = remember(callHistory) { callHistory.count { it.direction == CallDirection.OUTGOING } }
    val missedCount = remember(callHistory) { callHistory.count { it.direction == CallDirection.MISSED } }
    val totalDurationSec = remember(callHistory) { callHistory.sumOf { it.durationSec } }

    fun copyToClipboard(number: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", number))
        onShowMessage("Copied $number")
    }

    fun shareContactInfo() {
        val text = buildString {
            append(displayName)
            append("\n")
            append(primaryPhone)
            if (extraPhones.isNotEmpty()) {
                append("\nOther numbers: ")
                append(extraPhones.joinToString(", "))
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, displayName)
            putExtra(Intent.EXTRA_TEXT, text)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Contact").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 650.dp)
            .navigationBarsPadding()
            .testTag("caller_history_detail_sheet"),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Caller / Contact Profile Header
        item(key = "header_profile") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ContactMonogramAvatar(
                    name = displayName,
                    colorIndex = matchedContact?.avatarColorIndex ?: displayName.hashCode(),
                    size = 64.dp,
                    isEmergency = matchedContact?.isEmergency == true || blockedEntry != null
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { copyToClipboard(primaryPhone) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = primaryPhone,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy phone number",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }

                val hasStatusBadge = matchedContact?.isEmergency == true ||
                    matchedContact?.isFavorite == true ||
                    blockedEntry != null
                if (hasStatusBadge) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (matchedContact?.isEmergency == true) {
                            StatusChip(
                                text = "SOS",
                                bgColor = extendedColors.emergencyContainer,
                                fgColor = extendedColors.emergency
                            )
                        }
                        if (matchedContact?.isFavorite == true) {
                            StatusChip(
                                text = "Favorite",
                                bgColor = extendedColors.favoriteContainer,
                                fgColor = extendedColors.favorite
                            )
                        }
                        if (blockedEntry != null) {
                            StatusChip(
                                text = "Blocked",
                                bgColor = extendedColors.emergencyContainer,
                                fgColor = extendedColors.emergency
                            )
                        }
                    }
                }

                if (!matchedContact?.note.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = matchedContact!!.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Primary Action Buttons (Message, Edit/Save, Share) — Dual-SIM Line 1 & Line 2 directly below
        item(key = "primary_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DetailActionTile(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    label = "Message",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = extendedColors.messageIconBlue,
                    testTag = "detail_action_message",
                    onClick = {
                        onClose()
                        onOpenMessage(primaryPhone, displayName)
                    }
                )
                DetailActionTile(
                    icon = if (matchedContact != null) Icons.Filled.Edit else Icons.Filled.PersonAdd,
                    label = if (matchedContact != null) "Edit" else "Save",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    testTag = "detail_action_edit_save",
                    onClick = {
                        onClose()
                        onEditOrSaveContact(matchedContact, primaryPhone)
                    }
                )
                DetailActionTile(
                    icon = Icons.Filled.Share,
                    label = "Share",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    testTag = "detail_action_share",
                    onClick = { shareContactInfo() }
                )
            }
        }

        // 3. Direct Dual-SIM Icon-Only Quick Call Actions (Line 1 & Line 2 — no colored background)
        item(key = "dual_sim_quick") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onCallNumber(primaryPhone, displayName, 0) }
                        .testTag("detail_call_line1_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    SimCallIconWithBadge(
                        simNumber = 1,
                        iconTint = extendedColors.incomingAccent,
                        badgeTextColor = extendedColors.incomingAccent,
                        size = 30.dp,
                        contentDescription = "Call on ${line1.label}"
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onCallNumber(primaryPhone, displayName, 1) }
                        .testTag("detail_call_line2_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    SimCallIconWithBadge(
                        simNumber = 2,
                        iconTint = MaterialTheme.colorScheme.primary,
                        badgeTextColor = MaterialTheme.colorScheme.primary,
                        size = 30.dp,
                        contentDescription = "Call on ${line2.label}"
                    )
                }
            }
        }

        // 4. Secondary Utility Actions (Favorite, Copy, Block/Unblock, Delete Contact)
        item(key = "utility_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (matchedContact != null) {
                    UtilityChipButton(
                        icon = if (matchedContact.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        label = if (matchedContact.isFavorite) "Starred" else "Favorite",
                        tint = if (matchedContact.isFavorite) extendedColors.favorite else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_favorite_btn"),
                        onClick = { onToggleFavorite(matchedContact) }
                    )
                }

                UtilityChipButton(
                    icon = if (blockedEntry != null) Icons.Filled.CheckCircle else Icons.Filled.Block,
                    label = if (blockedEntry != null) "Unblock" else "Block",
                    tint = if (blockedEntry != null) extendedColors.incomingAccent else extendedColors.emergency,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_block_toggle_btn"),
                    onClick = {
                        if (blockedEntry != null) {
                            onUnblockNumber(blockedEntry.phoneHash)
                        } else {
                            onBlockNumber(primaryPhone)
                        }
                    }
                )

                if (matchedContact != null && !matchedContact.isFromDevice && matchedContact.id > 0L) {
                    UtilityChipButton(
                        icon = Icons.Filled.Delete,
                        label = "Delete",
                        tint = extendedColors.emergency,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_delete_contact_btn"),
                        onClick = { showDeleteContactDialog = true }
                    )
                }
            }
        }

        // 5. Extra Saved Phone Numbers (if any)
        if (extraPhones.isNotEmpty()) {
            item(key = "extra_numbers") {
                NextGenGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Additional Saved Numbers (${extraPhones.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        extraPhones.forEach { extra ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = extra,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { copyToClipboard(extra) }) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy $extra",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(extendedColors.solidIncomingBg)
                                        .clickable { onCallNumber(extra, displayName, null) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "Call $extra",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Per-Caller Call Statistics Summary
        item(key = "caller_stats_strip") {
            NextGenGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniStatItem("Total", callHistory.size.toString(), MaterialTheme.colorScheme.primary)
                    MiniStatItem("In", incomingCount.toString(), extendedColors.incomingAccent)
                    MiniStatItem("Out", outgoingCount.toString(), MaterialTheme.colorScheme.primary)
                    MiniStatItem("Missed", missedCount.toString(), extendedColors.missedAccent)
                    MiniStatItem("Time", formatCompactTalkDuration(totalDurationSec), MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // 7. Call Recordings for this Caller (if any)
        if (matchedRecordings.isNotEmpty()) {
            item(key = "recordings_header") {
                Text(
                    text = "Call Recordings (${matchedRecordings.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            items(matchedRecordings, key = { "rec_${it.id}" }) { rec ->
                val isPlaying = playingRecordingId == rec.id
                NextGenGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onTogglePlayRecording(rec) }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Stop playback" else "Play recording",
                                tint = if (isPlaying) extendedColors.emergency else MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatFullDateTime(rec.createdAt),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Duration ${formatCallDuration(rec.durationSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteRecording(rec) }) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete recording",
                                tint = extendedColors.emergency,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // 8. Complete Call History Section Header + Clear All Button
        item(key = "history_section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "History (${callHistory.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (callHistory.isNotEmpty()) {
                    Button(
                        onClick = { showClearHistoryDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extendedColors.emergencyContainer,
                            contentColor = extendedColors.emergency
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("detail_clear_all_history_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            tint = extendedColors.emergency,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Clear All",
                            color = extendedColors.emergency,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }

        // 9. Chronological Call History Items with Individual Delete Button
        if (callHistory.isEmpty()) {
            item(key = "empty_history") {
                NextGenGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No call logs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = callHistory,
                key = { "hist_${it.id}_${it.timestamp}_${it.direction}" }
            ) { log ->
                CallerHistoryLogItemRow(
                    item = log,
                    onDelete = { onDeleteSingleCall(log) }
                )
            }
        }
    }

    // Confirmation Dialog for Clear All History
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Clear Call History?") },
            text = {
                Text("Delete all ${callHistory.size} call log(s) for $displayName?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearAllCallerHistory(allNumbers, displayName)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extendedColors.solidEmergencyBg,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                Button(
                    onClick = { showClearHistoryDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirmation Dialog for Deleting Saved Contact
    if (showDeleteContactDialog && matchedContact != null) {
        AlertDialog(
            onDismissRequest = { showDeleteContactDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Delete Contact?") },
            text = { Text("Delete ${matchedContact.name}?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteContactDialog = false
                        onDeleteContact(matchedContact)
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extendedColors.solidEmergencyBg,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                Button(
                    onClick = { showDeleteContactDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CallerHistoryLogItemRow(
    item: CallLogItem,
    onDelete: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val dirIcon: ImageVector
    val dirBgColor: Color
    val dirIconTint: Color
    val dirLabelColor: Color
    val dirText: String
    when (item.direction) {
        CallDirection.INCOMING -> {
            dirIcon = Icons.AutoMirrored.Filled.CallReceived
            dirBgColor = extendedColors.solidIncomingBg
            dirIconTint = Color.White
            dirLabelColor = colorScheme.onSurface
            dirText = "Incoming"
        }
        CallDirection.OUTGOING -> {
            dirIcon = Icons.AutoMirrored.Filled.CallMade
            dirBgColor = colorScheme.primaryContainer
            dirIconTint = colorScheme.onPrimaryContainer
            dirLabelColor = colorScheme.onSurface
            dirText = "Outgoing"
        }
        CallDirection.MISSED -> {
            dirIcon = Icons.AutoMirrored.Filled.CallMissed
            dirBgColor = extendedColors.solidEmergencyBg
            dirIconTint = Color.White
            dirLabelColor = extendedColors.missedAccent
            dirText = "Missed"
        }
        CallDirection.BLOCKED -> {
            dirIcon = Icons.Filled.Shield
            dirBgColor = extendedColors.solidEmergencyBg
            dirIconTint = Color.White
            dirLabelColor = extendedColors.missedAccent
            dirText = "Blocked"
        }
    }

    NextGenGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(dirBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = dirIcon,
                    contentDescription = dirText,
                    tint = dirIconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = dirText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = dirLabelColor
                    )
                    SimCallMiniBadgePill(simSlot = item.simSlot ?: 0)
                    if (item.wasRecorded) {
                        Icon(
                            imageVector = Icons.Filled.FiberManualRecord,
                            contentDescription = "Recorded",
                            tint = extendedColors.emergency,
                            modifier = Modifier.size(9.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatFullDateTime(item.timestamp)} • ${formatRelativeTimestamp(item.timestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (item.durationSec > 0L) formatCallDuration(item.durationSec) else "00:00",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.phoneNumber,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_single_call_btn_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete this call",
                    tint = extendedColors.emergency,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun UtilityChipButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    bgColor: Color,
    fgColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun MiniStatItem(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            ),
            color = valueColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatFullDateTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.getDefault())
    return formatter.format(Date(timestamp))
}

private fun formatCompactTalkDuration(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return "0s"
    val hours = totalSeconds / 3600L
    val mins = (totalSeconds % 3600L) / 60L
    val secs = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${mins}m"
        mins > 0L -> "${mins}m ${secs}s"
        else -> "${secs}s"
    }
}
