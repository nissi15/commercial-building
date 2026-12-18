package rw.diamondhouse

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import rw.diamondhouse.data.Backup
import rw.diamondhouse.data.BackupWorker
import rw.diamondhouse.data.Cloud
import rw.diamondhouse.data.NudgeWorker
import rw.diamondhouse.data.Repository
import rw.diamondhouse.data.Settings
import rw.diamondhouse.data.db.DhDatabase

/** Holds the one database and repository for the whole app. */
class DiamondHouseApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository: Repository by lazy { Repository(DhDatabase.open(this), settings) }

    val settings: Settings by lazy { Settings(this) }

    val backup: Backup by lazy {
        Backup(this, repository, settings, Cloud(cloudUrl, cloudKey), appScope) { changed ->
            if (changed) BackupWorker.afterChange(this) else BackupWorker.everyDay(this)
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Tests without WorkManager set up skip it.
        runCatching { NudgeWorker.everyMorning(this) }
        appScope.launch {
            repository.seedIfEmpty()
            backup.start()
            backup.sync(lookOnline = true)
        }
    }

    companion object {
        // Tests point these at a pretend server.
        var cloudUrl = BuildConfig.SUPABASE_URL
        var cloudKey = BuildConfig.SUPABASE_KEY
    }
}
