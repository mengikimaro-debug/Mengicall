package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.AppThemeMode
import com.example.data.CloudUser
import com.example.data.MengiPreferences
import com.example.data.SimSelectionMode
import com.example.ui.theme.LocalMengiColors

/**
 * Samsung One UI 8.5 Right-Anchored Floating Pop View Menu.
 * Consolidates all app options cleanly on the right side with crisp, high-contrast typography,
 * automatic active-option minimization, and zero duplicated items.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MengiRightOptionsPopup(
    visible: Boolean,
    preferences: MengiPreferences,
    favoritesCount: Int,
    cloudUser: CloudUser?,
    hasPendingUpdate: Boolean = false,
    onDismiss: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenBackupHub: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectSimMode: (SimSelectionMode) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleVibration: (Boolean) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    var expandSimPicker by remember { mutableStateOf(false) }
    var expandThemePicker by remember { mutableStateOf(false) }

    BackHandler(enabled = visible) {
        expandSimPicker = false
        expandThemePicker = false
        onDismiss()
    }

    val scrimColor = extendedColors.modalScrim

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f)
    ) {
        // Solid opaque dismiss scrim (zero fade)
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            expandSimPicker = false
                            expandThemePicker = false
                            onDismiss()
                        }
                    )
                    .testTag("right_options_scrim")
            )
        }

        // Right-side floating Pop View Card with crisp spring reveal (zero fade)
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(0.95f, 0.02f),
                animationSpec = MengiMotion.heroSpring()
            ),
            exit = scaleOut(
                targetScale = 0.90f,
                transformOrigin = TransformOrigin(0.95f, 0.02f),
                animationSpec = tween(140)
            ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 64.dp, end = 14.dp, bottom = 20.dp)
        ) {
            val isBackupActive = cloudUser != null
            val isVibrationActive = preferences.vibrationEnabled

            val activeSimLabel = when (preferences.simSelectionMode) {
                SimSelectionMode.ASK_EVERY_TIME -> "SIM: Ask"
                SimSelectionMode.SIM_1 -> "Line 1"
                SimSelectionMode.SIM_2 -> "Line 2"
            }

            val activeThemeLabel = when (preferences.themeMode) {
                AppThemeMode.SYSTEM -> stringResource(R.string.theme_mode_system)
                AppThemeMode.LIGHT -> stringResource(R.string.theme_mode_light)
                AppThemeMode.DARK -> stringResource(R.string.theme_mode_dark)
            }
            val activeThemeIcon = when (preferences.themeMode) {
                AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                AppThemeMode.LIGHT -> Icons.Filled.LightMode
                AppThemeMode.DARK -> Icons.Filled.DarkMode
            }

            Surface(
                modifier = Modifier
                    .widthIn(min = 282.dp, max = 324.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("right_options_pop_view"),
                shape = RoundedCornerShape(28.dp),
                color = extendedColors.dialDisplaySurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, extendedColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .animateContentSize(animationSpec = MengiMotion.spatialSpring()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Crisp Pop View Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.mengicall_call_icon),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.options_title),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = colorScheme.surfaceVariant,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            IconButton(
                                onClick = {
                                    expandSimPicker = false
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("close_right_options_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close",
                                    tint = colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colorScheme.outlineVariant)

                    // Minimized Active Options Pill Tray (crisp 13.5sp bold fonts)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                            .testTag("right_options_active_tray"),
                        shape = RoundedCornerShape(20.dp),
                        color = colorScheme.surfaceVariant,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                PopViewSimChip(
                                    simMode = preferences.simSelectionMode,
                                    label = activeSimLabel,
                                    expanded = expandSimPicker,
                                    onClick = {
                                        expandSimPicker = !expandSimPicker
                                        if (expandSimPicker) expandThemePicker = false
                                    }
                                )

                                PopViewThemeChip(
                                    icon = activeThemeIcon,
                                    label = activeThemeLabel,
                                    expanded = expandThemePicker,
                                    onClick = {
                                        expandThemePicker = !expandThemePicker
                                        if (expandThemePicker) expandSimPicker = false
                                    }
                                )

                                if (isBackupActive) {
                                    PopViewActiveMiniChip(
                                        icon = Icons.Filled.Backup,
                                        label = "Backup",
                                        accentColor = colorScheme.onSurface,
                                        testTag = "opt_backup",
                                        onClick = {
                                            expandSimPicker = false
                                            expandThemePicker = false
                                            onDismiss()
                                            onOpenBackupHub()
                                        }
                                    )
                                }

                                if (isVibrationActive) {
                                    PopViewActiveMiniChip(
                                        icon = Icons.Filled.Vibration,
                                        label = "Vibration",
                                        accentColor = extendedColors.incomingAccent,
                                        testTag = "opt_toggle_vibration",
                                        onClick = { onToggleVibration(false) }
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = expandSimPicker,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                PopViewSimSelectorRow(
                                    currentMode = preferences.simSelectionMode,
                                    onSelectMode = { mode ->
                                        onSelectSimMode(mode)
                                        expandSimPicker = false
                                    }
                                )
                            }

                            AnimatedVisibility(
                                visible = expandThemePicker,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                PopViewThemeSelectorRow(
                                    themeMode = preferences.themeMode,
                                    onSelectThemeMode = { mode ->
                                        onSelectThemeMode(mode)
                                        expandThemePicker = false
                                    },
                                    tagPrefix = "opt_tray_theme"
                                )
                            }
                        }
                    }

                    // Direct Side Theme Mode Selector (System / Light / Dark)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("opt_theme_selector_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (extendedColors.isDark) colorScheme.surface else colorScheme.surfaceVariant,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (extendedColors.isDark) colorScheme.surfaceVariant else colorScheme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = activeThemeIcon,
                                        contentDescription = stringResource(R.string.dark_mode_title),
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.dark_mode_title),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = colorScheme.onSurface
                                )
                            }
                            PopViewThemeSelectorRow(
                                themeMode = preferences.themeMode,
                                onSelectThemeMode = onSelectThemeMode,
                                containerColor = if (extendedColors.isDark) colorScheme.surfaceVariant else colorScheme.surface,
                                tagPrefix = "opt_theme"
                            )
                        }
                    }

                    // High-Contrast Crisp Option Rows with Mixed Matte Icon Badges
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        PopViewOptionRow(
                            icon = Icons.Filled.Star,
                            title = stringResource(R.string.tab_favorites),
                            accentColor = extendedColors.favorite,
                            iconBgColor = if (extendedColors.isDark) extendedColors.favoriteContainer else colorScheme.surface,
                            badge = if (favoritesCount > 0) favoritesCount.toString() else null,
                            testTag = "opt_favorites",
                            modifier = Modifier.mengiKineticCascade(index = 0, triggerKey = visible, staggerStepMs = 20L, slideDistancePx = 16f),
                            onClick = {
                                expandSimPicker = false
                                onDismiss()
                                onOpenFavorites()
                            }
                        )

                        PopViewOptionRow(
                            icon = Icons.Filled.BarChart,
                            title = stringResource(R.string.analytics_title),
                            accentColor = if (extendedColors.isDark) extendedColors.messageIconBlue else colorScheme.secondary,
                            iconBgColor = if (extendedColors.isDark) extendedColors.messageContainer else colorScheme.surface,
                            testTag = "opt_analytics",
                            modifier = Modifier.mengiKineticCascade(index = 1, triggerKey = visible, staggerStepMs = 20L, slideDistancePx = 16f),
                            onClick = {
                                expandSimPicker = false
                                onDismiss()
                                onOpenAnalytics()
                            }
                        )

                        if (!isBackupActive) {
                            PopViewOptionRow(
                                icon = Icons.Filled.Backup,
                                title = stringResource(R.string.backup_hub_title),
                                accentColor = colorScheme.primary,
                                iconBgColor = if (extendedColors.isDark) colorScheme.surfaceVariant else colorScheme.surface,
                                testTag = "opt_backup",
                                modifier = Modifier.mengiKineticCascade(index = 2, triggerKey = visible, staggerStepMs = 20L, slideDistancePx = 16f),
                                onClick = {
                                    expandSimPicker = false
                                    onDismiss()
                                    onOpenBackupHub()
                                }
                            )
                        }

                        if (!isVibrationActive) {
                            PopViewToggleRow(
                                icon = Icons.Filled.Vibration,
                                title = stringResource(R.string.vibration_title),
                                accentColor = extendedColors.violetAccent,
                                iconBgColor = if (extendedColors.isDark) extendedColors.violetContainer else colorScheme.surface,
                                checked = false,
                                onCheckedChange = onToggleVibration,
                                testTag = "opt_toggle_vibration",
                                modifier = Modifier.mengiKineticCascade(index = 3, triggerKey = visible, staggerStepMs = 20L, slideDistancePx = 16f)
                            )
                        }

                        PopViewOptionRow(
                            icon = Icons.Filled.SystemUpdate,
                            title = stringResource(R.string.app_updates_title),
                            accentColor = extendedColors.incomingAccent,
                            iconBgColor = if (extendedColors.isDark) extendedColors.incomingContainer else colorScheme.surface,
                            badge = if (hasPendingUpdate) "New" else null,
                            testTag = "opt_app_updates",
                            modifier = Modifier.mengiKineticCascade(index = 4, triggerKey = visible, staggerStepMs = 20L, slideDistancePx = 16f),
                            onClick = {
                                expandSimPicker = false
                                onDismiss()
                                onOpenUpdates()
                            }
                        )

                        PopViewOptionRow(
                            icon = Icons.Filled.Settings,
                            title = stringResource(R.string.settings_title),
                            accentColor = colorScheme.onSurface,
                            iconBgColor = if (extendedColors.isDark) colorScheme.surfaceVariant else colorScheme.surface,
                            testTag = "opt_settings",
                            modifier = Modifier.mengiKineticCascade(index = 5, triggerKey = visible, staggerStepMs = 20L, slideDistancePx = 16f),
                            onClick = {
                                expandSimPicker = false
                                onDismiss()
                                onOpenSettings()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PopViewActiveMiniChip(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .nextGenPressScale(pressedScale = 0.94f, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = extendedColors.incomingAccent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun PopViewSimChip(
    simMode: SimSelectionMode,
    label: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .nextGenPressScale(pressedScale = 0.94f, onClick = onClick)
            .testTag("opt_sim_minimized_chip"),
        shape = RoundedCornerShape(14.dp),
        color = if (expanded) colorScheme.primaryContainer else colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) colorScheme.primary else extendedColors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (simMode) {
                SimSelectionMode.SIM_1 -> SimCallIconWithBadge(
                    simNumber = 1,
                    iconTint = extendedColors.incomingAccent,
                    badgeTextColor = extendedColors.incomingAccent,
                    size = 17.dp
                )
                SimSelectionMode.SIM_2 -> SimCallIconWithBadge(
                    simNumber = 2,
                    iconTint = colorScheme.onSurface,
                    badgeTextColor = colorScheme.onSurface,
                    size = 17.dp
                )
                SimSelectionMode.ASK_EVERY_TIME -> Icon(
                    imageVector = Icons.Filled.SimCard,
                    contentDescription = label,
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (expanded) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                maxLines = 1
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = if (expanded) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PopViewSimSelectorRow(
    currentMode: SimSelectionMode,
    onSelectMode: (SimSelectionMode) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colorScheme.surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PopViewSimSegment(
            label = "Ask",
            selected = currentMode == SimSelectionMode.ASK_EVERY_TIME,
            onClick = { onSelectMode(SimSelectionMode.ASK_EVERY_TIME) },
            modifier = Modifier
                .weight(1f)
                .testTag("opt_sim_ask")
        )
        PopViewSimSegment(
            label = "Line 1",
            selected = currentMode == SimSelectionMode.SIM_1,
            onClick = { onSelectMode(SimSelectionMode.SIM_1) },
            modifier = Modifier
                .weight(1f)
                .testTag("opt_sim_1")
        )
        PopViewSimSegment(
            label = "Line 2",
            selected = currentMode == SimSelectionMode.SIM_2,
            onClick = { onSelectMode(SimSelectionMode.SIM_2) },
            modifier = Modifier
                .weight(1f)
                .testTag("opt_sim_2")
        )
    }
}

@Composable
private fun PopViewThemeChip(
    icon: ImageVector,
    label: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .nextGenPressScale(pressedScale = 0.94f, onClick = onClick)
            .testTag("opt_theme_minimized_chip"),
        shape = RoundedCornerShape(14.dp),
        color = if (expanded) colorScheme.primaryContainer else colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) colorScheme.primary else extendedColors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (expanded) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                maxLines = 1
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = if (expanded) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PopViewThemeSelectorRow(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    tagPrefix: String = "opt_theme"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PopViewSimSegment(
            label = stringResource(R.string.theme_mode_system),
            selected = themeMode == AppThemeMode.SYSTEM,
            onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
            unselectedColor = containerColor,
            modifier = Modifier
                .weight(1f)
                .testTag("${tagPrefix}_system")
        )
        PopViewSimSegment(
            label = stringResource(R.string.theme_mode_light),
            selected = themeMode == AppThemeMode.LIGHT,
            onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
            unselectedColor = containerColor,
            modifier = Modifier
                .weight(1f)
                .testTag("${tagPrefix}_light")
        )
        PopViewSimSegment(
            label = stringResource(R.string.theme_mode_dark),
            selected = themeMode == AppThemeMode.DARK,
            onClick = { onSelectThemeMode(AppThemeMode.DARK) },
            unselectedColor = containerColor,
            modifier = Modifier
                .weight(1f)
                .testTag("${tagPrefix}_dark")
        )
    }
}

@Composable
private fun PopViewSimSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unselectedColor: Color = MaterialTheme.colorScheme.surface
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colorScheme.primary else unselectedColor
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PopViewOptionRow(
    icon: ImageVector,
    title: String,
    accentColor: Color,
    testTag: String,
    iconBgColor: Color = MaterialTheme.colorScheme.surface,
    badge: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(18.dp))
            .nextGenPressScale(pressedScale = 0.965f, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (extendedColors.isDark) colorScheme.surface else colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.85.dp, extendedColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!badge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.primaryContainer
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PopViewToggleRow(
    icon: ImageVector,
    title: String,
    accentColor: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    iconBgColor: Color = MaterialTheme.colorScheme.surface,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (extendedColors.isDark) colorScheme.surface else colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.85.dp, extendedColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
