package com.example.data

import android.content.Context
import com.example.core.AppLanguage
import com.example.core.EthioFitnessRules
import com.example.core.HeartRateReading
import com.example.core.SecurityEncryptionHelper
import com.example.model.AppTimestamp
import com.example.model.BillingCycle
import com.example.model.ExerciseItem
import com.example.model.MealLog
import com.example.model.PlanTier
import com.example.model.Sponsorship
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.example.model.WorkoutLog
import org.json.JSONArray
import org.json.JSONObject

data class AdminUserActivitySummary(
    val mealCount: Int,
    val workoutCount: Int,
    val completedWorkouts: Int,
    val latestMealName: String?,
    val latestWorkoutTitle: String?
)

/**
 * Encrypted on-device local persistence backed by AES-256-GCM (AndroidKeyStore + fallback key).
 * Automatically migrates legacy plaintext entries on first read off the main thread.
 */
object LocalFitnessStore {
    private const val PREFS_NAME = "ethiofitness_local_store"
    private const val KEY_PROFILE = "profile_json"
    private const val KEY_MEALS = "meals_json"
    private const val KEY_WORKOUTS = "workouts_json"
    private const val KEY_REQUESTS = "verification_requests_json"
    private const val KEY_SPONSORS = "sponsorships_json"
    private const val KEY_HEART_RATES = "heart_rates_json"

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun readVaultJson(context: Context, key: String): String? {
        val encKey = "enc_store_$key"
        val encrypted = SecurityEncryptionHelper.readEncryptedString(context, encKey)
        if (!encrypted.isNullOrBlank()) return encrypted
        // Transparent one-time migration from legacy plaintext SharedPreferences
        val legacy = prefs(context).getString(key, null)
        if (!legacy.isNullOrBlank()) {
            SecurityEncryptionHelper.saveEncryptedString(context, encKey, legacy)
            prefs(context).edit().remove(key).apply()
            return legacy
        }
        return null
    }

    private fun writeVaultJson(context: Context, key: String, json: String) {
        SecurityEncryptionHelper.saveEncryptedString(context, "enc_store_$key", json)
        prefs(context).edit().remove(key).apply()
    }

    fun loadProfile(context: Context, fallbackLang: AppLanguage, useEncryptedVault: Boolean = true): UserProfile {
        return try {
            val raw = if (useEncryptedVault) {
                readVaultJson(context, KEY_PROFILE)
            } else {
                prefs(context).getString(KEY_PROFILE, null)
            }
            val today = EthioFitnessRules.todayDateKey()
            if (raw.isNullOrBlank()) {
                return defaultProfile(fallbackLang, today)
            }
            val o = JSONObject(raw)
            val storedWaterDate = o.optString("waterDateKey", today)
            val water = if (storedWaterDate == today) o.optInt("waterGlassesToday", 0) else 0
            UserProfile(
                id = o.optString("id", "local_user"),
                userId = o.optString("userId", "local_user"),
                fullName = o.optString("fullName", "Athlete").ifBlank { "Athlete" },
                username = o.optString("username", "ethio_athlete"),
                phoneNumber = o.optString("phoneNumber", ""),
                email = o.optString("email", ""),
                age = o.optInt("age", 25).coerceIn(13, 100),
                gender = o.optString("gender", "Male").ifBlank { "Male" },
                weightKg = o.optDouble("weightKg", 70.0).coerceIn(25.0, 350.0),
                heightCm = o.optDouble("heightCm", 175.0).coerceIn(100.0, 250.0),
                fitnessGoal = o.optString("fitnessGoal", "Weight Loss").ifBlank { "Weight Loss" },
                targetMuscleGroup = o.optString("targetMuscleGroup").takeIf { it.isNotBlank() },
                activityLevel = o.optString("activityLevel", "Moderately Active").ifBlank { "Moderately Active" },
                medicalCondition = o.optString("medicalCondition").takeIf { it.isNotBlank() },
                medications = o.optString("medications").takeIf { it.isNotBlank() },
                mealBudgetTier = o.optString("mealBudgetTier", "budget").ifBlank { "budget" },
                preferredLanguage = o.optString("preferredLanguage", fallbackLang.code).ifBlank { fallbackLang.code },
                dailyCalorieGoal = o.optInt("dailyCalorieGoal", 2200).coerceIn(1200, 5000),
                onboardingCompleted = true,
                planTier = o.optString("planTier", PlanTier.FREE.wireValue),
                billingCycle = o.optString("billingCycle", BillingCycle.MONTHLY.wireValue),
                subscriptionStatus = o.optString("subscriptionStatus", "free"),
                requestedPlanTier = o.optString("requestedPlanTier").takeIf { it.isNotBlank() },
                requestedBillingCycle = o.optString("requestedBillingCycle").takeIf { it.isNotBlank() },
                subscriptionStartDate = o.optLong("subStartMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis),
                subscriptionEndDate = o.optLong("subEndMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis),
                lastVerificationRequestAt = o.optLong("lastReqMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis),
                dailyScanCount = o.optInt("dailyScanCount", 0),
                dailyScanDateKey = o.optString("dailyScanDateKey").takeIf { it.isNotBlank() },
                dailyChatCount = o.optInt("dailyChatCount", 0),
                dailyChatDateKey = o.optString("dailyChatDateKey").takeIf { it.isNotBlank() },
                waterGlassesToday = water,
                waterDateKey = today,
                workoutStreak = o.optInt("workoutStreak", 0),
                lastWorkoutDate = o.optString("lastWorkoutDate").takeIf { it.isNotBlank() },
                pendingOtpCode = o.optString("pendingOtpCode").takeIf { it.isNotBlank() },
                pendingOtpPlanTier = o.optString("pendingOtpPlanTier").takeIf { it.isNotBlank() },
                pendingOtpBillingCycle = o.optString("pendingOtpBillingCycle").takeIf { it.isNotBlank() },
                pendingOtpUsed = if (o.has("pendingOtpUsed")) o.optBoolean("pendingOtpUsed") else null,
                redeemedOtpCode = o.optString("redeemedOtpCode").takeIf { it.isNotBlank() }
            )
        } catch (_: Throwable) {
            defaultProfile(fallbackLang, EthioFitnessRules.todayDateKey())
        }
    }

    private fun defaultProfile(lang: AppLanguage, today: String) = UserProfile(
        id = "local_user",
        userId = "local_user",
        fullName = "Athlete",
        username = "ethio_athlete",
        preferredLanguage = lang.code,
        onboardingCompleted = true,
        planTier = PlanTier.FREE.wireValue,
        subscriptionStatus = "free",
        waterDateKey = today
    )

    fun saveProfile(context: Context, p: UserProfile) {
        try {
            val o = JSONObject().apply {
                put("id", p.id)
                put("userId", p.userId)
                put("fullName", p.fullName)
                put("username", p.username)
                put("phoneNumber", p.phoneNumber)
                put("email", p.email)
                put("age", p.age)
                put("gender", p.gender)
                put("weightKg", p.weightKg)
                put("heightCm", p.heightCm)
                put("fitnessGoal", p.fitnessGoal)
                put("targetMuscleGroup", p.targetMuscleGroup.orEmpty())
                put("activityLevel", p.activityLevel)
                put("medicalCondition", p.medicalCondition.orEmpty())
                put("medications", p.medications.orEmpty())
                put("mealBudgetTier", p.mealBudgetTier ?: "budget")
                put("preferredLanguage", p.preferredLanguage)
                put("dailyCalorieGoal", p.dailyCalorieGoal)
                put("planTier", p.planTier)
                put("billingCycle", p.billingCycle ?: "monthly")
                put("subscriptionStatus", p.subscriptionStatus)
                put("requestedPlanTier", p.requestedPlanTier.orEmpty())
                put("requestedBillingCycle", p.requestedBillingCycle.orEmpty())
                put("subStartMs", p.subscriptionStartDate?.toDate()?.time ?: 0L)
                put("subEndMs", p.subscriptionEndDate?.toDate()?.time ?: 0L)
                put("lastReqMs", p.lastVerificationRequestAt?.toDate()?.time ?: 0L)
                put("dailyScanCount", p.dailyScanCount)
                put("dailyScanDateKey", p.dailyScanDateKey.orEmpty())
                put("dailyChatCount", p.dailyChatCount)
                put("dailyChatDateKey", p.dailyChatDateKey.orEmpty())
                put("waterGlassesToday", p.waterGlassesToday)
                put("waterDateKey", p.waterDateKey ?: EthioFitnessRules.todayDateKey())
                put("workoutStreak", p.workoutStreak)
                put("lastWorkoutDate", p.lastWorkoutDate.orEmpty())
                put("pendingOtpCode", p.pendingOtpCode.orEmpty())
                put("pendingOtpPlanTier", p.pendingOtpPlanTier.orEmpty())
                put("pendingOtpBillingCycle", p.pendingOtpBillingCycle.orEmpty())
                if (p.pendingOtpUsed != null) put("pendingOtpUsed", p.pendingOtpUsed)
                put("redeemedOtpCode", p.redeemedOtpCode.orEmpty())
            }
            writeVaultJson(context, KEY_PROFILE, o.toString())
        } catch (_: Throwable) {
        }
    }

    fun loadMeals(context: Context): List<MealLog> {
        return try {
            val raw = readVaultJson(context, KEY_MEALS) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MealLog(
                    id = o.optString("id", "meal_$i"),
                    userId = "local_user",
                    foodName = o.optString("foodName", "Meal"),
                    portionSize = o.optString("portionSize", "1 serving"),
                    calories = o.optInt("calories", 0),
                    proteinGrams = o.optDouble("proteinGrams", 0.0),
                    carbsGrams = o.optDouble("carbsGrams", 0.0),
                    fatsGrams = o.optDouble("fatsGrams", 0.0),
                    fiberGrams = o.optDouble("fiberGrams", 0.0),
                    sugarGrams = o.optDouble("sugarGrams", 0.0),
                    sodiumMg = o.optDouble("sodiumMg", 0.0),
                    micronutrients = o.optString("micronutrients", ""),
                    mineralsDetail = o.optString("mineralsDetail", ""),
                    vitaminsDetail = o.optString("vitaminsDetail", ""),
                    healthScore = o.optInt("healthScore", 7),
                    dietaryAdvice = o.optString("dietaryAdvice", ""),
                    dateKey = o.optString("dateKey", EthioFitnessRules.todayDateKey()),
                    mealType = o.optString("mealType", "Lunch"),
                    createdAt = o.optLong("createdMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis)
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveMeals(context: Context, meals: List<MealLog>) {
        try {
            val arr = JSONArray()
            meals.take(200).forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("foodName", m.foodName)
                        put("portionSize", m.portionSize)
                        put("calories", m.calories)
                        put("proteinGrams", m.proteinGrams)
                        put("carbsGrams", m.carbsGrams)
                        put("fatsGrams", m.fatsGrams)
                        put("fiberGrams", m.fiberGrams)
                        put("sugarGrams", m.sugarGrams)
                        put("sodiumMg", m.sodiumMg)
                        put("micronutrients", m.micronutrients)
                        put("mineralsDetail", m.mineralsDetail)
                        put("vitaminsDetail", m.vitaminsDetail)
                        put("healthScore", m.healthScore)
                        put("dietaryAdvice", m.dietaryAdvice)
                        put("dateKey", m.dateKey)
                        put("mealType", m.mealType)
                        put("createdMs", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            writeVaultJson(context, KEY_MEALS, arr.toString())
        } catch (_: Throwable) {
        }
    }

    fun loadWorkouts(context: Context): List<WorkoutLog> {
        return try {
            val raw = readVaultJson(context, KEY_WORKOUTS) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val exArr = o.optJSONArray("exercises") ?: JSONArray()
                val exList = (0 until exArr.length()).map { j ->
                    val eo = exArr.getJSONObject(j)
                    ExerciseItem(
                        id = eo.optString("id", "ex_${j + 1}"),
                        name = eo.optString("name", "Exercise"),
                        targetMuscle = eo.optString("targetMuscle", "Full Body"),
                        sets = eo.optInt("sets", 3),
                        reps = eo.optString("reps", "12 reps"),
                        restSeconds = eo.optInt("restSeconds", 45)
                    ).toMap()
                }
                val doneArr = o.optJSONArray("completedExerciseIds") ?: JSONArray()
                val doneIds = (0 until doneArr.length()).map { doneArr.getString(it) }
                WorkoutLog(
                    id = o.optString("id", "w_$i"),
                    userId = "local_user",
                    dateKey = o.optString("dateKey", EthioFitnessRules.todayDateKey()),
                    routineTitle = o.optString("routineTitle", "Daily Workout"),
                    focusArea = o.optString("focusArea", "Full Body"),
                    exercises = exList,
                    completedExerciseIds = doneIds,
                    totalExercises = o.optInt("totalExercises", exList.size),
                    completed = o.optBoolean("completed", false),
                    createdAt = o.optLong("createdMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis)
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveWorkouts(context: Context, workouts: List<WorkoutLog>) {
        try {
            val arr = JSONArray()
            workouts.take(90).forEach { w ->
                val exArr = JSONArray()
                w.exercises.forEach { map ->
                    exArr.put(
                        JSONObject().apply {
                            put("id", map["id"] ?: "")
                            put("name", map["name"] ?: "")
                            put("targetMuscle", map["targetMuscle"] ?: "")
                            put("sets", (map["sets"] as? Number)?.toInt() ?: 3)
                            put("reps", map["reps"] ?: "12 reps")
                            put("restSeconds", (map["restSeconds"] as? Number)?.toInt() ?: 45)
                        }
                    )
                }
                val doneArr = JSONArray()
                w.completedExerciseIds.forEach { doneArr.put(it) }
                arr.put(
                    JSONObject().apply {
                        put("id", w.id)
                        put("dateKey", w.dateKey)
                        put("routineTitle", w.routineTitle)
                        put("focusArea", w.focusArea)
                        put("exercises", exArr)
                        put("completedExerciseIds", doneArr)
                        put("totalExercises", w.totalExercises)
                        put("completed", w.completed)
                        put("createdMs", w.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            writeVaultJson(context, KEY_WORKOUTS, arr.toString())
        } catch (_: Throwable) {
        }
    }

    fun loadRequests(context: Context): List<VerificationRequest> {
        return try {
            val raw = readVaultJson(context, KEY_REQUESTS) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                VerificationRequest(
                    id = o.optString("id", "req_$i"),
                    userId = o.optString("userId", "local_user"),
                    fullName = o.optString("fullName", "Athlete"),
                    username = o.optString("username", ""),
                    email = o.optString("email", ""),
                    phoneNumber = o.optString("phoneNumber", ""),
                    requestedPlanTier = o.optString("requestedPlanTier", "premium"),
                    requestedBillingCycle = o.optString("requestedBillingCycle", "monthly"),
                    amountEtb = o.optInt("amountEtb", 300),
                    receiptFileName = o.optString("receiptFileName").takeIf { it.isNotBlank() },
                    receiptMimeType = o.optString("receiptMimeType").takeIf { it.isNotBlank() },
                    receiptSizeBytes = o.optLong("receiptSizeBytes", 0L).takeIf { it > 0L },
                    receiptPreviewBase64 = o.optString("receiptPreviewBase64").takeIf { it.isNotBlank() },
                    status = o.optString("status", "pending_verification"),
                    createdAt = o.optLong("createdMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis),
                    updatedAt = o.optLong("updatedMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis)
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveRequests(context: Context, list: List<VerificationRequest>) {
        try {
            val arr = JSONArray()
            list.take(40).forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("userId", r.userId)
                        put("fullName", r.fullName)
                        put("username", r.username)
                        put("email", r.email)
                        put("phoneNumber", r.phoneNumber)
                        put("requestedPlanTier", r.requestedPlanTier)
                        put("requestedBillingCycle", r.requestedBillingCycle ?: "monthly")
                        put("amountEtb", r.amountEtb ?: 300)
                        put("receiptFileName", r.receiptFileName.orEmpty())
                        put("receiptMimeType", r.receiptMimeType.orEmpty())
                        put("receiptSizeBytes", r.receiptSizeBytes ?: 0L)
                        put("receiptPreviewBase64", r.receiptPreviewBase64.orEmpty())
                        put("status", r.status)
                        put("createdMs", r.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedMs", r.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            writeVaultJson(context, KEY_REQUESTS, arr.toString())
        } catch (_: Throwable) {
        }
    }

    fun loadSponsors(context: Context): List<Sponsorship> {
        return try {
            val raw = readVaultJson(context, KEY_SPONSORS) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Sponsorship(
                    id = o.optString("id", "sp_$i"),
                    ownerUserId = o.optString("ownerUserId", "local_user"),
                    businessName = o.optString("businessName", ""),
                    headline = o.optString("headline", ""),
                    description = o.optString("description", ""),
                    address = o.optString("address", ""),
                    contactPhone = o.optString("contactPhone", ""),
                    websiteUrl = o.optString("websiteUrl", ""),
                    amountEtb = o.optInt("amountEtb", EthioFitnessRules.SPONSORSHIP_PRICE_ETB),
                    receiptFileName = o.optString("receiptFileName").takeIf { it.isNotBlank() },
                    receiptMimeType = o.optString("receiptMimeType").takeIf { it.isNotBlank() },
                    receiptSizeBytes = o.optLong("receiptSizeBytes", 0L).takeIf { it > 0L },
                    receiptPreviewBase64 = o.optString("receiptPreviewBase64").takeIf { it.isNotBlank() },
                    status = o.optString("status", "pending"),
                    createdAt = o.optLong("createdMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis),
                    updatedAt = o.optLong("updatedMs", 0L).takeIf { it > 0L }?.let(AppTimestamp::fromMillis)
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveSponsors(context: Context, list: List<Sponsorship>) {
        try {
            val arr = JSONArray()
            list.take(50).forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("ownerUserId", s.ownerUserId)
                        put("businessName", s.businessName)
                        put("headline", s.headline)
                        put("description", s.description)
                        put("address", s.address)
                        put("contactPhone", s.contactPhone)
                        put("websiteUrl", s.websiteUrl)
                        put("amountEtb", s.amountEtb)
                        put("receiptFileName", s.receiptFileName.orEmpty())
                        put("receiptMimeType", s.receiptMimeType.orEmpty())
                        put("receiptSizeBytes", s.receiptSizeBytes ?: 0L)
                        put("receiptPreviewBase64", s.receiptPreviewBase64.orEmpty())
                        put("status", s.status)
                        put("createdMs", s.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedMs", s.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            writeVaultJson(context, KEY_SPONSORS, arr.toString())
        } catch (_: Throwable) {
        }
    }

    fun loadHeartRateHistory(context: Context): List<HeartRateReading> {
        return try {
            val raw = readVaultJson(context, KEY_HEART_RATES) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HeartRateReading(
                    bpm = o.optInt("bpm", 72),
                    deviceName = o.optString("device", "Smartwatch"),
                    timestampMillis = o.optLong("ts", System.currentTimeMillis())
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveHeartRateHistory(context: Context, list: List<HeartRateReading>) {
        try {
            val arr = JSONArray()
            list.take(120).forEach { hr ->
                arr.put(
                    JSONObject().apply {
                        put("bpm", hr.bpm)
                        put("device", hr.deviceName)
                        put("ts", hr.timestampMillis)
                    }
                )
            }
            writeVaultJson(context, KEY_HEART_RATES, arr.toString())
        } catch (_: Throwable) {
        }
    }
}
