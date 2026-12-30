package zazen.engine

/**
 * A move the player made, the table as it was beforehand, and the automatic moves
 * that followed, in order.
 */
data class Turn(val before: GameState, val move: Move, val autoMoves: List<Move> = emptyList())

/** A game in progress. Immutable: playing and undoing return a new session. */
data class GameSession(
    val rules: Ruleset,
    val dealNumber: Int,
    val state: GameState = rules.deal(dealNumber),
    private val history: List<Turn> = emptyList(),
    /** Moves taken back, the most recent last. */
    val undone: List<Move> = emptyList(),
) {
    /** The player's moves so far. Automatic moves are left out, as they follow from these. */
    val moves: List<Move> get() = history.map { it.move }
    val lastTurn: Turn? get() = history.lastOrNull()
    val moveCount: Int get() = history.size
    val canUndo: Boolean get() = history.isNotEmpty()
    val canRedo: Boolean get() = undone.isNotEmpty()
    val isWon: Boolean get() = rules.isWon(state)

    /** True when no legal move is left. The game may be unwinnable long before this. */
    val isStuck: Boolean get() = !isWon && !rules.hasMoves(state)

    /**
     * Plays [move] followed by any safe automatic moves, as a single undo step. If the
     * rest of the game is then only a matter of sending cards home, finishes it too.
     * Returns null if the move is illegal.
     */
    fun play(move: Move): GameSession? {
        if (!rules.isLegal(state, move)) return null
        var settled = state.apply(move)
        val safeMoves = generateSequence { rules.safeAutoMove(settled) }
            .onEach { settled = settled.apply(it) }
            .toList()
        val finishingMoves = rules.finishingMoves(settled)
        settled = finishingMoves.fold(settled, GameState::apply)
        return copy(
            state = settled,
            history = history + Turn(state, move, safeMoves + finishingMoves),
            undone = emptyList(),
        )
    }

    /** The same deal from the beginning, with no history. */
    fun restart(): GameSession =
        if (canUndo) copy(state = history.first().before, history = emptyList(), undone = emptyList()) else this

    fun undo(): GameSession {
        val turn = lastTurn ?: return this
        return copy(state = turn.before, history = history.dropLast(1), undone = undone + turn.move)
    }

    fun redo(): GameSession {
        val move = undone.lastOrNull() ?: return this
        return play(move)?.copy(undone = undone.dropLast(1)) ?: this
    }
}
