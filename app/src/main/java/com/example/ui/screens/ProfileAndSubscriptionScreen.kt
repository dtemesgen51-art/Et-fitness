package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AiTokenConfig
import com.example.core.AppLanguage
import com.example.core.AppThemeMode
import com.example.core.EthioFitnessRules
import com.example.core.EthioStrings
import com.example.core.LocalizedStrings
import com.example.core.SecurityEncryptionHelper
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.EthioReminderAlarm
import com.example.model.PlanTier
import com.example.model.ReminderCategory
import com.example.model.Sponsorship
import com.example.model.SubscriptionStatus
import com.example.model.UserProfile
import com.example.ui.components.PaidSponsorsMarketplaceSection
import com.example.ui.components.ProfileHeroCard
import com.example.ui.components.TimeMakerAlarmsSection

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAndSubscriptionScreen(
    strings: LocalizedStrings,
    currentLanguage: AppLanguage,
    profile: UserProfile,
    subscriptionInfo: EffectiveSubscriptionInfo,
    alarms: List<EthioReminderAlarm>,
    isSaving: Boolean,
    isRedeemingOtp: Boolean,
    onLanguageSelected: (AppLanguage) -> Unit,
    onUpdateProfile: (
        fullName: String,
        username: String,
        phoneNumber: String,
        age: Int,
        gender: String,
        weightKg: Double,
        heightCm: Double,
        fitnessGoal: String,
        targetMuscleGroup: String?,
        activityLevel: String,
        preferredLanguage: AppLanguage
    ) -> Unit,
    onOpenMedicalModal: () -> Unit,
    onRedeemOtp: (String) -> Unit,
    onToggleAlarm: (Int) -> Unit,
    onAddAlarm: (ReminderCategory, String, Int, Int) -> Unit,
    onDeleteAlarm: (Int) -> Unit,
    onOpenUpgradeModal: (PlanTier) -> Unit,
    onSignOut: () -> Unit,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onThemeModeSelected: (AppThemeMode) -> Unit = {},
    aiTokenConfig: AiTokenConfig = AiTokenConfig(),
    onOpenApiTokenModal: () -> Unit = {},
    approvedSponsors: List<Sponsorship> = emptyList(),
    onOpenAdvertiseModal: () -> Unit = {},
    onOpenProposalVault: () -> Unit = {},
    onOpenSecurityCenter: () -> Unit = {},
    onOpenSmartwatch: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var fullName by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var username by remember(profile.username, profile.email, profile.fullName) {
        mutableStateOf(
            profile.username.ifBlank {
                EthioFitnessRules.suggestUsername(profile.email, profile.fullName)
            }
        )
    }
    var phoneNumber by remember(profile.phoneNumber) { mutableStateOf(profile.phoneNumber) }
    var ageText by remember(profile.age) { mutableStateOf(profile.age.toString()) }
    var weightText by remember(profile.weightKg) { mutableStateOf(profile.weightKg.toString()) }
    var heightText by remember(profile.heightCm) { mutableStateOf(profile.heightCm.toString()) }
    var gender by remember(profile.gender) { mutableStateOf(profile.gender) }
    var fitnessGoal by remember(profile.fitnessGoal) { mutableStateOf(profile.fitnessGoal) }
    var targetMuscleGroup by remember(profile.targetMuscleGroup) {
        mutableStateOf(profile.targetMuscleGroup ?: "Abs")
    }
    var activityLevel by remember(profile.activityLevel) { mutableStateOf(profile.activityLevel) }
    var otpInput by remember(profile.pendingOtpCode) {
        mutableStateOf(
            if (profile.pendingOtpUsed == false && !profile.pendingOtpCode.isNullOrBlank()) {
                profile.pendingOtpCode
            } else {
                ""
            }
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val genderOptions = listOf("Male", "Female")
    val goalOptions = EthioFitnessRules.GOAL_OPTIONS
    val activityOptions = listOf("Sedentary", "Lightly Active", "Moderately Active", "Very Active")
    var keystoreActive by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        val appCtx = context.applicationContext ?: context
        keystoreActive = withContext(Dispatchers.IO) {
            runCatching { SecurityEncryptionHelper.isKeystoreEncryptionActive(appCtx) }.getOrDefault(false)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ProfileHeroCard(
                    strings = strings,
                    profile = profile,
                    subscriptionInfo = subscriptionInfo
                )
            }

            // Current Status Card
            item {
                val isRenewalWindow = subscriptionInfo.isPaidActive &&
                    subscriptionInfo.daysRemaining in 1..EthioFitnessRules.RENEWAL_WARNING_DAYS
                val isUrgentWindow = subscriptionInfo.isPaidActive &&
                    subscriptionInfo.daysRemaining in 1..EthioFitnessRules.RENEWAL_URGENT_DAYS
                val statusBorderColor = when {
                    isUrgentWindow -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                    isRenewalWindow -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                    subscriptionInfo.isPaidActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                }
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusBorderColor)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (isUrgentWindow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "${EthioStrings.planTierLabel(subscriptionInfo.planTier, strings)} • ${EthioStrings.subscriptionStatusLabel(subscriptionInfo.status, strings)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (subscriptionInfo.isPaidActive) {
                                Text(
                                    text = "${subscriptionInfo.daysRemaining} ${strings.daysLeftLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isUrgentWindow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = when {
                                isUrgentWindow -> "${strings.renewalBannerUrgentTitle} • ${strings.renewalBannerUrgentBody}"
                                isRenewalWindow -> "${strings.renewalBannerSoonTitle} • ${strings.renewalBannerSoonBodyPrefix} ${subscriptionInfo.daysRemaining} ${strings.daysLeftLabel}"
                                subscriptionInfo.isPaidActive -> "${strings.activePlanCalmTitle} • ${strings.activePlanCalmBody}"
                                subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION ->
                                    strings.pendingBannerDesc
                                subscriptionInfo.status == SubscriptionStatus.EXPIRED ->
                                    strings.expiredBannerDesc
                                else ->
                                    strings.freeBannerDesc
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Show Renew button ONLY when inside the <=10 day renewal window
                        if (isRenewalWindow) {
                            Button(
                                onClick = { onOpenUpgradeModal(subscriptionInfo.planTier) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isUrgentWindow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                    contentColor = if (isUrgentWindow) MaterialTheme.colorScheme.onError else Color(0xFF1F1300)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_renew_subscription_button")
                            ) {
                                Text(strings.renewNowBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Medical Condition & Medications Card (moved from Home to Profile)
            item {
                Surface(
                    onClick = onOpenMedicalModal,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("profile_medical_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalHospital,
                            contentDescription = strings.medicalTitle,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.medicalTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val cond = profile.medicalCondition?.takeIf { it.isNotBlank() } ?: strings.medicalSummaryNone
                            val meds = profile.medications?.takeIf { it.isNotBlank() } ?: strings.medicalSummaryNone
                            Text(
                                text = "${strings.medicalConditionShort}: $cond • ${strings.medsShort}: $meds",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // One-Time Admin OTP Activation Card (Backup Activation Flow)
            item {
                val hasReadyOtp = profile.pendingOtpUsed == false && !profile.pendingOtpCode.isNullOrBlank()
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasReadyOtp) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        1.2.dp,
                        if (hasReadyOtp) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = strings.otpBannerTitle,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = strings.otpBannerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (hasReadyOtp) {
                            Text(
                                text = "Your 1-time OTP is ready: ${profile.pendingOtpCode} (${profile.pendingOtpPlanTier?.uppercase()} • ${profile.pendingOtpBillingCycle ?: "monthly"})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { otpInput = it.uppercase() },
                            label = { Text(strings.otpInputLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_activation_input")
                        )
                        Button(
                            onClick = { onRedeemOtp(otpInput) },
                            enabled = !isRedeemingOtp && otpInput.trim().length >= 4,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = Color(0xFF1F1300)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("activate_with_otp_button")
                        ) {
                            if (isRedeemingOtp) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text(strings.activateWithOtpBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Security, MFA, Sync & Exports Vault Card
            item {
                Card(
                    onClick = onOpenSecurityCenter,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("profile_security_center_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = strings.securityVaultTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Security, MFA, Sync & Exports",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (keystoreActive) {
                                    "AES-256-GCM Active • Biometrics, 2FA, Backups, PDF/CSV/JSON"
                                } else {
                                    "Biometrics, 2FA, Encrypted Backups & PDF/CSV/JSON Exports"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Smartwatch Connect Card
            item {
                Card(
                    onClick = onOpenSmartwatch,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("profile_smartwatch_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Watch,
                            contentDescription = "Smartwatch Connect",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smartwatch & Heart Rate",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Samsung Galaxy Watch, Wear OS, Garmin, Polar, Fitbit & BLE bands",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // AI API Token & Key Card
            item {
                Card(
                    onClick = onOpenApiTokenModal,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (aiTokenConfig.hasGeminiKey) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (aiTokenConfig.hasGeminiKey) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier.testTag("profile_api_token_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = "AI API Token",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.apiTokenTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${strings.apiTokenActivePrefix} ${aiTokenConfig.activeEngineLabel}" +
                                    if (aiTokenConfig.hasGeminiKey) " (${aiTokenConfig.maskedKey})" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenApiTokenModal,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_api_token_button")
                        ) {
                            Text(if (aiTokenConfig.hasGeminiKey || aiTokenConfig.hasDebugToken) strings.apiTokenManageBtn else strings.apiTokenAddBtn)
                        }
                    }
                }
            }

            // Appearance (Dark / Light / System) Theme Switcher
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when (themeMode) {
                                    AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                    AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                },
                                contentDescription = "Appearance theme",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = strings.appearanceTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.appearanceSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                val selected = mode == themeMode
                                FilterChip(
                                    selected = selected,
                                    onClick = { onThemeModeSelected(mode) },
                                    label = {
                                        Text(
                                            EthioStrings.themeLabel(mode, strings),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (mode) {
                                                AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                                AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                                AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("theme_mode_${mode.wireValue}")
                                )
                            }
                        }
                    }
                }
            }

            // 3-Tier Monthly & Annual Pricing Comparison Section
            // Hide "Subscribe Again" CTAs while paid subscription is active with >10 days left
            item {
                val hideSubscribeCtas = subscriptionInfo.isPaidActive &&
                    subscriptionInfo.daysRemaining > EthioFitnessRules.RENEWAL_WARNING_DAYS
                val inRenewalWindow = subscriptionInfo.isPaidActive &&
                    subscriptionInfo.daysRemaining in 1..EthioFitnessRules.RENEWAL_WARNING_DAYS

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.comparePlansTitle, style = MaterialTheme.typography.titleLarge)

                    if (hideSubscribeCtas) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${strings.activePlanCalmTitle} • ${subscriptionInfo.daysRemaining} ${strings.daysLeftLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }

                    TierComparisonCard(
                        title = strings.freeTierTitle,
                        subtitle = "0 ETB • Basic Start",
                        isActive = subscriptionInfo.planTier == PlanTier.FREE && !subscriptionInfo.isPaidActive,
                        activeBadgeLabel = strings.activeLabel,
                        accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        features = listOf(
                            true to "Profile & Daily Calorie/Macro Target",
                            true to "Daily Hydration Tracker & Time Maker Alarms",
                            false to "AI Food Camera Scanner & 2.1 Minerals",
                            false to "Gym Workouts, Video Courses & Trainer AI"
                        ),
                        ctaText = null,
                        onSelect = {}
                    )

                    TierComparisonCard(
                        title = strings.economyTierTitle,
                        subtitle = "100 ETB/mo • 1,000 ETB/yr (Save 200 ETB!)",
                        isActive = subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.ECONOMY,
                        activeBadgeLabel = strings.activeLabel,
                        accentColor = MaterialTheme.colorScheme.primary,
                        features = listOf(
                            true to "AI Food Camera Scanner (5 scans/day)",
                            true to "2.1 Full Minerals, Sugar, Sodium & Vitamins by Gram",
                            true to "Limited Gemini 'Trainer' Chatbot (5 msgs/day)",
                            true to "Core Calorie, Macro Diary & Ethiopian Guide",
                            false to "No Daily Meal Prep, Gym Workouts or Video Courses"
                        ),
                        ctaText = when {
                            hideSubscribeCtas -> null
                            inRenewalWindow && subscriptionInfo.planTier == PlanTier.ECONOMY -> strings.renewNowBtn
                            inRenewalWindow -> null
                            subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.ECONOMY -> null
                            else -> strings.chooseEconomy
                        },
                        onSelect = { onOpenUpgradeModal(PlanTier.ECONOMY) }
                    )

                    TierComparisonCard(
                        title = strings.premiumTierTitle,
                        subtitle = "300 ETB/mo • 3,200 ETB/yr (Save 400 ETB!)",
                        isActive = subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM,
                        activeBadgeLabel = strings.activeLabel,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        features = listOf(
                            true to "Unlimited AI Food Camera + Full 2.1 Nutrients by Gram",
                            true to "AI Daily Meal Plan & Gram Prep (Ethiopian Budget & Medical)",
                            true to "Guided Workout Video Training + Targeted Muscle Plans",
                            true to "Unlimited 24/7 Gemini 'Trainer' AI & 7-Day Analytics"
                        ),
                        ctaText = when {
                            hideSubscribeCtas -> null
                            inRenewalWindow && subscriptionInfo.planTier == PlanTier.PREMIUM -> strings.renewNowBtn
                            inRenewalWindow -> null
                            subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM -> null
                            else -> strings.choosePremium
                        },
                        onSelect = { onOpenUpgradeModal(PlanTier.PREMIUM) }
                    )
                }
            }

            // Paid Sponsors & Ads Marketplace (1,500 ETB/mo)
            item {
                PaidSponsorsMarketplaceSection(
                    strings = strings,
                    sponsors = approvedSponsors,
                    onOpenAdvertiseModal = onOpenAdvertiseModal
                )
            }

            // Time Maker Alarms Section
            item {
                TimeMakerAlarmsSection(
                    strings = strings,
                    alarms = alarms,
                    onToggleAlarm = onToggleAlarm,
                    onAddAlarm = onAddAlarm,
                    onDeleteAlarm = onDeleteAlarm
                )
            }

            // Editable Health & Language Profile
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(strings.healthSettingsTitle, style = MaterialTheme.typography.titleLarge)

                        Text(strings.languageLabel, style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = currentLanguage == lang,
                                    onClick = { onLanguageSelected(lang) },
                                    label = { Text(lang.nativeLabel) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text(strings.fullNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = { raw ->
                                username = raw.lowercase().replace(" ", "_").take(24)
                            },
                            label = { Text(strings.usernameLabel) },
                            prefix = { Text("@") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_username_input")
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text(strings.phoneLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = profile.email,
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            label = { Text(strings.emailLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = ageText,
                                onValueChange = { ageText = it.filter { ch -> ch.isDigit() } },
                                label = { Text(strings.ageLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = weightText,
                                onValueChange = { weightText = it },
                                label = { Text(strings.weightLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = heightText,
                                onValueChange = { heightText = it },
                                label = { Text(strings.heightLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(strings.genderLabel, style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            genderOptions.forEach { option ->
                                val display = if (option == "Male") strings.genderMale else strings.genderFemale
                                FilterChip(selected = gender == option, onClick = { gender = option }, label = { Text(display) })
                            }
                        }

                        Text(strings.goalLabel, style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            goalOptions.forEach { option ->
                                FilterChip(
                                    selected = fitnessGoal == option,
                                    onClick = { fitnessGoal = option },
                                    label = { Text(EthioStrings.goalDisplay(option, strings)) }
                                )
                            }
                        }

                        if (fitnessGoal == "Muscle Gain") {
                            Text(strings.targetMuscleLabel, style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EthioFitnessRules.TARGET_MUSCLE_OPTIONS.forEach { muscle ->
                                    FilterChip(
                                        selected = targetMuscleGroup == muscle,
                                        onClick = { targetMuscleGroup = muscle },
                                        label = { Text(muscle) }
                                    )
                                }
                            }
                        }

                        Text(strings.activityLabel, style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activityOptions.forEach { option ->
                                FilterChip(
                                    selected = activityLevel == option,
                                    onClick = { activityLevel = option },
                                    label = { Text(EthioStrings.activityDisplay(option, strings)) }
                                )
                            }
                        }

                        if (validationError != null) {
                            Text(
                                text = validationError.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Button(
                            onClick = {
                                val normalizedPhone = EthioFitnessRules.normalizePhoneNumber(phoneNumber)
                                val cleanUsername = EthioFitnessRules.normalizeUsername(username)
                                val age = ageText.toIntOrNull()
                                val weight = weightText.toDoubleOrNull()
                                val height = heightText.toDoubleOrNull()
                                validationError = when {
                                    fullName.trim().length < 2 -> "Full name must be at least 2 characters."
                                    !EthioFitnessRules.isValidUsername(cleanUsername) ->
                                        "Username must be 3-24 characters (letters, numbers, or _)."
                                    !EthioFitnessRules.isValidEthiopianPhone(normalizedPhone) ->
                                        "Invalid Ethiopian phone (09XXXXXXXX or +2519XXXXXXXX)."
                                    age == null || age !in 13..100 -> "Age must be 13-100."
                                    weight == null || weight !in 25.0..350.0 -> "Weight must be 25-350 kg."
                                    height == null || height !in 100.0..250.0 -> "Height must be 100-250 cm."
                                    else -> null
                                }
                                if (validationError == null && age != null && weight != null && height != null) {
                                    onUpdateProfile(
                                        fullName.trim(),
                                        cleanUsername,
                                        normalizedPhone,
                                        age,
                                        gender,
                                        weight,
                                        height,
                                        fitnessGoal,
                                        if (fitnessGoal == "Muscle Gain") targetMuscleGroup else null,
                                        activityLevel,
                                        currentLanguage
                                    )
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_profile_changes_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Save, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.saveProfileChanges)
                            }
                        }
                    }
                }
            }

            // Confidential Encrypted Business Proposal Vault
            item {
                Surface(
                    onClick = onOpenProposalVault,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_proposal_vault_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked Business Proposal Vault",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Business Proposal Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "AES-256 encrypted • Passcode required",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Sign Out Button
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.signOut)
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun TierComparisonCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    activeBadgeLabel: String,
    accentColor: Color,
    features: List<Pair<Boolean, String>>,
    ctaText: String?,
    onSelect: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = accentColor, fontWeight = FontWeight.Bold)
                }
                if (isActive) {
                    Surface(
                        color = accentColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = activeBadgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            features.forEach { (included, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (included) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        tint = if (included) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (included) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (ctaText != null && !isActive) {
                Button(
                    onClick = onSelect,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = if (accentColor == MaterialTheme.colorScheme.secondary) Color(0xFF1F1300) else Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(ctaText, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
