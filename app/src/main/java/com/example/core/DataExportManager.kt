package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.MealLog
import com.example.model.UserProfile
import com.example.model.WorkoutLog
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HeartRateReading(
    val bpm: Int,
    val deviceName: String,
    val timestampMillis: Long
)

/**
 * Generates styled PDF reports, RFC 4180 CSV datasets, and full JSON archives.
 * Works with Android SAF (CreateDocument) and FileProvider share sheets (zero storage permissions).
 */
object DataExportManager {
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun buildMealsCsv(meals: List<MealLog>): String {
        val sb = StringBuilder()
        sb.appendLine("id,dateKey,mealType,foodName,portionSize,calories,proteinG,carbsG,fatsG,fiberG,sugarG,sodiumMg,healthScore")
        meals.forEach { m ->
            sb.appendLine(
                listOf(
                    csvCell(m.id),
                    csvCell(m.dateKey),
                    csvCell(m.mealType),
                    csvCell(m.foodName),
                    csvCell(m.portionSize),
                    m.calories.toString(),
                    "%.1f".format(Locale.US, m.proteinGrams),
                    "%.1f".format(Locale.US, m.carbsGrams),
                    "%.1f".format(Locale.US, m.fatsGrams),
                    "%.1f".format(Locale.US, m.fiberGrams),
                    "%.1f".format(Locale.US, m.sugarGrams),
                    "%.1f".format(Locale.US, m.sodiumMg),
                    m.healthScore.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildWorkoutsCsv(workouts: List<WorkoutLog>): String {
        val sb = StringBuilder()
        sb.appendLine("id,dateKey,routineTitle,focusArea,totalExercises,completedExercises,completed")
        workouts.forEach { w ->
            sb.appendLine(
                listOf(
                    csvCell(w.id),
                    csvCell(w.dateKey),
                    csvCell(w.routineTitle),
                    csvCell(w.focusArea),
                    w.totalExercises.toString(),
                    w.completedExerciseIds.size.toString(),
                    w.completed.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildAuditLogsCsv(logs: List<AuditLogEntry>): String {
        val sb = StringBuilder()
        sb.appendLine("id,timestamp,actor,role,category,action,outcome,details")
        logs.forEach { l ->
            sb.appendLine(
                listOf(
                    csvCell(l.id),
                    csvCell(dateFmt.format(Date(l.timestampMillis))),
                    csvCell(l.actor),
                    csvCell(l.role.label),
                    csvCell(l.category.label),
                    csvCell(l.action),
                    csvCell(l.outcome.label),
                    csvCell(l.details)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildAllDataCsv(
        profile: UserProfile,
        meals: List<MealLog>,
        workouts: List<WorkoutLog>,
        auditLogs: List<AuditLogEntry>,
        heartRates: List<HeartRateReading>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# EthioFitness Full Export (${dateFmt.format(Date())})")
        sb.appendLine("# PROFILE")
        sb.appendLine("fullName,username,goal,weightKg,heightCm,dailyCalorieGoal,workoutStreak,planTier,status")
        sb.appendLine(
            listOf(
                csvCell(profile.fullName),
                csvCell(profile.username),
                csvCell(profile.fitnessGoal),
                "%.1f".format(Locale.US, profile.weightKg),
                "%.1f".format(Locale.US, profile.heightCm),
                profile.dailyCalorieGoal.toString(),
                profile.workoutStreak.toString(),
                csvCell(profile.planTier),
                csvCell(profile.subscriptionStatus)
            ).joinToString(",")
        )
        sb.appendLine()
        sb.appendLine("# MEALS")
        sb.append(buildMealsCsv(meals))
        sb.appendLine()
        sb.appendLine("# WORKOUTS")
        sb.append(buildWorkoutsCsv(workouts))
        sb.appendLine()
        sb.appendLine("# SMARTWATCH_HEART_RATE")
        sb.appendLine("timestamp,deviceName,bpm")
        heartRates.forEach { hr ->
            sb.appendLine("${csvCell(dateFmt.format(Date(hr.timestampMillis)))},${csvCell(hr.deviceName)},${hr.bpm}")
        }
        sb.appendLine()
        sb.appendLine("# AUDIT_LOGS")
        sb.append(buildAuditLogsCsv(auditLogs))
        return sb.toString()
    }

    fun buildFullArchiveJson(
        profile: UserProfile,
        meals: List<MealLog>,
        workouts: List<WorkoutLog>,
        auditLogs: List<AuditLogEntry>,
        teamMembers: List<TeamMember>,
        heartRates: List<HeartRateReading>
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 2)
        root.put("app", "EthioFitness")
        root.put("exportedAt", dateFmt.format(Date()))
        root.put("encryptedAtRest", "AES-256-GCM")

        root.put("profile", JSONObject().apply {
            put("id", profile.id)
            put("fullName", profile.fullName)
            put("username", profile.username)
            put("age", profile.age)
            put("gender", profile.gender)
            put("weightKg", profile.weightKg)
            put("heightCm", profile.heightCm)
            put("fitnessGoal", profile.fitnessGoal)
            put("activityLevel", profile.activityLevel)
            put("dailyCalorieGoal", profile.dailyCalorieGoal)
            put("workoutStreak", profile.workoutStreak)
            put("planTier", profile.planTier)
            put("subscriptionStatus", profile.subscriptionStatus)
            put("preferredLanguage", profile.preferredLanguage)
        })

        val mealsArr = JSONArray()
        meals.forEach { m ->
            mealsArr.put(JSONObject().apply {
                put("id", m.id)
                put("dateKey", m.dateKey)
                put("mealType", m.mealType)
                put("foodName", m.foodName)
                put("portionSize", m.portionSize)
                put("calories", m.calories)
                put("proteinGrams", m.proteinGrams)
                put("carbsGrams", m.carbsGrams)
                put("fatsGrams", m.fatsGrams)
                put("fiberGrams", m.fiberGrams)
                put("healthScore", m.healthScore)
            })
        }
        root.put("meals", mealsArr)

        val workoutsArr = JSONArray()
        workouts.forEach { w ->
            workoutsArr.put(JSONObject().apply {
                put("id", w.id)
                put("dateKey", w.dateKey)
                put("routineTitle", w.routineTitle)
                put("focusArea", w.focusArea)
                put("totalExercises", w.totalExercises)
                put("completedCount", w.completedExerciseIds.size)
                put("completed", w.completed)
            })
        }
        root.put("workouts", workoutsArr)

        val hrArr = JSONArray()
        heartRates.forEach { hr ->
            hrArr.put(JSONObject().apply {
                put("bpm", hr.bpm)
                put("deviceName", hr.deviceName)
                put("timestampMillis", hr.timestampMillis)
            })
        }
        root.put("heartRateHistory", hrArr)

        val teamArr = JSONArray()
        teamMembers.forEach { t ->
            teamArr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("email", t.email)
                put("role", t.role.wireValue)
                put("active", t.active)
            })
        }
        root.put("teamMembers", teamArr)

        val auditArr = JSONArray()
        auditLogs.forEach { l ->
            auditArr.put(JSONObject().apply {
                put("id", l.id)
                put("timestampMillis", l.timestampMillis)
                put("actor", l.actor)
                put("role", l.role.wireValue)
                put("category", l.category.wireValue)
                put("action", l.action)
                put("outcome", l.outcome.wireValue)
                put("details", l.details)
            })
        }
        root.put("auditLogs", auditArr)

        return root.toString(2)
    }

    /**
     * Generates a polished multi-section PDF report file inside cacheDir/exports/.
     */
    fun generatePdfReportFile(
        context: Context,
        profile: UserProfile,
        meals: List<MealLog>,
        workouts: List<WorkoutLog>,
        auditLogs: List<AuditLogEntry>,
        heartRates: List<HeartRateReading>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ethiofitness_report_${System.currentTimeMillis()}.pdf")

        val doc = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.rgb(11, 110, 79)
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(220, 245, 232)
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(11, 110, 79)
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(32, 36, 40)
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(100, 110, 118)
            textSize = 9.5f
            isAntiAlias = true
        }

        // Top Emerald Header Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerPaint)
        canvas.drawText("EthioFitness Analytics & Security Report", 32f, 40f, titlePaint)
        canvas.drawText(
            "Generated ${dateFmt.format(Date())}  •  AES-256-GCM Encrypted Vault",
            32f,
            64f,
            subPaint
        )

        var y = 116f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                doc.finishPage(page)
                pageNum += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
        }

        // Athlete Profile Summary
        canvas.drawText("Athlete Summary", 32f, y, sectionPaint)
        y += 20f
        canvas.drawText("Name: ${profile.fullName} (@${profile.username})  •  Goal: ${profile.fitnessGoal}", 32f, y, bodyPaint)
        y += 16f
        canvas.drawText("Weight: ${"%.1f".format(profile.weightKg)} kg  •  Height: ${"%.0f".format(profile.heightCm)} cm  •  Daily Target: ${profile.dailyCalorieGoal} kcal", 32f, y, bodyPaint)
        y += 16f
        val avgHr = if (heartRates.isNotEmpty()) "${heartRates.map { it.bpm }.average().toInt()} bpm avg" else "No watch data"
        canvas.drawText("Streak: ${profile.workoutStreak} days  •  Plan: ${profile.planTier.uppercase()} (${profile.subscriptionStatus})  •  HR: $avgHr", 32f, y, bodyPaint)
        y += 28f

        // Meals Section
        ensureSpace(40f)
        canvas.drawText("Logged Meals (${meals.size})", 32f, y, sectionPaint)
        y += 18f
        if (meals.isEmpty()) {
            canvas.drawText("No meals logged yet.", 32f, y, mutedPaint)
            y += 18f
        } else {
            meals.take(25).forEach { m ->
                ensureSpace(18f)
                val line = "${m.dateKey} | ${m.mealType} | ${m.foodName.take(28)} | ${m.calories} kcal (P:${m.proteinGrams.toInt()}g C:${m.carbsGrams.toInt()}g F:${m.fatsGrams.toInt()}g)"
                canvas.drawText(line, 32f, y, bodyPaint)
                y += 15f
            }
        }
        y += 16f

        // Workouts Section
        ensureSpace(40f)
        canvas.drawText("Workout Sessions (${workouts.size})", 32f, y, sectionPaint)
        y += 18f
        if (workouts.isEmpty()) {
            canvas.drawText("No workouts logged yet.", 32f, y, mutedPaint)
            y += 18f
        } else {
            workouts.take(20).forEach { w ->
                ensureSpace(18f)
                val status = if (w.completed) "Completed" else "${w.completedExerciseIds.size}/${w.totalExercises}"
                canvas.drawText("${w.dateKey} | ${w.routineTitle.take(34)} | ${w.focusArea} | $status", 32f, y, bodyPaint)
                y += 15f
            }
        }
        y += 16f

        // Security Audit Section
        ensureSpace(40f)
        canvas.drawText("Recent Security & Sync Audit Logs (${auditLogs.size})", 32f, y, sectionPaint)
        y += 18f
        if (auditLogs.isEmpty()) {
            canvas.drawText("No audit entries recorded yet.", 32f, y, mutedPaint)
            y += 18f
        } else {
            auditLogs.take(20).forEach { l ->
                ensureSpace(16f)
                val ts = dateFmt.format(Date(l.timestampMillis))
                canvas.drawText("$ts | [${l.category.label}/${l.outcome.label}] ${l.action.take(32)} — ${l.actor}", 32f, y, mutedPaint)
                y += 14f
            }
        }

        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Could not open destination file.")
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Could not read selected file.")
    }

    fun copyFileToUri(context: Context, source: File, uri: Uri): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            source.inputStream().use { input -> input.copyTo(out) }
            out.flush()
        } ?: error("Could not write PDF to destination.")
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        }
    }

    fun writeCacheTextFile(context: Context, fileName: String, content: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    private fun csvCell(raw: String): String {
        val clean = raw.replace("\r", " ").replace("\n", " ")
        return "\"${clean.replace("\"", "\"\"")}\""
    }
}
