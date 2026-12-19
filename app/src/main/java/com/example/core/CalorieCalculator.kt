package com.example.core

import com.example.model.BillingCycle
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object EthioFitnessRules {
    const val SUPER_ADMIN_EMAIL = "danitem077@gmail.com"
    const val TELEBIRR_ACCOUNT_NAME = "Meseret Alem"
    const val TELEBIRR_PHONE_NUMBER = "0923242922"
    const val TELEGRAM_VERIFY_HANDLE = "@Ethiofitnesset"
    const val TELEGRAM_VERIFY_URL = "https://t.me/Ethiofitnesset"

    const val PREMIUM_DAYS = 30
    const val ANNUAL_DAYS = 365

    const val ECONOMY_MONTHLY_ETB = 100
    const val ECONOMY_ANNUAL_ETB = 1000
    const val ECONOMY_ANNUAL_SAVE_ETB = 200
    const val PREMIUM_MONTHLY_ETB = 300
    const val PREMIUM_ANNUAL_ETB = 3200
    const val PREMIUM_ANNUAL_SAVE_ETB = 400

    const val ECONOMY_DAILY_SCAN_LIMIT = 5
    const val ECONOMY_DAILY_CHAT_LIMIT = 5

    const val MAX_RECEIPT_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
    const val SPONSORSHIP_PRICE_ETB = 1500
    const val RENEWAL_WARNING_DAYS = 10
    const val RENEWAL_URGENT_DAYS = 5

    /**
     * Strictly normalizes and validates external business website URLs.
     * Allows only HTTPS URLs with a valid host containing a dot; rejects javascript:, file:, data:, etc.
     */
    fun normalizeHttpsWebsiteUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("javascript:") ||
            lower.startsWith("file:") ||
            lower.startsWith("data:") ||
            lower.startsWith("content:") ||
            lower.startsWith("intent:")
        ) {
            return null
        }
        val candidate = when {
            lower.startsWith("https://") -> trimmed
            lower.startsWith("http://") -> "https://" + trimmed.substring(7)
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }
        if (candidate.length > 300 || candidate.contains(" ")) return null
        val hostPart = candidate.removePrefix("https://").removePrefix("HTTPS://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
        if (hostPart.isBlank() || !hostPart.contains('.') || hostPart.startsWith(".") || hostPart.endsWith(".")) {
            return null
        }
        return candidate
    }

    val GOAL_OPTIONS = listOf(
        "Weight Loss",
        "Muscle Gain",
        "Gain Height",
        "Maintain Weight",
        "Endurance"
    )

    val TARGET_MUSCLE_OPTIONS = listOf(
        "Abs",
        "Biceps",
        "Arm",
        "Leg",
        "Chest",
        "Back",
        "Shoulders",
        "Full Body"
    )

    val MEDICAL_CONDITION_PRESETS = listOf(
        "None",
        "High Blood Pressure",
        "Diabetes",
        "Gastritis / Ulcer",
        "High Cholesterol",
        "Asthma",
        "Joint / Back Pain"
    )

    private val ethiopianPhoneRegex = Regex("^(\\+251[79][0-9]{8}|0[79][0-9]{8})$")
    private val usernameRegex = Regex("^[a-z0-9_]{3,24}$")

    fun normalizeUsername(raw: String): String {
        return raw.trim().removePrefix("@").lowercase(Locale.US)
    }

    fun isValidUsername(raw: String): Boolean {
        return usernameRegex.matches(normalizeUsername(raw))
    }

    fun suggestUsername(email: String, fullName: String): String {
        val seed = email.substringBefore("@").ifBlank { fullName }
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_]"), "_")
            .trim('_')
            .replace(Regex("_+"), "_")
        val safe = seed.ifBlank { "ethiofit" }.take(24)
        return if (safe.length < 3) "${safe}_fit".take(24) else safe
    }

    fun priceEtbFor(tier: PlanTier, cycle: BillingCycle): Int = when (tier) {
        PlanTier.ECONOMY -> if (cycle == BillingCycle.ANNUAL) ECONOMY_ANNUAL_ETB else ECONOMY_MONTHLY_ETB
        PlanTier.PREMIUM -> if (cycle == BillingCycle.ANNUAL) PREMIUM_ANNUAL_ETB else PREMIUM_MONTHLY_ETB
        PlanTier.FREE -> 0
    }

    fun savingsEtbFor(tier: PlanTier, cycle: BillingCycle): Int = when {
        tier == PlanTier.ECONOMY && cycle == BillingCycle.ANNUAL -> ECONOMY_ANNUAL_SAVE_ETB
        tier == PlanTier.PREMIUM && cycle == BillingCycle.ANNUAL -> PREMIUM_ANNUAL_SAVE_ETB
        else -> 0
    }

    fun normalizePhoneNumber(raw: String): String {
        val stripped = raw.replace(" ", "").replace("-", "").trim()
        return if (stripped.startsWith("251") && !stripped.startsWith("+")) {
            "+$stripped"
        } else {
            stripped
        }
    }

    fun isValidEthiopianPhone(raw: String): Boolean {
        return ethiopianPhoneRegex.matches(normalizePhoneNumber(raw))
    }

    fun calculateDailyCalorieGoal(
        age: Int,
        gender: String,
        weightKg: Double,
        heightCm: Double,
        activityLevel: String,
        fitnessGoal: String
    ): Int {
        // Mifflin-St Jeor equation
        val genderOffset = when (gender) {
            "Male" -> 5.0
            "Female" -> -161.0
            else -> -78.0
        }
        val bmr = (10.0 * weightKg) + (6.25 * heightCm) - (5.0 * age) + genderOffset
        val multiplier = when (activityLevel) {
            "Sedentary" -> 1.2
            "Lightly Active" -> 1.375
            "Moderately Active", "Moderate" -> 1.55
            "Very Active", "Active" -> 1.725
            else -> 1.45
        }
        val tdee = bmr * multiplier
        val adjusted = when (fitnessGoal) {
            "Weight Loss" -> tdee - 450.0
            "Muscle Gain" -> tdee + 320.0
            "Gain Height" -> tdee + 180.0
            "Endurance" -> tdee + 220.0
            else -> tdee // Maintain Weight / Maintenance
        }
        return adjusted.roundToInt().coerceIn(1200, 5000)
    }

    fun todayDateKey(now: Date = Date()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(now)
    }

    fun daysAgoDateKey(days: Int, now: Date = Date()): String {
        val cal = Calendar.getInstance().apply {
            time = now
            add(Calendar.DAY_OF_YEAR, -days)
        }
        return todayDateKey(cal.time)
    }

    fun needsAutoExpirationLock(profile: UserProfile?, now: Date = Date()): Boolean {
        if (profile == null) return false
        val rawStatus = SubscriptionStatus.fromRaw(profile.subscriptionStatus)
        val endDate = profile.subscriptionEndDate?.toDate() ?: return false
        return rawStatus == SubscriptionStatus.ACTIVE && now.after(endDate)
    }

    fun resolveEffectiveSubscription(
        profile: UserProfile?,
        verificationRequest: VerificationRequest?,
        now: Date = Date()
    ): EffectiveSubscriptionInfo {
        if (profile == null) {
            return EffectiveSubscriptionInfo(
                planTier = PlanTier.FREE,
                billingCycle = BillingCycle.MONTHLY,
                status = SubscriptionStatus.FREE,
                isPaidActive = false,
                canUseFoodScanner = false,
                canUseFullNutrientGramBreakdown = false,
                canUseUnlimitedScans = false,
                canUseGymWorkouts = false,
                canUseTrainerChatbot = false,
                canUseUnlimitedChatbot = false,
                canUseDailyMealPlanPrep = false,
                canUseVideoCourses = false,
                canUsePremiumInsights = false,
                scansUsedToday = 0,
                dailyScanLimit = 0,
                scansRemainingToday = 0,
                chatUsedToday = 0,
                dailyChatLimit = 0,
                chatRemainingToday = 0,
                daysRemaining = 0,
                isExpiredByDate = false,
                requestedPlanTier = null,
                requestedBillingCycle = null
            )
        }

        val today = todayDateKey(now)
        val scansUsed = if (profile.dailyScanDateKey == today) profile.dailyScanCount.coerceAtLeast(0) else 0
        val chatsUsed = if (profile.dailyChatDateKey == today) profile.dailyChatCount.coerceAtLeast(0) else 0
        val rawStatus = SubscriptionStatus.fromRaw(profile.subscriptionStatus)
        val resolvedCycle = BillingCycle.fromRaw(profile.billingCycle)
        val endDate = profile.subscriptionEndDate?.toDate()
        val reqTier = (profile.requestedPlanTier ?: verificationRequest?.requestedPlanTier)?.let {
            PlanTier.fromRaw(it)
        }?.takeIf { it == PlanTier.ECONOMY || it == PlanTier.PREMIUM }
        val reqCycle = (profile.requestedBillingCycle ?: verificationRequest?.requestedBillingCycle)?.let {
            BillingCycle.fromRaw(it)
        }

        if (rawStatus == SubscriptionStatus.ACTIVE) {
            if (endDate != null && now.after(endDate)) {
                return EffectiveSubscriptionInfo(
                    planTier = PlanTier.FREE,
                    billingCycle = resolvedCycle,
                    status = SubscriptionStatus.EXPIRED,
                    isPaidActive = false,
                    canUseFoodScanner = false,
                    canUseFullNutrientGramBreakdown = false,
                    canUseUnlimitedScans = false,
                    canUseGymWorkouts = false,
                    canUseTrainerChatbot = false,
                    canUseUnlimitedChatbot = false,
                    canUseDailyMealPlanPrep = false,
                    canUseVideoCourses = false,
                    canUsePremiumInsights = false,
                    scansUsedToday = scansUsed,
                    dailyScanLimit = 0,
                    scansRemainingToday = 0,
                    chatUsedToday = chatsUsed,
                    dailyChatLimit = 0,
                    chatRemainingToday = 0,
                    daysRemaining = 0,
                    isExpiredByDate = true,
                    requestedPlanTier = reqTier,
                    requestedBillingCycle = reqCycle
                )
            }

            // Active paid subscription: resolve Economy vs Premium
            val resolvedTier = when (PlanTier.fromRaw(profile.planTier)) {
                PlanTier.ECONOMY -> PlanTier.ECONOMY
                PlanTier.PREMIUM -> PlanTier.PREMIUM
                PlanTier.FREE -> if (profile.planTier.isBlank()) PlanTier.PREMIUM else PlanTier.ECONOMY
            }
            val diffMillis = if (endDate != null) (endDate.time - now.time).coerceAtLeast(0L) else 0L
            val defaultDays = resolvedCycle.days
            val days = if (endDate == null) defaultDays else TimeUnit.MILLISECONDS.toDays(diffMillis).toInt().coerceAtLeast(1)

            val isPremium = resolvedTier == PlanTier.PREMIUM
            val scanLimit = if (isPremium) Int.MAX_VALUE else ECONOMY_DAILY_SCAN_LIMIT
            val scansRemaining = if (isPremium) Int.MAX_VALUE else (ECONOMY_DAILY_SCAN_LIMIT - scansUsed).coerceAtLeast(0)
            val chatLimit = if (isPremium) Int.MAX_VALUE else ECONOMY_DAILY_CHAT_LIMIT
            val chatRemaining = if (isPremium) Int.MAX_VALUE else (ECONOMY_DAILY_CHAT_LIMIT - chatsUsed).coerceAtLeast(0)

            return EffectiveSubscriptionInfo(
                planTier = resolvedTier,
                billingCycle = resolvedCycle,
                status = SubscriptionStatus.ACTIVE,
                isPaidActive = true,
                // Both Economy and Premium include AI Food Camera Scanner + Feature 2.1 full nutrient/mineral gram breakdown + Trainer Chatbot (Economy limited)
                canUseFoodScanner = true,
                canUseFullNutrientGramBreakdown = true,
                canUseUnlimitedScans = isPremium,
                canUseGymWorkouts = isPremium,
                canUseTrainerChatbot = true,
                canUseUnlimitedChatbot = isPremium,
                canUseDailyMealPlanPrep = isPremium,
                canUseVideoCourses = isPremium,
                canUsePremiumInsights = isPremium,
                scansUsedToday = scansUsed,
                dailyScanLimit = scanLimit,
                scansRemainingToday = scansRemaining,
                chatUsedToday = chatsUsed,
                dailyChatLimit = chatLimit,
                chatRemainingToday = chatRemaining,
                daysRemaining = days,
                isExpiredByDate = false,
                requestedPlanTier = reqTier,
                requestedBillingCycle = reqCycle
            )
        }

        val effectiveStatus = when {
            rawStatus == SubscriptionStatus.EXPIRED &&
                verificationRequest?.status != SubscriptionStatus.PENDING_VERIFICATION.wireValue -> SubscriptionStatus.EXPIRED
            rawStatus == SubscriptionStatus.PENDING_VERIFICATION ||
                verificationRequest?.status == SubscriptionStatus.PENDING_VERIFICATION.wireValue -> SubscriptionStatus.PENDING_VERIFICATION
            else -> SubscriptionStatus.FREE
        }

        return EffectiveSubscriptionInfo(
            planTier = PlanTier.FREE,
            billingCycle = resolvedCycle,
            status = effectiveStatus,
            isPaidActive = false,
            canUseFoodScanner = false,
            canUseFullNutrientGramBreakdown = false,
            canUseUnlimitedScans = false,
            canUseGymWorkouts = false,
            canUseTrainerChatbot = false,
            canUseUnlimitedChatbot = false,
            canUseDailyMealPlanPrep = false,
            canUseVideoCourses = false,
            canUsePremiumInsights = false,
            scansUsedToday = scansUsed,
            dailyScanLimit = 0,
            scansRemainingToday = 0,
            chatUsedToday = chatsUsed,
            dailyChatLimit = 0,
            chatRemainingToday = 0,
            daysRemaining = 0,
            isExpiredByDate = effectiveStatus == SubscriptionStatus.EXPIRED,
            requestedPlanTier = reqTier,
            requestedBillingCycle = reqCycle
        )
    }
}
