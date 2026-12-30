package zazen.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StatisticsTest {

    @Test
    fun `streaks grow with wins and end with a loss`() {
        val twoWins = Statistics().afterWin().afterWin()
        assertEquals(Statistics(played = 2, won = 2, currentStreak = 2, bestStreak = 2), twoWins)

        val lost = twoWins.afterLoss()
        assertEquals(Statistics(played = 3, won = 2, currentStreak = 0, bestStreak = 2), lost)
        assertEquals(Statistics(played = 4, won = 3, currentStreak = 1, bestStreak = 2), lost.afterWin())
    }

    @Test
    fun `win rate is rounded and absent before the first game`() {
        assertNull(Statistics().winRate)
        assertEquals(67, Statistics(played = 3, won = 2).winRate)
        assertEquals(0, Statistics().afterLoss().winRate)
    }
}
