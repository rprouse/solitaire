package zazen.engine

/** A move the player made, and the table as it was beforehand. */
data class Turn(val before: GameState, val move: Move)

/** A game in progress. Immutable: playing and undoing return a new session. */
data class GameSession(
    val rules: Ruleset,
    val dealNumber: Int,
    val state: GameState = rules.deal(dealNumber),
    private val history: List<Turn> = emptyList(),
) {
    /** The player's moves so far. Automatic moves are left out, as they follow from these. */
    val moves: List<Move> get() = history.map { it.move }
    val moveCount: Int get() = history.size
    val canUndo: Boolean get() = history.isNotEmpty()
    val isWon: Boolean get() = rules.isWon(state)

    /**
     * Plays [move] followed by any safe automatic moves, as a single undo step.
     * Returns null if the move is illegal.
     */
    fun play(move: Move): GameSession? {
        if (!rules.isLegal(state, move)) return null
        val settled = generateSequence(state.apply(move)) { current ->
            rules.safeAutoMove(current)?.let(current::apply)
        }.last()
        return copy(state = settled, history = history + Turn(state, move))
    }

    /** The same deal from the beginning, with no history. */
    fun restart(): GameSession =
        if (canUndo) copy(state = history.first().before, history = emptyList()) else this

    fun undo(): GameSession =
        if (canUndo) copy(state = history.last().before, history = history.dropLast(1)) else this
}
