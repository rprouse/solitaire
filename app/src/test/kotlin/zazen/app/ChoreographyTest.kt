package zazen.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import zazen.engine.Card
import zazen.engine.FreeCell
import zazen.engine.GameSession
import zazen.engine.GameState
import zazen.engine.Move
import zazen.engine.PileId
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU
import zazen.engine.Suit.SPADES

class ChoreographyTest {
    private val start = GameSession(FreeCell, dealNumber = 1)
    private val played = start.play(Move(PileId(TABLEAU, 0), PileId(FREE_CELL, 0)))!!

    @Test
    fun `a new deal goes row by row`() {
        val deal = GameSession(FreeCell, dealNumber = 617)
        val choreography = Choreography.between(start, deal)
        val columns = deal.state.pilesOf(TABLEAU).values.toList()
        val dealOrder = (0..6).flatMap { row -> columns.mapNotNull { it.getOrNull(row) } }
        val cues = dealOrder.map(choreography::take)

        assertEquals(52, cues.size)
        assertTrue(cues.all { it.viaDeck })
        assertTrue(cues.zipWithNext().all { (a, b) -> a.delay < b.delay })
    }

    @Test
    fun `cues are used once`() {
        val choreography = Choreography.between(start, GameSession(FreeCell, dealNumber = 617))
        val card = Card(4, SPADES)
        assertTrue(choreography.take(card).viaDeck)
        assertEquals(Choreography.AT_ONCE, choreography.take(card))
    }

    @Test
    fun `a played card stops where it was put before being sent home`() {
        // Moving the king off the ace leaves nothing but cards that can go home.
        val empty = start.state.piles.mapValues { emptyList<Card>() }
        val ace = Card(1, SPADES)
        val king = Card(13, SPADES)
        val others = Card.deck.filter { it.suit != SPADES }.groupBy { FreeCell.foundation(it.suit) }
        val rest = (12 downTo 2).map { Card(it, SPADES) }
        val open = GameSession(
            FreeCell,
            dealNumber = 0,
            state = GameState(empty + others + mapOf(PileId(TABLEAU, 0) to listOf(ace, king), PileId(TABLEAU, 1) to rest)),
        )
        val cell = PileId(FREE_CELL, 0)
        val won = open.play(Move(PileId(TABLEAU, 0), cell))!!
        assertTrue(won.isWon)

        val choreography = Choreography.between(open, won)
        assertEquals(Stop(cell, index = 0, pileSize = 1), choreography.take(king).stop)
        assertEquals(null, choreography.take(ace).stop)
    }

    @Test
    fun `undo and restart happen at once`() {
        for (back in listOf(played.undo(), played.restart())) {
            val choreography = Choreography.between(played, back)
            assertTrue(Card.deck.all { choreography.take(it) == Choreography.AT_ONCE })
        }
    }
}
