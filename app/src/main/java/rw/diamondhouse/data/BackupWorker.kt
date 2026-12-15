package rw.diamondhouse.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import rw.diamondhouse.DiamondHouseApplication
import java.util.concurrent.TimeUnit

/** Sends the backup when there is internet, even if the app has been closed. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if ((applicationContext as DiamondHouseApplication).backup.sync(lookOnline = tags.contains(DAILY))) Result.success() else Result.retry()

    companion object {
        private const val DAILY = "daily"
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** After a change: in a minute, or as soon as there is internet. The open app usually gets there first. */
        fun afterChange(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "backup", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(online).setInitialDelay(1, TimeUnit.MINUTES)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build(),
            )
        }

        /** Once a day. It also stops a free Supabase project from being paused for not being used. */
        fun everyDay(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "daily backup", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS).addTag(DAILY).setConstraints(online).build(),
            )
        }
    }
}
