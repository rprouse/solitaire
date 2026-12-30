package zazen.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import zazen.engine.Card
import zazen.engine.Suit

/** Asks for the plain text glyph rather than the emoji. */
private const val TEXT_STYLE = '\uFE0E'

private val Suit.glyph get() = "$symbol$TEXT_STYLE"

/** Draws a face-up card, filling its parent. Text scales with [width], not the font setting. */
@Composable
fun CardFace(card: Card, width: Dp, modifier: Modifier = Modifier) {
    val description = stringResource(
        R.string.card_description,
        stringArrayResource(R.array.ranks)[card.rank - 1],
        stringArrayResource(R.array.suits)[card.suit.ordinal],
    )
    val colors = LocalTableColors.current
    val color = if (card.suit.isRed) colors.redSuit else colors.blackSuit
    val shape = RoundedCornerShape(width * 0.1f)
    val symbol = card.suit.glyph

    Box(
        modifier
            .fillMaxSize()
            .background(colors.card, shape)
            .border(1.dp, colors.cardEdge, shape)
            .padding(horizontal = width * 0.07f)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Text(card.rankLabel, Modifier.align(Alignment.TopStart), color, style = glyphStyle(width * 0.42f))
        Text(symbol, Modifier.align(Alignment.TopEnd), color, style = glyphStyle(width * 0.36f))
        Text(
            symbol,
            Modifier.align(Alignment.BottomCenter).padding(bottom = width * 0.08f),
            color,
            style = glyphStyle(width * 0.64f),
        )
    }
}

/** The faint suit that marks an empty foundation. Decorative, so hidden from TalkBack. */
@Composable
fun SuitHint(suit: Suit, width: Dp, modifier: Modifier = Modifier) {
    Text(suit.glyph, modifier.clearAndSetSemantics {}, LocalTableColors.current.slot, style = glyphStyle(width * 0.64f))
}

@Composable
private fun glyphStyle(size: Dp): TextStyle = with(LocalDensity.current) {
    TextStyle(fontSize = size.toSp(), lineHeight = (size * 1.2f).toSp(), fontWeight = FontWeight.SemiBold)
}
