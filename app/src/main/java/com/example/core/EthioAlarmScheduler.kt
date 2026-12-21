package com.example.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.EthioReminderAlarm
import com.example.model.ReminderCategory
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

object EthioNotificationHelper {
    const val CHANNEL_REMINDERS = "ethiofitness_reminders"
    const val CHANNEL_SUBSCRIPTION_OTP = "ethiofitness_subscription_otp"
    const val CHANNEL_SUBSCRIPTION_RENEWAL = "ethiofitness_subscription_renewal"
    const val CHANNEL_SYNC_ALERTS = "ethiofitness_sync_alerts"
    const val RENEWAL_NOTIFICATION_ID = 9500
    const val SYNC_ERROR_NOTIFICATION_ID = 9600

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val reminderChannel = NotificationChannel(
                    CHANNEL_REMINDERS,
                    "Hydration, Workout & Meal Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Scheduled alarms to drink water, exercise, and take meals or medicine."
                }
                val otpChannel = NotificationChannel(
                    CHANNEL_SUBSCRIPTION_OTP,
                    "Subscription & OTP Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when your subscription OTP activation code is ready."
                }
                val renewalChannel = NotificationChannel(
                    CHANNEL_SUBSCRIPTION_RENEWAL,
                    "Subscription Renewal Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Daily reminders when your EthioFitness subscription has 10 days or fewer remaining."
                }
                val syncAlertChannel = NotificationChannel(
                    CHANNEL_SYNC_ALERTS,
                    "Critical Sync & Security Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for encrypted background sync errors and backup status."
                }
                manager.createNotificationChannel(reminderChannel)
                manager.createNotificationChannel(otpChannel)
                manager.createNotificationChannel(renewalChannel)
                manager.createNotificationChannel(syncAlertChannel)
            } catch (_: Throwable) {
                // Notification channel creation must never block or crash app startup.
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(context: Context, alarmId: Int, title: String, category: ReminderCategory) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val body = when (category) {
            ReminderCategory.WATER -> "Stay hydrated! Log another glass of water in EthioFitness."
            ReminderCategory.EXERCISE -> "Time to move! Open EthioFitness for today's workout & video guide."
            ReminderCategory.MEAL_MEDS -> "Time for your healthy meal or scheduled medication."
            ReminderCategory.CUSTOM -> "EthioFitness reminder is active now."
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            alarmId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_ethiofitness)
            .setColor(0xFF0B6E4F.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(1000 + alarmId, notification)
        } catch (_: SecurityException) {
        }
    }

    fun showOtpReadyNotification(context: Context, planLabel: String, otpCode: String) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            9001,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SUBSCRIPTION_OTP)
            .setSmallIcon(R.drawable.ic_stat_ethiofitness)
            .setColor(0xFF0B6E4F.toInt())
            .setContentTitle("EthioFitness Activation OTP Ready")
            .setContentText("Enter your 1-time OTP ($otpCode) in Profile & Account to start your $planLabel plan.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Your one-time verification OTP ($otpCode) for $planLabel is ready! Open Profile -> Account Menu in EthioFitness and enter the OTP to activate immediately."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(9001, notification)
        } catch (_: SecurityException) {
        }
    }

    fun showRenewalReminderNotification(
        context: Context,
        daysRemaining: Int,
        planLabel: String,
        language: AppLanguage = LanguagePreferences.loadLanguage(context)
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return
        val strings = EthioStrings.forLanguage(language)
        val isUrgent = daysRemaining <= EthioFitnessRules.RENEWAL_URGENT_DAYS

        val title = if (isUrgent) {
            when (language) {
                AppLanguage.AM -> "አስቸኳይ፡ የ $planLabel እቅድዎ በ $daysRemaining ቀን ያልቃል!"
                AppLanguage.OM -> "Ariifachiisaa: Karoorri $planLabel guyyaa $daysRemaining keessatti dhumata!"
                AppLanguage.EN -> "Urgent: $planLabel ends in $daysRemaining day${if (daysRemaining == 1) "" else "s"}!"
            }
        } else {
            when (language) {
                AppLanguage.AM -> "የ $planLabel እቅድዎ $daysRemaining ቀን ቀርቶታል"
                AppLanguage.OM -> "Karoorri $planLabel guyyaa $daysRemaining hafeera"
                AppLanguage.EN -> "$planLabel expires in $daysRemaining days"
            }
        }

        val body = when (language) {
            AppLanguage.AM -> if (isUrgent) {
                "መቆራረጥ እንዳይኖር ዛሬውኑ በቴሌብር (0923242922) ይክፈሉ እና ያድሱ።"
            } else {
                "የእቅድ ጊዜዎ ሳያልቅ በቴሌብር (0923242922) ያድሱ።"
            }
            AppLanguage.OM -> if (isUrgent) {
                "Tajaajilli akka hin dhaabbanne har'uma Telebirr (0923242922) kaffaluun haaromsi."
            } else {
                "Karoorri keessan osoo hin dhumatin Telebirr (0923242922)'n haaromsi."
            }
            AppLanguage.EN -> if (isUrgent) {
                "Pay now via Telebirr (0923242922) to renew your plan and avoid losing access."
            } else {
                "${strings.renewalBannerSoonBodyPrefix} $daysRemaining days left."
            }
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            RENEWAL_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val accentColor = if (isUrgent) 0xFFD93025.toInt() else 0xFFF5A623.toInt()
        val notification = NotificationCompat.Builder(context, CHANNEL_SUBSCRIPTION_RENEWAL)
            .setSmallIcon(R.drawable.ic_stat_ethiofitness)
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(RENEWAL_NOTIFICATION_ID, notification)
        } catch (_: Throwable) {
        }
    }

    fun showSyncErrorNotification(context: Context, title: String, detail: String) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            SYNC_ERROR_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SYNC_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_ethiofitness)
            .setColor(0xFFD93025.toInt())
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(SYNC_ERROR_NOTIFICATION_ID, notification)
        } catch (_: Throwable) {
        }
    }
}

class EthioAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_IS_RENEWAL, false)) {
            val daysLeft = intent.getIntExtra(EXTRA_RENEWAL_DAYS_LEFT, 5)
            val planLabel = intent.getStringExtra(EXTRA_RENEWAL_PLAN_LABEL).orEmpty().ifBlank { "EthioFitness" }
            val lang = AppLanguage.fromCode(intent.getStringExtra(EXTRA_RENEWAL_LANG))
            EthioNotificationHelper.showRenewalReminderNotification(context, daysLeft, planLabel, lang)
            return
        }
        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, 1)
        val title = intent.getStringExtra(EXTRA_ALARM_TITLE).orEmpty().ifBlank { "EthioFitness Reminder" }
        val category = ReminderCategory.fromRaw(intent.getStringExtra(EXTRA_ALARM_CATEGORY))
        EthioNotificationHelper.showReminderNotification(context, alarmId, title, category)
    }

    companion object {
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_TITLE = "extra_alarm_title"
        const val EXTRA_ALARM_CATEGORY = "extra_alarm_category"
        const val EXTRA_IS_RENEWAL = "extra_is_renewal"
        const val EXTRA_RENEWAL_DAYS_LEFT = "extra_renewal_days_left"
        const val EXTRA_RENEWAL_PLAN_LABEL = "extra_renewal_plan_label"
        const val EXTRA_RENEWAL_LANG = "extra_renewal_lang"
    }
}

object EthioAlarmScheduler {
    private const val RENEWAL_ALARM_REQUEST_CODE = 9500
    private const val RENEWAL_PREFS = "ethiofitness_renewal_prefs"
    private const val KEY_LAST_NOTIFIED_DATE = "last_renewal_notified_date"

    fun defaultAlarms(): List<EthioReminderAlarm> = listOf(
        EthioReminderAlarm(
            id = 101,
            category = ReminderCategory.WATER,
            title = "Drink Water (Morning Hydration)",
            hour = 9,
            minute = 0,
            enabled = false
        ),
        EthioReminderAlarm(
            id = 102,
            category = ReminderCategory.EXERCISE,
            title = "Daily Workout Session",
            hour = 17,
            minute = 30,
            enabled = false
        ),
        EthioReminderAlarm(
            id = 103,
            category = ReminderCategory.MEAL_MEDS,
            title = "Healthy Meal & Medicine Check",
            hour = 12,
            minute = 30,
            enabled = false
        )
    )

    fun loadAlarms(context: Context): List<EthioReminderAlarm> {
        val raw = SecurityEncryptionHelper.readEncryptedAlarms(context) ?: return defaultAlarms()
        return try {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                EthioReminderAlarm(
                    id = obj.optInt("id", 200 + idx),
                    category = ReminderCategory.fromRaw(obj.optString("category")),
                    title = obj.optString("title", "EthioFitness Reminder"),
                    hour = obj.optInt("hour", 8).coerceIn(0, 23),
                    minute = obj.optInt("minute", 0).coerceIn(0, 59),
                    enabled = obj.optBoolean("enabled", false)
                )
            }
            if (list.isEmpty()) defaultAlarms() else list
        } catch (_: Exception) {
            defaultAlarms()
        }
    }

    fun saveAlarms(context: Context, alarms: List<EthioReminderAlarm>) {
        val arr = JSONArray()
        alarms.forEach { alarm ->
            arr.put(
                JSONObject().apply {
                    put("id", alarm.id)
                    put("category", alarm.category.wireValue)
                    put("title", alarm.title)
                    put("hour", alarm.hour)
                    put("minute", alarm.minute)
                    put("enabled", alarm.enabled)
                }
            )
        }
        SecurityEncryptionHelper.saveEncryptedAlarms(context, arr.toString())
        alarms.forEach { alarm ->
            if (alarm.enabled) scheduleDailyAlarm(context, alarm) else cancelAlarm(context, alarm.id)
        }
    }

    fun scheduleDailyAlarm(context: Context, alarm: EthioReminderAlarm) {
        try {
            EthioNotificationHelper.ensureChannels(context)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, EthioAlarmReceiver::class.java).apply {
                putExtra(EthioAlarmReceiver.EXTRA_ALARM_ID, alarm.id)
                putExtra(EthioAlarmReceiver.EXTRA_ALARM_TITLE, alarm.title)
                putExtra(EthioAlarmReceiver.EXTRA_ALARM_CATEGORY, alarm.category.wireValue)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                alarm.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (_: Throwable) {
        }
    }

    fun cancelAlarm(context: Context, alarmId: Int) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, EthioAlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                alarmId,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Schedules a daily renewal reminder when an active paid plan has 1..10 days remaining.
     * Fires immediately once per day on app open and repeats daily at 09:00 local time.
     * Automatically cancels when daysRemaining > 10 or subscription is not paid active.
     */
    fun syncSubscriptionRenewalReminder(
        context: Context,
        isPaidActive: Boolean,
        daysRemaining: Int,
        planLabel: String,
        language: AppLanguage
    ) {
        try {
            val appCtx = context.applicationContext ?: context
            if (!isPaidActive || daysRemaining !in 1..EthioFitnessRules.RENEWAL_WARNING_DAYS) {
                cancelSubscriptionRenewalReminder(appCtx)
                return
            }

            EthioNotificationHelper.ensureChannels(appCtx)
            val prefs = appCtx.getSharedPreferences(RENEWAL_PREFS, Context.MODE_PRIVATE)
            val todayKey = EthioFitnessRules.todayDateKey()
            if (prefs.getString(KEY_LAST_NOTIFIED_DATE, null) != todayKey) {
                prefs.edit().putString(KEY_LAST_NOTIFIED_DATE, todayKey).apply()
                EthioNotificationHelper.showRenewalReminderNotification(appCtx, daysRemaining, planLabel, language)
            }

            val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(appCtx, EthioAlarmReceiver::class.java).apply {
                putExtra(EthioAlarmReceiver.EXTRA_IS_RENEWAL, true)
                putExtra(EthioAlarmReceiver.EXTRA_RENEWAL_DAYS_LEFT, daysRemaining)
                putExtra(EthioAlarmReceiver.EXTRA_RENEWAL_PLAN_LABEL, planLabel)
                putExtra(EthioAlarmReceiver.EXTRA_RENEWAL_LANG, language.code)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appCtx,
                RENEWAL_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (_: Throwable) {
        }
    }

    fun cancelSubscriptionRenewalReminder(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, EthioAlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                RENEWAL_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
            }
        } catch (_: Throwable) {
        }
    }
}
