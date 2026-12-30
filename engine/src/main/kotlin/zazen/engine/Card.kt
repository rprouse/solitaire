package zazen.engine

enum class Suit(val symbol: Char, val isRed: Boolean) {
    CLUBS('♣', false),
    DIAMONDS('♦', true),
    HEARTS('♥', true),
    SPADES('♠', false),
}

/** A playing card. [rank] runs from 1 (ace) to 13 (king). */
data class Card(val rank: Int, val suit: Suit) {
    init {
        require(rank in ACE..KING) { "Rank out of range: $rank" }
    }

    val rankLabel: String
        get() = when (rank) {
            ACE -> "A"
            JACK -> "J"
            QUEEN -> "Q"
            KING -> "K"
            else -> rank.toString()
        }

    override fun toString() = "$rankLabel${suit.symbol}"

    companion object {
        const val ACE = 1
        const val JACK = 11
        const val QUEEN = 12
        const val KING = 13

        /** All 52 cards ordered by rank, then suit: A♣ A♦ A♥ A♠ 2♣ ... */
        val deck: List<Card> = (ACE..KING).flatMap { rank -> Suit.entries.map { Card(rank, it) } }
    }
}
