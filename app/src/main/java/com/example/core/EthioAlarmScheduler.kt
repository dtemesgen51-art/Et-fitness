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

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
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
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(otpChannel)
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
}

class EthioAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, 1)
        val title = intent.getStringExtra(EXTRA_ALARM_TITLE).orEmpty().ifBlank { "EthioFitness Reminder" }
        val category = ReminderCategory.fromRaw(intent.getStringExtra(EXTRA_ALARM_CATEGORY))
        EthioNotificationHelper.showReminderNotification(context, alarmId, title, category)
    }

    companion object {
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_TITLE = "extra_alarm_title"
        const val EXTRA_ALARM_CATEGORY = "extra_alarm_category"
    }
}

object EthioAlarmScheduler {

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
        EthioNotificationHelper.ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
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
    }

    fun cancelAlarm(context: Context, alarmId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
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
    }
}
