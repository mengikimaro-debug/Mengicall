package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.PhoneNumberIntel
import com.example.data.CallerIdCategory
import com.example.data.CallerIdMatch
import com.example.data.CloudUser
import com.example.ui.components.ContactMonogramAvatar
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.NextGenIconOrb
import com.example.ui.components.mengiSolidOutlinedButtonColors
import com.example.ui.components.mengiSolidTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors

@Composable
fun CallerIdLookupScreenContent(
    query: String,
    lookupResult: CallerIdMatch?,
    isSearching: Boolean,
    isAuthBusy: Boolean = false,
    authStatusMessage: String? = null,
    needsAddGoogleAccount: Boolean = false,
    autoCallerIdEnabled: Boolean,
    cloudUser: CloudUser?,
    knownCallers: Map<String, CallerIdMatch>,
    onQueryChange: (String) -> Unit,
    onSearchNumber: (String) -> Unit,
    onToggleAutoCallerId: (Boolean) -> Unit,
    onSignInGoogle: () -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onAddGoogleAccountOnDevice: () -> Unit,
    onIdentifyCaller: (phone: String, name: String, category: CallerIdCategory, markAsSpam: Boolean) -> Unit,
    onCallNumber: (phone: String, name: String) -> Unit,
    onMessageNumber: (phone: String) -> Unit,
    onSaveAsContact: (phone: String) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme

    var showTagDialog by remember { mutableStateOf(false) }
    var tagPhoneTarget by remember { mutableStateOf("") }
    var tagNameInput by remember { mutableStateOf("") }
    var tagCategory by remember { mutableStateOf(CallerIdCategory.PERSONAL) }

    var myPhoneInput by remember { mutableStateOf("") }
    var myNameInput by remember(cloudUser?.displayName) {
        mutableStateOf(cloudUser?.displayName.orEmpty())
    }

    val recentIdentified = remember(knownCallers) {
        knownCallers.values
            .filter { it.hasIdentifiedName }
            .sortedByDescending { it.updatedAtMillis }
            .take(25)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Number Lookup Card
        NextGenGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("caller_id_search_card"),
            cornerRadius = 24.dp,
            accentColor = colorScheme.primary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NextGenIconOrb(
                        icon = Icons.Filled.PersonSearch,
                        tint = colorScheme.primary,
                        size = 42.dp,
                        iconSize = 22.dp,
                        cornerRadius = 14.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lookup Any Unsaved Number",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Real carrier, network & MengiCall Community Caller ID",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = { Text(stringResource(R.string.caller_id_lookup_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = mengiSolidTextFieldColors(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = { onSearchNumber(query) }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("caller_id_search_input")
                    )
                    Button(
                        onClick = { onSearchNumber(query) },
                        enabled = query.count { it.isDigit() } >= 6 && !isSearching,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("caller_id_search_btn")
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search Caller ID",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Live Result Panel
                val activeResult = lookupResult
                val liveIntel = remember(query) { PhoneNumberIntel.resolve(query)?.formattedSummary.orEmpty() }
                if (activeResult != null) {
                    val isSpam = activeResult.isSpam
                    val hasName = activeResult.hasIdentifiedName
                    val titleText = if (hasName) activeResult.displayName else "Not identified yet"
                    val carrierLine = activeResult.carrierOrRegion.ifBlank { liveIntel }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("caller_id_result_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSpam) extendedColors.emergencyContainer else colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isSpam) extendedColors.emergency.copy(alpha = 0.5f) else colorScheme.outline
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ContactMonogramAvatar(
                                    name = if (hasName) activeResult.displayName else activeResult.phoneNumber,
                                    colorIndex = activeResult.phoneNumber.hashCode(),
                                    size = 46.dp,
                                    isEmergency = isSpam
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = titleText,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSpam) extendedColors.emergency else colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activeResult.phoneNumber,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSpam) extendedColors.emergency else colorScheme.primaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isSpam) Icons.Filled.ReportProblem else Icons.Filled.VerifiedUser,
                                                    contentDescription = null,
                                                    tint = if (isSpam) Color.White else colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = if (hasName) {
                                                        "${activeResult.source.badgeLabel} • ${activeResult.category.label}"
                                                    } else {
                                                        "Carrier Info"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isSpam) Color.White else colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        if (carrierLine.isNotBlank()) {
                                            Text(
                                                text = carrierLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        onCallNumber(
                                            activeResult.phoneNumber,
                                            if (hasName) activeResult.displayName else activeResult.phoneNumber
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Call")
                                }
                                FilledTonalButton(
                                    onClick = { onMessageNumber(activeResult.phoneNumber) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("SMS")
                                }
                                FilledTonalButton(
                                    onClick = { onSaveAsContact(activeResult.phoneNumber) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Save")
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    tagPhoneTarget = activeResult.phoneNumber
                                    tagNameInput = if (hasName) activeResult.displayName else ""
                                    tagCategory = activeResult.category
                                    showTagDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = mengiSolidOutlinedButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("caller_id_tag_result_btn")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (hasName) "Suggest Better Name / Report Spam" else "Identify & Tag This Number")
                            }
                        }
                    }
                } else if (liveIntel.isNotBlank()) {
                    Text(
                        text = "Detected network: $liveIntel — tap Search to check Caller ID",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.primary
                    )
                }
            }
        }

        // 2. Live Caller ID Toggle + Cloud Community Directory Status
        NextGenGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            accentColor = if (autoCallerIdEnabled) colorScheme.primary else null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NextGenIconOrb(
                        icon = Icons.Filled.VerifiedUser,
                        tint = if (autoCallerIdEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                        size = 38.dp,
                        iconSize = 19.dp,
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.auto_caller_id_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.auto_caller_id_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = autoCallerIdEnabled,
                        onCheckedChange = onToggleAutoCallerId,
                        modifier = Modifier.testTag("toggle_auto_caller_id_studio")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (cloudUser != null) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = if (cloudUser != null) extendedColors.incomingAccent else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (cloudUser != null) "MengiCall Cloud ID Connected" else "Sign in for Cloud Caller ID",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = if (cloudUser != null) {
                                        "Hashed privacy lookup active (${cloudUser.email.ifBlank { cloudUser.displayName }})"
                                    } else {
                                        "Connect Google to look up & share Caller ID names across MengiCall users"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                            if (cloudUser == null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onSignInGoogle,
                                    enabled = !isAuthBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("caller_id_google_signin_btn")
                                ) {
                                    if (isAuthBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = colorScheme.onPrimary
                                        )
                                    } else {
                                        Text("Sign In")
                                    }
                                }
                            } else {
                                IconButton(
                                    onClick = onSwitchGoogleAccount,
                                    enabled = !isAuthBusy,
                                    modifier = Modifier.testTag("caller_id_switch_account_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwitchAccount,
                                        contentDescription = "Switch Google account",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = extendedColors.incomingAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (!authStatusMessage.isNullOrBlank()) {
                            Text(
                                text = authStatusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cloudUser != null) colorScheme.primary else extendedColors.emergency
                            )
                        }

                        if (cloudUser == null && needsAddGoogleAccount) {
                            OutlinedButton(
                                onClick = onAddGoogleAccountOnDevice,
                                enabled = !isAuthBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = mengiSolidOutlinedButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("caller_id_add_gmail_btn")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Gmail Account on Phone")
                            }
                        }
                    }
                }
            }
        }

        // 3. Register My Caller ID Name Card
        NextGenGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NextGenIconOrb(
                        icon = Icons.Filled.Badge,
                        tint = colorScheme.primary,
                        size = 38.dp,
                        iconSize = 19.dp,
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Caller ID Name",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Let other MengiCall users see your name when you call them",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedTextField(
                    value = myPhoneInput,
                    onValueChange = { myPhoneInput = it },
                    label = { Text("Your Phone Number") },
                    placeholder = { Text("e.g. +255 7XX XXX XXX") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = mengiSolidTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("my_caller_id_phone_input")
                )
                OutlinedTextField(
                    value = myNameInput,
                    onValueChange = { myNameInput = it.take(64) },
                    label = { Text("Name to Display") },
                    placeholder = { Text("Your name or business name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = mengiSolidTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("my_caller_id_name_input")
                )
                Button(
                    onClick = {
                        onIdentifyCaller(
                            myPhoneInput.trim(),
                            myNameInput.trim(),
                            CallerIdCategory.PERSONAL,
                            false
                        )
                    },
                    enabled = myPhoneInput.count { it.isDigit() } >= 6 && myNameInput.trim().length >= 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("my_caller_id_publish_btn")
                ) {
                    Text("Publish My Caller ID")
                }
            }
        }

        // 4. Recently Identified Unsaved Numbers
        if (recentIdentified.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.surface,
                border = BorderStroke(1.dp, extendedColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Identified Unsaved Callers (${recentIdentified.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    recentIdentified.forEach { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onQueryChange(item.phoneNumber)
                                    onSearchNumber(item.phoneNumber)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ContactMonogramAvatar(
                                    name = item.displayName,
                                    colorIndex = item.displayName.hashCode(),
                                    size = 38.dp,
                                    isEmergency = item.isSpam
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (item.isSpam) extendedColors.emergency else colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(item.phoneNumber)
                                            if (item.carrierOrRegion.isNotBlank()) {
                                                append(" • ")
                                                append(item.carrierOrRegion)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(extendedColors.incomingAccent)
                                        .clickable { onCallNumber(item.phoneNumber, item.displayName) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "Call ${item.displayName}",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            containerColor = colorScheme.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Identify / Tag Number", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tagPhoneTarget,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tagNameInput,
                        onValueChange = { tagNameInput = it.take(64) },
                        label = { Text("Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = mengiSolidTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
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
                            showTagDialog = false
                            onIdentifyCaller(
                                tagPhoneTarget,
                                trimmed,
                                tagCategory,
                                tagCategory == CallerIdCategory.SPAM
                            )
                        }
                    },
                    enabled = tagNameInput.trim().length >= 2
                ) {
                    Text("Save Caller ID")
                }
            },
            dismissButton = {
                Button(
                    onClick = { showTagDialog = false },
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
