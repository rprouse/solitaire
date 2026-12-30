package zazen.app

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import zazen.engine.FreeCell
import zazen.engine.GameSession

@RunWith(RobolectricTestRunner::class)
class BoardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `tapping a card moves it and undo brings it back`() {
        var session by mutableStateOf(GameSession(FreeCell, dealNumber = 1))
        compose.setContent {
            ZazenTheme {
                Board(
                    session.state,
                    onCardTap = { pile, count ->
                        val move = FreeCell.suggestMove(session.state, pile, count)
                        session = move?.let(session::play) ?: session
                    },
                )
            }
        }
        // The top card of the first column in deal 1.
        val card = compose.onNodeWithContentDescription("6 of spades", useUnmergedTree = true)
        val start = card.getUnclippedBoundsInRoot()

        card.performClick()
        compose.waitForIdle()
        assertNotEquals(start, card.getUnclippedBoundsInRoot())
        assertEquals(1, session.moveCount)

        session = session.undo()
        compose.waitForIdle()
        assertEquals(start, card.getUnclippedBoundsInRoot())
    }

    /** Saves build/screenshots/board.png for a quick look without a device. */
    @Test
    fun `board renders`() {
        compose.setContent { ZazenTheme { GameScreen() } }
        val file = File("build/screenshots/board.png").apply { parentFile?.mkdirs() }
        file.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
