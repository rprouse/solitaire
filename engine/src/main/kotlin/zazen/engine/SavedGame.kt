package zazen.engine

/**
 * Converts a FreeCell session to and from one line of text, for example
 * `freecell/1 617 T0-C0-1 T3-T5-2`: format version, deal number, then each move as
 * source, destination and card count. Decoding replays the moves, so undo still works.
 * A move played with safe automatic moves switched off ends in `m`, for manual.
 * Moves that were taken back are included, followed by `U` and how many there are.
 */
object SavedGame {
    /** Bump when a rule change would make old moves replay differently. */
    private const val HEADER = "freecell/1"
    private const val MANUAL = "m"

    private val codes = mapOf(
        PileKind.FREE_CELL to "C",
        PileKind.FOUNDATION to "F",
        PileKind.TABLEAU to "T",
    )
    private val kinds = codes.entries.associate { (kind, code) -> code to kind }
    private val undonePattern = Regex("U(\\d{1,6})")
    private val movePattern = Regex("([CFT])(\\d{1,2})-([CFT])(\\d{1,2})-(\\d{1,2})")

    fun encode(session: GameSession): String =
        buildList {
            add(HEADER)
            add(session.dealNumber.toString())
            (session.turns + session.undone.asReversed()).mapTo(this, ::encodeTurn)
            if (session.canRedo) add("U${session.undone.size}")
        }.joinToString(" ")

    /** Returns null if [text] is damaged, from another version, or contains an illegal move. */
    fun decode(text: String): GameSession? {
        val parts = text.split(' ')
        if (parts.size < 2 || parts[0] != HEADER) return null
        val dealNumber = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val undone = undonePattern.matchEntire(parts.last())?.let { it.groupValues[1].toInt() }
        val moves = parts.drop(2).dropLast(if (undone == null) 0 else 1)
        if (undone != null && undone > moves.size) return null

        val latest = moves.fold(GameSession(FreeCell, dealNumber)) { session, code ->
            val move = decodeMove(code.removeSuffix(MANUAL)) ?: return null
            session.play(move, safeMoves = !code.endsWith(MANUAL)) ?: return null
        }
        return (1..(undone ?: 0)).fold(latest) { session, _ -> session.undo() }
    }

    private fun encodeTurn(turn: Turn) = encodeMove(turn.move) + if (turn.safeMoves) "" else MANUAL

    private fun encodeMove(move: Move) = "${encodePile(move.from)}-${encodePile(move.to)}-${move.count}"

    private fun encodePile(pile: PileId) = "${codes.getValue(pile.kind)}${pile.index}"

    private fun decodeMove(code: String): Move? {
        val (fromKind, from, toKind, to, count) = movePattern.matchEntire(code)?.destructured ?: return null
        return Move(
            from = PileId(kinds.getValue(fromKind), from.toInt()),
            to = PileId(kinds.getValue(toKind), to.toInt()),
            count = count.toInt(),
        )
    }
}
