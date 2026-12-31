package zazen.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import zazen.engine.FreeCell
import zazen.engine.FreeCellSolver
import zazen.engine.GameSession
import zazen.engine.GameState
import zazen.engine.Move
import zazen.engine.PileId
import zazen.engine.SavedGame
import zazen.engine.Solution
import zazen.engine.Statistics

/** The answer to a request for a hint. */
sealed interface Hint {
    /** Still being worked out. */
    data object Thinking : Hint

    data class Play(val move: Move) : Hint

    /** The game can't be won from here. */
    data object Unwinnable : Hint

    /** No way to win was found in reasonable time, though there may be one. */
    data object Unknown : Hint
}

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

    /** Whether the hint button is shown. */
    var hints by mutableStateOf(prefs.getBoolean(KEY_HINTS, true))
        private set

    /** Whether to say so as soon as a move makes the game impossible to win. */
    var lossWarning by mutableStateOf(prefs.getBoolean(KEY_LOSS_WARNING, false))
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

    /** The hint for the current position, if one was asked for. Any change to the game clears it. */
    var hint by mutableStateOf<Hint?>(null)
        private set

    private var search: Job? = null

    /**
     * The next move for each position on the way to a win. Hints keep to one plan while the
     * player does, as a fresh one each time could go round in circles.
     */
    private var plan: Map<GameState, Move> = emptyMap()

    /** Where the game was last found to be lost. The player isn't warned again on the way from there. */
    private var lostAt: GameState? = null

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
        if (lossWarning) checkForLoss()
    }

    /** Moves the tapped card, and everything on top of it, to the best legal place. Returns false if there is none. */
    fun onCardTapped(pile: PileId, count: Int): Boolean {
        val move = session.rules.suggestMove(session.state, pile, count) ?: return false
        play(move)
        return true
    }

    /** Works out [hint] in the background. */
    fun askForHint() {
        if (session.isWon || hint == Hint.Thinking) return
        plan[session.state]?.let {
            hint = Hint.Play(it)
            return
        }
        hint = Hint.Thinking
        solve { state, solution ->
            hint = when (solution) {
                is Solution.Winnable -> Hint.Play(solution.plan.getValue(state))
                Solution.Unwinnable -> Hint.Unwinnable
                Solution.Unknown -> Hint.Unknown
            }
        }
    }

    /** Checks in the background whether the last move lost the game, and says so if it did. */
    private fun checkForLoss() {
        val alreadyKnown = session.state in plan || session.turns.any { it.before == lostAt }
        // Running out of moves has a message of its own.
        if (alreadyKnown || session.isWon || session.isStuck) return
        solve { _, solution -> if (solution == Solution.Unwinnable) hint = Hint.Unwinnable }
    }

    /** Replaces any search still running. A change to the game cancels it. */
    private fun solve(onSolved: (GameState, Solution) -> Unit) {
        val state = session.state
        search?.cancel()
        search = viewModelScope.launch {
            val solution = withContext(Dispatchers.Default) {
                FreeCellSolver.solve(state, keepGoing = { isActive })
            }
            if (solution is Solution.Winnable) plan = solution.plan
            if (solution == Solution.Unwinnable) lostAt = state
            onSolved(state, solution)
        }
    }

    fun dismissHint() {
        search?.cancel()
        hint = null
    }

    fun celebrate() {
        celebrated = true
    }

    fun changeAutoMoves(enabled: Boolean) {
        autoMoves = enabled
        save()
    }

    fun changeHints(enabled: Boolean) {
        hints = enabled
        if (!enabled) dismissHint()
        save()
    }

    fun changeLossWarning(enabled: Boolean) {
        lossWarning = enabled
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
        dismissHint()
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
            .putBoolean(KEY_HINTS, hints)
            .putBoolean(KEY_LOSS_WARNING, lossWarning)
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
        const val KEY_HINTS = "hints"
        const val KEY_LOSS_WARNING = "loss_warning"
        const val KEY_HAPTICS = "haptics"
        const val KEY_DARK_THEME = "dark_theme"
    }
}
