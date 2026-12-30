package zazen.engine

import zazen.engine.PileKind.FOUNDATION
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU

/** What a solver found out about a position. */
sealed interface Solution {
    /**
     * The game can be won. [plan] holds the next move for each position along one way to do
     * it, not necessarily the shortest. It stays good for as long as the player follows it.
     */
    data class Winnable(val plan: Map<GameState, Move>) : Solution

    /** Proven: every line of play from here has been tried. */
    data object Unwinnable : Solution

    /** The search gave up, so the game may or may not be winnable. */
    data object Unknown : Solution
}

/**
 * Finds a way to win a game of FreeCell, by searching the most promising positions first.
 *
 * It works on a compact copy of the table, as [GameState] is far too slow for looking at
 * hundreds of thousands of positions. The rules are those of [FreeCell], and the tests
 * check that they agree by playing out its solutions there.
 */
object FreeCellSolver {
    /** Bounds the time and memory spent on a position that is hard to settle. */
    const val MAX_POSITIONS = 200_000

    private const val NO_CARD: Byte = -1

    /** Piles are numbered free cells first, then foundations, then columns. */
    private const val FIRST_FOUNDATION = FreeCell.FREE_CELLS
    private const val FIRST_COLUMN = FIRST_FOUNDATION + 4

    /** How strongly to prefer positions that look close to won over short solutions. */
    private const val GREED = 2

    /** Blocks while searching. Gives up once [keepGoing] returns false. */
    fun solve(
        state: GameState,
        maxPositions: Int = MAX_POSITIONS,
        keepGoing: () -> Boolean = { true },
    ): Solution {
        val start = Position.of(state)
        val seen = HashSet<Long>()
        val queue = BucketQueue()
        seen += start.key()
        queue.add(start)
        while (true) {
            val position = queue.poll() ?: return Solution.Unwinnable
            if (position.isWon) return Solution.Winnable(planFor(state, position))
            if (seen.size >= maxPositions || !keepGoing()) return Solution.Unknown
            position.forEachMove { from, to, count ->
                val next = position.play(from, to, count)
                if (seen.add(next.key())) queue.add(next)
            }
        }
    }

    private fun planFor(start: GameState, won: Position): Map<GameState, Move> {
        val moves = generateSequence(won) { it.parent }.mapNotNull { it.move }.toList().asReversed()
        var state = start
        return buildMap {
            for (move in moves) {
                put(state, move)
                state = state.apply(move)
            }
        }
    }

    /** Cards are numbered by rank then suit, so the ace of clubs is 0 and the king of spades 51. */
    private class Position(
        private val columns: Array<ByteArray>,
        private val cells: ByteArray,
        /** How many cards each foundation holds. */
        private val home: ByteArray,
        val parent: Position?,
        val move: Move?,
        private val depth: Int,
    ) {
        val isWon get() = home.all { it.toInt() == Card.KING }

        /**
         * The same for positions that differ only in the order of the columns or free cells,
         * because the hashes are added up. The foundations follow from the other cards.
         */
        fun key(): Long {
            var key = 0L
            for (column in columns) {
                var hash = 1L
                for (card in column) hash = mix(hash + card + 1)
                if (column.isNotEmpty()) key += hash
            }
            for (cell in cells) if (cell != NO_CARD) key += mix(-1L - cell)
            return key
        }

        /** Lower is more promising. */
        fun score(): Int {
            var toDo = Card.deck.size - home.sum()
            for (column in columns) {
                var lowest = Int.MAX_VALUE
                for (card in column) {
                    // Has to move before a lower card under it can go home.
                    if (rank(card) > lowest) toDo++ else lowest = rank(card)
                }
            }
            toDo += cells.count { it != NO_CARD }
            return depth + GREED * toDo
        }

        inline fun forEachMove(action: (from: Int, to: Int, count: Int) -> Unit) {
            val tops = ByteArray(FIRST_COLUMN + columns.size) { NO_CARD }
            cells.copyInto(tops)
            columns.forEachIndexed { i, column -> if (column.isNotEmpty()) tops[FIRST_COLUMN + i] = column.last() }

            // A safe move home can't hurt, so nothing else is worth trying.
            val safe = tops.indices.firstOrNull { tops[it] != NO_CARD && goesHome(tops[it]) && isSafe(tops[it]) }
            if (safe != null) {
                action(safe, FIRST_FOUNDATION + suit(tops[safe]), 1)
                return
            }

            // Empty cells are all alike, as are empty columns, so only the first of each matters.
            val emptyCell = cells.indexOf(NO_CARD)
            val emptyColumn = columns.indexOfFirst { it.isEmpty() }
            val freeCells = cells.count { it == NO_CARD }
            val emptyColumns = columns.count { it.isEmpty() }
            val longest = (freeCells + 1) shl emptyColumns

            for (from in tops.indices) {
                val top = tops[from]
                if (top == NO_CARD) continue
                if (goesHome(top)) action(from, FIRST_FOUNDATION + suit(top), 1)

                val source = if (from >= FIRST_COLUMN) columns[from - FIRST_COLUMN] else null
                val run = if (source == null) 1 else runLength(source)
                for (i in columns.indices) {
                    val target = tops[FIRST_COLUMN + i]
                    if (target == NO_CARD || FIRST_COLUMN + i == from) continue
                    // Ranks in a run go up one at a time, so only one length can fit.
                    val count = rank(target) - rank(top)
                    if (count !in 1..minOf(run, longest)) continue
                    val lead = if (source == null) top else source[source.size - count]
                    if (isRed(lead) != isRed(target)) action(from, FIRST_COLUMN + i, count)
                }
                if (emptyColumn >= 0) {
                    // An empty column can't also be a stopover. Moving a whole column achieves nothing.
                    val most = minOf(run, longest / 2, if (source == null) 1 else source.size - 1)
                    for (count in 1..most) action(from, FIRST_COLUMN + emptyColumn, count)
                }
                if (source != null && emptyCell >= 0) action(from, emptyCell, 1)
            }
        }

        fun play(from: Int, to: Int, count: Int): Position {
            val newColumns = columns.copyOf()
            var newCells = cells
            var newHome = home
            val moved: ByteArray
            if (from >= FIRST_COLUMN) {
                val source = columns[from - FIRST_COLUMN]
                moved = source.copyOfRange(source.size - count, source.size)
                newColumns[from - FIRST_COLUMN] = source.copyOf(source.size - count)
            } else {
                moved = byteArrayOf(cells[from])
                newCells = cells.copyOf().also { it[from] = NO_CARD }
            }
            when {
                to >= FIRST_COLUMN -> newColumns[to - FIRST_COLUMN] = columns[to - FIRST_COLUMN] + moved
                to >= FIRST_FOUNDATION -> newHome = home.copyOf().also { it[to - FIRST_FOUNDATION]++ }
                else -> newCells = newCells.copyOf().also { it[to] = moved.single() }
            }
            return Position(newColumns, newCells, newHome, this, Move(pile(from), pile(to), count), depth + 1)
        }

        private fun goesHome(card: Byte) = home[suit(card)] + 1 == rank(card)

        /** See [FreeCell.safeAutoMove]. */
        private fun isSafe(card: Byte) =
            rank(card) <= 2 || home.indices.all { isRed(it) == isRed(card) || home[it] >= rank(card) - 1 }

        private fun runLength(column: ByteArray): Int {
            var length = 1
            while (length < column.size) {
                val upper = column[column.size - length]
                val lower = column[column.size - length - 1]
                if (rank(lower) != rank(upper) + 1 || isRed(lower) == isRed(upper)) break
                length++
            }
            return length
        }

        companion object {
            fun of(state: GameState) = Position(
                columns = Array(FreeCell.COLUMNS) { i ->
                    val cards = state[PileId(TABLEAU, i)]
                    ByteArray(cards.size) { number(cards[it]) }
                },
                cells = ByteArray(FreeCell.FREE_CELLS) { i ->
                    state[PileId(FREE_CELL, i)].firstOrNull()?.let(::number) ?: NO_CARD
                },
                home = ByteArray(Suit.entries.size) { state[PileId(FOUNDATION, it)].size.toByte() },
                parent = null,
                move = null,
                depth = 0,
            )

            private fun number(card: Card) = ((card.rank - 1) * 4 + card.suit.ordinal).toByte()
        }
    }

    private fun rank(card: Byte) = card / 4 + 1
    private fun suit(card: Byte) = card % 4
    private fun isRed(card: Byte) = isRed(suit(card))
    private fun isRed(suit: Int) = suit == Suit.DIAMONDS.ordinal || suit == Suit.HEARTS.ordinal

    private val piles =
        List(FreeCell.FREE_CELLS) { PileId(FREE_CELL, it) } +
            Suit.entries.map(FreeCell::foundation) +
            List(FreeCell.COLUMNS) { PileId(TABLEAU, it) }

    private fun pile(number: Int) = piles[number]

    /** The SplitMix64 finaliser: spreads any change over all 64 bits. */
    private fun mix(value: Long): Long {
        var z = value * -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    /** A priority queue for small whole scores. Among equals, the newest comes first. */
    private class BucketQueue {
        private val buckets = ArrayList<ArrayList<Position>>()
        private var lowest = 0

        fun add(position: Position) {
            val score = position.score()
            while (buckets.size <= score) buckets += ArrayList<Position>()
            buckets[score] += position
            lowest = minOf(lowest, score)
        }

        fun poll(): Position? {
            while (lowest < buckets.size) {
                buckets[lowest].removeLastOrNull()?.let { return it }
                lowest++
            }
            return null
        }
    }
}
