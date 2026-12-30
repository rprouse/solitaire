package zazen.app

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.File
import java.util.PriorityQueue
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import zazen.engine.Card
import zazen.engine.FreeCell
import zazen.engine.GameSession
import zazen.engine.Move
import zazen.engine.PileId
import zazen.engine.PileKind.FOUNDATION
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU
import zazen.engine.SavedGame

@RunWith(RobolectricTestRunner::class)
class GameScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val application: Application = RuntimeEnvironment.getApplication()
    private val viewModel = GameViewModel(application)
    private val dealt = viewModel.session

    @Test
    fun `new deals at once when nothing has been played`() {
        show()
        click("New")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertNotEquals(dealt.dealNumber, viewModel.session.dealNumber)
    }

    @Test
    fun `undo and redo step through the game`() {
        show()
        viewModel.onCardTapped(PileId(TABLEAU, 0), 1)
        compose.waitForIdle()
        val played = viewModel.session

        compose.onNodeWithContentDescription("Redo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.waitForIdle()
        assertEquals(dealt.state, viewModel.session.state)
        compose.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Redo").performClick()
        compose.waitForIdle()
        assertEquals(played, viewModel.session)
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

    @Test
    fun `win dialog waits for the last cards to land`() {
        val won = solvedGame()
        val viewModel = showOneMoveBefore(won)
        assertFalse(viewModel.session.isWon)

        compose.mainClock.autoAdvance = false
        viewModel.play(won.moves.last())
        assertTrue(viewModel.session.isWon)
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Solved").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("Solved").assertIsDisplayed()
    }

    @Test
    fun `running out of moves offers undo`() {
        val stuck = stuckGame()
        val viewModel = showOneMoveBefore(stuck)
        val before = viewModel.session
        compose.onNodeWithText(STUCK_TITLE).assertDoesNotExist()

        viewModel.play(stuck.moves.last())
        compose.waitForIdle()
        compose.onNodeWithText(STUCK_TITLE).assertIsDisplayed()

        click("Undo")
        compose.onNodeWithText(STUCK_TITLE).assertDoesNotExist()
        assertEquals(before, viewModel.session)
    }

    /** Goes through a save, so that the game is only ever reached by real moves. */
    private fun showOneMoveBefore(ending: GameSession): GameViewModel {
        application.getSharedPreferences("game", Context.MODE_PRIVATE)
            .edit().putString("session", SavedGame.encode(ending.undo())).commit()
        val viewModel = GameViewModel(application)
        compose.setContent { ZazenTheme { GameScreen(viewModel) } }
        compose.waitForIdle()
        return viewModel
    }

    /** Plays at random until some deal runs out of moves. */
    private fun stuckGame(): GameSession = (1..200).firstNotNullOf { deal ->
        val random = Random(deal)
        generateSequence(GameSession(FreeCell, deal)) { session ->
            val piles = session.state.piles.keys
            piles.flatMap { from -> piles.map { Move(from, it) } }
                .filter { FreeCell.isLegal(session.state, it) }
                .randomOrNull(random)
                ?.let(session::play)
        }.take(300).firstOrNull { it.isStuck }
    }

    /** Solves a deal by best-first search, preferring tables with more cards home and fewer buried low cards. */
    private fun solvedGame(): GameSession {
        val seen = HashSet<Set<List<Card>>>()
        val queue = PriorityQueue<Pair<Int, GameSession>>(compareBy { it.first })
        queue += 0 to GameSession(FreeCell, dealNumber = 1)
        while (queue.isNotEmpty() && seen.size < 200_000) {
            val session = queue.poll()!!.second
            if (session.isWon) return session
            val piles = session.state.piles
            for ((from, cards) in piles) {
                for (count in 1..cards.size) {
                    if (!FreeCell.canPickUp(session.state, from, count)) break
                    for (to in piles.keys) {
                        val next = session.play(Move(from, to, count)) ?: continue
                        if (seen.add(next.state.piles.values.toSet())) queue += score(next) to next
                    }
                }
            }
        }
        error("No solution found")
    }

    private fun score(session: GameSession): Int {
        val state = session.state
        val home = state.pilesOf(FOUNDATION).values.sumOf { it.size }
        val inCells = state.pilesOf(FREE_CELL).values.count { it.isNotEmpty() }
        val buried = state.pilesOf(TABLEAU).values.sumOf { column ->
            column.indices.count { i -> column.drop(i + 1).any { it.rank > column[i].rank } }
        }
        return buried * 2 + inCells * 2 - home * 3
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
        const val STUCK_TITLE = "No moves left"
    }
}
