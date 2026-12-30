package zazen.engine

import zazen.engine.PileKind.FOUNDATION
import zazen.engine.PileKind.FREE_CELL
import zazen.engine.PileKind.TABLEAU

fun column(index: Int) = PileId(TABLEAU, index)

fun cell(index: Int) = PileId(FREE_CELL, index)

/** Parses cards such as "TH 9S". */
fun cards(text: String): List<Card> = text.split(' ').filter { it.isNotBlank() }.map { code ->
    Card("A23456789TJQK".indexOf(code[0]) + 1, Suit.entries["CDHS".indexOf(code[1])])
}

/** Builds a FreeCell table; missing columns are empty. Need not contain a full deck. */
fun table(
    vararg columns: String,
    free: String = "",
    home: String = "",
    homeCards: List<Card> = cards(home),
) = GameState(
    buildMap {
        val freeCards = cards(free)
        repeat(FreeCell.FREE_CELLS) { put(cell(it), listOfNotNull(freeCards.getOrNull(it))) }
        Suit.entries.forEach { suit ->
            put(PileId(FOUNDATION, suit.ordinal), homeCards.filter { it.suit == suit }.sortedBy { it.rank })
        }
        repeat(FreeCell.COLUMNS) { put(column(it), cards(columns.getOrElse(it) { "" })) }
    },
)
