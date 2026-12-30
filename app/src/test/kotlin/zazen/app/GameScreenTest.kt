package zazen.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import zazen.engine.PileId
import zazen.engine.PileKind.TABLEAU

@RunWith(RobolectricTestRunner::class)
class GameScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val viewModel = GameViewModel(RuntimeEnvironment.getApplication())
    private val dealt = viewModel.session

    @Test
    fun `new deals at once when nothing has been played`() {
        show()
        click("New")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertNotEquals(dealt.dealNumber, viewModel.session.dealNumber)
    }

    @Test
    fun `new asks first during a game and cancel keeps it`() {
        playAndAsk()
        val played = viewModel.session
        click("Cancel")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertEquals(played, viewModel.session)
    }

    @Test
    fun `restart goes back to the start of the same deal`() {
        playAndAsk()
        click("Restart")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertEquals(dealt, viewModel.session)
    }

    @Test
    fun `new deal replaces the game`() {
        playAndAsk()
        click("New deal")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertNotEquals(dealt.dealNumber, viewModel.session.dealNumber)
        assertEquals(0, viewModel.session.moveCount)
    }

    private fun playAndAsk() {
        show()
        viewModel.onCardTapped(PileId(TABLEAU, 0), 1)
        compose.waitForIdle()
        click("New")
        compose.onNodeWithText(TITLE).assertIsDisplayed()
        // Saves build/screenshots/dialog.png for a quick look without a device.
        val file = File("build/screenshots/dialog.png").apply { parentFile?.mkdirs() }
        file.outputStream().use {
            compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun show() {
        compose.setContent { ZazenTheme { GameScreen(viewModel) } }
        compose.waitForIdle()
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private companion object {
        const val TITLE = "Leave this game?"
    }
}
