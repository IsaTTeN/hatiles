package io.github.isatten.hatiles

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay

/** Refreshes that don't depend on the live service. */
object Sync {
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "refresh", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    /** After an action, watches the door move until it has had time to finish. */
    fun followUp(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "follow-up", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<FollowUpWorker>().build(),
        )
    }

    /** Looks again when a button is due to blink, so that it does it only if that is still the case. */
    fun blinkIn(context: Context, wait: Long) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "blink", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<BlinkWorker>().setInitialDelay(wait, TimeUnit.MILLISECONDS).build(),
        )
    }
}

class BlinkWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Home.refresh()
        Home.clock.value = System.currentTimeMillis()
        updateWidgets(applicationContext)
        return Result.success()
    }
}

/** Periodic refresh; also revives the live service when Android allows it. */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        LiveService.sync(applicationContext)
        Home.refresh()
        updateWidgets(applicationContext)
        return Result.success()
    }
}

/** Looks again and again, less and less often, during the minute after an action. */
class FollowUpWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        for (seconds in listOf(1, 3, 6, 10, 15, 25)) {
            delay(seconds * 1000L)
            Home.refresh()
        }
        updateWidgets(applicationContext)
        return Result.success()
    }
}
