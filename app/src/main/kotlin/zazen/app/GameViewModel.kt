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

/** Holds the game being played, and saves it after every change so it survives the app closing. */
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("game", Context.MODE_PRIVATE)

    var session by mutableStateOf(prefs.getString(KEY_SESSION, null)?.let(SavedGame::decode) ?: randomDeal())
        private set

    init {
        // Keeps a deal that is closed before its first move.
        save()
    }

    fun newGame() {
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
        session.play(move)?.let(::update)
    }

    /** Moves the tapped card, and everything on top of it, to the best legal place. Returns false if there is none. */
    fun onCardTapped(pile: PileId, count: Int): Boolean {
        val move = session.rules.suggestMove(session.state, pile, count) ?: return false
        play(move)
        return true
    }

    private fun update(next: GameSession) {
        session = next
        save()
    }

    private fun save() {
        prefs.edit().putString(KEY_SESSION, SavedGame.encode(session)).apply()
    }

    private fun randomDeal() = GameSession(FreeCell, FreeCell.solvableDeals.random())

    private companion object {
        const val KEY_SESSION = "session"
    }
}
