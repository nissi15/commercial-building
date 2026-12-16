package rw.diamondhouse

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.work.Configuration
import androidx.work.WorkManager
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import rw.diamondhouse.data.BackupStep

/** Signing in and using the online backup through the screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
class BackupFlowTest : WholeApp() {
    companion object {
        private lateinit var server: PretendSupabase
        @BeforeClass @JvmStatic fun start() {
            server = PretendSupabase()
            DiamondHouseApplication.cloudUrl = server.url; DiamondHouseApplication.cloudKey = "key"
        }
        @AfterClass @JvmStatic fun stop() { server.close(); DiamondHouseApplication.cloudUrl = "" }
    }
    private fun type(field: String, text: String) { waitFor(hasContentDescription(field)); app.onAllNodes(hasContentDescription(field))[0].performTextInput(text) }

    @Test fun signInAndGetTheBuildingBack() {
        val house = app.activity.application as DiamondHouseApplication
        // Robolectric doesn't start it the way a phone does.
        app.runOnUiThread { WorkManager.initialize(house, Configuration.Builder().build()) }
        see("Owner & manager"); shot("50-welcome")
        tap("Continue"); see("Enter your licence code")
        type("Licence code", "wrong"); tap("Continue"); see("This licence code is wrong"); shot("51-wrong-code")
        runBlocking { house.repository.seedIfEmpty(); server.save("lost phone", house.repository.copyOut().json.replace("Luna Design", "Saved Design"), tenants = 45) }
        // The code is in capitals. Small letters and a space are fine.
        app.onAllNodes(hasContentDescription("Licence code"))[0].performTextClearance(); type("Licence code", "right 1"); tap("Continue")
        see("Get my building"); shot("52-sample-with-copy")
        app.onNode(hasText("Get my building") and hasClickAction()).performClick()
        see("Use this copy?"); shot("53-use-copy"); tap("Yes, use this copy")
        see("Synced"); shot("54-home-synced")
        tapIcon("More"); see("Sync"); shot("55-more-synced")
        val before = server.saved.last().revision
        tap("Sync"); see("Off. Kept on this phone only"); shot("55b-more-off")
        runBlocking { house.repository.addRoom("Z1"); house.backup.sync(lookOnline = true) }
        assertEquals(before, server.saved.last().revision)
        tap("Sync"); app.waitUntil(10_000) { server.saved.last().revision == before + 1 }
        tapIcon("Account"); see("Licence code entered"); see("Older copies"); shot("56-account")
        server.save("other phone", server.saved.last().data)
        runBlocking { house.backup.sync(lookOnline = true) }
        tap("Which building is right?"); see("Keep this phone's building"); shot("57-choose")
        tap("Keep this phone's building"); see("Remove licence code")
        try { app.waitUntil(10_000) { house.backup.state.value.step == BackupStep.Saved } } catch (e: Throwable) { throw AssertionError("${house.backup.state.value} ${server.faults}", e) }
        tap("Remove licence code")
        tap("Yes, remove it"); see("No licence code yet")
    }
}
