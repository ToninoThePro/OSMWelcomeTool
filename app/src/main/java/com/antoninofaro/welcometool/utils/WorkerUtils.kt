package com.antoninofaro.welcometool.utils

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.antoninofaro.welcometool.worker.OsmSyncWorker
import timber.log.Timber
import java.util.concurrent.TimeUnit

object WorkerUtils {
    private const val OSM_SYNC_WORK_NAME = "OsmSyncWork"
    const val MIN_WORKER_INTERVAL = 15
    const val WORKER_BACKOFF_SECONDS = 30L

    fun scheduleOsmSyncWorker(context: Context, intervalMinutes: Int, enabled: Boolean) {
        try {
            val workManager = WorkManager.getInstance(context)

            if (!enabled) {
                Timber.d("Workers disabled, cancelling existing work.")
                workManager.cancelUniqueWork(OSM_SYNC_WORK_NAME)
                return
            }

            val safeInterval = intervalMinutes.coerceAtLeast(MIN_WORKER_INTERVAL).toLong()

            Timber.d(
                "Scheduling worker with interval: %d minutes (requested: %d)",
                safeInterval,
                intervalMinutes
            )

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<OsmSyncWorker>(safeInterval, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInitialDelay(safeInterval, TimeUnit.MINUTES)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WORKER_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()

            workManager.enqueueUniquePeriodicWork(
                OSM_SYNC_WORK_NAME,
                // UPDATE so the dynamic backoff interval set by OsmSyncWorker actually applies.
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        } catch (e: Exception) {
            Timber.w(e, "Could not schedule OsmSyncWorker (WorkManager not available)")
        }
    }

    const val OSM_SYNC_ONETIME_WORK_NAME = "OsmSyncOneTimeWork"

    fun triggerOneTimeOsmSync(context: Context) {
        try {
            val workManager = WorkManager.getInstance(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = androidx.work.OneTimeWorkRequestBuilder<OsmSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WORKER_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()

            workManager.enqueueUniqueWork(
                OSM_SYNC_ONETIME_WORK_NAME,
                androidx.work.ExistingWorkPolicy.REPLACE,
                request
            )
            Timber.d("Enqueued one-time OSM sync work.")
        } catch (e: Exception) {
            Timber.w(e, "Could not trigger one-time OsmSyncWorker (WorkManager not available)")
        }
    }
}
