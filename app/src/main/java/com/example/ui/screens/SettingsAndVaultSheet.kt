package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppThemeMode
import com.example.data.BlockedNumberItem
import com.example.data.MengiPreferences
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.NextGenIconOrb
import com.example.ui.components.mengiSolidOutlinedButtonColors
import com.example.ui.components.mengiSolidTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors

@Composable
fun SettingsAndVaultSheetContent(
    preferences: MengiPreferences,
    blockedNumbers: List<BlockedNumberItem>,
    nowMillis: Long,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicSystemColors: (Boolean) -> Unit,
    onToggleAutoBlockUnknown: (Boolean) -> Unit,
    onToggleAutoBlockFiveCalls: (Boolean) -> Unit,
    onToggleScreenShield: (Boolean) -> Unit,
    onToggleHideSavedCallerNumber: (Boolean) -> Unit,
    onToggleAutoCallerIdLookup: (Boolean) -> Unit,
    onBlockManualNumber: (String) -> Unit,
    onUnblockNumber: (String) -> Unit
) {
    val context = LocalContext.current
    val extendedColors = LocalMengiColors.current
    var manualBlockInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Android System Theme Studio Card
        NextGenGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_system_theme_card"),
            cornerRadius = 22.dp,
            accentColor = MaterialTheme.colorScheme.primary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NextGenIconOrb(
                        icon = Icons.Filled.Palette,
                        tint = MaterialTheme.colorScheme.primary,
                        size = 38.dp,
                        iconSize = 19.dp,
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.system_theme_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (preferences.themeMode) {
                                AppThemeMode.SYSTEM -> "Follows Android System automatically"
                                AppThemeMode.LIGHT -> "Always Light theme"
                                AppThemeMode.DARK -> "Always Dark theme"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 3-Way Android System / Light / Dark Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeModeOptionPill(
                        icon = Icons.Filled.BrightnessAuto,
                        label = stringResource(R.string.theme_mode_system),
                        selected = preferences.themeMode == AppThemeMode.SYSTEM,
                        onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_system_btn")
                    )
                    ThemeModeOptionPill(
                        icon = Icons.Filled.LightMode,
                        label = stringResource(R.string.theme_mode_light),
                        selected = preferences.themeMode == AppThemeMode.LIGHT,
                        onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_light_btn")
                    )
                    ThemeModeOptionPill(
                        icon = Icons.Filled.DarkMode,
                        label = stringResource(R.string.theme_mode_dark),
                        selected = preferences.themeMode == AppThemeMode.DARK,
                        onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_dark_btn")
                    )
                }

                // Android 12+ Material You Wallpaper Dynamic Colors toggle
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.dynamic_system_colors_title),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Material You Android System palette",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.useDynamicSystemColors,
                            onCheckedChange = onToggleDynamicSystemColors,
                            modifier = Modifier.testTag("toggle_dynamic_system_colors")
                        )
                    }
                }

                // Direct Android System Display & Theme shortcut
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = mengiSolidOutlinedButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_android_display_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.open_android_display_settings),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        // Call Protection & Display Settings (Pop-up View & Mengitex link run natively under Android System)
        SettingsToggleCard(
            icon = Icons.Filled.PersonSearch,
            title = stringResource(R.string.auto_caller_id_title),
            subtitle = stringResource(R.string.auto_caller_id_subtitle),
            checked = preferences.autoCallerIdLookupEnabled,
            onCheckedChange = onToggleAutoCallerIdLookup,
            tag = "toggle_auto_caller_id"
        )

        SettingsToggleCard(
            icon = Icons.Filled.VisibilityOff,
            title = stringResource(R.string.hide_saved_caller_number_title),
            subtitle = stringResource(R.string.hide_saved_caller_number_subtitle),
            checked = preferences.hideSavedCallerNumberInCalls,
            onCheckedChange = onToggleHideSavedCallerNumber,
            tag = "toggle_hide_saved_caller_number"
        )

        SettingsToggleCard(
            icon = Icons.Filled.AutoDelete,
            title = stringResource(R.string.auto_block_5_title),
            checked = preferences.autoBlockFiveCallsEnabled,
            onCheckedChange = onToggleAutoBlockFiveCalls,
            tag = "toggle_auto_block_5_calls"
        )

        SettingsToggleCard(
            icon = Icons.Filled.Shield,
            title = stringResource(R.string.auto_block_title),
            checked = preferences.autoBlockUnknown,
            onCheckedChange = onToggleAutoBlockUnknown,
            tag = "toggle_auto_block"
        )

        SettingsToggleCard(
            icon = Icons.Filled.ScreenshotMonitor,
            title = stringResource(R.string.screen_shield_title),
            checked = preferences.screenShieldEnabled,
            onCheckedChange = onToggleScreenShield,
            tag = "toggle_screen_shield"
        )

        // Blocked Numbers
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extendedColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Block,
                        contentDescription = null,
                        tint = extendedColors.emergency,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.blocked_numbers_title)} (${blockedNumbers.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualBlockInput,
                        onValueChange = { manualBlockInput = it },
                        placeholder = { Text("Phone number") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = mengiSolidTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (manualBlockInput.isNotBlank()) {
                                onBlockManualNumber(manualBlockInput)
                                manualBlockInput = ""
                            }
                        },
                        enabled = manualBlockInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Block")
                    }
                }
                if (blockedNumbers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    blockedNumbers.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.phoneNumber,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                                if (item.expiresAt != null) {
                                    val remainingMs = (item.expiresAt - nowMillis).coerceAtLeast(0L)
                                    val totalMins = (remainingMs / 60_000L)
                                    val hours = totalMins / 60L
                                    val mins = totalMins % 60L
                                    val countdownLabel = if (hours > 0) "${hours}h ${mins}m left" else "${mins.coerceAtLeast(1)}m left"
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Timer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = countdownLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { onUnblockNumber(item.phoneHash) },
                                shape = RoundedCornerShape(12.dp),
                                colors = mengiSolidOutlinedButtonColors()
                            ) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsToggleCard(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    subtitle: String? = null
) {
    NextGenGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        accentColor = if (checked) MaterialTheme.colorScheme.primary else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NextGenIconOrb(
                icon = icon,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                size = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@Composable
private fun ThemeModeOptionPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colorScheme.primary else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
