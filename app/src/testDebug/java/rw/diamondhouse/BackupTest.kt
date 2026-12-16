package rw.diamondhouse

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import rw.diamondhouse.data.Backup
import rw.diamondhouse.data.BackupStep
import rw.diamondhouse.data.Cloud
import rw.diamondhouse.data.EntryRefused
import rw.diamondhouse.data.Repository
import rw.diamondhouse.data.Settings
import rw.diamondhouse.data.db.DhDatabase
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.domain.TenantDraft
import java.time.LocalDate

/** The online backup against a pretend Supabase, with a real database on the phone's side. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupTest {
    private val context: android.app.Application = ApplicationProvider.getApplicationContext()
    private val settings = Settings(context)
    private val repository by lazy { Repository(DhDatabase.open(context), settings) }
    private val server = PretendSupabase()
    private fun phone() = Backup(context, repository, settings, Cloud(server.url, "key"), CoroutineScope(SupervisorJob() + Dispatchers.IO)) {}
    private val backup by lazy { phone() }
    private val step get() = backup.state.value.step

    @After fun stop() = server.close()

    private fun draft(name: String, room: String) =
        TenantDraft(name, rooms = room, rent = 100_000, dueDay = 5, start = LocalDate.now().withDayOfMonth(1), end = LocalDate.now().plusYears(1))
    private fun names() = runBlocking { repository.books.first().tenants.map { it.name }.sorted() }
    private suspend fun realBuilding() {
        repository.seedIfEmpty()
        repository.importTenants(listOf(draft("Shop One", "A1"), draft("Shop Two", "A2")), listOf("A3"), replaceSample = true)
    }
    private suspend fun refused(message: String, block: suspend () -> Unit) {
        try { block() } catch (e: EntryRefused) { assertEquals(message, e.message); return }
        fail("Should have been refused: $message")
    }

    @Test fun aCopyPutsEveryTableBackExactly() = runBlocking {
        repository.seedIfEmpty()
        val before = repository.copyOut()
        assertEquals(45, before.tenants)
        assertEquals(127, before.payments)
        val tenant = repository.books.first().tenants.first().id
        val receipt = repository.recordPayment(tenant, 5_000, LocalDate.of(2027, 1, 19), PayMethod.Cash)
        assertNotEquals(before.digest, repository.copyOut().digest)
        repository.replaceWith(before.json)
        assertEquals(before.json, repository.copyOut().json)
        // Receipt numbers carry on from the last one in the copy.
        settings.setSampleMode(true)
        assertEquals(receipt, repository.recordPayment(tenant, 5_000, LocalDate.of(2027, 1, 19), PayMethod.Cash))
    }

    @Test fun aBadCopyChangesNothing() = runBlocking {
        repository.seedIfEmpty()
        val before = repository.copyOut()
        refused("This copy was made by a newer version of the app. Update the app first.") { repository.replaceWith("""{"schema":99}""") }
        try { repository.replaceWith(before.json.replace("\"payments\":[{", "\"payments\":[{\"nonsense\":1,")); fail("Should fail") } catch (_: android.database.SQLException) { }
        assertEquals(before.json, repository.copyOut().json)
        assertTrue(settings.sampleMode.value)
    }

    @Test fun onlyTheRealBuildingIsSentAndOnlyWhenItChanged() = runBlocking {
        repository.seedIfEmpty()
        refused("This licence code is wrong") { backup.signIn("manager@diamondhouse.example", "wrong") }
        assertEquals(BackupStep.SignedOut, step)
        backup.signIn("manager@diamondhouse.example", "right")
        assertEquals(BackupStep.Sample, step)
        assertTrue(server.saved.isEmpty())
        realBuilding()
        assertTrue(backup.sync()); assertEquals(BackupStep.Saved, step)
        assertEquals(1L, server.saved.single().revision); assertEquals(2, server.saved.single().tenants)
        backup.sync(); backup.sync(lookOnline = true)
        assertEquals(1L, server.saved.single().revision)
        repository.addRoom("B1"); backup.sync()
        assertEquals(2L, server.saved.single().revision)
        assertTrue("B1" in server.saved.single().data)
    }

    @Test fun aChangeMadeOfflineIsSentLater() = runBlocking {
        realBuilding(); backup.signIn("manager@diamondhouse.example", "right"); assertEquals(BackupStep.Saved, step)
        server.offline = true
        repository.addRoom("B1")
        assertEquals(false, backup.sync()); assertEquals(BackupStep.Waiting, step)
        assertEquals("Can't reach the online backup. Check the internet", backup.state.value.problem)
        server.offline = false
        // The app was closed meanwhile: a new start signs in with what was kept.
        val restarted = phone()
        assertTrue(restarted.sync()); assertEquals(BackupStep.Saved, restarted.state.value.step)
        assertTrue("B1" in server.saved.last().data)
    }

    @Test fun anotherPhonesCopyIsNeverOverwrittenWithoutAsking() = runBlocking {
        realBuilding(); backup.signIn("manager@diamondhouse.example", "right")
        val mine = repository.copyOut().json
        server.save("other", mine.replace("Shop Two", "Shop Three"))
        backup.sync(lookOnline = true); assertEquals(BackupStep.Choose, step)
        // Nothing changed here, but the question stays.
        backup.sync(); assertEquals(BackupStep.Choose, step)
        repository.addRoom("B1"); backup.sync()
        assertEquals(BackupStep.Choose, step)
        assertEquals(2, server.saved.size)
        backup.sync(); assertEquals(BackupStep.Choose, step)
        backup.keepThisPhone(); assertEquals(BackupStep.Saved, step)
        assertEquals(listOf("other", backup.device), server.saved.map { it.device })
        // Changed their mind: the other copy is still there, and what was on this phone is kept too.
        backup.restore(2)
        assertEquals(listOf("Shop One", "Shop Three"), names())
        assertEquals(BackupStep.Saved, step)
        assertTrue(server.saved.any { it.keep && "B1" in it.data })
        assertTrue("Shop Three" in server.saved.last().data)
    }

    @Test fun aNewPhoneGetsTheBuilding() = runBlocking {
        realBuilding(); val building = repository.copyOut().json
        // A fresh phone, still showing the sample building.
        repository.replaceWith(building.replace("Shop One", "Old")); settings.setSampleMode(true)
        server.save("lost phone", building, tenants = 2)
        backup.signIn("manager@diamondhouse.example", "right")
        assertEquals(BackupStep.Sample, step); assertEquals(1, backup.state.value.copies.size)
        backup.restore(1)
        assertEquals(listOf("Shop One", "Shop Two"), names())
        assertEquals(false, settings.sampleMode.value)
        assertEquals(BackupStep.Saved, step); assertEquals(1, server.saved.size)
        repository.addRoom("C1"); backup.sync(); assertEquals(BackupStep.Saved, step); assertEquals(2L, server.saved.last().revision)
    }

    @Test fun whenTheLoginEndsTheRecordsStay() = runBlocking {
        realBuilding(); backup.signIn("manager@diamondhouse.example", "right")
        server.loginEnded = true
        val restarted = phone(); repository.addRoom("B1")
        assertTrue(restarted.sync()); assertEquals(BackupStep.SignedOut, restarted.state.value.step)
        assertEquals("Enter your licence code again to keep syncing", restarted.state.value.problem)
        assertEquals(listOf("Shop One", "Shop Two"), names())
        server.loginEnded = false
        restarted.signIn("manager@diamondhouse.example", "right"); assertEquals(BackupStep.Saved, restarted.state.value.step)
        restarted.signOut(); assertEquals(BackupStep.SignedOut, restarted.state.value.step)
    }
}
