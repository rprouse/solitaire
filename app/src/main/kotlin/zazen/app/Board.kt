package zazen.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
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

/** Highlights sit above resting cards, but below anything in motion. */
private const val HIGHLIGHT_Z = 50f

/** Let tests find the highlights. */
const val DROP_TARGET_TAG = "drop target"
const val HINT_FROM_TAG = "hint from"
const val HINT_TO_TAG = "hint to"

private val FLIGHT = spring<Offset>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

/** Side to side and back to rest, as a fraction of the card's width. */
private val SHAKE = keyframes {
    durationMillis = 300
    -0.07f at 50
    0.07f at 120
    -0.04f at 190
    0.03f at 250
}

private typealias CardPosition = Animatable<Offset, AnimationVector2D>

/**
 * Draws the table. Every card is a direct child of this one layout, never of a pile,
 * so a card keeps its identity and animates freely when it changes pile.
 *
 * [onCardTap] returns whether the card could move; if not, the card shakes.
 *
 * [hint] is outlined: the cards to move and where to put them.
 *
 * Giving [ringContent] gathers the cards of a won game into a ring around it.
 */
@Composable
fun Board(
    session: GameSession,
    onCardTap: (PileId, Int) -> Boolean,
    onMove: (Move) -> Unit,
    modifier: Modifier = Modifier,
    hint: Move? = null,
    ringContent: (@Composable () -> Unit)? = null,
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
        val inRing = ringContent != null
        val placed = remember(state, layout, inRing) {
            placeCards(state, layout).let { if (inRing) formRing(it, layout) else it }
        }
        // Rebuilt with the layout, so that rotating or resizing snaps instead of flying.
        val positions: Map<Card, CardPosition> = remember(layout) {
            placed.associate { it.card to Animatable(it.position, Offset.VectorConverter) }
        }
        // Any change to the table ends a drag, as the held cards may no longer be there.
        var drag by remember(state, layout) { mutableStateOf<Drag?>(null) }
        var target by remember(state, layout) { mutableStateOf<PileId?>(null) }
        val scope = rememberCoroutineScope()
        val haptics = LocalHapticFeedback.current

        val previous = remember { Previous(session) }
        val choreography = remember(session) { Choreography.between(previous.session, session) }
        SideEffect { previous.session = session }
        // Cards let go by the player are already in the air, so they skip their cue.
        val released = remember { mutableSetOf<Card>() }

        fun pickUp(item: PlacedCard) {
            if (drag != null || !session.rules.canPickUp(state, item.pile, item.count)) return
            drag = Drag(
                lead = item,
                positions = state[item.pile].takeLast(item.count).associateWith(positions::getValue),
                moves = state.piles.keys
                    .map { Move(item.pile, it, item.count) }
                    .filter { session.rules.isLegal(state, it) }
                    .associateBy { it.to },
            )
            haptics.performHapticFeedback(Haptics.PickUp)
        }

        fun dragBy(held: Drag, delta: Offset) {
            held.moveBy(delta, scope)
            target = held.moveFrom(layout)?.to
        }

        fun letGo(held: Drag) {
            drag = null
            target = null
            released += held.cards
        }

        fun drop(held: Drag) {
            letGo(held)
            held.moveFrom(layout)?.let {
                haptics.performHapticFeedback(Haptics.Place)
                onMove(it)
            }
        }

        fun landingPlace(pile: PileId): Offset {
            val size = state[pile].size
            return layout.cardPosition(pile, maxOf(size - 1, 0), size)
        }

        target?.let { Highlight(landingPlace(it), cardSize, DROP_TARGET_TAG) }

        // Out of the way during a drag, which has a highlight of its own.
        if (hint != null && drag == null) {
            val size = state[hint.from].size
            val first = layout.cardPosition(hint.from, size - hint.count, size)
            val last = layout.cardPosition(hint.from, size - 1, size)
            val fan = with(LocalDensity.current) { (last.y - first.y).toDp() }
            Highlight(first, cardSize.copy(height = cardSize.height + fan), HINT_FROM_TAG)
            Highlight(landingPlace(hint.to), cardSize, HINT_TO_TAG)
        }

        placed.forEach { item ->
            key(item.card) {
                AnimatedCard(
                    item = item,
                    position = positions.getValue(item.card),
                    held = drag?.holds(item.card) == true,
                    dealNumber = session.dealNumber,
                    layout = layout,
                    takeCue = {
                        val cue = choreography.take(item.card)
                        when {
                            inRing -> Cue(Choreography.ringDelay(item.card))
                            released.remove(item.card) && cue.stop == null -> Choreography.AT_ONCE
                            else -> cue
                        }
                    },
                    cardSize = cardSize,
                    onTap = {
                        val moved = onCardTap(item.pile, item.count)
                        if (moved) haptics.performHapticFeedback(Haptics.Place)
                        moved
                    },
                    // A second finger on another card must not steer this drag.
                    onDragStart = { pickUp(item) },
                    onDrag = { delta -> drag?.takeIf { it.lead.card == item.card }?.let { dragBy(it, delta) } },
                    onDragEnd = { drag?.takeIf { it.lead.card == item.card }?.let(::drop) },
                    onDragCancel = { drag?.takeIf { it.lead.card == item.card }?.let(::letGo) },
                )
            }
        }

        if (ringContent != null) {
            val interior = with(LocalDensity.current) { layout.ringInterior.toDp() }
            Box(
                // Free to grow taller than the square, as there is room above and below it.
                Modifier.align(Alignment.Center).width(interior).wrapContentHeight(unbounded = true),
                contentAlignment = Alignment.Center,
            ) { ringContent() }
        }
    }
}

/** The session last shown, kept outside snapshot state because nothing is drawn from it. */
private class Previous(var session: GameSession)

/** [count] is how many cards move if this one is picked up: itself and all those above it. */
private data class PlacedCard(
    val card: Card,
    val pile: PileId,
    val index: Int,
    val count: Int,
    val position: Offset,
    val rotation: Float = 0f,
)

private fun placeCards(state: GameState, layout: BoardLayout): List<PlacedCard> =
    state.piles.flatMap { (pile, cards) ->
        cards.mapIndexed { i, card ->
            PlacedCard(card, pile, i, cards.size - i, layout.cardPosition(pile, i, cards.size))
        }
    }.sortedWith(compareBy({ it.card.suit }, { it.card.rank }))

/** [cards] are sorted by suit and rank, and go round the ring in that order. */
private fun formRing(cards: List<PlacedCard>, layout: BoardLayout): List<PlacedCard> =
    cards.mapIndexed { i, item ->
        item.copy(
            index = i,
            position = layout.ringPosition(i, cards.size),
            rotation = layout.ringRotation(i, cards.size),
        )
    }

/**
 * Cards held under a finger: [lead] is the one touched and the rest of its run follows.
 * [moves] are the legal moves for them, by destination.
 */
private class Drag(
    val lead: PlacedCard,
    private val positions: Map<Card, CardPosition>,
    private val moves: Map<PileId, Move>,
) {
    private val starts = positions.mapValues { it.value.value }
    private var offset = Offset.Zero

    val cards: Set<Card> get() = positions.keys

    fun holds(card: Card) = card in positions

    /** The move that letting go now would make, if any. */
    fun moveFrom(layout: BoardLayout): Move? =
        // The source pile competes too, so a small nudge isn't taken for a move.
        layout.dropTarget(starts.getValue(lead.card) + offset, moves.keys + lead.pile)?.let(moves::get)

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
    dealNumber: Int,
    layout: BoardLayout,
    takeCue: () -> Cue,
    cardSize: DpSize,
    onTap: () -> Boolean,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    // The place that decides what the card lies over. It lags behind [item] while the card waits to leave.
    var stacked by remember { mutableStateOf(item) }
    // Keyed on the deal too, as a card can be dealt to the very place it already was.
    LaunchedEffect(position, item.position, held, dealNumber) {
        if (!held) {
            val cue = takeCue()
            if (!cue.keepsPlace) stacked = item
            if (cue.viaDeck) {
                position.animateTo(layout.deckPosition, tween(Choreography.SWEEP, easing = FastOutLinearInEasing))
            }
            cue.stop?.let { (pile, index, pileSize) ->
                // Runs alongside the pause; the final move takes over from wherever it has got to.
                launch { position.animateTo(layout.cardPosition(pile, index, pileSize), FLIGHT) }
            }
            pause(cue.delay)
            stacked = item
            position.animateTo(item.position, FLIGHT)
        }
    }
    val moving = position.isRunning || position.targetValue != stacked.position
    val rotation by animateFloatAsState(
        item.rotation,
        tween(500, delayMillis = if (item.rotation == 0f) 0 else Choreography.ringDelay(item.card)),
        label = "rotation",
    )
    val shake = remember { Animatable(0f) }
    val shakeScope = rememberCoroutineScope()
    val lift by animateFloatAsState(if (held) 1f else 0f, label = "lift")

    // The gesture detector outlives recomposition, so it must look up the latest callbacks.
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    val currentDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        Modifier
            .zIndex(stacked.index + if (held) HELD_Z else if (moving) MOVING_Z else 0f)
            .size(cardSize)
            // Read inside the layer block, so animating redraws without recomposing.
            .graphicsLayer {
                translationX = position.value.x + shake.value * size.width
                translationY = position.value.y
                rotationZ = rotation
                scaleX = 1f + 0.05f * lift
                scaleY = scaleX
                shadowElevation = 8.dp.toPx() * lift
                shape = RoundedCornerShape(cardSize.width * 0.1f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = item.pile.kind != PileKind.FOUNDATION,
                onClick = {
                    if (!onTap()) shakeScope.launch { shake.animateTo(0f, SHAKE) }
                },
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

/** Outlines a card, a run or an empty slot. */
@Composable
private fun Highlight(position: Offset, size: DpSize, tag: String) {
    Box(
        Modifier
            .zIndex(HIGHLIGHT_Z)
            .size(size)
            .graphicsLayer {
                translationX = position.x
                translationY = position.y
            }
            .testTag(tag)
            .border(3.dp, LocalTableColors.current.highlight, RoundedCornerShape(size.width * 0.1f)),
    )
}

/** Waits on the animation clock, unlike delay(), so it follows the system's animation speed. */
suspend fun pause(millis: Int) {
    if (millis > 0) animate(0f, 1f, animationSpec = tween(millis, easing = LinearEasing)) { _, _ -> }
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
            .border(1.5.dp, LocalTableColors.current.slot, RoundedCornerShape(cardSize.width * 0.1f)),
        contentAlignment = Alignment.Center,
    ) {
        if (suit != null) SuitHint(suit, cardSize.width)
    }
}
