package zazen.app

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import zazen.engine.FreeCell
import zazen.engine.FreeCellSolver
import zazen.engine.GameSession
import zazen.engine.Move
import zazen.engine.PileId
import zazen.engine.PileKind.TABLEAU
import zazen.engine.SavedGame
import zazen.engine.Solution
import zazen.engine.Statistics

@RunWith(RobolectricTestRunner::class)
class GameScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val application: Application = RuntimeEnvironment.getApplication()
    private val viewModel = GameViewModel(application)
    private val haptics = RecordingHaptics()
    private val dealt = viewModel.session

    @Test
    fun `new deals at once when nothing has been played`() {
        show()
        click("New")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertNotEquals(dealt.dealNumber, viewModel.session.dealNumber)
    }

    @Test
    fun `undo and redo step through the game`() {
        show()
        viewModel.onCardTapped(PileId(TABLEAU, 0), 1)
        compose.waitForIdle()
        val played = viewModel.session
        compose.onNodeWithText("1 move").assertIsDisplayed()

        compose.onNodeWithContentDescription("Redo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("0 moves").assertIsDisplayed()
        assertEquals(dealt.state, viewModel.session.state)
        compose.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Redo").performClick()
        compose.waitForIdle()
        assertEquals(played, viewModel.session)
    }

    @Test
    fun `new asks first during a game and cancel keeps it`() {
        playAndAsk()
        val played = viewModel.session
        click("Cancel")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertEquals(played, viewModel.session)
    }

    @Test
    fun `restart goes back to the start of the same deal`() {
        playAndAsk()
        click("Restart")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertEquals(dealt, viewModel.session)
    }

    @Test
    fun `new deal replaces the game`() {
        playAndAsk()
        click("New deal")
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertNotEquals(dealt.dealNumber, viewModel.session.dealNumber)
        assertEquals(0, viewModel.session.moveCount)
    }

    @Test
    fun `winning forms the ring once the last cards have landed`() {
        val won = solvedGame()
        val viewModel = showOneMoveBefore(won)
        assertFalse(viewModel.session.isWon)

        compose.mainClock.autoAdvance = false
        viewModel.play(won.lastTurn!!.move)
        assertTrue(viewModel.session.isWon)
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Solved").assertDoesNotExist()
        assertTrue(haptics.felt.isEmpty())
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("Solved").assertIsDisplayed()
        assertEquals(listOf(Haptics.Win), haptics.felt)
        assertEquals(Statistics(played = 1, won = 1, currentStreak = 1, bestStreak = 1), viewModel.statistics)

        screenshot("win", compose.onRoot())

        // Looking elsewhere and coming back doesn't celebrate again.
        openFromMenu("Statistics")
        compose.onNodeWithText("100%").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Back").performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Solved").assertIsDisplayed()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(1, haptics.felt.size)

        click("New deal")
        compose.onNodeWithText("Solved").assertDoesNotExist()
        assertEquals(1, viewModel.statistics.played)
        assertEquals(1, GameViewModel(application).statistics.won)
    }

    @Test
    fun `statistics are shown from the menu`() {
        playAndAsk()
        click("New deal")
        openFromMenu("Statistics")
        compose.onNodeWithText("Win rate").assertIsDisplayed()
        compose.onNodeWithText("0%").assertIsDisplayed()
        screenshot("statistics", compose.onRoot())
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("New").assertIsDisplayed()
    }

    @Test
    fun `help is reached from the menu`() {
        show()
        openFromMenu("How to play")
        compose.onNodeWithText("The goal").assertIsDisplayed()
        screenshot("help", compose.onRoot())
        compose.onNodeWithText("A tip").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `about shows the version and both licences`() {
        show()
        openFromMenu("About")
        compose.onNodeWithText("Version 0.1.0").assertIsDisplayed()
        screenshot("about", compose.onRoot())

        for ((row, phrase) in listOf("Licence" to "Permission is hereby granted", "Open source libraries" to "Grant of Patent License")) {
            click(row)
            compose.onNodeWithText(phrase, substring = true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Version 0.1.0").assertIsDisplayed()
        }
    }

    @Test
    fun `the licence in the app matches the repository`() {
        val shown = application.resources.openRawResource(R.raw.license_mit).bufferedReader().readLines()
        assertEquals(File("../LICENSE").readLines(), shown)
    }

    @Test
    fun `the light theme can be chosen in settings`() {
        show()
        assertTrue("dark at first, like the sudoku app", viewModel.darkTheme)
        openFromMenu("Settings")
        click("Dark theme")
        assertFalse(GameViewModel(application).darkTheme)
        screenshot("settings-light", compose.onRoot())
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        screenshot("board-light", compose.onRoot())
        askForHint(viewModel)
        screenshot("hint-light", compose.onRoot())
    }

    @Test
    fun `vibration can be switched off in settings`() {
        show()
        tapFirstColumn()
        assertEquals(listOf(Haptics.Place), haptics.felt)

        openFromMenu("Settings")
        click("Vibration")
        assertFalse(GameViewModel(application).haptics)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.waitForIdle()
        tapFirstColumn()
        assertEquals(1, viewModel.session.moveCount)
        assertEquals("nothing more was felt", 1, haptics.felt.size)
    }

    /** On an untouched deal the top card can always move, if only to a free cell. */
    private fun tapFirstColumn() {
        val card = viewModel.session.state[PileId(TABLEAU, 0)].last()
        val rank = application.resources.getStringArray(R.array.ranks)[card.rank - 1]
        val suit = application.resources.getStringArray(R.array.suits)[card.suit.ordinal]
        compose.onNodeWithContentDescription("$rank of $suit", useUnmergedTree = true).performClick()
        compose.waitForIdle()
    }

    @Test
    fun `automatic moves can be switched off in settings`() {
        show()
        openFromMenu("Settings")
        assertTrue(viewModel.autoMoves)
        click("Automatic moves")
        assertFalse(viewModel.autoMoves)
        assertFalse(GameViewModel(application).autoMoves)
        screenshot("settings", compose.onRoot())
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun `a game won earlier opens finished, in landscape too`() {
        application.getSharedPreferences("game", Context.MODE_PRIVATE)
            .edit().putString("session", SavedGame.encode(solvedGame())).commit()
        setApp(GameViewModel(application))
        compose.waitForIdle()
        compose.onNodeWithText("Solved").assertIsDisplayed()
        compose.onNodeWithText("New deal").assertIsDisplayed()
        assertTrue(haptics.felt.isEmpty())
        screenshot("win-landscape", compose.onRoot())
    }

    @Test
    fun `running out of moves offers undo`() {
        val stuck = stuckGame()
        val viewModel = showOneMoveBefore(stuck)
        val before = viewModel.session
        compose.onNodeWithText(STUCK_TITLE).assertDoesNotExist()

        viewModel.play(stuck.lastTurn!!.move)
        compose.waitForIdle()
        compose.onNodeWithText(STUCK_TITLE).assertIsDisplayed()

        click("Undo")
        compose.onNodeWithText(STUCK_TITLE).assertDoesNotExist()
        assertEquals(before, viewModel.session)
    }

    @Test
    fun `a hint outlines a move until the game changes`() {
        show()
        askForHint(viewModel)
        val move = (viewModel.hint as Hint.Play).move
        compose.onNodeWithTag(HINT_FROM_TAG).assertIsDisplayed()
        compose.onNodeWithTag(HINT_TO_TAG).assertIsDisplayed()
        screenshot("hint", compose.onRoot())

        viewModel.play(move)
        compose.waitForIdle()
        assertEquals(1, viewModel.session.moveCount)
        compose.onNodeWithTag(HINT_FROM_TAG).assertDoesNotExist()
        compose.onNodeWithTag(HINT_TO_TAG).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xxhdpi")
    fun `following hints wins, on a narrow phone too`() {
        application.getSharedPreferences("game", Context.MODE_PRIVATE)
            .edit().putString("session", SavedGame.encode(GameSession(FreeCell, dealNumber = 31_465))).commit()
        val viewModel = GameViewModel(application)
        setApp(viewModel)
        compose.waitForIdle()
        screenshot("board-narrow", compose.onRoot())
        while (!viewModel.session.isWon) {
            askForHint(viewModel)
            viewModel.play((viewModel.hint as Hint.Play).move)
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Hint").assertIsNotEnabled()
    }

    @Test
    fun `asking for a hint in a lost game says so`() {
        val viewModel = showOneMoveBefore(stuckGame())
        val before = viewModel.session
        askForHint(viewModel)
        compose.onNodeWithText(UNWINNABLE_TITLE).assertIsDisplayed()
        screenshot("unwinnable", compose.onNode(isDialog()))

        click("Undo")
        compose.onNodeWithText(UNWINNABLE_TITLE).assertDoesNotExist()
        assertEquals(before.undo(), viewModel.session)
    }

    @Test
    fun `hints can be switched off in settings`() {
        show()
        askForHint(viewModel)
        openFromMenu("Settings")
        assertTrue("on at first", viewModel.hints)
        click("Hints")
        assertFalse(GameViewModel(application).hints)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Hint").assertDoesNotExist()
        compose.onNodeWithTag(HINT_FROM_TAG).assertDoesNotExist()
    }

    @Test
    fun `a move that loses the game gives a warning if switched on`() {
        val lost = justLostGame()
        val move = lost.lastTurn!!.move
        val viewModel = showOneMoveBefore(lost)
        assertFalse("off at first", viewModel.lossWarning)
        viewModel.play(move)
        letSearchesFinish()
        compose.onNodeWithText(UNWINNABLE_TITLE).assertDoesNotExist()
        viewModel.undo()

        openFromMenu("Settings")
        click("Warn when a game is lost")
        assertTrue(GameViewModel(application).lossWarning)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()

        viewModel.play(move)
        awaitWarning(viewModel)

        // Playing on regardless isn't nagged about.
        viewModel.dismissHint()
        viewModel.play(anyMove(viewModel.session)!!)
        letSearchesFinish()
        compose.onNodeWithText(UNWINNABLE_TITLE).assertDoesNotExist()

        // Making the same mistake again is.
        viewModel.undo()
        viewModel.undo()
        viewModel.play(move)
        awaitWarning(viewModel)
        click("Undo")
        assertEquals(lost.undo().state, viewModel.session.state)
    }

    private fun awaitWarning(viewModel: GameViewModel) {
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.waitForIdle()
            viewModel.hint == Hint.Unwinnable
        }
        compose.waitForIdle()
        compose.onNodeWithText(UNWINNABLE_TITLE).assertIsDisplayed()
    }

    /** Long enough for a warning to appear if one was wrongly on its way. */
    private fun letSearchesFinish() = repeat(10) {
        Thread.sleep(30)
        compose.waitForIdle()
    }

    private fun anyMove(session: GameSession): Move? {
        val piles = session.state.piles.keys
        return piles.flatMap { from -> piles.map { Move(from, it) } }.firstOrNull { FreeCell.isLegal(session.state, it) }
    }

    /** A game whose last move made it unwinnable, though there are still moves to make. */
    private fun justLostGame(): GameSession = (1..200).firstNotNullOf { deal ->
        val random = Random(deal)
        generateSequence(GameSession(FreeCell, deal)) { session ->
            val piles = session.state.piles.keys
            piles.flatMap { from -> piles.map { Move(from, it) } }
                .filter { FreeCell.isLegal(session.state, it) }
                .randomOrNull(random)
                ?.let(session::play)
        }.take(60)
            .map { it to FreeCellSolver.solve(it.state) }
            .takeWhile { (_, solution) -> solution != Solution.Unknown }
            .firstOrNull { (_, solution) -> solution == Solution.Unwinnable }
            ?.first
            ?.takeIf { !it.isStuck }
    }

    /** The search runs on another thread, which the test clock doesn't wait for. */
    private fun askForHint(viewModel: GameViewModel) {
        compose.onNodeWithContentDescription("Hint").performClick()
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.waitForIdle()
            viewModel.hint != null && viewModel.hint != Hint.Thinking
        }
        compose.waitForIdle()
    }

    /** Goes through a save, so that the game is only ever reached by real moves. */
    private fun showOneMoveBefore(ending: GameSession): GameViewModel {
        application.getSharedPreferences("game", Context.MODE_PRIVATE)
            .edit().putString("session", SavedGame.encode(ending.undo())).commit()
        val viewModel = GameViewModel(application)
        setApp(viewModel)
        compose.waitForIdle()
        return viewModel
    }

    /** Plays at random until some deal runs out of moves. */
    private fun stuckGame(): GameSession = (1..200).firstNotNullOf { deal ->
        val random = Random(deal)
        generateSequence(GameSession(FreeCell, deal)) { session ->
            val piles = session.state.piles.keys
            piles.flatMap { from -> piles.map { Move(from, it) } }
                .filter { FreeCell.isLegal(session.state, it) }
                .randomOrNull(random)
                ?.let(session::play)
        }.take(300).firstOrNull { it.isStuck }
    }

    private fun solvedGame(): GameSession {
        val start = GameSession(FreeCell, dealNumber = 1)
        val plan = (FreeCellSolver.solve(start.state) as Solution.Winnable).plan
        return generateSequence(start) { it.play(plan.getValue(it.state)) }.first { it.isWon }
    }

    private fun playAndAsk() {
        show()
        viewModel.onCardTapped(PileId(TABLEAU, 0), 1)
        compose.waitForIdle()
        click("New")
        compose.onNodeWithText(TITLE).assertIsDisplayed()
        screenshot("dialog", compose.onNode(isDialog()))
    }

    private fun openFromMenu(item: String) {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.waitForIdle()
        click(item)
    }

    /** Saves to build/screenshots for a quick look without a device. */
    private fun screenshot(name: String, node: SemanticsNodeInteraction) {
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use {
            node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun setApp(viewModel: GameViewModel) = compose.setContent {
        CompositionLocalProvider(LocalHapticFeedback provides haptics) {
            ZazenTheme(viewModel.darkTheme) { ZazenApp(viewModel) }
        }
    }

    private fun show() {
        setApp(viewModel)
        compose.waitForIdle()
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private companion object {
        const val TITLE = "Leave this game?"
        const val STUCK_TITLE = "No moves left"
        const val UNWINNABLE_TITLE = "This can't be won from here"
    }
}
