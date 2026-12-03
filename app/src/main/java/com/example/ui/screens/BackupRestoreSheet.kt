package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.CloudUser
import com.example.data.CloudVaultBackup
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.NextGenIconOrb
import com.example.ui.components.NextGenSheetHeader
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.components.mengiSolidOutlinedButtonColors
import com.example.ui.components.mengiSolidTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified Premium Backup & Restore Hub supporting every method:
 * 1. Google Cloud Backup & Restore (Firebase Auth + Firestore)
 * 2. Local Storage / SD Card / Google Drive File (.mengibak via Android SAF)
 * 3. Share File Anywhere (WhatsApp, Email, Bluetooth, Nearby Share via FileProvider)
 * 4. Offline Recovery Code (Copy / Paste MENGICALL_BK2:...)
 */
@Composable
fun BackupRestoreSheetContent(
    cloudUser: CloudUser?,
    cloudBackups: List<CloudVaultBackup>,
    isBusy: Boolean,
    lastBackupMessage: String?,
    needsAddGoogleAccount: Boolean = false,
    onGoogleSignIn: () -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onAddGoogleAccountOnDevice: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onBackupToCloud: (label: String) -> Unit,
    onRestoreFromCloud: (backup: CloudVaultBackup) -> Unit,
    onDeleteCloudBackup: (backupId: String) -> Unit,
    onGenerateBackupBundle: (onReady: (String) -> Unit) -> Unit,
    onRestoreFromBackupBundle: (bundle: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extendedColors = LocalMengiColors.current

    var backupLabel by remember { mutableStateOf("MengiCall Backup") }
    var recoveryCodeInput by remember { mutableStateOf("") }
    var pendingFileContent by remember { mutableStateOf<String?>(null) }

    // SAF CreateDocument launcher for saving .mengibak to Device, SD Card, Drive, or USB
    val createFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val content = pendingFileContent
        pendingFileContent = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onShowMessage("Backup saved successfully")
            }.onFailure {
                onShowMessage("Could not write backup file: ${it.message}")
            }
        }
    }

    // SAF OpenDocument launcher for restoring .mengibak from Device, SD Card, Drive, or USB
    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val bundleText = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!bundleText.isNullOrBlank()) {
                onRestoreFromBackupBundle(bundleText)
            } else {
                onShowMessage("Could not read selected backup file")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isBusy) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp
                )
            }
        }

        if (!lastBackupMessage.isNullOrBlank()) {
            NextGenGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                accentColor = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = lastBackupMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // Cloud Backup & Restore (Google Account / Firestore)
        NextGenGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            accentColor = MaterialTheme.colorScheme.secondary
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NextGenIconOrb(
                        icon = Icons.Filled.CloudDone,
                        tint = MaterialTheme.colorScheme.secondary,
                        size = 34.dp,
                        iconSize = 18.dp,
                        cornerRadius = 11.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Cloud Backup",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (cloudUser == null) {
                    Button(
                        onClick = onGoogleSignIn,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("google_signin_backup_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isBusy) "Connecting Google..." else "Sign in with Google")
                    }
                    if (needsAddGoogleAccount) {
                        OutlinedButton(
                            onClick = onAddGoogleAccountOnDevice,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = mengiSolidOutlinedButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("add_gmail_account_backup_btn")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Gmail on Phone")
                        }
                    }
                } else {
                    // Keyed by authenticated UID so account switch cleanly rebinds UI state
                    key(cloudUser.uid) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cloudUser.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = cloudUser.email.ifBlank { "Google Account Connected" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onSwitchGoogleAccount,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("google_switch_account_backup_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwitchAccount,
                                        contentDescription = "Switch Google account",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = onGoogleSignOut,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("google_signout_backup_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Logout,
                                        contentDescription = "Sign out of Google Cloud Backup",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = backupLabel,
                            onValueChange = { backupLabel = it.take(80) },
                            label = { Text("Cloud Snapshot Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = mengiSolidTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { onBackupToCloud(backupLabel) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("cloud_backup_now_btn")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Backup to Cloud")
                        }

                        if (cloudBackups.isEmpty()) {
                            Text(
                                text = "No cloud backups",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Cloud Snapshots (${cloudBackups.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            cloudBackups.forEach { snap ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, extendedColors.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CloudDownload,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = snap.label.ifBlank { "Vault Backup" },
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val whenText = snap.createdAt?.time?.let { formatRelativeTimestamp(it) } ?: "Just now"
                                            Text(
                                                text = "${snap.contactCount} contacts • ${snap.blockedCount} blocked • ${snap.messageCount} msgs",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${snap.deviceName} • $whenText",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onRestoreFromCloud(snap) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = mengiSolidOutlinedButtonColors()
                                        ) {
                                            Text("Restore")
                                        }
                                        IconButton(
                                            onClick = { onDeleteCloudBackup(snap.id) },
                                            enabled = !isBusy
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete cloud backup",
                                                tint = extendedColors.emergency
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

        // File Backup (Save, Restore, Share in one card)
        NextGenGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NextGenIconOrb(
                        icon = Icons.Filled.SaveAlt,
                        tint = MaterialTheme.colorScheme.secondary,
                        size = 34.dp,
                        iconSize = 18.dp,
                        cornerRadius = 11.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "File Backup",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onGenerateBackupBundle { bundle ->
                                pendingFileContent = bundle
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                createFileLauncher.launch("MengiCall_Backup_$stamp.mengibak")
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_file_backup_btn")
                    ) {
                        Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = { openFileLauncher.launch(arrayOf("*/*")) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = mengiSolidOutlinedButtonColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_file_backup_btn")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
                OutlinedButton(
                    onClick = {
                        onGenerateBackupBundle { bundle ->
                            runCatching {
                                val dir = File(context.cacheDir, "backups").apply { mkdirs() }
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                val outFile = File(dir, "MengiCall_Backup_$stamp.mengibak")
                                outFile.writeText(bundle, Charsets.UTF_8)
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    outFile
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/octet-stream"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "MengiCall Backup")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Backup"))
                            }.onFailure {
                                onShowMessage("Could not share backup file: ${it.message}")
                            }
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = mengiSolidOutlinedButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("share_backup_file_btn")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share File")
                }
            }
        }

        // Recovery Code
        NextGenGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NextGenIconOrb(
                        icon = Icons.Filled.ContentCopy,
                        tint = extendedColors.goldAccent,
                        size = 34.dp,
                        iconSize = 18.dp,
                        cornerRadius = 11.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Recovery Code",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                OutlinedTextField(
                    value = recoveryCodeInput,
                    onValueChange = { recoveryCodeInput = it },
                    placeholder = { Text("Paste code") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = mengiSolidTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_code_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onGenerateBackupBundle { bundle ->
                                clipboard.setText(AnnotatedString(bundle))
                                recoveryCodeInput = bundle
                                onShowMessage("Backup code copied to clipboard")
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = mengiSolidOutlinedButtonColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_recovery_code_btn")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Code")
                    }
                    Button(
                        onClick = {
                            val code = recoveryCodeInput.trim().ifBlank {
                                clipboard.getText()?.text?.trim().orEmpty()
                            }
                            if (code.isBlank()) {
                                onShowMessage("Paste a backup code first")
                            } else {
                                onRestoreFromBackupBundle(code)
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_recovery_code_btn")
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore Code")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}
