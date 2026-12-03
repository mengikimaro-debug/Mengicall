package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.AndroidAuthoritySnapshot
import com.example.core.AppUpdateState
import com.example.core.AuthorityActionType
import com.example.core.AuthorityCapabilityStatus
import com.example.core.GitHubAppUpdater
import com.example.core.GitHubReleaseInfo
import com.example.ui.components.MengiMotion
import com.example.ui.components.mengiSolidOutlinedButtonColors
import com.example.ui.components.mengiSolidTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors
import java.util.Locale

/**
 * Circular Orbital Emblem for the Software Update Hero Card.
 * Renders a dynamic orbital arc during active checks/downloads/installations and a luminous halo when ready.
 */
@Composable
internal fun UpdateOrbitalEmblem(
    updateState: AppUpdateState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val isBusy = updateState is AppUpdateState.Checking ||
        updateState is AppUpdateState.Downloading ||
        updateState is AppUpdateState.Verifying ||
        updateState is AppUpdateState.Installing

    val downloadFraction = (updateState as? AppUpdateState.Downloading)
        ?.let { (it.progressPercent / 100f).coerceIn(0f, 1f) }
    val animatedDownloadArc by animateFloatAsState(
        targetValue = downloadFraction ?: 0f,
        animationSpec = MengiMotion.spatialSpring(),
        label = "orbital_download_arc"
    )

    val infinite = rememberInfiniteTransition(label = "orbital_emblem_anim")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbital_spin"
    )
    val haloScale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = if (isBusy) 1.06f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbital_halo"
    )

    Box(
        modifier = modifier.size(86.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer ambient breathing halo
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(haloScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (extendedColors.isDark) 0.28f else 0.18f),
                            accentColor.copy(alpha = 0.03f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Orbital progress / status track
        Canvas(modifier = Modifier.size(78.dp)) {
            val strokeWidth = 3.5.dp.toPx()
            drawArc(
                color = accentColor.copy(alpha = if (extendedColors.isDark) 0.22f else 0.16f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            when {
                downloadFraction != null -> {
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = (animatedDownloadArc * 360f).coerceAtLeast(10f),
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                isBusy -> {
                    drawArc(
                        color = accentColor,
                        startAngle = spinAngle - 90f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                updateState is AppUpdateState.UpToDate || updateState is AppUpdateState.Installed -> {
                    drawArc(
                        color = accentColor.copy(alpha = 0.85f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        // Core rounded MengiCall emblem
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
        ) {
            Image(
                painter = painterResource(id = R.drawable.mengicall_call_icon),
                contentDescription = stringResource(R.string.cd_app_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .padding(3.dp)
                    .clip(CircleShape)
            )
        }
    }
}

/**
 * 4-Stage Connected Software Update Pipeline with animated progress connectors and spring checks.
 */
@Composable
internal fun UpdateConnectedPipeline(
    state: AppUpdateState,
    accentColor: Color,
    completeColor: Color
) {
    val colorScheme = MaterialTheme.colorScheme
    val extendedColors = LocalMengiColors.current

    val activeStep = when (state) {
        AppUpdateState.Checking -> 0
        is AppUpdateState.UpdateAvailable -> 1
        is AppUpdateState.Downloading -> 1
        is AppUpdateState.Verifying -> 2
        is AppUpdateState.PermissionRequired, is AppUpdateState.Installing -> 3
        is AppUpdateState.Installed, is AppUpdateState.UpToDate -> 4
        else -> -1
    }

    val stages = listOf("Check", "Download", "Verify", "Install")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceVariant.copy(alpha = if (extendedColors.isDark) 0.72f else 0.85f),
        border = BorderStroke(0.9.dp, extendedColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Nodes + animated connecting bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stages.forEachIndexed { index, label ->
                    val isDone = activeStep > index
                    val isCurrent = activeStep == index
                    val nodeColor by animateColorAsState(
                        targetValue = when {
                            isDone -> completeColor
                            isCurrent -> accentColor
                            else -> colorScheme.outline.copy(alpha = 0.45f)
                        },
                        animationSpec = tween(260),
                        label = "pipeline_node_$index"
                    )
                    val nodeBg by animateColorAsState(
                        targetValue = when {
                            isDone -> completeColor.copy(alpha = 0.16f)
                            isCurrent -> accentColor.copy(alpha = 0.18f)
                            else -> colorScheme.surface
                        },
                        animationSpec = tween(260),
                        label = "pipeline_bg_$index"
                    )
                    val nodeScale by animateFloatAsState(
                        targetValue = if (isCurrent) 1.12f else 1f,
                        animationSpec = MengiMotion.spatialSpring(),
                        label = "pipeline_scale_$index"
                    )

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .scale(nodeScale)
                            .clip(CircleShape)
                            .background(nodeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = label,
                                tint = completeColor,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(if (isCurrent) 11.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(nodeColor)
                            )
                        }
                    }

                    if (index < stages.lastIndex) {
                        val connectorFill by animateFloatAsState(
                            targetValue = when {
                                activeStep > index + 1 -> 1f
                                activeStep == index + 1 -> 1f
                                activeStep == index -> 0.45f
                                else -> 0f
                            },
                            animationSpec = MengiMotion.spatialSpring(),
                            label = "pipeline_connector_$index"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(colorScheme.outline.copy(alpha = 0.25f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(connectorFill.coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (isDone) completeColor else accentColor)
                            )
                        }
                    }
                }
            }

            // Stage labels aligned under nodes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                stages.forEachIndexed { index, label ->
                    val isDone = activeStep > index
                    val isCurrent = activeStep == index
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isCurrent || isDone) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp
                        ),
                        color = when {
                            isCurrent -> accentColor
                            isDone -> completeColor
                            else -> colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReleaseNotesShowcaseCard(
    release: GitHubReleaseInfo,
    accentColor: Color
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceVariant.copy(alpha = if (extendedColors.isDark) 0.75f else 0.9f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.26f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NewReleases,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = release.title.ifBlank { "MengiCall ${release.tagName}" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (release.apkSizeBytes > 0L) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = formatUpdateMb(release.apkSizeBytes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            if (release.releaseNotes.isNotBlank()) {
                Text(
                    text = release.releaseNotes.take(460),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun UpdateCapabilityBadge(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceVariant.copy(alpha = if (extendedColors.isDark) 0.72f else 0.86f),
        border = BorderStroke(0.9.dp, extendedColors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp)
                )
            }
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

@Composable
internal fun SystemAllAuthorityStudioCard(
    authoritySnapshot: AndroidAuthoritySnapshot,
    matteAccent: Color,
    onUpgradeSystemAll: () -> Unit,
    onInvokeAuthorityAction: (AuthorityActionType) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val allGranted = authoritySnapshot.isFullAuthorityActive
    val readinessColor = if (allGranted) extendedColors.incomingAccent else matteAccent
    var showDetails by remember { mutableStateOf(!allGranted) }

    val animatedReadiness by animateFloatAsState(
        targetValue = (authoritySnapshot.readinessPercent / 100f).coerceIn(0f, 1f),
        animationSpec = MengiMotion.spatialSpring(),
        label = "system_all_readiness"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = MengiMotion.spatialSpring()),
        shape = RoundedCornerShape(26.dp),
        color = colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (allGranted) extendedColors.incomingAccent.copy(alpha = 0.35f) else extendedColors.cardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showDetails = !showDetails },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(readinessColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (allGranted) Icons.Filled.VerifiedUser else Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = readinessColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "System All Readiness",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = if (allGranted) {
                                "All Android phone & install privileges active"
                            } else {
                                "${authoritySnapshot.grantedCount} of ${authoritySnapshot.totalCount} capabilities enabled"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = readinessColor.copy(alpha = if (extendedColors.isDark) 0.22f else 0.14f)
                    ) {
                        Text(
                            text = "${authoritySnapshot.readinessPercent}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = readinessColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = if (showDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showDetails) "Collapse details" else "Expand details",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedReadiness },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = readinessColor,
                trackColor = readinessColor.copy(alpha = 0.15f),
                strokeCap = StrokeCap.Round
            )

            if (!allGranted) {
                Button(
                    onClick = onUpgradeSystemAll,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = matteAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("upgrade_system_all_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Grant Missing System Privileges",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            AnimatedVisibility(
                visible = showDetails,
                enter = expandVertically(MengiMotion.spatialSpring()) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    authoritySnapshot.items.forEach { item ->
                        AuthorityStudioRow(
                            item = item,
                            accentColor = matteAccent,
                            grantedColor = extendedColors.incomingAccent,
                            onAction = { onInvokeAuthorityAction(item.actionType) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorityStudioRow(
    item: AuthorityCapabilityStatus,
    accentColor: Color,
    grantedColor: Color,
    onAction: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceVariant.copy(alpha = if (extendedColors.isDark) 0.72f else 0.85f),
        border = BorderStroke(
            width = 0.85.dp,
            color = if (item.granted) grantedColor.copy(alpha = 0.30f) else extendedColors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.granted) grantedColor.copy(alpha = 0.16f)
                        else accentColor.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.granted) Icons.Filled.CheckCircle else Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = if (item.granted) grantedColor else accentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.granted) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = grantedColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = grantedColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    colors = mengiSolidOutlinedButtonColors(),
                    modifier = Modifier.testTag("authority_action_${item.id}")
                ) {
                    Text(
                        text = item.actionLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun GithubReleaseChannelCard(
    effectiveRepo: String,
    matteAccent: Color,
    onSaveGithubRepo: (String) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    var repoInput by remember(effectiveRepo) { mutableStateOf(effectiveRepo) }
    var isEditingRepo by remember(effectiveRepo) { mutableStateOf(effectiveRepo.isBlank()) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = MengiMotion.spatialSpring()),
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surface,
        border = BorderStroke(1.dp, extendedColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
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
                    Column {
                        Text(
                            text = "Release Channel",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = effectiveRepo.ifBlank { "Not configured" },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = if (effectiveRepo.isBlank()) colorScheme.tertiary else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (effectiveRepo.isNotBlank()) {
                    TextButton(
                        onClick = { isEditingRepo = !isEditingRepo },
                        modifier = Modifier.testTag("edit_github_repo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = matteAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isEditingRepo) "Close" else "Edit",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = matteAccent
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isEditingRepo,
                enter = expandVertically(MengiMotion.spatialSpring()) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text(stringResource(R.string.github_repo_label)) },
                        placeholder = { Text("owner/mengicall") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = mengiSolidTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_repo_input")
                    )
                    Button(
                        onClick = {
                            val normalized = GitHubAppUpdater.normalizeRepoSlug(repoInput)
                            if (normalized.isNotBlank()) {
                                repoInput = normalized
                                onSaveGithubRepo(normalized)
                                isEditingRepo = false
                            }
                        },
                        enabled = GitHubAppUpdater.normalizeRepoSlug(repoInput).isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = matteAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_github_repo_btn")
                    ) {
                        Text(
                            text = "Save Channel & Check Now",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

internal fun formatUpdateMb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
