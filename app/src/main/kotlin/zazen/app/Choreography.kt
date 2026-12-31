package zazen.app

import zazen.engine.Card
import zazen.engine.GameSession
import zazen.engine.PileId
import zazen.engine.PileKind
import zazen.engine.Suit
import zazen.engine.Turn

/**
 * When a card sets off for its place, in milliseconds. It may be swept off the table first
 * ([viaDeck]), or spend the delay at a [stop] on the way. If it [keepsPlace], it stays in its
 * pile's stacking order during the delay, instead of rising with the rest of its run.
 */
data class Cue(
    val delay: Int,
    val viaDeck: Boolean = false,
    val stop: Stop? = null,
    val keepsPlace: Boolean = false,
)

/** A place in a pile that a card only passes through. */
data class Stop(val pile: PileId, val index: Int, val pileSize: Int)

/**
 * The timing of one change to the table. Says only when cards move; where they go
 * always comes from [BoardLayout]. Cards without a cue move at once.
 */
class Choreography private constructor(cues: Map<Card, Cue>) {
    private val pending = cues.toMutableMap()

    /** Hands over the cue for [card]. Each is used once, so that later moves aren't delayed by it. */
    fun take(card: Card): Cue = pending.remove(card) ?: AT_ONCE

    companion object {
        val AT_ONCE = Cue(delay = 0)

        /** How long cards take to be swept away before a new deal. */
        const val SWEEP = 220

        private const val RING_STEP = 22

        /** How long the ring takes to form after a win. */
        const val RING = 1_600

        private const val DEAL_STEP = 14
        private const val RUN_STEP = 35
        private const val AUTO_START = 160
        private const val AUTO_STEP = 70
        private const val LANDING = 350

        /** Undo and restart have no cues: going back should feel immediate. */
        fun between(from: GameSession, to: GameSession): Choreography {
            val turn = to.lastTurn
            return Choreography(
                when {
                    from.dealNumber != to.dealNumber -> dealCues(to)
                    turn != null && to.moveCount == from.moveCount + 1 && turn.before == from.state -> turnCues(turn)
                    else -> emptyMap()
                },
            )
        }

        /** Roughly how long [turn] takes until its last card has landed. */
        fun duration(turn: Turn): Int =
            LANDING + if (turn.autoMoves.isEmpty()) 0 else AUTO_START + AUTO_STEP * turn.autoMoves.size

        /** When [card] leaves its foundation for the ring: kings first, taking the suits in turn. */
        fun ringDelay(card: Card): Int =
            ((Card.KING - card.rank) * Suit.entries.size + card.suit.ordinal) * RING_STEP

        /** Row by row across the columns, as a dealer would. */
        private fun dealCues(session: GameSession): Map<Card, Cue> =
            session.state.pilesOf(PileKind.TABLEAU)
                .flatMap { (pile, cards) -> cards.mapIndexed { row, card -> Triple(row, pile.index, card) } }
                .sortedWith(compareBy({ it.first }, { it.second }))
                .mapIndexed { i, (_, _, card) -> card to Cue(i * DEAL_STEP, viaDeck = true) }
                .toMap()

        /** The player's cards leave one after another, then the automatic moves follow in turn. */
        private fun turnCues(turn: Turn): Map<Card, Cue> = buildMap {
            turn.before[turn.move.from].takeLast(turn.move.count).forEachIndexed { i, card ->
                put(card, Cue(i * RUN_STEP))
            }
            var state = turn.before.apply(turn.move)
            val landed = state[turn.move.to]
            turn.autoMoves.forEachIndexed { i, move ->
                val card = state[move.from].last()
                // The player's own card shows where it was played before being sent home.
                val stop = if (card in this) Stop(turn.move.to, landed.indexOf(card), landed.size) else null
                put(card, Cue(AUTO_START + i * AUTO_STEP, stop = stop, keepsPlace = true))
                state = state.apply(move)
            }
        }
    }
}
