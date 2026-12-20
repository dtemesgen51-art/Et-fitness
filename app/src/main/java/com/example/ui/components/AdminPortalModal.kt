package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.EthioFitnessRules
import com.example.core.LocalizedStrings
import com.example.data.AdminUserActivitySummary
import com.example.model.BillingCycle
import com.example.model.PlanTier
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VerificationRequest

private data class AdminVerifyTarget(
    val userId: String,
    val fullName: String,
    val username: String,
    val phoneNumber: String,
    val email: String,
    val suggestedTier: PlanTier,
    val suggestedCycle: BillingCycle
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminPortalModal(
    strings: LocalizedStrings,
    adminUnlocked: Boolean,
    usersState: UiState<List<UserProfile>>,
    requestsState: UiState<List<VerificationRequest>>,
    isBusy: Boolean,
    lastGeneratedOtp: Pair<String, String>?,
    currentUserEmail: String = "",
    currentUserUid: String = "",
    userActivitySummaries: Map<String, AdminUserActivitySummary> = emptyMap(),
    onLoadUserActivity: (userId: String) -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    onUnlock: (String) -> Boolean,
    onLock: () -> Unit,
    onRefresh: () -> Unit,
    onActivateNow: (userId: String, name: String, tier: PlanTier, cycle: BillingCycle) -> Unit,
    onGenerateOtp: (userId: String, name: String, tier: PlanTier, cycle: BillingCycle) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var passcodeInput by remember { mutableStateOf("") }
    var passcodeError by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var verifyTarget by remember { mutableStateOf<AdminVerifyTarget?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = strings.adminTitle,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = strings.adminTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row {
                    if (adminUnlocked) {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                        }
                        IconButton(onClick = onLock) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Lock Admin")
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }
            }

            if (!adminUnlocked) {
                Text(
                    text = strings.adminPasscodePrompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passcodeInput,
                    onValueChange = {
                        passcodeInput = it
                        passcodeError = null
                    },
                    label = { Text("Passcode") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_passcode_input")
                )
                if (passcodeError != null) {
                    Text(
                        text = passcodeError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Button(
                    onClick = {
                        if (onUnlock(passcodeInput)) {
                            passcodeInput = ""
                            passcodeError = null
                        } else {
                            passcodeError = "Invalid Admin Passcode."
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("admin_unlock_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.adminUnlockBtn, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
            } else {
                if (lastGeneratedOtp != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "1-Time OTP for ${lastGeneratedOtp.first}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = lastGeneratedOtp.second,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    if (cb != null) {
                                        cb.setPrimaryClip(ClipData.newPlainText("EthioFitness OTP", lastGeneratedOtp.second))
                                        Toast.makeText(context, "OTP copied!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy OTP", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.copyNumber)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.adminSearchHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_user_search_input")
                )

                TabRow(selectedTabIndex = selectedTab) {
                    val userCount = (usersState as? UiState.Success)?.data?.size ?: 0
                    val reqCount = (requestsState as? UiState.Success)?.data?.size ?: 0
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Users ($userCount)") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Pending Receipts ($reqCount)") }
                    )
                }

                val q = searchQuery.trim().lowercase()
                val qHandle = q.removePrefix("@")

                if (selectedTab == 0) {
                    when (usersState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        is UiState.Error -> AdminAccessErrorCard(
                            errorMessage = usersState.message,
                            currentUserEmail = currentUserEmail,
                            currentUserUid = currentUserUid,
                            onRetry = onRefresh,
                            onSwitchAccount = onSwitchAccount
                        )
                        is UiState.Success -> {
                            val filtered = usersState.data.filter { u ->
                                q.isEmpty() ||
                                    u.username.lowercase().contains(qHandle) ||
                                    u.phoneNumber.lowercase().contains(q) ||
                                    u.fullName.lowercase().contains(q) ||
                                    u.email.lowercase().contains(q)
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 380.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filtered, key = { it.userId.ifBlank { it.id } }) { u ->
                                    val uidKey = u.userId.ifBlank { u.id }
                                    val summary = userActivitySummaries[uidKey]
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    val displayName = buildString {
                                                        append(u.fullName.ifBlank { "Unnamed" })
                                                        if (u.username.isNotBlank()) append(" (@${u.username})")
                                                    }
                                                    Text(displayName, fontWeight = FontWeight.Bold)
                                                    Text(u.phoneNumber, style = MaterialTheme.typography.bodyMedium)
                                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(
                                                        text = "${u.planTier.uppercase()} (${u.billingCycle ?: "monthly"}) • ${u.subscriptionStatus}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    if (!u.pendingOtpCode.isNullOrBlank() && u.pendingOtpUsed == false) {
                                                        Text(
                                                            text = "Pending OTP: ${u.pendingOtpCode}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            verifyTarget = AdminVerifyTarget(
                                                                userId = uidKey,
                                                                fullName = u.fullName,
                                                                username = u.username,
                                                                phoneNumber = u.phoneNumber,
                                                                email = u.email,
                                                                suggestedTier = PlanTier.fromRaw(u.requestedPlanTier).let {
                                                                    if (it == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
                                                                },
                                                                suggestedCycle = BillingCycle.fromRaw(u.requestedBillingCycle)
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .height(48.dp)
                                                            .testTag("admin_verify_user_$uidKey")
                                                    ) {
                                                        Text("Verify")
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onLoadUserActivity(uidKey) },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .height(48.dp)
                                                            .testTag("admin_logs_user_$uidKey")
                                                    ) {
                                                        Text("Logs")
                                                    }
                                                }
                                            }
                                            if (summary != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surface
                                                ) {
                                                    Text(
                                                        text = "Meals: ${summary.mealCount}${summary.latestMealName?.let { " (latest: $it)" } ?: ""} • " +
                                                            "Workouts: ${summary.completedWorkouts}/${summary.workoutCount} done" +
                                                            (summary.latestWorkoutTitle?.let { " ($it)" } ?: ""),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    when (requestsState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        is UiState.Error -> AdminAccessErrorCard(
                            errorMessage = requestsState.message,
                            currentUserEmail = currentUserEmail,
                            currentUserUid = currentUserUid,
                            onRetry = onRefresh,
                            onSwitchAccount = onSwitchAccount
                        )
                        is UiState.Success -> {
                            val filteredReqs = requestsState.data.filter { r ->
                                q.isEmpty() ||
                                    r.username.lowercase().contains(qHandle) ||
                                    r.phoneNumber.lowercase().contains(q) ||
                                    r.fullName.lowercase().contains(q) ||
                                    r.email.lowercase().contains(q)
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 380.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filteredReqs, key = { it.userId.ifBlank { it.id } }) { req ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val reqDisplay = buildString {
                                                        append(req.fullName)
                                                        if (req.username.isNotBlank()) append(" (@${req.username})")
                                                    }
                                                    Text(reqDisplay, fontWeight = FontWeight.Bold)
                                                    Text("${req.phoneNumber} • ${req.email}", style = MaterialTheme.typography.bodySmall)
                                                    Text(
                                                        text = "Requested: ${req.requestedPlanTier.uppercase()} (${req.requestedBillingCycle ?: "monthly"}) • ${req.amountEtb ?: 300} ETB • ${req.status}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                                Button(
                                                    onClick = {
                                                        verifyTarget = AdminVerifyTarget(
                                                            userId = req.userId.ifBlank { req.id },
                                                            fullName = req.fullName,
                                                            username = req.username,
                                                            phoneNumber = req.phoneNumber,
                                                            email = req.email,
                                                            suggestedTier = PlanTier.fromRaw(req.requestedPlanTier).let {
                                                                if (it == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
                                                            },
                                                            suggestedCycle = BillingCycle.fromRaw(req.requestedBillingCycle)
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Text("Verify")
                                                }
                                            }
                                            if (!req.receiptFileName.isNullOrBlank()) {
                                                Text(
                                                    text = "Receipt: ${req.receiptFileName}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            val previewBitmap = remember(req.receiptPreviewBase64) {
                                                req.receiptPreviewBase64?.let { b64 ->
                                                    try {
                                                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                                    } catch (_: Exception) {
                                                        null
                                                    }
                                                }
                                            }
                                            if (previewBitmap != null) {
                                                Image(
                                                    bitmap = previewBitmap.asImageBitmap(),
                                                    contentDescription = "Telebirr Receipt Preview",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(140.dp)
                                                        .clip(RoundedCornerShape(12.dp))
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
        }
    }

    verifyTarget?.let { target ->
        var chosenTier by remember(target) { mutableStateOf(target.suggestedTier) }
        var chosenCycle by remember(target) { mutableStateOf(target.suggestedCycle) }

        AlertDialog(
            onDismissRequest = { if (!isBusy) verifyTarget = null },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Verify ${target.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val userPrefix = if (target.username.isNotBlank()) "@${target.username}\n" else ""
                    Text("$userPrefix${target.phoneNumber}\n${target.email}", style = MaterialTheme.typography.bodyMedium)

                    Text("Subscription Tier", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(PlanTier.ECONOMY, PlanTier.PREMIUM).forEach { tier ->
                            FilterChip(
                                selected = chosenTier == tier,
                                onClick = { chosenTier = tier },
                                label = { Text(tier.label) }
                            )
                        }
                    }

                    Text("Billing Cycle", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(BillingCycle.MONTHLY, BillingCycle.ANNUAL).forEach { cycle ->
                            val price = EthioFitnessRules.priceEtbFor(chosenTier, cycle)
                            val save = EthioFitnessRules.savingsEtbFor(chosenTier, cycle)
                            val label = if (save > 0) "${cycle.label} ($price ETB • Save $save)" else "${cycle.label} ($price ETB)"
                            FilterChip(
                                selected = chosenCycle == cycle,
                                onClick = { chosenCycle = cycle },
                                label = { Text(label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            onActivateNow(target.userId, target.fullName, chosenTier, chosenCycle)
                            verifyTarget = null
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_activate_now_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Verify & Start Now")
                    }

                    OutlinedButton(
                        onClick = {
                            onGenerateOtp(target.userId, target.fullName, chosenTier, chosenCycle)
                            verifyTarget = null
                        },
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
                TextButton(onClick = { verifyTarget = null }, enabled = !isBusy) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun AdminAccessErrorCard(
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isPermissionDenied) "Admin Access Denied" else "Unable to Load Admin Data",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = if (isPermissionDenied) {
                    "Cloud security allows full user access only to the verified admin Google account " +
                        "(danitem077@gmail.com) or an account listed under /admins/{uid} in Firebase Console."
                } else {
                    errorMessage
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (currentUserEmail.isNotBlank()) {
                Text(
                    text = "Signed in as: $currentUserEmail",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (currentUserUid.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "UID: ${currentUserUid.take(20)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            if (cb != null) {
                                cb.setPrimaryClip(ClipData.newPlainText("Admin UID", currentUserUid))
                                Toast.makeText(context, "UID copied!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_copy_uid_button")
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
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_retry_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Retry")
                }
                Button(
                    onClick = onSwitchAccount,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_switch_account_button")
                ) {
                    Icon(Icons.Rounded.SwitchAccount, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Switch Account")
                }
            }
        }
    }
}

