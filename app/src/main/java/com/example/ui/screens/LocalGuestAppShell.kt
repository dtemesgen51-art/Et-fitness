package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ROUTE_DASHBOARD
import com.example.ROUTE_PROFILE
import com.example.ROUTE_SCANNER
import com.example.ROUTE_WORKOUTS
import com.example.core.ApiTokenManager
import com.example.core.AppLanguage
import com.example.core.AppThemeMode
import com.example.core.EthioAlarmScheduler
import com.example.core.EthioFitnessRules
import com.example.core.EthioHaptics
import com.example.core.EthioStrings
import com.example.core.LanguagePreferences
import com.example.data.GeminiFoodAndWorkoutService
import com.example.model.FoodAnalysisResult
import com.example.model.MealBudgetTier
import com.example.model.MealLog
import com.example.model.PlanTier
import com.example.model.ReminderCategory
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.FoodScannerUiState
import com.example.ui.WorkoutGenerationState
import com.example.ui.components.AiApiTokenModal
import com.example.ui.components.AppTopBrandBar
import com.example.ui.components.BusinessProposalVaultModal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LOCAL_GUEST_PREFS = "ethiofitness_local_guest"

private fun loadLocalGuestProfile(context: Context, language: AppLanguage): UserProfile {
    return try {
        val prefs = context.applicationContext.getSharedPreferences(LOCAL_GUEST_PREFS, Context.MODE_PRIVATE)
        val today = EthioFitnessRules.todayDateKey()
        val storedWaterDate = prefs.getString("water_date", today)
        val waterToday = if (storedWaterDate == today) prefs.getInt("water_count", 0) else 0
        UserProfile(
            userId = "local_guest",
            fullName = prefs.getString("full_name", "Athlete").orEmpty().ifBlank { "Athlete" },
            username = prefs.getString("username", "guest_athlete").orEmpty(),
            phoneNumber = prefs.getString("phone", "").orEmpty(),
            email = "",
            age = prefs.getInt("age", 25).coerceIn(13, 100),
            gender = prefs.getString("gender", "Male").orEmpty().ifBlank { "Male" },
            weightKg = prefs.getFloat("weight_kg", 70f).toDouble().coerceIn(25.0, 350.0),
            heightCm = prefs.getFloat("height_cm", 175f).toDouble().coerceIn(100.0, 250.0),
            fitnessGoal = prefs.getString("goal", "Weight Loss").orEmpty().ifBlank { "Weight Loss" },
            targetMuscleGroup = prefs.getString("target_muscle", "Abs"),
            activityLevel = prefs.getString("activity", "Moderately Active").orEmpty().ifBlank { "Moderately Active" },
            preferredLanguage = language.code,
            dailyCalorieGoal = prefs.getInt("daily_calories", 2200).coerceIn(1200, 5000),
            onboardingCompleted = true,
            planTier = PlanTier.FREE.wireValue,
            subscriptionStatus = "free",
            waterGlassesToday = waterToday,
            waterDateKey = today
        )
    } catch (_: Throwable) {
        UserProfile(
            userId = "local_guest",
            fullName = "Athlete",
            preferredLanguage = language.code,
            onboardingCompleted = true
        )
    }
}

private fun saveLocalGuestProfile(context: Context, profile: UserProfile) {
    try {
        val prefs = context.applicationContext.getSharedPreferences(LOCAL_GUEST_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("full_name", profile.fullName)
            .putString("username", profile.username)
            .putString("phone", profile.phoneNumber)
            .putInt("age", profile.age)
            .putString("gender", profile.gender)
            .putFloat("weight_kg", profile.weightKg.toFloat())
            .putFloat("height_cm", profile.heightCm.toFloat())
            .putString("goal", profile.fitnessGoal)
            .putString("target_muscle", profile.targetMuscleGroup)
            .putString("activity", profile.activityLevel)
            .putInt("daily_calories", profile.dailyCalorieGoal)
            .putInt("water_count", profile.waterGlassesToday)
            .putString("water_date", profile.waterDateKey ?: EthioFitnessRules.todayDateKey())
            .apply()
    } catch (_: Throwable) {
    }
}

private data class LocalNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

/**
 * Full interactive EthioFitness shell that runs WITHOUT Firebase when Firebase is unavailable
 * or when the user chooses "Continue without Firebase" to log in later.
 * Performs ZERO Firestore reads/writes.
 */
@Composable
fun LocalGuestAppShell(
    firebaseUnavailableReason: String?,
    themeMode: AppThemeMode,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    currentLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onRequestFirebaseSignIn: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = EthioStrings.forLanguage(currentLanguage)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    var profile by remember {
        mutableStateOf(loadLocalGuestProfile(context, currentLanguage))
    }
    var localMeals by remember { mutableStateOf<List<MealLog>>(emptyList()) }
    var alarms by remember { mutableStateOf(EthioAlarmScheduler.defaultAlarms()) }
    var scannerState by remember { mutableStateOf<FoodScannerUiState>(FoodScannerUiState.Idle) }
    var aiTokenConfig by remember { mutableStateOf(com.example.core.AiTokenConfig()) }
    var showApiTokenModal by remember { mutableStateOf(false) }
    var isTestingApiToken by remember { mutableStateOf(false) }
    var apiTokenStatusMessage by remember { mutableStateOf<String?>(null) }
    var apiTokenStatusIsError by remember { mutableStateOf(false) }
    var showProposalVaultModal by remember { mutableStateOf(false) }

    // Load encrypted alarms and AI token config off the main thread so Frame 1 never blocks on AndroidKeyStore IPC.
    LaunchedEffect(context) {
        val appCtx = context.applicationContext ?: context
        val (loadedAlarms, loadedTokenConfig) = withContext(Dispatchers.IO) {
            val savedAlarms = runCatching { EthioAlarmScheduler.loadAlarms(appCtx) }
                .getOrDefault(EthioAlarmScheduler.defaultAlarms())
            val savedConfig = runCatching { ApiTokenManager.readConfig(appCtx) }
                .getOrDefault(com.example.core.AiTokenConfig())
            savedAlarms to savedConfig
        }
        alarms = loadedAlarms
        aiTokenConfig = loadedTokenConfig
    }

    val freeSubscriptionInfo = remember(profile) {
        runCatching { EthioFitnessRules.resolveEffectiveSubscription(profile, null) }
            .getOrElse { EthioFitnessRules.resolveEffectiveSubscription(null, null) }
    }

    fun showMsg(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun promptSignIn(featureName: String) {
        showMsg("$featureName needs Google Sign-In. Tap Connect to finish signing in.")
    }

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

    val navItems = listOf(
        LocalNavItem(ROUTE_DASHBOARD, strings.navHome, Icons.Rounded.Home, "guest_nav_home"),
        LocalNavItem(ROUTE_SCANNER, strings.navScan, Icons.Rounded.CameraAlt, "guest_nav_scan"),
        LocalNavItem(ROUTE_WORKOUTS, strings.navWorkouts, Icons.Rounded.FitnessCenter, "guest_nav_workouts"),
        LocalNavItem(ROUTE_PROFILE, strings.navProfile, Icons.Rounded.Person, "guest_nav_profile")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AppTopBrandBar(
                        currentLanguage = currentLanguage,
                        onLanguageSelected = { lang ->
                            onLanguageSelected(lang)
                            runCatching { LanguagePreferences.saveLanguage(context, lang) }
                            val updated = profile.copy(preferredLanguage = lang.code)
                            profile = updated
                            saveLocalGuestProfile(context, updated)
                        },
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
                                modifier = Modifier.testTag("guest_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = when (themeMode) {
                                        AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                        AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    },
                                    contentDescription = strings.appearanceTitle,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                onClick = onRequestFirebaseSignIn,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.testTag("guest_connect_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Login,
                                        contentDescription = "Connect Google account",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Login",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    )

                    // Slim non-blocking Firebase connection prompt banner
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = "Running without Firebase",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (!firebaseUnavailableReason.isNullOrBlank()) {
                                    "Local Mode (Firebase unavailable)"
                                } else {
                                    "Local Mode • Sign in later to sync"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onRequestFirebaseSignIn,
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("guest_banner_connect_button")
                            ) {
                                Text("Connect", fontWeight = FontWeight.Bold)
                            }
                        }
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
                        startDestination = ROUTE_DASHBOARD
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                strings = strings,
                                profile = profile,
                                subscriptionInfo = freeSubscriptionInfo,
                                mealsState = UiState.Success(localMeals),
                                recentMealsState = UiState.Success(localMeals),
                                recentWorkoutsState = UiState.Success(emptyList()),
                                smartMealIdeasState = null,
                                dailyMealPlanState = null,
                                alarms = alarms,
                                onOpenScanner = { navigateTo(ROUTE_SCANNER) },
                                onOpenWorkouts = { navigateTo(ROUTE_WORKOUTS) },
                                onOpenTrainer = { promptSignIn("AI Trainer") },
                                onOpenUpgradeModal = { promptSignIn("Subscription & Telebirr") },
                                onOpenMedicalModal = { promptSignIn("Encrypted Medical Profile") },
                                onSelectGoalAndMuscle = { goal, muscle ->
                                    val newCal = EthioFitnessRules.calculateDailyCalorieGoal(
                                        age = profile.age,
                                        gender = profile.gender,
                                        weightKg = profile.weightKg,
                                        heightCm = profile.heightCm,
                                        activityLevel = profile.activityLevel,
                                        fitnessGoal = goal
                                    )
                                    val updated = profile.copy(
                                        fitnessGoal = goal,
                                        targetMuscleGroup = muscle,
                                        dailyCalorieGoal = newCal
                                    )
                                    profile = updated
                                    saveLocalGuestProfile(context, updated)
                                    showMsg("Goal updated locally: $goal")
                                },
                                onAddWaterGlass = {
                                    val updated = profile.copy(
                                        waterGlassesToday = (profile.waterGlassesToday + 1).coerceAtMost(40),
                                        waterDateKey = EthioFitnessRules.todayDateKey()
                                    )
                                    profile = updated
                                    saveLocalGuestProfile(context, updated)
                                },
                                onGenerateMealPlan = { promptSignIn("Daily Meal Plan") },
                                onGenerateMealIdeas = { promptSignIn("Smart Meal Ideas") },
                                onToggleAlarm = { alarmId ->
                                    val updated = alarms.map { if (it.id == alarmId) it.copy(enabled = !it.enabled) else it }
                                    alarms = updated
                                    EthioAlarmScheduler.saveAlarms(context, updated)
                                },
                                onAddAlarm = { cat, title, h, m ->
                                    val nextId = (alarms.maxOfOrNull { it.id } ?: 200) + 1
                                    val updated = alarms + com.example.model.EthioReminderAlarm(
                                        id = nextId,
                                        category = cat,
                                        title = title.trim().ifBlank { cat.defaultTitle },
                                        hour = h.coerceIn(0, 23),
                                        minute = m.coerceIn(0, 59),
                                        enabled = true
                                    )
                                    alarms = updated
                                    EthioAlarmScheduler.saveAlarms(context, updated)
                                },
                                onDeleteAlarm = { alarmId ->
                                    EthioAlarmScheduler.cancelAlarm(context, alarmId)
                                    val updated = alarms.filterNot { it.id == alarmId }
                                    alarms = updated
                                    EthioAlarmScheduler.saveAlarms(context, updated)
                                },
                                onDeleteMeal = { mealId ->
                                    localMeals = localMeals.filterNot { it.id == mealId }
                                },
                                onNotifyMessage = { showMsg(it) },
                                onUpdateWeight = { newKg ->
                                    val safeKg = newKg.coerceIn(25.0, 350.0)
                                    val updated = profile.copy(weightKg = safeKg)
                                    profile = updated
                                    saveLocalGuestProfile(context, updated)
                                    showMsg("Weight updated locally: ${"%.1f".format(safeKg)} kg")
                                },
                                approvedSponsors = emptyList(),
                                onOpenAdvertiseModal = { promptSignIn("Paid Sponsorship") },
                                isVideosUnlocked = false
                            )
                        }
                        composable(ROUTE_SCANNER) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            FoodScannerScreen(
                                strings = strings,
                                subscriptionInfo = freeSubscriptionInfo,
                                scannerState = scannerState,
                                isLoggingMeal = false,
                                onAnalyzeBitmap = { bitmap: Bitmap, hint: String ->
                                    if (!aiTokenConfig.hasCustomKey) {
                                        scannerState = FoodScannerUiState.Error(
                                            "Connect Google or add your own Gemini/ChatGPT/Claude API key in Settings to scan meals in Local Mode.",
                                            bitmap
                                        )
                                        return@FoodScannerScreen
                                    }
                                    scope.launch {
                                        scannerState = FoodScannerUiState.Analyzing(bitmap)
                                        try {
                                            val result = GeminiFoodAndWorkoutService(context.applicationContext)
                                                .analyzeMealImage(bitmap, profile, currentLanguage, hint)
                                            scannerState = FoodScannerUiState.ResultReady(bitmap, result)
                                        } catch (e: Exception) {
                                            scannerState = FoodScannerUiState.Error(
                                                e.localizedMessage ?: "Could not analyze image.",
                                                bitmap
                                            )
                                        }
                                    }
                                },
                                onResetScanner = { scannerState = FoodScannerUiState.Idle },
                                onLogMeal = { result: FoodAnalysisResult, mealType: String ->
                                    val entry = MealLog(
                                        id = "local_${System.currentTimeMillis()}",
                                        userId = "local_guest",
                                        foodName = result.foodName,
                                        portionSize = result.portionSize,
                                        calories = result.calories,
                                        proteinGrams = result.proteinGrams,
                                        carbsGrams = result.carbsGrams,
                                        fatsGrams = result.fatsGrams,
                                        fiberGrams = result.fiberGrams,
                                        dateKey = EthioFitnessRules.todayDateKey(),
                                        mealType = mealType
                                    )
                                    localMeals = listOf(entry) + localMeals
                                    scannerState = FoodScannerUiState.Idle
                                    showMsg("Saved locally: ${result.foodName}")
                                    navigateTo(ROUTE_DASHBOARD)
                                },
                                onOpenUpgradeModal = { promptSignIn("Plan Upgrade") },
                                onScannerError = { showMsg(it) },
                                onOpenApiTokenModal = {
                                    aiTokenConfig = ApiTokenManager.readConfig(context)
                                    apiTokenStatusMessage = null
                                    showApiTokenModal = true
                                },
                                activeEngineLabel = aiTokenConfig.activeEngineLabel
                            )
                        }
                        composable(ROUTE_WORKOUTS) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            WorkoutsScreen(
                                strings = strings,
                                profile = profile,
                                subscriptionInfo = freeSubscriptionInfo,
                                workoutState = UiState.Success(null),
                                recentMealsState = UiState.Success(localMeals),
                                recentWorkoutsState = UiState.Success(emptyList()),
                                workoutGenState = WorkoutGenerationState.Idle,
                                sportClipGuideState = null,
                                onSelectGoalAndMuscle = { goal, muscle ->
                                    val updated = profile.copy(fitnessGoal = goal, targetMuscleGroup = muscle)
                                    profile = updated
                                    saveLocalGuestProfile(context, updated)
                                },
                                onGenerateSportClip = { promptSignIn("Workout Form Guide") },
                                onGenerateWorkout = { promptSignIn("AI Workout Generator") },
                                onToggleExercise = { _, _ -> promptSignIn("Workout Sync") },
                                onOpenUpgradeModal = { promptSignIn("Premium Videos") },
                                onNotifyMessage = { showMsg(it) },
                                isVideosUnlocked = false
                            )
                        }
                        composable(ROUTE_PROFILE) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            ProfileAndSubscriptionScreen(
                                strings = strings,
                                currentLanguage = currentLanguage,
                                profile = profile,
                                subscriptionInfo = freeSubscriptionInfo,
                                alarms = alarms,
                                isSaving = false,
                                isRedeemingOtp = false,
                                onLanguageSelected = { lang ->
                                    onLanguageSelected(lang)
                                    val updated = profile.copy(preferredLanguage = lang.code)
                                    profile = updated
                                    saveLocalGuestProfile(context, updated)
                                },
                                onUpdateProfile = { fullName, username, phone, age, gender, weight, height, goal, targetMuscle, activity, lang ->
                                    val newCal = EthioFitnessRules.calculateDailyCalorieGoal(
                                        age = age,
                                        gender = gender,
                                        weightKg = weight,
                                        heightCm = height,
                                        activityLevel = activity,
                                        fitnessGoal = goal
                                    )
                                    val updated = profile.copy(
                                        fullName = fullName,
                                        username = username,
                                        phoneNumber = phone,
                                        age = age,
                                        gender = gender,
                                        weightKg = weight,
                                        heightCm = height,
                                        fitnessGoal = goal,
                                        targetMuscleGroup = targetMuscle,
                                        activityLevel = activity,
                                        preferredLanguage = lang.code,
                                        dailyCalorieGoal = newCal
                                    )
                                    profile = updated
                                    saveLocalGuestProfile(context, updated)
                                    showMsg("Saved locally! Connect Google to sync to cloud.")
                                },
                                onOpenMedicalModal = { promptSignIn("Encrypted Medical Profile") },
                                onRedeemOtp = { promptSignIn("OTP Activation") },
                                onToggleAlarm = { alarmId ->
                                    val updated = alarms.map { if (it.id == alarmId) it.copy(enabled = !it.enabled) else it }
                                    alarms = updated
                                    EthioAlarmScheduler.saveAlarms(context, updated)
                                },
                                onAddAlarm = { cat, title, h, m ->
                                    val nextId = (alarms.maxOfOrNull { it.id } ?: 200) + 1
                                    val updated = alarms + com.example.model.EthioReminderAlarm(
                                        id = nextId,
                                        category = cat,
                                        title = title.trim().ifBlank { cat.defaultTitle },
                                        hour = h.coerceIn(0, 23),
                                        minute = m.coerceIn(0, 59),
                                        enabled = true
                                    )
                                    alarms = updated
                                    EthioAlarmScheduler.saveAlarms(context, updated)
                                },
                                onDeleteAlarm = { alarmId ->
                                    EthioAlarmScheduler.cancelAlarm(context, alarmId)
                                    val updated = alarms.filterNot { it.id == alarmId }
                                    alarms = updated
                                    EthioAlarmScheduler.saveAlarms(context, updated)
                                },
                                onOpenUpgradeModal = { promptSignIn("Telebirr Upgrade") },
                                onSignOut = onRequestFirebaseSignIn,
                                themeMode = themeMode,
                                onThemeModeSelected = onThemeModeSelected,
                                aiTokenConfig = aiTokenConfig,
                                onOpenApiTokenModal = {
                                    aiTokenConfig = ApiTokenManager.readConfig(context)
                                    apiTokenStatusMessage = null
                                    showApiTokenModal = true
                                },
                                approvedSponsors = emptyList(),
                                onOpenAdvertiseModal = { promptSignIn("Paid Sponsorship") },
                                onOpenProposalVault = { showProposalVaultModal = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showApiTokenModal) {
        AiApiTokenModal(
            config = aiTokenConfig,
            userEmail = "",
            isTesting = isTestingApiToken,
            statusMessage = apiTokenStatusMessage,
            statusIsError = apiTokenStatusIsError,
            onTestAndSaveApiKey = { provider, rawKey, preferCustom ->
                scope.launch {
                    isTestingApiToken = true
                    val res = ApiTokenManager.testAndResolveKey(provider, ApiTokenManager.sanitizeApiKey(rawKey))
                    isTestingApiToken = false
                    res.onSuccess { (resolvedProvider, model) ->
                        ApiTokenManager.saveCustomApiKey(context, resolvedProvider, rawKey, model, preferCustom)
                        aiTokenConfig = ApiTokenManager.readConfig(context)
                        apiTokenStatusIsError = false
                        apiTokenStatusMessage = "Connected & saved! ${resolvedProvider.displayName} ($model)"
                    }.onFailure { err ->
                        apiTokenStatusIsError = true
                        apiTokenStatusMessage = err.localizedMessage ?: "API key test failed."
                    }
                }
            },
            onSaveWithoutTest = { provider, rawKey, preferCustom ->
                val res = ApiTokenManager.saveKeyWithoutTest(context, provider, rawKey, preferCustom)
                aiTokenConfig = ApiTokenManager.readConfig(context)
                res.onSuccess { (p, m) ->
                    apiTokenStatusIsError = false
                    apiTokenStatusMessage = "Saved ${p.displayName} key ($m)."
                }.onFailure { err ->
                    apiTokenStatusIsError = true
                    apiTokenStatusMessage = err.localizedMessage ?: "Could not save key."
                }
            },
            onRunDiagnostics = {
                scope.launch {
                    isTestingApiToken = true
                    val (ok, report) = ApiTokenManager.runDiagnostics(context)
                    aiTokenConfig = ApiTokenManager.readConfig(context)
                    isTestingApiToken = false
                    apiTokenStatusIsError = !ok
                    apiTokenStatusMessage = report
                }
            },
            onTogglePreferCustomKey = { preferCustom ->
                ApiTokenManager.setPreferCustomKey(context, preferCustom)
                aiTokenConfig = ApiTokenManager.readConfig(context)
            },
            onClearCustomKey = {
                ApiTokenManager.clearCustomApiKey(context)
                aiTokenConfig = ApiTokenManager.readConfig(context)
                apiTokenStatusIsError = false
                apiTokenStatusMessage = "Saved API key removed."
            },
            onSaveDebugToken = { token ->
                ApiTokenManager.saveAppCheckDebugToken(context, token)
                aiTokenConfig = ApiTokenManager.readConfig(context)
                apiTokenStatusIsError = false
                apiTokenStatusMessage = "Debug token saved."
            },
            onClearDebugToken = {
                ApiTokenManager.clearAppCheckDebugToken(context)
                aiTokenConfig = ApiTokenManager.readConfig(context)
                apiTokenStatusIsError = false
                apiTokenStatusMessage = "Debug token cleared."
            },
            onDismiss = { showApiTokenModal = false }
        )
    }

    if (showProposalVaultModal) {
        BusinessProposalVaultModal(onDismiss = { showProposalVaultModal = false })
    }
}
