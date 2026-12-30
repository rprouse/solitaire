package zazen.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SavedGameTest {

    @Test
    fun `a new deal survives a round trip`() {
        val session = GameSession(FreeCell, dealNumber = 617)
        assertEquals("freecell/1 617", SavedGame.encode(session))
        assertEquals(session, SavedGame.decode(SavedGame.encode(session)))
    }

    @Test
    fun `games in progress survive a round trip with their undo history`() {
        for (deal in 1..50) {
            val session = playRandomly(deal, turns = 40)
            assertTrue(session.canUndo)
            // Equality covers the whole history as well as the table.
            assertEquals(session, SavedGame.decode(SavedGame.encode(session)))
            val undone = session.undo().undo().undo()
            assertTrue(undone.canRedo)
            assertEquals(undone, SavedGame.decode(SavedGame.encode(undone)))
        }
    }

    @Test
    fun `the saved format stays readable`() {
        val session = assertNotNull(SavedGame.decode("freecell/1 1 T0-C2-1"))
        assertEquals(cards("6S"), session.state[cell(2)])
    }

    @Test
    fun `damaged saves are rejected`() {
        val damaged = listOf(
            "",
            "freecell/1",
            "freecell/2 1",
            "freecell/1 x",
            "freecell/1 -5",
            "freecell/1 1 T0-C2",
            "freecell/1 1 T0-C2-1 ",
            "freecell/1 1 T9-C0-1",
            "freecell/1 1 T0-C9-1",
            "freecell/1 1 T0-F0-1",
            "freecell/1 1 T0-C2-1mm",
            "freecell/1 1 U1",
            "freecell/1 1 U1 T0-C2-1",
        )
        for (text in damaged) assertNull(SavedGame.decode(text), "\"$text\"")
    }

    private fun playRandomly(deal: Int, turns: Int): GameSession {
        val random = Random(deal)
        return (1..turns).fold(GameSession(FreeCell, deal)) { session, _ ->
            val piles = session.state.piles
            val legal = piles.flatMap { (from, cards) ->
                (1..cards.size).flatMap { count -> piles.keys.map { Move(from, it, count) } }
            }.filter { FreeCell.isLegal(session.state, it) }
            legal.randomOrNull(random)?.let { session.play(it, safeMoves = random.nextBoolean()) } ?: session
        }
    }
}
