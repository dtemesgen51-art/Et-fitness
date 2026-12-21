package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.example.core.ApiTokenManager
import com.example.core.AppLanguage
import com.example.core.CustomAiProvider
import com.example.model.ExerciseItem
import com.example.model.FoodAnalysisResult
import com.example.model.GeneratedDailyMealPlan
import com.example.model.GeneratedWorkoutRoutine
import com.example.model.MealBudgetTier
import com.example.model.PlannedMealItem
import com.example.model.TrainerChatMessage
import com.example.model.UserProfile
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "EthioNutritionAI"

/**
 * Pure HTTPS REST AI service supporting user-configured Gemini, OpenAI (ChatGPT),
 * and Anthropic (Claude) API keys. Zero Firebase dependencies.
 */
class GeminiFoodAndWorkoutService(
    private val context: Context? = null
) {

    private fun languageInstruction(language: AppLanguage): String = when (language) {
        AppLanguage.EN -> "Respond in clear English."
        AppLanguage.AM -> "Respond in natural Amharic (አማርኛ) while keeping nutrition units (kcal, g, mg) clear."
        AppLanguage.OM -> "Respond in natural Afaan Oromoo while keeping nutrition units (kcal, g, mg) clear."
    }

    private fun medicalContextString(profile: UserProfile): String {
        val cond = profile.medicalCondition?.trim().orEmpty()
        val meds = profile.medications?.trim().orEmpty()
        return if (cond.isBlank() && meds.isBlank()) {
            "None reported"
        } else {
            "Medical condition: ${cond.ifBlank { "None" }}; Medications: ${meds.ifBlank { "None" }}"
        }
    }

    private fun requireConfiguredKey(): Triple<CustomAiProvider, String, String> {
        val appCtx = context?.applicationContext
            ?: throw IllegalStateException("App context unavailable.")
        val savedKey = ApiTokenManager.getCustomApiKey(appCtx)
        if (savedKey.isNullOrBlank()) {
            throw IllegalStateException(
                "Add your Gemini, ChatGPT, or Claude API key in Profile -> AI API Key to enable AI features."
            )
        }
        val provider = ApiTokenManager.getActiveProvider(appCtx)
        val model = ApiTokenManager.getPreferredModel(appCtx).ifBlank { provider.defaultModel }
        Log.i(TAG, "Calling ${provider.displayName} REST API ($model).")
        return Triple(provider, savedKey, model)
    }

    suspend fun analyzeMealImage(
        bitmap: Bitmap,
        profile: UserProfile,
        language: AppLanguage,
        dishHint: String = ""
    ): FoodAnalysisResult {
        val (provider, apiKey, model) = requireConfiguredKey()
        val scaledBitmap = scaleBitmapForVision(bitmap)
        val hintLine = if (dishHint.isNotBlank()) {
            "\n- User Dish Hint: $dishHint (verify visually against the photograph before estimating portions)"
        } else {
            ""
        }
        val promptText = """
            Analyze this meal photograph as an expert sports nutritionist specializing in Ethiopian cuisine (Injera, Shiro Wat, Misir Wat, Tibs, Doro Wat, Kitfo, Beyaynetu, Firfir, Genfo, Chechebsa, Ayib, Gomen, Kinche) and global dishes.
            User Context:
            - Primary Fitness Goal: ${profile.fitnessGoal}
            - Daily Calorie Target: ${profile.dailyCalorieGoal} kcal
            - Weight: ${profile.weightKg} kg, Height: ${profile.heightCm} cm
            - Medical Context: ${medicalContextString(profile)}$hintLine

            ${languageInstruction(language)}
            Provide complete breakdown EACH BY GRAM/MG:
            1. portionSize (with approximate grams, separating injera and wat/meat when visible)
            2. calories, proteinGrams, carbsGrams, fatsGrams, fiberGrams, sugarGrams, sodiumMg (account for berbere, niter kibbeh, and cooking oil)
            3. mineralsDetail (exact estimates in mg per serving: e.g. Iron: X mg, Calcium: X mg, Potassium: X mg, Magnesium: X mg, Zinc: X mg)
            4. vitaminsDetail (exact estimates per serving: Vitamin A, Vitamin B6, Vitamin B12, Vitamin C, Folate)
            5. micronutrients concise summary, healthScore (1-10), and medical-safe dietaryAdvice.
        """.trimIndent()

        val restSchemaHint = """
            Return ONLY a JSON object with exact keys:
            "foodName" (string), "portionSize" (string), "calories" (int),
            "proteinGrams" (number), "carbsGrams" (number), "fatsGrams" (number),
            "fiberGrams" (number), "sugarGrams" (number), "sodiumMg" (number),
            "micronutrients" (string), "mineralsDetail" (string), "vitaminsDetail" (string),
            "healthScore" (int 1-10), "dietaryAdvice" (string).
        """.trimIndent()

        val rawJson = GeminiRestFallbackClient.generateJson(
            provider = provider,
            apiKey = apiKey,
            model = model,
            prompt = "$promptText\n\n$restSchemaHint",
            bitmap = scaledBitmap,
            maxOutputTokens = 4096
        )

        if (rawJson.isBlank()) throw IllegalStateException("AI returned an empty nutrition analysis.")
        val json = extractJsonObject(rawJson)
        val minerals = json.optString("mineralsDetail", "Iron: 3.5mg, Calcium: 85mg, Potassium: 390mg, Magnesium: 54mg, Zinc: 1.8mg")
            .ifBlank { "Iron: 3.5mg, Calcium: 85mg, Potassium: 390mg, Magnesium: 54mg, Zinc: 1.8mg" }
        val vitamins = json.optString("vitaminsDetail", "Vit A: 120mcg, Vit B6: 0.3mg, Vit C: 18mg, Folate: 65mcg")
            .ifBlank { "Vit A: 120mcg, Vit B6: 0.3mg, Vit C: 18mg, Folate: 65mcg" }
        val microSummary = json.optString("micronutrients", "$minerals | $vitamins")
            .ifBlank { "$minerals | $vitamins" }

        return FoodAnalysisResult(
            foodName = json.optString("foodName", "Analyzed Meal").ifBlank { "Analyzed Meal" },
            portionSize = json.optString("portionSize", "1 serving").ifBlank { "1 serving" },
            calories = json.optInt("calories", 350).coerceIn(0, 5000),
            proteinGrams = json.optDouble("proteinGrams", 15.0).coerceIn(0.0, 500.0),
            carbsGrams = json.optDouble("carbsGrams", 45.0).coerceIn(0.0, 500.0),
            fatsGrams = json.optDouble("fatsGrams", 12.0).coerceIn(0.0, 500.0),
            fiberGrams = json.optDouble("fiberGrams", 6.0).coerceIn(0.0, 200.0),
            sugarGrams = json.optDouble("sugarGrams", 4.0).coerceIn(0.0, 500.0),
            sodiumMg = json.optDouble("sodiumMg", 380.0).coerceIn(0.0, 15000.0),
            micronutrients = microSummary,
            mineralsDetail = minerals,
            vitaminsDetail = vitamins,
            healthScore = json.optInt("healthScore", 7).coerceIn(1, 10),
            dietaryAdvice = json.optString("dietaryAdvice", "Balanced meal aligned with your goal.")
                .ifBlank { "Balanced meal aligned with your goal." }
        )
    }

    suspend fun generateDailyMealPlan(
        profile: UserProfile,
        budgetTier: MealBudgetTier,
        language: AppLanguage
    ): GeneratedDailyMealPlan {
        val (provider, apiKey, model) = requireConfiguredKey()
        val budgetRule = when (budgetTier) {
            MealBudgetTier.BUDGET -> "Use LOW-COST, accessible Ethiopian market staples (Shiro, Misir/red lentils, Kik, Gomen/kale, Oats/Atmit, Eggs, Kolo/chickpeas, Potatoes, Bananas, Teff/wheat Injera)."
            MealBudgetTier.STANDARD -> "Use balanced everyday Ethiopian & international home-cooked meals (chicken/beef tibs, ayib, lentils, injera, vegetables, oats)."
            MealBudgetTier.HIGH_PROTEIN -> "Prioritize high-protein cuts (lean beef, eggs, chicken breast, ayib cottage cheese, lentils, milk/yogurt)."
        }
        val promptText = """
            Create a complete Daily Meal Plan & Step-by-Step Preparation Guide tailored for this user:
            - Goal: ${profile.fitnessGoal} ${if (profile.fitnessGoal == "Muscle Gain" && !profile.targetMuscleGroup.isNullOrBlank()) "(Focus: ${profile.targetMuscleGroup})" else ""}
            - Daily Calorie Target: ${profile.dailyCalorieGoal} kcal
            - Weight: ${profile.weightKg} kg, Height: ${profile.heightCm} cm, Age: ${profile.age}
            - Budget Requirement: $budgetRule
            - Medical Context: ${medicalContextString(profile)}

            CRITICAL INSTRUCTIONS:
            - If High Blood Pressure: strictly limit salt/sodium, emphasize potassium-rich vegetables (gomen, lentils, banana).
            - If Diabetes: emphasize low-GI high-fiber whole foods (teff, lentils, chickpeas) and avoid added sugars.
            - If Gastritis/Ulcer: reduce hot berbere/spices and suggest soothing preparation (atmit, kinche, mild alicha).
            - Every ingredient MUST specify exact weight in grams or ml.
            - Include step-by-step preparation instructions.
            ${languageInstruction(language)}
        """.trimIndent()

        val restMealSchemaHint = """
            Return ONLY a JSON object with exact keys:
            "planTitle" (string), "budgetLabel" (string), "medicalGuidanceNote" (string),
            "totalCalories" (int), "meals" (array of 4 objects: Breakfast, Lunch, Dinner, Snack,
            each with "mealType", "dishName", "calories" int, "proteinGrams" int, "carbsGrams" int,
            "fatsGrams" int, "ingredientsByGram" string array, "preparationSteps" string array).
        """.trimIndent()

        val rawJson = GeminiRestFallbackClient.generateJson(
            provider = provider,
            apiKey = apiKey,
            model = model,
            prompt = "$promptText\n\n$restMealSchemaHint",
            maxOutputTokens = 6144
        )
        if (rawJson.isBlank()) throw IllegalStateException("AI returned an empty meal plan.")
        val json = extractJsonObject(rawJson)
        val mealsArray = json.optJSONArray("meals") ?: throw IllegalStateException("Meal plan missing meals array.")
        val meals = (0 until mealsArray.length()).map { idx ->
            val obj = mealsArray.getJSONObject(idx)
            val ingArr = obj.optJSONArray("ingredientsByGram")
            val ingredients = if (ingArr != null) {
                (0 until ingArr.length()).map { ingArr.getString(it) }
            } else emptyList()
            val stepArr = obj.optJSONArray("preparationSteps")
            val steps = if (stepArr != null) {
                (0 until stepArr.length()).map { stepArr.getString(it) }
            } else emptyList()
            PlannedMealItem(
                mealType = obj.optString("mealType", "Meal ${idx + 1}"),
                dishName = obj.optString("dishName", "Ethiopian Healthy Dish"),
                calories = obj.optInt("calories", 450).coerceIn(50, 2500),
                proteinGrams = obj.optInt("proteinGrams", 22).coerceIn(1, 250),
                carbsGrams = obj.optInt("carbsGrams", 55).coerceIn(1, 350),
                fatsGrams = obj.optInt("fatsGrams", 12).coerceIn(1, 150),
                ingredientsByGram = ingredients,
                preparationSteps = steps
            )
        }
        return GeneratedDailyMealPlan(
            planTitle = json.optString("planTitle", "Daily ${profile.fitnessGoal} Meal Plan"),
            budgetLabel = json.optString("budgetLabel", budgetTier.label),
            medicalGuidanceNote = json.optString("medicalGuidanceNote", "Balanced whole-food preparation."),
            totalCalories = json.optInt("totalCalories", profile.dailyCalorieGoal),
            meals = meals
        )
    }

    suspend fun generateDailyWorkout(
        profile: UserProfile,
        language: AppLanguage
    ): GeneratedWorkoutRoutine {
        val (provider, apiKey, model) = requireConfiguredKey()
        val muscleFocusNote = if (profile.fitnessGoal == "Muscle Gain" && !profile.targetMuscleGroup.isNullOrBlank()) {
            "- Target Muscle Group Priority: ${profile.targetMuscleGroup}"
        } else ""
        val heightGoalNote = if (profile.fitnessGoal == "Gain Height") {
            "- Special Focus: Spinal decompression, hanging stretches, cobra/cat-cow mobility, posture alignment, and core lengthening exercises."
        } else ""

        val promptText = """
            Create a personalized daily workout routine tailored to this EthioFitness athlete:
            - Age: ${profile.age}, Gender: ${profile.gender}
            - Weight: ${profile.weightKg} kg, Height: ${profile.heightCm} cm
            - Primary Fitness Goal: ${profile.fitnessGoal}
            $muscleFocusNote
            $heightGoalNote
            - Activity Level: ${profile.activityLevel}
            - Medical Context (keep safe intensity): ${medicalContextString(profile)}

            ${languageInstruction(language)}
            Include 5 to 6 practical exercises with exact sets (2-5), reps (e.g. "12 reps" or "45 sec"), targetMuscle, and restSeconds (30-120).
        """.trimIndent()

        val restWorkoutSchemaHint = """
            Return ONLY a JSON object with exact keys:
            "routineTitle" (string), "focusArea" (string),
            "exercises" (array of 5-6 objects, each with "id" string, "name" string,
            "targetMuscle" string, "sets" int 2-5, "reps" string, "restSeconds" int 30-120).
        """.trimIndent()

        val rawJson = GeminiRestFallbackClient.generateJson(
            provider = provider,
            apiKey = apiKey,
            model = model,
            prompt = "$promptText\n\n$restWorkoutSchemaHint",
            maxOutputTokens = 4096
        )

        if (rawJson.isBlank()) throw IllegalStateException("AI returned an empty workout plan.")
        val json = extractJsonObject(rawJson)
        val routineTitle = json.optString("routineTitle", "${profile.fitnessGoal} Session")
            .ifBlank { "${profile.fitnessGoal} Session" }
        val focusArea = json.optString("focusArea", "Strength & Conditioning")
            .ifBlank { "Strength & Conditioning" }
        val arr = json.getJSONArray("exercises")
        val exercises = (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            ExerciseItem(
                id = obj.optString("id", "ex_${idx + 1}").ifBlank { "ex_${idx + 1}" },
                name = obj.optString("name", "Exercise ${idx + 1}"),
                targetMuscle = obj.optString("targetMuscle", "Full Body"),
                sets = obj.optInt("sets", 3).coerceIn(1, 8),
                reps = obj.optString("reps", "12 reps"),
                restSeconds = obj.optInt("restSeconds", 45).coerceIn(15, 180)
            )
        }
        require(exercises.isNotEmpty()) { "Generated workout had no exercises." }
        return GeneratedWorkoutRoutine(
            routineTitle = routineTitle,
            focusArea = focusArea,
            exercises = exercises
        )
    }

    suspend fun generateSportClipGuide(
        courseTitle: String,
        targetMuscle: String,
        goal: String,
        language: AppLanguage
    ): String {
        val (provider, apiKey, model) = requireConfiguredKey()
        val prompt = """
            Generate a crisp 4-step "AI Sport Clip Form Guide" for the workout "$courseTitle" targeting $targetMuscle (Goal: $goal).
            ${languageInstruction(language)}
            Include:
            1. Setup & Posture Cue
            2. Controlled Movement Rhythm (tempo)
            3. Breathing Pattern
            4. Common Mistake to Avoid
            Keep it under 110 words.
        """.trimIndent()

        val result = GeminiRestFallbackClient.generateText(
            provider = provider,
            apiKey = apiKey,
            model = model,
            prompt = prompt,
            maxOutputTokens = 1024
        )
        if (result.isBlank()) throw IllegalStateException("Could not generate sport form guide.")
        return result
    }

    suspend fun streamTrainerReply(
        historyMessages: List<TrainerChatMessage>,
        userQuestion: String,
        profile: UserProfile,
        caloriesConsumedToday: Int,
        language: AppLanguage,
        onPartialText: (String) -> Unit
    ): String {
        val (provider, apiKey, model) = requireConfiguredKey()
        val systemBrief = """
            You are "Trainer", the personal EthioFitness AI fitness, medical-aware nutrition & gym coach.
            Athlete profile:
            - Name: ${profile.fullName}
            - Goal: ${profile.fitnessGoal} ${if (!profile.targetMuscleGroup.isNullOrBlank()) "(Muscle focus: ${profile.targetMuscleGroup})" else ""}
            - Activity: ${profile.activityLevel}
            - Metrics: ${profile.age} yrs, ${profile.weightKg} kg, ${profile.heightCm} cm
            - Daily Calorie Target: ${profile.dailyCalorieGoal} kcal | Consumed Today: $caloriesConsumedToday kcal
            - Medical Context: ${medicalContextString(profile)}
            - Meal Budget Preference: ${profile.mealBudgetTier ?: "budget"}
            - Workout Streak: ${profile.workoutStreak} days
            ${languageInstruction(language)}
            Give practical, medically mindful, encouraging gym, recovery, and Ethiopian/global nutrition coaching in 2-4 crisp paragraphs or bullet points. Remind users to consult their physician for medication interactions when relevant.
        """.trimIndent()

        val restTurns = historyMessages.takeLast(8).map { msg ->
            RestChatTurn(isUser = msg.isUser, text = msg.text)
        }

        val reply = GeminiRestFallbackClient.generateText(
            provider = provider,
            apiKey = apiKey,
            model = model,
            prompt = userQuestion,
            systemInstruction = systemBrief,
            historyTurns = restTurns,
            maxOutputTokens = 2048
        )
        if (reply.isBlank()) throw IllegalStateException("Trainer returned an empty response.")
        onPartialText(reply)
        return reply
    }

    suspend fun generateSmartMealIdeas(
        profile: UserProfile,
        remainingCalories: Int,
        language: AppLanguage
    ): String {
        val (provider, apiKey, model) = requireConfiguredKey()
        val prompt = """
            Suggest 3 smart Ethiopian & international meal ideas for this EthioFitness member right now:
            - Fitness Goal: ${profile.fitnessGoal}
            - Remaining Calories Today: $remainingCalories kcal (Daily target: ${profile.dailyCalorieGoal} kcal)
            - Medical Context: ${medicalContextString(profile)}
            - Budget Preference: ${profile.mealBudgetTier ?: "budget"}
            ${languageInstruction(language)}
            Format as 3 concise bullet points with dish name, gram portion sizes, kcal & protein grams, and why it fits their goal and medical profile. Keep total response under 130 words.
        """.trimIndent()

        val result = GeminiRestFallbackClient.generateText(
            provider = provider,
            apiKey = apiKey,
            model = model,
            prompt = prompt,
            maxOutputTokens = 1024
        )
        if (result.isBlank()) throw IllegalStateException("Could not generate meal ideas.")
        return result
    }

    private fun extractJsonObject(raw: String): JSONObject {
        return try {
            JSONObject(raw.trim())
        } catch (_: Exception) {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            val candidate = if (start >= 0 && end > start) raw.substring(start, end + 1) else raw.trim()
            JSONObject(candidate)
        }
    }

    private fun scaleBitmapForVision(bitmap: Bitmap): Bitmap {
        val safeBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        val maxDim = 1024
        val largest = max(safeBitmap.width, safeBitmap.height)
        if (largest <= maxDim) return safeBitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetWidth = (safeBitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (safeBitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(safeBitmap, targetWidth, targetHeight, true)
    }
}
