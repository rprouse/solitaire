package zazen.engine

/**
 * A move the player made, the table as it was beforehand, and the automatic moves that
 * followed, in order. [safeMoves] records whether safe automatic moves were switched on.
 */
data class Turn(
    val before: GameState,
    val move: Move,
    val autoMoves: List<Move> = emptyList(),
    val safeMoves: Boolean = true,
) {
    val after: GameState get() = autoMoves.fold(before.apply(move), GameState::apply)
}

/** A game in progress. Immutable: playing and undoing return a new session. */
data class GameSession(
    val rules: Ruleset,
    val dealNumber: Int,
    val state: GameState = rules.deal(dealNumber),
    val turns: List<Turn> = emptyList(),
    /** Turns taken back, the most recent last. */
    val undone: List<Turn> = emptyList(),
) {
    val lastTurn: Turn? get() = turns.lastOrNull()
    val moveCount: Int get() = turns.size
    val canUndo: Boolean get() = turns.isNotEmpty()
    val canRedo: Boolean get() = undone.isNotEmpty()
    val isWon: Boolean get() = rules.isWon(state)

    /** True when no legal move is left. The game may be unwinnable long before this. */
    val isStuck: Boolean get() = !isWon && !rules.hasMoves(state)

    /**
     * Plays [move], followed by any safe automatic moves if [safeMoves] is set, as a single
     * undo step. If the rest of the game is then only a matter of sending cards home,
     * finishes it too, whatever the setting. Returns null if the move is illegal.
     */
    fun play(move: Move, safeMoves: Boolean = true): GameSession? {
        if (!rules.isLegal(state, move)) return null
        var settled = state.apply(move)
        val autoMoves = generateSequence { if (safeMoves) rules.safeAutoMove(settled) else null }
            .onEach { settled = settled.apply(it) }
            .toList()
        val turn = Turn(state, move, autoMoves + rules.finishingMoves(settled), safeMoves)
        return copy(state = turn.after, turns = turns + turn, undone = emptyList())
    }

    /** The same deal from the beginning, with no history. */
    fun restart(): GameSession =
        copy(state = turns.firstOrNull()?.before ?: state, turns = emptyList(), undone = emptyList())

    fun undo(): GameSession {
        val turn = lastTurn ?: return this
        return copy(state = turn.before, turns = turns.dropLast(1), undone = undone + turn)
    }

    fun redo(): GameSession {
        val turn = undone.lastOrNull() ?: return this
        return copy(state = turn.after, turns = turns + turn, undone = undone.dropLast(1))
    }
}
