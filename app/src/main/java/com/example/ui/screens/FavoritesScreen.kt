package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ContactItem
import com.example.ui.components.ContactMonogramAvatar
import com.example.ui.components.MengiEmptyState
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.NextGenSectionHeader
import com.example.ui.components.NextGenSheetHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors

/**
 * Standard Material 3 Favorites & Speed-Dial Sheet launched from the Side Slide Bar.
 */
@Composable
fun FavoritesSheetContent(
    favorites: List<ContactItem>,
    emergencyContacts: List<ContactItem>,
    onCallContact: (ContactItem) -> Unit,
    onMessageContact: (ContactItem) -> Unit,
    onAddFavoriteContact: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        if (favorites.isEmpty() && emergencyContacts.isEmpty()) {
            MengiEmptyState(
                icon = Icons.Filled.Star,
                title = "No Favorites",
                subtitle = "",
                actionLabel = "Add Favorite",
                onAction = onAddFavoriteContact
            )
            return
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp, max = 490.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (emergencyContacts.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "fav_emergency_header") {
                    NextGenSectionHeader(
                        title = "Emergency Speed Dial",
                        accentColor = extendedColors.emergency,
                        trailingText = "${emergencyContacts.size} SOS"
                    )
                }
                items(emergencyContacts, key = { "fav_em_${it.id}_${it.phoneNumber}" }) { contact ->
                    SpeedDialCard(
                        contact = contact,
                        onCall = { onCallContact(contact) },
                        onMessage = { onMessageContact(contact) }
                    )
                }
            }

            if (favorites.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "fav_star_header") {
                    NextGenSectionHeader(
                        title = "Favorites",
                        accentColor = extendedColors.favorite,
                        trailingText = "${favorites.size} Starred"
                    )
                }
                items(favorites, key = { "fav_${it.id}_${it.phoneNumber}" }) { contact ->
                    SpeedDialCard(
                        contact = contact,
                        onCall = { onCallContact(contact) },
                        onMessage = { onMessageContact(contact) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedDialCard(
    contact: ContactItem,
    onCall: () -> Unit,
    onMessage: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val callButtonColor = if (contact.isEmergency) extendedColors.solidEmergencyBg else extendedColors.solidIncomingBg

    NextGenGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        accentColor = if (contact.isEmergency) extendedColors.emergency else null,
        onClick = onCall
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ContactMonogramAvatar(
                name = contact.name,
                colorIndex = contact.avatarColorIndex,
                size = 52.dp,
                isEmergency = contact.isEmergency
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = contact.phoneNumber,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(callButtonColor)
                        .clickable(onClick = onCall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Call ${contact.name}",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onMessage),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Message ${contact.name}",
                        tint = extendedColors.messageIconBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
