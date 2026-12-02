package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.AndroidAuthorityManager
import com.example.core.AndroidAuthoritySnapshot
import com.example.core.AppUpdateState
import com.example.core.AuthorityActionType
import com.example.core.AuthorityCapabilityStatus
import com.example.core.GitHubAppUpdater
import com.example.core.GitHubReleaseInfo
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.mengiSolidOutlinedButtonColors
import com.example.ui.components.mengiSolidTextFieldColors
import com.example.ui.theme.LocalMengiColors
import java.util.Locale

/**
 * Polished Samsung One UI 8.5 Software Update & System All Upgrade Hub for MengiCall.
 * Uses calm matte-blue, emerald, and warm ochre accents (zero harsh red).
 */
@Composable
fun AppUpdateScreenContent(
    updateState: AppUpdateState,
    autoUpdateEnabled: Boolean,
    effectiveRepo: String,
    canInstallPackages: Boolean,
    authoritySnapshot: AndroidAuthoritySnapshot,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onSaveGithubRepo: (String) -> Unit,
    onCheckNow: () -> Unit,
    onInstallReleaseNow: (GitHubReleaseInfo) -> Unit,
    onRequestInstallPermission: () -> Unit,
    onUpgradeSystemAll: () -> Unit,
    onInvokeAuthorityAction: (AuthorityActionType) -> Unit
) {
    val context = LocalContext.current
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme

    var repoInput by remember(effectiveRepo) { mutableStateOf(effectiveRepo) }
    var isEditingRepo by remember(effectiveRepo) { mutableStateOf(effectiveRepo.isBlank()) }

    val matteAccent = extendedColors.messageIconBlue
    val isBusy = updateState is AppUpdateState.Checking ||
        updateState is AppUpdateState.Downloading ||
        updateState is AppUpdateState.Verifying ||
        updateState is AppUpdateState.Installing

    val pulseTransition = rememberInfiniteTransition(label = "update_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isBusy) 1.07f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "update_orb_scale"
    )

    val statusTint = when (updateState) {
        is AppUpdateState.UpToDate, is AppUpdateState.Installed -> extendedColors.incomingAccent
        is AppUpdateState.Error, is AppUpdateState.PermissionRequired, AppUpdateState.RepoNotConfigured -> colorScheme.tertiary
        else -> matteAccent
    }

    val statusBadgeText = when (updateState) {
        AppUpdateState.Idle -> "Ready"
        AppUpdateState.RepoNotConfigured -> "Setup Needed"
        AppUpdateState.Checking -> "Checking"
        is AppUpdateState.UpToDate -> "Up to Date"
        is AppUpdateState.UpdateAvailable -> "New Release"
        is AppUpdateState.Downloading -> "Downloading"
        is AppUpdateState.Verifying -> "Verifying"
        is AppUpdateState.PermissionRequired -> "Permission"
        is AppUpdateState.Installing -> "Installing"
        is AppUpdateState.Installed -> "Updated"
        is AppUpdateState.Error -> "Notice"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .navigationBarsPadding()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Matte Hero Status Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("update_hero_card"),
            shape = RoundedCornerShape(28.dp),
            color = colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, extendedColors.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .scale(pulseScale)
                            .clip(RoundedCornerShape(20.dp))
                            .background(statusTint.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.mengicall_call_icon),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "MengiCall",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    letterSpacing = (-0.3).sp
                                ),
                                color = colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = statusTint.copy(alpha = if (extendedColors.isDark) 0.22f else 0.14f)
                            ) {
                                Text(
                                    text = statusBadgeText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    ),
                                    color = statusTint,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Installed version v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live Status Headline Container
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(0.9.dp, extendedColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val statusIcon = when (updateState) {
                            is AppUpdateState.UpToDate, is AppUpdateState.Installed -> Icons.Filled.CheckCircle
                            is AppUpdateState.Downloading -> Icons.Filled.CloudDownload
                            is AppUpdateState.Verifying -> Icons.Filled.VerifiedUser
                            is AppUpdateState.Installing, is AppUpdateState.PermissionRequired -> Icons.Filled.InstallMobile
                            is AppUpdateState.UpdateAvailable -> Icons.Filled.AutoAwesome
                            is AppUpdateState.Error -> Icons.Filled.Info
                            else -> Icons.Filled.SystemUpdate
                        }
                        if (updateState is AppUpdateState.Checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.4.dp,
                                color = matteAccent
                            )
                        } else {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = statusTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = updateStatusHeadline(updateState),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                lineHeight = 19.sp
                            ),
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Visual 4-Step Live Pipeline (shown whenever an update is detected or in progress)
                val activeStep = when (updateState) {
                    is AppUpdateState.Checking -> 0
                    is AppUpdateState.UpdateAvailable, is AppUpdateState.Downloading -> 1
                    is AppUpdateState.Verifying -> 2
                    is AppUpdateState.PermissionRequired, is AppUpdateState.Installing, is AppUpdateState.Installed -> 3
                    else -> -1
                }
                if (activeStep >= 0) {
                    UpdateProgressPipeline(
                        activeStep = activeStep,
                        allComplete = updateState is AppUpdateState.Installed,
                        accentColor = matteAccent,
                        completeColor = extendedColors.incomingAccent
                    )
                }

                // Live Download / Verify / Install Progress Bar
                when (updateState) {
                    is AppUpdateState.Downloading -> {
                        val smoothProgress by animateFloatAsState(
                            targetValue = (updateState.progressPercent / 100f).coerceIn(0f, 1f),
                            animationSpec = tween(220),
                            label = "download_progress"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(
                                progress = { smoothProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = matteAccent,
                                trackColor = matteAccent.copy(alpha = 0.18f),
                                strokeCap = StrokeCap.Round
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${updateState.release.tagName} • ${formatMb(updateState.downloadedBytes)} / ${formatMb(updateState.totalBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${updateState.progressPercent}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = matteAccent
                                )
                            }
                        }
                    }

                    is AppUpdateState.Verifying, is AppUpdateState.Installing -> {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = matteAccent,
                            trackColor = matteAccent.copy(alpha = 0.18f),
                            strokeCap = StrokeCap.Round
                        )
                    }

                    else -> Unit
                }

                // Release Notes Preview Card (when available)
                val releaseForNotes = when (updateState) {
                    is AppUpdateState.UpdateAvailable -> updateState.release
                    is AppUpdateState.Downloading -> updateState.release
                    is AppUpdateState.PermissionRequired -> updateState.release
                    is AppUpdateState.Error -> updateState.release
                    else -> null
                }
                if (releaseForNotes != null) {
                    ReleaseMetadataCard(
                        release = releaseForNotes,
                        accentColor = matteAccent
                    )
                }

                // Primary Action Button Area
                when (updateState) {
                    is AppUpdateState.PermissionRequired -> {
                        Button(
                            onClick = onRequestInstallPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("grant_auto_install_permission_btn"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = matteAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.allow_install_permission),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    is AppUpdateState.UpdateAvailable -> {
                        Button(
                            onClick = { onInstallReleaseNow(updateState.release) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("install_github_update_btn"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = matteAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.InstallMobile,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${stringResource(R.string.install_update_now)} (${updateState.release.tagName})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    is AppUpdateState.Error -> {
                        if (updateState.release != null) {
                            Button(
                                onClick = { onInstallReleaseNow(updateState.release) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("retry_github_update_btn"),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = matteAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Retry ${updateState.release.tagName}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    else -> Unit
                }

                if (!isBusy) {
                    val usePrimaryButton = updateState !is AppUpdateState.UpdateAvailable &&
                        updateState !is AppUpdateState.PermissionRequired &&
                        !(updateState is AppUpdateState.Error && updateState.release != null)
                    if (usePrimaryButton) {
                        Button(
                            onClick = onCheckNow,
                            enabled = effectiveRepo.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("check_github_updates_btn"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = matteAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.check_updates_now),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onCheckNow,
                            enabled = effectiveRepo.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("check_github_updates_btn"),
                            shape = RoundedCornerShape(16.dp),
                            colors = mengiSolidOutlinedButtonColors()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.check_updates_now),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // 2. Automatic Update & Android Self-Install Controls Card
        NextGenGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(matteAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                tint = matteAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.auto_update_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "Auto-detect, verify SHA-256 & install new releases",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = autoUpdateEnabled,
                        onCheckedChange = onToggleAutoUpdate,
                        modifier = Modifier.testTag("toggle_auto_update_switch")
                    )
                }

                // Compact Capability Pills Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UpdateCapabilityChip(
                        icon = Icons.Filled.VerifiedUser,
                        label = "SHA-256 Check",
                        tint = extendedColors.incomingAccent,
                        modifier = Modifier.weight(1f)
                    )
                    UpdateCapabilityChip(
                        icon = Icons.Filled.InstallMobile,
                        label = if (canInstallPackages) "Auto-Install Ready" else "Setup Permission",
                        tint = if (canInstallPackages) extendedColors.incomingAccent else colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!canInstallPackages) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    GitHubAppUpdater.createUnknownSourcesSettingsIntent(context)
                                )
                            }.onFailure {
                                AndroidAuthorityManager.openAppDetailsSettings(context)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_install_unknown_sources_btn"),
                        shape = RoundedCornerShape(16.dp),
                        colors = mengiSolidOutlinedButtonColors()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = matteAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Allow MengiCall to Auto-Install Updates",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 3. System All Upgrade & Telecom Authority Hub Card
        NextGenGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    (if (authoritySnapshot.isFullAuthorityActive) extendedColors.incomingAccent else matteAccent)
                                        .copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (authoritySnapshot.isFullAuthorityActive) {
                                    Icons.Filled.VerifiedUser
                                } else {
                                    Icons.Filled.AutoAwesome
                                },
                                contentDescription = null,
                                tint = if (authoritySnapshot.isFullAuthorityActive) extendedColors.incomingAccent else matteAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "System All Readiness & Authority",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "${authoritySnapshot.grantedCount}/${authoritySnapshot.totalCount} active (${authoritySnapshot.readinessPercent}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onUpgradeSystemAll,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = matteAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("upgrade_system_all_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Upgrade All",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { (authoritySnapshot.readinessPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = if (authoritySnapshot.isFullAuthorityActive) extendedColors.incomingAccent else matteAccent,
                    trackColor = matteAccent.copy(alpha = 0.16f),
                    strokeCap = StrokeCap.Round
                )

                authoritySnapshot.items.forEach { item ->
                    SystemAuthorityItemRow(
                        item = item,
                        accentColor = matteAccent,
                        grantedColor = extendedColors.incomingAccent,
                        onAction = { onInvokeAuthorityAction(item.actionType) }
                    )
                }
            }
        }

        // 4. GitHub Releases Source Card
        NextGenGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(matteAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = matteAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "GitHub Release Channel",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = effectiveRepo.ifBlank { "Not connected yet" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (effectiveRepo.isNotBlank()) matteAccent else colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (effectiveRepo.isNotBlank() && !isEditingRepo) {
                        TextButton(
                            onClick = { isEditingRepo = true },
                            modifier = Modifier.testTag("edit_github_repo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit repository",
                                tint = matteAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Edit",
                                color = matteAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isEditingRepo || effectiveRepo.isBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = repoInput,
                            onValueChange = { repoInput = it },
                            label = { Text(stringResource(R.string.github_repo_label)) },
                            placeholder = { Text("username/MengiCall") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = mengiSolidTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_repo_input")
                        )
                        Button(
                            onClick = {
                                onSaveGithubRepo(repoInput)
                                isEditingRepo = false
                            },
                            enabled = GitHubAppUpdater.normalizeRepoSlug(repoInput).isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_github_repo_btn"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = matteAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "Save & Check Releases",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemAuthorityItemRow(
    item: AuthorityCapabilityStatus,
    accentColor: Color,
    grantedColor: Color,
    onAction: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(0.8.dp, extendedColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (item.granted) Icons.Filled.CheckCircle else Icons.Filled.Security,
                    contentDescription = null,
                    tint = if (item.granted) grantedColor else accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (item.granted) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = grantedColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = item.actionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = grantedColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            } else {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.testTag("authority_action_${item.id}")
                ) {
                    Text(
                        text = item.actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateProgressPipeline(
    activeStep: Int,
    allComplete: Boolean,
    accentColor: Color,
    completeColor: Color
) {
    val steps = listOf("Check", "Download", "Verify", "Install")
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { index, label ->
            val isDone = allComplete || index < activeStep
            val isCurrent = !allComplete && index == activeStep
            val dotColor = when {
                isDone -> completeColor
                isCurrent -> accentColor
                else -> colorScheme.outlineVariant
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = if (isDone || isCurrent) 0.2f else 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = label,
                            tint = completeColor,
                            modifier = Modifier.size(15.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(if (isCurrent) 10.dp else 7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isCurrent || isDone) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = if (isCurrent || isDone) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ReleaseMetadataCard(
    release: GitHubReleaseInfo,
    accentColor: Color
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(0.9.dp, extendedColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = release.title.ifBlank { "MengiCall ${release.tagName}" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (release.apkSizeBytes > 0L) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatMb(release.apkSizeBytes),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor
                    )
                }
            }
            if (release.releaseNotes.isNotBlank()) {
                Text(
                    text = release.releaseNotes.take(420),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UpdateCapabilityChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(0.9.dp, extendedColors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                ),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun updateStatusHeadline(state: AppUpdateState): String = when (state) {
    AppUpdateState.Idle -> "Automatic GitHub Releases updater is active"
    AppUpdateState.RepoNotConfigured -> "Connect your GitHub repository (owner/repo) to receive automatic releases"
    AppUpdateState.Checking -> "Checking GitHub Releases for a newer version..."
    is AppUpdateState.UpToDate -> "You have the latest version installed (v${state.currentVersion})"
    is AppUpdateState.UpdateAvailable -> "New release ${state.release.tagName} is ready to install"
    is AppUpdateState.Downloading -> "Downloading ${state.release.tagName} automatically (${state.progressPercent}%)"
    is AppUpdateState.Verifying -> "Verifying ${state.release.tagName} SHA-256 package integrity..."
    is AppUpdateState.PermissionRequired -> "Allow auto-install once to finish installing ${state.release.tagName}"
    is AppUpdateState.Installing -> "Installing MengiCall ${state.release.tagName}..."
    is AppUpdateState.Installed -> "MengiCall v${state.versionName} installed successfully"
    is AppUpdateState.Error -> state.message
}

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
