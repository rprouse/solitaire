package zazen.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colours for the things Material has no name for: the cards, the table and the blossom. */
@Immutable
data class TableColors(
    val card: Color,
    val cardEdge: Color,
    val redSuit: Color,
    val blackSuit: Color,
    val slot: Color,
    val dropHighlight: Color,
    val petal: Color,
    val deepPetal: Color,
    val bark: Color,
    val leaf: Color,
    val blossomAlpha: Float,
)

val LocalTableColors = staticCompositionLocalOf<TableColors> { error("Not inside ZazenTheme") }

// The palette is shared with the sudoku app (github.com/rprouse/sudoku): warm earth tones,
// a sage accent, and cherry blossom that whispers rather than shouts.

private val darkTable = TableColors(
    card = Color(0xFFEBE4DB),
    cardEdge = Color(0xFFA2978B),
    redSuit = Color(0xFFAD3645),
    blackSuit = Color(0xFF332D2A),
    slot = Color(0x38E0D8CF),
    dropHighlight = Color(0xFFD9849A),
    petal = Color(0xFFA87682),
    deepPetal = Color(0xFF966374),
    bark = Color(0xFF6A4F40),
    leaf = Color(0xFF6D7A5E),
    blossomAlpha = 0.4f,
)

private val lightTable = TableColors(
    card = Color(0xFFFFFDFA),
    cardEdge = Color(0xFFC4B8AB),
    redSuit = Color(0xFFB23A48),
    blackSuit = Color(0xFF3D3632),
    slot = Color(0x383D3632),
    dropHighlight = Color(0xFFCB6C84),
    petal = Color(0xFFF2CDD1),
    deepPetal = Color(0xFFEDB9C2),
    bark = Color(0xFFA08778),
    leaf = Color(0xFFA8B89A),
    blossomAlpha = 0.55f,
)

private val darkScheme = darkColorScheme(
    primary = Color(0xFF9AAB88),
    onPrimary = Color(0xFF1E1B18),
    background = Color(0xFF1E1B18), // Also in res/values/colors.xml, for the window before Compose starts.
    onBackground = Color(0xFFE0D8CF),
    surface = Color(0xFF1E1B18),
    onSurface = Color(0xFFE0D8CF),
    onSurfaceVariant = Color(0xFFB5AA9E),
    surfaceContainer = Color(0xFF2D2925),
    surfaceContainerHigh = Color(0xFF2D2925),
    surfaceContainerHighest = Color(0xFF3A3530),
    outline = Color(0xFF8A7F75),
)

private val lightScheme = lightColorScheme(
    // The sudoku app's sage is too pale for text on this background, so this is a darker shade.
    primary = Color(0xFF5C6B4D),
    onPrimary = Color(0xFFFFFDFA),
    background = Color(0xFFF5F0EB),
    onBackground = Color(0xFF3D3632),
    surface = Color(0xFFF5F0EB),
    onSurface = Color(0xFF3D3632),
    onSurfaceVariant = Color(0xFF6B6058),
    surfaceContainer = Color(0xFFEBE4DB),
    surfaceContainerHigh = Color(0xFFEBE4DB),
    surfaceContainerHighest = Color(0xFFE0D6CC),
    outline = Color(0xFF8A7F75),
)

@Composable
fun ZazenTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTableColors provides if (dark) darkTable else lightTable) {
        MaterialTheme(colorScheme = if (dark) darkScheme else lightScheme, content = content)
    }
}
