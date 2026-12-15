package rw.diamondhouse

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.work.Configuration
import androidx.work.WorkManager
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
        tap("Sign in"); see("Enter your email and password")
        type("Email", "manager@example.com"); type("Password", "wrong"); tap("Sign in"); see("The email or password is wrong"); shot("51-wrong-password")
        runBlocking { house.repository.seedIfEmpty(); server.save("lost phone", house.repository.copyOut().json.replace("Luna Design", "Saved Design"), tenants = 45) }
        app.onAllNodes(hasContentDescription("Password"))[0].performTextInput("x")
        tap("Show password"); tap("Hide password")
        app.onAllNodes(hasContentDescription("Password"))[0].performTextClearance(); type("Password", "right"); tap("Sign in")
        see("Online backup"); see("Copies kept online"); shot("52-sample-with-copy")
        tap("Get my building"); see("Use this copy?"); shot("53-use-copy"); tap("Yes, use this copy")
        see("Backed up"); shot("54-home-backed-up")
        tap("Backed up"); see("Up to date"); shot("55-backup"); tapIcon("Back")
        tapIcon("Manager account"); see("manager@example.com"); shot("56-account")
        server.save("other phone", server.saved.last().data)
        tap("Online backup"); tap("Back up now"); see("Which building is right?"); shot("57-choose")
        tap("Keep this phone's building")
        try { see("Up to date") } catch (e: Throwable) { throw AssertionError("${house.backup.state.value} ${server.faults}", e) }
        tapIcon("Back"); tap("Sign out")
        tap("Yes, sign out"); see("Not signed in")
    }
}
