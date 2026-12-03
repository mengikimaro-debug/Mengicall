package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.core.CryptoManager
import com.example.data.ContactItem
import com.example.ui.components.ContactMonogramAvatar
import com.example.ui.components.MengiEmptyState
import com.example.ui.components.MengiMotion
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.NextGenIconOrb
import com.example.ui.components.NextGenSectionHeader
import com.example.ui.components.mengiViewportDepthMotion
import com.example.ui.components.nextGenPressScale
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors

@Composable
fun ContactsScreen(
    contacts: List<ContactItem>,
    emergencyContacts: List<ContactItem>,
    callCountsByNormalizedPhone: Map<String, Int>,
    hasContactsPermission: Boolean,
    onCallContact: (ContactItem) -> Unit,
    onMessageContact: (ContactItem) -> Unit,
    onToggleFavorite: (ContactItem) -> Unit,
    onOpenContactDetail: (ContactItem) -> Unit,
    onAddContact: (Boolean) -> Unit,
    onSyncDeviceContacts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val listState = rememberLazyListState()
    val distinctContacts = remember(contacts) {
        contacts.distinctBy { "${it.id}_${it.phoneNumber}" }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Emergency Strip (shown only when user has Emergency contacts)
        if (emergencyContacts.isNotEmpty()) {
            item(key = "emergency_strip") {
                NextGenGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    accentColor = extendedColors.emergency
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NextGenIconOrb(
                                icon = Icons.Filled.Emergency,
                                tint = extendedColors.emergency,
                                size = 30.dp,
                                iconSize = 17.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.emergency_contacts_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                items = emergencyContacts.distinctBy { "${it.id}_${it.phoneNumber}" },
                                key = { "em_${it.id}_${it.phoneNumber}" }
                            ) { em ->
                                EmergencyQuickChip(
                                    contact = em,
                                    onClick = { onCallContact(em) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Standard Material 3 Action Row: Save Number + Sync Device
        item(key = "contacts_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onAddContact(false) },
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("add_contact_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.save_number),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                if (!hasContactsPermission) {
                    FilledTonalButton(
                        onClick = onSyncDeviceContacts,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = BorderStroke(0.9.dp, extendedColors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("sync_device_contacts_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Contacts,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sync Device",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (contacts.isEmpty()) {
            item(key = "empty_contacts") {
                MengiEmptyState(
                    icon = Icons.Filled.Contacts,
                    title = "No Contacts"
                )
            }
        } else {
            item(key = "contacts_count_header") {
                NextGenSectionHeader(
                    title = "Contacts (${contacts.size})",
                    accentColor = MaterialTheme.colorScheme.onSurface
                )
            }

            itemsIndexed(
                items = distinctContacts,
                key = { _, it -> "${it.id}_${it.phoneNumber}" }
            ) { index, contact ->
                val itemKey = "${contact.id}_${contact.phoneNumber}"
                val totalCalls = (listOf(contact.phoneNumber) + contact.extraPhoneNumbers)
                    .map { CryptoManager.normalizePhone(it) }
                    .distinct()
                    .sumOf { callCountsByNormalizedPhone[it] ?: 0 }
                ContactRowCard(
                    contact = contact,
                    callHistoryCount = totalCalls,
                    onCall = { onCallContact(contact) },
                    onMessage = { onMessageContact(contact) },
                    onToggleFavorite = { onToggleFavorite(contact) },
                    onOpenDetail = { onOpenContactDetail(contact) },
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = null,
                            placementSpec = MengiMotion.itemPlacementSpring,
                            fadeOutSpec = null
                        )
                        .mengiViewportDepthMotion(
                            listState = listState,
                            itemKey = itemKey,
                            index = index
                        )
                )
            }
        }
    }
}

@Composable
private fun EmergencyQuickChip(
    contact: ContactItem,
    onClick: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .nextGenPressScale(pressedScale = 0.93f, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, extendedColors.emergency)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactMonogramAvatar(
                name = contact.name,
                colorIndex = contact.avatarColorIndex,
                size = 34.dp,
                isEmergency = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = extendedColors.emergency,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(extendedColors.solidEmergencyBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = stringResource(R.string.cd_call_contact),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ContactRowCard(
    contact: ContactItem,
    callHistoryCount: Int,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current

    NextGenGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("contact_card_${contact.id}"),
        cornerRadius = 18.dp,
        accentColor = if (contact.isEmergency) extendedColors.emergency else null,
        onClick = onOpenDetail
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactMonogramAvatar(
                name = contact.name,
                colorIndex = contact.avatarColorIndex,
                size = 44.dp,
                isEmergency = contact.isEmergency
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (contact.isEmergency) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = extendedColors.emergencyContainer
                        ) {
                            Text(
                                text = "SOS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = extendedColors.emergency,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (contact.extraPhoneNumbers.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "+${contact.extraPhoneNumbers.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = contact.phoneNumber,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (callHistoryCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• $callHistoryCount ${if (callHistoryCount == 1) "call" else "calls"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val favScale by animateFloatAsState(
                targetValue = if (contact.isFavorite) 1.18f else 1f,
                animationSpec = MengiMotion.elasticSpring(),
                label = "contact_fav_scale_${contact.id}"
            )
            val favRotation by animateFloatAsState(
                targetValue = if (contact.isFavorite) 72f else 0f,
                animationSpec = MengiMotion.elasticSpring(),
                label = "contact_fav_rot_${contact.id}"
            )
            val favTint by animateColorAsState(
                targetValue = if (contact.isFavorite) extendedColors.favorite else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(200),
                label = "contact_fav_tint_${contact.id}"
            )

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (contact.isFavorite) extendedColors.favoriteContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .nextGenPressScale(pressedScale = 0.86f, onClick = onToggleFavorite)
                    .testTag("contact_fav_btn_${contact.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (contact.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(R.string.cd_favorite_toggle),
                    tint = favTint,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = favScale
                            scaleY = favScale
                            rotationZ = favRotation
                        }
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(extendedColors.messageContainer)
                    .nextGenPressScale(pressedScale = 0.86f, onClick = onMessage)
                    .testTag("contact_msg_btn_${contact.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = stringResource(R.string.cd_message_contact),
                    tint = extendedColors.messageIconBlue,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Classic Solid Green Call Icon Button with elastic press spring
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(extendedColors.solidIncomingBg)
                    .nextGenPressScale(pressedScale = 0.85f, onClick = onCall)
                    .testTag("contact_call_btn_${contact.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = stringResource(R.string.cd_call_contact),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
