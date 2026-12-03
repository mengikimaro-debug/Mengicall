package com.example.ui.components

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BlockedNumberItem
import com.example.data.CallDirection
import com.example.data.CallLogItem
import com.example.data.ContactItem
import com.example.data.SimLineInfo
import com.example.data.WhatsAppPresence
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Floating Pop-up Dialog for viewing a Caller / Contact Profile directly inside
 * the Call Conversation Pop-up without leaving the conversation context.
 * 100% solid opaque Material 3 colors adapting cleanly to Light (Off-White) and Dark (Obsidian).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallerProfilePopupDialog(
    displayName: String,
    primaryPhone: String,
    matchedContact: ContactItem?,
    callHistory: List<CallLogItem>,
    blockedEntry: BlockedNumberItem?,
    simLines: List<SimLineInfo>,
    whatsAppPresence: WhatsAppPresence = WhatsAppPresence(),
    onCallNumber: (phone: String, name: String, explicitSimSlot: Int?) -> Unit,
    onOpenMessage: (phone: String, name: String) -> Unit,
    onOpenWhatsApp: (phone: String, useBusiness: Boolean) -> Unit = { _, _ -> },
    onEditOrSaveContact: (existing: ContactItem?, prefilledPhone: String) -> Unit,
    onToggleFavorite: (ContactItem) -> Unit,
    onDeleteContact: (ContactItem) -> Unit,
    onBlockNumber: (String) -> Unit,
    onUnblockNumber: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme

    val extraPhones = matchedContact?.extraPhoneNumbers.orEmpty().filter { it.isNotBlank() }
    val line1 = simLines.getOrNull(0) ?: SimLineInfo(0, "Line 1", "SIM 1")
    val line2 = simLines.getOrNull(1) ?: SimLineInfo(1, "Line 2", "SIM 2")

    val incomingCount = remember(callHistory) { callHistory.count { it.direction == CallDirection.INCOMING } }
    val outgoingCount = remember(callHistory) { callHistory.count { it.direction == CallDirection.OUTGOING } }
    val missedCount = remember(callHistory) { callHistory.count { it.direction == CallDirection.MISSED } }
    val totalTalkSec = remember(callHistory) { callHistory.sumOf { it.durationSec } }
    val latestCall = remember(callHistory) { callHistory.maxByOrNull { it.timestamp } }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun copyToClipboard(number: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", number))
        onShowMessage("Copied $number")
    }

    fun shareProfile() {
        val shareText = buildString {
            append(displayName)
            append("\n")
            append(primaryPhone)
            if (extraPhones.isNotEmpty()) {
                append("\nOther numbers: ")
                append(extraPhones.joinToString(", "))
            }
            if (!matchedContact?.note.isNullOrBlank()) {
                append("\nNote: ")
                append(matchedContact!!.note)
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, displayName)
            putExtra(Intent.EXTRA_TEXT, shareText)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(intent, "Share Contact").apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .heightIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .mengiPopupHeroReveal()
                .testTag("caller_profile_popup_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(0.75.dp, colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // 1. Top Bar (Title + Favorite Toggle + Close)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Contact Profile",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (matchedContact != null) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (matchedContact.isFavorite) extendedColors.favoriteContainer
                                        else colorScheme.surfaceVariant
                                    )
                                    .clickable { onToggleFavorite(matchedContact) }
                                    .testTag("profile_popup_favorite_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (matchedContact.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = if (matchedContact.isFavorite) "Remove from Favorites" else "Add to Favorites",
                                    tint = if (matchedContact.isFavorite) extendedColors.favorite else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                                .clickable(onClick = onDismiss)
                                .testTag("profile_popup_close_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Profile Pop-up",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colorScheme.outline)

                // Scrollable Profile Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 2. Hero Avatar + Name + Primary Phone + Badges
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = colorScheme.background,
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ContactMonogramAvatar(
                                name = displayName,
                                colorIndex = matchedContact?.avatarColorIndex ?: displayName.hashCode(),
                                size = 72.dp,
                                isEmergency = matchedContact?.isEmergency == true || blockedEntry != null
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { copyToClipboard(primaryPhone) }
                                    .testTag("profile_popup_copy_primary_btn"),
                                shape = RoundedCornerShape(12.dp),
                                color = colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = primaryPhone,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy phone number",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            val hasAnyBadges = matchedContact?.isFavorite == true ||
                                matchedContact?.isEmergency == true ||
                                blockedEntry != null ||
                                whatsAppPresence.hasAny
                            if (hasAnyBadges) {
                                Spacer(modifier = Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (matchedContact?.isFavorite == true) {
                                        ProfileBadgePill(
                                            text = "Favorite",
                                            bgColor = extendedColors.favoriteContainer,
                                            fgColor = extendedColors.favorite
                                        )
                                    }
                                    if (matchedContact?.isEmergency == true) {
                                        ProfileBadgePill(
                                            text = "Emergency",
                                            bgColor = extendedColors.emergencyContainer,
                                            fgColor = extendedColors.emergency
                                        )
                                    }
                                    if (blockedEntry != null) {
                                        ProfileBadgePill(
                                            text = "Blocked",
                                            bgColor = extendedColors.solidEmergencyBg,
                                            fgColor = Color.White
                                        )
                                    }
                                    if (whatsAppPresence.hasWhatsApp) {
                                        ProfileBadgePill(
                                            text = "WhatsApp",
                                            bgColor = if (extendedColors.isDark) Color(0xFF1A2E23) else Color(0xFFDCECE3),
                                            fgColor = if (extendedColors.isDark) Color(0xFF9AC9AD) else Color(0xFF285C3F)
                                        )
                                    }
                                    if (whatsAppPresence.hasWhatsAppBusiness) {
                                        ProfileBadgePill(
                                            text = "WA Business",
                                            bgColor = if (extendedColors.isDark) Color(0xFF2E3236) else Color(0xFFDCEAEA),
                                            fgColor = if (extendedColors.isDark) Color(0xFFDCE0E5) else Color(0xFF28555E)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Dual-SIM Icon-Only Quick Call Row (Line 1 & Line 2 — no colored background)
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
                                .testTag("profile_popup_line1_btn"),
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
                                .testTag("profile_popup_line2_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            SimCallIconWithBadge(
                                simNumber = 2,
                                iconTint = colorScheme.primary,
                                badgeTextColor = colorScheme.primary,
                                size = 30.dp,
                                contentDescription = "Call on ${line2.label}"
                            )
                        }
                    }

                    // 4. Action Grid: SMS, Edit/Save, Share, Block/Unblock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileActionChip(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            label = "SMS",
                            containerColor = extendedColors.messageContainer,
                            contentColor = extendedColors.messageIconBlue,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_popup_sms_btn"),
                            onClick = { onOpenMessage(primaryPhone, displayName) }
                        )
                        ProfileActionChip(
                            icon = if (matchedContact != null) Icons.Filled.Edit else Icons.Filled.PersonAdd,
                            label = if (matchedContact != null) "Edit" else "Save",
                            containerColor = if (extendedColors.isDark) colorScheme.primaryContainer else colorScheme.surfaceVariant,
                            contentColor = if (extendedColors.isDark) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_popup_edit_save_btn"),
                            onClick = { onEditOrSaveContact(matchedContact, primaryPhone) }
                        )
                        ProfileActionChip(
                            icon = Icons.Filled.Share,
                            label = "Share",
                            containerColor = if (extendedColors.isDark) extendedColors.violetContainer else colorScheme.surfaceVariant,
                            contentColor = if (extendedColors.isDark) extendedColors.violetAccent else colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_popup_share_btn"),
                            onClick = { shareProfile() }
                        )
                        ProfileActionChip(
                            icon = if (blockedEntry != null) Icons.Filled.CheckCircle else Icons.Filled.Block,
                            label = if (blockedEntry != null) "Unblock" else "Block",
                            containerColor = if (blockedEntry != null) extendedColors.solidEmergencyBg else extendedColors.emergencyContainer,
                            contentColor = if (blockedEntry != null) Color.White else extendedColors.emergency,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_popup_block_btn"),
                            onClick = {
                                if (blockedEntry != null) {
                                    onUnblockNumber(blockedEntry.phoneHash)
                                } else {
                                    onBlockNumber(primaryPhone)
                                }
                            }
                        )
                    }

                    // 4b. Direct WhatsApp / WhatsApp Business Buttons (only when number is on WhatsApp)
                    if (whatsAppPresence.hasAny) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (whatsAppPresence.hasWhatsApp) {
                                Button(
                                    onClick = { onOpenWhatsApp(primaryPhone, false) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF357350),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("profile_popup_whatsapp_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "WhatsApp",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (whatsAppPresence.hasWhatsAppBusiness) {
                                Button(
                                    onClick = { onOpenWhatsApp(primaryPhone, true) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (extendedColors.isDark) Color(0xFF42464D) else Color(0xFF3B6D78),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("profile_popup_whatsapp_biz_btn")
                                ) {
                                    Icon(Icons.Filled.BusinessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (whatsAppPresence.hasWhatsApp) "WA Business" else "WhatsApp Business",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 5. Additional Phone Numbers Card (only when extra numbers exist — avoids duplicating Primary)
                    if (extraPhones.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colorScheme.background,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.dp, colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Phone,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Other Numbers (${extraPhones.size})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colorScheme.onSurface
                                    )
                                }

                                extraPhones.forEachIndexed { idx, extra ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = colorScheme.outlineVariant)
                                    }
                                    ProfilePhoneRow(
                                        label = "Other ${idx + 1}",
                                        number = extra,
                                        onCopy = { copyToClipboard(extra) },
                                        onCall = { onCallNumber(extra, displayName, null) }
                                    )
                                }
                            }
                        }
                    }

                    // 6. Contact Note Card (if present or prompt to add)
                    if (!matchedContact?.note.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colorScheme.background,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.dp, colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Notes,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Notes",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = matchedContact!!.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 7. Call Activity Statistics Summary
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = colorScheme.background,
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Call Summary",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileMiniStat("Total", callHistory.size.toString(), colorScheme.primary)
                                ProfileMiniStat("In", incomingCount.toString(), extendedColors.incomingAccent)
                                ProfileMiniStat("Out", outgoingCount.toString(), colorScheme.primary)
                                ProfileMiniStat("Missed", missedCount.toString(), extendedColors.missedAccent)
                                ProfileMiniStat("Talk", formatProfileTalkTime(totalTalkSec), colorScheme.onSurface)
                            }

                            if (latestCall != null) {
                                HorizontalDivider(color = colorScheme.outlineVariant)
                                Text(
                                    text = "Last call: ${formatProfileDateTime(latestCall.timestamp)} (${formatRelativeTimestamp(latestCall.timestamp)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 8. Delete Vault Contact (only for editable non-device Vault contacts)
                    if (matchedContact != null && !matchedContact.isFromDevice && matchedContact.id > 0L) {
                        Button(
                            onClick = { showDeleteConfirm = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extendedColors.emergencyContainer,
                                contentColor = extendedColors.emergency
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("profile_popup_delete_contact_btn")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Delete Contact",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && matchedContact != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colorScheme.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Delete Contact?") },
            text = { Text("Delete ${matchedContact.name}?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteContact(matchedContact)
                        onDismiss()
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
                    onClick = { showDeleteConfirm = false },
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
private fun ProfilePhoneRow(
    label: String,
    number: String,
    onCopy: () -> Unit,
    onCall: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant
            )
            Text(
                text = number,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colorScheme.surfaceVariant)
                .clickable(onClick = onCopy),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Copy $number",
                tint = colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(extendedColors.solidIncomingBg)
                .clickable(onClick = onCall),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Call,
                contentDescription = "Call $number",
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun ProfileActionChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileBadgePill(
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
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ProfileMiniStat(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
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

private fun formatProfileTalkTime(totalSeconds: Long): String {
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

private fun formatProfileDateTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
