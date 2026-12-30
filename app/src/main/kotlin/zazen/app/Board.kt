package zazen.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import zazen.engine.Card
import zazen.engine.GameState
import zazen.engine.PileId
import zazen.engine.PileKind
import zazen.engine.Suit

/** Lifts moving cards above every resting card. */
private const val MOVING_Z = 100f

/**
 * Draws the table. Every card is a direct child of this one layout, never of a pile,
 * so a card keeps its identity and animates freely when it changes pile.
 */
@Composable
fun Board(state: GameState, onCardTap: (PileId, Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val layout = remember(width, height) { BoardLayout(Size(width, height)) }
        val cardSize = with(LocalDensity.current) { layout.cardSize.toDpSize() }

        state.piles.keys.filter { it.kind != PileKind.TABLEAU }.forEach { pile ->
            val suit = if (pile.kind == PileKind.FOUNDATION) Suit.entries[pile.index] else null
            EmptySlot(layout.pileOrigin(pile), cardSize, suit)
        }

        // A stable order keeps each card's composition, and so its animation, in place.
        val placed = remember(state, layout) { placeCards(state, layout) }
        placed.forEach { item ->
            key(item.card) {
                AnimatedCard(item, layout, cardSize, onTap = { onCardTap(item.pile, item.count) })
            }
        }
    }
}

/** [count] is how many cards move if this one is picked up: itself and all those above it. */
private data class PlacedCard(
    val card: Card,
    val pile: PileId,
    val index: Int,
    val count: Int,
    val position: Offset,
)

private fun placeCards(state: GameState, layout: BoardLayout): List<PlacedCard> =
    state.piles.flatMap { (pile, cards) ->
        cards.mapIndexed { i, card ->
            PlacedCard(card, pile, i, cards.size - i, layout.cardPosition(pile, i, cards.size))
        }
    }.sortedWith(compareBy({ it.card.suit }, { it.card.rank }))

@Composable
private fun AnimatedCard(item: PlacedCard, layout: BoardLayout, cardSize: DpSize, onTap: () -> Unit) {
    // Keyed on layout so that rotating or resizing snaps instead of flying.
    val position = remember(layout) { Animatable(item.position, Offset.VectorConverter) }
    LaunchedEffect(position, item.position) {
        position.animateTo(
            item.position,
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        )
    }
    val moving = position.isRunning || position.targetValue != item.position

    Box(
        Modifier
            .zIndex(item.index + if (moving) MOVING_Z else 0f)
            .size(cardSize)
            // Read inside the layer block, so animating redraws without recomposing.
            .graphicsLayer {
                translationX = position.value.x
                translationY = position.value.y
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = item.pile.kind != PileKind.FOUNDATION,
                onClick = onTap,
            ),
    ) {
        CardFace(item.card, cardSize.width)
    }
}

@Composable
private fun EmptySlot(origin: Offset, cardSize: DpSize, suit: Suit?) {
    Box(
        Modifier
            .size(cardSize)
            .graphicsLayer {
                translationX = origin.x
                translationY = origin.y
            }
            .border(1.5.dp, SlotColor, RoundedCornerShape(cardSize.width * 0.1f)),
        contentAlignment = Alignment.Center,
    ) {
        if (suit != null) SuitHint(suit, cardSize.width)
    }
}
