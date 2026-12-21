package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiTokenConfig
import com.example.core.ApiTokenManager
import com.example.core.AppLanguage
import com.example.core.CustomAiProvider
import com.example.core.EthioAlarmScheduler
import com.example.core.EthioFitnessRules
import com.example.core.EthioNotificationHelper
import com.example.core.LanguagePreferences
import com.example.core.SecurityEncryptionHelper
import com.example.data.AdminUserActivitySummary
import com.example.data.EthioFitnessRepository
import com.example.data.GeminiFoodAndWorkoutService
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
import com.example.model.SubscriptionStatus
import com.example.model.TrainerChatMessage
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.example.model.VideoWorkoutCourse
import com.example.model.WorkoutLog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

@OptIn(ExperimentalCoroutinesApi::class)
class EthioFitnessViewModel(
    application: Application,
    private val repository: EthioFitnessRepository,
    private val aiService: GeminiFoodAndWorkoutService,
    val currentUserId: String,
    val userEmail: String,
    val initialDisplayName: String
) : AndroidViewModel(application) {

    private val dateKey: String = EthioFitnessRules.todayDateKey()
    private val sevenDaysAgoKey: String = EthioFitnessRules.daysAgoDateKey(6)

    private val _currentLanguage = MutableStateFlow(
        runCatching { LanguagePreferences.loadLanguage(application) }.getOrDefault(AppLanguage.EN)
    )
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _scannerState = MutableStateFlow<FoodScannerUiState>(FoodScannerUiState.Idle)
    val scannerState: StateFlow<FoodScannerUiState> = _scannerState.asStateFlow()

    private val _workoutGenState = MutableStateFlow<WorkoutGenerationState>(WorkoutGenerationState.Idle)
    val workoutGenState: StateFlow<WorkoutGenerationState> = _workoutGenState.asStateFlow()

    private val _dailyMealPlanState = MutableStateFlow<UiState<GeneratedDailyMealPlan>?>(null)
    val dailyMealPlanState: StateFlow<UiState<GeneratedDailyMealPlan>?> = _dailyMealPlanState.asStateFlow()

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
                text = "Selam! I'm Trainer, your Gemini AI fitness, medical-aware nutrition & gym coach. Ask me about Ethiopian meals, gram macros, or your gym routine!"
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

    private val _smartMealIdeasState = MutableStateFlow<UiState<String>?>(null)
    val smartMealIdeasState: StateFlow<UiState<String>?> = _smartMealIdeasState.asStateFlow()

    // On-device encrypted AI API Token & App Check Debug Token state (loaded asynchronously on IO)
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

    // Admin Control Center state
    private val _isSuperAdminAuthorized = MutableStateFlow(
        userEmail.equals(EthioFitnessRules.SUPER_ADMIN_EMAIL, ignoreCase = true)
    )
    val isSuperAdminAuthorized: StateFlow<Boolean> = _isSuperAdminAuthorized.asStateFlow()

    private val _isCheckingAdminAccess = MutableStateFlow(false)
    val isCheckingAdminAccess: StateFlow<Boolean> = _isCheckingAdminAccess.asStateFlow()

    private val _adminUnlocked = MutableStateFlow(false)
    val adminUnlocked: StateFlow<Boolean> = _adminUnlocked.asStateFlow()

    private val _adminUsersState = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = _adminUsersState.asStateFlow()

    private val _adminRequestsState = MutableStateFlow<UiState<List<VerificationRequest>>>(UiState.Success(emptyList()))
    val adminRequestsState: StateFlow<UiState<List<VerificationRequest>>> = _adminRequestsState.asStateFlow()

    private val _adminSponsorshipsState = MutableStateFlow<UiState<List<Sponsorship>>>(UiState.Success(emptyList()))
    val adminSponsorshipsState: StateFlow<UiState<List<Sponsorship>>> = _adminSponsorshipsState.asStateFlow()

    private val _isSubmittingSponsor = MutableStateFlow(false)
    val isSubmittingSponsor: StateFlow<Boolean> = _isSubmittingSponsor.asStateFlow()

    private val _isAdminBusy = MutableStateFlow(false)
    val isAdminBusy: StateFlow<Boolean> = _isAdminBusy.asStateFlow()

    private val _adminLastSyncedMillis = MutableStateFlow<Long?>(null)
    val adminLastSyncedMillis: StateFlow<Long?> = _adminLastSyncedMillis.asStateFlow()

    private val _lastGeneratedOtpResult = MutableStateFlow<Pair<String, String>?>(null)
    val lastGeneratedOtpResult: StateFlow<Pair<String, String>?> = _lastGeneratedOtpResult.asStateFlow()

    private val _adminUserActivitySummaries = MutableStateFlow<Map<String, AdminUserActivitySummary>>(emptyMap())
    val adminUserActivitySummaries: StateFlow<Map<String, AdminUserActivitySummary>> = _adminUserActivitySummaries.asStateFlow()

    private var hasTriggeredAutoExpire = false
    private var lastFirestoreLanguage: String? = null
    private var pendingLanguageCode: String? = null
    private var languagePersistJob: Job? = null
    private var lastNotifiedOtpCode: String? = null

    private val _retryTrigger = MutableStateFlow(0)

    fun retryInitialLoad() {
        _retryTrigger.value += 1
    }

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        _retryTrigger.flatMapLatest {
            repository.observeUserProfile(currentUserId)
                .toUiStateFlow("Failed to load profile")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val verificationRequestState: StateFlow<UiState<VerificationRequest?>> =
        _retryTrigger.flatMapLatest {
            repository.observeVerificationRequest(currentUserId)
                .toUiStateFlow("Failed to load verification status")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val todayMealsState: StateFlow<UiState<List<MealLog>>> =
        _retryTrigger.flatMapLatest {
            repository.observeTodayMeals(currentUserId, dateKey)
                .toUiStateFlow("Failed to load today's meals")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val recentMealsState: StateFlow<UiState<List<MealLog>>> =
        _retryTrigger.flatMapLatest {
            repository.observeRecentMeals(currentUserId, sevenDaysAgoKey)
                .toUiStateFlow("Failed to load weekly meals")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val todayWorkoutState: StateFlow<UiState<WorkoutLog?>> =
        _retryTrigger.flatMapLatest {
            repository.observeTodayWorkout(currentUserId, dateKey)
                .toUiStateFlow("Failed to load today's workout")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val recentWorkoutsState: StateFlow<UiState<List<WorkoutLog>>> =
        _retryTrigger.flatMapLatest {
            repository.observeRecentWorkouts(currentUserId, sevenDaysAgoKey)
                .toUiStateFlow("Failed to load weekly workouts")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val vmExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Handled ViewModel coroutine error safely: ${throwable.message}", throwable)
    }

    val approvedSponsorshipsState: StateFlow<List<Sponsorship>> =
        _retryTrigger.flatMapLatest {
            repository.observeApprovedSponsorships()
                .catch { err ->
                    Log.w(TAG, "Sponsors stream error suppressed: ${err.message}")
                    emit(emptyList())
                }
        }.catch { err ->
            Log.w(TAG, "Sponsors outer stream error suppressed: ${err.message}")
            emit(emptyList())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val effectiveSubscription: StateFlow<EffectiveSubscriptionInfo> = combine(
        userProfileState,
        verificationRequestState
    ) { profileUi, verifUi ->
        val profile = (profileUi as? UiState.Success)?.data
        val verif = (verifUi as? UiState.Success)?.data
        runCatching { EthioFitnessRules.resolveEffectiveSubscription(profile, verif) }
            .getOrElse { EthioFitnessRules.resolveEffectiveSubscription(null, null) }
    }.catch { err ->
        Log.w(TAG, "Subscription combine error suppressed: ${err.message}")
        emit(EthioFitnessRules.resolveEffectiveSubscription(null, null))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = EthioFitnessRules.resolveEffectiveSubscription(null, null)
    )

    init {
        viewModelScope.launch(vmExceptionHandler) {
            val appCtx = getApplication<Application>().applicationContext ?: getApplication()
            val (savedAlarms, savedConfig) = withContext(Dispatchers.IO) {
                val a = runCatching { EthioAlarmScheduler.loadAlarms(appCtx) }
                    .getOrDefault(EthioAlarmScheduler.defaultAlarms())
                val c = runCatching { ApiTokenManager.readConfig(appCtx) }
                    .getOrDefault(AiTokenConfig())
                a to c
            }
            _alarms.value = savedAlarms
            _aiTokenConfig.value = savedConfig
        }

        viewModelScope.launch(vmExceptionHandler) {
            _isCheckingAdminAccess.value = true
            _isSuperAdminAuthorized.value = try {
                repository.checkIsCurrentUserAdmin()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Admin check failed safely: ${t.message}")
                false
            } finally {
                _isCheckingAdminAccess.value = false
            }
        }

        viewModelScope.launch(vmExceptionHandler) {
            userProfileState.collect { state ->
                val profile = (state as? UiState.Success)?.data ?: return@collect

                try {
                    // Sync preferred language from Firestore without overriding an in-flight user tap
                    val profileLangCode = profile.preferredLanguage.trim().lowercase()
                    if (profileLangCode in setOf("en", "am", "om")) {
                        if (pendingLanguageCode != null) {
                            if (profileLangCode == pendingLanguageCode) {
                                lastFirestoreLanguage = profileLangCode
                                pendingLanguageCode = null
                            }
                        } else if (profileLangCode != lastFirestoreLanguage) {
                            lastFirestoreLanguage = profileLangCode
                            val profileLang = AppLanguage.fromCode(profileLangCode)
                            if (profileLang != _currentLanguage.value) {
                                _currentLanguage.value = profileLang
                                LanguagePreferences.saveLanguage(getApplication(), profileLang)
                            }
                        }
                    }

                    // Auto-notify user when an Admin generates a 1-time OTP for their account
                    val otpCode = profile.pendingOtpCode?.trim()
                    if (!otpCode.isNullOrBlank() && profile.pendingOtpUsed == false && otpCode != lastNotifiedOtpCode) {
                        lastNotifiedOtpCode = otpCode
                        val planTier = PlanTier.fromRaw(profile.pendingOtpPlanTier)
                        val cycle = BillingCycle.fromRaw(profile.pendingOtpBillingCycle)
                        val planLabel = "${planTier.label} (${cycle.label})"
                        runCatching {
                            EthioNotificationHelper.showOtpReadyNotification(getApplication(), planLabel, otpCode)
                        }
                    }

                    // Subscription auto-expiration lock when endDate has passed
                    if (!hasTriggeredAutoExpire && EthioFitnessRules.needsAutoExpirationLock(profile)) {
                        hasTriggeredAutoExpire = true
                        runCatching {
                            repository.autoExpireSubscriptionIfNeeded()
                        }.onFailure { err ->
                            Log.w(TAG, "Auto-expire skipped safely: ${err.message}")
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w(TAG, "Profile observer error suppressed: ${t.message}")
                }
            }
        }

        // Sync daily subscription renewal reminder notifications (<= 10 days warning, <= 5 days urgent)
        viewModelScope.launch(vmExceptionHandler) {
            combine(effectiveSubscription, _currentLanguage) { sub, lang -> sub to lang }
                .catch { err -> Log.w(TAG, "Renewal reminder flow error: ${err.message}") }
                .collect { (sub, lang) ->
                    runCatching {
                        EthioAlarmScheduler.syncSubscriptionRenewalReminder(
                            context = getApplication(),
                            isPaidActive = sub.isPaidActive,
                            daysRemaining = sub.daysRemaining,
                            planLabel = sub.planTier.label,
                            language = lang
                        )
                    }
                }
        }
    }

    fun checkAndAutoExpireOnFeatureAccess() {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        if (!hasTriggeredAutoExpire && EthioFitnessRules.needsAutoExpirationLock(profile)) {
            hasTriggeredAutoExpire = true
            viewModelScope.launch {
                repository.autoExpireSubscriptionIfNeeded()
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        _currentLanguage.value = language
        LanguagePreferences.saveLanguage(getApplication(), language)
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile != null) {
            pendingLanguageCode = language.code
            languagePersistJob?.cancel()
            languagePersistJob = viewModelScope.launch {
                repository.updatePreferredLanguage(language.code)
                    .onSuccess {
                        lastFirestoreLanguage = language.code
                        if (pendingLanguageCode == language.code) {
                            pendingLanguageCode = null
                        }
                    }
                    .onFailure { err ->
                        if (pendingLanguageCode == language.code) {
                            pendingLanguageCode = null
                        }
                        // Language stays applied locally; log remote sync issue without blocking UX
                        Log.w(TAG, "Language remote sync deferred: ${err.message}")
                    }
            }
        }
    }

    fun openUpgradeModal(preferredTier: PlanTier = PlanTier.PREMIUM) {
        _preselectedPlanTier.value = if (preferredTier == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
        _showUpgradeModal.value = true
    }

    fun dismissUpgradeModal() {
        _showUpgradeModal.value = false
    }

    fun openTrainerChat() {
        checkAndAutoExpireOnFeatureAccess()
        _showTrainerChat.value = true
    }

    fun dismissTrainerChat() {
        _showTrainerChat.value = false
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun showActionMessage(message: String) {
        _actionMessage.value = message
    }

    // --- AI API Token & App Check Debug Token ---

    fun openApiTokenModal() {
        _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
        _apiTokenStatusMessage.value = null
        _apiTokenStatusIsError.value = false
        _showApiTokenModal.value = true
    }

    fun dismissApiTokenModal() {
        _showApiTokenModal.value = false
    }

    fun testAndSaveCustomApiKey(
        selectedProvider: CustomAiProvider,
        rawKey: String,
        preferCustom: Boolean
    ) {
        val cleanKey = ApiTokenManager.sanitizeApiKey(rawKey)
        if (cleanKey.isEmpty() || _isTestingApiToken.value) return
        viewModelScope.launch {
            _isTestingApiToken.value = true
            _apiTokenStatusMessage.value = null
            _apiTokenStatusIsError.value = false
            val res = ApiTokenManager.testAndResolveKey(selectedProvider, cleanKey)
            _isTestingApiToken.value = false
            res.onSuccess { (resolvedProvider, resolvedModel) ->
                val savedOk = ApiTokenManager.saveCustomApiKey(
                    context = getApplication(),
                    provider = resolvedProvider,
                    apiKey = cleanKey,
                    resolvedModel = resolvedModel,
                    preferCustomKey = preferCustom
                )
                _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
                if (savedOk) {
                    _apiTokenStatusIsError.value = false
                    _apiTokenStatusMessage.value = "Connected & saved securely! ${resolvedProvider.displayName} model: $resolvedModel"
                    _trainerError.value = null
                    if (_scannerState.value is FoodScannerUiState.Error) {
                        _scannerState.value = FoodScannerUiState.Idle
                    }
                    _actionMessage.value = "${resolvedProvider.displayName} API key verified and saved."
                } else {
                    _apiTokenStatusIsError.value = true
                    _apiTokenStatusMessage.value = "Key verified, but device storage could not save it. Please try again."
                }
            }.onFailure { err ->
                _apiTokenStatusIsError.value = true
                _apiTokenStatusMessage.value = err.localizedMessage ?: "API key test failed."
            }
        }
    }

    fun saveCustomApiKeyWithoutTest(
        selectedProvider: CustomAiProvider,
        rawKey: String,
        preferCustom: Boolean
    ) {
        val res = ApiTokenManager.saveKeyWithoutTest(
            context = getApplication(),
            selectedProvider = selectedProvider,
            rawKey = rawKey,
            preferCustomKey = preferCustom
        )
        _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
        res.onSuccess { (resolvedProvider, resolvedModel) ->
            _apiTokenStatusIsError.value = false
            _apiTokenStatusMessage.value = "Saved ${resolvedProvider.displayName} key without testing (model: $resolvedModel). Tap \"Test Saved Key\" when online."
            _trainerError.value = null
            if (_scannerState.value is FoodScannerUiState.Error) {
                _scannerState.value = FoodScannerUiState.Idle
            }
            _actionMessage.value = "${resolvedProvider.displayName} API key saved."
        }.onFailure { err ->
            _apiTokenStatusIsError.value = true
            _apiTokenStatusMessage.value = err.localizedMessage ?: "Could not save API key."
        }
    }

    fun runApiTokenDiagnostics() {
        if (_isTestingApiToken.value) return
        viewModelScope.launch {
            _isTestingApiToken.value = true
            _apiTokenStatusMessage.value = null
            _apiTokenStatusIsError.value = false
            val (ok, report) = ApiTokenManager.runDiagnostics(getApplication())
            _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
            _isTestingApiToken.value = false
            _apiTokenStatusIsError.value = !ok
            _apiTokenStatusMessage.value = report
        }
    }

    fun setPreferCustomApiKey(preferCustom: Boolean) {
        ApiTokenManager.setPreferCustomKey(getApplication(), preferCustom)
        _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
    }

    fun clearCustomApiKey() {
        ApiTokenManager.clearCustomApiKey(getApplication())
        _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
        _apiTokenStatusIsError.value = false
        _apiTokenStatusMessage.value = "Saved API key removed. Using default Firebase AI."
    }

    fun saveAppCheckDebugToken(rawToken: String) {
        val cleanToken = rawToken.trim()
        if (cleanToken.length < 8) {
            _apiTokenStatusIsError.value = true
            _apiTokenStatusMessage.value = "Please enter a valid App Check debug token UUID."
            return
        }
        ApiTokenManager.saveAppCheckDebugToken(getApplication(), cleanToken)
        _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
        _apiTokenStatusIsError.value = false
        _apiTokenStatusMessage.value = "Debug token saved. Close and reopen the app once to activate it."
        _actionMessage.value = "App Check debug token saved."
    }

    fun clearAppCheckDebugToken() {
        ApiTokenManager.clearAppCheckDebugToken(getApplication())
        _aiTokenConfig.value = ApiTokenManager.readConfig(getApplication())
        _apiTokenStatusIsError.value = false
        _apiTokenStatusMessage.value = "App Check debug token cleared."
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
        targetMuscleGroup: String? = null,
        medicalCondition: String? = null,
        medications: String? = null,
        mealBudgetTier: MealBudgetTier? = null,
        onSuccess: () -> Unit = {}
    ) {
        _currentLanguage.value = preferredLanguage
        LanguagePreferences.saveLanguage(getApplication(), preferredLanguage)

        val currentProfile = (userProfileState.value as? UiState.Success)?.data
        val resolvedMuscle = if (fitnessGoal == "Muscle Gain") {
            targetMuscleGroup ?: currentProfile?.targetMuscleGroup ?: "Abs"
        } else {
            null
        }
        val resolvedCondition = medicalCondition ?: currentProfile?.medicalCondition
        val resolvedMeds = medications ?: currentProfile?.medications
        val resolvedBudget = mealBudgetTier?.wireValue
            ?: currentProfile?.mealBudgetTier
            ?: MealBudgetTier.BUDGET.wireValue

        viewModelScope.launch {
            _isSavingProfile.value = true
            val result = repository.saveUserProfile(
                fullName = fullName,
                usernameRaw = username,
                phoneNumberRaw = phoneNumber,
                email = userEmail,
                age = age,
                gender = gender,
                weightKg = weightKg,
                heightCm = heightCm,
                fitnessGoal = fitnessGoal,
                targetMuscleGroup = resolvedMuscle,
                activityLevel = activityLevel,
                medicalCondition = resolvedCondition,
                medications = resolvedMeds,
                mealBudgetTier = resolvedBudget,
                preferredLanguage = preferredLanguage.code
            )
            _isSavingProfile.value = false
            result.onSuccess {
                _actionMessage.value = "Profile saved & encrypted."
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save profile."
            }
        }
    }

    fun updateGoalAndMuscle(newGoal: String, targetMuscleGroup: String?) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updateGoalAndMuscle(profile, newGoal, targetMuscleGroup)
                .onSuccess {
                    _actionMessage.value = "Updated goal: $newGoal" +
                        if (!targetMuscleGroup.isNullOrBlank() && newGoal == "Muscle Gain") " ($targetMuscleGroup)" else ""
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update fitness goal."
                }
        }
    }

    fun updateCurrentWeight(newWeightKg: Double) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        if (newWeightKg !in 25.0..350.0) {
            _actionMessage.value = "Please enter a valid weight between 25 and 350 kg."
            return
        }
        viewModelScope.launch {
            repository.updateUserWeight(profile, newWeightKg)
                .onSuccess {
                    _actionMessage.value = "Weight updated to ${"%.1f".format(newWeightKg)} kg!"
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not update weight."
                }
        }
    }

    fun updateMedicalAndBudgetProfile(
        medicalCondition: String,
        medications: String,
        mealBudgetTier: MealBudgetTier,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            val res = repository.updateMedicalAndBudgetProfile(medicalCondition, medications, mealBudgetTier)
            _isSavingProfile.value = false
            res.onSuccess {
                _actionMessage.value = "Medical & budget settings encrypted and saved."
                onSaved()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update medical profile."
            }
        }
    }

    fun addWaterGlass() {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.incrementWaterGlass(dateKey, profile.waterGlassesToday, profile.waterDateKey)
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not log water."
                }
        }
    }

    fun submitTelebirrVerification(
        selectedTier: PlanTier,
        billingCycle: BillingCycle,
        receiptFileName: String?,
        receiptMimeType: String?,
        receiptSizeBytes: Long?,
        receiptPreviewBase64: String?,
        onRedirectToTelegram: () -> Unit
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile == null) {
            _actionMessage.value = "Complete your profile first before upgrading."
            return
        }
        viewModelScope.launch {
            _isSubmittingPayment.value = true
            val result = repository.submitTelebirrVerification(
                profile = profile,
                selectedTier = selectedTier,
                billingCycle = billingCycle,
                receiptFileName = receiptFileName,
                receiptMimeType = receiptMimeType,
                receiptSizeBytes = receiptSizeBytes,
                receiptPreviewBase64 = receiptPreviewBase64
            )
            _isSubmittingPayment.value = false
            result.onSuccess {
                hasTriggeredAutoExpire = false
                _actionMessage.value = "Request saved! Opening @Ethiofitnesset on Telegram."
                onRedirectToTelegram()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not submit verification request."
            }
        }
    }

    fun redeemOneTimeOtp(otpCode: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isRedeemingOtp.value = true
            val result = repository.redeemOneTimeOtp(otpCode)
            _isRedeemingOtp.value = false
            result.onSuccess { (tier, cycle) ->
                hasTriggeredAutoExpire = false
                _actionMessage.value = "Activated ${tier.label} (${cycle.label})! Welcome!"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Invalid or expired OTP code."
            }
        }
    }

    fun analyzeMealPhoto(bitmap: Bitmap, dishHint: String = "") {
        checkAndAutoExpireOnFeatureAccess()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val sub = effectiveSubscription.value
        if (!sub.canUseFoodScanner) {
            openUpgradeModal(PlanTier.ECONOMY)
            return
        }
        if (!sub.canUseUnlimitedScans && sub.scansRemainingToday <= 0) {
            _actionMessage.value = "Daily Economy scan limit (5/5) reached. Upgrade to Premium for unlimited scans."
            openUpgradeModal(PlanTier.PREMIUM)
            return
        }
        if (profile == null) {
            _scannerState.value = FoodScannerUiState.Error("Profile not loaded yet.", bitmap)
            return
        }

        viewModelScope.launch {
            _scannerState.value = FoodScannerUiState.Analyzing(bitmap)
            try {
                val result = aiService.analyzeMealImage(bitmap, profile, _currentLanguage.value, dishHint)
                repository.incrementDailyScanCount(dateKey, profile.dailyScanCount, profile.dailyScanDateKey)
                _scannerState.value = FoodScannerUiState.ResultReady(bitmap, result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI food scan timed out", e)
                _scannerState.value = FoodScannerUiState.Error(
                    "Food scan timed out. Please check your connection and try again.",
                    bitmap
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI food scan failed", e)
                _scannerState.value = FoodScannerUiState.Error(
                    e.localizedMessage ?: "Could not analyze food image. Please try another photo.",
                    bitmap
                )
            }
        }
    }

    fun resetScanner() {
        _scannerState.value = FoodScannerUiState.Idle
    }

    fun logAnalyzedMeal(analysis: FoodAnalysisResult, mealType: String, onLogged: () -> Unit = {}) {
        viewModelScope.launch {
            _isLoggingMeal.value = true
            val result = repository.logMeal(analysis, mealType, dateKey)
            _isLoggingMeal.value = false
            result.onSuccess {
                _actionMessage.value = "Logged ${analysis.foodName} (+${analysis.calories} kcal)"
                _scannerState.value = FoodScannerUiState.Idle
                onLogged()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to log meal."
            }
        }
    }

    fun deleteMeal(mealId: String) {
        viewModelScope.launch {
            repository.deleteMeal(mealId)
                .onSuccess { _actionMessage.value = "Meal removed." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Failed to delete meal." }
        }
    }

    fun generateDailyMealPlan(budgetTier: MealBudgetTier) {
        checkAndAutoExpireOnFeatureAccess()
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        if (!effectiveSubscription.value.canUseDailyMealPlanPrep) {
            openUpgradeModal(PlanTier.PREMIUM)
            return
        }
        viewModelScope.launch {
            _dailyMealPlanState.value = UiState.Loading
            try {
                val plan = aiService.generateDailyMealPlan(profile, budgetTier, _currentLanguage.value)
                _dailyMealPlanState.value = UiState.Success(plan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily meal plan failed", e)
                _dailyMealPlanState.value = UiState.Error(
                    e.localizedMessage ?: "Could not generate daily meal plan."
                )
            }
        }
    }

    fun generateDailyWorkout() {
        checkAndAutoExpireOnFeatureAccess()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val sub = effectiveSubscription.value
        if (!sub.canUseGymWorkouts) {
            openUpgradeModal(PlanTier.PREMIUM)
            return
        }
        if (profile == null) {
            _workoutGenState.value = WorkoutGenerationState.Error("Profile not loaded yet.")
            return
        }

        viewModelScope.launch {
            _workoutGenState.value = WorkoutGenerationState.Generating
            try {
                val generated = aiService.generateDailyWorkout(profile, _currentLanguage.value)
                val saveRes = repository.saveWorkoutRoutine(
                    dateKey = dateKey,
                    routineTitle = generated.routineTitle,
                    focusArea = generated.focusArea,
                    exercises = generated.exercises
                )
                saveRes.onSuccess {
                    _workoutGenState.value = WorkoutGenerationState.Idle
                    _actionMessage.value = "Today's personalized gym workout is ready!"
                }.onFailure { err ->
                    _workoutGenState.value = WorkoutGenerationState.Error(
                        err.localizedMessage ?: "Failed to save workout routine."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Workout generation timed out", e)
                _workoutGenState.value = WorkoutGenerationState.Error("Workout generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Workout generation failed", e)
                _workoutGenState.value = WorkoutGenerationState.Error(
                    e.localizedMessage ?: "Failed to generate workout."
                )
            }
        }
    }

    fun generateSportClipGuide(course: VideoWorkoutCourse) {
        checkAndAutoExpireOnFeatureAccess()
        if (!effectiveSubscription.value.canUseVideoCourses) {
            openUpgradeModal(PlanTier.PREMIUM)
            return
        }
        viewModelScope.launch {
            _sportClipGuideState.value = UiState.Loading
            try {
                val guide = aiService.generateSportClipGuide(
                    courseTitle = course.title,
                    targetMuscle = course.targetMuscle,
                    goal = course.goalCategory,
                    language = _currentLanguage.value
                )
                _sportClipGuideState.value = UiState.Success(course.id to guide)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sport clip guide failed", e)
                _sportClipGuideState.value = UiState.Error(e.localizedMessage ?: "Failed to generate form guide.")
            }
        }
    }

    fun toggleExercise(exerciseId: String, workout: WorkoutLog) {
        checkAndAutoExpireOnFeatureAccess()
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        if (!effectiveSubscription.value.canUseGymWorkouts) {
            openUpgradeModal(PlanTier.PREMIUM)
            return
        }
        viewModelScope.launch {
            repository.toggleExerciseCompletion(
                dateKey = dateKey,
                exerciseId = exerciseId,
                currentCompletedIds = workout.completedExerciseIds,
                totalExercises = workout.totalExercises,
                currentStreak = profile.workoutStreak,
                lastWorkoutDate = profile.lastWorkoutDate
            ).onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update workout progress."
            }
        }
    }

    fun sendTrainerMessage(question: String) {
        checkAndAutoExpireOnFeatureAccess()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val sub = effectiveSubscription.value
        if (!sub.canUseTrainerChatbot) {
            openUpgradeModal(PlanTier.ECONOMY)
            return
        }
        if (!sub.canUseUnlimitedChatbot && sub.chatRemainingToday <= 0) {
            _trainerError.value = "Daily Economy limit (5/5 messages) reached. Upgrade to Premium for unlimited coaching."
            return
        }
        if (profile == null) {
            _trainerError.value = "Profile not loaded yet."
            return
        }
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _isTrainerResponding.value) return

        val meals = (todayMealsState.value as? UiState.Success)?.data ?: emptyList()
        val consumedToday = meals.sumOf { it.calories }
        val userMsg = TrainerChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed
        )
        val historySnapshot = _trainerMessages.value
        _trainerMessages.value = historySnapshot + userMsg
        _trainerError.value = null
        _isTrainerResponding.value = true
        _trainerStreamingText.value = ""

        viewModelScope.launch {
            try {
                val reply = aiService.streamTrainerReply(
                    historyMessages = historySnapshot,
                    userQuestion = trimmed,
                    profile = profile,
                    caloriesConsumedToday = consumedToday,
                    language = _currentLanguage.value,
                    onPartialText = { partial ->
                        _trainerStreamingText.value = partial
                    }
                )
                _trainerStreamingText.value = null
                _trainerMessages.value = _trainerMessages.value + TrainerChatMessage(
                    id = "m_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply
                )
                repository.incrementDailyChatCount(dateKey, profile.dailyChatCount, profile.dailyChatDateKey)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Trainer chat timed out", e)
                _trainerStreamingText.value = null
                _trainerError.value = "Trainer timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Trainer chat failed", e)
                _trainerStreamingText.value = null
                _trainerError.value = e.localizedMessage ?: "Trainer could not respond right now."
            } finally {
                _isTrainerResponding.value = false
            }
        }
    }

    fun generateSmartMealIdeas() {
        checkAndAutoExpireOnFeatureAccess()
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        if (!effectiveSubscription.value.canUsePremiumInsights) {
            openUpgradeModal(PlanTier.PREMIUM)
            return
        }
        val meals = (todayMealsState.value as? UiState.Success)?.data ?: emptyList()
        val remaining = (profile.dailyCalorieGoal - meals.sumOf { it.calories }).coerceAtLeast(150)

        viewModelScope.launch {
            _smartMealIdeasState.value = UiState.Loading
            try {
                val ideas = aiService.generateSmartMealIdeas(profile, remaining, _currentLanguage.value)
                _smartMealIdeasState.value = UiState.Success(ideas)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart meal ideas failed", e)
                _smartMealIdeasState.value = UiState.Error(e.localizedMessage ?: "Could not generate meal ideas.")
            }
        }
    }

    // --- Time Maker (Alarms & Reminders) ---

    fun toggleAlarm(alarmId: Int) {
        val updated = _alarms.value.map { alarm ->
            if (alarm.id == alarmId) alarm.copy(enabled = !alarm.enabled) else alarm
        }
        _alarms.value = updated
        EthioAlarmScheduler.saveAlarms(getApplication(), updated)
    }

    fun addAlarm(category: ReminderCategory, title: String, hour: Int, minute: Int) {
        val nextId = (_alarms.value.maxOfOrNull { it.id } ?: 200) + 1
        val cleanTitle = title.trim().ifBlank { category.defaultTitle }
        val newAlarm = EthioReminderAlarm(
            id = nextId,
            category = category,
            title = cleanTitle,
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            enabled = true
        )
        val updated = _alarms.value + newAlarm
        _alarms.value = updated
        EthioAlarmScheduler.saveAlarms(getApplication(), updated)
        _actionMessage.value = "Reminder scheduled for %02d:%02d".format(newAlarm.hour, newAlarm.minute)
    }

    fun deleteAlarm(alarmId: Int) {
        EthioAlarmScheduler.cancelAlarm(getApplication(), alarmId)
        val updated = _alarms.value.filterNot { it.id == alarmId }
        _alarms.value = updated
        EthioAlarmScheduler.saveAlarms(getApplication(), updated)
    }

    // --- Admin Control Center Actions ---

    fun recheckAdminAuthorization() {
        viewModelScope.launch {
            _isCheckingAdminAccess.value = true
            val ok = repository.checkIsCurrentUserAdmin()
            _isSuperAdminAuthorized.value = ok
            _isCheckingAdminAccess.value = false
            if (ok && _adminUnlocked.value) {
                refreshAdminData()
            }
        }
    }

    fun unlockAdmin(passcode: String): Boolean {
        if (!_isSuperAdminAuthorized.value) return false
        val ok = SecurityEncryptionHelper.verifyAdminPasscode(passcode)
        if (ok) {
            _adminUnlocked.value = true
            refreshAdminData()
        }
        return ok
    }

    fun lockAdmin() {
        _adminUnlocked.value = false
        _lastGeneratedOtpResult.value = null
    }

    fun dismissLastOtpBanner() {
        _lastGeneratedOtpResult.value = null
    }

    fun refreshAdminData() {
        viewModelScope.launch {
            if (!_isSuperAdminAuthorized.value) {
                _adminUsersState.value = UiState.Error("PERMISSION_DENIED: Restricted to Super-Admin.")
                _adminRequestsState.value = UiState.Error("PERMISSION_DENIED: Restricted to Super-Admin.")
                _adminSponsorshipsState.value = UiState.Error("PERMISSION_DENIED: Restricted to Super-Admin.")
                return@launch
            }
            _adminUsersState.value = UiState.Loading
            _adminRequestsState.value = UiState.Loading
            _adminSponsorshipsState.value = UiState.Loading
            val usersRes = repository.adminFetchAllUsers()
            val reqsRes = repository.adminFetchVerificationRequests()
            val sponsorsRes = repository.adminFetchAllSponsorships()
            _adminUsersState.value = usersRes.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Admin access requires verified Admin Google account in Firestore.") }
            )
            _adminRequestsState.value = reqsRes.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load verification requests.") }
            )
            _adminSponsorshipsState.value = sponsorsRes.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load sponsorships.") }
            )
            if (usersRes.isSuccess || reqsRes.isSuccess || sponsorsRes.isSuccess) {
                _adminLastSyncedMillis.value = System.currentTimeMillis()
            }
        }
    }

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
        viewModelScope.launch {
            _isSubmittingSponsor.value = true
            val res = repository.submitSponsorshipRequest(
                businessName = businessName,
                headline = headline,
                description = description,
                address = address,
                contactPhone = contactPhone,
                websiteUrl = websiteUrl,
                receiptFileName = receiptFileName,
                receiptMimeType = receiptMimeType,
                receiptSizeBytes = receiptSizeBytes,
                receiptPreviewBase64 = receiptPreviewBase64
            )
            _isSubmittingSponsor.value = false
            res.onSuccess {
                _actionMessage.value = "Ad request submitted! Share receipt to @Ethiofitnesset for verification."
                onSaved()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not submit sponsorship request."
            }
        }
    }

    fun adminAddSponsorship(
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        amountEtb: Int = EthioFitnessRules.SPONSORSHIP_PRICE_ETB,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val res = repository.adminCreateApprovedSponsorship(
                businessName = businessName,
                headline = headline,
                description = description,
                address = address,
                contactPhone = contactPhone,
                websiteUrl = websiteUrl,
                amountEtb = amountEtb
            )
            _isAdminBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Published verified sponsor: $businessName ($amountEtb ETB)"
                onSaved()
                refreshAdminData()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to add sponsor."
            }
        }
    }

    fun adminSetSponsorshipStatus(sponsorId: String, businessName: String, newStatus: String) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val res = repository.adminUpdateSponsorshipStatus(sponsorId, newStatus)
            _isAdminBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Updated $businessName status to $newStatus."
                refreshAdminData()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update sponsor status."
            }
        }
    }

    fun adminDeleteSponsorship(sponsorId: String, businessName: String) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val res = repository.adminDeleteSponsorship(sponsorId)
            _isAdminBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Deleted sponsor $businessName."
                refreshAdminData()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to delete sponsor."
            }
        }
    }

    fun adminActivateSubscription(
        targetUserId: String,
        targetName: String,
        planTier: PlanTier,
        billingCycle: BillingCycle
    ) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val res = repository.adminActivateUserSubscription(targetUserId, planTier, billingCycle)
            _isAdminBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Approved & activated ${planTier.label} (${billingCycle.label}) for $targetName!"
                refreshAdminData()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to activate subscription."
            }
        }
    }

    fun adminRejectVerification(
        targetUserId: String,
        targetName: String
    ) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val res = repository.adminRejectVerificationRequest(targetUserId)
            _isAdminBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Rejected Telebirr request for $targetName."
                refreshAdminData()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to reject transaction."
            }
        }
    }

    fun adminGenerateOtp(
        targetUserId: String,
        targetName: String,
        planTier: PlanTier,
        billingCycle: BillingCycle
    ) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val res = repository.adminGenerateOtpForUser(targetUserId, planTier, billingCycle)
            _isAdminBusy.value = false
            res.onSuccess { otp ->
                _lastGeneratedOtpResult.value = targetName to otp
                _actionMessage.value = "Generated 1-time OTP $otp for $targetName"
                refreshAdminData()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to generate OTP."
            }
        }
    }

    fun adminLoadUserActivity(targetUserId: String) {
        viewModelScope.launch {
            repository.adminFetchUserActivitySummary(targetUserId)
                .onSuccess { summary ->
                    _adminUserActivitySummaries.value = _adminUserActivitySummaries.value + (targetUserId to summary)
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not load user activity logs."
                }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.message ?: fallbackMessage))
            }

    private companion object {
        const val TAG = "EthioFitnessVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
