package rw.diamondhouse

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import rw.diamondhouse.data.EntryRefused
import rw.diamondhouse.data.Repository
import rw.diamondhouse.data.Settings
import rw.diamondhouse.data.db.DhDatabase
import rw.diamondhouse.data.db.ExpenseEntity
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.data.db.Priority
import rw.diamondhouse.data.db.RentChangeKind
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.LeaseState
import rw.diamondhouse.domain.TenantDraft
import rw.diamondhouse.domain.label
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/** The rules for changing tenants, rooms, rent and months, against a real database. Today is 19 January 2027. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BuildingRulesTest {
    private val context: android.app.Application = ApplicationProvider.getApplicationContext()
    private val settings = Settings(context)
    private val repository by lazy { Repository(DhDatabase.open(context), settings) }
    private val jan = YearMonth.of(2027, 1)
    private val feb = YearMonth.of(2027, 2)
    private val today = LocalDate.of(2027, 1, 19)

    private fun books(): Books = runBlocking { repository.books.first() }
    private fun act(block: suspend Repository.() -> Unit) = runBlocking { repository.block() }
    private fun refused(message: String, block: suspend Repository.() -> Unit) {
        try {
            act(block)
        } catch (e: EntryRefused) {
            assertEquals(message, e.message)
            return
        }
        fail("Should have been refused: $message")
    }
    private fun draft(name: String, rooms: String, rent: Long = 100_000, start: LocalDate = LocalDate.of(2027, 1, 1), debt: Long = 0) =
        TenantDraft(name, rooms = rooms, rent = rent, dueDay = 5, start = start, end = LocalDate.of(2027, 12, 31), openingDebt = debt)
    private fun id(name: String) = books().tenants.first { it.name == name }.id

    @Test fun aNewTenantGetsARoomAndOwesRent() {
        act { seedIfEmpty(); addTenant(draft("New Shop", "d12, e1", debt = 30_000)) }
        val b = books()
        val t = b.tenants.first { it.name == "New Shop" }
        assertEquals("D12, E1", t.room)
        assertEquals(130_000L, t.balance)
        assertTrue("E1" in b.rooms && "E1" !in b.vacant && "D12" !in b.vacant)
        // Old debt belongs to the first month, not to the closed ones before it.
        assertEquals(0L, b.months.first { it.month == YearMonth.of(2026, 12) }.outstanding)
        refused("Room D12 is already rented by New Shop") { addTenant(draft("Other", "D12")) }
        refused("December 2026 is closed. This can start from January 2027") { addTenant(draft("Early", "E2", start = LocalDate.of(2026, 12, 1))) }
    }

    @Test fun editingMovesRoomsButNotClosedMonths() {
        act { seedIfEmpty() }
        val kivu = id("Kivu Studio")
        val d = draft("Kivu Studio Ltd", "D12", start = LocalDate.of(2026, 11, 1)).copy(phone = "0780000001", tin = "123")
        act { editTenant(kivu, d) }
        val b = books()
        assertEquals("D12", b.tenant(kivu)!!.room)
        assertTrue("A12" in b.vacant)
        assertEquals("123", b.details(kivu)!!.tin)
        assertEquals(350_000L, b.tenant(kivu)!!.monthlyRent) // the form's rent is not used when editing
        refused("December 2026 is closed. This can start from January 2027") { editTenant(kivu, d.copy(openingDebt = 5)) }
    }

    @Test fun rentChanges() {
        act { seedIfEmpty() }
        val kivu = id("Kivu Studio") // rent 350,000; paid 200,000 in January
        refused("December 2026 is closed. This can start from January 2027") { changeRent(kivu, YearMonth.of(2026, 12), RentChangeKind.Waive, 0, "x") }
        refused("Enter a reason") { changeRent(kivu, jan, RentChangeKind.Waive, 0, " ") }
        refused("Enter a discount up to 350,000 RWF") { changeRent(kivu, jan, RentChangeKind.Discount, 400_000, "x") }
        act { changeRent(kivu, jan, RentChangeKind.Discount, 50_000, "Broken door") }
        assertEquals(100_000L, books().tenant(kivu)!!.balance)
        assertEquals(350_000L, books().tenant(kivu)!!.monthlyRent)
        act { changeRent(kivu, jan, RentChangeKind.NewRent, 250_000, "New deal") }
        assertEquals(0L, books().tenant(kivu)!!.balance)
        act { changeRent(kivu, feb, RentChangeKind.Pause, 0, "Repairs") }
        refused("Rent is already paused in March 2027") { changeRent(kivu, feb.plusMonths(1), RentChangeKind.Pause, 0, "x") }
        assertEquals(0L, books().statement(kivu)!!.line(feb)!!.charged)
        act { removeRentChange(books().rentChanges(kivu).first { it.kind == RentChangeKind.Pause }.id) }
        assertEquals(250_000L, books().statement(kivu)!!.line(feb)!!.charged)
        // The closed months kept their rent all along.
        assertEquals(350_000L, books().statement(kivu)!!.line(YearMonth.of(2026, 12))!!.charged)
    }

    @Test fun endRenewAndArchive() {
        act { seedIfEmpty() }
        val arrow = id("Arrow") // paid in full
        act { endAgreement(arrow, LocalDate.of(2027, 1, 10)) }
        assertEquals(LeaseState.Ended, books().tenant(arrow)!!.state)
        val room = books().tenant(arrow)!!.room
        assertTrue(room in books().vacant)
        refused("Choose a date after the current end date") { renew(arrow, LocalDate.of(2027, 1, 5), feb) }
        act { renew(arrow, LocalDate.of(2028, 12, 31), feb.plusMonths(1)) }
        // February was skipped, so it has no rent.
        assertEquals(listOf(0L, 225_000L), listOf(feb, feb.plusMonths(1)).map { books().statement(arrow)!!.line(it)!!.charged })
        act { archiveTenant(arrow) }
        assertNull(books().tenant(arrow))
        assertTrue(room in books().vacant)
        assertEquals(3, books().paymentsOf(arrow).size)
        act { restoreTenant(arrow) }
        assertEquals(LeaseState.EndsSoon, books().tenant(arrow)!!.state) // its last day is today
        val kivu = id("Kivu Studio")
        refused("This tenant still owes 150,000 RWF") { archiveTenant(kivu) }
    }

    @Test fun endingCanBeUndone() {
        act { seedIfEmpty() }
        val kivu = id("Kivu Studio")
        val end = books().agreement(kivu)!!.end
        act { endAgreement(kivu, today) }
        assertEquals(0L, books().statement(kivu)!!.line(feb)?.charged ?: 0L)
        act { undoEnding(kivu) }
        assertEquals(end, books().agreement(kivu)!!.lastDay)
        assertEquals(350_000L, books().statement(kivu)!!.line(feb)!!.charged)
        // Once the room is promised to someone else, the old agreement can't come back.
        act { endAgreement(kivu, today); addTenant(draft("Next", "A12", start = feb.atDay(1))) }
        assertEquals("Kivu Studio", books().roomRows.first { it.code == "A12" }.tenant!!.name)
        refused("Room A12 is already rented by Next") { undoEnding(kivu) }
    }

    @Test fun oneRoomWrittenTwoWays() {
        act { seedIfEmpty() }
        refused("Room A04 is already rented by Bora Books") { addTenant(draft("Other", "a4")) }
        refused("Room D10 already exists") { addRoom("d010") }
        act { addTenant(draft("New Shop", "E01, e 1")); addRoom("E2") }
        assertEquals("E01", books().tenants.first { it.name == "New Shop" }.room)
        assertTrue("D12" !in books().rentedFrom(today) && books().rentedFrom(today)["A04"] == "Bora Books")
        assertEquals(50, books().rooms.size)
    }

    @Test fun rooms() {
        act { seedIfEmpty(); addRoom(" e5 (P)") }
        assertTrue("E5(p)" in books().vacant)
        refused("Room E5(p) already exists") { addRoom("E5(p)") }
        refused("Room A12 has been rented, so it stays in the records") { removeRoom("A12") }
        act { removeRoom("E5(p)") }
        assertTrue("E5(p)" !in books().rooms)
    }

    @Test fun importReplacesTheSampleAndMonthsCloseInOrder() {
        act { seedIfEmpty() }
        val now = YearMonth.now()
        val start = now.minusMonths(2).atDay(1)
        val two = listOf(draft("One", "A1", start = start), draft("Two", "A1", start = start)).map { it.copy(end = now.plusYears(1).atDay(1)) }
        // If one tenant can't be saved, nothing changes and the sample building is still there.
        refused("Room A1 is already rented by One") { importTenants(two, emptyList(), replaceSample = true) }
        assertTrue(settings.sampleMode.value)
        assertEquals(45, books().tenants.size)

        act { importTenants(listOf(two[0], two[1].copy(rooms = "A10")), listOf("A2"), replaceSample = true) }
        val b = books()
        assertEquals(listOf("One", "Two"), b.tenants.map { it.name })
        assertEquals(listOf("A1", "A2", "A10"), b.rooms)
        assertEquals(LocalDate.now(), b.today)
        assertEquals(0, b.payments.size)
        assertEquals(300_000L, b.tenants[0].balance)
        act { recordPayment(b.tenants[0].id, 50_000, start, PayMethod.Cash) }
        assertEquals("DH-0001", books().payments[0].receiptNo)

        val (first, second) = now.minusMonths(2) to now.minusMonths(1)
        refused("Close ${first.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK)} ${first.year} first") { closeMonth(second) }
        act { closeMonth(first); closeMonth(second) }
        assertNull(books().nextToClose)
        assertEquals(true, books().payments[0].closed)
        try { act { closeMonth(now) }; fail() } catch (_: EntryRefused) { }
        // Once real tenants are in, the sample building never comes back.
        act { seedIfEmpty() }
        assertEquals(2, books().tenants.size)
    }

    @Test fun expensesAndRepairs() {
        val now = YearMonth.from(today)
        act { addRoom("A1") }
        act { saveExpense(ExpenseEntity(0, " Water ", "Utilities", "Shared areas", today, 5_000)) }
        refused("The date can't be in the future") { saveExpense(ExpenseEntity(0, "Water", "Utilities", "A1", today.plusDays(1), 5_000)) }
        refused("Enter an amount above 0") { saveExpense(ExpenseEntity(0, "Water", "Utilities", "A1", today, 0)) }
        val water = books().expenses.single()
        assertEquals("Water", water.name)
        act { saveExpense(water.copy(amount = 7_000)) }
        assertEquals(7_000L, books().current.expenses)
        assertEquals("Water · was 5,000, now 7,000 RWF", books().history.first().detail)

        act { saveRepair(0, "Tap", "A1", Priority.Urgent, "Leaks") }; act { saveRepair(0, "Door", "A1", Priority.High, "") }
        val tap = books().repairs.first()
        assertEquals("Tap", tap.title)
        assertEquals(2, books().openRepairs)
        act { startRepair(tap.id) }; act { completeRepair(tap.id, 3_000) }; act { completeRepair(tap.id, 3_000) }
        assertEquals(10_000L, books().current.expenses)
        assertEquals("Tap", books().costOf(tap.id)!!.name)
        // Opening it again and finishing again does not count the cost twice.
        act { reopenRepair(tap.id) }; act { completeRepair(tap.id, 3_000) }
        assertEquals(10_000L, books().current.expenses)
        assertEquals(listOf("Door", "Tap"), books().repairs.map { it.title })
        act { removeExpense(books().costOf(tap.id)!!.id) }
        assertEquals(7_000L, books().current.expenses)

        // An old expense makes its month appear, and a closed month is locked.
        val before = now.minusMonths(2)
        act { saveExpense(ExpenseEntity(0, "Paint", "Repairs", "A1", before.atDay(3), 1_000)) }
        assertEquals(before, books().months.first().month)
        val paint = books().expenses.first { it.name == "Paint" }
        act { closeMonth(before) }
        refused("${before.label()} is closed, so it can't be changed") { removeExpense(paint.id) }
        refused("${before.label()} is closed, so it can't be changed") { saveExpense(paint.copy(spentOn = today)) }
        refused("${before.minusMonths(1).label()} is closed, so it can't be changed") { saveExpense(water.copy(id = 0, spentOn = before.minusMonths(1).atDay(1))) }
    }

    /** A phone with the first version keeps its records after the update. */
    @Test fun updatingTheAppKeepsTheRecords() {
        val file = context.getDatabasePath("diamond-house.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/rw.diamondhouse.data.db.DhDatabase/1.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val tables = schema.getJSONArray("entities")
            for (i in 0 until tables.length()) {
                val t = tables.getJSONObject(i)
                val name = t.getString("tableName")
                db.execSQL(t.getString("createSql").replace("\${TABLE_NAME}", name))
                val indices = t.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", name))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO tenants (id, name, contactName, phone, channel, archived) VALUES (1, 'Kept', 'A', '0780000001', 'Sms', 0)")
            db.execSQL("INSERT INTO agreements (id, tenantId, monthlyRent, dueDay, start, `end`, openingDebt, openingCredit) VALUES (1, 1, 100000, 5, '2027-01-01', '2027-12-31', 0, 0)")
            db.execSQL("INSERT INTO expenses (id, name, category, area, spentOn, amount) VALUES (1, 'Water', 'Utilities', 'Shared areas', '2027-01-02', 5000)")
            db.version = 1
        }
        val t = books().tenants.single()
        assertEquals(listOf("Kept", "0780000001"), listOf(t.name, t.phone))
        assertEquals(100_000L, t.balance)
        assertEquals("", books().details(1)!!.tin)
        assertEquals("Water" to "", books().expenses.single().let { it.name to it.reference })
        assertEquals(0, books().documents.size)
        assertEquals(today, books().today)
    }
}
