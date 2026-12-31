package zazen.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import java.io.File
import org.junit.Assert.assertEquals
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
import zazen.engine.GameState
import zazen.engine.Move
import zazen.engine.PileId
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU
import zazen.engine.Suit.DIAMONDS
import zazen.engine.Suit.HEARTS
import zazen.engine.Suit.SPADES

@RunWith(RobolectricTestRunner::class)
class BoardTest {
    @get:Rule
    val compose = createComposeRule()

    private val haptics = RecordingHaptics()
    private var session by mutableStateOf(GameSession(FreeCell, dealNumber = 1))

    @Test
    fun `tapping a card moves it and undo brings it back`() {
        showBoard()
        val start = center(SIX_OF_SPADES)

        node(SIX_OF_SPADES).performClick()
        compose.waitForIdle()
        assertNotEquals(start, center(SIX_OF_SPADES))
        assertEquals(1, session.moveCount)

        session = session.undo()
        compose.waitForIdle()
        assertEquals(start, center(SIX_OF_SPADES))
    }

    @Test
    fun `a tapped card that cannot move shakes and settles`() {
        showBoard()
        // Buried under cards that don't form a run with it.
        val card = "Jack of diamonds"
        val start = center(card)
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { click(start - Offset(0f, cardCenter().y * 0.8f)) }

        val offsets = (1..30).map {
            compose.mainClock.advanceTimeBy(16)
            center(card).x - start.x
        }
        assertTrue("$offsets", offsets.any { it > 2f } && offsets.any { it < -2f })

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(start, center(card))
        assertEquals(0, session.moveCount)
        assertTrue(haptics.felt.isEmpty())
    }

    @Test
    fun `dragging a card moves it to the pile under it`() {
        showBoard()
        // Tapping would choose the first free cell, so the third proves the drop counted.
        val cell = PileId(FREE_CELL, 2)
        val target = compose.runOnIdle { layout().pileOrigin(cell) + cardCenter() }

        dragTo(center(SIX_OF_SPADES), target)
        assertEquals(listOf(Haptics.PickUp), haptics.felt)
        assertNear(target, highlight().fetchSemanticsNode().boundsInRoot.center)
        release()
        highlight().assertDoesNotExist()

        assertEquals(listOf(Haptics.PickUp, Haptics.Place), haptics.felt)
        assertEquals(listOf(Card(6, SPADES)), session.state[cell])
        assertNear(target, center(SIX_OF_SPADES))
    }

    @Test
    fun `an illegal drop springs back`() {
        showBoard()
        val start = center(SIX_OF_SPADES)

        dragTo(start, center("9 of clubs"))
        assertNear(center("9 of clubs"), center(SIX_OF_SPADES))
        highlight().assertDoesNotExist()
        release()

        assertEquals(0, session.moveCount)
        assertEquals("nothing was placed", listOf(Haptics.PickUp), haptics.felt)
        assertNear(start, center(SIX_OF_SPADES))
    }

    @Test
    fun `a run is dragged together`() {
        session = GameSession(
            FreeCell,
            dealNumber = 0,
            state = table(
                listOf(Card(9, HEARTS), Card(8, SPADES), Card(7, DIAMONDS)),
                listOf(Card(9, DIAMONDS)),
            ),
        )
        showBoard()
        val lead = center("8 of spades")
        val spacing = center("7 of diamonds") - lead
        // Grab the strip of the lead card that its follower leaves showing.
        val grab = Offset(0f, -cardCenter().y * 0.8f)

        dragTo(lead + grab, center("9 of diamonds") + grab)
        assertNear(spacing, center("7 of diamonds") - center("8 of spades"))
        release()

        assertEquals(
            listOf(Card(9, DIAMONDS), Card(8, SPADES), Card(7, DIAMONDS)),
            session.state[PileId(TABLEAU, 1)],
        )
        assertEquals(1, session.moveCount)
    }

    @Test
    fun `a change to the table ends the drag`() {
        showBoard()
        node(SIX_OF_SPADES).performClick()
        compose.waitForIdle()
        val start = center("9 of clubs")

        dragTo(start, compose.runOnIdle { layout().pileOrigin(PileId(FREE_CELL, 2)) + cardCenter() })
        session = session.undo()
        compose.waitForIdle()
        release()

        assertEquals(0, session.moveCount)
        assertNear(start, center("9 of clubs"))
    }

    @Test
    fun `automatic moves wait for the player's move`() {
        session = GameSession(
            FreeCell,
            dealNumber = 0,
            state = table(listOf(Card(1, SPADES), Card(13, DIAMONDS)), listOf(Card(2, SPADES))),
        )
        showBoard()
        val ace = center("Ace of spades")
        val two = center("2 of spades")
        val king = center("King of diamonds")

        compose.mainClock.autoAdvance = false
        showNow(session.play(Move(PileId(TABLEAU, 0), PileId(FREE_CELL, 0)))!!)
        compose.mainClock.advanceTimeBy(130)
        assertNotEquals(king, center("King of diamonds"))
        assertNear(ace, center("Ace of spades"))
        compose.mainClock.advanceTimeBy(90)
        assertNotEquals(ace, center("Ace of spades"))
        assertEquals(two, center("2 of spades"))

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val home = compose.runOnIdle { layout().pileOrigin(FreeCell.foundation(SPADES)) + cardCenter() }
        assertNear(home, center("Ace of spades"))
        assertNear(home, center("2 of spades"))
    }

    @Test
    fun `cards waiting for their automatic move stay in order`() {
        session = GameSession(
            FreeCell,
            dealNumber = 0,
            // The king is far enough away not to cross the first column.
            state = table(
                listOf(Card(3, SPADES), Card(2, SPADES), Card(1, SPADES)),
                *Array(6) { emptyList<Card>() },
                listOf(Card(13, DIAMONDS)),
            ),
        )
        showBoard()
        val before = firstColumnPixels()

        compose.mainClock.autoAdvance = false
        val next = session.play(Move(PileId(TABLEAU, 7), PileId(FREE_CELL, 3)))!!
        assertEquals(2, next.lastTurn!!.autoMoves.size)
        showNow(next)
        compose.mainClock.advanceTimeBy(100)
        assertTrue("the ace is still in front of the two", before.contentEquals(firstColumnPixels()))
        compose.mainClock.autoAdvance = true
    }

    private fun firstColumnPixels(): IntArray {
        val layout = compose.runOnIdle { layout() }
        val corner = layout.pileOrigin(PileId(TABLEAU, 0))
        val width = layout.cardSize.width.toInt()
        val height = layout.cardSize.height.toInt() * 2
        val pixels = IntArray(width * height)
        compose.onRoot().captureToImage().asAndroidBitmap()
            .getPixels(pixels, 0, width, corner.x.toInt(), corner.y.toInt(), width, height)
        return pixels
    }

    @Test
    fun `a new deal is swept away and dealt into place`() {
        showBoard()
        compose.mainClock.autoAdvance = false
        showNow(GameSession(FreeCell, dealNumber = 617))
        compose.mainClock.advanceTimeBy(260)
        // The last card dealt in 617 is still waiting below the board.
        assertTrue(!onBoard("4 of hearts"))

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val layout = compose.runOnIdle { layout() }
        for ((pile, cards) in session.state.pilesOf(TABLEAU)) {
            val description = describe(cards.last())
            assertNear(layout.cardPosition(pile, cards.lastIndex, cards.size) + cardCenter(), center(description))
        }
    }

    @Test
    fun `an illegal drop after a deal springs back and is not dealt again`() {
        showBoard()
        session = GameSession(FreeCell, dealNumber = 617)
        compose.waitForIdle()
        val start = center("4 of hearts")
        dragTo(start, center("Jack of diamonds"))
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { up() }
        repeat(30) {
            compose.mainClock.advanceTimeBy(16)
            assertTrue(onBoard("4 of hearts"))
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertNear(start, center("4 of hearts"))
    }

    /** Saves build/screenshots/board.png for a quick look without a device. */
    @Test
    fun `board renders`() {
        val viewModel = GameViewModel(RuntimeEnvironment.getApplication())
        compose.setContent { ZazenTheme { ZazenApp(viewModel) } }
        screenshot("board")
    }

    /** Saves build/screenshots/drag.png, showing a held card. */
    @Test
    fun `held card renders`() {
        showBoard()
        val cell = compose.runOnIdle { layout().pileOrigin(PileId(FREE_CELL, 2)) + cardCenter() }
        dragTo(center(SIX_OF_SPADES), cell + cardCenter() * 0.4f)
        screenshot("drag")
        release()
    }

    private fun showBoard() {
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                ZazenTheme {
                    Board(
                        session,
                        onCardTap = { pile, count ->
                            val move = FreeCell.suggestMove(session.state, pile, count)
                            if (move != null) session = session.play(move) ?: session
                            move != null
                        },
                        onMove = { session = session.play(it) ?: session },
                        modifier = Modifier.background(MaterialTheme.colorScheme.background),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    /** With the clock stopped, Compose would otherwise only notice the change after the next advance. */
    private fun showNow(next: GameSession) = compose.runOnUiThread {
        session = next
        Snapshot.sendApplyNotifications()
    }

    private fun highlight() = compose.onNodeWithTag(DROP_TARGET_TAG)

    private fun node(card: String) = compose.onNodeWithContentDescription(card, useUnmergedTree = true)

    private fun center(card: String): Offset = node(card).fetchSemanticsNode().boundsInRoot.center

    private fun onBoard(card: String) =
        node(card).fetchSemanticsNode().let { it.positionInRoot.y < compose.onRoot().fetchSemanticsNode().size.height }

    private fun describe(card: Card): String {
        val rank = mapOf(1 to "Ace", 11 to "Jack", 12 to "Queen", 13 to "King")[card.rank] ?: "${card.rank}"
        return "$rank of ${card.suit.name.lowercase()}"
    }

    private fun layout(): BoardLayout {
        val size = compose.onRoot().fetchSemanticsNode().size
        return BoardLayout(Size(size.width.toFloat(), size.height.toFloat()))
    }

    private fun cardCenter(): Offset = layout().cardSize.let { Offset(it.width / 2, it.height / 2) }

    private fun dragTo(from: Offset, to: Offset) {
        compose.onRoot().performTouchInput {
            down(from)
            for (step in 1..10) moveTo(from + (to - from) * (step / 10f))
        }
        compose.waitForIdle()
    }

    private fun release() {
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun screenshot(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /** Allows for touch slop, which the finger covers before a drag begins. */
    private fun assertNear(expected: Offset, actual: Offset) =
        assertTrue("expected $expected but was $actual", (expected - actual).getDistance() < 60f)

    private fun table(vararg columns: List<Card>) = GameState(
        FreeCell.deal(1).piles.mapValues { (pile, _) ->
            if (pile.kind == TABLEAU) columns.getOrElse(pile.index) { emptyList() } else emptyList()
        },
    )

    private companion object {
        const val SIX_OF_SPADES = "6 of spades"
    }
}
