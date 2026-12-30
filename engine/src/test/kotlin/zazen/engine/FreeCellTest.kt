package zazen.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU

class FreeCellTest {

    @Test
    fun `deal 1 matches the published layout`() = assertDeal(
        1,
        """
        JD 2D 9H JC 5D 7H 7C 5H
        KD KC 9S 5S AD QC KH 3H
        2S KS 9D QD JS AS AH 3C
        4C 5C TS QH 4H AC 4D 7S
        3S TD 4S TH 8H 2C JH 7D
        6D 8S 8D QS 6C 3D 8C TC
        6S 9C 2H 6H
        """,
    )

    @Test
    fun `deal 617 matches the published layout`() = assertDeal(
        617,
        """
        7D AD 5C 3S 5S 8C 2D AH
        TD 7S QD AC 6D 8H AS KH
        TH QC 3H 9D 6S 8D 3D TC
        KD 5H 9S 3C 8S 7H 4D JS
        4C QS 9C 9H 7C 6H 2C 2S
        4S TS 2H 5D JC 6C JH QH
        JD KS KC 4H
        """,
    )

    @Test
    fun `every deal uses each card once`() {
        for (deal in listOf(1, 2, 31_999, Int.MAX_VALUE)) {
            assertEquals(Card.deck.toSet(), FreeCell.deal(deal).piles.values.flatten().toSet())
        }
    }

    @Test
    fun `tableau builds down in alternating colours`() {
        val state = table("8S", "7H", "7C", "6S")
        assertTrue(FreeCell.isLegal(state, Move(column(1), column(0))))
        assertFalse(FreeCell.isLegal(state, Move(column(2), column(0))), "same colour")
        assertFalse(FreeCell.isLegal(state, Move(column(3), column(0))), "wrong rank")
    }

    @Test
    fun `free cell holds one card`() {
        val state = table("8S 7H", free = "KC")
        assertFalse(FreeCell.isLegal(state, Move(column(0), cell(0))))
        assertTrue(FreeCell.isLegal(state, Move(column(0), cell(1))))
        assertFalse(FreeCell.isLegal(state, Move(column(0), cell(1), count = 2)))
    }

    @Test
    fun `foundation builds up by suit`() {
        val state = table("2H", "2S", "3H", home = "AH")
        val hearts = FreeCell.foundation(Suit.HEARTS)
        assertTrue(FreeCell.isLegal(state, Move(column(0), hearts)))
        assertFalse(FreeCell.isLegal(state, Move(column(1), hearts)))
        assertFalse(FreeCell.isLegal(state, Move(column(2), hearts)))
        assertFalse(FreeCell.isLegal(state, Move(hearts, cell(0))), "cards stay home")
    }

    @Test
    fun `run length is limited by free cells and empty columns`() {
        val full = arrayOf("KS", "KS", "KS", "KS", "KS", "KS", "KS", "KS")
        assertEquals(5, FreeCell.maxRunLength(table(*full), column(0)))
        assertEquals(2, FreeCell.maxRunLength(table(*full, free = "AC 2C 3C"), column(0)))

        val twoEmpty = table(*full.copyOf(6).requireNoNulls(), free = "AC 2C 3C")
        assertEquals(8, FreeCell.maxRunLength(twoEmpty, column(0)))
        assertEquals(4, FreeCell.maxRunLength(twoEmpty, column(7)), "target cannot be a stopover")
    }

    @Test
    fun `only ordered runs within the limit move together`() {
        val filler = arrayOf("KS", "KS", "KS", "KS", "KS")
        val run = table("9C 8D 7S 6H", "9S", "9H 8C 8D", *filler, free = "AC")
        assertTrue(FreeCell.isLegal(run, Move(column(0), column(1), count = 3)))
        assertFalse(FreeCell.isLegal(run, Move(column(2), column(1), count = 2)), "not a run")

        val cramped = table("9C 8D 7S 6H", "9S", "KS", *filler, free = "AC 2C 3C")
        assertFalse(FreeCell.isLegal(cramped, Move(column(0), column(1), count = 3)), "too long")
    }

    @Test
    fun `only ordered runs outside the foundations can be picked up`() {
        val state = table("9C 8D 7S", "9H 8C 8D", free = "KC", home = "AH")
        assertTrue(FreeCell.canPickUp(state, column(0), 3))
        assertTrue(FreeCell.canPickUp(state, cell(0), 1))
        assertFalse(FreeCell.canPickUp(state, column(1), 2), "not a run")
        assertFalse(FreeCell.canPickUp(state, column(0), 4), "too many")
        assertFalse(FreeCell.canPickUp(state, column(2), 1), "empty column")
        assertFalse(FreeCell.canPickUp(state, FreeCell.foundation(Suit.HEARTS), 1))
    }

    @Test
    fun `suggestion prefers foundation then column then free cell`() {
        assertEquals(
            FreeCell.foundation(Suit.HEARTS),
            FreeCell.suggestMove(table("AH", "2S"), column(0), 1)?.to,
        )
        assertEquals(column(1), FreeCell.suggestMove(table("KS 7H", "8S"), column(0), 1)?.to)
        assertEquals(cell(0), FreeCell.suggestMove(table("KS 7H", "9S"), column(0), 1)?.to)
    }

    @Test
    fun `no suggestion when a card is stuck`() {
        val state = table("7H", "9S", "KS", "KS", "KS", "KS", "KS", "KS", free = "QC QC QC QC")
        assertNull(FreeCell.suggestMove(state, column(0), 1))
    }

    @Test
    fun `moves run out only when nothing at all can move`() {
        val columns = arrayOf("7H", "9S", "KS", "KS", "KS", "KS", "KS", "KS")
        assertFalse(FreeCell.hasMoves(table(*columns, free = "QC QC QC QC")))
        assertTrue(FreeCell.hasMoves(table(*columns, free = "QC QC QC")), "empty free cell")
        assertTrue(FreeCell.hasMoves(table(*columns.copyOf(7).requireNoNulls(), free = "QC QC QC QC")), "empty column")
        assertTrue(FreeCell.hasMoves(table(*columns, free = "QC QC QC 8D")), "8D fits on 9S")
        assertTrue(FreeCell.hasMoves(table(*columns, free = "QC QC QC AD")), "ace can go home")
    }

    @Test
    fun `auto move waits while a card may still be needed`() {
        // The black twos could still be placed on the 3H.
        assertNull(FreeCell.safeAutoMove(table("3H", home = "AH 2H AS AC")))
        assertEquals(
            Move(column(0), FreeCell.foundation(Suit.HEARTS)),
            FreeCell.safeAutoMove(table("3H", home = "AH 2H AS AC 2S 2C")),
        )
    }

    private fun assertDeal(number: Int, rows: String) {
        val expected = List(FreeCell.COLUMNS) { mutableListOf<Card>() }
        rows.trim().lines().forEach { row ->
            cards(row).forEachIndexed { i, card -> expected[i] += card }
        }
        assertEquals(expected, FreeCell.deal(number).pilesOf(TABLEAU).values.toList())
    }
}
