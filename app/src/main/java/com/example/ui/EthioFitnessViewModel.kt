package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiTokenConfig
import com.example.core.ApiTokenManager
import com.example.core.AppLanguage
import com.example.core.AuditCategory
import com.example.core.AuditLogAndRbacManager
import com.example.core.AuditLogEntry
import com.example.core.AuditOutcome
import com.example.core.BiometricAuthHelper
import com.example.core.CustomAiProvider
import com.example.core.DataExportManager
import com.example.core.DiscoveredSmartwatch
import com.example.core.EncryptedSyncWorker
import com.example.core.EthioAlarmScheduler
import com.example.core.EthioFitnessRules
import com.example.core.EthioFitnessWidgetProvider
import com.example.core.EthioNotificationHelper
import com.example.core.HeartRateReading
import com.example.core.LanguagePreferences
import com.example.core.MfaState
import com.example.core.RbacRole
import com.example.core.SecurityEncryptionHelper
import com.example.core.SmartwatchBleManager
import com.example.core.SmartwatchState
import com.example.core.SyncAndBackupManager
import com.example.core.SyncConfig
import com.example.core.SyncStatus
import com.example.core.SystemHealthSnapshot
import com.example.core.TeamMember
import com.example.core.TotpMfaManager
import com.example.data.AdminUserActivitySummary
import com.example.data.GeminiFoodAndWorkoutService
import com.example.data.LocalFitnessStore
import com.example.model.AppTimestamp
import com.example.model.BillingCycle
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.EthioReminderAlarm
import com.example.model.FoodAnalysisResult
import com.example.model.GeneratedDailyMealPlan
import com.example.model.MealBudgetTier
import com.example.model.MealLog
import com.example.model.PlanTier
import com.example.model.ReminderCategory
import com.example.model.Sponsorship
import com.example.model.TrainerChatMessage
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.example.model.VideoWorkoutCourse
import com.example.model.WorkoutLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

sealed interface FoodScannerUiState {
    data object Idle : FoodScannerUiState
    data class Analyzing(val previewBitmap: Bitmap) : FoodScannerUiState
    data class ResultReady(val previewBitmap: Bitmap, val result: FoodAnalysisResult) : FoodScannerUiState
    data class Error(val message: String, val previewBitmap: Bitmap? = null) : FoodScannerUiState
}

sealed interface WorkoutGenerationState {
    data object Idle : WorkoutGenerationState
    data object Generating : WorkoutGenerationState
    data class Error(val message: String) : WorkoutGenerationState
}

/**
 * Pure on-device ViewModel backed by [LocalFitnessStore] and direct HTTPS REST AI calls
 * via [GeminiFoodAndWorkoutService]. Zero Firebase or Play Services dependencies.
 */
class EthioFitnessViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val appCtx: Application = application
    private val dateKey: String = EthioFitnessRules.todayDateKey()
    private val aiService by lazy { GeminiFoodAndWorkoutService(appCtx.applicationContext) }

    val currentUserId: String = "local_user"
    val userEmail: String = EthioFitnessRules.SUPER_ADMIN_EMAIL

    private val vmExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Handled ViewModel error safely: ${throwable.message}", throwable)
    }

    private val _currentLanguage = MutableStateFlow(
        runCatching { LanguagePreferences.loadLanguage(appCtx) }.getOrDefault(AppLanguage.EN)
    )
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _profile = MutableStateFlow(
        UserProfile(
            id = "local_user",
            userId = "local_user",
            fullName = "Athlete",
            username = "ethio_athlete",
            preferredLanguage = _currentLanguage.value.code,
            onboardingCompleted = true,
            planTier = PlanTier.FREE.wireValue,
            subscriptionStatus = "free",
            waterDateKey = dateKey
        )
    )
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _allMeals = MutableStateFlow<List<MealLog>>(emptyList())
    val todayMealsState: StateFlow<UiState<List<MealLog>>> = _allMeals
        .map<List<MealLog>, UiState<List<MealLog>>> { list ->
            UiState.Success(list.filter { it.dateKey == dateKey })
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))

    val recentMealsState: StateFlow<UiState<List<MealLog>>> = _allMeals
        .map<List<MealLog>, UiState<List<MealLog>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))

    private val _allWorkouts = MutableStateFlow<List<WorkoutLog>>(emptyList())
    val todayWorkoutState: StateFlow<UiState<WorkoutLog?>> = _allWorkouts
        .map<List<WorkoutLog>, UiState<WorkoutLog?>> { list ->
            UiState.Success(list.firstOrNull { it.dateKey == dateKey })
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(null))

    val recentWorkoutsState: StateFlow<UiState<List<WorkoutLog>>> = _allWorkouts
        .map<List<WorkoutLog>, UiState<List<WorkoutLog>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))

    private val _requests = MutableStateFlow<List<VerificationRequest>>(emptyList())
    private val _sponsorships = MutableStateFlow<List<Sponsorship>>(emptyList())

    val approvedSponsorshipsState: StateFlow<List<Sponsorship>> = _sponsorships
        .map { list -> list.filter { it.status == "approved" } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val effectiveSubscription: StateFlow<EffectiveSubscriptionInfo> = combine(
        _profile,
        _requests
    ) { p, reqs ->
        val latestReq = reqs.firstOrNull { it.userId == currentUserId }
        runCatching { EthioFitnessRules.resolveEffectiveSubscription(p, latestReq) }
            .getOrElse { EthioFitnessRules.resolveEffectiveSubscription(null, null) }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        EthioFitnessRules.resolveEffectiveSubscription(null, null)
    )

    private val _scannerState = MutableStateFlow<FoodScannerUiState>(FoodScannerUiState.Idle)
    val scannerState: StateFlow<FoodScannerUiState> = _scannerState.asStateFlow()

    private val _workoutGenState = MutableStateFlow<WorkoutGenerationState>(WorkoutGenerationState.Idle)
    val workoutGenState: StateFlow<WorkoutGenerationState> = _workoutGenState.asStateFlow()

    private val _dailyMealPlanState = MutableStateFlow<UiState<GeneratedDailyMealPlan>?>(null)
    val dailyMealPlanState: StateFlow<UiState<GeneratedDailyMealPlan>?> = _dailyMealPlanState.asStateFlow()

    private val _smartMealIdeasState = MutableStateFlow<UiState<String>?>(null)
    val smartMealIdeasState: StateFlow<UiState<String>?> = _smartMealIdeasState.asStateFlow()

    private val _sportClipGuideState = MutableStateFlow<UiState<Pair<String, String>>?>(null)
    val sportClipGuideState: StateFlow<UiState<Pair<String, String>>?> = _sportClipGuideState.asStateFlow()

    private val _alarms = MutableStateFlow(EthioAlarmScheduler.defaultAlarms())
    val alarms: StateFlow<List<EthioReminderAlarm>> = _alarms.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isSubmittingPayment = MutableStateFlow(false)
    val isSubmittingPayment: StateFlow<Boolean> = _isSubmittingPayment.asStateFlow()

    private val _isRedeemingOtp = MutableStateFlow(false)
    val isRedeemingOtp: StateFlow<Boolean> = _isRedeemingOtp.asStateFlow()

    private val _isLoggingMeal = MutableStateFlow(false)
    val isLoggingMeal: StateFlow<Boolean> = _isLoggingMeal.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _showUpgradeModal = MutableStateFlow(false)
    val showUpgradeModal: StateFlow<Boolean> = _showUpgradeModal.asStateFlow()

    private val _preselectedPlanTier = MutableStateFlow(PlanTier.PREMIUM)
    val preselectedPlanTier: StateFlow<PlanTier> = _preselectedPlanTier.asStateFlow()

    private val _showTrainerChat = MutableStateFlow(false)
    val showTrainerChat: StateFlow<Boolean> = _showTrainerChat.asStateFlow()

    private val _trainerMessages = MutableStateFlow(
        listOf(
            TrainerChatMessage(
                id = "welcome",
                isUser = false,
                text = "Selam! I'm Trainer, your AI fitness, nutrition & gym coach. Add your Gemini, ChatGPT, or Claude API key in Profile -> AI API Key to chat, scan meals, and generate plans."
            )
        )
    )
    val trainerMessages: StateFlow<List<TrainerChatMessage>> = _trainerMessages.asStateFlow()

    private val _trainerStreamingText = MutableStateFlow<String?>(null)
    val trainerStreamingText: StateFlow<String?> = _trainerStreamingText.asStateFlow()

    private val _isTrainerResponding = MutableStateFlow(false)
    val isTrainerResponding: StateFlow<Boolean> = _isTrainerResponding.asStateFlow()

    private val _trainerError = MutableStateFlow<String?>(null)
    val trainerError: StateFlow<String?> = _trainerError.asStateFlow()

    private val _aiTokenConfig = MutableStateFlow(AiTokenConfig())
    val aiTokenConfig: StateFlow<AiTokenConfig> = _aiTokenConfig.asStateFlow()

    private val _showApiTokenModal = MutableStateFlow(false)
    val showApiTokenModal: StateFlow<Boolean> = _showApiTokenModal.asStateFlow()

    private val _isTestingApiToken = MutableStateFlow(false)
    val isTestingApiToken: StateFlow<Boolean> = _isTestingApiToken.asStateFlow()

    private val _apiTokenStatusMessage = MutableStateFlow<String?>(null)
    val apiTokenStatusMessage: StateFlow<String?> = _apiTokenStatusMessage.asStateFlow()

    private val _apiTokenStatusIsError = MutableStateFlow(false)
    val apiTokenStatusIsError: StateFlow<Boolean> = _apiTokenStatusIsError.asStateFlow()

    // Admin Control Center state (protected by owner passcode)
    private val _adminUnlocked = MutableStateFlow(false)
    val adminUnlocked: StateFlow<Boolean> = _adminUnlocked.asStateFlow()

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = _profile
        .map<UserProfile, UiState<List<UserProfile>>> { UiState.Success(listOf(it)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))

    val adminRequestsState: StateFlow<UiState<List<VerificationRequest>>> = _requests
        .map<List<VerificationRequest>, UiState<List<VerificationRequest>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))

    val adminSponsorshipsState: StateFlow<UiState<List<Sponsorship>>> = _sponsorships
        .map<List<Sponsorship>, UiState<List<Sponsorship>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))

    private val _isSubmittingSponsor = MutableStateFlow(false)
    val isSubmittingSponsor: StateFlow<Boolean> = _isSubmittingSponsor.asStateFlow()

    private val _isAdminBusy = MutableStateFlow(false)
    val isAdminBusy: StateFlow<Boolean> = _isAdminBusy.asStateFlow()

    private val _adminLastSyncedMillis = MutableStateFlow<Long?>(System.currentTimeMillis())
    val adminLastSyncedMillis: StateFlow<Long?> = _adminLastSyncedMillis.asStateFlow()

    private val _lastGeneratedOtpResult = MutableStateFlow<Pair<String, String>?>(null)
    val lastGeneratedOtpResult: StateFlow<Pair<String, String>?> = _lastGeneratedOtpResult.asStateFlow()

    private val _adminUserActivitySummaries = MutableStateFlow<Map<String, AdminUserActivitySummary>>(emptyMap())
    val adminUserActivitySummaries: StateFlow<Map<String, AdminUserActivitySummary>> = _adminUserActivitySummaries.asStateFlow()

    // ---- Enterprise Security, MFA, Sync, RBAC, Audit & Smartwatch State ----
    private val _biometricLockEnabled = MutableStateFlow(BiometricAuthHelper.isLockEnabled(appCtx))
    val biometricLockEnabled: StateFlow<Boolean> = _biometricLockEnabled.asStateFlow()

    private val _appUnlocked = MutableStateFlow(!BiometricAuthHelper.isLockEnabled(appCtx))
    val appUnlocked: StateFlow<Boolean> = _appUnlocked.asStateFlow()

    private val _mfaState = MutableStateFlow(MfaState())
    val mfaState: StateFlow<MfaState> = _mfaState.asStateFlow()

    private val _latestRecoveryCodes = MutableStateFlow<List<String>>(emptyList())
    val latestRecoveryCodes: StateFlow<List<String>> = _latestRecoveryCodes.asStateFlow()

    private val _syncConfig = MutableStateFlow(SyncConfig())
    val syncConfig: StateFlow<SyncConfig> = _syncConfig.asStateFlow()

    private val _isSyncingNow = MutableStateFlow(false)
    val isSyncingNow: StateFlow<Boolean> = _isSyncingNow.asStateFlow()

    private val _systemHealth = MutableStateFlow(
        SystemHealthSnapshot(
            isOnline = false,
            transportLabel = "Checking…",
            ramUsedMb = 0L,
            ramMaxMb = 128L,
            vaultEncryptionActive = false,
            localStorageKb = 0L,
            recordCount = 0
        )
    )
    val systemHealth: StateFlow<SystemHealthSnapshot> = _systemHealth.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    private val _teamMembers = MutableStateFlow<List<TeamMember>>(emptyList())
    val teamMembers: StateFlow<List<TeamMember>> = _teamMembers.asStateFlow()

    private val _activeRole = MutableStateFlow(RbacRole.OWNER)
    val activeRole: StateFlow<RbacRole> = _activeRole.asStateFlow()

    private val _heartRateHistory = MutableStateFlow<List<HeartRateReading>>(emptyList())
    val heartRateHistory: StateFlow<List<HeartRateReading>> = _heartRateHistory.asStateFlow()

    private val watchManager = SmartwatchBleManager(appCtx) { reading ->
        val next = (listOf(reading) + _heartRateHistory.value).take(120)
        _heartRateHistory.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveHeartRateHistory(appCtx, next)
            refreshWidgetSnapshot()
        }
    }
    val smartwatchState: StateFlow<SmartwatchState> = watchManager.state

    init {
        viewModelScope.launch(vmExceptionHandler) {
            val loaded = withContext(Dispatchers.IO) {
                val prof = LocalFitnessStore.loadProfile(appCtx, _currentLanguage.value, useEncryptedVault = true)
                val meals = LocalFitnessStore.loadMeals(appCtx)
                val workouts = LocalFitnessStore.loadWorkouts(appCtx)
                val reqs = LocalFitnessStore.loadRequests(appCtx)
                val sponsors = LocalFitnessStore.loadSponsors(appCtx)
                val hr = LocalFitnessStore.loadHeartRateHistory(appCtx)
                val savedAlarms = runCatching { EthioAlarmScheduler.loadAlarms(appCtx) }
                    .getOrDefault(EthioAlarmScheduler.defaultAlarms())
                val savedConfig = runCatching { ApiTokenManager.readConfig(appCtx) }
                    .getOrDefault(AiTokenConfig())
                val mfa = runCatching { TotpMfaManager.loadState(appCtx) }.getOrDefault(MfaState())
                val syncCfg = runCatching { SyncAndBackupManager.loadConfig(appCtx) }.getOrDefault(SyncConfig())
                val logs = runCatching { AuditLogAndRbacManager.loadAuditLogs(appCtx) }.getOrDefault(emptyList())
                val team = runCatching { AuditLogAndRbacManager.loadTeamMembers(appCtx) }.getOrDefault(emptyList())
                val role = runCatching { AuditLogAndRbacManager.loadActiveRole(appCtx) }.getOrDefault(RbacRole.OWNER)
                val health = runCatching {
                    SyncAndBackupManager.collectSystemHealth(appCtx, meals.size + workouts.size + reqs.size + sponsors.size)
                }.getOrDefault(_systemHealth.value)
                LoadedLocalData(prof, meals, workouts, reqs, sponsors, hr, savedAlarms, savedConfig, mfa, syncCfg, logs, team, role, health)
            }
            _profile.value = loaded.profile
            _allMeals.value = loaded.meals
            _allWorkouts.value = loaded.workouts
            _requests.value = loaded.requests
            _sponsorships.value = loaded.sponsors
            _heartRateHistory.value = loaded.heartRates
            _alarms.value = loaded.alarms
            _aiTokenConfig.value = loaded.tokenConfig
            _mfaState.value = loaded.mfa
            _syncConfig.value = loaded.syncConfig
            _auditLogs.value = loaded.auditLogs
            _teamMembers.value = loaded.teamMembers
            _activeRole.value = loaded.activeRole
            _systemHealth.value = loaded.health
            checkAndAutoExpireOnFeatureAccess()
            refreshWidgetSnapshot()
        }
    }

    private data class LoadedLocalData(
        val profile: UserProfile,
        val meals: List<MealLog>,
        val workouts: List<WorkoutLog>,
        val requests: List<VerificationRequest>,
        val sponsors: List<Sponsorship>,
        val heartRates: List<HeartRateReading>,
        val alarms: List<EthioReminderAlarm>,
        val tokenConfig: AiTokenConfig,
        val mfa: MfaState,
        val syncConfig: SyncConfig,
        val auditLogs: List<AuditLogEntry>,
        val teamMembers: List<TeamMember>,
        val activeRole: RbacRole,
        val health: SystemHealthSnapshot
    )

    fun showActionMessage(message: String) {
        _actionMessage.value = message
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun checkAndAutoExpireOnFeatureAccess() {
        val current = _profile.value
        if (EthioFitnessRules.needsAutoExpirationLock(current)) {
            val updated = current.copy(
                planTier = PlanTier.FREE.wireValue,
                subscriptionStatus = "expired"
            )
            _profile.value = updated
            saveProfileAsync(updated)
        }
    }

    private fun saveProfileAsync(p: UserProfile) {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveProfile(appCtx, p)
        }
    }

    fun setLanguage(language: AppLanguage) {
        _currentLanguage.value = language
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching { LanguagePreferences.saveLanguage(appCtx, language) }
        }
        val updated = _profile.value.copy(preferredLanguage = language.code)
        _profile.value = updated
        saveProfileAsync(updated)
    }

    fun saveProfile(
        fullName: String,
        username: String,
        phoneNumber: String,
        age: Int,
        gender: String,
        weightKg: Double,
        heightCm: Double,
        fitnessGoal: String,
        activityLevel: String,
        preferredLanguage: AppLanguage,
        targetMuscleGroup: String? = _profile.value.targetMuscleGroup,
        medicalCondition: String? = _profile.value.medicalCondition,
        medications: String? = _profile.value.medications,
        mealBudgetTier: MealBudgetTier? = null
    ) {
        _isSavingProfile.value = true
        val calGoal = EthioFitnessRules.calculateDailyCalorieGoal(
            age = age,
            gender = gender,
            weightKg = weightKg,
            heightCm = heightCm,
            activityLevel = activityLevel,
            fitnessGoal = fitnessGoal
        )
        val updated = _profile.value.copy(
            fullName = fullName.trim().ifBlank { "Athlete" },
            username = EthioFitnessRules.normalizeUsername(username).ifBlank { "ethio_athlete" },
            phoneNumber = phoneNumber.trim(),
            age = age.coerceIn(13, 100),
            gender = gender,
            weightKg = weightKg.coerceIn(25.0, 350.0),
            heightCm = heightCm.coerceIn(100.0, 250.0),
            fitnessGoal = fitnessGoal,
            targetMuscleGroup = targetMuscleGroup,
            activityLevel = activityLevel,
            preferredLanguage = preferredLanguage.code,
            medicalCondition = medicalCondition?.trim()?.takeIf { it.isNotBlank() },
            medications = medications?.trim()?.takeIf { it.isNotBlank() },
            mealBudgetTier = mealBudgetTier?.wireValue ?: _profile.value.mealBudgetTier,
            dailyCalorieGoal = calGoal,
            onboardingCompleted = true,
            updatedAt = AppTimestamp.now()
        )
        _currentLanguage.value = preferredLanguage
        _profile.value = updated
        saveProfileAsync(updated)
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching { LanguagePreferences.saveLanguage(appCtx, preferredLanguage) }
        }
        _isSavingProfile.value = false
        _actionMessage.value = "Profile saved on this device!"
    }

    fun updateGoalAndMuscle(goal: String, muscle: String?) {
        val current = _profile.value
        val newCal = EthioFitnessRules.calculateDailyCalorieGoal(
            age = current.age,
            gender = current.gender,
            weightKg = current.weightKg,
            heightCm = current.heightCm,
            activityLevel = current.activityLevel,
            fitnessGoal = goal
        )
        val updated = current.copy(
            fitnessGoal = goal,
            targetMuscleGroup = muscle,
            dailyCalorieGoal = newCal,
            updatedAt = AppTimestamp.now()
        )
        _profile.value = updated
        saveProfileAsync(updated)
        _actionMessage.value = "Goal updated: $goal"
    }

    fun updateCurrentWeight(newKg: Double) {
        val safeKg = newKg.coerceIn(25.0, 350.0)
        val updated = _profile.value.copy(weightKg = safeKg, updatedAt = AppTimestamp.now())
        _profile.value = updated
        saveProfileAsync(updated)
        _actionMessage.value = "Weight updated: ${"%.1f".format(safeKg)} kg"
    }

    fun updateMedicalAndBudgetProfile(
        condition: String,
        medications: String,
        budgetTier: MealBudgetTier,
        onSaved: () -> Unit
    ) {
        _isSavingProfile.value = true
        val updated = _profile.value.copy(
            medicalCondition = condition.trim().takeIf { it.isNotBlank() },
            medications = medications.trim().takeIf { it.isNotBlank() },
            mealBudgetTier = budgetTier.wireValue,
            updatedAt = AppTimestamp.now()
        )
        _profile.value = updated
        saveProfileAsync(updated)
        _isSavingProfile.value = false
        _actionMessage.value = "Health & budget preferences saved!"
        onSaved()
    }

    fun addWaterGlass() {
        val today = EthioFitnessRules.todayDateKey()
        val current = _profile.value
        val base = if (current.waterDateKey == today) current.waterGlassesToday else 0
        val updated = current.copy(
            waterGlassesToday = (base + 1).coerceAtMost(40),
            waterDateKey = today
        )
        _profile.value = updated
        saveProfileAsync(updated)
        refreshWidgetSnapshot()
    }

    // ---- Alarms ----
    fun toggleAlarm(alarmId: Int) {
        val updated = _alarms.value.map { if (it.id == alarmId) it.copy(enabled = !it.enabled) else it }
        _alarms.value = updated
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching { EthioAlarmScheduler.saveAlarms(appCtx, updated) }
        }
    }

    fun addAlarm(category: ReminderCategory, title: String, hour: Int, minute: Int) {
        val nextId = (_alarms.value.maxOfOrNull { it.id } ?: 200) + 1
        val updated = _alarms.value + EthioReminderAlarm(
            id = nextId,
            category = category,
            title = title.trim().ifBlank { category.defaultTitle },
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            enabled = true
        )
        _alarms.value = updated
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching { EthioAlarmScheduler.saveAlarms(appCtx, updated) }
        }
    }

    fun deleteAlarm(alarmId: Int) {
        val updated = _alarms.value.filterNot { it.id == alarmId }
        _alarms.value = updated
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching {
                EthioAlarmScheduler.cancelAlarm(appCtx, alarmId)
                EthioAlarmScheduler.saveAlarms(appCtx, updated)
            }
        }
    }

    // ---- AI Food Scanner ----
    fun analyzeMealPhoto(bitmap: Bitmap, dishHint: String = "") {
        _scannerState.value = FoodScannerUiState.Analyzing(bitmap)
        viewModelScope.launch(vmExceptionHandler) {
            try {
                val res = aiService.analyzeMealImage(bitmap, _profile.value, _currentLanguage.value, dishHint)
                _scannerState.value = FoodScannerUiState.ResultReady(bitmap, res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _scannerState.value = FoodScannerUiState.Error(
                    e.localizedMessage ?: "Could not analyze image. Check your AI API key and internet.",
                    bitmap
                )
            }
        }
    }

    fun resetScanner() {
        _scannerState.value = FoodScannerUiState.Idle
    }

    fun logAnalyzedMeal(result: FoodAnalysisResult, mealType: String, onComplete: () -> Unit) {
        _isLoggingMeal.value = true
        val entry = MealLog(
            id = "meal_${System.currentTimeMillis()}",
            userId = currentUserId,
            foodName = result.foodName,
            portionSize = result.portionSize,
            calories = result.calories,
            proteinGrams = result.proteinGrams,
            carbsGrams = result.carbsGrams,
            fatsGrams = result.fatsGrams,
            fiberGrams = result.fiberGrams,
            sugarGrams = result.sugarGrams,
            sodiumMg = result.sodiumMg,
            micronutrients = result.micronutrients,
            mineralsDetail = result.mineralsDetail,
            vitaminsDetail = result.vitaminsDetail,
            healthScore = result.healthScore,
            dietaryAdvice = result.dietaryAdvice,
            dateKey = dateKey,
            mealType = mealType,
            createdAt = AppTimestamp.now()
        )
        val next = listOf(entry) + _allMeals.value
        _allMeals.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveMeals(appCtx, next)
        }
        _isLoggingMeal.value = false
        _scannerState.value = FoodScannerUiState.Idle
        refreshWidgetSnapshot()
        _actionMessage.value = "Saved meal: ${result.foodName}"
        onComplete()
    }

    fun deleteMeal(mealId: String) {
        val next = _allMeals.value.filterNot { it.id == mealId }
        _allMeals.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveMeals(appCtx, next)
        }
        refreshWidgetSnapshot()
    }

    // ---- AI Meal Plan, Ideas & Workouts ----
    fun generateDailyMealPlan(budgetTier: MealBudgetTier) {
        _dailyMealPlanState.value = UiState.Loading
        viewModelScope.launch(vmExceptionHandler) {
            try {
                val plan = aiService.generateDailyMealPlan(_profile.value, budgetTier, _currentLanguage.value)
                _dailyMealPlanState.value = UiState.Success(plan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _dailyMealPlanState.value = UiState.Error(e.localizedMessage ?: "Add your AI API key to generate meal plans.")
            }
        }
    }

    fun generateSmartMealIdeas() {
        val consumed = _allMeals.value.filter { it.dateKey == dateKey }.sumOf { it.calories }
        val remaining = (_profile.value.dailyCalorieGoal - consumed).coerceAtLeast(250)
        _smartMealIdeasState.value = UiState.Loading
        viewModelScope.launch(vmExceptionHandler) {
            try {
                val ideas = aiService.generateSmartMealIdeas(_profile.value, remaining, _currentLanguage.value)
                _smartMealIdeasState.value = UiState.Success(ideas)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _smartMealIdeasState.value = UiState.Error(e.localizedMessage ?: "Add your AI API key for meal ideas.")
            }
        }
    }

    fun generateDailyWorkout() {
        _workoutGenState.value = WorkoutGenerationState.Generating
        viewModelScope.launch(vmExceptionHandler) {
            try {
                val routine = aiService.generateDailyWorkout(_profile.value, _currentLanguage.value)
                val log = WorkoutLog(
                    id = "workout_${System.currentTimeMillis()}",
                    userId = currentUserId,
                    dateKey = dateKey,
                    routineTitle = routine.routineTitle,
                    focusArea = routine.focusArea,
                    exercises = routine.exercises.map { it.toMap() },
                    completedExerciseIds = emptyList(),
                    totalExercises = routine.exercises.size,
                    completed = false,
                    createdAt = AppTimestamp.now()
                )
                val next = listOf(log) + _allWorkouts.value.filterNot { it.dateKey == dateKey }
                _allWorkouts.value = next
                withContext(Dispatchers.IO) { LocalFitnessStore.saveWorkouts(appCtx, next) }
                _workoutGenState.value = WorkoutGenerationState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _workoutGenState.value = WorkoutGenerationState.Error(
                    e.localizedMessage ?: "Add your AI API key to generate workouts."
                )
            }
        }
    }

    fun toggleExercise(exerciseId: String, workout: WorkoutLog) {
        val toggled = if (exerciseId in workout.completedExerciseIds) {
            workout.completedExerciseIds - exerciseId
        } else {
            workout.completedExerciseIds + exerciseId
        }
        val completedAll = workout.totalExercises > 0 && toggled.size >= workout.totalExercises
        val updatedWorkout = workout.copy(
            completedExerciseIds = toggled,
            completed = completedAll,
            updatedAt = AppTimestamp.now()
        )
        val next = _allWorkouts.value.map { if (it.id == workout.id) updatedWorkout else it }
        _allWorkouts.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveWorkouts(appCtx, next)
        }
        if (completedAll && _profile.value.lastWorkoutDate != dateKey) {
            val nextProfile = _profile.value.copy(
                workoutStreak = _profile.value.workoutStreak + 1,
                lastWorkoutDate = dateKey
            )
            _profile.value = nextProfile
            saveProfileAsync(nextProfile)
            refreshWidgetSnapshot()
        }
    }

    fun generateSportClipGuide(course: VideoWorkoutCourse) {
        _sportClipGuideState.value = UiState.Loading
        viewModelScope.launch(vmExceptionHandler) {
            try {
                val guide = aiService.generateSportClipGuide(
                    course.title,
                    course.targetMuscle,
                    course.goalCategory,
                    _currentLanguage.value
                )
                _sportClipGuideState.value = UiState.Success(course.id to guide)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _sportClipGuideState.value = UiState.Error(e.localizedMessage ?: "Add your AI API key for form guides.")
            }
        }
    }

    // ---- AI Trainer Chat ----
    fun openTrainerChat() { _showTrainerChat.value = true }
    fun dismissTrainerChat() { _showTrainerChat.value = false }

    fun sendTrainerMessage(text: String) {
        val q = text.trim()
        if (q.isEmpty() || _isTrainerResponding.value) return
        val userMsg = TrainerChatMessage("u_${System.currentTimeMillis()}", true, q)
        val history = _trainerMessages.value
        _trainerMessages.value = history + userMsg
        _trainerError.value = null
        _trainerStreamingText.value = ""
        _isTrainerResponding.value = true

        viewModelScope.launch(vmExceptionHandler) {
            try {
                val consumed = _allMeals.value.filter { it.dateKey == dateKey }.sumOf { it.calories }
                val reply = aiService.streamTrainerReply(
                    historyMessages = history,
                    userQuestion = q,
                    profile = _profile.value,
                    caloriesConsumedToday = consumed,
                    language = _currentLanguage.value,
                    onPartialText = { _trainerStreamingText.value = it }
                )
                _trainerMessages.value = _trainerMessages.value + TrainerChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _trainerError.value = e.localizedMessage ?: "Add your AI API key in Profile -> AI API Key to chat."
            } finally {
                _trainerStreamingText.value = null
                _isTrainerResponding.value = false
            }
        }
    }

    // ---- API Token Modal ----
    fun openApiTokenModal() {
        _apiTokenStatusMessage.value = null
        _showApiTokenModal.value = true
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            _aiTokenConfig.value = runCatching { ApiTokenManager.readConfig(appCtx) }.getOrDefault(AiTokenConfig())
        }
    }

    fun dismissApiTokenModal() { _showApiTokenModal.value = false }

    fun testAndSaveCustomApiKey(provider: CustomAiProvider, rawKey: String, preferCustom: Boolean) {
        viewModelScope.launch(vmExceptionHandler) {
            _isTestingApiToken.value = true
            val res = ApiTokenManager.testAndResolveKey(provider, ApiTokenManager.sanitizeApiKey(rawKey))
            _isTestingApiToken.value = false
            res.onSuccess { (resolvedProvider, model) ->
                withContext(Dispatchers.IO) {
                    ApiTokenManager.saveCustomApiKey(appCtx, resolvedProvider, rawKey, model, preferCustom)
                    _aiTokenConfig.value = ApiTokenManager.readConfig(appCtx)
                }
                _apiTokenStatusIsError.value = false
                _apiTokenStatusMessage.value = "Connected & saved! ${resolvedProvider.displayName} ($model)"
            }.onFailure { err ->
                _apiTokenStatusIsError.value = true
                _apiTokenStatusMessage.value = err.localizedMessage ?: "API key test failed."
            }
        }
    }

    fun saveCustomApiKeyWithoutTest(provider: CustomAiProvider, rawKey: String, preferCustom: Boolean) {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            val res = ApiTokenManager.saveKeyWithoutTest(appCtx, provider, rawKey, preferCustom)
            _aiTokenConfig.value = ApiTokenManager.readConfig(appCtx)
            res.onSuccess { (p, m) ->
                _apiTokenStatusIsError.value = false
                _apiTokenStatusMessage.value = "Saved ${p.displayName} key ($m)."
            }.onFailure { err ->
                _apiTokenStatusIsError.value = true
                _apiTokenStatusMessage.value = err.localizedMessage ?: "Could not save key."
            }
        }
    }

    fun runApiTokenDiagnostics() {
        viewModelScope.launch(vmExceptionHandler) {
            _isTestingApiToken.value = true
            val (ok, report) = ApiTokenManager.runDiagnostics(appCtx)
            _aiTokenConfig.value = withContext(Dispatchers.IO) { ApiTokenManager.readConfig(appCtx) }
            _isTestingApiToken.value = false
            _apiTokenStatusIsError.value = !ok
            _apiTokenStatusMessage.value = report
        }
    }

    fun setPreferCustomApiKey(preferCustom: Boolean) {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            ApiTokenManager.setPreferCustomKey(appCtx, preferCustom)
            _aiTokenConfig.value = ApiTokenManager.readConfig(appCtx)
        }
    }

    fun clearCustomApiKey() {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            ApiTokenManager.clearCustomApiKey(appCtx)
            _aiTokenConfig.value = ApiTokenManager.readConfig(appCtx)
            _apiTokenStatusIsError.value = false
            _apiTokenStatusMessage.value = "Saved API key removed."
        }
    }

    fun saveAppCheckDebugToken(token: String) {
        _apiTokenStatusIsError.value = false
        _apiTokenStatusMessage.value = "Firebase is removed in this build; use a Gemini, ChatGPT, or Claude API key above."
    }

    fun clearAppCheckDebugToken() {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            ApiTokenManager.clearAppCheckDebugToken(appCtx)
            _aiTokenConfig.value = ApiTokenManager.readConfig(appCtx)
        }
    }

    // ---- Telebirr Upgrade & OTP ----
    fun openUpgradeModal(tier: PlanTier = PlanTier.PREMIUM) {
        _preselectedPlanTier.value = tier
        _showUpgradeModal.value = true
    }

    fun dismissUpgradeModal() { _showUpgradeModal.value = false }

    fun submitTelebirrVerification(
        selectedTier: PlanTier,
        billingCycle: BillingCycle,
        receiptFileName: String?,
        receiptMimeType: String?,
        receiptSizeBytes: Long?,
        receiptPreviewBase64: String?,
        onSaved: () -> Unit
    ) {
        _isSubmittingPayment.value = true
        val now = AppTimestamp.now()
        val p = _profile.value
        val req = VerificationRequest(
            id = "req_${System.currentTimeMillis()}",
            userId = currentUserId,
            fullName = p.fullName,
            username = p.username,
            email = p.email,
            phoneNumber = p.phoneNumber,
            requestedPlanTier = selectedTier.wireValue,
            requestedBillingCycle = billingCycle.wireValue,
            amountEtb = EthioFitnessRules.priceEtbFor(selectedTier, billingCycle),
            receiptFileName = receiptFileName,
            receiptMimeType = receiptMimeType,
            receiptSizeBytes = receiptSizeBytes,
            receiptPreviewBase64 = receiptPreviewBase64,
            status = "pending_verification",
            createdAt = now,
            updatedAt = now
        )
        val nextReqs = listOf(req) + _requests.value.filterNot { it.userId == currentUserId && it.status == "pending_verification" }
        val nextProfile = p.copy(
            subscriptionStatus = "pending_verification",
            requestedPlanTier = selectedTier.wireValue,
            requestedBillingCycle = billingCycle.wireValue,
            lastVerificationRequestAt = now
        )
        _requests.value = nextReqs
        _profile.value = nextProfile
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveRequests(appCtx, nextReqs)
            LocalFitnessStore.saveProfile(appCtx, nextProfile)
        }
        _isSubmittingPayment.value = false
        _showUpgradeModal.value = false
        _actionMessage.value = "Receipt saved for Admin review!"
        onSaved()
    }

    fun redeemOneTimeOtp(code: String) {
        val clean = code.trim().uppercase()
        val p = _profile.value
        if (clean.isEmpty()) return
        _isRedeemingOtp.value = true
        if (p.pendingOtpCode?.equals(clean, ignoreCase = true) == true && p.pendingOtpUsed == false) {
            val tier = PlanTier.fromRaw(p.pendingOtpPlanTier)
            val cycle = BillingCycle.fromRaw(p.pendingOtpBillingCycle)
            val startMs = System.currentTimeMillis()
            val endMs = startMs + cycle.days * 86_400_000L
            val next = p.copy(
                planTier = tier.wireValue,
                billingCycle = cycle.wireValue,
                subscriptionStatus = "active",
                subscriptionStartDate = AppTimestamp.fromMillis(startMs),
                subscriptionEndDate = AppTimestamp.fromMillis(endMs),
                pendingOtpUsed = true,
                redeemedOtpCode = clean
            )
            _profile.value = next
            saveProfileAsync(next)
            _actionMessage.value = "${tier.label} activated for ${cycle.days} days!"
        } else {
            _actionMessage.value = "Invalid or already used OTP code."
        }
        _isRedeemingOtp.value = false
    }

    // ---- Sponsorships ----
    fun submitSponsorship(
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        receiptFileName: String?,
        receiptMimeType: String?,
        receiptSizeBytes: Long?,
        receiptPreviewBase64: String?,
        onSaved: () -> Unit
    ) {
        _isSubmittingSponsor.value = true
        val now = AppTimestamp.now()
        val sp = Sponsorship(
            id = "sp_${System.currentTimeMillis()}",
            ownerUserId = currentUserId,
            businessName = businessName.trim(),
            headline = headline.trim(),
            description = description.trim(),
            address = address.trim(),
            contactPhone = contactPhone.trim(),
            websiteUrl = websiteUrl.trim(),
            amountEtb = EthioFitnessRules.SPONSORSHIP_PRICE_ETB,
            receiptFileName = receiptFileName,
            receiptMimeType = receiptMimeType,
            receiptSizeBytes = receiptSizeBytes,
            receiptPreviewBase64 = receiptPreviewBase64,
            status = "pending",
            createdAt = now,
            updatedAt = now
        )
        val next = listOf(sp) + _sponsorships.value
        _sponsorships.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveSponsors(appCtx, next)
        }
        _isSubmittingSponsor.value = false
        _actionMessage.value = "Sponsorship submitted for Admin verification!"
        onSaved()
    }

    // ---- Super-Admin Desk (owner passcode gated) ----
    fun unlockAdmin(passcode: String): Boolean {
        return if (SecurityEncryptionHelper.verifyAdminPasscode(passcode)) {
            _adminUnlocked.value = true
            _adminLastSyncedMillis.value = System.currentTimeMillis()
            _actionMessage.value = "Admin Desk unlocked."
            true
        } else {
            _actionMessage.value = "Incorrect Admin passcode."
            false
        }
    }

    fun lockAdmin() { _adminUnlocked.value = false }
    fun refreshAdminData() { _adminLastSyncedMillis.value = System.currentTimeMillis() }
    fun dismissLastOtpBanner() { _lastGeneratedOtpResult.value = null }

    fun adminActivateSubscription(uid: String, name: String, tier: PlanTier, cycle: BillingCycle) {
        val startMs = System.currentTimeMillis()
        val endMs = startMs + cycle.days * 86_400_000L
        val nextProfile = _profile.value.copy(
            planTier = tier.wireValue,
            billingCycle = cycle.wireValue,
            subscriptionStatus = "active",
            subscriptionStartDate = AppTimestamp.fromMillis(startMs),
            subscriptionEndDate = AppTimestamp.fromMillis(endMs)
        )
        val nextReqs = _requests.value.map {
            if (it.userId == uid && it.status == "pending_verification") it.copy(status = "approved") else it
        }
        _profile.value = nextProfile
        _requests.value = nextReqs
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveProfile(appCtx, nextProfile)
            LocalFitnessStore.saveRequests(appCtx, nextReqs)
        }
        _actionMessage.value = "Activated ${tier.label} for $name."
    }

    fun adminRejectVerification(uid: String, name: String) {
        val nextProfile = _profile.value.copy(subscriptionStatus = "free")
        val nextReqs = _requests.value.map {
            if (it.userId == uid && it.status == "pending_verification") it.copy(status = "rejected") else it
        }
        _profile.value = nextProfile
        _requests.value = nextReqs
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveProfile(appCtx, nextProfile)
            LocalFitnessStore.saveRequests(appCtx, nextReqs)
        }
        _actionMessage.value = "Rejected request for $name."
    }

    fun adminGenerateOtp(uid: String, name: String, tier: PlanTier, cycle: BillingCycle) {
        val otp = SecurityEncryptionHelper.generateOneTimeOtpCode()
        val nextProfile = _profile.value.copy(
            pendingOtpCode = otp,
            pendingOtpPlanTier = tier.wireValue,
            pendingOtpBillingCycle = cycle.wireValue,
            pendingOtpUsed = false,
            pendingOtpCreatedAt = AppTimestamp.now()
        )
        _profile.value = nextProfile
        _lastGeneratedOtpResult.value = name to otp
        saveProfileAsync(nextProfile)
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching {
                EthioNotificationHelper.showOtpReadyNotification(appCtx, "${tier.label} (${cycle.label})", otp)
            }
        }
    }

    fun adminLoadUserActivity(uid: String) {
        val meals = _allMeals.value
        val workouts = _allWorkouts.value
        val summary = AdminUserActivitySummary(
            mealCount = meals.size,
            workoutCount = workouts.size,
            completedWorkouts = workouts.count { it.completed },
            latestMealName = meals.firstOrNull()?.foodName,
            latestWorkoutTitle = workouts.firstOrNull()?.routineTitle
        )
        _adminUserActivitySummaries.value = _adminUserActivitySummaries.value + (uid to summary)
    }

    fun adminAddSponsorship(
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        amountEtb: Int,
        onSaved: () -> Unit
    ) {
        val now = AppTimestamp.now()
        val sp = Sponsorship(
            id = "sp_${System.currentTimeMillis()}",
            ownerUserId = currentUserId,
            businessName = businessName.trim(),
            headline = headline.trim(),
            description = description.trim(),
            address = address.trim(),
            contactPhone = contactPhone.trim(),
            websiteUrl = websiteUrl.trim(),
            amountEtb = amountEtb,
            status = "approved",
            createdAt = now,
            updatedAt = now
        )
        val next = listOf(sp) + _sponsorships.value
        _sponsorships.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveSponsors(appCtx, next)
        }
        _actionMessage.value = "Sponsor added & live!"
        onSaved()
    }

    fun adminSetSponsorshipStatus(id: String, name: String, status: String) {
        val next = _sponsorships.value.map { if (it.id == id) it.copy(status = status, updatedAt = AppTimestamp.now()) else it }
        _sponsorships.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveSponsors(appCtx, next)
        }
        _actionMessage.value = "$name marked $status."
    }

    fun adminDeleteSponsorship(id: String, name: String) {
        val next = _sponsorships.value.filterNot { it.id == id }
        _sponsorships.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            LocalFitnessStore.saveSponsors(appCtx, next)
        }
        recordAudit(AuditCategory.ADMIN, "Removed Sponsor", name)
        _actionMessage.value = "Removed sponsor $name."
    }

    // ---- Audit Logs, RBAC & System Health ----
    fun recordAudit(
        category: AuditCategory,
        action: String,
        details: String,
        outcome: AuditOutcome = AuditOutcome.SUCCESS
    ) {
        val actor = _profile.value.fullName.ifBlank { "Owner" }
        val role = _activeRole.value
        val current = _auditLogs.value
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            val next = AuditLogAndRbacManager.appendLog(appCtx, current, actor, role, category, action, details, outcome)
            _auditLogs.value = next
        }
    }

    fun setActiveRole(role: RbacRole) {
        _activeRole.value = role
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            AuditLogAndRbacManager.saveActiveRole(appCtx, role)
        }
        recordAudit(AuditCategory.ADMIN, "Role Switched", "Active role set to ${role.label}")
        _actionMessage.value = "Active role preview: ${role.label}"
    }

    fun addTeamMember(name: String, email: String, role: RbacRole) {
        val cleanName = name.trim()
        val cleanEmail = email.trim().lowercase()
        if (cleanName.length < 2 || !cleanEmail.contains("@")) {
            _actionMessage.value = "Enter a valid member name and email."
            return
        }
        val member = TeamMember(
            id = "tm_${System.currentTimeMillis()}",
            name = cleanName,
            email = cleanEmail,
            role = role
        )
        val next = _teamMembers.value + member
        _teamMembers.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            AuditLogAndRbacManager.saveTeamMembers(appCtx, next)
        }
        recordAudit(AuditCategory.ADMIN, "Added Team Member", "$cleanName (${role.label})")
        _actionMessage.value = "Added $cleanName as ${role.label}."
    }

    fun updateTeamMemberRole(memberId: String, newRole: RbacRole) {
        val next = _teamMembers.value.map { if (it.id == memberId) it.copy(role = newRole) else it }
        _teamMembers.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            AuditLogAndRbacManager.saveTeamMembers(appCtx, next)
        }
        recordAudit(AuditCategory.ADMIN, "Updated Role", "Member role changed to ${newRole.label}")
    }

    fun removeTeamMember(memberId: String) {
        val next = _teamMembers.value.filterNot { it.id == memberId }
        _teamMembers.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            AuditLogAndRbacManager.saveTeamMembers(appCtx, next)
        }
        recordAudit(AuditCategory.ADMIN, "Removed Team Member", memberId)
    }

    fun refreshSystemHealth() {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            val total = _allMeals.value.size + _allWorkouts.value.size + _requests.value.size + _sponsorships.value.size
            _systemHealth.value = SyncAndBackupManager.collectSystemHealth(appCtx, total)
        }
    }

    // ---- Biometric App Lock & TOTP MFA ----
    fun setBiometricLockEnabled(enabled: Boolean) {
        _biometricLockEnabled.value = enabled
        BiometricAuthHelper.setLockEnabled(appCtx, enabled)
        if (!enabled) _appUnlocked.value = true
        recordAudit(AuditCategory.SECURITY, "Biometric Lock", if (enabled) "Enabled" else "Disabled")
        _actionMessage.value = if (enabled) "Biometric vault lock enabled." else "Biometric vault lock disabled."
    }

    fun markAppUnlocked() {
        _appUnlocked.value = true
        recordAudit(AuditCategory.SECURITY, "Vault Unlocked", "Verified via Biometric or MFA")
    }

    fun lockAppNow() {
        if (_biometricLockEnabled.value || _mfaState.value.enabled) {
            _appUnlocked.value = false
        }
    }

    fun enableTotpMfa(secretBase32: String, confirmationCode: String): Boolean {
        if (!TotpMfaManager.verifyCode(secretBase32, confirmationCode)) {
            _actionMessage.value = "Incorrect 6-digit code. Check your authenticator app."
            return false
        }
        val label = _profile.value.email.ifBlank { _profile.value.username }
        val codes = TotpMfaManager.enableMfa(appCtx, label, secretBase32)
        _mfaState.value = TotpMfaManager.loadState(appCtx)
        _latestRecoveryCodes.value = codes
        recordAudit(AuditCategory.SECURITY, "MFA Enabled", "TOTP 2FA enabled with 8 recovery codes")
        _actionMessage.value = "2FA enabled! Save your 8 recovery codes."
        return true
    }

    fun verifyMfaUnlock(code: String): Boolean {
        val ok = TotpMfaManager.verifyActiveMfaOrRecovery(appCtx, code)
        if (ok) {
            _mfaState.value = TotpMfaManager.loadState(appCtx)
            _appUnlocked.value = true
            recordAudit(AuditCategory.SECURITY, "MFA Unlock", "Access granted with TOTP/recovery code")
        } else {
            recordAudit(AuditCategory.SECURITY, "MFA Failed", "Invalid code attempt", AuditOutcome.WARNING)
        }
        return ok
    }

    fun disableTotpMfa() {
        TotpMfaManager.disableMfa(appCtx)
        _mfaState.value = MfaState()
        _latestRecoveryCodes.value = emptyList()
        recordAudit(AuditCategory.SECURITY, "MFA Disabled", "TOTP 2FA turned off", AuditOutcome.WARNING)
        _actionMessage.value = "Two-factor authentication disabled."
    }

    fun dismissRecoveryCodes() {
        _latestRecoveryCodes.value = emptyList()
    }

    // ---- Encrypted Cloud/SAF Backup & HTTPS Sync ----
    fun buildEncryptedBackupEnvelope(passphrase: String): Result<String> = runCatching {
        val plain = DataExportManager.buildFullArchiveJson(
            profile = _profile.value,
            meals = _allMeals.value,
            workouts = _allWorkouts.value,
            auditLogs = _auditLogs.value,
            teamMembers = _teamMembers.value,
            heartRates = _heartRateHistory.value
        )
        val envelope = SecurityEncryptionHelper.encryptBackup(plain, passphrase)
        recordAudit(AuditCategory.SYNC, "Encrypted Backup Created", "${envelope.length / 1024} KB AES-256-GCM")
        envelope
    }

    fun restoreFromEncryptedBackup(envelope: String, passphrase: String) {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            val res = runCatching { SecurityEncryptionHelper.decryptBackup(envelope, passphrase) }
            res.onSuccess { json ->
                runCatching {
                    val root = org.json.JSONObject(json)
                    val pObj = root.optJSONObject("profile")
                    if (pObj != null) {
                        val updated = _profile.value.copy(
                            fullName = pObj.optString("fullName", _profile.value.fullName),
                            username = pObj.optString("username", _profile.value.username),
                            weightKg = pObj.optDouble("weightKg", _profile.value.weightKg),
                            heightCm = pObj.optDouble("heightCm", _profile.value.heightCm),
                            fitnessGoal = pObj.optString("fitnessGoal", _profile.value.fitnessGoal),
                            dailyCalorieGoal = pObj.optInt("dailyCalorieGoal", _profile.value.dailyCalorieGoal),
                            workoutStreak = pObj.optInt("workoutStreak", _profile.value.workoutStreak)
                        )
                        _profile.value = updated
                        LocalFitnessStore.saveProfile(appCtx, updated)
                    }
                    refreshWidgetSnapshot()
                    recordAudit(AuditCategory.SYNC, "Backup Restored", "Decrypted AES-256-GCM archive")
                    _actionMessage.value = "Encrypted backup restored successfully!"
                }.onFailure { err ->
                    recordAudit(AuditCategory.SYNC, "Backup Parse Failed", err.message ?: "Error", AuditOutcome.ERROR)
                    _actionMessage.value = "Backup file is invalid: ${err.localizedMessage}"
                }
            }.onFailure { err ->
                recordAudit(AuditCategory.SYNC, "Backup Decrypt Failed", "Wrong passphrase or tampered file", AuditOutcome.ERROR)
                _actionMessage.value = "Decryption failed. Check your passphrase."
            }
        }
    }

    fun saveSyncConfiguration(serverUrl: String, bearerToken: String, autoSync: Boolean) {
        val cleanUrl = serverUrl.trim()
        if (cleanUrl.isNotEmpty()) {
            val valid = SyncAndBackupManager.validateSyncEndpoint(cleanUrl)
            if (valid.isFailure) {
                _actionMessage.value = valid.exceptionOrNull()?.message ?: "Invalid HTTPS endpoint."
                return
            }
        }
        val next = _syncConfig.value.copy(
            serverUrl = cleanUrl,
            bearerToken = bearerToken.trim(),
            autoSyncEnabled = autoSync && cleanUrl.isNotEmpty(),
            lastStatus = if (cleanUrl.isEmpty()) SyncStatus.LOCAL_ONLY else SyncStatus.IDLE,
            lastError = null
        )
        _syncConfig.value = next
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            SyncAndBackupManager.saveConfig(appCtx, next)
            EncryptedSyncWorker.schedulePeriodic(appCtx, next.autoSyncEnabled)
        }
        recordAudit(AuditCategory.SYNC, "Sync Config Saved", if (cleanUrl.isEmpty()) "Local vault only" else "HTTPS endpoint configured")
        _actionMessage.value = if (cleanUrl.isEmpty()) "Using encrypted local vault only." else "HTTPS sync settings saved!"
    }

    fun triggerSyncNow() {
        val cfg = _syncConfig.value
        if (cfg.serverUrl.isBlank()) {
            _actionMessage.value = "Configure an HTTPS sync endpoint first, or export an encrypted backup."
            return
        }
        if (_isSyncingNow.value) return
        _isSyncingNow.value = true
        _syncConfig.value = cfg.copy(lastStatus = SyncStatus.SYNCING)
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            val json = DataExportManager.buildFullArchiveJson(
                _profile.value,
                _allMeals.value,
                _allWorkouts.value,
                _auditLogs.value,
                _teamMembers.value,
                _heartRateHistory.value
            )
            val updated = SyncAndBackupManager.performEncryptedHttpsSync(appCtx, json, cfg)
            _syncConfig.value = updated
            _isSyncingNow.value = false
            refreshSystemHealth()
            recordAudit(
                AuditCategory.SYNC,
                if (updated.lastStatus == SyncStatus.OK) "Encrypted Sync OK" else "Sync Error",
                updated.lastError ?: "${updated.lastBytesUploaded} B in ${updated.lastLatencyMs} ms",
                if (updated.lastStatus == SyncStatus.OK) AuditOutcome.SUCCESS else AuditOutcome.ERROR
            )
            _actionMessage.value = if (updated.lastStatus == SyncStatus.OK) {
                "Synced encrypted vault (${updated.lastLatencyMs} ms)"
            } else {
                "Sync error: ${updated.lastError}"
            }
        }
    }

    fun triggerTestSyncErrorAlert() {
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            EthioNotificationHelper.showSyncErrorNotification(
                appCtx,
                "Test Sync Alert (EthioFitness)",
                "Push alerts for critical sync errors are working on this device."
            )
        }
        recordAudit(AuditCategory.SYNC, "Test Alert Sent", "Sync error notification verified")
        _actionMessage.value = "Test sync error notification sent!"
    }

    // ---- Exports (PDF / CSV / JSON) ----
    fun buildCsvExport(scope: String): String = when (scope) {
        "meals" -> DataExportManager.buildMealsCsv(_allMeals.value)
        "workouts" -> DataExportManager.buildWorkoutsCsv(_allWorkouts.value)
        "audit" -> DataExportManager.buildAuditLogsCsv(_auditLogs.value)
        else -> DataExportManager.buildAllDataCsv(
            _profile.value, _allMeals.value, _allWorkouts.value, _auditLogs.value, _heartRateHistory.value
        )
    }

    fun buildJsonExport(): String = DataExportManager.buildFullArchiveJson(
        _profile.value, _allMeals.value, _allWorkouts.value, _auditLogs.value, _teamMembers.value, _heartRateHistory.value
    )

    fun generatePdfReportFile() = DataExportManager.generatePdfReportFile(
        appCtx, _profile.value, _allMeals.value, _allWorkouts.value, _auditLogs.value, _heartRateHistory.value
    )

    // ---- Smartwatch BLE ----
    fun watchRequiredPermissions(): Array<String> = watchManager.requiredPermissions()
    fun hasWatchPermissions(): Boolean = watchManager.hasPermissions()
    fun startSmartwatchScan() {
        watchManager.startScan()
        recordAudit(AuditCategory.WATCH, "BLE Scan Started", "Scanning nearby smartwatches")
    }
    fun stopSmartwatchScan() = watchManager.stopScan()
    fun connectSmartwatch(device: DiscoveredSmartwatch) {
        watchManager.connect(device)
        recordAudit(AuditCategory.WATCH, "Watch Connect", "${device.name} (${device.brandHint})")
    }
    fun disconnectSmartwatch() {
        watchManager.disconnect()
        recordAudit(AuditCategory.WATCH, "Watch Disconnected", "BLE session closed")
    }

    private fun refreshWidgetSnapshot() {
        val p = _profile.value
        val kcalToday = _allMeals.value.filter { it.dateKey == dateKey }.sumOf { it.calories }
        val waterToday = if (p.waterDateKey == dateKey) p.waterGlassesToday else 0
        val latestHr = _heartRateHistory.value.firstOrNull()?.bpm
        val badge = when (_syncConfig.value.lastStatus) {
            SyncStatus.OK -> "SYNCED"
            SyncStatus.ERROR -> "ERR!"
            else -> "AES-256"
        }
        EthioFitnessWidgetProvider.saveSnapshotAndRefresh(
            context = appCtx,
            caloriesToday = kcalToday,
            calorieGoal = p.dailyCalorieGoal,
            waterToday = waterToday,
            workoutStreak = p.workoutStreak,
            latestHeartRateBpm = latestHr,
            syncBadge = badge
        )
    }

    override fun onCleared() {
        watchManager.release()
        super.onCleared()
    }

    companion object {
        private const val TAG = "EthioFitnessVM"
    }
}
