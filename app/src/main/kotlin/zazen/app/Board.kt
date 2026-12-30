package zazen.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import zazen.engine.Card
import zazen.engine.GameSession
import zazen.engine.GameState
import zazen.engine.Move
import zazen.engine.PileId
import zazen.engine.PileKind
import zazen.engine.Suit

/** Lifts moving cards above every resting card, and held cards above those. */
private const val MOVING_Z = 100f
private const val HELD_Z = 200f

private typealias CardPosition = Animatable<Offset, AnimationVector2D>

/**
 * Draws the table. Every card is a direct child of this one layout, never of a pile,
 * so a card keeps its identity and animates freely when it changes pile.
 */
@Composable
fun Board(
    session: GameSession,
    onCardTap: (PileId, Int) -> Unit,
    onMove: (Move) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = session.state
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
        // Rebuilt with the layout, so that rotating or resizing snaps instead of flying.
        val positions: Map<Card, CardPosition> = remember(layout) {
            placed.associate { it.card to Animatable(it.position, Offset.VectorConverter) }
        }
        // Any change to the table ends a drag, as the held cards may no longer be there.
        var drag by remember(state, layout) { mutableStateOf<Drag?>(null) }
        val scope = rememberCoroutineScope()

        fun pickUp(item: PlacedCard) {
            if (drag != null || !session.rules.canPickUp(state, item.pile, item.count)) return
            drag = Drag(item, state[item.pile].takeLast(item.count).associate { it to positions.getValue(it) })
        }

        fun drop(held: Drag) {
            drag = null
            val moves = state.piles.keys
                .map { Move(held.lead.pile, it, held.lead.count) }
                .filter { session.rules.isLegal(state, it) }
                .associateBy { it.to }
            // The source pile competes too, so a small nudge isn't taken for a move.
            layout.dropTarget(held.leadPosition, moves.keys + held.lead.pile)
                ?.let(moves::get)
                ?.let(onMove)
        }

        placed.forEach { item ->
            key(item.card) {
                AnimatedCard(
                    item = item,
                    position = positions.getValue(item.card),
                    held = drag?.holds(item.card) == true,
                    cardSize = cardSize,
                    onTap = { onCardTap(item.pile, item.count) },
                    // A second finger on another card must not steer this drag.
                    onDragStart = { pickUp(item) },
                    onDrag = { delta -> drag?.takeIf { it.lead.card == item.card }?.moveBy(delta, scope) },
                    onDragEnd = { drag?.takeIf { it.lead.card == item.card }?.let(::drop) },
                    onDragCancel = { if (drag?.lead?.card == item.card) drag = null },
                )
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

/** Cards held under a finger: [lead] is the one touched and the rest of its run follows. */
private class Drag(val lead: PlacedCard, private val positions: Map<Card, CardPosition>) {
    private val starts = positions.mapValues { it.value.value }
    private var offset = Offset.Zero

    val leadPosition: Offset get() = starts.getValue(lead.card) + offset

    fun holds(card: Card) = card in positions

    fun moveBy(delta: Offset, scope: CoroutineScope) {
        offset += delta
        positions.forEach { (card, position) ->
            val target = starts.getValue(card) + offset
            // Undispatched so that the card moves in the same frame as the finger.
            scope.launch(start = CoroutineStart.UNDISPATCHED) { position.snapTo(target) }
        }
    }
}

@Composable
private fun AnimatedCard(
    item: PlacedCard,
    position: CardPosition,
    held: Boolean,
    cardSize: DpSize,
    onTap: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    LaunchedEffect(position, item.position, held) {
        if (!held) {
            position.animateTo(
                item.position,
                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }
    val moving = position.isRunning || position.targetValue != item.position
    val lift by animateFloatAsState(if (held) 1f else 0f, label = "lift")

    // The gesture detector outlives recomposition, so it must look up the latest callbacks.
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    val currentDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        Modifier
            .zIndex(item.index + if (held) HELD_Z else if (moving) MOVING_Z else 0f)
            .size(cardSize)
            // Read inside the layer block, so animating redraws without recomposing.
            .graphicsLayer {
                translationX = position.value.x
                translationY = position.value.y
                scaleX = 1f + 0.05f * lift
                scaleY = scaleX
                shadowElevation = 8.dp.toPx() * lift
                shape = RoundedCornerShape(cardSize.width * 0.1f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = item.pile.kind != PileKind.FOUNDATION,
                onClick = onTap,
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { currentDragStart() },
                    onDrag = { change, delta ->
                        change.consume()
                        currentDrag(delta)
                    },
                    onDragEnd = { currentDragEnd() },
                    onDragCancel = { currentDragCancel() },
                )
            },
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
