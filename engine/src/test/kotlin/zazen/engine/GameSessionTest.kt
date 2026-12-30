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
        assertEquals(start.state, played.undo().state)
        assertFalse(played.undo().canUndo)
    }

    @Test
    fun `safe automatic moves can be switched off`() {
        val start = GameSession(FreeCell, 0, table("AS KD", "2S"))
        val played = assertNotNull(start.play(Move(column(0), cell(0)), safeMoves = false))
        assertEquals(cards("AS"), played.state[column(0)])
        assertEquals(played, played.undo().redo())
    }

    @Test
    fun `undo at the start does nothing`() {
        val session = GameSession(FreeCell, dealNumber = 1)
        assertFalse(session.canUndo)
        assertEquals(session, session.undo())
    }

    @Test
    fun `redo replays undone moves in order`() {
        val start = GameSession(FreeCell, dealNumber = 1)
        val one = assertNotNull(start.play(Move(column(0), cell(0))))
        val two = assertNotNull(one.play(Move(column(1), cell(1))))

        val back = two.undo().undo()
        assertEquals(start.state, back.state)
        assertEquals(one.state, back.redo().state)
        assertEquals(two, back.redo().redo())
        assertFalse(two.canRedo)
        assertEquals(two, two.redo())
    }

    @Test
    fun `a new move clears redo`() {
        val undone = assertNotNull(GameSession(FreeCell, 1).play(Move(column(0), cell(0)))).undo()
        assertTrue(undone.canRedo)
        assertFalse(assertNotNull(undone.play(Move(column(1), cell(0)))).canRedo)
    }

    @Test
    fun `the game finishes itself once every card can go home`() {
        // The 8C isn't a safe automatic move while low hearts are out, but it does lead to a win.
        val home = Card.deck.filter {
            when (it.suit) {
                Suit.CLUBS -> it.rank <= 7
                Suit.HEARTS -> it.rank <= 3
                else -> true
            }
        }
        val clubs = "KC QC JC TC 9C"
        val open = GameSession(FreeCell, 0, table("4H 8C", "KH QH JH TH 9H 8H 7H 6H 5H", clubs, homeCards = home))
        assertNull(FreeCell.safeAutoMove(open.state))
        val won = assertNotNull(open.play(Move(column(1), cell(0))))
        assertTrue(won.isWon)
        assertTrue(assertNotNull(open.play(Move(column(1), cell(0)), safeMoves = false)).isWon, "even when off")
        assertEquals(1, won.moveCount)
        assertEquals(open.state, won.undo().state)

        // Here the 5H is under the 6H, so the player still has work to do.
        val blocked = GameSession(FreeCell, 0, table("4H 8C", "KH QH JH TH 9H 8H 7H 5H 6H", clubs, homeCards = home))
        val played = assertNotNull(blocked.play(Move(column(2), cell(0))))
        assertFalse(played.isWon)
        assertEquals(emptyList(), played.lastTurn?.autoMoves)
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
