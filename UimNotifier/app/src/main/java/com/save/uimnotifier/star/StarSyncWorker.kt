package com.save.uimnotifier.star

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.save.uimnotifier.widget.UimWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Baseline background sync (WorkManager floor is 15 min — an OS limit for all
 * apps). For 1-minute polling, use Live Mode (StarLiveService) from the app.
 */
class StarSyncWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val repo = StarRepository(applicationContext)
        val settings = repo.settingsSnapshot()

        val fetched = StarApi.fetchStars(settings.endpoint, settings.sharedKey)
            .getOrElse { return@withContext Result.retry() }

        repo.saveStars(fetched)
        UimWidget.updateAll(applicationContext)

        if (settings.notifyOnLanding) {
            StarNotifier.checkAndNotifyLandings(applicationContext, repo, fetched)
        }
        Result.success()
    }

    companion object {
        private const val WORK_NAME = "star_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<StarSyncWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }

        fun syncNow(context: Context) {
            WorkManager.getInstance(context)
                .enqueue(OneTimeWorkRequestBuilder<StarSyncWorker>().build())
        }
    }
}
