package zazen.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import zazen.engine.FreeCell
import zazen.engine.GameSession
import zazen.engine.PileId

class GameViewModel : ViewModel() {
    var session by mutableStateOf(randomDeal())
        private set

    fun newGame() {
        session = randomDeal()
    }

    fun undo() {
        session = session.undo()
    }

    /** Moves the tapped card, and everything on top of it, to the best legal place. */
    fun onCardTapped(pile: PileId, count: Int) {
        val move = session.rules.suggestMove(session.state, pile, count) ?: return
        session = session.play(move) ?: session
    }

    private fun randomDeal() = GameSession(FreeCell, FreeCell.solvableDeals.random())
}
