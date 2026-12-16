package rw.diamondhouse.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.util.UUID

enum class BackupStep {
    /** This build has no Supabase address. */
    NotSetUp,
    SignedOut,
    /** Signed in, but the manager switched it off. */
    Off,
    /** The made-up building is never sent. */
    Sample,
    /** Changes on this phone are not online yet. */
    Waiting,
    Saving,
    Saved,
    /** The newest online copy isn't from this phone, so the manager must say which building to keep. */
    Choose,
}

data class BackupState(
    val step: BackupStep,
    val email: String = "",
    /** Online copies, newest first. */
    val copies: List<CloudCopy> = emptyList(),
    /** When this phone was last the same as its online copy. */
    val savedAt: Instant? = null,
    /** Why the last try failed, in words for the manager. */
    val problem: String? = null,
    /** Nothing has been entered on this phone. */
    val phoneIsEmpty: Boolean = false,
)

/**
 * Keeps a full copy of the building online. The phone is always the main copy and works without internet:
 * a change is saved here first, then sent. [later] asks Android to try again when there is internet,
 * even if the app has been closed.
 */
class Backup(
    private val context: Context, private val repository: Repository, private val settings: Settings,
    private val cloud: Cloud, private val scope: CoroutineScope, private val later: (Boolean) -> Unit,
) {
    private val prefs = context.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val oneAtATime = Mutex()
    private var session: Session? = null

    /** Tells this phone's copies from another phone's. */
    val device: String = prefs.getString("device", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("device", it).commit() }
    private val email get() = prefs.getString("email", "").orEmpty()
    private val signedIn get() = prefs.contains("refresh")
    private val off get() = prefs.getBoolean("off", false)
    /** The newest online revision this phone has seen and agreed with. */
    private val revision get() = prefs.getLong("revision", 0)
    private val savedDigest get() = prefs.getString("digest", "")
    private val savedAt get() = prefs.getLong("savedAt", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
    private var lastLook: Instant = Instant.EPOCH

    private val current = MutableStateFlow(BackupState(if (!cloud.isSetUp) BackupStep.NotSetUp else if (!signedIn) BackupStep.SignedOut else if (off) BackupStep.Off else BackupStep.Waiting, email, savedAt = savedAt))
    val state: StateFlow<BackupState> = current

    /** Watches for changes. Several in a row are sent together. */
    @OptIn(FlowPreview::class)
    fun start() {
        if (!cloud.isSetUp) return
        scope.launch {
            repository.changes.onEach { if (signedIn && !off && !settings.sampleMode.value) later(true) }.debounce(2_000).collect { sync() }
        }
        // Back online with the app open: send at once instead of waiting for Android's next try.
        context.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) && current.value.step == BackupStep.Waiting) scope.launch { sync() }
            }
        })
    }

    /** The switch. Off keeps the login and the online copies, and sends nothing. */
    suspend fun switch(on: Boolean) {
        prefs.edit().putBoolean("off", !on).commit()
        current.update { it.copy(step = if (on) BackupStep.Waiting else BackupStep.Off, problem = null) }
        // A copy already on its way finishes first, and must not turn the switch back on.
        if (on) sync(lookOnline = true) else oneAtATime.withLock { if (signedIn && off) current.update { it.copy(step = BackupStep.Off, problem = null) } }
    }

    /** Returns false if it should be tried again when there is internet. */
    suspend fun sync(lookOnline: Boolean = false): Boolean = guarded { access ->
        val copy = repository.copyOut()
        val sample = settings.sampleMode.value
        val changed = copy.digest != savedDigest
        // A question already asked stays until it is answered, even if nothing changed here.
        val asking = current.value.step == BackupStep.Choose
        if (!lookOnline && !changed && !sample && !asking && lastLook > Instant.now() - Duration.ofDays(1)) {
            current.update { it.copy(step = BackupStep.Saved, problem = null, savedAt = savedAt) }
            return@guarded
        }
        current.update { it.copy(step = if (sample) BackupStep.Sample else if (changed) BackupStep.Saving else it.step, phoneIsEmpty = copy.isEmpty) }
        val copies = look(access)
        val newest = copies.firstOrNull()?.revision ?: 0
        when {
            sample -> current.update { it.copy(step = BackupStep.Sample, problem = null) }
            newest != revision -> current.update { it.copy(step = BackupStep.Choose, problem = null) }
            !changed || copy.isEmpty && copies.isEmpty() -> current.update { it.copy(step = BackupStep.Saved, problem = null, savedAt = savedAt) }
            else -> send(access, copy)
        }
    }

    private fun look(access: String): List<CloudCopy> = cloud.copies(access).also { copies ->
        lastLook = Instant.now()
        current.update { it.copy(copies = copies) }
    }

    private fun send(access: String, copy: BuildingCopy) {
        try {
            agree(cloud.save(access, revision, copy, device, keep = false), copy.digest)
            look(access)
            current.update { it.copy(step = BackupStep.Saved, problem = null, savedAt = savedAt) }
        } catch (e: CloudRefused) {
            if (e.message != CHANGED) throw e
            look(access)
            current.update { it.copy(step = BackupStep.Choose, problem = null) }
        }
    }

    /** This phone and the online copy are now the same. */
    private fun agree(revision: Long, digest: String) {
        prefs.edit().putLong("revision", revision).putString("digest", digest).putLong("savedAt", System.currentTimeMillis()).commit()
    }

    /**
     * The manager types only a licence code. It is the password of one fixed login made in Supabase.
     * A code given out in capitals also works typed in small letters.
     */
    suspend fun enterCode(code: String) {
        val typed = code.filterNot(Char::isWhitespace)
        try {
            signIn(LICENCE_LOGIN, typed)
        } catch (e: EntryRefused) {
            if (e.message != WRONG_CODE || typed == typed.uppercase()) throw e
            signIn(LICENCE_LOGIN, typed.uppercase())
        }
    }

    suspend fun signIn(email: String, password: String) {
        oneAtATime.withLock {
            val new = withContext(Dispatchers.IO) {
                try {
                    cloud.signIn(email.trim(), password)
                } catch (e: CloudRefused) {
                    throw EntryRefused(
                        when {
                            e.message == "email_not_confirmed" -> "This licence code isn't switched on yet"
                            e.status == 400 -> WRONG_CODE
                            else -> answered(e)
                        },
                    )
                } catch (_: IOException) {
                    throw EntryRefused(NO_INTERNET)
                }
            }
            // Another account has its own copies, so nothing this phone remembers applies to it.
            if (new.email != this.email) prefs.edit().remove("revision").remove("digest").remove("savedAt").commit()
            prefs.edit().remove("off").commit()
            remember(new)
            current.value = BackupState(BackupStep.Waiting, new.email, savedAt = savedAt)
        }
        later(false)
        sync(lookOnline = true)
    }

    /** The building stays on this phone. */
    suspend fun signOut() = oneAtATime.withLock {
        val old = session
        forget(null)
        withContext(Dispatchers.IO) { try { old?.let { cloud.signOut(it.access) } } catch (_: IOException) { /* It expires by itself. */ } }
        Unit
    }

    /**
     * Puts an online copy on this phone. What the phone has now is sent first and kept,
     * so choosing the wrong copy can be put right.
     */
    suspend fun restore(wanted: Long) = orRefuse { access ->
        val contents = cloud.contents(access, wanted)
        val now = repository.copyOut()
        var newest = look(access).firstOrNull()?.revision ?: 0
        if (!settings.sampleMode.value && !now.isEmpty) newest = cloud.save(access, newest, now, device, keep = true)
        repository.replaceWith(contents)
        // An older copy differs from the newest one online, so it is sent again as the newest.
        val same = newest == wanted
        agree(newest, if (same) repository.copyOut().digest else "")
        look(access)
        current.update { it.copy(step = if (same) BackupStep.Saved else BackupStep.Waiting, problem = null, savedAt = savedAt, phoneIsEmpty = false) }
    }

    /** Answers [BackupStep.Choose]: this phone is right. The other copy stays in the list. */
    suspend fun keepThisPhone() = orRefuse { access ->
        prefs.edit().putLong("revision", look(access).firstOrNull()?.revision ?: 0).commit()
        send(access, repository.copyOut())
    }

    private suspend fun orRefuse(work: suspend (String) -> Unit) {
        oneAtATime.withLock {
            withContext(Dispatchers.IO) {
                try {
                    work(access())
                } catch (_: SignedOutException) {
                    throw EntryRefused(SIGN_IN_AGAIN)
                } catch (e: CloudRefused) {
                    throw EntryRefused(if (e.message == CHANGED) "Another phone just saved. Please try again" else answered(e))
                } catch (_: IOException) {
                    throw EntryRefused(NO_INTERNET)
                } catch (_: JSONException) {
                    throw EntryRefused("This copy can't be read. Nothing was changed")
                }
            }
        }
        sync()
    }

    private suspend fun guarded(work: suspend (String) -> Unit): Boolean = oneAtATime.withLock {
        if (!cloud.isSetUp || !signedIn || off) return true
        withContext(Dispatchers.IO) {
            try {
                work(access())
                true
            } catch (_: SignedOutException) {
                true
            } catch (e: CloudRefused) {
                waiting(answered(e))
            } catch (_: IOException) {
                waiting(NO_INTERNET)
            }
        }
    }

    private fun waiting(problem: String): Boolean {
        current.update { it.copy(step = if (settings.sampleMode.value) BackupStep.Sample else BackupStep.Waiting, problem = problem) }
        return false
    }

    private class SignedOutException : Exception()

    private fun access(): String {
        session?.takeIf { it.until > Instant.now().plusSeconds(60) }?.let { return it.access }
        val refresh = prefs.getString("refresh", null) ?: throw SignedOutException()
        try {
            return remember(cloud.renew(refresh)).access
        } catch (e: CloudRefused) {
            // 400, 401 and 403 mean this login has ended. Anything else is trouble at their end.
            if (e.status !in listOf(400, 401, 403)) throw e
            forget(SIGN_IN_AGAIN)
            throw SignedOutException()
        }
    }

    /** Written before it is used: the old refresh token stops working once there is a new one. */
    private fun remember(new: Session): Session {
        prefs.edit().putString("refresh", new.refresh).putString("email", new.email).commit()
        session = new
        return new
    }

    private fun forget(problem: String?) {
        session = null
        prefs.edit().remove("refresh").commit()
        current.value = BackupState(BackupStep.SignedOut, email, savedAt = savedAt, problem = problem)
    }

    private fun answered(e: CloudRefused): String {
        // A pass refused before its time: get a new one on the next try.
        if (e.status == 401) session = null
        return if (e.status == 429) "Too many tries. Wait a few minutes" else "The online backup has a problem (${e.status}). It will try again"
    }

    companion object {
        /** Not a real address: nothing is ever sent to it. */
        const val LICENCE_LOGIN = "manager@diamondhouse.example"
        private const val WRONG_CODE = "This licence code is wrong"
        private const val CHANGED = "CHANGED_ELSEWHERE"
        const val NO_INTERNET = "Can't reach the online backup. Check the internet"
        private const val SIGN_IN_AGAIN = "Enter your licence code again to keep syncing"
    }
}
