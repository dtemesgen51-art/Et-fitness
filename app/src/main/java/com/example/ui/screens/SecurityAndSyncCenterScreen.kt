package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.BiometricCapability
import com.example.core.DataExportManager
import com.example.core.MfaState
import com.example.core.SyncConfig
import com.example.core.SyncStatus
import com.example.core.TotpMfaManager
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityAndSyncCenterScreen(
    biometricCapability: BiometricCapability,
    biometricLockEnabled: Boolean,
    mfaState: MfaState,
    latestRecoveryCodes: List<String>,
    syncConfig: SyncConfig,
    isSyncingNow: Boolean,
    onToggleBiometricLock: (Boolean) -> Unit,
    onTestBiometricNow: () -> Unit,
    onLockAppNow: () -> Unit,
    onEnableTotpMfa: (secretBase32: String, code: String) -> Boolean,
    onDisableTotpMfa: () -> Unit,
    onDismissRecoveryCodes: () -> Unit,
    onBuildBackupEnvelope: (passphrase: String) -> Result<String>,
    onRestoreBackupEnvelope: (envelope: String, passphrase: String) -> Unit,
    onSaveSyncConfig: (url: String, token: String, autoSync: Boolean) -> Unit,
    onTriggerSyncNow: () -> Unit,
    onTestSyncErrorAlert: () -> Unit,
    onBuildCsvExport: (scope: String) -> String,
    onBuildJsonExport: () -> String,
    onGeneratePdfFile: () -> java.io.File,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // MFA Setup State
    var showMfaSetup by remember { mutableStateOf(false) }
    var pendingSecret by remember { mutableStateOf(TotpMfaManager.generateSecretBase32()) }
    var mfaCodeInput by remember { mutableStateOf("") }
    var liveDemoCode by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(30) }

    LaunchedEffect(showMfaSetup, pendingSecret) {
        while (showMfaSetup) {
            liveDemoCode = TotpMfaManager.generateCurrentCode(pendingSecret)
            secondsLeft = TotpMfaManager.secondsRemainingInWindow()
            delay(1000L)
        }
    }

    // Encrypted Backup State
    var backupPassphrase by remember { mutableStateOf("") }
    var pendingRestoreText by remember { mutableStateOf<String?>(null) }

    // Sync Config State
    var serverUrlInput by remember(syncConfig.serverUrl) { mutableStateOf(syncConfig.serverUrl) }
    var bearerTokenInput by remember(syncConfig.bearerToken) { mutableStateOf(syncConfig.bearerToken) }
    var autoSyncToggle by remember(syncConfig.autoSyncEnabled) { mutableStateOf(syncConfig.autoSyncEnabled) }

    // Export Staging
    var pendingTextExport by remember { mutableStateOf<String?>(null) }
    var pendingPdfFile by remember { mutableStateOf<java.io.File?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val content = pendingTextExport ?: return@rememberLauncherForActivityResult
        pendingTextExport = null
        if (uri != null) {
            DataExportManager.writeTextToUri(context, uri, content)
                .onSuccess { onNotify("Encrypted .efbackup saved! You can upload it to Drive or Cloud.") }
                .onFailure { onNotify("Save failed: ${it.localizedMessage}") }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            DataExportManager.readTextFromUri(context, uri)
                .onSuccess { raw ->
                    pendingRestoreText = raw
                    onNotify("Encrypted backup loaded. Enter passphrase to restore.")
                }
                .onFailure { onNotify("Could not read file: ${it.localizedMessage}") }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingTextExport ?: return@rememberLauncherForActivityResult
        pendingTextExport = null
        if (uri != null) {
            DataExportManager.writeTextToUri(context, uri, content)
                .onSuccess { onNotify("CSV file exported!") }
                .onFailure { onNotify("CSV export failed: ${it.localizedMessage}") }
        }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingTextExport ?: return@rememberLauncherForActivityResult
        pendingTextExport = null
        if (uri != null) {
            DataExportManager.writeTextToUri(context, uri, content)
                .onSuccess { onNotify("JSON archive exported!") }
                .onFailure { onNotify("JSON export failed: ${it.localizedMessage}") }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pdf = pendingPdfFile ?: return@rememberLauncherForActivityResult
        pendingPdfFile = null
        if (uri != null) {
            DataExportManager.copyFileToUri(context, pdf, uri)
                .onSuccess { onNotify("PDF report saved!") }
                .onFailure { onNotify("PDF save failed: ${it.localizedMessage}") }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("security_center_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Security, Sync & Exports",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "AES-256-GCM at rest • TLS in transit • Offline ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Biometric App Lock Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Biometric Vault Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(biometricCapability.statusLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = biometricLockEnabled,
                                onCheckedChange = onToggleBiometricLock,
                                modifier = Modifier.testTag("biometric_lock_switch")
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onTestBiometricNow,
                                enabled = biometricCapability.isAvailable,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Test Prompt")
                            }
                            if (biometricLockEnabled || mfaState.enabled) {
                                Button(
                                    onClick = onLockAppNow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Lock Now")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Multi-Factor Authentication (TOTP 2FA)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (mfaState.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Multi-Factor Auth (TOTP 2FA)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (mfaState.enabled) "Active • ${mfaState.recoveryCodesRemaining} recovery codes left"
                                    else "Add RFC 6238 6-digit authenticator protection",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!mfaState.enabled) {
                            if (!showMfaSetup) {
                                Button(
                                    onClick = {
                                        pendingSecret = TotpMfaManager.generateSecretBase32()
                                        mfaCodeInput = ""
                                        showMfaSetup = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("mfa_start_setup_button")
                                ) {
                                    Text("Set Up 2FA Authenticator", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("Secret Key (Base32):", style = MaterialTheme.typography.labelLarge)
                                        Text(pendingSecret, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(pendingSecret))
                                                    onNotify("Base32 secret copied!")
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Copy Key")
                                            }
                                            Text(
                                                text = "Live Code: $liveDemoCode (${secondsLeft}s)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.align(Alignment.CenterVertically)
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = mfaCodeInput,
                                    onValueChange = { mfaCodeInput = it.filter(Char::isDigit).take(6) },
                                    label = { Text("Enter 6-digit code to activate") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (onEnableTotpMfa(pendingSecret, mfaCodeInput)) {
                                                showMfaSetup = false
                                                mfaCodeInput = ""
                                            }
                                        },
                                        enabled = mfaCodeInput.length == 6,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Activate 2FA", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { showMfaSetup = false },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onDisableTotpMfa,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Disable 2FA")
                            }
                        }

                        AnimatedVisibility(visible = latestRecoveryCodes.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        "Save Your 8 One-Time Recovery Codes",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        latestRecoveryCodes.joinToString("   "),
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(latestRecoveryCodes.joinToString("\n")))
                                                onNotify("Recovery codes copied!")
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Copy All")
                                        }
                                        OutlinedButton(
                                            onClick = onDismissRecoveryCodes,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("I Saved Them")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Encrypted Cloud / Drive Backup (.efbackup)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Encrypted Cloud Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Save passphrase-locked .efbackup files directly to Google Drive, OneDrive, Samsung Cloud, or device storage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedTextField(
                            value = backupPassphrase,
                            onValueChange = { backupPassphrase = it },
                            label = { Text("Backup Passphrase (min 8 characters)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onBuildBackupEnvelope(backupPassphrase)
                                        .onSuccess { envelope ->
                                            pendingTextExport = envelope
                                            createBackupLauncher.launch("ethiofitness_backup.efbackup")
                                        }
                                        .onFailure { onNotify(it.localizedMessage ?: "Enter an 8+ char passphrase.") }
                                },
                                enabled = backupPassphrase.length >= 8,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_encrypted_backup_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Backup", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pick_encrypted_backup_button")
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore", maxLines = 1)
                            }
                        }
                        AnimatedVisibility(visible = pendingRestoreText != null) {
                            Button(
                                onClick = {
                                    val blob = pendingRestoreText ?: return@Button
                                    onRestoreBackupEnvelope(blob, backupPassphrase)
                                    pendingRestoreText = null
                                },
                                enabled = backupPassphrase.length >= 8,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = Color(0xFF1F1300)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Decrypt & Restore Loaded File", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 4. Online HTTPS TLS Encrypted Sync + Background Worker + Push Alerts
            item {
                val statusIcon = when (syncConfig.lastStatus) {
                    SyncStatus.OK -> Icons.Rounded.CloudDone
                    SyncStatus.ERROR -> Icons.Rounded.CloudOff
                    SyncStatus.SYNCING -> Icons.Rounded.CloudSync
                    else -> Icons.Rounded.Security
                }
                val statusColor = when (syncConfig.lastStatus) {
                    SyncStatus.OK -> MaterialTheme.colorScheme.primary
                    SyncStatus.ERROR -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.secondary
                }
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(statusIcon, contentDescription = null, tint = statusColor)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Encrypted HTTPS Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (syncConfig.serverUrl.isBlank()) "Local Vault Active • Optional server not configured"
                                    else "${syncConfig.lastStatus.label} • ${syncConfig.totalSyncSuccessCount} OK / ${syncConfig.totalSyncErrorCount} Err",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!syncConfig.lastError.isNullOrBlank()) {
                            Text(
                                text = "Last error: ${syncConfig.lastError}",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedTextField(
                            value = serverUrlInput,
                            onValueChange = { serverUrlInput = it },
                            label = { Text("HTTPS Sync Endpoint URL (optional)") },
                            placeholder = { Text("https://sync.yourdomain.com/v1/vault") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bearerTokenInput,
                            onValueChange = { bearerTokenInput = it },
                            label = { Text("Bearer Token (stored encrypted)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Automatic Background Sync (15 min)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = autoSyncToggle, onCheckedChange = { autoSyncToggle = it })
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onSaveSyncConfig(serverUrlInput, bearerTokenInput, autoSyncToggle) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Save Sync Config")
                            }
                            OutlinedButton(
                                onClick = onTriggerSyncNow,
                                enabled = !isSyncingNow && syncConfig.serverUrl.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                if (isSyncingNow) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Now")
                            }
                            OutlinedButton(
                                onClick = onTestSyncErrorAlert,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Test Alert")
                            }
                        }
                    }
                }
            }

            // 5. PDF / CSV / JSON Export Center
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Reports & Data Exports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Export your encrypted fitness, workout, heart-rate, and audit records in PDF, CSV, or JSON.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    runCatching { onGeneratePdfFile() }
                                        .onSuccess { pdf ->
                                            pendingPdfFile = pdf
                                            createPdfLauncher.launch("ethiofitness_report.pdf")
                                        }
                                        .onFailure { onNotify("PDF error: ${it.localizedMessage}") }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching { onGeneratePdfFile() }
                                        .onSuccess { pdf ->
                                            DataExportManager.shareFile(context, pdf, "application/pdf", "Share EthioFitness PDF Report")
                                        }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingTextExport = onBuildCsvExport("all")
                                    createCsvLauncher.launch("ethiofitness_all_data.csv")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_csv_button")
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export CSV")
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingTextExport = onBuildJsonExport()
                                    createJsonLauncher.launch("ethiofitness_archive.json")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_json_button")
                            ) {
                                Text("Export JSON")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(64.dp)) }
        }
    }
}
