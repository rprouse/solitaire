package zazen.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import zazen.engine.Card
import zazen.engine.FreeCell
import zazen.engine.GameSession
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
    fun `undo and restart happen at once`() {
        for (back in listOf(played.undo(), played.restart())) {
            val choreography = Choreography.between(played, back)
            assertTrue(Card.deck.all { choreography.take(it) == Choreography.AT_ONCE })
        }
    }
}
