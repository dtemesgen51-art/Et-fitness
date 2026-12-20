package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.EthioFitnessRules
import com.example.data.AdminUserActivitySummary
import com.example.model.BillingCycle
import com.example.model.PlanTier
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AdminApproveTarget(
    val userId: String,
    val fullName: String,
    val username: String,
    val phoneNumber: String,
    val email: String,
    val suggestedTier: PlanTier,
    val suggestedCycle: BillingCycle,
    val reportedAmountEtb: Int? = null
)

internal fun formatEtb(amount: Int): String {
    val formatted = NumberFormat.getIntegerInstance(Locale.US).format(amount)
    return "$formatted ETB"
}

internal fun formatShortDate(millis: Long?): String {
    if (millis == null || millis <= 0L) return "Recently"
    return SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(millis))
}

internal fun formatBytesLabel(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return ""
    return if (bytes >= 1024L * 1024L) {
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    } else {
        "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}

private fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}

@Composable
fun SuperAdminHeroHeader(
    adminEmail: String,
    lastSyncedMillis: Long?,
    isUnlocked: Boolean,
    isRefreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLock: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.28f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colorScheme.primaryContainer.copy(alpha = 0.85f),
                            colorScheme.surface,
                            colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("super_admin_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.secondary.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, colorScheme.secondary.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = colorScheme.secondary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Super-Admin Desk",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Telebirr Approvals & User Access",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isUnlocked) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onRefresh,
                                enabled = !isRefreshing,
                                modifier = Modifier.testTag("super_admin_refresh_button")
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh transactions",
                                        tint = colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(
                                onClick = onLock,
                                modifier = Modifier.testTag("super_admin_lock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Lock dashboard",
                                    tint = colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colorScheme.surface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = adminEmail.ifBlank { "Authorized Admin" },
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (lastSyncedMillis != null && isUnlocked) {
                        Text(
                            text = "Synced ${formatShortDate(lastSyncedMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminKpiGrid(
    pendingCount: Int,
    pendingRevenueEtb: Int,
    approvedCount: Int,
    activePaidUsersCount: Int,
    totalUsersCount: Int
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AdminKpiTile(
                label = "Pending Review",
                value = pendingCount.toString(),
                subtitle = if (pendingCount == 1) "1 Telebirr slip" else "$pendingCount Telebirr slips",
                icon = Icons.Rounded.PendingActions,
                accentColor = colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            AdminKpiTile(
                label = "Pending Value",
                value = NumberFormat.getIntegerInstance(Locale.US).format(pendingRevenueEtb),
                subtitle = "ETB awaiting approval",
                icon = Icons.Rounded.Payments,
                accentColor = colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AdminKpiTile(
                label = "Approved Slips",
                value = approvedCount.toString(),
                subtitle = "Verified transactions",
                icon = Icons.Rounded.CheckCircle,
                accentColor = colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            AdminKpiTile(
                label = "Active Paid / All",
                value = "$activePaidUsersCount / $totalUsersCount",
                subtitle = "Registered athletes",
                icon = Icons.Rounded.Group,
                accentColor = colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AdminKpiTile(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AdminRestrictedAccessCard(
    currentUserEmail: String,
    currentUserUid: String,
    isChecking: Boolean,
    onRecheck: () -> Unit,
    onSwitchAccount: () -> Unit,
    onGoBack: () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.2.dp, colorScheme.error.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colorScheme.errorContainer
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = "Restricted access",
                    tint = colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(34.dp)
                )
            }
            Text(
                text = "Restricted Super-Admin Area",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface
            )
            Text(
                text = "Telebirr transaction review and user subscription approvals are strictly limited to the verified Super-Admin Google account or UIDs listed under /admins/{uid} in Firestore.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Signed in as: ${currentUserEmail.ifBlank { "Unknown" }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "UID: ${currentUserUid.take(22)}…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                copyToClipboard(context, "User UID", currentUserUid, "UID copied!")
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("super_admin_denied_copy_uid_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UID", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRecheck,
                    enabled = !isChecking,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("super_admin_recheck_button")
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Re-check")
                    }
                }
                Button(
                    onClick = onSwitchAccount,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("super_admin_switch_account_button")
                ) {
                    Icon(Icons.Rounded.SwitchAccount, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Switch")
                }
            }

            TextButton(
                onClick = onGoBack,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("super_admin_denied_back_button")
            ) {
                Text("Return to EthioFitness")
            }
        }
    }
}

@Composable
fun AdminPasscodeUnlockCard(
    passcodePrompt: String,
    unlockButtonLabel: String,
    onUnlock: (String) -> Boolean
) {
    var passcodeInput by remember { mutableStateOf("") }
    var passcodeVisible by remember { mutableStateOf(false) }
    var passcodeError by remember { mutableStateOf<String?>(null) }

    fun submitPasscode() {
        if (onUnlock(passcodeInput)) {
            passcodeInput = ""
            passcodeError = null
        } else {
            passcodeError = "Invalid Super-Admin passcode. Please try again."
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Secondary Passcode Lock",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Extra protection before approving Telebirr payments",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = passcodePrompt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = passcodeInput,
                onValueChange = {
                    passcodeInput = it
                    passcodeError = null
                },
                label = { Text("Admin Passcode") },
                singleLine = true,
                visualTransformation = if (passcodeVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passcodeVisible = !passcodeVisible }) {
                        Icon(
                            imageVector = if (passcodeVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passcodeVisible) "Hide passcode" else "Show passcode"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitPasscode() }),
                isError = passcodeError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("super_admin_passcode_input")
            )

            if (passcodeError != null) {
                Text(
                    text = passcodeError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = { submitPasscode() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("super_admin_unlock_button")
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(unlockButtonLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AdminLastOtpBanner(
    userName: String,
    otpCode: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Backup 1-Time OTP for $userName",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = otpCode,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        copyToClipboard(context, "EthioFitness OTP", otpCode, "OTP copied!")
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("super_admin_copy_otp_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy OTP", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss OTP banner")
                }
            }
        }
    }
}

@Composable
fun AdminErrorBannerCard(
    errorMessage: String,
    currentUserEmail: String,
    currentUserUid: String,
    onRetry: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val context = LocalContext.current
    val isPermissionDenied = errorMessage.contains("PERMISSION_DENIED", ignoreCase = true) ||
        errorMessage.contains("permission", ignoreCase = true)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isPermissionDenied) "Firestore Admin Permission Denied" else "Could Not Load Records",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = if (isPermissionDenied) {
                    "Verify you are signed in with danitem077@gmail.com (verified email) or add your UID under /admins/{uid} in Firebase Console."
                } else {
                    errorMessage
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (currentUserEmail.isNotBlank()) {
                Text(
                    text = "Account: $currentUserEmail",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (currentUserUid.isNotBlank()) {
                    TextButton(
                        onClick = {
                            copyToClipboard(context, "Admin UID", currentUserUid, "UID copied!")
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy UID",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Copy UID", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Retry")
                }
                Button(
                    onClick = onSwitchAccount,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Switch")
                }
            }
        }
    }
}

@Composable
fun TelebirrTransactionCard(
    request: VerificationRequest,
    isBusy: Boolean,
    onInspectReceipt: (Bitmap, VerificationRequest) -> Unit,
    onApproveClick: (AdminApproveTarget) -> Unit,
    onRejectClick: (VerificationRequest) -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val uidKey = request.userId.ifBlank { request.id }
    val tier = PlanTier.fromRaw(request.requestedPlanTier).let {
        if (it == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
    }
    val cycle = BillingCycle.fromRaw(request.requestedBillingCycle)
    val amountEtb = request.amountEtb ?: EthioFitnessRules.priceEtbFor(tier, cycle)

    val statusColor = when (request.status.lowercase()) {
        "approved" -> colorScheme.primary
        "rejected" -> colorScheme.error
        else -> colorScheme.secondary
    }
    val statusLabel = when (request.status.lowercase()) {
        "approved" -> "APPROVED"
        "rejected" -> "REJECTED"
        else -> "PENDING"
    }

    val previewBitmap = remember(request.receiptPreviewBase64) {
        request.receiptPreviewBase64?.let { b64 ->
            try {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (_: Exception) {
                null
            }
        }
    }

    val submittedMillis = request.updatedAt?.toDate()?.time ?: request.createdAt?.toDate()?.time

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(
            width = if (request.status == "pending_verification") 1.2.dp else 1.dp,
            color = statusColor.copy(alpha = if (request.status == "pending_verification") 0.55f else 0.25f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row: Name + status badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val displayName = buildString {
                        append(request.fullName.ifBlank { "EthioFitness User" })
                        if (request.username.isNotBlank()) append(" (@${request.username})")
                    }
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = request.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Payment summary pill strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${tier.label.uppercase()} • ${cycle.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (tier == PlanTier.PREMIUM) colorScheme.secondary else colorScheme.primary
                        )
                        Text(
                            text = "Telebirr → ${request.telebirrAccount} • ${formatShortDate(submittedMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatEtb(amountEtb),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = colorScheme.onSurface
                    )
                }
            }

            // Phone + Copy row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Phone: ${request.phoneNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface
                )
                TextButton(
                    onClick = {
                        copyToClipboard(context, "Phone", request.phoneNumber, "Phone copied!")
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("copy_phone_$uidKey")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy phone", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
            }

            // Receipt screenshot preview (tap to inspect full-screen)
            if (previewBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onInspectReceipt(previewBitmap, request) }
                        .testTag("inspect_receipt_$uidKey")
                ) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Telebirr payment receipt for ${request.fullName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Inspect",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (!request.receiptFileName.isNullOrBlank()) {
                                val sizeStr = formatBytesLabel(request.receiptSizeBytes)
                                "File attached: ${request.receiptFileName}${if (sizeStr.isNotBlank()) " ($sizeStr)" else ""} — verify on @Ethiofitnesset"
                            } else {
                                "No image preview attached — verify slip on Telegram @Ethiofitnesset"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Approve / Reject Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (request.status != "rejected") {
                    OutlinedButton(
                        onClick = { onRejectClick(request) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.error),
                        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reject_tx_$uidKey")
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reject", fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = {
                        onApproveClick(
                            AdminApproveTarget(
                                userId = uidKey,
                                fullName = request.fullName.ifBlank { "EthioFitness User" },
                                username = request.username,
                                phoneNumber = request.phoneNumber,
                                email = request.email,
                                suggestedTier = tier,
                                suggestedCycle = cycle,
                                reportedAmountEtb = amountEtb
                            )
                        )
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(if (request.status == "rejected") 1f else 1.35f)
                        .height(48.dp)
                        .testTag("approve_tx_$uidKey")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (request.status == "approved") "Update Plan" else "Approve",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun AdminUserDirectoryCard(
    user: UserProfile,
    activitySummary: AdminUserActivitySummary?,
    onVerifyClick: (AdminApproveTarget) -> Unit,
    onLoadLogs: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val uidKey = user.userId.ifBlank { user.id }
    val statusColor = when (user.subscriptionStatus.lowercase()) {
        "active" -> colorScheme.primary
        "pending_verification" -> colorScheme.secondary
        "expired" -> colorScheme.error
        else -> colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val displayName = buildString {
                        append(user.fullName.ifBlank { "Unnamed User" })
                        if (user.username.isNotBlank()) append(" (@${user.username})")
                    }
                    Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(user.phoneNumber, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${user.planTier.uppercase()} • ${user.subscriptionStatus.replace("_", " ").uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!user.pendingOtpCode.isNullOrBlank() && user.pendingOtpUsed == false) {
                Text(
                    text = "Unused OTP: ${user.pendingOtpCode} (${user.pendingOtpPlanTier?.uppercase() ?: "PREMIUM"})",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onLoadLogs(uidKey) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_logs_user_$uidKey")
                ) {
                    Text("Activity Logs")
                }
                Button(
                    onClick = {
                        onVerifyClick(
                            AdminApproveTarget(
                                userId = uidKey,
                                fullName = user.fullName.ifBlank { "EthioFitness User" },
                                username = user.username,
                                phoneNumber = user.phoneNumber,
                                email = user.email,
                                suggestedTier = PlanTier.fromRaw(user.requestedPlanTier).let {
                                    if (it == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
                                },
                                suggestedCycle = BillingCycle.fromRaw(user.requestedBillingCycle)
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_verify_user_$uidKey")
                ) {
                    Text("Manage Plan", fontWeight = FontWeight.Bold)
                }
            }

            if (activitySummary != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Meals logged: ${activitySummary.mealCount}${activitySummary.latestMealName?.let { " (latest: $it)" } ?: ""}\n" +
                            "Workouts: ${activitySummary.completedWorkouts}/${activitySummary.workoutCount} completed" +
                            (activitySummary.latestWorkoutTitle?.let { " ($it)" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApproveTransactionDialog(
    target: AdminApproveTarget,
    isBusy: Boolean,
    onConfirmActivate: (PlanTier, BillingCycle) -> Unit,
    onConfirmGenerateOtp: (PlanTier, BillingCycle) -> Unit,
    onDismiss: () -> Unit
) {
    var chosenTier by remember(target) { mutableStateOf(target.suggestedTier) }
    var chosenCycle by remember(target) { mutableStateOf(target.suggestedCycle) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Approve ${target.fullName}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val handlePrefix = if (target.username.isNotBlank()) "@${target.username}\n" else ""
                Text(
                    text = "$handlePrefix${target.phoneNumber}\n${target.email}" +
                        (target.reportedAmountEtb?.let { "\nReported slip: ${formatEtb(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Subscription Tier", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PlanTier.ECONOMY, PlanTier.PREMIUM).forEach { tier ->
                        FilterChip(
                            selected = chosenTier == tier,
                            onClick = { chosenTier = tier },
                            label = { Text(tier.label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                Text("Billing Cycle", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BillingCycle.MONTHLY, BillingCycle.ANNUAL).forEach { cycle ->
                        val price = EthioFitnessRules.priceEtbFor(chosenTier, cycle)
                        val save = EthioFitnessRules.savingsEtbFor(chosenTier, cycle)
                        val label = if (save > 0) "${cycle.label} (${formatEtb(price)} • Save $save)" else "${cycle.label} (${formatEtb(price)})"
                        FilterChip(
                            selected = chosenCycle == cycle,
                            onClick = { chosenCycle = cycle },
                            label = { Text(label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                Button(
                    onClick = { onConfirmActivate(chosenTier, chosenCycle) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_activate_now_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Approve & Activate Now", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onConfirmGenerateOtp(chosenTier, chosenCycle) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_generate_otp_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Generate 1-Time OTP (Backup)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun RejectTransactionDialog(
    request: VerificationRequest,
    isBusy: Boolean,
    onConfirmReject: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Cancel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text("Reject Telebirr Slip?", fontWeight = FontWeight.Bold)
        },
        text = {
            Text(
                text = "Mark ${request.fullName}'s Telebirr verification request (${request.phoneNumber}) as rejected? If their account is pending review, it will return to the Free tier. Active paid subscriptions are untouched.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmReject,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_reject_tx_button")
            ) {
                Text("Reject Request", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ReceiptFullScreenDialog(
    bitmap: Bitmap,
    request: VerificationRequest,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) {
                            Offset(
                                (offset.x + pan.x).coerceIn(-600f, 600f),
                                (offset.y + pan.y).coerceIn(-900f, 900f)
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                }
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Full-size Telebirr receipt for ${request.fullName}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.fullName.ifBlank { "Telebirr Receipt" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${request.phoneNumber} • ${request.receiptFileName ?: "Receipt image"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_receipt_viewer_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close receipt viewer", tint = Color.White)
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Pinch to zoom • Drag to inspect Telebirr ID",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
