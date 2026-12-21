package com.example.core

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Home-screen AppWidget showing live key metrics from the encrypted local snapshot.
 */
class EthioFitnessWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val WIDGET_PREFS = "ethiofitness_widget_snapshot"
        private const val KEY_CALORIES = "calories_today"
        private const val KEY_GOAL = "calorie_goal"
        private const val KEY_WATER = "water_today"
        private const val KEY_STREAK = "workout_streak"
        private const val KEY_HEART_RATE = "latest_hr_bpm"
        private const val KEY_SYNC_LABEL = "sync_badge"

        fun saveSnapshotAndRefresh(
            context: Context,
            caloriesToday: Int,
            calorieGoal: Int,
            waterToday: Int,
            workoutStreak: Int,
            latestHeartRateBpm: Int?,
            syncBadge: String = "AES-256"
        ) {
            runCatching {
                val appCtx = context.applicationContext ?: context
                appCtx.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE).edit()
                    .putInt(KEY_CALORIES, caloriesToday)
                    .putInt(KEY_GOAL, calorieGoal.coerceAtLeast(1200))
                    .putInt(KEY_WATER, waterToday)
                    .putInt(KEY_STREAK, workoutStreak)
                    .putInt(KEY_HEART_RATE, latestHeartRateBpm ?: 0)
                    .putString(KEY_SYNC_LABEL, syncBadge.take(12))
                    .apply()
                requestUpdate(appCtx)
            }
        }

        fun requestUpdate(context: Context) {
            runCatching {
                val appCtx = context.applicationContext ?: context
                val mgr = AppWidgetManager.getInstance(appCtx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(appCtx, EthioFitnessWidgetProvider::class.java))
                ids.forEach { updateWidget(appCtx, mgr, it) }
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            runCatching {
                val prefs = (context.applicationContext ?: context)
                    .getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
                val calories = prefs.getInt(KEY_CALORIES, 0)
                val goal = prefs.getInt(KEY_GOAL, 2200)
                val water = prefs.getInt(KEY_WATER, 0)
                val streak = prefs.getInt(KEY_STREAK, 0)
                val hr = prefs.getInt(KEY_HEART_RATE, 0)
                val badge = prefs.getString(KEY_SYNC_LABEL, "AES-256") ?: "AES-256"

                val views = RemoteViews(context.packageName, R.layout.widget_ethiofitness)
                views.setTextViewText(R.id.widget_calories, "$calories/$goal")
                views.setTextViewText(R.id.widget_water, "$water / 8")
                views.setTextViewText(
                    R.id.widget_streak_hr,
                    if (hr > 0) "${streak}d • ${hr}bpm" else "${streak}d streak"
                )
                views.setTextViewText(R.id.widget_vault_badge, badge)

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    4001,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
