package zazen.engine

import kotlin.math.roundToInt

/** Results of finished games: those won, and those given up after at least one move. */
data class Statistics(
    val played: Int = 0,
    val won: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
) {
    /** Rounded to a whole percentage, or null before the first game is finished. */
    val winRate: Int? get() = if (played == 0) null else (won * 100.0 / played).roundToInt()

    fun afterWin() = Statistics(
        played = played + 1,
        won = won + 1,
        currentStreak = currentStreak + 1,
        bestStreak = maxOf(bestStreak, currentStreak + 1),
    )

    fun afterLoss() = copy(played = played + 1, currentStreak = 0)
}
