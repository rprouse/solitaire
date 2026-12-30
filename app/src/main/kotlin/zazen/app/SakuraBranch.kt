package zazen.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private class Blossom(val x: Float, val y: Float, val radius: Float, val deep: Boolean)

/** From sakura_branch_*.svg in the sudoku app, on a canvas 600 wide and 900 high. */
private val blossoms = listOf(
    Blossom(595f, 65f, 22f, false), Blossom(610f, 85f, 18f, true), Blossom(580f, 100f, 15f, false),
    Blossom(555f, 140f, 19f, true), Blossom(540f, 158f, 14f, false),
    Blossom(510f, 185f, 18f, false), Blossom(495f, 200f, 13f, true),
    Blossom(475f, 240f, 19f, false), Blossom(490f, 258f, 14f, true), Blossom(460f, 265f, 12f, false),
    Blossom(430f, 305f, 17f, true), Blossom(445f, 322f, 13f, false),
    Blossom(395f, 360f, 18f, false), Blossom(410f, 378f, 14f, true),
    Blossom(520f, 260f, 16f, false), Blossom(532f, 278f, 12f, true),
    Blossom(345f, 405f, 16f, false), Blossom(360f, 420f, 12f, true),
    Blossom(300f, 440f, 14f, true), Blossom(285f, 452f, 11f, false),
    Blossom(560f, 210f, 12f, false), Blossom(550f, 222f, 9f, true),
)

/** The watercolour cherry branch that hangs from the top right corner of every screen. */
@Composable
fun SakuraBranch(modifier: Modifier = Modifier) {
    val colors = LocalTableColors.current
    val branch = remember {
        Path().apply {
            moveTo(610f, 60f)
            quadraticTo(520f, 140f, 480f, 220f)
            quadraticTo(430f, 310f, 380f, 370f)
            quadraticTo(340f, 410f, 280f, 440f)
        }
    }
    val offshoot = remember {
        Path().apply {
            moveTo(510f, 165f)
            quadraticTo(545f, 225f, 530f, 305f)
        }
    }
    Canvas(
        modifier.size(320.dp, 480.dp).graphicsLayer {
            alpha = colors.blossomAlpha
            // Fades the picture as a whole, so that overlapping petals don't show through each other.
            compositingStrategy = CompositingStrategy.Offscreen
            clip = true
        },
    ) {
        scale(size.width / 600f, pivot = Offset.Zero) {
            softStroke(branch, colors.bark, width = 5f)
            softStroke(offshoot, colors.bark, width = 3.5f)
            for (blossom in blossoms) softCircle(blossom, if (blossom.deep) colors.deepPetal else colors.petal)
            softLeaf(Offset(505f, 225f), Size(28f, 12f), angle = 25f, colors.leaf)
            softLeaf(Offset(420f, 342f), Size(26f, 12f), angle = 40f, colors.leaf)
        }
    }
}

// The originals use a blur, which Android only has from version 12, so soft edges are built up by hand.

private fun DrawScope.softStroke(path: Path, color: Color, width: Float) {
    for ((extra, alpha) in listOf(5f to 0.2f, 2.5f to 0.35f, 0f to 0.6f)) {
        drawPath(path, color, alpha, Stroke(width + extra, cap = StrokeCap.Round))
    }
}

private fun DrawScope.softCircle(blossom: Blossom, color: Color) {
    val center = Offset(blossom.x, blossom.y)
    val outer = blossom.radius + BLUR
    val solid = (blossom.radius - BLUR).coerceAtLeast(0f) / outer
    val brush = Brush.radialGradient(
        0f to color,
        solid to color,
        blossom.radius / outer to color.copy(alpha = 0.5f),
        1f to color.copy(alpha = 0f),
        center = center,
        radius = outer,
    )
    drawCircle(brush, outer, center)
}

private fun DrawScope.softLeaf(center: Offset, leaf: Size, angle: Float, color: Color) = rotate(angle, center) {
    for ((extra, alpha) in listOf(5f to 0.25f, 2.5f to 0.4f, 0f to 0.7f)) {
        val size = Size(leaf.width + extra, leaf.height + extra)
        drawOval(color, center - Offset(size.width / 2, size.height / 2), size, alpha)
    }
}

private const val BLUR = 7f
