package rw.diamondhouse

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.SemanticsMatcher
import androidx.core.view.WindowCompat
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import rw.diamondhouse.ui.ReceiptPdf
import java.io.File

/**
 * Uses the whole app, database included, the way the manager does. Runs on the laptop, no emulator.
 * Pictures of each screen go to app/build/screens.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
class PaymentFlowTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun waitFor(m: SemanticsMatcher) = app.waitUntil(30_000) { app.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
    private fun see(text: String) { waitFor(hasText(text)); app.onAllNodesWithText(text)[0].assertExists() }
    private fun tap(text: String, scroll: Boolean = false) {
        val m = hasText(text) and hasClickAction()
        waitFor(m)
        val node = app.onAllNodes(m)[0]
        if (scroll) node.performScrollTo()
        node.performClick()
        app.waitForIdle()
    }
    private fun tapIcon(name: String) {
        waitFor(hasContentDescription(name))
        app.onAllNodes(hasContentDescription(name))[0].performClick()
        app.waitForIdle()
    }
    private fun shot(name: String) {
        app.waitForIdle()
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        app.runOnUiThread {
            val view = app.activity.window.decorView
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** The PDF writer needs a real Android, so this draws the same page as a picture. */
    private fun drawReceipt(receiptNo: String, name: String) {
        val repository = (app.activity.application as DiamondHouseApplication).repository
        val books = runBlocking { repository.books.first() }
        val page = ReceiptPdf(app.activity, books, books.payment(receiptNo.removePrefix("DH-").toLong())!!)
        val picture = Bitmap.createBitmap((ReceiptPdf.WIDTH * 2).toInt(), page.height * 2, Bitmap.Config.ARGB_8888)
        picture.eraseColor(android.graphics.Color.WHITE)
        page.draw(Canvas(picture).apply { scale(2f, 2f) })
        File("build/screens/$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun recordAPaymentThenReverseIt() {
        see("8,400,000"); shot("01-home")
        tap("Record payment"); see("Choose tenant"); shot("02-choose")
        tap("Kivu Studio", scroll = true); see("Amount received")
        app.onNodeWithContentDescription("Amount received").performTextClearance()
        tap("Save payment"); see("Enter the amount received")
        app.onNodeWithContentDescription("Amount received").performTextInput("100000")
        see("50,000 RWF"); shot("03-record")

        tap("Save payment"); see("Payment saved"); see("DH-12046"); see("50,000 RWF"); shot("04-saved")
        tap("View receipt"); see("January 2027"); shot("05-receipt")
        drawReceipt("DH-12046", "receipt-page")
        tap("Reverse payment"); see("After reversal"); shot("06-reverse")
        tap("Confirm reversal"); see("Reversed"); see("150,000 RWF"); shot("07-reversed")
        drawReceipt("DH-12046", "receipt-page-reversed")
        app.onNodeWithText("Reverse payment").assertDoesNotExist()

        // Back through the receipt and Done lands on Home, with the total as it was.
        tapIcon("Back"); tap("Done"); see("8,400,000")
    }

    @Test fun homeTotalGoesUpWhenAPaymentIsSaved() {
        tapIcon("Tenants"); tap("Kivu Studio", scroll = true); see("Rent by month"); shot("08-tenant")
        app.onAllNodes(hasText("Record payment") and hasClickAction())[0].performClick()
        see("Amount received") // starts at the 150,000 owed
        tap("Save payment"); see("Payment saved"); tap("Done")
        see("Rent by month")
        tapIcon("Home"); see("8,550,000"); see("37 of 45")
    }

    @Test @Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi")
    fun homeHeadingStaysWhileTheCardsScroll() {
        see("8,400,000")
        val before = app.onNodeWithText("Diamond House").getUnclippedBoundsInRoot()
        app.onNodeWithText("Reminders").performScrollTo(); shot("15-home-scrolled")
        app.onNodeWithText("January 2027").assertIsNotDisplayed()
        app.onNodeWithText("Diamond House").assertIsDisplayed()
        assertEquals(before, app.onNodeWithText("Diamond House").getUnclippedBoundsInRoot())
    }

    @Test fun bottomBarMarksTheOpenTab() {
        see("8,400,000")
        listOf("Tenants", "Money", "More", "Home").forEach { name ->
            app.onNode(hasContentDescription(name) and hasClickAction()).performClick()
            app.waitForIdle()
            app.onNode(hasContentDescription(name) and hasClickAction()).assertIsSelected()
            shot("16-tab-$name")
        }
    }

    @Test fun listsFilterByMonth() {
        see("8,400,000"); tap("Payments due", scroll = true); see("2,100,000"); shot("09-due")
        tap("Dec 2026"); see("Nobody owes rent"); tapIcon("Back")
        tap("Rent status", scroll = true); see("36 of 45 paid"); shot("10-status")
        tap("Dec 2026"); see("45 of 45 paid"); tap("Jan 2027"); tap("Partial"); see("1 tenant"); tapIcon("Back")
        tapIcon("Money"); tapIcon("All receipts"); see("Show more"); shot("11-receipts")
        tap("Nov 2026"); see("46 receipts"); see("10,750,000")
        tapIcon("Back"); tapIcon("More"); see("Building")
    }

    @Test fun reminderOpensTheSmsAppWithTheMessage() {
        tapIcon("Tenants"); tap("Nova Print", scroll = true); tap("Remind"); see("1 private message"); shot("12-message")
        tap("Preview messages"); see("1 of 1"); shot("13-preview")
        tap("Open SMS")
        val sent: Intent = shadowOf(app.activity).nextStartedActivity
        assertEquals(Intent.ACTION_SENDTO, sent.action)
        assertTrue(sent.getStringExtra("sms_body")!!.startsWith("Hello Nova Print, your rent balance for room B04 is 250,000 RWF."))
        tap("Finish"); see("1 of 1 opened"); tap("Done"); see("Rent by month")
    }

    @Test @Config(sdk = [34], qualifiers = "w411dp-h914dp-night-xhdpi")
    fun barIconsStayDarkWhenThePhoneIsInDarkMode() {
        see("8,400,000")
        val window = app.activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertTrue(bars.isAppearanceLightStatusBars)
        assertTrue(bars.isAppearanceLightNavigationBars)
        assertFalse(window.isNavigationBarContrastEnforced) // Otherwise Android adds a grey strip.
    }

    @Test fun moneyShowsWhatIsUnpaidForTheChosenMonth() {
        tapIcon("Money"); see("Unpaid"); see("2.1M"); see("18 Jan · MoMo")
        tap("Dec 2026"); see("December 2026 is closed"); shot("17-money-closed")
        tap("Jan 2027"); tap("Unpaid"); see("Payments due")
    }

    @Test fun theCalendarSaysWhichMonthIsClosed() {
        tap("Record payment"); tap("Kivu Studio", scroll = true); tap("Date")
        see("December 2026 is closed. Choose a later day, up to today.")
    }

    @Test fun reminderListNeedsATenant() {
        see("8,400,000"); tap("Reminders", scroll = true); see("0 selected")
        tap("Prepare messages"); see("Choose at least one tenant")
        tap("Select all"); see("9 selected"); see("2,100,000 RWF"); shot("14-reminders")
        tap("Prepare messages"); see("9 private messages")
        app.onNodeWithText("Preview messages").assertIsDisplayed()
    }
}
