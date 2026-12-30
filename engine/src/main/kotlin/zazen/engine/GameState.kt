package zazen.engine

enum class PileKind { FREE_CELL, FOUNDATION, TABLEAU }

data class PileId(val kind: PileKind, val index: Int)

/** Moves the top [count] cards of [from] onto [to], preserving their order. */
data class Move(val from: PileId, val to: PileId, val count: Int = 1)

/** An immutable snapshot of the table. The last card in each pile is its top card. */
data class GameState(val piles: Map<PileId, List<Card>>) {

    operator fun get(id: PileId): List<Card> = piles.getValue(id)

    fun pilesOf(kind: PileKind): Map<PileId, List<Card>> = piles.filterKeys { it.kind == kind }

    /** Applies [move] without checking any rules; see [Ruleset.isLegal]. */
    fun apply(move: Move): GameState {
        val source = this[move.from]
        return GameState(
            piles + mapOf(
                move.from to source.dropLast(move.count),
                move.to to this[move.to] + source.takeLast(move.count),
            ),
        )
    }
}
