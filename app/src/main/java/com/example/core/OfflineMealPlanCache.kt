package com.example.core

import android.content.Context
import com.example.model.GeneratedDailyMealPlan
import com.example.model.PlannedMealItem
import org.json.JSONArray
import org.json.JSONObject

object OfflineMealPlanCache {
    private const val PREFS_NAME = "ethiofitness_offline_cache"
    private const val KEY_PREFIX = "meal_plan_"

    fun save(context: Context, uid: String, plan: GeneratedDailyMealPlan) {
        if (uid.isBlank()) return
        try {
            val mealsArray = JSONArray()
            plan.meals.forEach { meal ->
                val ingredients = JSONArray().apply {
                    meal.ingredientsByGram.forEach { put(it) }
                }
                val steps = JSONArray().apply {
                    meal.preparationSteps.forEach { put(it) }
                }
                val mealObj = JSONObject().apply {
                    put("mealType", meal.mealType)
                    put("dishName", meal.dishName)
                    put("calories", meal.calories)
                    put("proteinGrams", meal.proteinGrams)
                    put("carbsGrams", meal.carbsGrams)
                    put("fatsGrams", meal.fatsGrams)
                    put("ingredientsByGram", ingredients)
                    put("preparationSteps", steps)
                }
                mealsArray.put(mealObj)
            }
            val root = JSONObject().apply {
                put("planTitle", plan.planTitle)
                put("budgetLabel", plan.budgetLabel)
                put("medicalGuidanceNote", plan.medicalGuidanceNote)
                put("totalCalories", plan.totalCalories)
                put("meals", mealsArray)
                put("cachedAtMs", System.currentTimeMillis())
            }
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString("$KEY_PREFIX$uid", root.toString()).apply()
        } catch (_: Exception) {
            // Best-effort offline cache write
        }
    }

    fun load(context: Context, uid: String): GeneratedDailyMealPlan? {
        if (uid.isBlank()) return null
        return try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString("$KEY_PREFIX$uid", null) ?: return null
            val root = JSONObject(raw)
            val mealsArray = root.optJSONArray("meals") ?: JSONArray()
            val meals = buildList {
                for (i in 0 until mealsArray.length()) {
                    val m = mealsArray.optJSONObject(i) ?: continue
                    val ingArr = m.optJSONArray("ingredientsByGram") ?: JSONArray()
                    val ingredients = List(ingArr.length()) { idx -> ingArr.optString(idx) }
                        .filter { it.isNotBlank() }
                    val stepsArr = m.optJSONArray("preparationSteps") ?: JSONArray()
                    val steps = List(stepsArr.length()) { idx -> stepsArr.optString(idx) }
                        .filter { it.isNotBlank() }
                    add(
                        PlannedMealItem(
                            mealType = m.optString("mealType", "Meal"),
                            dishName = m.optString("dishName", "Planned Dish"),
                            calories = m.optInt("calories", 0),
                            proteinGrams = m.optInt("proteinGrams", 0),
                            carbsGrams = m.optInt("carbsGrams", 0),
                            fatsGrams = m.optInt("fatsGrams", 0),
                            ingredientsByGram = ingredients,
                            preparationSteps = steps
                        )
                    )
                }
            }
            if (meals.isEmpty()) return null
            GeneratedDailyMealPlan(
                planTitle = root.optString("planTitle", "Daily Nutrition Plan"),
                budgetLabel = root.optString("budgetLabel", ""),
                medicalGuidanceNote = root.optString("medicalGuidanceNote", ""),
                totalCalories = root.optInt("totalCalories", meals.sumOf { it.calories }),
                meals = meals
            )
        } catch (_: Exception) {
            null
        }
    }
}
