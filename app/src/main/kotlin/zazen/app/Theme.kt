package zazen.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Keep in step with res/values/colors.xml, which paints the window before Compose starts. */
val TableColor = Color(0xFF24403A)
val SlotColor = Color(0x33F4EFE3)
val HighlightColor = Color(0xFFE3B34C)
val CardColor = Color(0xFFFBF8F1)
val CardEdgeColor = Color(0xFFB9B3A5)
val RedSuitColor = Color(0xFFB3352B)
val BlackSuitColor = Color(0xFF23282A)

private val colors = darkColorScheme(
    primary = Color(0xFFE3D9BD),
    onPrimary = TableColor,
    background = TableColor,
    onBackground = Color(0xFFF4EFE3),
    surface = TableColor,
    onSurface = Color(0xFFF4EFE3),
    onSurfaceVariant = Color(0xFFC9CFC6),
    // Menus and dialogs, a step lighter than the table.
    surfaceContainer = Color(0xFF2E4D46),
    surfaceContainerHigh = Color(0xFF2E4D46),
    surfaceContainerHighest = Color(0xFF3A5B53),
    outline = Color(0xFF93A69F),
)

@Composable
fun ZazenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
