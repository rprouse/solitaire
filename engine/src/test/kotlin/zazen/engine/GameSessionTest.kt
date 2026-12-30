package zazen.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameSessionTest {

    @Test
    fun `illegal moves are rejected`() {
        val session = GameSession(FreeCell, dealNumber = 1)
        assertNull(session.play(Move(column(0), column(0))))
    }

    @Test
    fun `undo reverts a move together with its auto moves`() {
        // Moving the king uncovers the ace, which releases the two.
        val start = GameSession(FreeCell, 0, table("AS KD", "2S"))
        val played = assertNotNull(start.play(Move(column(0), cell(0))))

        assertEquals(cards("AS 2S"), played.state[FreeCell.foundation(Suit.SPADES)])
        assertEquals(1, played.moveCount)
        val spades = FreeCell.foundation(Suit.SPADES)
        assertEquals(listOf(Move(column(0), spades), Move(column(1), spades)), played.lastTurn?.autoMoves)
        assertEquals(start, played.undo())
    }

    @Test
    fun `undo at the start does nothing`() {
        val session = GameSession(FreeCell, dealNumber = 1)
        assertFalse(session.canUndo)
        assertEquals(session, session.undo())
    }

    @Test
    fun `restart returns to the deal and clears the history`() {
        val start = GameSession(FreeCell, dealNumber = 1)
        val played = assertNotNull(start.play(Move(column(0), cell(0)))?.play(Move(column(1), cell(1))))
        assertEquals(start, played.restart())
        assertEquals(start, start.restart())
    }

    @Test
    fun `playing the last card wins`() {
        val home = Card.deck.filter { it != Card(Card.KING, Suit.SPADES) }
        val start = GameSession(FreeCell, 0, table("KS", homeCards = home))
        assertFalse(start.isWon)
        val won = assertNotNull(start.play(Move(column(0), FreeCell.foundation(Suit.SPADES))))
        assertTrue(won.isWon)
        assertFalse(won.isStuck, "a won game has no moves either, but isn't stuck")
    }
}
