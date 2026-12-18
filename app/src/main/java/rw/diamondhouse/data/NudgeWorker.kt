package rw.diamondhouse.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import rw.diamondhouse.DiamondHouseApplication
import rw.diamondhouse.MainActivity
import rw.diamondhouse.R
import rw.diamondhouse.domain.morningNudges
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.rwf
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Every morning: tells the manager whose rent is due today (the app can't see payments, so it asks),
 * who is due soon and who is late. It also checks in with the online backup, which keeps a free
 * Supabase project from being paused, and each tap opens the app, which syncs again.
 */
class NudgeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as DiamondHouseApplication
        runCatching { app.backup.sync(lookOnline = true) }
        val books = app.repository.books.first()
        show(applicationContext, morningNudges(books, ::rwf, Routes.DUE, "home").map { Triple(it.id, it.title to it.text, it.route) })
        return Result.success()
    }

    companion object {
        const val CHANNEL = "rent"
        const val OPEN = "open"

        /** Around 8 in the morning, once a day. */
        fun everyMorning(context: Context) {
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(8, 0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "morning", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<NudgeWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES).build(),
            )
        }

        fun show(context: Context, nudges: List<Triple<Int, Pair<String, String>, String>>) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            if (Build.VERSION.SDK_INT >= 26) context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Rent", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Rent due today, due soon and late" },
            )
            val manager = NotificationManagerCompat.from(context)
            nudges.forEach { (id, words, route) ->
                val tap = PendingIntent.getActivity(
                    context, id,
                    Intent(context, MainActivity::class.java).putExtra(OPEN, route).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                manager.notify(id, NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notify).setColor(0xFFF26522.toInt())
                    .setContentTitle(words.first).setContentText(words.second)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(words.second))
                    .setContentIntent(tap).setAutoCancel(true).build())
            }
        }
    }
}
