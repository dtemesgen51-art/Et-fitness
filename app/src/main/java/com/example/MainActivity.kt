package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.core.AppLanguage
import com.example.core.AppThemeMode
import com.example.core.CrashRecoveryManager
import com.example.core.EthioFitnessRules
import com.example.core.EthioHaptics
import com.example.core.EthioNotificationHelper
import com.example.core.EthioStrings
import com.example.core.LanguagePreferences
import com.example.core.ThemePreferences
import com.example.data.EthioFitnessRepository
import com.example.data.FirebaseConnectionManager
import com.example.data.FirebaseConnectionStatus
import com.example.data.GeminiFoodAndWorkoutService
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.MealBudgetTier
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.EthioFitnessViewModel
import com.example.ui.components.AiApiTokenModal
import com.example.ui.components.AppTopBrandBar
import com.example.ui.components.BusinessProposalVaultModal
import com.example.ui.components.MedicalConditionModal
import com.example.ui.components.SafeModeRecoveryScreen
import com.example.ui.components.SponsorSubmissionModal
import com.example.ui.components.TelebirrUpgradeModal
import com.example.ui.components.TrainerChatModal
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FoodScannerScreen
import com.example.ui.screens.LocalGuestAppShell
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileAndSubscriptionScreen
import com.example.ui.screens.SuperAdminDashboardScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.EthioFitnessTheme
import com.google.firebase.auth.FirebaseAuth

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_SCANNER = "scanner"
const val ROUTE_WORKOUTS = "workouts"
const val ROUTE_PROFILE = "profile"
const val ROUTE_SUPER_ADMIN = "super_admin"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val enterSafeMode = CrashRecoveryManager.shouldEnterSafeMode(this, intent)
        CrashRecoveryManager.setInSafeMode(enterSafeMode)
        // Drop potentially corrupted savedInstanceState when recovering from a startup crash.
        super.onCreate(if (enterSafeMode) null else savedInstanceState)

        // Ensure crash guard is active even if process was restored directly into MainActivity.
        runCatching { application?.let { CrashRecoveryManager.installGlobalHandler(it) } }
        runCatching { enableEdgeToEdge() }

        try {
            setContent {
                var inSafeMode by remember { mutableStateOf(enterSafeMode) }
                var startWithoutFirebase by remember { mutableStateOf(false) }
                val crashReport = remember(inSafeMode) {
                    if (inSafeMode) CrashRecoveryManager.getLastCrashReport(this) else null
                }
                var themeMode by remember {
                    mutableStateOf(
                        runCatching { ThemePreferences.loadThemeMode(this) }.getOrDefault(AppThemeMode.DARK)
                    )
                }
                val systemDark = isSystemInDarkTheme()
                val darkTheme = when (themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> systemDark
                }

                // Reset consecutive crash counter and create notification channels off the main thread.
                LaunchedEffect(inSafeMode) {
                    CrashRecoveryManager.setInSafeMode(inSafeMode)
                    if (!inSafeMode) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { EthioNotificationHelper.ensureChannels(applicationContext) }
                        }
                        kotlinx.coroutines.delay(6_000L)
                        CrashRecoveryManager.markLaunchHealthy(this@MainActivity)
                    }
                }

                if (inSafeMode) {
                    // Use a minimal system-font MaterialTheme so Safe Mode always renders even if custom fonts/themes fail.
                    MaterialTheme(
                        colorScheme = androidx.compose.material3.darkColorScheme(
                            primary = Color(0xFF10B981),
                            onPrimary = Color(0xFF022C22),
                            secondary = Color(0xFFF59E0B),
                            onSecondary = Color(0xFF1F1300),
                            background = Color(0xFF0A0F0D),
                            surface = Color(0xFF111A16),
                            surfaceVariant = Color(0xFF1B2722),
                            onSurface = Color(0xFFF1F5F3),
                            onSurfaceVariant = Color(0xFF9CA3AF)
                        )
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            SafeModeRecoveryScreen(
                                report = crashReport,
                                onRetryOpenApp = {
                                    CrashRecoveryManager.clearCrashState(this@MainActivity)
                                    startWithoutFirebase = false
                                    inSafeMode = false
                                },
                                onResetCacheAndRetry = {
                                    CrashRecoveryManager.clearNonAuthLocalCaches(this@MainActivity)
                                    startWithoutFirebase = false
                                    inSafeMode = false
                                },
                                onContinueWithoutFirebase = {
                                    CrashRecoveryManager.clearCrashState(this@MainActivity)
                                    startWithoutFirebase = true
                                    inSafeMode = false
                                }
                            )
                        }
                    }
                } else {
                    EthioFitnessTheme(darkTheme = darkTheme) {
                        AppNavigation(
                            themeMode = themeMode,
                            onThemeModeSelected = { nextMode ->
                                themeMode = nextMode
                                runCatching { ThemePreferences.saveThemeMode(this, nextMode) }
                            },
                            initialNoFirebaseMode = startWithoutFirebase
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            CrashRecoveryManager.recordException(this, Thread.currentThread().name, true, t)
            showPlainNativeFallback(t)
        }
    }

    private fun showPlainNativeFallback(error: Throwable) {
        try {
            val pad = (24 * resources.displayMetrics.density).toInt()
            val root = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(pad, pad * 2, pad, pad)
                setBackgroundColor(android.graphics.Color.parseColor("#0A0F0D"))
            }
            val title = android.widget.TextView(this).apply {
                text = "EthioFitness Recovery"
                textSize = 22f
                setTextColor(android.graphics.Color.WHITE)
            }
            val detail = android.widget.TextView(this).apply {
                text = "\nA startup error occurred on this device:\n${error::class.java.simpleName}: ${error.message.orEmpty()}"
                textSize = 14f
                setTextColor(android.graphics.Color.LTGRAY)
            }
            val btn = android.widget.Button(this).apply {
                text = "Reset Cache & Restart"
                setOnClickListener {
                    CrashRecoveryManager.clearNonAuthLocalCaches(this@MainActivity)
                    recreate()
                }
            }
            root.addView(title)
            root.addView(detail)
            root.addView(btn)
            setContentView(android.widget.ScrollView(this).apply { addView(root) })
        } catch (_: Throwable) {
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
fun AppNavigation(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onThemeModeSelected: (AppThemeMode) -> Unit = {},
    initialNoFirebaseMode: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var useLocalNoFirebaseMode by remember(initialNoFirebaseMode) {
        mutableStateOf(initialNoFirebaseMode)
    }
    var forcedAuthScreen by remember { mutableStateOf(false) }
    var retryConnectToken by remember { mutableIntStateOf(0) }

    val firebaseStatus by FirebaseConnectionManager.status.collectAsStateWithLifecycle()
    var firebaseAuth by remember { mutableStateOf<FirebaseAuth?>(null) }
    var isConnectingFirebase by remember(retryConnectToken, useLocalNoFirebaseMode) {
        mutableStateOf(!useLocalNoFirebaseMode)
    }
    var firebaseInitFailedReason by remember(retryConnectToken, useLocalNoFirebaseMode) {
        mutableStateOf<String?>(null)
    }

    // Initialize Firebase completely off the main thread with a 5-second timeout
    // so Frame 1 renders immediately and slow/missing Play Services can never crash or ANR startup.
    LaunchedEffect(context, retryConnectToken, useLocalNoFirebaseMode) {
        if (useLocalNoFirebaseMode) {
            isConnectingFirebase = false
            firebaseAuth = null
            return@LaunchedEffect
        }
        isConnectingFirebase = true
        firebaseInitFailedReason = null
        val appCtx = context.applicationContext ?: context
        val authResult = kotlinx.coroutines.withTimeoutOrNull(5_000L) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (FirebaseConnectionManager.ensureConnected(appCtx)) {
                    FirebaseConnectionManager.getAuthOrNull(appCtx)
                } else {
                    null
                }
            }
        }
        firebaseAuth = authResult
        if (authResult == null) {
            val statusReason = (FirebaseConnectionManager.status.value as? FirebaseConnectionStatus.Unavailable)?.reason
            firebaseInitFailedReason = statusReason ?: "Firebase connection timed out on this device."
        }
        isConnectingFirebase = false
    }

    var currentUser by remember(firebaseAuth) {
        mutableStateOf(runCatching { firebaseAuth?.currentUser }.getOrNull())
    }
    var guestLanguage by remember {
        mutableStateOf(runCatching { LanguagePreferences.loadLanguage(context) }.getOrDefault(AppLanguage.EN))
    }

    DisposableEffect(firebaseAuth) {
        val auth = firebaseAuth
        if (auth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { nextAuth ->
                currentUser = runCatching { nextAuth.currentUser }.getOrNull()
            }
            runCatching { auth.addAuthStateListener(listener) }
            onDispose { runCatching { auth.removeAuthStateListener(listener) } }
        }
    }

    val user = currentUser
    val app = context.applicationContext as? Application
    val unavailableReason = firebaseInitFailedReason
        ?: (firebaseStatus as? FirebaseConnectionStatus.Unavailable)?.reason

    val requestFirebaseSignIn: () -> Unit = {
        FirebaseConnectionManager.resetAndRetry(context)
        useLocalNoFirebaseMode = false
        forcedAuthScreen = true
        retryConnectToken += 1
    }

    val enterLocalMode: () -> Unit = {
        forcedAuthScreen = false
        useLocalNoFirebaseMode = true
    }

    if (useLocalNoFirebaseMode || app == null || (!isConnectingFirebase && firebaseAuth == null && !forcedAuthScreen)) {
        LocalGuestAppShell(
            firebaseUnavailableReason = unavailableReason,
            themeMode = themeMode,
            onThemeModeSelected = onThemeModeSelected,
            currentLanguage = guestLanguage,
            onLanguageSelected = { lang ->
                guestLanguage = lang
                runCatching { LanguagePreferences.saveLanguage(context, lang) }
            },
            onRequestFirebaseSignIn = requestFirebaseSignIn
        )
        return
    }

    if (firebaseAuth == null || user == null) {
        val strings = EthioStrings.forLanguage(guestLanguage)
        AuthScreen(
            currentLanguage = guestLanguage,
            strings = strings,
            onLanguageSelected = { lang ->
                guestLanguage = lang
                runCatching { LanguagePreferences.saveLanguage(context, lang) }
            },
            onAuthSuccess = {
                forcedAuthScreen = false
                useLocalNoFirebaseMode = false
                currentUser = runCatching {
                    FirebaseConnectionManager.getAuthOrNull(context)?.currentUser
                }.getOrNull()
            },
            onContinueWithoutFirebase = enterLocalMode,
            firebaseUnavailableReason = if (!isConnectingFirebase && firebaseAuth == null) {
                unavailableReason ?: "Firebase could not initialize on this device."
            } else {
                unavailableReason
            },
            isConnectingFirebase = isConnectingFirebase
        )
    } else {
        val uid = user.uid
        val activeAuth = firebaseAuth
        key(uid) {
            val repositoryResult = remember(app, uid) {
                runCatching { EthioFitnessRepository(app) }
            }
            val repository = repositoryResult.getOrNull()
            if (repository == null) {
                val repoErr = repositoryResult.exceptionOrNull()
                if (repoErr != null) {
                    CrashRecoveryManager.recordException(context, Thread.currentThread().name, true, repoErr)
                }
                SafeModeRecoveryScreen(
                    report = CrashRecoveryManager.getLastCrashReport(context),
                    onRetryOpenApp = {
                        CrashRecoveryManager.clearCrashState(context)
                        FirebaseConnectionManager.resetAndRetry(context)
                        retryConnectToken += 1
                        currentUser = runCatching { activeAuth?.currentUser }.getOrNull()
                    },
                    onResetCacheAndRetry = {
                        CrashRecoveryManager.clearNonAuthLocalCaches(context)
                        currentUser = null
                    },
                    onContinueWithoutFirebase = enterLocalMode
                )
            } else {
                val viewModel: EthioFitnessViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            EthioFitnessViewModel(
                                application = app,
                                repository = repository,
                                aiService = GeminiFoodAndWorkoutService(app),
                                currentUserId = uid,
                                userEmail = user.email.orEmpty(),
                                initialDisplayName = user.displayName.orEmpty()
                            )
                        }
                    }
                )

                AuthenticatedAppRoot(
                    viewModel = viewModel,
                    themeMode = themeMode,
                    onThemeModeSelected = onThemeModeSelected,
                    onContinueWithoutFirebase = enterLocalMode,
                    onSignOut = {
                        val cm = runCatching { CredentialManager.create(context) }.getOrNull()
                        if (cm != null) {
                            signOut(
                                credentialManager = cm,
                                scope = scope,
                                context = context,
                                onSignOutComplete = {
                                    currentUser = null
                                }
                            )
                        } else {
                            runCatching { activeAuth?.signOut() }
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppRoot(
    viewModel: EthioFitnessViewModel,
    themeMode: AppThemeMode,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onContinueWithoutFirebase: () -> Unit,
    onSignOut: () -> Unit
) {
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val subscriptionInfo by viewModel.effectiveSubscription.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val strings = EthioStrings.forLanguage(currentLanguage)

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { viewModel.retryInitialLoad() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("error_retry_button")
                        ) {
                            Text(text = strings.retryBtn)
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("error_sign_out_button")
                        ) {
                            Text(text = strings.signOut)
                        }
                    }
                    OutlinedButton(
                        onClick = onContinueWithoutFirebase,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("error_continue_without_firebase_button")
                    ) {
                        Text(text = "Continue without Firebase")
                    }
                }
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null || !profile.onboardingCompleted) {
                OnboardingScreen(
                    initialFullName = viewModel.initialDisplayName,
                    email = viewModel.userEmail,
                    currentLanguage = currentLanguage,
                    strings = strings,
                    isSaving = isSavingProfile,
                    onLanguageSelected = { viewModel.setLanguage(it) },
                    onSubmitProfile = { fullName, username, phone, age, gender, weight, height, goal, targetMuscle, activity, condition, meds, budget, lang ->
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
                            targetMuscleGroup = targetMuscle,
                            medicalCondition = condition,
                            medications = meds,
                            mealBudgetTier = budget
                        )
                    },
                    onSignOut = onSignOut
                )
            } else {
                EthioFitnessMainShell(
                    viewModel = viewModel,
                    profile = profile,
                    subscriptionInfo = subscriptionInfo,
                    currentLanguage = currentLanguage,
                    themeMode = themeMode,
                    onThemeModeSelected = onThemeModeSelected,
                    snackbarHostState = snackbarHostState,
                    onSignOut = onSignOut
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
    viewModel: EthioFitnessViewModel,
    profile: UserProfile,
    subscriptionInfo: EffectiveSubscriptionInfo,
    currentLanguage: AppLanguage,
    themeMode: AppThemeMode,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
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

    val isSuperAdminAuthorized by viewModel.isSuperAdminAuthorized.collectAsStateWithLifecycle()
    val isCheckingAdminAccess by viewModel.isCheckingAdminAccess.collectAsStateWithLifecycle()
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

    var showMedicalModal by remember { mutableStateOf(false) }
    var showSponsorModal by remember { mutableStateOf(false) }
    var showProposalVaultModal by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        viewModel.checkAndAutoExpireOnFeatureAccess()
    }

    val navItems = listOf(
        NavTabItem(ROUTE_DASHBOARD, strings.navHome, Icons.Rounded.Home, "nav_home"),
        NavTabItem(ROUTE_SCANNER, strings.navScan, Icons.Rounded.CameraAlt, "nav_scan"),
        NavTabItem(ROUTE_WORKOUTS, strings.navWorkouts, Icons.Rounded.FitnessCenter, "nav_workouts"),
        NavTabItem(ROUTE_PROFILE, strings.navProfile, Icons.Rounded.Person, "nav_profile")
    )

    val view = LocalView.current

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
                    containerColor = if (subscriptionInfo.canUseTrainerChatbot) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    contentColor = if (subscriptionInfo.canUseTrainerChatbot) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        Color(0xFF1F1300)
                    },
                    modifier = Modifier.testTag("trainer_fab")
                ) {
                    Icon(
                        imageVector = if (subscriptionInfo.canUseTrainerChatbot) {
                            Icons.Rounded.AutoAwesome
                        } else {
                            Icons.Rounded.Lock
                        },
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
                        if (isSuperAdminAuthorized) {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_SUPER_ADMIN,
                                onClick = { navigateTo(ROUTE_SUPER_ADMIN) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = strings.adminTitle,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = { Text(strings.navAdmin, maxLines = 1) },
                                modifier = Modifier.testTag("nav_admin_button")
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
                        if (isSuperAdminAuthorized) {
                            NavigationRailItem(
                                selected = currentRoute == ROUTE_SUPER_ADMIN,
                                onClick = { navigateTo(ROUTE_SUPER_ADMIN) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = strings.adminTitle,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = { Text(strings.navAdmin) },
                                modifier = Modifier.testTag("nav_admin_button")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        enterTransition = {
                            fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 18 }
                        },
                        exitTransition = {
                            fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { -it / 18 }
                        },
                        popEnterTransition = {
                            fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 18 }
                        },
                        popExitTransition = {
                            fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { it / 18 }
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
                                isVideosUnlocked = subscriptionInfo.canUseGymWorkouts || isSuperAdminAuthorized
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
                                isVideosUnlocked = subscriptionInfo.canUseGymWorkouts || isSuperAdminAuthorized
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
                                onSignOut = onSignOut,
                                themeMode = themeMode,
                                onThemeModeSelected = onThemeModeSelected,
                                aiTokenConfig = aiTokenConfig,
                                onOpenApiTokenModal = { viewModel.openApiTokenModal() },
                                approvedSponsors = approvedSponsorships,
                                onOpenAdvertiseModal = { showSponsorModal = true },
                                onOpenProposalVault = { showProposalVaultModal = true }
                            )
                        }
                        composable(ROUTE_SUPER_ADMIN) {
                            BackHandler { navigateTo(ROUTE_DASHBOARD) }
                            SuperAdminDashboardScreen(
                                strings = strings,
                                isSuperAdminAuthorized = isSuperAdminAuthorized,
                                isCheckingAdminAccess = isCheckingAdminAccess,
                                adminUnlocked = adminUnlocked,
                                usersState = adminUsersState,
                                requestsState = adminRequestsState,
                                isBusy = isAdminBusy,
                                lastSyncedMillis = adminLastSyncedMillis,
                                lastGeneratedOtp = lastGeneratedOtpResult,
                                currentUserEmail = viewModel.userEmail,
                                currentUserUid = viewModel.currentUserId,
                                userActivitySummaries = adminUserActivitySummaries,
                                onRecheckAuthorization = { viewModel.recheckAdminAuthorization() },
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
                                onSwitchAccount = {
                                    navigateTo(ROUTE_DASHBOARD)
                                    onSignOut()
                                },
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
                                onOpenProposalVault = { showProposalVaultModal = true }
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
                ) {
                    onSaved()
                }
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
        BusinessProposalVaultModal(
            onDismiss = { showProposalVaultModal = false }
        )
    }
}
