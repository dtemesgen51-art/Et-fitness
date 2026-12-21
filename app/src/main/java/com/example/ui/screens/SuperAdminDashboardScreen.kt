package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.example.core.EthioFitnessRules
import com.example.core.LocalizedStrings
import com.example.data.AdminUserActivitySummary
import com.example.model.BillingCycle
import com.example.model.PlanTier
import com.example.model.Sponsorship
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.example.ui.components.AdminAddSponsorDialog
import com.example.ui.components.AdminApproveTarget
import com.example.ui.components.AdminErrorBannerCard
import com.example.ui.components.AdminIncomeAnalyticsSection
import com.example.ui.components.AdminKpiGrid
import com.example.ui.components.AdminLastOtpBanner
import com.example.ui.components.AdminPasscodeUnlockCard
import com.example.ui.components.AdminRestrictedAccessCard
import com.example.ui.components.AdminSponsorshipCard
import com.example.ui.components.AdminUserDirectoryCard
import com.example.ui.components.ApproveTransactionDialog
import com.example.ui.components.ReceiptFullScreenDialog
import com.example.ui.components.RejectTransactionDialog
import com.example.core.AuditLogEntry
import com.example.core.RbacRole
import com.example.core.SyncConfig
import com.example.core.SystemHealthSnapshot
import com.example.core.TeamMember
import com.example.ui.components.AdminAuditLogPanel
import com.example.ui.components.AdminRbacTeamPanel
import com.example.ui.components.AdminSystemHealthPanel
import com.example.ui.components.SuperAdminHeroHeader
import com.example.ui.components.TelebirrTransactionCard

private enum class AdminTxTierFilter(val label: String) {
    ALL("All"),
    PREMIUM("Premium"),
    ECONOMY("Economy")
}

private enum class AdminUserStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    PENDING("Pending"),
    FREE("Free"),
    EXPIRED("Expired")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperAdminDashboardScreen(
    strings: LocalizedStrings,
    isSuperAdminAuthorized: Boolean,
    isCheckingAdminAccess: Boolean,
    adminUnlocked: Boolean,
    usersState: UiState<List<UserProfile>>,
    requestsState: UiState<List<VerificationRequest>>,
    isBusy: Boolean,
    lastSyncedMillis: Long?,
    lastGeneratedOtp: Pair<String, String>?,
    currentUserEmail: String,
    currentUserUid: String,
    userActivitySummaries: Map<String, AdminUserActivitySummary>,
    onRecheckAuthorization: () -> Unit,
    onUnlock: (String) -> Boolean,
    onLock: () -> Unit,
    onRefresh: () -> Unit,
    onDismissOtpBanner: () -> Unit,
    onApproveNow: (userId: String, name: String, tier: PlanTier, cycle: BillingCycle) -> Unit,
    onRejectTransaction: (userId: String, name: String) -> Unit,
    onGenerateOtp: (userId: String, name: String, tier: PlanTier, cycle: BillingCycle) -> Unit,
    onLoadUserActivity: (userId: String) -> Unit,
    onSwitchAccount: () -> Unit,
    onNavigateBack: () -> Unit,
    sponsorshipsState: UiState<List<Sponsorship>> = UiState.Success(emptyList()),
    onAddSponsor: (
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        amountEtb: Int,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onApproveSponsor: (id: String, businessName: String) -> Unit = { _, _ -> },
    onRejectSponsor: (id: String, businessName: String) -> Unit = { _, _ -> },
    onDeleteSponsor: (id: String, businessName: String) -> Unit = { _, _ -> },
    onOpenProposalVault: () -> Unit = {},
    systemHealth: SystemHealthSnapshot? = null,
    syncConfig: SyncConfig = SyncConfig(),
    activeRole: RbacRole = RbacRole.OWNER,
    teamMembers: List<TeamMember> = emptyList(),
    auditLogs: List<AuditLogEntry> = emptyList(),
    onRefreshHealth: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onOpenSecurityCenter: () -> Unit = {},
    onSelectActiveRole: (RbacRole) -> Unit = {},
    onAddTeamMember: (String, String, RbacRole) -> Unit = { _, _, _ -> },
    onUpdateTeamMemberRole: (String, RbacRole) -> Unit = { _, _ -> },
    onRemoveTeamMember: (String) -> Unit = {},
    onExportAuditCsv: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Pending, 1=Reviewed, 2=Users, 3=Sponsors
    var searchQuery by remember { mutableStateOf("") }
    var txTierFilter by remember { mutableStateOf(AdminTxTierFilter.ALL) }
    var userStatusFilter by remember { mutableStateOf(AdminUserStatusFilter.ALL) }

    var approveTarget by remember { mutableStateOf<AdminApproveTarget?>(null) }
    var rejectTarget by remember { mutableStateOf<VerificationRequest?>(null) }
    var inspectedReceipt by remember { mutableStateOf<Pair<Bitmap, VerificationRequest>?>(null) }
    var showAddSponsorDialog by remember { mutableStateOf(false) }

    val allRequests = (requestsState as? UiState.Success)?.data.orEmpty()
    val allUsers = (usersState as? UiState.Success)?.data.orEmpty()
    val allSponsors = (sponsorshipsState as? UiState.Success)?.data.orEmpty()

    val pendingRequests = remember(allRequests) {
        allRequests.filter { it.status == "pending_verification" }
    }
    val reviewedRequests = remember(allRequests) {
        allRequests.filter { it.status == "approved" || it.status == "rejected" }
    }
    val approvedCount = remember(allRequests) {
        allRequests.count { it.status == "approved" }
    }
    val pendingRevenueEtb = remember(pendingRequests) {
        pendingRequests.sumOf { req ->
            val tier = PlanTier.fromRaw(req.requestedPlanTier).let {
                if (it == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
            }
            val cycle = BillingCycle.fromRaw(req.requestedBillingCycle)
            req.amountEtb ?: EthioFitnessRules.priceEtbFor(tier, cycle)
        }
    }
    val activePaidUsersCount = remember(allUsers) {
        allUsers.count {
            it.subscriptionStatus == "active" &&
                (it.planTier == "economy" || it.planTier == "premium")
        }
    }

    val isRefreshing = usersState is UiState.Loading || requestsState is UiState.Loading || sponsorshipsState is UiState.Loading
    val normalizedQuery = searchQuery.trim().lowercase()
    val normalizedHandle = normalizedQuery.removePrefix("@")

    fun matchesRequest(req: VerificationRequest): Boolean {
        val tierOk = when (txTierFilter) {
            AdminTxTierFilter.ALL -> true
            AdminTxTierFilter.PREMIUM -> req.requestedPlanTier.equals("premium", ignoreCase = true)
            AdminTxTierFilter.ECONOMY -> req.requestedPlanTier.equals("economy", ignoreCase = true)
        }
        val queryOk = normalizedQuery.isEmpty() ||
            req.fullName.lowercase().contains(normalizedQuery) ||
            req.username.lowercase().contains(normalizedHandle) ||
            req.phoneNumber.lowercase().contains(normalizedQuery) ||
            req.email.lowercase().contains(normalizedQuery) ||
            req.receiptFileName.orEmpty().lowercase().contains(normalizedQuery)
        return tierOk && queryOk
    }

    fun matchesUser(u: UserProfile): Boolean {
        val statusOk = when (userStatusFilter) {
            AdminUserStatusFilter.ALL -> true
            AdminUserStatusFilter.ACTIVE -> u.subscriptionStatus.equals("active", ignoreCase = true)
            AdminUserStatusFilter.PENDING -> u.subscriptionStatus.equals("pending_verification", ignoreCase = true)
            AdminUserStatusFilter.FREE -> u.subscriptionStatus.equals("free", ignoreCase = true)
            AdminUserStatusFilter.EXPIRED -> u.subscriptionStatus.equals("expired", ignoreCase = true)
        }
        val queryOk = normalizedQuery.isEmpty() ||
            u.fullName.lowercase().contains(normalizedQuery) ||
            u.username.lowercase().contains(normalizedHandle) ||
            u.phoneNumber.lowercase().contains(normalizedQuery) ||
            u.email.lowercase().contains(normalizedQuery)
        return statusOk && queryOk
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hero_header") {
                SuperAdminHeroHeader(
                    adminEmail = currentUserEmail,
                    lastSyncedMillis = lastSyncedMillis,
                    isUnlocked = isSuperAdminAuthorized && adminUnlocked,
                    isRefreshing = isRefreshing,
                    onBack = onNavigateBack,
                    onRefresh = onRefresh,
                    onLock = onLock
                )
            }

            if (isCheckingAdminAccess) {
                item(key = "checking_access") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Verifying Super-Admin credentials…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (!isSuperAdminAuthorized) {
                item(key = "restricted_access") {
                    AdminRestrictedAccessCard(
                        currentUserEmail = currentUserEmail,
                        currentUserUid = currentUserUid,
                        isChecking = isCheckingAdminAccess,
                        onRecheck = onRecheckAuthorization,
                        onSwitchAccount = onSwitchAccount,
                        onGoBack = onNavigateBack
                    )
                }
            } else if (!adminUnlocked) {
                item(key = "passcode_gate") {
                    AdminPasscodeUnlockCard(
                        passcodePrompt = strings.adminPasscodePrompt,
                        unlockButtonLabel = strings.adminUnlockBtn,
                        onUnlock = onUnlock
                    )
                }
            } else {
                // KPI Metrics Grid
                item(key = "kpi_grid") {
                    AdminKpiGrid(
                        pendingCount = pendingRequests.size,
                        pendingRevenueEtb = pendingRevenueEtb,
                        approvedCount = approvedCount,
                        activePaidUsersCount = activePaidUsersCount,
                        totalUsersCount = allUsers.size
                    )
                }

                // Real Monthly & Annual Income Tracking Charts
                item(key = "income_analytics") {
                    AdminIncomeAnalyticsSection(
                        strings = strings,
                        requests = allRequests,
                        sponsorships = allSponsors
                    )
                }

                // Real-Time System Health & Sync Monitoring Dashboard
                if (systemHealth != null) {
                    item(key = "system_health_panel") {
                        AdminSystemHealthPanel(
                            health = systemHealth,
                            syncConfig = syncConfig,
                            onRefreshHealth = onRefreshHealth,
                            onSyncNow = onSyncNow,
                            onOpenSecurityCenter = onOpenSecurityCenter
                        )
                    }
                }

                // RBAC Team Collaboration Panel
                item(key = "rbac_team_panel") {
                    AdminRbacTeamPanel(
                        activeRole = activeRole,
                        teamMembers = teamMembers,
                        onSelectActiveRole = onSelectActiveRole,
                        onAddMember = onAddTeamMember,
                        onUpdateRole = onUpdateTeamMemberRole,
                        onRemoveMember = onRemoveTeamMember
                    )
                }

                // Filterable Security & Activity Audit Logs
                item(key = "audit_logs_panel") {
                    AdminAuditLogPanel(
                        logs = auditLogs,
                        searchQuery = searchQuery,
                        canView = activeRole.canViewAuditLogs,
                        onExportAuditCsv = onExportAuditCsv
                    )
                }

                // Confidential Encrypted Business Proposal Vault
                item(key = "proposal_vault_shortcut") {
                    Surface(
                        onClick = onOpenProposalVault,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_proposal_vault_button")
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Encrypted Business Proposal Vault",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Encrypted Business Proposal Vault",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "AES-256-GCM locked • Copy or export to Google Docs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Last generated OTP Banner
                item(key = "otp_banner") {
                    AnimatedVisibility(
                        visible = lastGeneratedOtp != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        lastGeneratedOtp?.let { (userName, otp) ->
                            AdminLastOtpBanner(
                                userName = userName,
                                otpCode = otp,
                                onDismiss = onDismissOtpBanner
                            )
                        }
                    }
                }

                // Search bar
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name, @handle, phone, or receipt…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("super_admin_search_input")
                    )
                }

                // Segmented Tab Row
                item(key = "tabs") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        TabRow(selectedTabIndex = selectedTab) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = {
                                    Text(
                                        text = "${strings.adminTabPending} (${pendingRequests.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("super_admin_tab_pending")
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = {
                                    Text(
                                        text = "${strings.adminTabReviewed} (${reviewedRequests.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("super_admin_tab_reviewed")
                            )
                            Tab(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                text = {
                                    Text(
                                        text = "${strings.adminTabUsers} (${allUsers.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("super_admin_tab_users")
                            )
                            Tab(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                text = {
                                    Text(
                                        text = "${strings.adminTabSponsors} (${allSponsors.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("super_admin_tab_sponsors")
                            )
                        }
                    }
                }

                // Contextual filter chips / sponsor add CTA
                item(key = "filter_chips") {
                    if (selectedTab == 0 || selectedTab == 1) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdminTxTierFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = txTierFilter == filter,
                                    onClick = { txTierFilter = filter },
                                    label = { Text(filter.label) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("super_admin_tier_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    } else if (selectedTab == 2) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdminUserStatusFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = userStatusFilter == filter,
                                    onClick = { userStatusFilter = filter },
                                    label = { Text(filter.label) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("super_admin_user_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { showAddSponsorDialog = true },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = Color(0xFF1F1300)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_add_sponsor_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.adminAddSponsorBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Tab content
                when (selectedTab) {
                    0 -> when (requestsState) {
                        is UiState.Loading -> item(key = "pending_loading") { AdminLoadingBlock() }
                        is UiState.Error -> item(key = "pending_error") {
                            AdminErrorBannerCard(
                                errorMessage = requestsState.message,
                                currentUserEmail = currentUserEmail,
                                currentUserUid = currentUserUid,
                                onRetry = onRefresh,
                                onSwitchAccount = onSwitchAccount
                            )
                        }
                        is UiState.Success -> {
                            val filtered = pendingRequests.filter(::matchesRequest)
                            if (filtered.isEmpty()) {
                                item(key = "pending_empty") {
                                    AdminEmptyStateBlock(
                                        icon = Icons.Rounded.CheckCircle,
                                        title = if (pendingRequests.isEmpty()) "All Caught Up!" else "No Matching Pending Slips",
                                        subtitle = if (pendingRequests.isEmpty()) {
                                            "No pending Telebirr subscription transactions are awaiting approval right now."
                                        } else {
                                            "Try clearing your search or switching the tier filter."
                                        }
                                    )
                                }
                            } else {
                                items(filtered, key = { "pending_${it.userId.ifBlank { it.id }}" }) { req ->
                                    TelebirrTransactionCard(
                                        request = req,
                                        isBusy = isBusy,
                                        onInspectReceipt = { bmp, r -> inspectedReceipt = bmp to r },
                                        onApproveClick = { target -> approveTarget = target },
                                        onRejectClick = { r -> rejectTarget = r }
                                    )
                                }
                            }
                        }
                    }

                    1 -> when (requestsState) {
                        is UiState.Loading -> item(key = "reviewed_loading") { AdminLoadingBlock() }
                        is UiState.Error -> item(key = "reviewed_error") {
                            AdminErrorBannerCard(
                                errorMessage = requestsState.message,
                                currentUserEmail = currentUserEmail,
                                currentUserUid = currentUserUid,
                                onRetry = onRefresh,
                                onSwitchAccount = onSwitchAccount
                            )
                        }
                        is UiState.Success -> {
                            val filtered = reviewedRequests.filter(::matchesRequest)
                            if (filtered.isEmpty()) {
                                item(key = "reviewed_empty") {
                                    AdminEmptyStateBlock(
                                        icon = Icons.Rounded.History,
                                        title = "No Reviewed Transactions Yet",
                                        subtitle = "Approved and rejected Telebirr payments will appear here for auditing."
                                    )
                                }
                            } else {
                                items(filtered, key = { "reviewed_${it.userId.ifBlank { it.id }}" }) { req ->
                                    TelebirrTransactionCard(
                                        request = req,
                                        isBusy = isBusy,
                                        onInspectReceipt = { bmp, r -> inspectedReceipt = bmp to r },
                                        onApproveClick = { target -> approveTarget = target },
                                        onRejectClick = { r -> rejectTarget = r }
                                    )
                                }
                            }
                        }
                    }

                    2 -> when (usersState) {
                        is UiState.Loading -> item(key = "users_loading") { AdminLoadingBlock() }
                        is UiState.Error -> item(key = "users_error") {
                            AdminErrorBannerCard(
                                errorMessage = usersState.message,
                                currentUserEmail = currentUserEmail,
                                currentUserUid = currentUserUid,
                                onRetry = onRefresh,
                                onSwitchAccount = onSwitchAccount
                            )
                        }
                        is UiState.Success -> {
                            val filtered = allUsers.filter(::matchesUser)
                            if (filtered.isEmpty()) {
                                item(key = "users_empty") {
                                    AdminEmptyStateBlock(
                                        icon = Icons.Rounded.Group,
                                        title = "No Matching Users",
                                        subtitle = "Adjust your search or subscription status filter."
                                    )
                                }
                            } else {
                                items(filtered, key = { "user_${it.userId.ifBlank { it.id }}" }) { user ->
                                    val uidKey = user.userId.ifBlank { user.id }
                                    AdminUserDirectoryCard(
                                        user = user,
                                        activitySummary = userActivitySummaries[uidKey],
                                        onVerifyClick = { target -> approveTarget = target },
                                        onLoadLogs = onLoadUserActivity
                                    )
                                }
                            }
                        }
                    }

                    else -> when (sponsorshipsState) {
                        is UiState.Loading -> item(key = "sponsors_loading") { AdminLoadingBlock() }
                        is UiState.Error -> item(key = "sponsors_error") {
                            AdminErrorBannerCard(
                                errorMessage = sponsorshipsState.message,
                                currentUserEmail = currentUserEmail,
                                currentUserUid = currentUserUid,
                                onRetry = onRefresh,
                                onSwitchAccount = onSwitchAccount
                            )
                        }
                        is UiState.Success -> {
                            val filteredSponsors = allSponsors.filter { sp ->
                                normalizedQuery.isEmpty() ||
                                    sp.businessName.lowercase().contains(normalizedQuery) ||
                                    sp.headline.lowercase().contains(normalizedQuery) ||
                                    sp.address.lowercase().contains(normalizedQuery)
                            }
                            if (filteredSponsors.isEmpty()) {
                                item(key = "sponsors_empty") {
                                    AdminEmptyStateBlock(
                                        icon = Icons.Rounded.Campaign,
                                        title = strings.adminTabSponsors,
                                        subtitle = strings.sponsorEmptyText
                                    )
                                }
                            } else {
                                items(filteredSponsors, key = { "sponsor_${it.id}" }) { sp ->
                                    AdminSponsorshipCard(
                                        strings = strings,
                                        sponsor = sp,
                                        isBusy = isBusy,
                                        onApprove = { onApproveSponsor(sp.id, sp.businessName) },
                                        onReject = { onRejectSponsor(sp.id, sp.businessName) },
                                        onDelete = { onDeleteSponsor(sp.id, sp.businessName) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    approveTarget?.let { target ->
        ApproveTransactionDialog(
            target = target,
            isBusy = isBusy,
            onConfirmActivate = { tier, cycle ->
                onApproveNow(target.userId, target.fullName, tier, cycle)
                approveTarget = null
            },
            onConfirmGenerateOtp = { tier, cycle ->
                onGenerateOtp(target.userId, target.fullName, tier, cycle)
                approveTarget = null
            },
            onDismiss = { approveTarget = null }
        )
    }

    rejectTarget?.let { req ->
        RejectTransactionDialog(
            request = req,
            isBusy = isBusy,
            onConfirmReject = {
                onRejectTransaction(req.userId.ifBlank { req.id }, req.fullName.ifBlank { "User" })
                rejectTarget = null
            },
            onDismiss = { rejectTarget = null }
        )
    }

    inspectedReceipt?.let { (bitmap, req) ->
        ReceiptFullScreenDialog(
            bitmap = bitmap,
            request = req,
            onDismiss = { inspectedReceipt = null }
        )
    }

    if (showAddSponsorDialog) {
        AdminAddSponsorDialog(
            strings = strings,
            isBusy = isBusy,
            onAdd = { name, headline, desc, addr, phone, web, amount ->
                onAddSponsor(name, headline, desc, addr, phone, web, amount) {
                    showAddSponsorDialog = false
                }
            },
            onDismiss = { showAddSponsorDialog = false }
        )
    }
}

@Composable
private fun AdminLoadingBlock() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun AdminEmptyStateBlock(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
