package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayLesson
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.EthioFitnessRules
import com.example.core.EthioHaptics
import com.example.core.EthioStrings
import com.example.core.LocalizedStrings
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.EthioReminderAlarm
import com.example.model.GeneratedDailyMealPlan
import com.example.model.MealBudgetTier
import com.example.model.MealLog
import com.example.model.PlanTier
import com.example.model.ReminderCategory
import com.example.model.Sponsorship
import com.example.model.SubscriptionStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WorkoutLog
import com.example.ui.components.DailyMealPlanCard
import com.example.ui.components.DashboardKpiGrid
import com.example.ui.components.HeroWelcomeActionCard
import com.example.ui.components.HomeSponsoredStrip
import com.example.ui.components.HomeWorkoutVideoLibrarySection
import com.example.ui.components.LogTodaysProgressCard
import com.example.ui.components.TimeMakerAlarmsSection
import com.example.ui.components.WeeklyProgressTrackerCard
import com.example.ui.components.WeeklyReportCard
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    strings: LocalizedStrings,
    profile: UserProfile,
    subscriptionInfo: EffectiveSubscriptionInfo,
    mealsState: UiState<List<MealLog>>,
    recentMealsState: UiState<List<MealLog>>,
    recentWorkoutsState: UiState<List<WorkoutLog>>,
    smartMealIdeasState: UiState<String>?,
    dailyMealPlanState: UiState<GeneratedDailyMealPlan>?,
    alarms: List<EthioReminderAlarm>,
    onOpenScanner: () -> Unit,
    onOpenWorkouts: () -> Unit,
    onOpenTrainer: () -> Unit,
    onOpenUpgradeModal: (PlanTier) -> Unit,
    onOpenMedicalModal: () -> Unit,
    onSelectGoalAndMuscle: (String, String?) -> Unit,
    onAddWaterGlass: () -> Unit,
    onGenerateMealPlan: (MealBudgetTier) -> Unit,
    onGenerateMealIdeas: () -> Unit,
    onToggleAlarm: (Int) -> Unit,
    onAddAlarm: (ReminderCategory, String, Int, Int) -> Unit,
    onDeleteAlarm: (Int) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onNotifyMessage: (String) -> Unit,
    onUpdateWeight: (Double) -> Unit = {},
    approvedSponsors: List<Sponsorship> = emptyList(),
    onOpenAdvertiseModal: () -> Unit = {},
    isVideosUnlocked: Boolean = subscriptionInfo.canUseGymWorkouts,
    onOpenSecurityCenter: () -> Unit = {},
    onOpenSmartwatch: () -> Unit = {},
    liveHeartRateBpm: Int? = null,
    syncStatusLabel: String = "AES-256 Vault"
) {
    val context = LocalContext.current
    val view = LocalView.current
    val todayKey = EthioFitnessRules.todayDateKey()
    val todayMeals = (mealsState as? UiState.Success)?.data ?: emptyList()
    val recentMeals = (recentMealsState as? UiState.Success)?.data ?: emptyList()
    val recentWorkouts = (recentWorkoutsState as? UiState.Success)?.data ?: emptyList()

    val consumedCalories = todayMeals.sumOf { it.calories }
    val safeCalorieGoal = profile.dailyCalorieGoal.coerceAtLeast(1200)
    val remainingCalories = (safeCalorieGoal - consumedCalories).coerceAtLeast(0)
    val proteinTotal = todayMeals.sumOf { it.proteinGrams }.roundToInt()
    val carbsTotal = todayMeals.sumOf { it.carbsGrams }.roundToInt()
    val fatsTotal = todayMeals.sumOf { it.fatsGrams }.roundToInt()
    val fiberTotal = todayMeals.sumOf { it.fiberGrams }.roundToInt()
    val glassesToday = if (profile.waterDateKey == todayKey) profile.waterGlassesToday.coerceAtLeast(0) else 0

    // Derived daily macro targets tailored to goal
    val (proteinPct, carbsPct, fatsPct) = when (profile.fitnessGoal) {
        "Muscle Gain" -> Triple(0.30, 0.45, 0.25)
        "Weight Loss" -> Triple(0.35, 0.35, 0.30)
        "Endurance" -> Triple(0.22, 0.55, 0.23)
        else -> Triple(0.25, 0.50, 0.25)
    }
    val proteinGoalG = ((safeCalorieGoal * proteinPct) / 4.0).roundToInt().coerceAtLeast(50)
    val carbsGoalG = ((safeCalorieGoal * carbsPct) / 4.0).roundToInt().coerceAtLeast(100)
    val fatsGoalG = ((safeCalorieGoal * fatsPct) / 9.0).roundToInt().coerceAtLeast(35)
    val fiberGoalG = 28

    val calorieGoalReached = consumedCalories >= (safeCalorieGoal * 0.90).roundToInt()
    var expandProgressSection by remember { mutableStateOf(false) }
    var expandMediaAndPlanSection by remember { mutableStateOf(false) }
    var expandInsightsAndLogsSection by remember { mutableStateOf(false) }

    // Fire celebratory haptic feedback when calorie goal is crossed live (skip initial settle)
    var hasSettledMeals by remember { mutableStateOf(mealsState is UiState.Success) }
    var prevCalorieReached by remember { mutableStateOf(calorieGoalReached) }
    LaunchedEffect(mealsState, calorieGoalReached) {
        if (mealsState is UiState.Success) {
            if (!hasSettledMeals) {
                hasSettledMeals = true
                prevCalorieReached = calorieGoalReached
            } else {
                if (calorieGoalReached && !prevCalorieReached) {
                    EthioHaptics.success(view)
                }
                prevCalorieReached = calorieGoalReached
            }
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
            // Hero Welcome Card (Emerald-Obsidian & Gold)
            item {
                val firstName = profile.fullName.substringBefore(" ").ifBlank { "Athlete" }
                HeroWelcomeActionCard(
                    strings = strings,
                    firstName = firstName,
                    goalLabel = EthioStrings.goalDisplay(profile.fitnessGoal, strings),
                    subscriptionInfo = subscriptionInfo,
                    onOpenScanner = onOpenScanner,
                    onOpenWorkouts = onOpenWorkouts
                )
            }

            // Conditional Subscription / Renewal Reminder Banner:
            // - Active paid plan with >10 days left: NO subscribe/upgrade button or banner!
            // - Active paid plan with 6..10 days left: amber renewal reminder banner
            // - Active paid plan with <=5 days left: urgent coral/red renewal reminder banner
            // - Inactive (Free / Pending / Expired): status banner with upgrade button
            val inRenewalWindow = subscriptionInfo.isPaidActive &&
                subscriptionInfo.daysRemaining in 1..EthioFitnessRules.RENEWAL_WARNING_DAYS
            val isUrgentRenewal = subscriptionInfo.isPaidActive &&
                subscriptionInfo.daysRemaining in 1..EthioFitnessRules.RENEWAL_URGENT_DAYS

            if (inRenewalWindow || !subscriptionInfo.isPaidActive) {
                item {
                    val containerColor = if (isUrgentRenewal) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                    val borderColor = if (isUrgentRenewal) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                    }
                    val titleColor = if (isUrgentRenewal) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    val btnContainerColor = if (isUrgentRenewal) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                    val btnContentColor = if (isUrgentRenewal) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        Color(0xFF1F1300)
                    }

                    val bannerTitle = when {
                        isUrgentRenewal -> strings.renewalBannerUrgentTitle
                        inRenewalWindow -> strings.renewalBannerSoonTitle
                        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION -> strings.pendingBannerTitle
                        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> strings.expiredBannerTitle
                        else -> strings.freeBannerTitle
                    }
                    val bannerDesc = when {
                        isUrgentRenewal -> "${subscriptionInfo.daysRemaining} ${strings.daysLeftLabel} • ${strings.renewalBannerUrgentBody}"
                        inRenewalWindow -> "${strings.renewalBannerSoonBodyPrefix} ${subscriptionInfo.daysRemaining} ${strings.daysLeftLabel}"
                        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION -> strings.pendingBannerDesc
                        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> strings.expiredBannerDesc
                        else -> strings.freeBannerDesc
                    }
                    val btnLabel = if (inRenewalWindow) strings.renewNowBtn else strings.upgradeNow
                    val targetTier = if (inRenewalWindow) subscriptionInfo.planTier else PlanTier.PREMIUM

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = containerColor,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bannerTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor
                                )
                                Text(
                                    text = bannerDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = titleColor.copy(alpha = 0.9f)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = {
                                    onOpenUpgradeModal(targetTier)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = btnContainerColor,
                                    contentColor = btnContentColor
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag(if (inRenewalWindow) "dashboard_renew_button" else "dashboard_upgrade_button")
                            ) {
                                Text(btnLabel, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2x2 Real KPI Stat Grid
            item {
                DashboardKpiGrid(
                    strings = strings,
                    consumedCalories = consumedCalories,
                    dailyCalorieGoal = safeCalorieGoal,
                    glassesToday = glassesToday,
                    currentWeightKg = profile.weightKg,
                    workoutStreak = profile.workoutStreak
                )
            }

            // Quick Enterprise Actions Row: Security Vault, Smartwatch HR & Sync Pill
            item(key = "home_enterprise_quick_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            EthioHaptics.tap(view)
                            onOpenSecurityCenter()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_open_security_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = "Security Vault", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(syncStatusLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Surface(
                        onClick = {
                            EthioHaptics.tap(view)
                            onOpenSmartwatch()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_open_smartwatch_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Watch, contentDescription = "Smartwatch", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = liveHeartRateBpm?.let { "$it BPM" } ?: "Connect Watch",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Sleek 3-Row Expandable Home Menu (all collapsed by default to eliminate long scrolling)
            item(key = "home_accordion_progress") {
                HomeAccordionRow(
                    icon = Icons.AutoMirrored.Rounded.ShowChart,
                    title = "Progress & Activity",
                    subtitle = "7-day trend • Log weight & activity",
                    expanded = expandProgressSection,
                    onToggle = {
                        EthioHaptics.tap(view)
                        expandProgressSection = !expandProgressSection
                    },
                    testTag = "home_row_progress"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        WeeklyProgressTrackerCard(
                            strings = strings,
                            dailyCalorieGoal = safeCalorieGoal,
                            recentMeals = recentMeals,
                            recentWorkouts = recentWorkouts
                        )
                        LogTodaysProgressCard(
                            strings = strings,
                            currentWeightKg = profile.weightKg,
                            onSaveWeight = onUpdateWeight,
                            onAddWaterGlass = onAddWaterGlass,
                            onOpenWorkouts = onOpenWorkouts
                        )
                    }
                }
            }

            item(key = "home_accordion_media_plan") {
                HomeAccordionRow(
                    icon = Icons.Rounded.PlayLesson,
                    title = "3D Videos & Meal Plan",
                    subtitle = if (isVideosUnlocked) {
                        "Verified 3D library • Daily gram plan"
                    } else {
                        "Videos locked • Verify to unlock"
                    },
                    expanded = expandMediaAndPlanSection,
                    onToggle = {
                        EthioHaptics.tap(view)
                        expandMediaAndPlanSection = !expandMediaAndPlanSection
                    },
                    testTag = "home_row_videos_plan"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HomeWorkoutVideoLibrarySection(
                            onOpenAllWorkouts = onOpenWorkouts,
                            strings = strings,
                            isUnlocked = isVideosUnlocked,
                            onLockedClick = { onOpenUpgradeModal(PlanTier.PREMIUM) }
                        )
                        DailyMealPlanCard(
                            strings = strings,
                            profile = profile,
                            subscriptionInfo = subscriptionInfo,
                            mealPlanState = dailyMealPlanState,
                            onGenerateMealPlan = onGenerateMealPlan,
                            onOpenMedicalModal = onOpenMedicalModal,
                            onOpenUpgradePremium = { onOpenUpgradeModal(PlanTier.PREMIUM) }
                        )
                    }
                }
            }

            item(key = "home_accordion_insights_logs") {
                val enabledAlarmsCount = alarms.count { it.enabled }
                HomeAccordionRow(
                    icon = Icons.Rounded.Tune,
                    title = "Insights, Meals & Alarms",
                    subtitle = "${todayMeals.size} meals today • $enabledAlarmsCount active reminders",
                    expanded = expandInsightsAndLogsSection,
                    onToggle = {
                        EthioHaptics.tap(view)
                        expandInsightsAndLogsSection = !expandInsightsAndLogsSection
                    },
                    testTag = "home_row_insights_alarms"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Exclusive Premium Insights Card
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (subscriptionInfo.canUsePremiumInsights) {
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                }
                            )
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
                                        imageVector = if (subscriptionInfo.canUsePremiumInsights) {
                                            Icons.Rounded.WorkspacePremium
                                        } else {
                                            Icons.Rounded.Lock
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(strings.premiumInsightsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                if (!subscriptionInfo.canUsePremiumInsights) {
                                    Text(
                                        text = "Unlock 7-day calorie analytics, tailored Ethiopian meal prep ideas, and daily summary sharing on Premium.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!subscriptionInfo.isPaidActive ||
                                        subscriptionInfo.daysRemaining <= EthioFitnessRules.RENEWAL_WARNING_DAYS
                                    ) {
                                        Button(
                                            onClick = { onOpenUpgradeModal(PlanTier.PREMIUM) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.secondary,
                                                contentColor = Color(0xFF1F1300)
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text(strings.choosePremium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    val daysTracked = recentMeals.map { it.dateKey }.distinct().size.coerceAtLeast(1)
                                    val avgKcal = if (recentMeals.isEmpty()) 0 else recentMeals.sumOf { it.calories } / daysTracked

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        MacroChip(strings.avgDailyKcal, "$avgKcal kcal", Modifier.weight(1f))
                                        MacroChip(strings.meals7Days, "${recentMeals.size}", Modifier.weight(1f))
                                    }

                                    when (smartMealIdeasState) {
                                        is UiState.Loading -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                Text("Preparing meal ideas...", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        is UiState.Success -> {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Text(
                                                        text = strings.smartMealIdeasTitle,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = smartMealIdeasState.data,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                        is UiState.Error -> {
                                            Text(
                                                text = smartMealIdeasState.message,
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        null -> Unit
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onGenerateMealIdeas,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.generateMealIdeasBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val summary = "EthioFitness Daily Summary (${profile.fullName})\n" +
                                                    "Calories: $consumedCalories / ${profile.dailyCalorieGoal} kcal\n" +
                                                    "Macros: ${proteinTotal}g P • ${carbsTotal}g C • ${fatsTotal}g F\n" +
                                                    "Hydration: $glassesToday / 8 glasses\n" +
                                                    "Workout Streak: ${profile.workoutStreak} days"
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, summary)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, strings.shareSummaryBtn))
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = strings.shareSummaryBtn, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Weekly Calorie & Workout Summary Report Export
                        WeeklyReportCard(
                            strings = strings,
                            profile = profile,
                            recentMeals = recentMeals,
                            recentWorkouts = recentWorkouts,
                            onNotifyMessage = onNotifyMessage
                        )

                        // Today's Meals Log (safe key for offline queued meals)
                        Text(strings.todaysMealsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        when (mealsState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                }
                            }
                            is UiState.Error -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = mealsState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                    )
                                }
                            }
                            is UiState.Success -> {
                                if (todayMeals.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Restaurant,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = strings.noMealsYet,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    var mealTypeFilter by remember { mutableStateOf("All") }
                                    val filterTypes = listOf("All", "Breakfast", "Lunch", "Dinner", "Snack")
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        filterTypes.forEach { ft ->
                                            FilterChip(
                                                selected = mealTypeFilter == ft,
                                                onClick = { mealTypeFilter = ft },
                                                label = { Text(ft) },
                                                modifier = Modifier.height(48.dp)
                                            )
                                        }
                                    }
                                    val visibleMeals = if (mealTypeFilter == "All") {
                                        todayMeals
                                    } else {
                                        todayMeals.filter { it.mealType.equals(mealTypeFilter, ignoreCase = true) }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        visibleMeals.forEachIndexed { idx, meal ->
                                            val safeMealKey = meal.id.ifBlank { "${meal.foodName}_${meal.createdAt?.nanoseconds ?: idx}_$idx" }
                                            androidx.compose.runtime.key(safeMealKey) {
                                                MealLogCard(
                                                    meal = meal,
                                                    showMicronutrients = subscriptionInfo.canUseFullNutrientGramBreakdown,
                                                    onDelete = {
                                                        EthioHaptics.tap(view)
                                                        onDeleteMeal(meal.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Time Maker Alarms (collapsed by default inside row 3)
                        TimeMakerAlarmsSection(
                            strings = strings,
                            alarms = alarms,
                            onToggleAlarm = onToggleAlarm,
                            onAddAlarm = onAddAlarm,
                            onDeleteAlarm = onDeleteAlarm
                        )
                    }
                }
            }

            // Compact Paid Sponsored Ads Strip (verified sponsors only)
            item(key = "home_sponsored_strip") {
                HomeSponsoredStrip(
                    strings = strings,
                    sponsors = approvedSponsors,
                    onOpenAdvertiseModal = onOpenAdvertiseModal
                )
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }
}

@Composable
private fun HomeAccordionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier.animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (expanded) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                tint = if (expanded) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                exit = shrinkVertically() + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 14.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun TierStatusPill(subscriptionInfo: EffectiveSubscriptionInfo) {
    val label = when {
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.PREMIUM ->
            "PREMIUM • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.ECONOMY ->
            "ECONOMY • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION -> "PENDING"
        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> "EXPIRED"
        else -> "FREE"
    }
    val containerColor = when {
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.PREMIUM ->
            MaterialTheme.colorScheme.secondaryContainer
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.ECONOMY ->
            MaterialTheme.colorScheme.primaryContainer
        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = when {
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.PREMIUM ->
            MaterialTheme.colorScheme.onSecondaryContainer
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.ECONOMY ->
            MaterialTheme.colorScheme.onPrimaryContainer
        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CalorieRingIndicator(
    consumed: Int,
    goal: Int,
    modifier: Modifier = Modifier
) {
    val safeGoal = goal.coerceAtLeast(1)
    val rawFraction = (consumed.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val sweepFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "calorie_ring_sweep"
    )
    val animatedConsumed by animateIntAsState(
        targetValue = consumed,
        animationSpec = tween(durationMillis = 420),
        label = "calorie_ring_number"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor by animateColorAsState(
        targetValue = if (consumed > safeGoal) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(280),
        label = "calorie_ring_color"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * sweepFraction,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$animatedConsumed",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "kcal",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NutritionGoalProgressRow(
    label: String,
    current: Int,
    target: Int,
    unit: String
) {
    val safeTarget = target.coerceAtLeast(1)
    val fraction = (current.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "goal_progress_$label"
    )
    val reached = current >= (safeTarget * 0.90).roundToInt()
    val barColor by animateColorAsState(
        targetValue = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        animationSpec = tween(240),
        label = "goal_bar_color_$label"
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = reached,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "$label target reached",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (reached) FontWeight.Bold else FontWeight.Medium
                )
            }
            Text(
                text = "$current / $target $unit",
                style = MaterialTheme.typography.labelMedium,
                color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
        LinearProgressIndicator(
            progress = { animatedFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
private fun MetricLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun MacroChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (unlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                if (!unlocked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MealLogCard(
    meal: MealLog,
    showMicronutrients: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(meal.foodName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${meal.mealType} • ${meal.portionSize}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${meal.calories} kcal • ${meal.proteinGrams.roundToInt()}g P • ${meal.carbsGrams.roundToInt()}g C • ${meal.fatsGrams.roundToInt()}g F",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (showMicronutrients) {
                    val detailText = meal.mineralsDetail.ifBlank { meal.micronutrients }
                    if (detailText.isNotBlank()) {
                        Text(
                            text = "Sugar: ${meal.sugarGrams.roundToInt()}g • Na: ${meal.sodiumMg.roundToInt()}mg • $detailText",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete meal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
