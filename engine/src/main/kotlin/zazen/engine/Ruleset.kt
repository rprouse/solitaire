package zazen.engine

/** The rules of one solitaire variant. Implementations are stateless. */
interface Ruleset {
    /** Deals a new game. The same [dealNumber] always produces the same layout. */
    fun deal(dealNumber: Int): GameState

    fun isLegal(state: GameState, move: Move): Boolean

    /** Whether the top [count] cards of [from] may be lifted together, wherever they end up. */
    fun canPickUp(state: GameState, from: PileId, count: Int): Boolean

    fun isWon(state: GameState): Boolean

    /** Whether any legal move remains, however pointless. */
    fun hasMoves(state: GameState): Boolean

    /** The most useful legal move for the top [count] cards of [from], or null if there is none. */
    fun suggestMove(state: GameState, from: PileId, count: Int): Move?

    /** A move that can be played for the player because it can never hurt, or null. */
    fun safeAutoMove(state: GameState): Move?

    /** The moves that win from here using the foundations alone, or empty if more play is needed. */
    fun finishingMoves(state: GameState): List<Move>
}
