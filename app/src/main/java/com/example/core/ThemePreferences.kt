package com.example.core

import android.content.Context

enum class AppThemeMode(val wireValue: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromWire(raw: String?): AppThemeMode = when (raw?.lowercase()?.trim()) {
            "dark" -> DARK
            "light" -> LIGHT
            "system" -> SYSTEM
            else -> SYSTEM
        }
    }
}

object ThemePreferences {
    private const val PREFS_NAME = "ethiofitness_theme_prefs"
    private const val KEY_THEME_MODE = "selected_theme_mode"

    fun loadThemeMode(context: Context): AppThemeMode {
        return try {
            val prefs = (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            AppThemeMode.fromWire(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.wireValue))
        } catch (_: Throwable) {
            AppThemeMode.SYSTEM
        }
    }

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        try {
            val prefs = (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_THEME_MODE, mode.wireValue).apply()
        } catch (_: Throwable) {
        }
    }
}
