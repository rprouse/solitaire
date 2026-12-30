package zazen.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import zazen.engine.FreeCell
import zazen.engine.PileId
import zazen.engine.PileKind

/**
 * Works out where everything goes on a FreeCell table of the given size, in pixels.
 * Card positions are a pure function of game state, which is what lets every kind
 * of change (move, undo, new deal) share the same animation.
 */
class BoardLayout(private val board: Size) {
    private val gap = board.width * 0.012f

    /** Width-limited in portrait, height-limited in landscape. */
    val cardSize: Size = run {
        val fromWidth = (board.width - gap * (FreeCell.COLUMNS + 1)) / FreeCell.COLUMNS
        val fromHeight = board.height * 0.24f / ASPECT
        val width = minOf(fromWidth, fromHeight)
        Size(width, width * ASPECT)
    }

    private val left =
        (board.width - cardSize.width * FreeCell.COLUMNS - gap * (FreeCell.COLUMNS - 1)) / 2

    private val tableauTop = gap + cardSize.height + gap * 3

    /** Just below the board, where cards are swept to and dealt from. */
    val deckPosition = Offset((board.width - cardSize.width) / 2, board.height + cardSize.height)

    fun pileOrigin(pile: PileId): Offset {
        val column = if (pile.kind == PileKind.FOUNDATION) FreeCell.FREE_CELLS + pile.index else pile.index
        return Offset(
            x = left + column * (cardSize.width + gap),
            y = if (pile.kind == PileKind.TABLEAU) tableauTop else gap,
        )
    }

    /** Position of card [index] in a [pile] of [pileSize]. Long columns are squeezed to fit. */
    fun cardPosition(pile: PileId, index: Int, pileSize: Int): Offset {
        val origin = pileOrigin(pile)
        if (pile.kind != PileKind.TABLEAU || index == 0) return origin
        val available = board.height - tableauTop - cardSize.height - gap
        val fan = minOf(cardSize.height * MAX_FAN, available / (pileSize - 1))
        return origin.copy(y = origin.y + fan * index)
    }

    private val ringRadius = (minOf(board.width, board.height) - cardSize.height) / 2 - gap

    /** The side of the largest square that fits inside the ring of cards. */
    val ringInterior: Float = (ringRadius - cardSize.height / 2) * sqrt(2f)

    /** Direction from the centre of the ring to card [index] of [count], in degrees clockwise from the right. */
    private fun ringAngle(index: Int, count: Int) = RING_START + RING_SWEEP * index / (count - 1)

    /** Places a won game's cards in an enso, a circle left slightly open. */
    fun ringPosition(index: Int, count: Int): Offset {
        val angle = Math.toRadians(ringAngle(index, count).toDouble())
        return Offset(
            x = (board.width - cardSize.width) / 2 + ringRadius * cos(angle).toFloat(),
            y = (board.height - cardSize.height) / 2 + ringRadius * sin(angle).toFloat(),
        )
    }

    /** Turns a card in the ring so that its top points outwards, by at most half a turn. */
    fun ringRotation(index: Int, count: Int): Float {
        val rotation = ringAngle(index, count) + 90
        return if (rotation > 180) rotation - 360 else rotation
    }

    /**
     * The pile among [candidates] that a card dropped at [card] covers most, or null if it
     * covers none of them well enough. A column accepts drops anywhere along its length.
     */
    fun dropTarget(card: Offset, candidates: Collection<PileId>): PileId? {
        val dropped = Rect(card, cardSize)
        return candidates
            .associateWith { overlap(dropped, dropArea(it)) }
            .filterValues { it >= MIN_OVERLAP * cardSize.width * cardSize.height }
            .maxByOrNull { it.value }
            ?.key
    }

    private fun dropArea(pile: PileId): Rect {
        val slot = Rect(pileOrigin(pile), cardSize)
        return if (pile.kind == PileKind.TABLEAU) slot.copy(bottom = Float.POSITIVE_INFINITY) else slot
    }

    private fun overlap(a: Rect, b: Rect): Float {
        val shared = a.intersect(b)
        return if (shared.isEmpty) 0f else shared.width * shared.height
    }

    private companion object {
        const val RING_START = -60f
        const val RING_SWEEP = 330f
        const val MIN_OVERLAP = 0.25f
        const val ASPECT = 1.45f
        const val MAX_FAN = 0.38f
    }
}
