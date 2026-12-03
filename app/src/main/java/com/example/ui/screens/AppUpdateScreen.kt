package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.AndroidAuthoritySnapshot
import com.example.core.AppUpdateState
import com.example.core.AuthorityActionType
import com.example.core.GitHubAppUpdater
import com.example.core.GitHubReleaseInfo
import com.example.ui.components.MengiMotion
import com.example.ui.components.mengiKineticCascade
import com.example.ui.components.mengiSolidOutlinedButtonColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors

/**
 * Flagship Software Update Studio & System All Upgrade Hub for MengiCall.
 * Features an atmospheric radial hero showcase, live circular orbital download ring,
 * version-upgrade comparison pill, connected 4-stage pipeline, and crisp System All controls.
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
    val matteAccent = extendedColors.messageIconBlue
    val installedSigningKey = remember(context) {
        GitHubAppUpdater.getInstalledSigningKeyShortId(context)
    }

    val isBusy = updateState is AppUpdateState.Checking ||
        updateState is AppUpdateState.Downloading ||
        updateState is AppUpdateState.Verifying ||
        updateState is AppUpdateState.Installing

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
        is AppUpdateState.UpdateAvailable -> "New Version"
        is AppUpdateState.Downloading -> "${updateState.progressPercent}%"
        is AppUpdateState.Verifying -> "Verifying"
        is AppUpdateState.PermissionRequired -> "Permission"
        is AppUpdateState.Installing -> "Installing"
        is AppUpdateState.Installed -> "Updated"
        is AppUpdateState.Error -> "Notice"
    }

    val activeRelease: GitHubReleaseInfo? = when (updateState) {
        is AppUpdateState.UpdateAvailable -> updateState.release
        is AppUpdateState.Downloading -> updateState.release
        is AppUpdateState.Verifying -> updateState.release
        is AppUpdateState.PermissionRequired -> updateState.release
        is AppUpdateState.Installing -> updateState.release
        else -> null
    }

    val animatedDownloadProgress by animateFloatAsState(
        targetValue = (updateState as? AppUpdateState.Downloading)
            ?.let { (it.progressPercent / 100f).coerceIn(0f, 1f) } ?: 0f,
        animationSpec = MengiMotion.spatialSpring(),
        label = "hero_download_progress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .navigationBarsPadding()
            .animateContentSize(animationSpec = MengiMotion.spatialSpring()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Flagship Atmospheric Software Update Hero Showcase
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .mengiKineticCascade(index = 0)
                .testTag("update_hero_card"),
            shape = RoundedCornerShape(30.dp),
            color = colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, extendedColors.cardBorder)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                val statusContainerColor = when (updateState) {
                    is AppUpdateState.UpToDate, is AppUpdateState.Installed -> extendedColors.incomingContainer
                    is AppUpdateState.Error -> extendedColors.emergencyContainer
                    is AppUpdateState.PermissionRequired -> colorScheme.tertiaryContainer
                    else -> colorScheme.primaryContainer
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Solid Flat Status Pill at top
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = statusContainerColor,
                        border = BorderStroke(0.9.dp, extendedColors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusTint)
                            )
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = statusTint
                            )
                        }
                    }

                    // Orbital Animated Emblem
                    UpdateOrbitalEmblem(
                        updateState = updateState,
                        accentColor = statusTint
                    )

                    // App Title & Version Comparison Pill
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "MengiCall OS",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                letterSpacing = (-0.4).sp
                            ),
                            color = colorScheme.onSurface
                        )

                        if (activeRelease != null) {
                            // Sleek Version Upgrade Comparison Pill: v1.4.0 -> v1.5.0
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colorScheme.surfaceVariant,
                                border = BorderStroke(0.9.dp, extendedColors.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = statusTint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeRelease.tagName,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = statusTint
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE} • Key $installedSigningKey",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Live Animated Headline Banner
                    AnimatedContent(
                        targetState = updateStatusHeadline(updateState),
                        transitionSpec = {
                            scaleIn(initialScale = 0.97f, animationSpec = tween(160)) togetherWith
                                scaleOut(targetScale = 0.97f, animationSpec = tween(120))
                        },
                        label = "update_headline_anim"
                    ) { headline ->
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                lineHeight = 20.sp
                            ),
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }

                    // Live Progress Telemetry Bar (Downloading / Checking / Verifying / Installing)
                    when (updateState) {
                        is AppUpdateState.Downloading -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (updateState.totalBytes > 0L) {
                                            "${formatUpdateMb(updateState.downloadedBytes)} / ${formatUpdateMb(updateState.totalBytes)}"
                                        } else {
                                            "Downloading package..."
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${updateState.progressPercent}%",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = statusTint
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animatedDownloadProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    color = statusTint,
                                    trackColor = colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }

                        AppUpdateState.Checking,
                        is AppUpdateState.Verifying,
                        is AppUpdateState.Installing -> {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = statusTint,
                                trackColor = colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                        }

                        else -> Unit
                    }

                    // Connected 4-Stage Pipeline
                    UpdateConnectedPipeline(
                        state = updateState,
                        accentColor = matteAccent,
                        completeColor = extendedColors.incomingAccent
                    )

                    // Release Notes Showcase when available
                    if (activeRelease != null) {
                        ReleaseNotesShowcaseCard(
                            release = activeRelease,
                            accentColor = statusTint
                        )
                    }

                    // Primary & Secondary CTA Buttons
                    when (updateState) {
                        is AppUpdateState.PermissionRequired -> {
                            Button(
                                onClick = onRequestInstallPermission,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.tertiary,
                                    contentColor = colorScheme.onTertiary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("grant_auto_install_permission_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.InstallMobile,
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
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("install_github_update_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${stringResource(R.string.install_update_now)} (${updateState.release.tagName})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        is AppUpdateState.Error -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (updateState.release != null) {
                                    Button(
                                        onClick = { onInstallReleaseNow(updateState.release) },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("retry_github_update_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Retry Install",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = onCheckNow,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = mengiSolidOutlinedButtonColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("check_github_updates_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Check Again",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }

                        else -> {
                            Button(
                                onClick = onCheckNow,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary,
                                    disabledContainerColor = colorScheme.surfaceVariant,
                                    disabledContentColor = colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("check_github_updates_btn")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.2.dp,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = statusBadgeText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                } else {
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
                            }
                        }
                    }

                    // Compact 2-Column Security & In-Place Capability Badges
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UpdateCapabilityBadge(
                            icon = Icons.Filled.Security,
                            label = "SHA-256 Verified",
                            tint = extendedColors.incomingAccent,
                            modifier = Modifier.weight(1f)
                        )
                        UpdateCapabilityBadge(
                            icon = Icons.Filled.VerifiedUser,
                            label = "Keeps Your Data",
                            tint = matteAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Automatic Updates & Install Permission Studio Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .mengiKineticCascade(index = 1),
            shape = RoundedCornerShape(24.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, extendedColors.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.primaryContainer),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.auto_update_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Auto-check, download & verify new releases",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = autoUpdateEnabled,
                        onCheckedChange = onToggleAutoUpdate,
                        modifier = Modifier.testTag("toggle_auto_update_switch")
                    )
                }

                // Install Unknown Apps Readiness Row
                val installColor = if (canInstallPackages) extendedColors.incomingAccent else colorScheme.tertiary
                val installBg = if (canInstallPackages) extendedColors.incomingContainer else colorScheme.tertiaryContainer
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = installBg,
                    border = BorderStroke(0.9.dp, extendedColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (canInstallPackages) Icons.Filled.CheckCircle else Icons.Filled.Info,
                            contentDescription = null,
                            tint = installColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (canInstallPackages) "In-Place Installer Ready" else "Allow Package Installer",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = if (canInstallPackages) {
                                    "Upgrades seamlessly without uninstalling"
                                } else {
                                    "Enable once to install APK updates directly"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (!canInstallPackages) {
                            OutlinedButton(
                                onClick = onRequestInstallPermission,
                                shape = RoundedCornerShape(12.dp),
                                colors = mengiSolidOutlinedButtonColors(),
                                modifier = Modifier.testTag("open_install_unknown_sources_btn")
                            ) {
                                Text(
                                    text = "Enable",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. System All Readiness & Android Authority Card
        Box(modifier = Modifier.mengiKineticCascade(index = 2)) {
            SystemAllAuthorityStudioCard(
                authoritySnapshot = authoritySnapshot,
                matteAccent = matteAccent,
                onUpgradeSystemAll = onUpgradeSystemAll,
                onInvokeAuthorityAction = onInvokeAuthorityAction
            )
        }

        // 4. GitHub Release Channel Card
        Box(modifier = Modifier.mengiKineticCascade(index = 3)) {
            GithubReleaseChannelCard(
                effectiveRepo = effectiveRepo,
                matteAccent = matteAccent,
                onSaveGithubRepo = onSaveGithubRepo
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

private fun updateStatusHeadline(state: AppUpdateState): String = when (state) {
    AppUpdateState.Idle -> "Automatic GitHub Releases updater is standing by"
    AppUpdateState.RepoNotConfigured -> "Connect your GitHub repository (owner/repo) to receive automatic releases"
    AppUpdateState.Checking -> "Checking GitHub Releases for a newer version..."
    is AppUpdateState.UpToDate -> "You're running the latest release (v${state.currentVersion})"
    is AppUpdateState.UpdateAvailable -> "New release ${state.release.tagName} is ready to download and install"
    is AppUpdateState.Downloading -> "Downloading ${state.release.tagName} securely in the background"
    is AppUpdateState.Verifying -> "Verifying ${state.release.tagName} SHA-256 package integrity..."
    is AppUpdateState.PermissionRequired -> "Allow package installation once to complete ${state.release.tagName}"
    is AppUpdateState.Installing -> "Installing MengiCall ${state.release.tagName}..."
    is AppUpdateState.Installed -> "MengiCall v${state.versionName} installed successfully"
    is AppUpdateState.Error -> state.message
}
