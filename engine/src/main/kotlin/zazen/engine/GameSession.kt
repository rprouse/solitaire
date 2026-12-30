package zazen.engine

/** A game in progress. Immutable: playing and undoing return a new session. */
data class GameSession(
    val rules: Ruleset,
    val dealNumber: Int,
    val state: GameState = rules.deal(dealNumber),
    private val history: List<GameState> = emptyList(),
) {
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
        return copy(state = settled, history = history + state)
    }

    fun undo(): GameSession =
        if (canUndo) copy(state = history.last(), history = history.dropLast(1)) else this
}
