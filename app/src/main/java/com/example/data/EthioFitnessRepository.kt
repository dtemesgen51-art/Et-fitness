package com.example.data

import android.content.Context
import com.example.R
import com.example.core.EthioFitnessRules
import com.example.core.OperationType
import com.example.core.SecurityEncryptionHelper
import com.example.core.handleFirestoreError
import com.example.model.BillingCycle
import com.example.model.ExerciseItem
import com.example.model.FoodAnalysisResult
import com.example.model.MealBudgetTier
import com.example.model.MealLog
import com.example.model.PlanTier
import com.example.model.Sponsorship
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.example.model.WorkoutLog
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Date

data class AdminUserActivitySummary(
    val mealCount: Int,
    val workoutCount: Int,
    val completedWorkouts: Int,
    val latestMealName: String?,
    val latestWorkoutTitle: String?
)

class EthioFitnessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = EthioFirestoreProvider.getDatabase(context),
        auth = Firebase.auth,
        appContext = context.applicationContext
    )

    private suspend fun awaitWriteOrQueueOffline(task: Task<Void>) {
        if (EthioFirestoreProvider.isNetworkAvailable(appContext)) {
            withTimeoutOrNull(10_000L) {
                task.await()
            }
        }
    }

    private suspend fun getDocumentOfflineSafe(
        docRef: com.google.firebase.firestore.DocumentReference
    ): DocumentSnapshot? {
        return if (EthioFirestoreProvider.isNetworkAvailable(appContext)) {
            try {
                withTimeoutOrNull(6_000L) {
                    docRef.get().await()
                } ?: docRef.get(Source.CACHE).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                try {
                    docRef.get(Source.CACHE).await()
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            try {
                docRef.get(Source.CACHE).await()
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    fun observeVerificationRequest(userId: String): Flow<VerificationRequest?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("verification_requests").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    fun observeTodayMeals(userId: String, dateKey: String): Flow<List<MealLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/meal_logs"
        emitAll(
            db.collection("users").document(userId).collection("meal_logs")
                .whereEqualTo("dateKey", dateKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MealLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRecentMeals(userId: String, sinceDateKey: String): Flow<List<MealLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/meal_logs"
        emitAll(
            db.collection("users").document(userId).collection("meal_logs")
                .whereGreaterThanOrEqualTo("dateKey", sinceDateKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MealLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeTodayWorkout(userId: String, dateKey: String): Flow<WorkoutLog?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(userId).collection("workout_logs").document(dateKey)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(WorkoutLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    fun observeRecentWorkouts(userId: String, sinceDateKey: String): Flow<List<WorkoutLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/workout_logs"
        emitAll(
            db.collection("users").document(userId).collection("workout_logs")
                .whereGreaterThanOrEqualTo("dateKey", sinceDateKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WorkoutLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        fullName: String,
        usernameRaw: String,
        phoneNumberRaw: String,
        email: String,
        age: Int,
        gender: String,
        weightKg: Double,
        heightCm: Double,
        fitnessGoal: String,
        targetMuscleGroup: String? = null,
        activityLevel: String,
        medicalCondition: String? = null,
        medications: String? = null,
        mealBudgetTier: String = MealBudgetTier.BUDGET.wireValue,
        preferredLanguage: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val normalizedPhone = EthioFitnessRules.normalizePhoneNumber(phoneNumberRaw)
            val cleanUsername = EthioFitnessRules.normalizeUsername(usernameRaw)
            require(fullName.trim().length in 2..80) { "Full name must be 2 to 80 characters." }
            require(EthioFitnessRules.isValidUsername(cleanUsername)) {
                "Username must be 3 to 24 characters using lowercase letters, numbers, or underscore (_)."
            }
            require(EthioFitnessRules.isValidEthiopianPhone(normalizedPhone)) {
                "Enter a valid Ethiopian phone number (09..., 07..., or +251...)."
            }
            require(age in 13..100) { "Age must be between 13 and 100." }
            require(weightKg in 25.0..350.0) { "Weight must be between 25 and 350 kg." }
            require(heightCm in 100.0..250.0) { "Height must be between 100 and 250 cm." }

            val dailyCalories = EthioFitnessRules.calculateDailyCalorieGoal(
                age = age,
                gender = gender,
                weightKg = weightKg,
                heightCm = heightCm,
                activityLevel = activityLevel,
                fitnessGoal = fitnessGoal
            )

            val cleanMuscle = targetMuscleGroup?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val cleanCondition = medicalCondition?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val cleanMeds = medications?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val cleanBudget = MealBudgetTier.fromRaw(mealBudgetTier).wireValue

            appContext?.let {
                SecurityEncryptionHelper.saveEncryptedMedicalCache(
                    context = it,
                    uid = uid,
                    condition = cleanCondition.orEmpty(),
                    medications = cleanMeds.orEmpty()
                )
                SecurityEncryptionHelper.saveEncryptedProfileSnapshot(
                    context = it,
                    uid = uid,
                    username = cleanUsername,
                    phoneNumber = normalizedPhone,
                    email = email.trim()
                )
            }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnapshot = docRef.get().await()
            val oldUsername = existingSnapshot.getString("username")?.let { EthioFitnessRules.normalizeUsername(it) }.orEmpty()

            // Claim unique /usernames/{username} lock document before saving profile
            if (!existingSnapshot.exists() || oldUsername != cleanUsername) {
                val unameRef = db.collection("usernames").document(cleanUsername)
                docPath = unameRef.path
                val unameSnap = unameRef.get().await()
                if (unameSnap.exists() && unameSnap.getString("userId") != uid) {
                    throw IllegalArgumentException("Username @$cleanUsername is already taken. Please choose another.")
                }
                unameRef.set(
                    mapOf(
                        "userId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            docPath = docRef.path
            if (!existingSnapshot.exists()) {
                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "fullName" to fullName.trim(),
                    "username" to cleanUsername,
                    "phoneNumber" to normalizedPhone,
                    "email" to email.trim(),
                    "age" to age,
                    "gender" to gender,
                    "weightKg" to weightKg,
                    "heightCm" to heightCm,
                    "fitnessGoal" to fitnessGoal,
                    "targetMuscleGroup" to cleanMuscle,
                    "activityLevel" to activityLevel,
                    "medicalCondition" to cleanCondition,
                    "medications" to cleanMeds,
                    "mealBudgetTier" to cleanBudget,
                    "preferredLanguage" to preferredLanguage,
                    "dailyCalorieGoal" to dailyCalories,
                    "onboardingCompleted" to true,
                    "planTier" to PlanTier.FREE.wireValue,
                    "subscriptionStatus" to "free",
                    "workoutStreak" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any?>(
                    "fullName" to fullName.trim(),
                    "username" to cleanUsername,
                    "phoneNumber" to normalizedPhone,
                    "age" to age,
                    "gender" to gender,
                    "weightKg" to weightKg,
                    "heightCm" to heightCm,
                    "fitnessGoal" to fitnessGoal,
                    "targetMuscleGroup" to (cleanMuscle ?: ""),
                    "activityLevel" to activityLevel,
                    "medicalCondition" to (cleanCondition ?: ""),
                    "medications" to (cleanMeds ?: ""),
                    "mealBudgetTier" to cleanBudget,
                    "preferredLanguage" to preferredLanguage,
                    "dailyCalorieGoal" to dailyCalories,
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
                docRef.update(updatePayload).await()

                // Release previous username lock after profile update succeeds
                if (oldUsername.isNotEmpty() && oldUsername != cleanUsername) {
                    try {
                        db.collection("usernames").document(oldUsername).delete().await()
                    } catch (_: Exception) {
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(languageCode: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val normalized = languageCode.trim().lowercase()
            require(normalized in setOf("en", "am", "om")) {
                "Unsupported language code: $languageCode"
            }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            awaitWriteOrQueueOffline(
                docRef.update(
                    mapOf(
                        "preferredLanguage" to normalized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                Result.success(Unit)
            } else {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateGoalAndMuscle(
        profile: UserProfile,
        newGoal: String,
        targetMuscleGroup: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val newCalories = EthioFitnessRules.calculateDailyCalorieGoal(
                age = profile.age,
                gender = profile.gender,
                weightKg = profile.weightKg,
                heightCm = profile.heightCm,
                activityLevel = profile.activityLevel,
                fitnessGoal = newGoal
            )
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            awaitWriteOrQueueOffline(
                docRef.update(
                    mapOf(
                        "fitnessGoal" to newGoal.take(40),
                        "targetMuscleGroup" to (targetMuscleGroup?.take(40) ?: ""),
                        "dailyCalorieGoal" to newCalories,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserWeight(
        profile: UserProfile,
        newWeightKg: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(newWeightKg in 25.0..350.0) { "Weight must be between 25 and 350 kg." }
            val newCalories = EthioFitnessRules.calculateDailyCalorieGoal(
                age = profile.age,
                gender = profile.gender,
                weightKg = newWeightKg,
                heightCm = profile.heightCm,
                activityLevel = profile.activityLevel,
                fitnessGoal = profile.fitnessGoal
            )
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            awaitWriteOrQueueOffline(
                docRef.update(
                    mapOf(
                        "weightKg" to newWeightKg,
                        "dailyCalorieGoal" to newCalories,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMedicalAndBudgetProfile(
        medicalCondition: String,
        medications: String,
        mealBudgetTier: MealBudgetTier
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanCondition = medicalCondition.trim().take(200)
            val cleanMeds = medications.trim().take(200)

            appContext?.let {
                SecurityEncryptionHelper.saveEncryptedMedicalCache(
                    context = it,
                    uid = uid,
                    condition = cleanCondition,
                    medications = cleanMeds
                )
            }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            awaitWriteOrQueueOffline(
                docRef.update(
                    mapOf(
                        "medicalCondition" to cleanCondition,
                        "medications" to cleanMeds,
                        "mealBudgetTier" to mealBudgetTier.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementWaterGlass(
        dateKey: String,
        currentGlasses: Int,
        currentDateKey: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val base = if (currentDateKey == dateKey) currentGlasses else 0
            val next = (base + 1).coerceAtMost(40)
            awaitWriteOrQueueOffline(
                docRef.update(
                    mapOf(
                        "waterGlassesToday" to next,
                        "waterDateKey" to dateKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementDailyScanCount(
        dateKey: String,
        currentCount: Int,
        currentDateKey: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val base = if (currentDateKey == dateKey) currentCount else 0
            val next = (base + 1).coerceAtMost(500)
            awaitWriteOrQueueOffline(
                docRef.update(
                    mapOf(
                        "dailyScanCount" to next,
                        "dailyScanDateKey" to dateKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementDailyChatCount(
        dateKey: String,
        currentCount: Int,
        currentDateKey: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val base = if (currentDateKey == dateKey) currentCount else 0
            val next = (base + 1).coerceAtMost(500)
            awaitWriteOrQueueOffline(
                docRef.update(
                    mapOf(
                        "dailyChatCount" to next,
                        "dailyChatDateKey" to dateKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun autoExpireSubscriptionIfNeeded(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "subscriptionStatus" to "expired",
                    "planTier" to PlanTier.FREE.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitTelebirrVerification(
        profile: UserProfile,
        selectedTier: PlanTier,
        billingCycle: BillingCycle,
        receiptFileName: String? = null,
        receiptMimeType: String? = null,
        receiptSizeBytes: Long? = null,
        receiptPreviewBase64: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(selectedTier == PlanTier.ECONOMY || selectedTier == PlanTier.PREMIUM) {
                "Selected tier must be Economy or Premium."
            }
            val amountEtb = EthioFitnessRules.priceEtbFor(selectedTier, billingCycle)

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            awaitWriteOrQueueOffline(
                userRef.update(
                    mapOf(
                        "subscriptionStatus" to "pending_verification",
                        "requestedPlanTier" to selectedTier.wireValue,
                        "requestedBillingCycle" to billingCycle.wireValue,
                        "lastVerificationRequestAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            val reqRef = db.collection("verification_requests").document(uid)
            docPath = reqRef.path
            val existing = getDocumentOfflineSafe(reqRef)
            val safeFileName = receiptFileName?.take(160)
            val safeMime = receiptMimeType?.take(80)
            val safeSize = receiptSizeBytes?.coerceIn(0L, EthioFitnessRules.MAX_RECEIPT_SIZE_BYTES)?.toInt()
            val safePreview = receiptPreviewBase64?.take(340000)

            if (existing == null || !existing.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "fullName" to profile.fullName.ifBlank { "EthioFitness User" },
                    "username" to profile.username.takeIf { it.isNotBlank() },
                    "email" to profile.email,
                    "phoneNumber" to profile.phoneNumber,
                    "paymentMethod" to "Telebirr",
                    "telebirrAccount" to EthioFitnessRules.TELEBIRR_PHONE_NUMBER,
                    "requestedPlanTier" to selectedTier.wireValue,
                    "requestedBillingCycle" to billingCycle.wireValue,
                    "amountEtb" to amountEtb,
                    "receiptFileName" to safeFileName,
                    "receiptMimeType" to safeMime,
                    "receiptSizeBytes" to safeSize,
                    "receiptPreviewBase64" to safePreview,
                    "status" to "pending_verification",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
                awaitWriteOrQueueOffline(reqRef.set(payload))
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "fullName" to profile.fullName.ifBlank { "EthioFitness User" },
                    "username" to profile.username.takeIf { it.isNotBlank() },
                    "phoneNumber" to profile.phoneNumber,
                    "requestedPlanTier" to selectedTier.wireValue,
                    "requestedBillingCycle" to billingCycle.wireValue,
                    "amountEtb" to amountEtb,
                    "receiptFileName" to safeFileName,
                    "receiptMimeType" to safeMime,
                    "receiptSizeBytes" to safeSize,
                    "receiptPreviewBase64" to safePreview,
                    "status" to "pending_verification",
                    "updatedAt" to FieldValue.serverTimestamp()
                ).entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
                awaitWriteOrQueueOffline(reqRef.update(payload))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun redeemOneTimeOtp(enteredOtp: String): Result<Pair<PlanTier, BillingCycle>> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanCode = enteredOtp.trim().uppercase()
            require(cleanCode.length >= 4) { "Enter your full one-time OTP code." }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            val profile = snap.toObject(UserProfile::class.java)
                ?: throw IllegalStateException("Profile not found.")

            val expectedCode = profile.pendingOtpCode?.trim()?.uppercase()
            require(!expectedCode.isNullOrBlank() && profile.pendingOtpUsed == false) {
                "No active unused OTP is available on your account."
            }
            require(cleanCode == expectedCode) {
                "Invalid OTP code. Check the code provided by Admin."
            }

            val targetTier = PlanTier.fromRaw(profile.pendingOtpPlanTier)
            require(targetTier == PlanTier.ECONOMY || targetTier == PlanTier.PREMIUM) {
                "OTP plan tier is invalid."
            }
            val cycle = BillingCycle.fromRaw(profile.pendingOtpBillingCycle)
            val endCal = Calendar.getInstance().apply {
                time = Date()
                add(Calendar.DAY_OF_YEAR, cycle.days)
            }

            docRef.update(
                mapOf(
                    "planTier" to targetTier.wireValue,
                    "billingCycle" to cycle.wireValue,
                    "subscriptionStatus" to "active",
                    "subscriptionStartDate" to FieldValue.serverTimestamp(),
                    "subscriptionEndDate" to Timestamp(endCal.time),
                    "pendingOtpUsed" to true,
                    "redeemedOtpCode" to expectedCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(targetTier to cycle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Admin Operations (Protected server-side by isAdmin() in firestore.rules) ---

    suspend fun checkIsCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        val emailMatch = user.email?.equals(EthioFitnessRules.SUPER_ADMIN_EMAIL, ignoreCase = true) == true
        if (emailMatch && user.isEmailVerified) return true
        return try {
            val snap = db.collection("admins").document(user.uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun adminRejectVerificationRequest(targetUserId: String): Result<Unit> {
        var docPath = "verification_requests/$targetUserId"
        return try {
            requireUserId()
            val verifRef = db.collection("verification_requests").document(targetUserId)
            val verifSnap = verifRef.get().await()
            if (verifSnap.exists()) {
                verifRef.update(
                    mapOf(
                        "status" to "rejected",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Reset user subscriptionStatus back to free only if currently pending verification
            // so rejecting a renewal request never revokes an already active paid plan.
            val userRef = db.collection("users").document(targetUserId)
            docPath = userRef.path
            val userSnap = userRef.get().await()
            val currentStatus = userSnap.getString("subscriptionStatus")
            if (userSnap.exists() && currentStatus == "pending_verification") {
                userRef.update(
                    mapOf(
                        "subscriptionStatus" to "free",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminFetchAllUsers(): Result<List<UserProfile>> {
        val docPath = "users"
        return try {
            requireUserId()
            val snap = db.collection("users").get().await()
            val users = snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            Result.success(users)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminFetchVerificationRequests(): Result<List<VerificationRequest>> {
        val docPath = "verification_requests"
        return try {
            requireUserId()
            val snap = db.collection("verification_requests").get().await()
            val reqs = snap.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            Result.success(reqs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminActivateUserSubscription(
        targetUserId: String,
        planTier: PlanTier,
        billingCycle: BillingCycle
    ): Result<Unit> {
        var docPath = "users/$targetUserId"
        return try {
            requireUserId()
            require(planTier == PlanTier.ECONOMY || planTier == PlanTier.PREMIUM)
            val endCal = Calendar.getInstance().apply {
                time = Date()
                add(Calendar.DAY_OF_YEAR, billingCycle.days)
            }
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "planTier" to planTier.wireValue,
                    "billingCycle" to billingCycle.wireValue,
                    "subscriptionStatus" to "active",
                    "subscriptionStartDate" to FieldValue.serverTimestamp(),
                    "subscriptionEndDate" to Timestamp(endCal.time),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val verifRef = db.collection("verification_requests").document(targetUserId)
            docPath = verifRef.path
            val verifSnap = verifRef.get().await()
            if (verifSnap.exists()) {
                verifRef.update(
                    mapOf(
                        "status" to "approved",
                        "requestedPlanTier" to planTier.wireValue,
                        "requestedBillingCycle" to billingCycle.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminGenerateOtpForUser(
        targetUserId: String,
        planTier: PlanTier,
        billingCycle: BillingCycle
    ): Result<String> {
        val docPath = "users/$targetUserId"
        return try {
            requireUserId()
            require(planTier == PlanTier.ECONOMY || planTier == PlanTier.PREMIUM)
            val otp = SecurityEncryptionHelper.generateOneTimeOtpCode()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "pendingOtpCode" to otp,
                    "pendingOtpPlanTier" to planTier.wireValue,
                    "pendingOtpBillingCycle" to billingCycle.wireValue,
                    "pendingOtpUsed" to false,
                    "pendingOtpCreatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(otp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminFetchUserActivitySummary(targetUserId: String): Result<AdminUserActivitySummary> {
        val docPath = "users/$targetUserId"
        return try {
            requireUserId()
            val mealsSnap = db.collection("users").document(targetUserId).collection("meal_logs").get().await()
            val workoutsSnap = db.collection("users").document(targetUserId).collection("workout_logs").get().await()
            val meals = mealsSnap.toObjects(MealLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            val workouts = workoutsSnap.toObjects(WorkoutLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.dateKey }
            Result.success(
                AdminUserActivitySummary(
                    mealCount = meals.size,
                    workoutCount = workouts.size,
                    completedWorkouts = workouts.count { it.completed },
                    latestMealName = meals.firstOrNull()?.foodName,
                    latestWorkoutTitle = workouts.firstOrNull()?.routineTitle
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun logMeal(
        analysis: FoodAnalysisResult,
        mealType: String,
        dateKey: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/meal_logs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("meal_logs").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "foodName" to analysis.foodName.take(120).ifBlank { "Analyzed Meal" },
                "portionSize" to analysis.portionSize.take(100).ifBlank { "1 serving" },
                "calories" to analysis.calories.coerceIn(0, 5000),
                "proteinGrams" to analysis.proteinGrams.coerceIn(0.0, 500.0),
                "carbsGrams" to analysis.carbsGrams.coerceIn(0.0, 500.0),
                "fatsGrams" to analysis.fatsGrams.coerceIn(0.0, 500.0),
                "fiberGrams" to analysis.fiberGrams.coerceIn(0.0, 200.0),
                "sugarGrams" to analysis.sugarGrams.coerceIn(0.0, 500.0),
                "sodiumMg" to analysis.sodiumMg.coerceIn(0.0, 15000.0),
                "micronutrients" to analysis.micronutrients.take(500).ifBlank { "Iron, Potassium, B-Vitamins" },
                "mineralsDetail" to analysis.mineralsDetail.take(600),
                "vitaminsDetail" to analysis.vitaminsDetail.take(600),
                "healthScore" to analysis.healthScore.coerceIn(1, 10),
                "dietaryAdvice" to analysis.dietaryAdvice.take(600).ifBlank { "Balanced portion." },
                "dateKey" to dateKey,
                "mealType" to mealType,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            awaitWriteOrQueueOffline(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(mealId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/meal_logs/$mealId"
        return try {
            val uid = requireUserId()
            require(mealId.isNotBlank()) { "Meal ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("meal_logs").document(mealId)
            docPath = docRef.path
            awaitWriteOrQueueOffline(docRef.delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveWorkoutRoutine(
        dateKey: String,
        routineTitle: String,
        focusArea: String,
        exercises: List<ExerciseItem>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workout_logs/$dateKey"
        return try {
            val uid = requireUserId()
            require(exercises.isNotEmpty()) { "Workout must include at least one exercise." }
            val docRef = db.collection("users").document(uid).collection("workout_logs").document(dateKey)
            docPath = docRef.path
            val existing = getDocumentOfflineSafe(docRef)
            val exerciseMaps = exercises.take(30).map { it.toMap() }
            if (existing == null || !existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "routineTitle" to routineTitle.take(120),
                    "focusArea" to focusArea.take(120),
                    "exercises" to exerciseMaps,
                    "completedExerciseIds" to emptyList<String>(),
                    "totalExercises" to exerciseMaps.size,
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                awaitWriteOrQueueOffline(docRef.set(payload))
            } else {
                awaitWriteOrQueueOffline(
                    docRef.update(
                        mapOf(
                            "routineTitle" to routineTitle.take(120),
                            "focusArea" to focusArea.take(120),
                            "exercises" to exerciseMaps,
                            "completedExerciseIds" to emptyList<String>(),
                            "totalExercises" to exerciseMaps.size,
                            "completed" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleExerciseCompletion(
        dateKey: String,
        exerciseId: String,
        currentCompletedIds: List<String>,
        totalExercises: Int,
        currentStreak: Int,
        lastWorkoutDate: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workout_logs/$dateKey"
        return try {
            val uid = requireUserId()
            val updatedIds = if (exerciseId in currentCompletedIds) {
                currentCompletedIds - exerciseId
            } else {
                (currentCompletedIds + exerciseId).distinct()
            }
            val isNowAllCompleted = updatedIds.size >= totalExercises && totalExercises > 0
            val workoutRef = db.collection("users").document(uid).collection("workout_logs").document(dateKey)
            docPath = workoutRef.path
            awaitWriteOrQueueOffline(
                workoutRef.update(
                    mapOf(
                        "completedExerciseIds" to updatedIds,
                        "completed" to isNowAllCompleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            if (isNowAllCompleted && lastWorkoutDate != dateKey) {
                val userRef = db.collection("users").document(uid)
                awaitWriteOrQueueOffline(
                    userRef.update(
                        mapOf(
                            "workoutStreak" to (currentStreak + 1),
                            "lastWorkoutDate" to dateKey,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Paid Sponsorships & Business Ads (1,500 ETB/mo) ---

    fun observeApprovedSponsorships(): Flow<List<Sponsorship>> = flow {
        requireUserId()
        val query = db.collection("sponsorships")
            .whereEqualTo("status", "approved")
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(Sponsorship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
        )
    }.catch { error ->
        logStreamErrorIfActive(
            uid = auth.currentUser?.uid.orEmpty(),
            error = error,
            operationType = OperationType.LIST,
            path = "sponsorships"
        )
        emit(emptyList())
    }

    suspend fun submitSponsorshipRequest(
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        receiptFileName: String?,
        receiptMimeType: String?,
        receiptSizeBytes: Long?,
        receiptPreviewBase64: String?
    ): Result<String> {
        var docPath = "sponsorships"
        return try {
            val uid = requireUserId()
            val normalizedUrl = EthioFitnessRules.normalizeHttpsWebsiteUrl(websiteUrl).orEmpty()
            val docRef = db.collection("sponsorships").document()
            docPath = docRef.path
            val payload = hashMapOf<String, Any?>(
                "ownerUserId" to uid,
                "businessName" to businessName.trim().take(100),
                "headline" to headline.trim().take(120),
                "description" to description.trim().take(600),
                "address" to address.trim().take(200),
                "contactPhone" to contactPhone.trim().take(30),
                "websiteUrl" to normalizedUrl,
                "paymentMethod" to "Telebirr",
                "telebirrAccount" to EthioFitnessRules.TELEBIRR_PHONE_NUMBER,
                "amountEtb" to EthioFitnessRules.SPONSORSHIP_PRICE_ETB,
                "receiptFileName" to receiptFileName?.take(160),
                "receiptMimeType" to receiptMimeType?.take(100),
                "receiptSizeBytes" to receiptSizeBytes?.coerceIn(0L, EthioFitnessRules.MAX_RECEIPT_SIZE_BYTES),
                "receiptPreviewBase64" to receiptPreviewBase64?.take(350_000),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminFetchAllSponsorships(): Result<List<Sponsorship>> {
        val docPath = "sponsorships"
        return try {
            requireUserId()
            val snap = db.collection("sponsorships").get().await()
            val list = snap.toObjects(Sponsorship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminCreateApprovedSponsorship(
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        amountEtb: Int = EthioFitnessRules.SPONSORSHIP_PRICE_ETB
    ): Result<String> {
        var docPath = "sponsorships"
        return try {
            val uid = requireUserId()
            val normalizedUrl = EthioFitnessRules.normalizeHttpsWebsiteUrl(websiteUrl).orEmpty()
            val docRef = db.collection("sponsorships").document()
            docPath = docRef.path
            val payload = hashMapOf<String, Any?>(
                "ownerUserId" to uid,
                "businessName" to businessName.trim().take(100),
                "headline" to headline.trim().take(120),
                "description" to description.trim().take(600),
                "address" to address.trim().take(200),
                "contactPhone" to contactPhone.trim().take(30),
                "websiteUrl" to normalizedUrl,
                "paymentMethod" to "Telebirr",
                "telebirrAccount" to EthioFitnessRules.TELEBIRR_PHONE_NUMBER,
                "amountEtb" to amountEtb.coerceIn(0, 1_000_000),
                "status" to "approved",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateSponsorshipStatus(
        sponsorId: String,
        newStatus: String
    ): Result<Unit> {
        val docPath = "sponsorships/$sponsorId"
        return try {
            requireUserId()
            require(newStatus in setOf("pending", "approved", "rejected"))
            db.collection("sponsorships").document(sponsorId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteSponsorship(sponsorId: String): Result<Unit> {
        val docPath = "sponsorships/$sponsorId"
        return try {
            requireUserId()
            db.collection("sponsorships").document(sponsorId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        uid: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
