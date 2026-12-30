package zazen.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FreeCellSolverTest {
    @Test
    fun `following the plan wins, with automatic moves on or off`() {
        for (deal in 1..100) {
            val start = GameSession(FreeCell, deal)
            val plan = assertIs<Solution.Winnable>(FreeCellSolver.solve(start.state), "deal $deal").plan
            assertWins(start, plan, safeMoves = true)
            assertWins(start, plan, safeMoves = false)
        }
    }

    @Test
    fun `proves that deal 11982 cannot be won`() {
        assertEquals(Solution.Unwinnable, FreeCellSolver.solve(FreeCell.deal(11_982)))
    }

    @Test
    fun `agrees with trying every legal move`() {
        val settled = (1..150).mapNotNull { deal ->
            val state = playAtRandom(deal, moves = 40)
            canBeWon(state)?.let { expected ->
                val solution = FreeCellSolver.solve(state)
                assertEquals(expected, solution is Solution.Winnable, "deal $deal: $solution")
                assertTrue(solution != Solution.Unknown)
                if (solution is Solution.Winnable) assertWins(GameSession(FreeCell, deal, state), solution.plan)
            }
        }
        assertTrue(settled.size >= 30, "only ${settled.size} positions were small enough to compare")
    }

    @Test
    fun `a won game needs no moves`() {
        val won = table(homeCards = Card.deck)
        assertEquals(Solution.Winnable(emptyMap()), FreeCellSolver.solve(won))
    }

    @Test
    fun `gives up at the limit or when told to stop`() {
        val state = FreeCell.deal(1)
        assertEquals(Solution.Unknown, FreeCellSolver.solve(state, maxPositions = 10))
        assertEquals(Solution.Unknown, FreeCellSolver.solve(state, keepGoing = { false }))
    }

    private fun assertWins(start: GameSession, plan: Map<GameState, Move>, safeMoves: Boolean = true) {
        var session = start
        while (!session.isWon) {
            val move = assertNotNull(plan[session.state], "deal ${start.dealNumber} left the plan")
            session = assertNotNull(session.play(move, safeMoves), "deal ${start.dealNumber}: $move is illegal")
        }
    }

    private fun playAtRandom(deal: Int, moves: Int): GameState {
        val random = Random(deal)
        return generateSequence(GameSession(FreeCell, deal)) { session ->
            legalMoves(session.state).randomOrNull(random)?.let(session::play)
        }.take(moves + 1).last().state
    }

    /** Uses only the rules in [FreeCell], or returns null if there are too many positions to try. */
    private fun canBeWon(start: GameState): Boolean? {
        val seen = hashSetOf(regardlessOfOrder(start))
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty()) {
            val state = queue.removeLast()
            if (FreeCell.isWon(state)) return true
            for (move in legalMoves(state)) {
                val next = state.apply(move)
                if (seen.add(regardlessOfOrder(next))) queue += next
            }
            if (seen.size > 1_000) return null
        }
        return false
    }

    /** Keeps the kinds apart, as a card alone in a column isn't the same as in a free cell. */
    private fun regardlessOfOrder(state: GameState): List<Set<List<Card>>> =
        PileKind.entries.map { state.pilesOf(it).values.toSet() }

    /** Single cards are enough, as runs move one card at a time. */
    private fun legalMoves(state: GameState): List<Move> = state.piles.keys
        .flatMap { from -> state.piles.keys.map { Move(from, it) } }
        .filter { FreeCell.isLegal(state, it) }
}
