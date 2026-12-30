package zazen.engine

import zazen.engine.PileKind.FOUNDATION
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU

/** FreeCell. See docs/freecell.md for the rule choices made here. */
object FreeCell : Ruleset {
    const val FREE_CELLS = 4
    const val COLUMNS = 8

    /** The classic numbered deals, minus the one known to be unsolvable. */
    val solvableDeals: List<Int> = (1..32_000) - 11_982

    override fun deal(dealNumber: Int): GameState {
        // The widely shared deal numbering: a 31-bit LCG drives the shuffle.
        // Int overflow is harmless because only the low 31 bits are kept.
        var seed = dealNumber
        val remaining = Card.deck.toMutableList()
        val columns = List(COLUMNS) { mutableListOf<Card>() }
        repeat(Card.deck.size) { i ->
            seed = (seed * 214_013 + 2_531_011) and Int.MAX_VALUE
            val pick = (seed ushr 16) % remaining.size
            val last = remaining.lastIndex
            columns[i % COLUMNS] += remaining[pick]
            remaining[pick] = remaining[last]
            remaining.removeAt(last)
        }
        return GameState(
            buildMap {
                repeat(FREE_CELLS) { put(PileId(FREE_CELL, it), emptyList()) }
                Suit.entries.forEach { put(foundation(it), emptyList()) }
                columns.forEachIndexed { i, cards -> put(PileId(TABLEAU, i), cards.toList()) }
            },
        )
    }

    override fun canPickUp(state: GameState, from: PileId, count: Int): Boolean {
        val source = state.piles[from] ?: return false
        return from.kind != FOUNDATION && count in 1..source.size && isRun(source.takeLast(count))
    }

    override fun isLegal(state: GameState, move: Move): Boolean {
        val target = state.piles[move.to] ?: return false
        if (move.from == move.to || !canPickUp(state, move.from, move.count)) return false

        val cards = state[move.from].takeLast(move.count)
        return when (move.to.kind) {
            FREE_CELL -> cards.size == 1 && target.isEmpty()
            FOUNDATION ->
                cards.size == 1 &&
                    move.to == foundation(cards.single().suit) &&
                    cards.single().rank == target.size + 1
            TABLEAU ->
                (target.isEmpty() || stacks(cards.first(), on = target.last())) &&
                    cards.size <= maxRunLength(state, move.to)
        }
    }

    override fun isWon(state: GameState): Boolean =
        state.pilesOf(FOUNDATION).values.all { it.size == Card.KING }

    /**
     * Single cards are enough to check: a run needs a spare cell or column to move
     * through, and then a single card could move there too.
     */
    override fun hasMoves(state: GameState): Boolean =
        state.piles.keys.any { from -> state.piles.keys.any { isLegal(state, Move(from, it)) } }

    override fun suggestMove(state: GameState, from: PileId, count: Int): Move? {
        val cards = state[from].takeLast(count)
        if (cards.isEmpty()) return null
        val columns = state.pilesOf(TABLEAU)
        val occupied = columns.filterValues { it.isNotEmpty() }.keys
        // Moving a whole column into an empty one achieves nothing.
        val movesWholeColumn = from.kind == TABLEAU && count == state[from].size
        val empty = if (movesWholeColumn) emptySet() else columns.keys - occupied
        // Shuffling between free cells achieves nothing either.
        val freeCells = if (from.kind == FREE_CELL) emptySet() else state.pilesOf(FREE_CELL).keys

        return (listOf(foundation(cards.last().suit)) + occupied + freeCells + empty)
            .map { Move(from, it, count) }
            .firstOrNull { isLegal(state, it) }
    }

    override fun safeAutoMove(state: GameState): Move? =
        (state.pilesOf(TABLEAU) + state.pilesOf(FREE_CELL)).firstNotNullOfOrNull { (id, cards) ->
            cards.lastOrNull()
                ?.takeIf { isSafeOnFoundation(state, it) }
                ?.let { Move(id, foundation(it.suit)) }
                ?.takeIf { isLegal(state, it) }
        }

    override fun finishingMoves(state: GameState): List<Move> {
        var current = state
        // Playing a card home never blocks another, so trying them in any order is enough.
        // Lowest first makes the suits rise together.
        val moves = generateSequence {
            (current.pilesOf(TABLEAU) + current.pilesOf(FREE_CELL))
                .filterValues { it.isNotEmpty() }
                .map { (id, cards) -> cards.last() to Move(id, foundation(cards.last().suit)) }
                .filter { (_, move) -> isLegal(current, move) }
                .minByOrNull { (card, _) -> card.rank }
                ?.second
        }.onEach { current = current.apply(it) }.toList()
        return if (isWon(current)) moves else emptyList()
    }

    fun foundation(suit: Suit) = PileId(FOUNDATION, suit.ordinal)

    /**
     * The longest run that can move to [target] by shuttling single cards through
     * empty free cells and empty columns. An empty target cannot also be a stopover.
     */
    fun maxRunLength(state: GameState, target: PileId): Int {
        val freeCells = state.pilesOf(FREE_CELL).values.count { it.isEmpty() }
        val emptyColumns = state.pilesOf(TABLEAU).count { (id, cards) -> cards.isEmpty() && id != target }
        return (freeCells + 1) shl emptyColumns
    }

    private fun stacks(card: Card, on: Card) =
        card.rank == on.rank - 1 && card.suit.isRed != on.suit.isRed

    private fun isRun(cards: List<Card>) =
        cards.zipWithNext().all { (lower, upper) -> stacks(upper, on = lower) }

    /**
     * Only opposite-colour cards one rank lower could ever need to sit on [card],
     * so once those are on their foundations it is no longer useful in play.
     */
    private fun isSafeOnFoundation(state: GameState, card: Card) =
        card.rank <= 2 || Suit.entries
            .filter { it.isRed != card.suit.isRed }
            .all { state[foundation(it)].size >= card.rank - 1 }
}
