package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CryptoManager
import com.example.data.ContactItem
import com.example.data.DeviceTelecomSync
import com.example.telecom.CallParticipantItem
import com.example.telecom.CallPhase
import com.example.ui.theme.AmberLightAccent
import com.example.ui.theme.CallGreenContainerDark
import com.example.ui.theme.CallGreenContainerLight
import com.example.ui.theme.CallGreenDark
import com.example.ui.theme.CallGreenLight
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonLightError
import com.example.ui.theme.LocalMengiColors

private enum class InCallContactFilter {
    ALL,
    FAVORITES
}

/**
 * Displays active Multi-Call / Conference participants with direct Contacts List access,
 * Merge, Swap, and per-caller Disconnect controls.
 * Adapts 100% to Light Mode (Off-White) and Dark Mode (Obsidian).
 */
@Composable
fun MultiCallParticipantsPanel(
    participants: List<CallParticipantItem>,
    isConferenceActive: Boolean,
    canMergeCalls: Boolean,
    canSwapCalls: Boolean,
    hideSavedNumberOnCall: Boolean = false,
    onOpenContacts: () -> Unit,
    onMergeCalls: () -> Unit,
    onSwapCalls: () -> Unit,
    onDisconnectParticipant: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = extendedColors.isDark
    val accentGreen = if (isDark) CallGreenDark else CallGreenLight
    val accentRed = if (isDark) CrimsonAlert else CrimsonLightError
    val accentAmber = extendedColors.favorite

    Surface(
        modifier = modifier.testTag("multicall_participants_panel"),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.5.dp, if (isConferenceActive) accentGreen else colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = if (isConferenceActive) accentGreen else colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isConferenceActive) "Conference (${participants.size})" else "Multi-Call (${participants.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick-access Contacts button directly inside the Multi-Call panel
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenContacts)
                        .testTag("multicall_contacts_btn"),
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Contacts,
                            contentDescription = "Open Contacts in Multi-Call",
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Contacts",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (canSwapCalls || canMergeCalls) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canSwapCalls) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onSwapCalls)
                                .testTag("multicall_swap_btn"),
                            shape = RoundedCornerShape(12.dp),
                            color = colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapCalls,
                                    contentDescription = "Swap Calls",
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Swap Calls",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    if (canMergeCalls) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onMergeCalls)
                                .testTag("multicall_merge_btn"),
                            shape = RoundedCornerShape(12.dp),
                            color = accentGreen
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CallMerge,
                                    contentDescription = "Merge Calls",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Merge All",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            participants.forEach { leg ->
                val (badgeLabel, badgeBg, badgeText) = when {
                    leg.isInConference -> Triple("CONF", accentGreen, Color.White)
                    leg.phase == CallPhase.ACTIVE -> Triple("ACTIVE", accentGreen, Color.White)
                    leg.phase == CallPhase.HOLDING -> Triple("HOLD", accentAmber, Color.White)
                    leg.phase == CallPhase.DIALING -> Triple("DIALING", colorScheme.primary, colorScheme.onPrimary)
                    else -> Triple("RINGING", colorScheme.primary, colorScheme.onPrimary)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val hideLegNumber = com.example.core.CallNotificationManager.shouldHideCallerNumber(
                            hideSetting = hideSavedNumberOnCall,
                            callerName = leg.displayName,
                            phoneNumber = leg.phoneNumber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = leg.displayName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!hideLegNumber && leg.phoneNumber.isNotBlank()) {
                                Text(
                                    text = leg.phoneNumber,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeText,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accentRed)
                                .clickable { onDisconnectParticipant(leg.id) }
                                .testTag("multicall_drop_${leg.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Disconnect ${leg.displayName}",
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

/**
 * Full-Access Solid In-Call Contacts List & Add-Caller Browser for Multi-Call / Conference.
 * Matches the app's Light Mode (Off-White) and Dark Mode (Obsidian) seamlessly.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InCallMultiCallContactsOverlay(
    contacts: List<ContactItem>,
    activeParticipants: List<CallParticipantItem>,
    onSelectNumber: (phoneNumber: String, callerName: String) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRefreshContacts: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = extendedColors.isDark
    val accentGreen = if (isDark) CallGreenDark else CallGreenLight
    val accentGreenContainer = if (isDark) CallGreenContainerDark else CallGreenContainerLight

    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(InCallContactFilter.ALL) }
    val hasContactsPermission = DeviceTelecomSync.hasReadContactsPermission(context)

    BackHandler(enabled = true) {
        onDismiss()
    }

    // Automatically refresh device contacts whenever this in-call Contacts browser opens
    LaunchedEffect(hasContactsPermission) {
        if (hasContactsPermission) {
            onRefreshContacts()
        }
    }

    val activeNormalizedNumbers = remember(activeParticipants) {
        activeParticipants.map { CryptoManager.normalizePhone(it.phoneNumber) }.toSet()
    }

    val sortedContacts = remember(contacts) {
        contacts.sortedWith(
            compareByDescending<ContactItem> { it.isFavorite }
                .thenBy { it.name.lowercase() }
        )
    }

    val favoriteCount = remember(sortedContacts) {
        sortedContacts.count { it.isFavorite }
    }

    val filteredContacts = remember(sortedContacts, query, selectedFilter) {
        val base = when (selectedFilter) {
            InCallContactFilter.ALL -> sortedContacts
            InCallContactFilter.FAVORITES -> sortedContacts.filter { it.isFavorite }
        }
        val q = query.trim().lowercase()
        val qDigits = q.replace(" ", "").replace("-", "")
        if (q.isEmpty()) {
            base
        } else {
            base.filter { contact ->
                contact.name.lowercase().contains(q) ||
                    contact.phoneNumber.replace(" ", "").replace("-", "").contains(qDigits) ||
                    contact.extraPhoneNumbers.any { extra ->
                        extra.replace(" ", "").replace("-", "").contains(qDigits)
                    }
            }
        }
    }

    val canDialDirect = query.trim().any { it.isDigit() || it == '+' || it == '*' || it == '#' }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .padding(top = 6.dp)
            .testTag("incall_add_caller_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 6.dp),
            shape = RoundedCornerShape(24.dp),
            color = colorScheme.surface,
            tonalElevation = 0.dp,
            border = BorderStroke(1.5.dp, colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Contacts,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Contacts (${sortedContacts.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                                .clickable {
                                    if (hasContactsPermission) {
                                        onRefreshContacts()
                                    } else {
                                        onRequestContactsPermission()
                                    }
                                }
                                .testTag("incall_contacts_refresh_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Contacts",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                                .clickable(onClick = onDismiss)
                                .testTag("incall_add_close_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Multi-Call Contacts",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Search Contacts or Enter Number Directly
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "Search or enter number",
                            color = colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = colorScheme.primary)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(extendedColors.elevatedSurface)
                                    .clickable { query = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = colorScheme.onSurface,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colorScheme.surfaceVariant,
                        unfocusedContainerColor = colorScheme.surfaceVariant,
                        focusedTextColor = colorScheme.onSurface,
                        unfocusedTextColor = colorScheme.onSurface,
                        focusedBorderColor = colorScheme.primary,
                        unfocusedBorderColor = colorScheme.outline,
                        cursorColor = colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("incall_add_number_input")
                )

                // Direct Number Dial Button when typing digits
                if (canDialDirect) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSelectNumber(query.trim(), query.trim()) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentGreen,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("incall_add_dial_direct_btn")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Call & Add ${query.trim()}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Contacts Permission Banner if READ_CONTACTS is not yet granted
                if (!hasContactsPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Contacts Access",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onRequestContactsPermission,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("incall_grant_contacts_btn")
                            ) {
                                Text(
                                    text = "Allow",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Filter Chips Row: All Contacts vs Favorites
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InCallContactsFilterPill(
                        label = "All Contacts (${sortedContacts.size})",
                        selected = selectedFilter == InCallContactFilter.ALL,
                        onClick = { selectedFilter = InCallContactFilter.ALL },
                        testTag = "incall_filter_all_contacts"
                    )
                    InCallContactsFilterPill(
                        label = "Favorites ($favoriteCount)",
                        selected = selectedFilter == InCallContactFilter.FAVORITES,
                        onClick = { selectedFilter = InCallContactFilter.FAVORITES },
                        testTag = "incall_filter_favorites"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Complete Scrollable Contact List
                if (filteredContacts.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonAdd,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (query.isNotBlank()) "No results" else "No contacts",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("incall_contacts_lazy_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(filteredContacts, key = { "${it.id}_${it.phoneNumber}" }) { contact ->
                            val primaryNormalized = CryptoManager.normalizePhone(contact.phoneNumber)
                            val isPrimaryAlreadyInCall = activeNormalizedNumbers.contains(primaryNormalized)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !isPrimaryAlreadyInCall) {
                                        onSelectNumber(contact.phoneNumber, contact.name)
                                    }
                                    .testTag("incall_add_contact_${contact.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isPrimaryAlreadyInCall) accentGreenContainer else colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (isPrimaryAlreadyInCall) accentGreen else colorScheme.outline
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ContactMonogramAvatar(
                                            name = contact.name,
                                            colorIndex = contact.name.hashCode(),
                                            size = 40.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = contact.name,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (contact.isFavorite) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Star,
                                                        contentDescription = "Favorite contact",
                                                        tint = extendedColors.favorite,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = contact.phoneNumber,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (isPrimaryAlreadyInCall) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = accentGreen
                                            ) {
                                                Text(
                                                    text = "IN CALL",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(accentGreen)
                                                    .clickable { onSelectNumber(contact.phoneNumber, contact.name) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Call,
                                                    contentDescription = "Add ${contact.name} to Multi-Call",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Show additional numbers as directly tappable chips if contact has multiple numbers
                                    if (contact.extraPhoneNumbers.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            contact.extraPhoneNumbers.forEach { extraNum ->
                                                val extraInCall = activeNormalizedNumbers.contains(
                                                    CryptoManager.normalizePhone(extraNum)
                                                )
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable(enabled = !extraInCall) {
                                                            onSelectNumber(extraNum, contact.name)
                                                        },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (extraInCall) accentGreen else colorScheme.surface
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Call,
                                                            contentDescription = null,
                                                            tint = if (extraInCall) Color.White else accentGreen,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = if (extraInCall) "$extraNum • IN CALL" else extraNum,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (extraInCall) Color.White else colorScheme.onSurface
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
            }
        }
    }
}

@Composable
private fun InCallContactsFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colorScheme.primary else colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (selected) colorScheme.primary else colorScheme.outline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
