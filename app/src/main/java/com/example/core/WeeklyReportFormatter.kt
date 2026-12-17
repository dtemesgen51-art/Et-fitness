package com.example.core

import com.example.model.MealLog
import com.example.model.UserProfile
import com.example.model.WorkoutLog
import java.util.Date
import kotlin.math.roundToInt

data class DailyReportRow(
    val dateKey: String,
    val calories: Int,
    val mealCount: Int,
    val workoutTitle: String?,
    val exercisesDone: Int,
    val exercisesTotal: Int,
    val workoutCompleted: Boolean
)

data class WeeklySummaryMetrics(
    val startDateKey: String,
    val endDateKey: String,
    val daysWithMeals: Int,
    val totalCalories: Int,
    val averageDailyCalories: Int,
    val dailyTargetCalories: Int,
    val totalProteinGrams: Int,
    val totalCarbsGrams: Int,
    val totalFatsGrams: Int,
    val totalFiberGrams: Int,
    val totalMealsLogged: Int,
    val workoutsScheduled: Int,
    val workoutsCompleted: Int,
    val exercisesCompleted: Int,
    val exercisesTotal: Int,
    val workoutStreak: Int,
    val dailyRows: List<DailyReportRow>
)

object WeeklyReportFormatter {

    fun buildMetrics(
        profile: UserProfile,
        meals: List<MealLog>,
        workouts: List<WorkoutLog>,
        now: Date = Date()
    ): WeeklySummaryMetrics {
        val dateKeysNewestFirst = (0..6).map { offset ->
            EthioFitnessRules.daysAgoDateKey(offset, now)
        }
        val windowSet = dateKeysNewestFirst.toSet()

        val mealsInWindow = meals.filter { it.dateKey in windowSet }
        val workoutsInWindow = workouts.filter { it.dateKey in windowSet }

        val mealsByDate = mealsInWindow.groupBy { it.dateKey }
        val workoutsByDate = workoutsInWindow.associateBy { it.dateKey }

        val daysWithMeals = mealsByDate.keys.size
        val totalCalories = mealsInWindow.sumOf { it.calories }
        val averageDailyCalories = if (daysWithMeals > 0) {
            (totalCalories.toDouble() / daysWithMeals).roundToInt()
        } else {
            0
        }

        val totalProteinGrams = mealsInWindow.sumOf { it.proteinGrams }.roundToInt()
        val totalCarbsGrams = mealsInWindow.sumOf { it.carbsGrams }.roundToInt()
        val totalFatsGrams = mealsInWindow.sumOf { it.fatsGrams }.roundToInt()
        val totalFiberGrams = mealsInWindow.sumOf { it.fiberGrams }.roundToInt()

        val workoutsScheduled = workoutsInWindow.size
        val workoutsCompleted = workoutsInWindow.count {
            it.completed || (it.totalExercises > 0 && it.completedExerciseIds.size >= it.totalExercises)
        }
        val exercisesCompleted = workoutsInWindow.sumOf { it.completedExerciseIds.size }
        val exercisesTotal = workoutsInWindow.sumOf { it.totalExercises }

        val dailyRows = dateKeysNewestFirst.map { dayKey ->
            val dayMeals = mealsByDate[dayKey].orEmpty()
            val dayWorkout = workoutsByDate[dayKey]
            val doneCount = dayWorkout?.completedExerciseIds?.size ?: 0
            val totalCount = dayWorkout?.totalExercises ?: 0
            val isWorkoutDone = dayWorkout != null &&
                (dayWorkout.completed || (totalCount > 0 && doneCount >= totalCount))
            DailyReportRow(
                dateKey = dayKey,
                calories = dayMeals.sumOf { it.calories },
                mealCount = dayMeals.size,
                workoutTitle = dayWorkout?.routineTitle?.takeIf { it.isNotBlank() },
                exercisesDone = doneCount,
                exercisesTotal = totalCount,
                workoutCompleted = isWorkoutDone
            )
        }

        return WeeklySummaryMetrics(
            startDateKey = dateKeysNewestFirst.last(),
            endDateKey = dateKeysNewestFirst.first(),
            daysWithMeals = daysWithMeals,
            totalCalories = totalCalories,
            averageDailyCalories = averageDailyCalories,
            dailyTargetCalories = profile.dailyCalorieGoal,
            totalProteinGrams = totalProteinGrams,
            totalCarbsGrams = totalCarbsGrams,
            totalFatsGrams = totalFatsGrams,
            totalFiberGrams = totalFiberGrams,
            totalMealsLogged = mealsInWindow.size,
            workoutsScheduled = workoutsScheduled,
            workoutsCompleted = workoutsCompleted,
            exercisesCompleted = exercisesCompleted,
            exercisesTotal = exercisesTotal,
            workoutStreak = profile.workoutStreak,
            dailyRows = dailyRows
        )
    }

    fun formatTextReport(
        profile: UserProfile,
        meals: List<MealLog>,
        workouts: List<WorkoutLog>,
        strings: LocalizedStrings,
        now: Date = Date()
    ): String {
        val m = buildMetrics(profile, meals, workouts, now)
        val athleteName = profile.fullName.ifBlank { "EthioFitness Athlete" }
        val goalText = EthioStrings.goalDisplay(profile.fitnessGoal, strings)
        val divider = "=============================="

        return buildString {
            appendLine(divider)
            appendLine(strings.reportHeaderTitle)
            appendLine(divider)
            appendLine("${strings.reportAthleteLabel}: $athleteName")
            appendLine("${strings.reportPeriodLabel}: ${m.startDateKey} -> ${m.endDateKey}")
            appendLine("${strings.reportGoalLabel}: $goalText (${m.dailyTargetCalories} kcal/day)")
            appendLine()
            appendLine("--- ${strings.reportCalorieSection} ---")
            appendLine("• ${strings.reportDaysLogged}: ${m.daysWithMeals} / 7")
            appendLine("• ${strings.reportTotalCalories}: ${m.totalCalories} kcal")
            appendLine("• ${strings.reportDailyAvg}: ${m.averageDailyCalories} kcal / ${m.dailyTargetCalories} kcal")
            appendLine(
                "• ${strings.proteinLabel}: ${m.totalProteinGrams}g | " +
                    "${strings.carbsLabel}: ${m.totalCarbsGrams}g | " +
                    "${strings.fatsLabel}: ${m.totalFatsGrams}g | " +
                    "${strings.fiberLabel}: ${m.totalFiberGrams}g"
            )
            appendLine("• ${strings.reportMealsLogged}: ${m.totalMealsLogged}")
            appendLine()
            appendLine("--- ${strings.reportWorkoutSection} ---")
            appendLine("• ${strings.reportWorkoutsScheduled}: ${m.workoutsScheduled}")
            appendLine("• ${strings.reportWorkoutsCompleted}: ${m.workoutsCompleted}")
            appendLine("• ${strings.reportExercisesDone}: ${m.exercisesCompleted} / ${m.exercisesTotal}")
            appendLine("• ${strings.reportCurrentStreak}: ${m.workoutStreak} ${strings.dayWorkoutStreak}")
            appendLine()
            appendLine("--- ${strings.reportDailyBreakdown} ---")
            m.dailyRows.forEach { row ->
                val workoutPart = if (row.workoutTitle != null) {
                    val statusTag = if (row.workoutCompleted) " [${strings.reportDoneTag}]" else ""
                    "${row.workoutTitle} (${row.exercisesDone}/${row.exercisesTotal})$statusTag"
                } else {
                    strings.reportRestOrNone
                }
                appendLine("• ${row.dateKey}: ${row.calories} kcal (${row.mealCount}) | $workoutPart")
            }
            appendLine(divider)
            append(strings.reportFooter)
        }
    }
}
