package com.watchdog.app.monitor

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.watchdog.app.WatchdogApp
import java.util.concurrent.TimeUnit

/**
 * Copies events before Android drops them (it keeps them only a few days). Every 6 h is far
 * inside that window, and the system batches the run with other work.
 */
class IngestWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        (applicationContext as WatchdogApp).ingestor.ingest()
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<IngestWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("ingest", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
