package com.example.model

import androidx.annotation.Keep
import java.util.Date

/**
 * Pure-Kotlin timestamp value object replacing Firebase Timestamp.
 */
data class AppTimestamp(
    val seconds: Long = 0L,
    val nanoseconds: Int = 0
) {
    fun toDate(): Date = Date(seconds * 1000L + nanoseconds / 1_000_000L)

    companion object {
        fun now(): AppTimestamp = fromMillis(System.currentTimeMillis())

        fun fromMillis(millis: Long): AppTimestamp {
            val sec = millis / 1000L
            val nanos = ((millis % 1000L) * 1_000_000L).toInt()
            return AppTimestamp(sec, nanos)
        }
    }
}

enum class PlanTier(val wireValue: String, val label: String) {
    FREE("free", "Free"),
    ECONOMY("economy", "Economy"),
    PREMIUM("premium", "Premium");

    companion object {
        fun fromRaw(raw: String?): PlanTier = when (raw?.lowercase()?.trim()) {
            "economy" -> ECONOMY
            "premium" -> PREMIUM
            else -> FREE
        }
    }
}

enum class BillingCycle(val wireValue: String, val days: Int, val label: String) {
    MONTHLY("monthly", 30, "Monthly (30 Days)"),
    ANNUAL("annual", 365, "Annual (365 Days)");

    companion object {
        fun fromRaw(raw: String?): BillingCycle = when (raw?.lowercase()?.trim()) {
            "annual", "yearly" -> ANNUAL
            else -> MONTHLY
        }
    }
}

enum class MealBudgetTier(val wireValue: String, val label: String) {
    BUDGET("budget", "Ethiopian Budget"),
    STANDARD("standard", "Standard"),
    HIGH_PROTEIN("high_protein", "High-Protein");

    companion object {
        fun fromRaw(raw: String?): MealBudgetTier = when (raw?.lowercase()?.trim()) {
            "budget" -> BUDGET
            "high_protein" -> HIGH_PROTEIN
            else -> STANDARD
        }
    }
}

enum class SubscriptionStatus(val wireValue: String, val label: String) {
    FREE("free", "Free"),
    PENDING_VERIFICATION("pending_verification", "Pending"),
    ACTIVE("active", "Active"),
    EXPIRED("expired", "Expired");

    companion object {
        fun fromRaw(raw: String?): SubscriptionStatus = when (raw?.lowercase()?.trim()) {
            "pending_verification" -> PENDING_VERIFICATION
            "active" -> ACTIVE
            "expired" -> EXPIRED
            else -> FREE
        }
    }
}

data class EffectiveSubscriptionInfo(
    val planTier: PlanTier,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val status: SubscriptionStatus,
    val isPaidActive: Boolean,
    val canUseFoodScanner: Boolean,
    val canUseFullNutrientGramBreakdown: Boolean,
    val canUseUnlimitedScans: Boolean,
    val canUseGymWorkouts: Boolean,
    val canUseTrainerChatbot: Boolean,
    val canUseUnlimitedChatbot: Boolean,
    val canUseDailyMealPlanPrep: Boolean,
    val canUseVideoCourses: Boolean,
    val canUsePremiumInsights: Boolean,
    val scansUsedToday: Int,
    val dailyScanLimit: Int,
    val scansRemainingToday: Int,
    val chatUsedToday: Int = 0,
    val dailyChatLimit: Int = 0,
    val chatRemainingToday: Int = 0,
    val daysRemaining: Int,
    val isExpiredByDate: Boolean,
    val requestedPlanTier: PlanTier? = null,
    val requestedBillingCycle: BillingCycle? = null
)

@Keep
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val username: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val age: Int = 25,
    val gender: String = "Male",
    val weightKg: Double = 70.0,
    val heightCm: Double = 175.0,
    val fitnessGoal: String = "Weight Loss",
    val targetMuscleGroup: String? = null,
    val activityLevel: String = "Moderately Active",
    val medicalCondition: String? = null,
    val medications: String? = null,
    val mealBudgetTier: String? = "budget",
    val preferredLanguage: String = "en",
    val dailyCalorieGoal: Int = 2200,
    val onboardingCompleted: Boolean = false,
    val planTier: String = "free",
    val billingCycle: String? = "monthly",
    val subscriptionStatus: String = "free",
    val requestedPlanTier: String? = null,
    val requestedBillingCycle: String? = null,
    val subscriptionStartDate: AppTimestamp? = null,
    val subscriptionEndDate: AppTimestamp? = null,
    val lastVerificationRequestAt: AppTimestamp? = null,
    val dailyScanCount: Int = 0,
    val dailyScanDateKey: String? = null,
    val dailyChatCount: Int = 0,
    val dailyChatDateKey: String? = null,
    val waterGlassesToday: Int = 0,
    val waterDateKey: String? = null,
    val workoutStreak: Int = 0,
    val lastWorkoutDate: String? = null,
    val pendingOtpCode: String? = null,
    val pendingOtpPlanTier: String? = null,
    val pendingOtpBillingCycle: String? = null,
    val pendingOtpUsed: Boolean? = null,
    val pendingOtpCreatedAt: AppTimestamp? = null,
    val redeemedOtpCode: String? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class MealLog(
    val id: String = "",
    val userId: String = "",
    val foodName: String = "",
    val portionSize: String = "",
    val calories: Int = 0,
    val proteinGrams: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatsGrams: Double = 0.0,
    val fiberGrams: Double = 0.0,
    val sugarGrams: Double = 0.0,
    val sodiumMg: Double = 0.0,
    val micronutrients: String = "",
    val mineralsDetail: String = "",
    val vitaminsDetail: String = "",
    val healthScore: Int = 7,
    val dietaryAdvice: String = "",
    val dateKey: String = "",
    val mealType: String = "Lunch",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

data class FoodAnalysisResult(
    val foodName: String,
    val portionSize: String,
    val calories: Int,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatsGrams: Double,
    val fiberGrams: Double,
    val sugarGrams: Double = 0.0,
    val sodiumMg: Double = 0.0,
    val micronutrients: String,
    val mineralsDetail: String = "",
    val vitaminsDetail: String = "",
    val healthScore: Int,
    val dietaryAdvice: String
)

data class PlannedMealItem(
    val mealType: String,
    val dishName: String,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatsGrams: Int,
    val ingredientsByGram: List<String>,
    val preparationSteps: List<String>
)

data class GeneratedDailyMealPlan(
    val planTitle: String,
    val budgetLabel: String,
    val medicalGuidanceNote: String,
    val totalCalories: Int,
    val meals: List<PlannedMealItem>
)

data class ExerciseItem(
    val id: String = "",
    val name: String = "",
    val targetMuscle: String = "",
    val sets: Int = 3,
    val reps: String = "12 reps",
    val restSeconds: Int = 45
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "targetMuscle" to targetMuscle,
        "sets" to sets,
        "reps" to reps,
        "restSeconds" to restSeconds
    )
}

data class GeneratedWorkoutRoutine(
    val routineTitle: String,
    val focusArea: String,
    val exercises: List<ExerciseItem>
)

data class VideoWorkoutCourse(
    val id: String,
    val title: String,
    val goalCategory: String,
    val targetMuscle: String,
    val durationLabel: String,
    val is3DGuided: Boolean,
    val youtubeUrl: String,
    val description: String,
    val motionType: String,
    val channelName: String = "",
    val sectionCategory: String = goalCategory,
    val videoId: String = "",
    val isShort: Boolean = false
)

@Keep
data class WorkoutLog(
    val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val routineTitle: String = "",
    val focusArea: String = "",
    val exercises: List<Map<String, Any>> = emptyList(),
    val completedExerciseIds: List<String> = emptyList(),
    val totalExercises: Int = 0,
    val completed: Boolean = false,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    fun parsedExercises(): List<ExerciseItem> {
        return exercises.mapIndexed { index, map ->
            ExerciseItem(
                id = (map["id"] as? String).orEmpty().ifBlank { "ex_${index + 1}" },
                name = (map["name"] as? String).orEmpty().ifBlank { "Exercise ${index + 1}" },
                targetMuscle = (map["targetMuscle"] as? String).orEmpty().ifBlank { "Full Body" },
                sets = (map["sets"] as? Number)?.toInt() ?: 3,
                reps = (map["reps"] as? String).orEmpty().ifBlank { "12 reps" },
                restSeconds = (map["restSeconds"] as? Number)?.toInt() ?: 45
            )
        }
    }
}

@Keep
data class VerificationRequest(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val username: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val paymentMethod: String = "Telebirr",
    val telebirrAccount: String = "0923242922",
    val requestedPlanTier: String = "premium",
    val requestedBillingCycle: String? = "monthly",
    val amountEtb: Int? = 300,
    val receiptFileName: String? = null,
    val receiptMimeType: String? = null,
    val receiptSizeBytes: Long? = null,
    val receiptPreviewBase64: String? = null,
    val status: String = "pending_verification",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class Sponsorship(
    val id: String = "",
    val ownerUserId: String = "",
    val businessName: String = "",
    val headline: String = "",
    val description: String = "",
    val address: String = "",
    val contactPhone: String = "",
    val websiteUrl: String = "",
    val paymentMethod: String = "Telebirr",
    val telebirrAccount: String = "0923242922",
    val amountEtb: Int = 1500,
    val receiptFileName: String? = null,
    val receiptMimeType: String? = null,
    val receiptSizeBytes: Long? = null,
    val receiptPreviewBase64: String? = null,
    val status: String = "pending",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

data class TrainerChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

enum class ReminderCategory(val wireValue: String, val defaultTitle: String) {
    WATER("water", "Drink Water"),
    EXERCISE("exercise", "Time to Exercise"),
    MEAL_MEDS("meal_meds", "Meal / Medicine Reminder"),
    CUSTOM("custom", "Health Reminder");

    companion object {
        fun fromRaw(raw: String?): ReminderCategory =
            entries.firstOrNull { it.wireValue == raw } ?: CUSTOM
    }
}

data class EthioReminderAlarm(
    val id: Int,
    val category: ReminderCategory,
    val title: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
