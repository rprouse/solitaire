package zazen.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import zazen.engine.FreeCell
import zazen.engine.GameSession
import zazen.engine.Move
import zazen.engine.PileId
import zazen.engine.SavedGame
import zazen.engine.Statistics

/**
 * Holds the game being played, the statistics and the settings, and saves them after every
 * change so they survive the app closing.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("game", Context.MODE_PRIVATE)

    var session by mutableStateOf(prefs.getString(KEY_SESSION, null)?.let(SavedGame::decode) ?: randomDeal())
        private set

    var statistics by mutableStateOf(
        Statistics(
            played = prefs.getInt(KEY_PLAYED, 0),
            won = prefs.getInt(KEY_WON, 0),
            currentStreak = prefs.getInt(KEY_CURRENT_STREAK, 0),
            bestStreak = prefs.getInt(KEY_BEST_STREAK, 0),
        ),
    )
        private set

    var autoMoves by mutableStateOf(prefs.getBoolean(KEY_AUTO_MOVES, true))
        private set

    var darkTheme by mutableStateOf(prefs.getBoolean(KEY_DARK_THEME, true))
        private set

    var haptics by mutableStateOf(prefs.getBoolean(KEY_HAPTICS, true))
        private set

    /**
     * Whether the win animation has started for this game. Not saved: a game that was already
     * won when the app opens is shown as finished, without repeating it.
     */
    var celebrated by mutableStateOf(session.isWon)
        private set

    /** Whether a move has been made in this deal, even if since undone or restarted. */
    private var started = prefs.getBoolean(KEY_STARTED, session.canUndo || session.canRedo)

    /** Whether leaving now would count as a loss. */
    val isUnfinished: Boolean get() = started && !session.isWon

    init {
        // Keeps a deal that is closed before its first move.
        save()
    }

    fun newGame() {
        if (isUnfinished) statistics = statistics.afterLoss()
        started = false
        update(randomDeal())
    }

    fun restart() {
        update(session.restart())
    }

    fun undo() {
        update(session.undo())
    }

    fun redo() {
        update(session.redo())
    }

    /** Plays [move] if it is legal. */
    fun play(move: Move) {
        val next = session.play(move, safeMoves = autoMoves) ?: return
        started = true
        if (next.isWon) statistics = statistics.afterWin()
        update(next)
    }

    /** Moves the tapped card, and everything on top of it, to the best legal place. Returns false if there is none. */
    fun onCardTapped(pile: PileId, count: Int): Boolean {
        val move = session.rules.suggestMove(session.state, pile, count) ?: return false
        play(move)
        return true
    }

    fun celebrate() {
        celebrated = true
    }

    fun changeAutoMoves(enabled: Boolean) {
        autoMoves = enabled
        save()
    }

    fun changeDarkTheme(enabled: Boolean) {
        darkTheme = enabled
        save()
    }

    fun changeHaptics(enabled: Boolean) {
        haptics = enabled
        save()
    }

    private fun update(next: GameSession) {
        session = next
        celebrated = false
        save()
    }

    /** Saves everything in one edit, so a result can't be counted without its game or the reverse. */
    private fun save() {
        prefs.edit()
            .putString(KEY_SESSION, SavedGame.encode(session))
            .putBoolean(KEY_STARTED, started)
            .putInt(KEY_PLAYED, statistics.played)
            .putInt(KEY_WON, statistics.won)
            .putInt(KEY_CURRENT_STREAK, statistics.currentStreak)
            .putInt(KEY_BEST_STREAK, statistics.bestStreak)
            .putBoolean(KEY_AUTO_MOVES, autoMoves)
            .putBoolean(KEY_HAPTICS, haptics)
            .putBoolean(KEY_DARK_THEME, darkTheme)
            .apply()
    }

    private fun randomDeal() = GameSession(FreeCell, FreeCell.solvableDeals.random())

    private companion object {
        const val KEY_SESSION = "session"
        const val KEY_STARTED = "started"
        const val KEY_PLAYED = "played"
        const val KEY_WON = "won"
        const val KEY_CURRENT_STREAK = "current_streak"
        const val KEY_BEST_STREAK = "best_streak"
        const val KEY_AUTO_MOVES = "auto_moves"
        const val KEY_HAPTICS = "haptics"
        const val KEY_DARK_THEME = "dark_theme"
    }
}
