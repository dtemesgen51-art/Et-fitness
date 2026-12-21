package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppThemeMode
import com.example.core.BiometricAuthHelper
import com.example.core.CrashRecoveryManager
import com.example.core.DataExportManager
import com.example.core.EthioFitnessRules
import com.example.core.EthioHaptics
import com.example.core.EthioNotificationHelper
import com.example.core.EthioStrings
import com.example.core.ThemePreferences
import com.example.model.MealBudgetTier
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.ui.EthioFitnessViewModel
import com.example.ui.components.AiApiTokenModal
import com.example.ui.components.AppTopBrandBar
import com.example.ui.components.BiometricLockGateScreen
import com.example.ui.components.BusinessProposalVaultModal
import com.example.ui.components.MedicalConditionModal
import com.example.ui.components.SponsorSubmissionModal
import com.example.ui.components.TelebirrUpgradeModal
import com.example.ui.components.TrainerChatModal
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FoodScannerScreen
import com.example.ui.screens.ProfileAndSubscriptionScreen
import com.example.ui.screens.SecurityAndSyncCenterScreen
import com.example.ui.screens.SmartwatchConnectScreen
import com.example.ui.screens.SuperAdminDashboardScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.EthioFitnessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_SCANNER = "scanner"
const val ROUTE_WORKOUTS = "workouts"
const val ROUTE_PROFILE = "profile"
const val ROUTE_SUPER_ADMIN = "super_admin"
const val ROUTE_SECURITY_CENTER = "security_center"
const val ROUTE_SMARTWATCH = "smartwatch"

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runCatching { application?.let { CrashRecoveryManager.installGlobalHandler(it) } }
        runCatching { enableEdgeToEdge() }

        setContent {
            var themeMode by remember {
                mutableStateOf(
                    runCatching { ThemePreferences.loadThemeMode(this) }.getOrDefault(AppThemeMode.SYSTEM)
                )
            }
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    runCatching { CrashRecoveryManager.clearLegacyCrashState(applicationContext) }
                    runCatching { EthioNotificationHelper.ensureChannels(applicationContext) }
                }
            }

            EthioFitnessTheme(darkTheme = darkTheme) {
                val app = LocalContext.current.applicationContext as Application
                val vm: EthioFitnessViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { EthioFitnessViewModel(app) }
                    }
                )
                EthioFitnessMainShell(
                    activity = this,
                    viewModel = vm,
                    themeMode = themeMode,
                    onThemeModeSelected = { nextMode ->
                        themeMode = nextMode
                        runCatching { ThemePreferences.saveThemeMode(this, nextMode) }
                    }
                )
            }
        }
    }
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
private fun EthioFitnessMainShell(
    activity: FragmentActivity,
    viewModel: EthioFitnessViewModel,
    themeMode: AppThemeMode,
    onThemeModeSelected: (AppThemeMode) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val view = LocalView.current

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val subscriptionInfo by viewModel.effectiveSubscription.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val strings = EthioStrings.forLanguage(currentLanguage)

    val mealsState by viewModel.todayMealsState.collectAsStateWithLifecycle()
    val recentMealsState by viewModel.recentMealsState.collectAsStateWithLifecycle()
    val workoutState by viewModel.todayWorkoutState.collectAsStateWithLifecycle()
    val recentWorkoutsState by viewModel.recentWorkoutsState.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val workoutGenState by viewModel.workoutGenState.collectAsStateWithLifecycle()
    val smartMealIdeasState by viewModel.smartMealIdeasState.collectAsStateWithLifecycle()
    val dailyMealPlanState by viewModel.dailyMealPlanState.collectAsStateWithLifecycle()
    val sportClipGuideState by viewModel.sportClipGuideState.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()

    val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
    val isLoggingMeal by viewModel.isLoggingMeal.collectAsStateWithLifecycle()
    val isSubmittingPayment by viewModel.isSubmittingPayment.collectAsStateWithLifecycle()
    val isRedeemingOtp by viewModel.isRedeemingOtp.collectAsStateWithLifecycle()
    val showUpgradeModal by viewModel.showUpgradeModal.collectAsStateWithLifecycle()
    val preselectedPlanTier by viewModel.preselectedPlanTier.collectAsStateWithLifecycle()
    val showTrainerChat by viewModel.showTrainerChat.collectAsStateWithLifecycle()
    val trainerMessages by viewModel.trainerMessages.collectAsStateWithLifecycle()
    val trainerStreamingText by viewModel.trainerStreamingText.collectAsStateWithLifecycle()
    val isTrainerResponding by viewModel.isTrainerResponding.collectAsStateWithLifecycle()
    val trainerError by viewModel.trainerError.collectAsStateWithLifecycle()

    val adminUnlocked by viewModel.adminUnlocked.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val adminRequestsState by viewModel.adminRequestsState.collectAsStateWithLifecycle()
    val adminSponsorshipsState by viewModel.adminSponsorshipsState.collectAsStateWithLifecycle()
    val approvedSponsorships by viewModel.approvedSponsorshipsState.collectAsStateWithLifecycle()
    val isSubmittingSponsor by viewModel.isSubmittingSponsor.collectAsStateWithLifecycle()
    val isAdminBusy by viewModel.isAdminBusy.collectAsStateWithLifecycle()
    val adminLastSyncedMillis by viewModel.adminLastSyncedMillis.collectAsStateWithLifecycle()
    val lastGeneratedOtpResult by viewModel.lastGeneratedOtpResult.collectAsStateWithLifecycle()
    val adminUserActivitySummaries by viewModel.adminUserActivitySummaries.collectAsStateWithLifecycle()

    val aiTokenConfig by viewModel.aiTokenConfig.collectAsStateWithLifecycle()
    val showApiTokenModal by viewModel.showApiTokenModal.collectAsStateWithLifecycle()
    val isTestingApiToken by viewModel.isTestingApiToken.collectAsStateWithLifecycle()
    val apiTokenStatusMessage by viewModel.apiTokenStatusMessage.collectAsStateWithLifecycle()
    val apiTokenStatusIsError by viewModel.apiTokenStatusIsError.collectAsStateWithLifecycle()

    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    val biometricLockEnabled by viewModel.biometricLockEnabled.collectAsStateWithLifecycle()
    val appUnlocked by viewModel.appUnlocked.collectAsStateWithLifecycle()
    val mfaState by viewModel.mfaState.collectAsStateWithLifecycle()
    val latestRecoveryCodes by viewModel.latestRecoveryCodes.collectAsStateWithLifecycle()
    val syncConfig by viewModel.syncConfig.collectAsStateWithLifecycle()
    val isSyncingNow by viewModel.isSyncingNow.collectAsStateWithLifecycle()
    val systemHealth by viewModel.systemHealth.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val teamMembers by viewModel.teamMembers.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val smartwatchState by viewModel.smartwatchState.collectAsStateWithLifecycle()
    val heartRateHistory by viewModel.heartRateHistory.collectAsStateWithLifecycle()

    val biometricCapability = remember(activity) { BiometricAuthHelper.checkCapability(activity) }
    var biometricAuthError by remember { mutableStateOf<String?>(null) }

    var showMedicalModal by remember { mutableStateOf(false) }
    var showSponsorModal by remember { mutableStateOf(false) }
    var showProposalVaultModal by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        viewModel.checkAndAutoExpireOnFeatureAccess()
    }

    if ((biometricLockEnabled || mfaState.enabled) && !appUnlocked) {
        BiometricLockGateScreen(
            biometricAvailable = biometricCapability.isAvailable,
            biometricStatusText = biometricCapability.statusLabel,
            mfaEnabled = mfaState.enabled,
            onTriggerBiometric = {
                biometricAuthError = null
                BiometricAuthHelper.prompt(
                    activity = activity,
                    onSuccess = { viewModel.markAppUnlocked() },
                    onError = { msg -> biometricAuthError = msg }
                )
            },
            onSubmitMfaCode = { code -> viewModel.verifyMfaUnlock(code) },
            authErrorMessage = biometricAuthError
        )
        return
    }

    val navItems = listOf(
        NavTabItem(ROUTE_DASHBOARD, strings.navHome, Icons.Rounded.Home, "nav_home"),
        NavTabItem(ROUTE_SCANNER, strings.navScan, Icons.Rounded.CameraAlt, "nav_scan"),
        NavTabItem(ROUTE_WORKOUTS, strings.navWorkouts, Icons.Rounded.FitnessCenter, "nav_workouts"),
        NavTabItem(ROUTE_PROFILE, strings.navProfile, Icons.Rounded.Person, "nav_profile"),
        NavTabItem(ROUTE_SUPER_ADMIN, strings.navAdmin, Icons.Rounded.AdminPanelSettings, "nav_admin_button")
    )

    fun navigateTo(route: String) {
        if (currentRoute != route) {
            EthioHaptics.tap(view)
        }
        navController.navigate(route) {
            popUpTo(ROUTE_DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val videosUnlocked = subscriptionInfo.canUseGymWorkouts || adminUnlocked

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (currentRoute != ROUTE_SUPER_ADMIN) {
                    AppTopBrandBar(
                        currentLanguage = currentLanguage,
                        onLanguageSelected = { viewModel.setLanguage(it) },
                        modifier = Modifier.statusBarsPadding(),
                        trailingContent = {
                            IconButton(
                                onClick = {
                                    EthioHaptics.tap(view)
                                    val next = when (themeMode) {
                                        AppThemeMode.DARK -> AppThemeMode.LIGHT
                                        AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                                        AppThemeMode.SYSTEM -> AppThemeMode.DARK
                                    }
                                    onThemeModeSelected(next)
                                },
                                modifier = Modifier.testTag("theme_mode_toggle_button")
                            ) {
                                Icon(
                                    imageVector = when (themeMode) {
                                        AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                        AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    },
                                    contentDescription = "${strings.appearanceTitle} (${EthioStrings.themeLabel(themeMode, strings)})",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                onClick = {
                                    if (!subscriptionInfo.isPaidActive ||
                                        subscriptionInfo.daysRemaining <= EthioFitnessRules.RENEWAL_WARNING_DAYS
                                    ) {
                                        viewModel.openUpgradeModal()
                                    } else {
                                        navigateTo(ROUTE_PROFILE)
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM) {
                                    MaterialTheme.colorScheme.secondary
                                } else if (subscriptionInfo.isPaidActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = when {
                                        subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM -> "PRO"
                                        subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.ECONOMY -> "ECO"
                                        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION -> strings.badgePending
                                        else -> strings.badgeFree
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM) {
                                        Color(0xFF1F1300)
                                    } else if (subscriptionInfo.isPaidActive) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                if (currentRoute != ROUTE_SUPER_ADMIN) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            EthioHaptics.tap(view)
                            viewModel.openTrainerChat()
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("trainer_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = strings.trainerFab,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(strings.trainerFab, fontWeight = FontWeight.Bold)
                    }
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        enterTransition = {
                            fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 18 }
                        },
                        exitTransition = {
                            fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 18 }
                        },
                        popEnterTransition = {
                            fadeIn(tween(200)) + slideInHorizontally(tween(220)) { -it / 18 }
                        },
                        popExitTransition = {
                            fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { it / 18 }
                        }
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                strings = strings,
                                profile = profile,
                                subscriptionInfo = subscriptionInfo,
                                mealsState = mealsState,
                                recentMealsState = recentMealsState,
                                recentWorkoutsState = recentWorkoutsState,
                                smartMealIdeasState = smartMealIdeasState,
                                dailyMealPlanState = dailyMealPlanState,
                                alarms = alarms,
                                onOpenScanner = { navigateTo(ROUTE_SCANNER) },
                                onOpenWorkouts = { navigateTo(ROUTE_WORKOUTS) },
                                onOpenTrainer = { viewModel.openTrainerChat() },
                                onOpenUpgradeModal = { tier -> viewModel.openUpgradeModal(tier) },
                                onOpenMedicalModal = { showMedicalModal = true },
                                onSelectGoalAndMuscle = { goal, muscle -> viewModel.updateGoalAndMuscle(goal, muscle) },
                                onAddWaterGlass = { viewModel.addWaterGlass() },
                                onGenerateMealPlan = { budgetTier -> viewModel.generateDailyMealPlan(budgetTier) },
                                onGenerateMealIdeas = { viewModel.generateSmartMealIdeas() },
                                onToggleAlarm = { viewModel.toggleAlarm(it) },
                                onAddAlarm = { cat, title, h, m -> viewModel.addAlarm(cat, title, h, m) },
                                onDeleteAlarm = { viewModel.deleteAlarm(it) },
                                onDeleteMeal = { mealId -> viewModel.deleteMeal(mealId) },
                                onNotifyMessage = { msg -> viewModel.showActionMessage(msg) },
                                onUpdateWeight = { newKg -> viewModel.updateCurrentWeight(newKg) },
                                approvedSponsors = approvedSponsorships,
                                onOpenAdvertiseModal = { showSponsorModal = true },
                                isVideosUnlocked = videosUnlocked,
                                onOpenSecurityCenter = { navigateTo(ROUTE_SECURITY_CENTER) },
                                onOpenSmartwatch = { navigateTo(ROUTE_SMARTWATCH) },
                                liveHeartRateBpm = smartwatchState.liveHeartRateBpm ?: heartRateHistory.firstOrNull()?.bpm,
                                syncStatusLabel = syncConfig.lastStatus.label
                            )
                        }
                        composable(ROUTE_SCANNER) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            FoodScannerScreen(
                                strings = strings,
                                subscriptionInfo = subscriptionInfo,
                                scannerState = scannerState,
                                isLoggingMeal = isLoggingMeal,
                                onAnalyzeBitmap = { bitmap, dishHint ->
                                    viewModel.analyzeMealPhoto(bitmap, dishHint)
                                },
                                onResetScanner = { viewModel.resetScanner() },
                                onLogMeal = { result, mealType ->
                                    viewModel.logAnalyzedMeal(result, mealType) {
                                        navigateTo(ROUTE_DASHBOARD)
                                    }
                                },
                                onOpenUpgradeModal = { tier -> viewModel.openUpgradeModal(tier) },
                                onScannerError = { msg -> viewModel.showActionMessage(msg) },
                                onOpenApiTokenModal = { viewModel.openApiTokenModal() },
                                activeEngineLabel = aiTokenConfig.activeEngineLabel
                            )
                        }
                        composable(ROUTE_WORKOUTS) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            WorkoutsScreen(
                                strings = strings,
                                profile = profile,
                                subscriptionInfo = subscriptionInfo,
                                workoutState = workoutState,
                                recentMealsState = recentMealsState,
                                recentWorkoutsState = recentWorkoutsState,
                                workoutGenState = workoutGenState,
                                sportClipGuideState = sportClipGuideState,
                                onSelectGoalAndMuscle = { goal, muscle -> viewModel.updateGoalAndMuscle(goal, muscle) },
                                onGenerateSportClip = { course -> viewModel.generateSportClipGuide(course) },
                                onGenerateWorkout = { viewModel.generateDailyWorkout() },
                                onToggleExercise = { exId, workout -> viewModel.toggleExercise(exId, workout) },
                                onOpenUpgradeModal = { viewModel.openUpgradeModal(PlanTier.PREMIUM) },
                                onNotifyMessage = { msg -> viewModel.showActionMessage(msg) },
                                isVideosUnlocked = videosUnlocked
                            )
                        }
                        composable(ROUTE_PROFILE) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            ProfileAndSubscriptionScreen(
                                strings = strings,
                                currentLanguage = currentLanguage,
                                profile = profile,
                                subscriptionInfo = subscriptionInfo,
                                alarms = alarms,
                                isSaving = isSavingProfile,
                                isRedeemingOtp = isRedeemingOtp,
                                onLanguageSelected = { viewModel.setLanguage(it) },
                                onUpdateProfile = { fullName, username, phone, age, gender, weight, height, goal, targetMuscle, activity, lang ->
                                    viewModel.saveProfile(
                                        fullName = fullName,
                                        username = username,
                                        phoneNumber = phone,
                                        age = age,
                                        gender = gender,
                                        weightKg = weight,
                                        heightCm = height,
                                        fitnessGoal = goal,
                                        activityLevel = activity,
                                        preferredLanguage = lang,
                                        targetMuscleGroup = targetMuscle
                                    )
                                },
                                onOpenMedicalModal = { showMedicalModal = true },
                                onRedeemOtp = { code -> viewModel.redeemOneTimeOtp(code) },
                                onToggleAlarm = { viewModel.toggleAlarm(it) },
                                onAddAlarm = { cat, title, h, m -> viewModel.addAlarm(cat, title, h, m) },
                                onDeleteAlarm = { viewModel.deleteAlarm(it) },
                                onOpenUpgradeModal = { tier -> viewModel.openUpgradeModal(tier) },
                                onSignOut = { navigateTo(ROUTE_DASHBOARD) },
                                themeMode = themeMode,
                                onThemeModeSelected = onThemeModeSelected,
                                aiTokenConfig = aiTokenConfig,
                                onOpenApiTokenModal = { viewModel.openApiTokenModal() },
                                approvedSponsors = approvedSponsorships,
                                onOpenAdvertiseModal = { showSponsorModal = true },
                                onOpenProposalVault = { showProposalVaultModal = true },
                                onOpenSecurityCenter = { navigateTo(ROUTE_SECURITY_CENTER) },
                                onOpenSmartwatch = { navigateTo(ROUTE_SMARTWATCH) }
                            )
                        }
                        composable(ROUTE_SUPER_ADMIN) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            SuperAdminDashboardScreen(
                                strings = strings,
                                isSuperAdminAuthorized = true,
                                isCheckingAdminAccess = false,
                                adminUnlocked = adminUnlocked,
                                usersState = adminUsersState,
                                requestsState = adminRequestsState,
                                isBusy = isAdminBusy,
                                lastSyncedMillis = adminLastSyncedMillis,
                                lastGeneratedOtp = lastGeneratedOtpResult,
                                currentUserEmail = viewModel.userEmail,
                                currentUserUid = viewModel.currentUserId,
                                userActivitySummaries = adminUserActivitySummaries,
                                onRecheckAuthorization = { viewModel.refreshAdminData() },
                                onUnlock = { passcode -> viewModel.unlockAdmin(passcode) },
                                onLock = { viewModel.lockAdmin() },
                                onRefresh = { viewModel.refreshAdminData() },
                                onDismissOtpBanner = { viewModel.dismissLastOtpBanner() },
                                onApproveNow = { uid, name, tier, cycle ->
                                    viewModel.adminActivateSubscription(uid, name, tier, cycle)
                                },
                                onRejectTransaction = { uid, name ->
                                    viewModel.adminRejectVerification(uid, name)
                                },
                                onGenerateOtp = { uid, name, tier, cycle ->
                                    viewModel.adminGenerateOtp(uid, name, tier, cycle)
                                },
                                onLoadUserActivity = { uid -> viewModel.adminLoadUserActivity(uid) },
                                onSwitchAccount = { navigateTo(ROUTE_DASHBOARD) },
                                onNavigateBack = { navigateTo(ROUTE_DASHBOARD) },
                                sponsorshipsState = adminSponsorshipsState,
                                onAddSponsor = { name, headline, desc, addr, phone, web, amount, onDone ->
                                    viewModel.adminAddSponsorship(
                                        businessName = name,
                                        headline = headline,
                                        description = desc,
                                        address = addr,
                                        contactPhone = phone,
                                        websiteUrl = web,
                                        amountEtb = amount,
                                        onSaved = onDone
                                    )
                                },
                                onApproveSponsor = { id, name ->
                                    viewModel.adminSetSponsorshipStatus(id, name, "approved")
                                },
                                onRejectSponsor = { id, name ->
                                    viewModel.adminSetSponsorshipStatus(id, name, "rejected")
                                },
                                onDeleteSponsor = { id, name ->
                                    viewModel.adminDeleteSponsorship(id, name)
                                },
                                onOpenProposalVault = { showProposalVaultModal = true },
                                systemHealth = systemHealth,
                                syncConfig = syncConfig,
                                activeRole = activeRole,
                                teamMembers = teamMembers,
                                auditLogs = auditLogs,
                                onRefreshHealth = { viewModel.refreshSystemHealth() },
                                onSyncNow = { viewModel.triggerSyncNow() },
                                onOpenSecurityCenter = { navigateTo(ROUTE_SECURITY_CENTER) },
                                onSelectActiveRole = { viewModel.setActiveRole(it) },
                                onAddTeamMember = { name, email, role -> viewModel.addTeamMember(name, email, role) },
                                onUpdateTeamMemberRole = { id, role -> viewModel.updateTeamMemberRole(id, role) },
                                onRemoveTeamMember = { viewModel.removeTeamMember(it) },
                                onExportAuditCsv = {
                                    runCatching {
                                        val csv = viewModel.buildCsvExport("audit")
                                        val file = DataExportManager.writeCacheTextFile(activity, "ethiofitness_audit_logs.csv", csv)
                                        DataExportManager.shareFile(activity, file, "text/csv", "Export Audit Logs CSV")
                                    }
                                }
                            )
                        }
                        composable(ROUTE_SECURITY_CENTER) {
                            SecurityAndSyncCenterScreen(
                                biometricCapability = biometricCapability,
                                biometricLockEnabled = biometricLockEnabled,
                                mfaState = mfaState,
                                latestRecoveryCodes = latestRecoveryCodes,
                                syncConfig = syncConfig,
                                isSyncingNow = isSyncingNow,
                                onToggleBiometricLock = { viewModel.setBiometricLockEnabled(it) },
                                onTestBiometricNow = {
                                    BiometricAuthHelper.prompt(
                                        activity = activity,
                                        title = "Verify Biometric Access",
                                        onSuccess = { viewModel.showActionMessage("Biometric authentication verified!") },
                                        onError = { msg -> viewModel.showActionMessage(msg) }
                                    )
                                },
                                onLockAppNow = { viewModel.lockAppNow() },
                                onEnableTotpMfa = { secret, code -> viewModel.enableTotpMfa(secret, code) },
                                onDisableTotpMfa = { viewModel.disableTotpMfa() },
                                onDismissRecoveryCodes = { viewModel.dismissRecoveryCodes() },
                                onBuildBackupEnvelope = { pass -> viewModel.buildEncryptedBackupEnvelope(pass) },
                                onRestoreBackupEnvelope = { blob, pass -> viewModel.restoreFromEncryptedBackup(blob, pass) },
                                onSaveSyncConfig = { url, token, auto -> viewModel.saveSyncConfiguration(url, token, auto) },
                                onTriggerSyncNow = { viewModel.triggerSyncNow() },
                                onTestSyncErrorAlert = { viewModel.triggerTestSyncErrorAlert() },
                                onBuildCsvExport = { scope -> viewModel.buildCsvExport(scope) },
                                onBuildJsonExport = { viewModel.buildJsonExport() },
                                onGeneratePdfFile = { viewModel.generatePdfReportFile() },
                                onNotify = { msg -> viewModel.showActionMessage(msg) },
                                onBack = { navigateTo(ROUTE_DASHBOARD) }
                            )
                        }
                        composable(ROUTE_SMARTWATCH) {
                            SmartwatchConnectScreen(
                                watchState = smartwatchState,
                                heartRateHistory = heartRateHistory,
                                requiredPermissions = viewModel.watchRequiredPermissions(),
                                hasPermissions = { viewModel.hasWatchPermissions() },
                                onStartScan = { viewModel.startSmartwatchScan() },
                                onStopScan = { viewModel.stopSmartwatchScan() },
                                onConnectDevice = { viewModel.connectSmartwatch(it) },
                                onDisconnect = { viewModel.disconnectSmartwatch() },
                                onNotify = { msg -> viewModel.showActionMessage(msg) },
                                onBack = { navigateTo(ROUTE_DASHBOARD) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showUpgradeModal) {
        TelebirrUpgradeModal(
            strings = strings,
            userEmail = profile.email,
            userPhone = profile.phoneNumber,
            userUsername = profile.username,
            initialSelectedTier = preselectedPlanTier,
            isSubmitting = isSubmittingPayment,
            isPendingVerification = subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION,
            onDismiss = { viewModel.dismissUpgradeModal() },
            onConfirmPaidAndVerify = { chosenTier, chosenCycle, receipt, onSaved ->
                viewModel.submitTelebirrVerification(
                    selectedTier = chosenTier,
                    billingCycle = chosenCycle,
                    receiptFileName = receipt?.fileName,
                    receiptMimeType = receipt?.mimeType,
                    receiptSizeBytes = receipt?.sizeBytes,
                    receiptPreviewBase64 = receipt?.previewBase64
                ) { onSaved() }
            }
        )
    }

    if (showTrainerChat) {
        TrainerChatModal(
            strings = strings,
            subscriptionInfo = subscriptionInfo,
            messages = trainerMessages,
            streamingText = trainerStreamingText,
            isResponding = isTrainerResponding,
            errorMessage = trainerError,
            onSendMessage = { viewModel.sendTrainerMessage(it) },
            onUpgradeToPlan = { tier -> viewModel.openUpgradeModal(tier) },
            onOpenApiTokenModal = { viewModel.openApiTokenModal() },
            onDismiss = { viewModel.dismissTrainerChat() }
        )
    }

    if (showApiTokenModal) {
        AiApiTokenModal(
            config = aiTokenConfig,
            userEmail = viewModel.userEmail,
            isTesting = isTestingApiToken,
            statusMessage = apiTokenStatusMessage,
            statusIsError = apiTokenStatusIsError,
            onTestAndSaveApiKey = { provider, rawKey, preferCustom ->
                viewModel.testAndSaveCustomApiKey(provider, rawKey, preferCustom)
            },
            onSaveWithoutTest = { provider, rawKey, preferCustom ->
                viewModel.saveCustomApiKeyWithoutTest(provider, rawKey, preferCustom)
            },
            onRunDiagnostics = { viewModel.runApiTokenDiagnostics() },
            onTogglePreferCustomKey = { preferCustom ->
                viewModel.setPreferCustomApiKey(preferCustom)
            },
            onClearCustomKey = { viewModel.clearCustomApiKey() },
            onSaveDebugToken = { token -> viewModel.saveAppCheckDebugToken(token) },
            onClearDebugToken = { viewModel.clearAppCheckDebugToken() },
            onDismiss = { viewModel.dismissApiTokenModal() }
        )
    }

    if (showMedicalModal) {
        MedicalConditionModal(
            strings = strings,
            currentCondition = profile.medicalCondition,
            currentMedications = profile.medications,
            currentBudgetTier = MealBudgetTier.fromRaw(profile.mealBudgetTier),
            isSaving = isSavingProfile,
            onSave = { cond, meds, budget ->
                viewModel.updateMedicalAndBudgetProfile(cond, meds, budget) {
                    showMedicalModal = false
                }
            },
            onDismiss = { showMedicalModal = false }
        )
    }

    if (showSponsorModal) {
        SponsorSubmissionModal(
            strings = strings,
            isSubmitting = isSubmittingSponsor,
            onSubmit = { name, headline, desc, addr, phone, web, fileName, mimeType, sizeBytes, base64, onSuccess ->
                viewModel.submitSponsorship(
                    businessName = name,
                    headline = headline,
                    description = desc,
                    address = addr,
                    contactPhone = phone,
                    websiteUrl = web,
                    receiptFileName = fileName,
                    receiptMimeType = mimeType,
                    receiptSizeBytes = sizeBytes,
                    receiptPreviewBase64 = base64,
                    onSaved = onSuccess
                )
            },
            onDismiss = { showSponsorModal = false }
        )
    }

    if (showProposalVaultModal) {
        BusinessProposalVaultModal(onDismiss = { showProposalVaultModal = false })
    }
}
