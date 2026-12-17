package rw.diamondhouse

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import org.junit.BeforeClass
import org.junit.Rule
import java.io.File

/** What every whole-app test needs: waiting, tapping and taking pictures. */
abstract class WholeApp {
    companion object {
        /** Screen tests never use the real online backup. */
        @BeforeClass @JvmStatic fun noOnlineBackup() { DiamondHouseApplication.cloudUrl = "" }
    }

    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    protected fun waitFor(m: SemanticsMatcher) = app.waitUntil(30_000) { app.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
    protected fun see(text: String) { waitFor(hasText(text)); app.onAllNodesWithText(text)[0].assertExists() }
    protected fun tap(text: String, scroll: Boolean = false) {
        val m = hasText(text) and hasClickAction()
        waitFor(m)
        val node = app.onAllNodes(m)[0]
        if (scroll) node.performScrollTo()
        node.performClick()
        app.waitForIdle()
    }
    protected fun type(field: String, text: String) {
        waitFor(hasContentDescription(field))
        val node = app.onAllNodes(hasContentDescription(field))[0]
        node.performScrollTo(); node.performTextClearance(); node.performTextInput(text)
        app.waitForIdle()
    }
    /** A slide button ignores taps, so this uses the action TalkBack would. */
    protected fun slide(text: String) {
        val m = hasText(text) and hasClickAction()
        waitFor(m)
        app.onAllNodes(m)[0].performSemanticsAction(SemanticsActions.OnClick)
        app.waitForIdle()
    }
    protected fun tapIcon(name: String) {
        waitFor(hasContentDescription(name))
        app.onAllNodes(hasContentDescription(name))[0].performClick()
        app.waitForIdle()
    }
    protected fun shot(name: String) {
        app.waitForIdle()
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        app.runOnUiThread {
            val view = app.activity.window.decorView
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
