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
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "GeminiNutritionAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiFoodAndWorkoutService(
    private val context: Context? = null
) {

    private val foodResponseSchema = Schema.obj(
        properties = mapOf(
            "foodName" to Schema.string(description = "Identified dish name (Ethiopian or global)"),
            "portionSize" to Schema.string(description = "Estimated serving size in household measures and exact grams"),
            "calories" to Schema.integer(description = "Estimated total calories in kcal"),
            "proteinGrams" to Schema.double(description = "Protein in grams"),
            "carbsGrams" to Schema.double(description = "Carbohydrates in grams"),
            "fatsGrams" to Schema.double(description = "Fats in grams"),
            "fiberGrams" to Schema.double(description = "Dietary fiber in grams"),
            "sugarGrams" to Schema.double(description = "Sugar in grams"),
            "sodiumMg" to Schema.double(description = "Sodium in milligrams"),
            "micronutrients" to Schema.string(description = "Summary of key vitamins and minerals"),
            "mineralsDetail" to Schema.string(description = "Detailed mineral amounts per serving (Iron mg, Calcium mg, Potassium mg, Magnesium mg, Zinc mg)"),
            "vitaminsDetail" to Schema.string(description = "Detailed vitamin amounts per serving (Vitamin A, B6, B12, C, Folate)"),
            "healthScore" to Schema.integer(description = "Health alignment score from 1 to 10"),
            "dietaryAdvice" to Schema.string(description = "Actionable nutrition guidance tailored to the user's goal and any medical condition/medications")
        )
    )

    private val mealPlanResponseSchema = Schema.obj(
        properties = mapOf(
            "planTitle" to Schema.string(description = "Title of today's customized meal plan"),
            "budgetLabel" to Schema.string(description = "Budget tier description (e.g. Low-Cost Ethiopian Budget)"),
            "medicalGuidanceNote" to Schema.string(description = "How the meals respect any stated medical conditions/medications"),
            "totalCalories" to Schema.integer(description = "Total daily calories in kcal"),
            "meals" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "mealType" to Schema.string(description = "Breakfast, Lunch, Dinner, or Snack"),
                        "dishName" to Schema.string(description = "Dish name with accessible Ethiopian/local ingredients"),
                        "calories" to Schema.integer(description = "Estimated calories"),
                        "proteinGrams" to Schema.integer(description = "Protein in grams"),
                        "carbsGrams" to Schema.integer(description = "Carbs in grams"),
                        "fatsGrams" to Schema.integer(description = "Fats in grams"),
                        "ingredientsByGram" to Schema.array(
                            items = Schema.string(),
                            description = "Each ingredient with exact gram/ml amount, e.g. '120g Teff flour', '100g Chickpea shiro'"
                        ),
                        "preparationSteps" to Schema.array(
                            items = Schema.string(),
                            description = "Clear step-by-step preparation instructions"
                        )
                    )
                ),
                description = "4 daily meals: Breakfast, Lunch, Dinner, Snack"
            )
        )
    )

    private val workoutResponseSchema = Schema.obj(
        properties = mapOf(
            "routineTitle" to Schema.string(description = "Motivating title for today's workout routine"),
            "focusArea" to Schema.string(description = "Primary training focus"),
            "exercises" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "Short unique identifier like ex_1"),
                        "name" to Schema.string(description = "Clear gym or mobility exercise name"),
                        "targetMuscle" to Schema.string(description = "Primary target muscle group"),
                        "sets" to Schema.integer(description = "Recommended number of sets (2 to 5)"),
                        "reps" to Schema.string(description = "Recommended reps or duration, e.g. 12 reps or 45 sec"),
                        "restSeconds" to Schema.integer(description = "Rest duration between sets in seconds (30 to 120)")
                    )
                ),
                description = "List of 5 to 6 tailored exercises for today"
            )
        )
    )

    private fun foodConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = foodResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun mealPlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mealPlanResponseSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun workoutConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = workoutResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun ensureFirebaseAiReady() {
        val ctx = context ?: return
        runCatching {
            if (FirebaseConnectionManager.ensureConnected(ctx)) {
                com.example.core.configureAppCheck(ctx, null)
            }
        }
    }

    private val primaryFoodModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = foodConfig(ThinkingLevel.LOW))
    }
    private val fallbackFoodModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = foodConfig(ThinkingLevel.MINIMAL))
    }

    private val primaryMealPlanModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = mealPlanConfig(ThinkingLevel.LOW))
    }
    private val fallbackMealPlanModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = mealPlanConfig(ThinkingLevel.MINIMAL))
    }

    private val primaryWorkoutModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = workoutConfig(ThinkingLevel.LOW))
    }
    private val fallbackWorkoutModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = workoutConfig(ThinkingLevel.MINIMAL))
    }

    private val primaryCoachModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = textConfig(ThinkingLevel.LOW))
    }
    private val fallbackCoachModel by lazy {
        ensureFirebaseAiReady()
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = textConfig(ThinkingLevel.MINIMAL))
    }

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

    suspend fun analyzeMealImage(
        bitmap: Bitmap,
        profile: UserProfile,
        language: AppLanguage,
        dishHint: String = ""
    ): FoodAnalysisResult {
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
            5. micronutrients concise summary, healthScore (1-10), and medical-safe dietaryAdvice (especially flagging sodium/sugar/fat if user has medical conditions or medications).
        """.trimIndent()

        val inputContent = content {
            image(scaledBitmap)
            text(promptText)
        }

        val restSchemaHint = """
            Return ONLY a JSON object with exact keys:
            "foodName" (string), "portionSize" (string), "calories" (int),
            "proteinGrams" (number), "carbsGrams" (number), "fatsGrams" (number),
            "fiberGrams" (number), "sugarGrams" (number), "sodiumMg" (number),
            "micronutrients" (string), "mineralsDetail" (string), "vitaminsDetail" (string),
            "healthScore" (int 1-10), "dietaryAdvice" (string).
        """.trimIndent()

        val rawJson = runWithKeyOrFirebase(
            restCall = { provider, apiKey, model ->
                GeminiRestFallbackClient.generateJson(
                    provider = provider,
                    apiKey = apiKey,
                    model = model,
                    prompt = "$promptText\n\n$restSchemaHint",
                    bitmap = scaledBitmap,
                    maxOutputTokens = 4096
                )
            },
            firebaseCall = {
                runWithFallback(primaryFoodModel, fallbackFoodModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(inputContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) buffer.append(delta)
                    }
                    buffer.toString()
                }
            }
        )

        if (rawJson.isBlank()) throw IllegalStateException("Gemini returned an empty nutrition analysis.")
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
            - If the user has High Blood Pressure: strictly limit salt/sodium, avoid salty processed seasonings, emphasize potassium-rich vegetables (gomen, lentils, banana).
            - If the user has Diabetes: emphasize low-GI high-fiber whole foods (teff, lentils, chickpeas) and avoid added sugars.
            - If the user has Gastritis/Ulcer: reduce hot berbere/spices and suggest soothing preparation (atmit, kinche, mild alicha).
            - Every ingredient MUST specify exact weight in grams or ml (e.g. "120g Teff Injera", "90g Red Lentils (Misir)", "150g Boiled Egg / Chicken").
            - Include step-by-step how to prepare each meal clearly.
            ${languageInstruction(language)}
        """.trimIndent()

        val restMealSchemaHint = """
            Return ONLY a JSON object with exact keys:
            "planTitle" (string), "budgetLabel" (string), "medicalGuidanceNote" (string),
            "totalCalories" (int), "meals" (array of 4 objects: Breakfast, Lunch, Dinner, Snack,
            each with "mealType", "dishName", "calories" int, "proteinGrams" int, "carbsGrams" int,
            "fatsGrams" int, "ingredientsByGram" string array, "preparationSteps" string array).
        """.trimIndent()

        val rawJson = runWithKeyOrFirebase(
            restCall = { provider, apiKey, model ->
                GeminiRestFallbackClient.generateJson(
                    provider = provider,
                    apiKey = apiKey,
                    model = model,
                    prompt = "$promptText\n\n$restMealSchemaHint",
                    maxOutputTokens = 6144
                )
            },
            firebaseCall = {
                runWithFallback(primaryMealPlanModel, fallbackMealPlanModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(promptText).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) buffer.append(delta)
                    }
                    buffer.toString()
                }
            }
        )
        if (rawJson.isBlank()) throw IllegalStateException("Gemini returned an empty meal plan.")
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
        val muscleFocusNote = if (profile.fitnessGoal == "Muscle Gain" && !profile.targetMuscleGroup.isNullOrBlank()) {
            "- Target Muscle Group Priority: ${profile.targetMuscleGroup}"
        } else ""
        val heightGoalNote = if (profile.fitnessGoal == "Gain Height") {
            "- Special Focus: Spinal decompression, hanging stretches, cobra/cat-cow mobility, posture alignment, and core lengthening exercises."
        } else ""

        val promptText = """
            Create a personalized, high-energy daily workout routine for today tailored to this EthioFitness athlete:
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

        val rawJson = runWithKeyOrFirebase(
            restCall = { provider, apiKey, model ->
                GeminiRestFallbackClient.generateJson(
                    provider = provider,
                    apiKey = apiKey,
                    model = model,
                    prompt = "$promptText\n\n$restWorkoutSchemaHint",
                    maxOutputTokens = 4096
                )
            },
            firebaseCall = {
                runWithFallback(primaryWorkoutModel, fallbackWorkoutModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(promptText).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) buffer.append(delta)
                    }
                    buffer.toString()
                }
            }
        )

        if (rawJson.isBlank()) throw IllegalStateException("Gemini returned an empty workout plan.")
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
        val prompt = """
            Generate a crisp 4-step "AI Sport Clip Form Guide" for the workout "$courseTitle" targeting $targetMuscle (Goal: $goal).
            ${languageInstruction(language)}
            Include:
            1. Setup & Posture Cue
            2. Controlled Movement Rhythm (tempo)
            3. Breathing Pattern
            4. Common Mistake to Avoid
            Keep it under 110 words so the user can scan it right next to the animated exercise demo.
        """.trimIndent()

        val result = runWithKeyOrFirebase(
            restCall = { provider, apiKey, model ->
                GeminiRestFallbackClient.generateText(
                    provider = provider,
                    apiKey = apiKey,
                    model = model,
                    prompt = prompt,
                    maxOutputTokens = 1024
                )
            },
            firebaseCall = {
                runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) buffer.append(delta)
                    }
                    buffer.toString()
                }
            }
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
            Give practical, medically mindful, encouraging gym, recovery, and Ethiopian/global nutrition coaching in 2-4 crisp paragraphs or bullet points. Remind users to consult their physician for medical medication interactions when relevant.
        """.trimIndent()

        val chatHistory = mutableListOf<Content>(
            content("user") { text(systemBrief) },
            content("model") { text("Understood. I am Trainer, ready to coach ${profile.fullName}.") }
        )
        historyMessages.takeLast(8).forEach { msg ->
            chatHistory.add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
        }

        val restTurns = historyMessages.takeLast(8).map { msg ->
            RestChatTurn(isUser = msg.isUser, text = msg.text)
        }

        val fullReply = runWithKeyOrFirebase(
            restCall = { provider, apiKey, model ->
                val reply = GeminiRestFallbackClient.generateText(
                    provider = provider,
                    apiKey = apiKey,
                    model = model,
                    prompt = userQuestion,
                    systemInstruction = systemBrief,
                    historyTurns = restTurns,
                    maxOutputTokens = 2048
                )
                onPartialText(reply)
                reply
            },
            firebaseCall = {
                runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
                    val chat = model.startChat(history = chatHistory)
                    val buffer = StringBuilder()
                    chat.sendMessageStream(userQuestion).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            onPartialText(buffer.toString())
                        }
                    }
                    buffer.toString()
                }
            }
        )
        if (fullReply.isBlank()) throw IllegalStateException("Trainer returned an empty response.")
        return fullReply
    }

    suspend fun generateSmartMealIdeas(
        profile: UserProfile,
        remainingCalories: Int,
        language: AppLanguage
    ): String {
        val prompt = """
            Suggest 3 smart Ethiopian & international meal ideas for this EthioFitness member right now:
            - Fitness Goal: ${profile.fitnessGoal}
            - Remaining Calories Today: $remainingCalories kcal (Daily target: ${profile.dailyCalorieGoal} kcal)
            - Medical Context: ${medicalContextString(profile)}
            - Budget Preference: ${profile.mealBudgetTier ?: "budget"}
            ${languageInstruction(language)}
            Format as 3 concise bullet points with dish name, gram portion sizes, kcal & protein grams, and why it fits their goal and medical profile. Keep total response under 130 words.
        """.trimIndent()

        val result = runWithKeyOrFirebase(
            restCall = { provider, apiKey, model ->
                GeminiRestFallbackClient.generateText(
                    provider = provider,
                    apiKey = apiKey,
                    model = model,
                    prompt = prompt,
                    maxOutputTokens = 1024
                )
            },
            firebaseCall = {
                runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) buffer.append(delta)
                    }
                    buffer.toString()
                }
            }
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

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithKeyOrFirebase(
        restCall: suspend (provider: CustomAiProvider, apiKey: String, model: String) -> T,
        firebaseCall: suspend () -> T
    ): T {
        val appCtx = context?.applicationContext
        val savedKey = appCtx?.let { ApiTokenManager.getCustomApiKey(it) }
        val savedProvider = appCtx?.let { ApiTokenManager.getActiveProvider(it) } ?: CustomAiProvider.GEMINI
        val savedModel = appCtx?.let { ApiTokenManager.getPreferredModel(it) } ?: savedProvider.defaultModel
        val preferCustom = appCtx?.let { ApiTokenManager.isPreferCustomKey(it) } ?: false

        if (!savedKey.isNullOrBlank() && preferCustom) {
            Log.i(TAG, "Using user-saved ${savedProvider.displayName} API key via REST ($savedModel).")
            return restCall(savedProvider, savedKey, savedModel)
        }

        return try {
            firebaseCall()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val lowerMsg = e.message.orEmpty().lowercase()
            val isAuthOrAppCheck = "app check" in lowerMsg ||
                "attestation" in lowerMsg ||
                NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(lowerMsg)

            if (isAuthOrAppCheck && !savedKey.isNullOrBlank()) {
                Log.w(TAG, "Firebase AI auth/App Check failed; retrying with saved ${savedProvider.displayName} API key.", e)
                return restCall(savedProvider, savedKey, savedModel)
            }

            if (isAuthOrAppCheck) {
                throw IllegalStateException(
                    "Firebase App Check token is invalid. Tap 'Add API Token' to add your Gemini, ChatGPT, or Claude API key.",
                    e
                )
            }
            throw e
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
