package rw.diamondhouse

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Expenses, repairs, documents, history and the month reports, through the screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
class RecordsFlowTest : WholeApp() {
    @Test fun addChangeAndRemoveAnExpense() {
        tapIcon("Settings"); tap("Expenses", scroll = true); see("Total expenses"); see("9 expenses"); shot("r50-expenses")
        tap("Add expense"); see("Description"); tap("Save expense"); see("Enter what it was for")
        type("Description", "Window glass"); tap("Save expense"); see("Enter an amount above 0")
        type("Amount", "25000"); type("Reference", "INV-7"); tap("Category", scroll = true); tap("Repairs", scroll = true)
        shot("r51-add-expense"); tap("Save expense")
        see("10 expenses"); tap("Window glass", scroll = true); see("INV-7"); shot("r52-expense")
        tap("Edit expense"); type("Amount", "30000"); tap("Save expense"); see("30,000")
        tap("Remove expense"); slide("Slide to remove"); see("9 expenses")
        tap("Dec 2026"); see("8 expenses"); tap("Water supply", scroll = true); see("Its month is closed, so it can't be changed.")
        app.onNodeWithText("Edit expense").assertDoesNotExist()
        tapIcon("Back"); tap("All"); see("25 expenses"); type("Search name, category or room", "water"); see("3 expenses"); shot("r53-search")
        tapIcon("Back"); tap("Activity history", scroll = true)
        see("Expense removed"); see("Expense changed"); shot("r54-history")
        tap("Expense changed"); see("Window glass · was 25,000, now 30,000 RWF"); shot("r55-change")
    }

    @Test fun reportAndFinishARepair() {
        tapIcon("Settings"); tap("Maintenance", scroll = true); see("3 repairs"); shot("r56-repairs")
        tap("Report a repair"); tap("Save repair"); see("Enter what needs fixing")
        type("Issue", "Broken window"); type("Details", "Ground floor, left side")
        tap("Priority", scroll = true); tap("Urgent", scroll = true); shot("r57-report"); tap("Save repair")
        see("4 repairs"); tap("Broken window"); see("Ground floor, left side")
        tap("Start repair"); see("In progress"); type("Final cost", "40000"); shot("r58-repair")
        tap("Mark complete"); see("Complete"); see("40,000 RWF"); shot("r59-complete")
        tap("Cost"); see("Expense details"); tap("Repair"); see("Repair details"); tapIcon("Back"); tapIcon("Back")
        tap("Open it again"); see("Open"); see("40,000 RWF")
        // A repair reported from a room is already about that room.
        tapIcon("Back"); tapIcon("Back"); tap("Rooms", scroll = true); tap("A12", scroll = true)
        tap("Report a repair", scroll = true); see("What needs fixing?"); see("A12")
    }

    @Test fun addOpenAndRemoveADocument() {
        val file = File(app.activity.cacheDir, "Lease 2027.pdf").apply { writeText("%PDF-1.4 made up") }
        tapIcon("Tenants"); tap("Kivu Studio", scroll = true); tapIcon("Tenant details"); tap("Documents", scroll = true)
        see("No documents yet"); shot("r60-no-documents")
        tap("Add document"); tap("Choose file")
        val asked = shadowOf(app.activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, asked.intent.action)
        app.runOnUiThread { shadowOf(app.activity).receiveResult(asked.intent, Activity.RESULT_OK, Intent().setData(Uri.parse(file.toURI().toString()))) }
        see("Lease 2027"); see("Kivu Studio"); shot("r61-add-document")
        tap("Save document"); see("Kivu Studio · Agreement"); shot("r62-documents")
        val kept = File(app.activity.filesDir, "documents")
        assertEquals("%PDF-1.4 made up", kept.listFiles()!!.single().readText())
        tap("Lease 2027"); see("View agreement"); shot("r63-document")
        // Android's FileProvider does not understand Windows paths.
        if (File.separatorChar == '/') {
            tap("Share"); assertEquals(Intent.ACTION_CHOOSER, shadowOf(app.activity).nextStartedActivity.action)
            tap("Open")
            val opened = shadowOf(app.activity).nextStartedActivity
            assertEquals(Intent.ACTION_VIEW, opened.action)
            assertTrue(opened.data.toString(), opened.data.toString().startsWith("content://"))
        }
        tap("Remove"); slide("Slide to remove"); see("Document removed"); see("No documents yet")
        assertEquals(0, kept.listFiles()!!.size)
    }

    @Test fun homeShowsAnEarlierMonthAndComesBack() {
        see("8,400,000"); tap("January 2027"); see("10,250,000"); shot("r64-period")
        tap("December 2026"); see("Back to January 2027"); see("45 of 45"); shot("r65-home-december")
        tap("Rent status", scroll = true); see("45 of 45 paid"); tapIcon("Back")
        tap("Back to January 2027", scroll = true); see("Record payment"); see("8,400,000")
        tap("January 2027"); tap("Compare months"); see("All amounts in RWF"); shot("r66-compare")
        tap("Rent covered"); shot("r67-covered"); tap("Expenses"); see("9 expenses")
        tap("December 2026"); see("Rent covered"); shot("r68-month"); tap("See expenses", scroll = true); see("8 expenses")
    }

    @Test fun moreHasNoSettingsPage() {
        tapIcon("Settings"); see("Import tenants"); see("Settings")
        tap("Activity history", scroll = true); see("Nothing has been changed yet")
        tapIcon("Archived tenants"); see("No archived tenants"); shot("r70-archived")
    }

    @Test fun swipeTheCardToTheNextTenant() {
        tapIcon("Tenants"); tap("Kivu Studio", scroll = true); see("Last 12 months")
        val place = Regex("""^(\d+) of (\d+)$""")
        fun where(): Int {
            app.waitForIdle()
            val texts = app.onAllNodes(hasText(" of ", substring = true)).fetchSemanticsNodes()
                .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
            return texts.firstNotNullOf { place.find(it)?.groupValues?.get(1)?.toInt() }
        }
        val first = where()
        app.onNodeWithText("Kivu Studio").performTouchInput { swipeLeft(startX = right - 20f, endX = left + 20f) }
        assertEquals(first + 1, where()); shot("r70-next-tenant")
        app.onAllNodes(hasText(" of ", substring = true))[0].performTouchInput { swipeRight(startX = left - 200f, endX = right + 400f) }
        see("Kivu Studio"); assertEquals(first, where())
    }

    @Test fun dueThisWeekOpensAListToRemind() {
        see("Due this week"); tap("Due this week", scroll = true); shot("r70-due-week")
        app.onAllNodesWithText("Remind all", substring = true).onFirst().assertExists()
    }

    @Test fun bellOpensWhatNeedsAttention() {
        tapIcon("Notifications"); see("Needs attention"); see("2 repairs are open"); shot("r71-bell")
        tap("2 repairs are open"); see("Maintenance")
    }

    @Test fun morningNotificationsAskAboutRentAndOpenTheirPage() {
        see("Due this week")
        val house = app.activity.application as DiamondHouseApplication
        val books = kotlinx.coroutines.runBlocking { house.repository.books.first() }
        val nudges = rw.diamondhouse.domain.morningNudges(books, { rw.diamondhouse.ui.components.rwf(it) }, "due", "home")
        // The sample day has nobody due today, one tenant due tomorrow, and six late.
        assertTrue(nudges.none { it.id == 1 })
        assertTrue(nudges.any { it.title.endsWith("rent is due tomorrow") && it.route == "home" })
        assertTrue(nudges.any { it.title == "6 tenants are late" && it.route == "due" })
        shadowOf(house).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        rw.diamondhouse.data.NudgeWorker.show(house, nudges.map { Triple(it.id, it.title to it.text, it.route) })
        val shown = shadowOf(house.getSystemService(android.app.NotificationManager::class.java)).allNotifications
        assertEquals(nudges.size, shown.size)
        // Tapping one opens its page.
        app.runOnUiThread {
            app.activity.onNewIntent(Intent(house, MainActivity::class.java).putExtra(rw.diamondhouse.data.NudgeWorker.OPEN, "due"))
        }
        see("Prepare reminders")
    }
}
