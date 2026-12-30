package zazen.app

import android.app.Application
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import zazen.engine.PileId
import zazen.engine.PileKind.TABLEAU

/** A second view model stands in for the app being closed and opened again. */
@RunWith(RobolectricTestRunner::class)
class GameViewModelTest {
    private val application: Application = RuntimeEnvironment.getApplication()

    @Test
    fun `an untouched deal is restored`() {
        val before = GameViewModel(application).session
        assertEquals(before, GameViewModel(application).session)
    }

    @Test
    fun `moves and undo are restored`() {
        val viewModel = GameViewModel(application)
        repeat(3) { viewModel.onCardTapped(PileId(TABLEAU, it), 1) }
        viewModel.undo()
        assertTrue(viewModel.session.canUndo)

        val restored = GameViewModel(application)
        assertEquals(viewModel.session, restored.session)
        viewModel.undo()
        restored.undo()
        assertEquals(viewModel.session, restored.session)
    }

    @Test
    fun `a new game replaces the saved one`() {
        val viewModel = GameViewModel(application)
        viewModel.onCardTapped(PileId(TABLEAU, 0), 1)
        viewModel.newGame()
        assertEquals(viewModel.session, GameViewModel(application).session)
    }

    @Test
    fun `a damaged save starts a new game`() {
        application.getSharedPreferences("game", Context.MODE_PRIVATE)
            .edit().putString("session", "nonsense").commit()
        assertEquals(0, GameViewModel(application).session.moveCount)
    }
}
