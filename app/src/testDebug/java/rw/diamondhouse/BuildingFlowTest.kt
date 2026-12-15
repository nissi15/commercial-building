package rw.diamondhouse

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import rw.diamondhouse.domain.label
import java.io.File
import java.time.YearMonth
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Setting up the building through the screens, with made-up tenants. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
class BuildingFlowTest : WholeApp() {
    private fun type(field: String, text: String) {
        waitFor(hasContentDescription(field))
        val node = app.onAllNodes(hasContentDescription(field))[0]
        node.performScrollTo(); node.performTextClearance(); node.performTextInput(text)
        app.waitForIdle()
    }

    /** Types a room under the open Rooms line, instead of choosing a vacant one. */
    private fun typeRoom(code: String) {
        type("New room", code); tap("Add room ${code.uppercase()}", scroll = true)
    }

    @Test fun addEditAndArchiveATenant() {
        tapIcon("Tenants"); tapIcon("New tenant"); see("Business and contact"); shot("20-new-tenant")
        tap("Add tenant"); see("Enter the tenant's name")
        type("Business", "Hill Cafe"); tap("Add tenant"); see("Choose the room")
        // A4 is the same room as A04, and it is rented.
        tap("Rooms", scroll = true); typeRoom("a4"); see("Room A04 is already rented by Bora Books"); shot("41-rooms-open")
        tap("D12", scroll = true)
        type("Monthly rent", "120000"); type("Due day", "5")
        type("New room", "e5"); tap("Add tenant"); see("Tap Add room E5, or clear it"); type("New room", "")
        tap("Add tenant"); see("Rent by month"); see("Room D12"); see("120,000")
        tapIcon("Tenant details"); see("Edit tenant"); shot("21-details")
        tap("Edit tenant"); type("Phone", "0751"); see("Start with 072, 073, 078 or 079. For another country, start with +")
        type("Phone", "078 12"); see("5 of 10 digits"); tap("Save changes"); see("Check the phone number, or leave it empty")
        type("Phone", "0780000009"); tap("Save changes"); see("0780000009")
        tap("Change rent"); type("New rent", "90000"); see("90,000 RWF"); tap("Save change"); see("Enter a reason")
        type("Reason", "Agreed"); shot("22-change-rent"); tap("Save change")
        tap("Agreement"); see("Rent changes"); see("Rent 90,000"); shot("23-agreement")
        tap("End agreement"); see("Was ending"); shot("24-end"); tapIcon("Back")
        tap("Renew agreement"); see("New end date"); shot("25-renew"); tapIcon("Back"); tapIcon("Back")
        tap("Archive tenant"); see("Still owed")
        app.onAllNodes(hasText("Archive tenant") and hasClickAction())[0].performClick()
        see("This tenant still owes 90,000 RWF")
    }

    @Test fun roomsAndAgreements() {
        see("8,400,000"); tap("Vacant rooms"); see("48 rooms · 3 vacant"); see("D10"); shot("26-rooms-vacant")
        tap("All"); see("A01"); shot("27-rooms"); tapIcon("Add room"); type("Room", "E1"); tap("Save room")
        see("49 rooms · 4 vacant"); tap("E1", scroll = true); see("Free to rent"); shot("28-room")
        tap("Remove room"); see("48 rooms · 3 vacant")
        app.onNode(hasContentDescription("Back")).performScrollTo(); tapIcon("Back")
        tapIcon("More"); tap("Agreements"); see("45 agreements"); shot("29-agreements")
        tap("To renew"); see("Nothing to renew")
    }

    @Test fun endAnAgreementAndUndoIt() {
        tapIcon("Tenants"); tap("Kivu Studio", scroll = true); tap("View agreement", scroll = true)
        tap("End agreement"); see("Was ending"); tap("End agreement"); see("End the agreement with Kivu Studio on 19 Jan 2027?"); shot("37-confirm-end")
        tap("Yes, end it"); see("Agreement ended"); see("Ends today"); see("Vacant from 20 Jan 2027"); see("150,000 RWF"); shot("38-ended")
        tap("Done"); see("Undo ending"); see("Ends today"); shot("39-ending-agreement")
        tap("Undo ending"); see("Active"); see("End agreement")
    }

    @Test fun remindInBothApps() {
        tapIcon("Tenants"); tap("Kivu Studio", scroll = true); tap("Remind", scroll = true)
        tap("Preview messages"); tap("Both"); see("Open WhatsApp"); see("Open SMS"); shot("40-both")
        tap("Open SMS"); see("Open SMS again"); see("Open WhatsApp"); tap("Finish"); see("1 of 1 opened")
    }

    @Test fun importFromWordThenCloseAMonth() {
        tapIcon("More"); tap("Import tenants", scroll = true); see("Your payment list"); shot("30-import")
        // Rent from last month, so there is a finished month to close.
        val last = YearMonth.now().minusMonths(1)
        tap("Rent starts"); tap(last.label())
        tap("Choose Word file")
        val asked = shadowOf(app.activity).nextStartedActivityForResult
        app.runOnUiThread { shadowOf(app.activity).receiveResult(asked.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(wordFile()))) }
        see("Check the list"); see("1 of 3 ready"); shot("31-review")
        tap("Check 2 rows first"); see("Amount says \"500,00frw\""); shot("32-row")
        tap("This is correct"); see("Choose the room")
        tap("Rooms", scroll = true); see("A7"); typeRoom("a01"); see("Room A1 is also on row 1")
        typeRoom("a2"); tap("This is correct"); see("Enter the monthly rent")
        type("Monthly rent", "500000"); type("Already owed", "20000"); tap("This is correct"); see("2 of 3 ready")
        tap("Market Office"); tap("Leave out"); see("All checked")
        tap("Import 2 tenants"); see("750,000 RWF"); see("20,000 RWF"); shot("33-confirm")
        tap("Yes, import 2 tenants"); see("2 tenants · 2 rooms vacant"); see("1,020,000"); shot("34-tenants")

        tapIcon("More"); tap("Close ${last.label()}"); see("Open"); shot("35-close-month")
        app.onAllNodes(hasText("Close ${last.label()}") and hasClickAction())[0].performClick()
        see("Closed"); shot("36-closed")
    }

    private fun wordFile(): File {
        val rows = listOf(
            listOf("NO", "ROOMS", "NAMES", "COMPANY NAME", "TEL NUMBERS", "AMOUNT", "TIN NUMBERS", "MUS PAY ON"),
            listOf("1", "A1", "Sample One", "Lake Studio", "0780000001", "250,000frw", "100", "5/12"),
            listOf("2", "", "Sample Two", "Garden Print", "0780000002", "500,00frw", "", "20/12"),
            listOf("3", "B9", "Sample Three", "Market Office", "0780000003", "180,000frw", "", "15/15"),
            listOf("4", "A7", "STOCK", "", "", "", "", ""),
        )
        val xml = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body><w:tbl>" +
            rows.joinToString("") { r -> "<w:tr>" + r.joinToString("") { "<w:tc><w:p><w:r><w:t>$it</w:t></w:r></w:p></w:tc>" } + "</w:tr>" } +
            "</w:tbl></w:body></w:document>"
        return File(app.activity.cacheDir, "list.docx").apply {
            ZipOutputStream(outputStream()).use { it.putNextEntry(ZipEntry("word/document.xml")); it.write(xml.toByteArray()) }
        }
    }
}
