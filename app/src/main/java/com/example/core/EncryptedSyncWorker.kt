package com.example.core

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.LocalFitnessStore
import java.util.concurrent.TimeUnit

/**
 * Automatic background encrypted sync worker powered by WorkManager.
 * Runs only when connected to the network and retries with exponential backoff.
 */
class EncryptedSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val cfg = SyncAndBackupManager.loadConfig(applicationContext)
        if (cfg.serverUrl.isBlank()) {
            return Result.success()
        }
        val lang = runCatching { LanguagePreferences.loadLanguage(applicationContext) }.getOrDefault(AppLanguage.EN)
        val profile = LocalFitnessStore.loadProfile(applicationContext, lang)
        val meals = LocalFitnessStore.loadMeals(applicationContext)
        val workouts = LocalFitnessStore.loadWorkouts(applicationContext)
        val auditLogs = AuditLogAndRbacManager.loadAuditLogs(applicationContext)
        val team = AuditLogAndRbacManager.loadTeamMembers(applicationContext)
        val hr = LocalFitnessStore.loadHeartRateHistory(applicationContext)
        val json = DataExportManager.buildFullArchiveJson(profile, meals, workouts, auditLogs, team, hr)
        val updated = SyncAndBackupManager.performEncryptedHttpsSync(applicationContext, json, cfg)
        return if (updated.lastStatus == SyncStatus.ERROR) Result.retry() else Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "ethiofitness_encrypted_periodic_sync"
        private const val ONETIME_WORK_NAME = "ethiofitness_encrypted_onetime_sync"

        fun schedulePeriodic(context: Context, enabled: Boolean) {
            runCatching {
                val wm = WorkManager.getInstance(context.applicationContext ?: context)
                if (!enabled) {
                    wm.cancelUniqueWork(PERIODIC_WORK_NAME)
                    return
                }
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val req = PeriodicWorkRequestBuilder<EncryptedSyncWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
            }
        }

        fun enqueueImmediate(context: Context) {
            runCatching {
                val wm = WorkManager.getInstance(context.applicationContext ?: context)
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val req = OneTimeWorkRequestBuilder<EncryptedSyncWorker>()
                    .setConstraints(constraints)
                    .build()
                wm.enqueueUniqueWork(
                    ONETIME_WORK_NAME,
                    androidx.work.ExistingWorkPolicy.REPLACE,
                    req
                )
            }
        }
    }
}
