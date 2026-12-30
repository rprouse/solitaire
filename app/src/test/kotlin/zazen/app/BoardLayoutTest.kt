package zazen.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import zazen.engine.PileId
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU

class BoardLayoutTest {
    private val layout = BoardLayout(Size(1000f, 2000f))
    private val card = layout.cardSize
    private val first = PileId(TABLEAU, 0)
    private val second = PileId(TABLEAU, 1)

    @Test
    fun `drop goes to the pile covered most`() {
        val nudged = layout.pileOrigin(first) + Offset(card.width * 0.3f, 0f)
        assertEquals(first, layout.dropTarget(nudged, listOf(first, second)))
        val pushed = layout.pileOrigin(first) + Offset(card.width * 0.7f, 0f)
        assertEquals(second, layout.dropTarget(pushed, listOf(first, second)))
    }

    @Test
    fun `columns accept drops below their cards but free cells do not`() {
        val low = Offset(0f, card.height * 5)
        assertEquals(first, layout.dropTarget(layout.pileOrigin(first) + low, listOf(first)))
        val cell = PileId(FREE_CELL, 0)
        assertNull(layout.dropTarget(layout.pileOrigin(cell) + low, listOf(cell)))
    }

    @Test
    fun `barely touching a pile is not a drop`() {
        val grazing = layout.pileOrigin(first) + Offset(card.width * 0.9f, 0f)
        assertNull(layout.dropTarget(grazing, listOf(first)))
    }

    @Test
    fun `long columns stay on the board`() {
        for (board in listOf(Size(1000f, 2000f), Size(2000f, 900f))) {
            val squeezed = BoardLayout(board)
            val last = squeezed.cardPosition(first, index = 18, pileSize = 19)
            assertTrue(last.y + squeezed.cardSize.height <= board.height)
        }
    }
}
